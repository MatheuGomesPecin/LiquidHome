package br.liquid.home

import android.app.ActivityOptions
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.net.ConnectivityManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette

/** Um aplicativo instalado que pode ser aberto. */
data class AppInfo(
    val pkg: String,
    val label: String,
    val component: ComponentName,
    val icon: ImageBitmap,
    val color: Color,
    val version: String,
)

/** Uma entrada de vídeo da TV (HDMI, AV...). */
data class TvInput(val id: String, val label: String, val isHdmi: Boolean)

/** O que um atalho (PC ou Console) abre: uma entrada da TV ou um app. */
data class SlotTarget(val type: String, val value: String) {
    companion object {
        const val INPUT = "input"
        const val APP = "app"
    }
}

enum class NetState { WIFI, ETHERNET, OFFLINE }

object Repo {

    /** Lê todos os apps que aparecem em uma tela inicial (TV e celular). */
    fun loadApps(ctx: Context): List<AppInfo> {
        val pm = ctx.packageManager
        val found = LinkedHashMap<String, ResolveInfo>()
        val tv = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        val phone = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        for (intent in listOf(tv, phone)) {
            val list = try { pm.queryIntentActivities(intent, 0) } catch (e: Exception) { emptyList() }
            for (ri in list) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (pkg == ctx.packageName) continue
                if (!found.containsKey(pkg)) found[pkg] = ri
            }
        }
        return found.values.mapNotNull { ri -> toAppInfo(pm, ri) }
            .sortedBy { it.label.lowercase() }
    }

    private fun toAppInfo(pm: PackageManager, ri: ResolveInfo): AppInfo? = try {
        val ai = ri.activityInfo
        val bmp: Bitmap = ri.loadIcon(pm).toBitmap(160, 160)
        val swatch = Palette.from(bmp).maximumColorCount(12).generate()
        val c = swatch.getVibrantColor(swatch.getDominantColor(0xFF3A5A8C.toInt()))
        val version = try {
            pm.getPackageInfo(ai.packageName, 0).versionName ?: "—"
        } catch (e: Exception) { "—" }
        AppInfo(
            pkg = ai.packageName,
            label = ri.loadLabel(pm)?.toString() ?: ai.packageName,
            component = ComponentName(ai.packageName, ai.name),
            icon = bmp.asImageBitmap(),
            color = Color(c),
            version = version,
        )
    } catch (e: Exception) { null }

    /** Lista as entradas da TV (HDMI 1, HDMI 2...) pelo serviço padrão do Android TV. */
    fun loadInputs(ctx: Context): List<TvInput> {
        val tim = ctx.getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager ?: return emptyList()
        return try {
            tim.tvInputList
                .map { info ->
                    val label = try { info.loadLabel(ctx)?.toString() } catch (e: Exception) { null }
                    TvInput(info.id, label ?: info.id, info.type == TvInputInfo.TYPE_HDMI)
                }
                .sortedWith(compareByDescending<TvInput> { it.isHdmi }.thenBy { it.label })
        } catch (e: Exception) { emptyList() }
    }

    fun openApp(ctx: Context, app: AppInfo) {
        val pm = ctx.packageManager
        val intent = pm.getLeanbackLaunchIntentForPackage(app.pkg)
            ?: pm.getLaunchIntentForPackage(app.pkg)
            ?: Intent(Intent.ACTION_MAIN).setComponent(app.component)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        start(ctx, intent, "Não foi possível abrir ${app.label}")
    }

    /** Troca a TV para uma entrada (HDMI). Usa o caminho oficial do Android TV. */
    fun openInput(ctx: Context, inputId: String) {
        val uri: Uri = TvContract.buildChannelUriForPassthroughInput(inputId)
        val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        start(ctx, intent, "A TV não aceitou trocar de entrada. Escolha outra opção para este atalho.")
    }

    fun openSettings(ctx: Context) {
        start(ctx, Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), "Configurações indisponíveis")
    }

    fun openAppInfo(ctx: Context, pkg: String) {
        val i = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        start(ctx, i, "Informações indisponíveis")
    }

    private fun start(ctx: Context, intent: Intent, error: String) {
        try {
            val opts = ActivityOptions.makeCustomAnimation(ctx, android.R.anim.fade_in, android.R.anim.fade_out)
            ctx.startActivity(intent, opts.toBundle())
        } catch (e: ActivityNotFoundException) {
            toast(ctx, error)
        } catch (e: SecurityException) {
            toast(ctx, error)
        } catch (e: Exception) {
            toast(ctx, error)
        }
    }

    fun toast(ctx: Context, msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()

    @Suppress("DEPRECATION")
    fun netState(ctx: Context): NetState {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return NetState.OFFLINE
        val ni = cm.activeNetworkInfo ?: return NetState.OFFLINE
        if (!ni.isConnected) return NetState.OFFLINE
        return if (ni.type == ConnectivityManager.TYPE_ETHERNET) NetState.ETHERNET else NetState.WIFI
    }
}

/** Preferências salvas: apps fixados na tela inicial e o que PC/Console abrem. */
class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("liquid_home", Context.MODE_PRIVATE)

    var favorites: List<String>
        get() = sp.getString("favorites", null)?.split("|")?.filter { it.isNotBlank() } ?: emptyList()
        set(v) = sp.edit().putString("favorites", v.joinToString("|")).apply()

    val hasFavorites: Boolean get() = sp.contains("favorites")

    fun slot(id: String): SlotTarget? {
        val t = sp.getString("slot_${id}_type", null) ?: return null
        val v = sp.getString("slot_${id}_value", null) ?: return null
        return SlotTarget(t, v)
    }

    fun setSlot(id: String, target: SlotTarget) {
        sp.edit().putString("slot_${id}_type", target.type).putString("slot_${id}_value", target.value).apply()
    }

    /** Apps que o "Otimizar TV" desativou (para poder restaurar). */
    var disabledByUs: Set<String>
        get() = sp.getStringSet("disabled_by_us", emptySet())?.toSet() ?: emptySet()
        set(v) = sp.edit().putStringSet("disabled_by_us", v).apply()

    companion object {
        /** Apps que entram sozinhos na primeira vez, se estiverem instalados. */
        val DEFAULT_FAVORITES = listOf(
            "com.google.android.youtube.tv", "com.google.android.youtube",
            "com.netflix.ninja", "com.netflix.mediaclient",
            "com.amazon.amazonvideo.livingroom",
            "com.disney.disneyplus",
            "com.globo.globotv",
            "com.spotify.tv.android", "com.spotify.music",
        )
    }
}
