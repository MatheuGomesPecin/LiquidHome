package br.liquid.home

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager

/** Um app de fábrica que pode ser desativado. */
data class Candidate(
    val pkg: String,
    val label: String,
    val reason: String,
    val recommended: Boolean,
    val enabled: Boolean,
)

/**
 * Decide o que é seguro desativar. Regra de ouro: na dúvida, NÃO mexe.
 * Nada aqui é apagado; tudo volta com "Restaurar".
 */
object Cleaner {

    /** Apps conhecidos de propaganda e recomendações (Google TV / Android TV). */
    private val KNOWN = mapOf(
        "com.google.android.tvlauncher" to "Tela inicial do Android TV",
        "com.google.android.apps.tv.launcherx" to "Tela inicial do Google TV",
        "com.google.android.leanbacklauncher" to "Tela inicial do Android TV",
        "com.google.android.tvrecommendations" to "Recomendações e anúncios",
        "com.google.android.leanbacklauncher.recommendations" to "Recomendações e anúncios",
    )

    /** Palavras no nome do pacote que indicam anúncio, propaganda ou rastreamento. */
    private val AD_TOKENS = setOf(
        "ad", "ads", "adservice", "adsdk", "advert", "advertise", "advertisement", "advertising",
        "promo", "promotion", "recommend", "recommends", "recommendation", "recommendations",
        "analytics", "statistic", "statistics", "tracker", "tracking", "bigdata", "datacollect",
        "feedback", "report", "reporter", "commercial", "marketing", "boot_ad", "bootad",
    )

    /** Se o nome tiver qualquer uma destas partes, o app é do sistema essencial: nunca mexe. */
    private val PROTECTED_TOKENS = setOf(
        "systemui", "settings", "setting", "tvsettings", "inputmethod", "input", "ime",
        "keyboard", "hdmi", "tvinput", "tv_input", "cec", "provider", "providers", "bluetooth", "wifi",
        "network", "connectivity", "packageinstaller", "permission", "permissioncontroller", "shell",
        "webview", "gms", "gsf", "keychain", "media", "audio", "sound", "video", "player", "camera",
        "framework", "frameworks", "service", "services", "server", "tvserver", "tvservice", "tvos",
        "middleware", "hal", "driver", "api", "impl", "remote", "rc", "factory", "mtk", "mediatek",
        "amlogic", "realtek", "hisilicon", "rockchip", "nvidia", "display", "picture", "pq", "power",
        "update", "ota", "fota", "upgrade", "installer", "certinstaller", "storage", "documentsui",
        "externalstorage", "location", "time", "timezone", "telephony", "nfc", "usb", "mtp",
        "voice", "katniss", "assistant", "speech", "tts", "accessibility", "talkback", "backup",
        "setupwizard", "setup", "wizard", "oobe", "launcher3", "livetv", "dtv", "atv", "tuner",
        "source", "sources", "channel", "epg", "shizuku",
    )

    private fun tokens(pkg: String) = pkg.lowercase().split('.', '_', '-').toSet()

    private fun isProtected(ctx: Context, pkg: String): Boolean {
        if (pkg == ctx.packageName || pkg == Shell.SHIZUKU_PKG || pkg == "android") return true
        if (KNOWN.containsKey(pkg)) return false
        return tokens(pkg).any { it in PROTECTED_TOKENS }
    }

    @Suppress("DEPRECATION")
    fun scan(ctx: Context, previouslyDisabled: Set<String>): List<Candidate> {
        val pm = ctx.packageManager
        val all: List<ApplicationInfo> = try {
            pm.getInstalledApplications(PackageManager.GET_DISABLED_COMPONENTS)
        } catch (e: Exception) { emptyList() }
        val byPkg = all.associateBy { it.packageName }
        fun label(ai: ApplicationInfo) = try { pm.getApplicationLabel(ai).toString() } catch (e: Exception) { ai.packageName }

        val result = LinkedHashMap<String, Candidate>()

        // 1) Outras telas iniciais (a da Marson): recomendadas.
        val homes = try {
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)
        } catch (e: Exception) { emptyList() }
        for (ri in homes) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (pkg == ctx.packageName || pkg == "android" || pkg == "com.android.settings" || pkg == "com.android.tv.settings") continue
            if (pkg.contains("fallbackhome", true) || pkg.contains("provision", true)) continue
            val ai = byPkg[pkg] ?: continue
            result[pkg] = Candidate(pkg, label(ai), "Tela inicial original", recommended = true, enabled = ai.enabled)
        }

        // 2) Conhecidos e com cara de anúncio: recomendados.
        for (ai in all) {
            val pkg = ai.packageName
            if (result.containsKey(pkg)) continue
            val known = KNOWN[pkg]
            if (known != null) {
                result[pkg] = Candidate(pkg, label(ai), known, recommended = true, enabled = ai.enabled)
                continue
            }
            if (isProtected(ctx, pkg)) continue
            if (tokens(pkg).any { it in AD_TOKENS }) {
                result[pkg] = Candidate(pkg, label(ai), "Anúncios ou rastreamento", recommended = true, enabled = ai.enabled)
            }
        }

        // 3) Apps de fábrica que aparecem na lista de apps: opcionais (você escolhe).
        val launchable = HashSet<String>()
        for (cat in listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER)) {
            try {
                pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(cat), PackageManager.GET_DISABLED_COMPONENTS)
                    .mapNotNullTo(launchable) { it.activityInfo?.packageName }
            } catch (_: Exception) { }
        }
        for (ai in all) {
            val pkg = ai.packageName
            if (result.containsKey(pkg)) continue
            val isSystem = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            if (!isSystem) continue
            if (pkg !in launchable && pkg !in previouslyDisabled) continue
            if (isProtected(ctx, pkg)) continue
            result[pkg] = Candidate(pkg, label(ai), "App de fábrica", recommended = false, enabled = ai.enabled)
        }

        // Apps que nós já desativamos antes continuam aparecendo.
        for (pkg in previouslyDisabled) {
            if (result.containsKey(pkg)) continue
            val ai = byPkg[pkg] ?: continue
            result[pkg] = Candidate(pkg, label(ai), "Desativado pelo Liquid Home", recommended = false, enabled = ai.enabled)
        }

        return result.values.sortedWith(compareByDescending<Candidate> { it.recommended }.thenBy { it.label.lowercase() })
    }

    /**
     * Faz tudo de uma vez: define o Liquid Home como tela inicial, desativa os apps
     * escolhidos e libera a memória. Chamar fora da thread principal.
     */
    fun optimize(ctx: Context, pkgs: List<String>, onProgress: (String) -> Unit): Pair<List<String>, List<String>> {
        val ok = mutableListOf<String>()
        val fail = mutableListOf<String>()
        onProgress("Definindo o Liquid Home como tela inicial…")
        Shell.run("cmd package set-home-activity ${ctx.packageName}/.MainActivity")
        for (pkg in pkgs) {
            onProgress("Desativando $pkg…")
            val r = Shell.run("pm disable-user --user 0 $pkg")
            if (r.ok && !r.out.contains("Exception", true) && !r.out.contains("Error", true)) ok += pkg else fail += pkg
        }
        onProgress("Liberando memória…")
        Shell.run("am kill-all")
        return ok to fail
    }

    /** Reativa tudo o que o Liquid Home desativou. */
    fun restore(pkgs: Collection<String>, onProgress: (String) -> Unit): Int {
        var n = 0
        for (pkg in pkgs) {
            onProgress("Reativando $pkg…")
            if (Shell.run("pm enable $pkg").ok) n++
        }
        return n
    }
}
