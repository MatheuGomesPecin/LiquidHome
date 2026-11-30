package br.liquid.home

import android.content.Context
import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

/**
 * Roda comandos com permissão de "shell" (a mesma do ADB) através do app Shizuku.
 * É o único jeito de um app desativar outros apps do sistema sem root.
 */
object Shell {
    const val SHIZUKU_PKG = "moe.shizuku.privileged.api"
    private const val REQUEST_CODE = 4711

    enum class Status { NOT_INSTALLED, NOT_RUNNING, NO_PERMISSION, READY }

    data class Result(val code: Int, val out: String) {
        val ok get() = code == 0
    }

    fun status(ctx: Context): Status {
        val installed = try {
            ctx.packageManager.getPackageInfo(SHIZUKU_PKG, 0); true
        } catch (e: PackageManager.NameNotFoundException) { false }
        if (!installed) return Status.NOT_INSTALLED
        return try {
            if (!Shizuku.pingBinder() || Shizuku.isPreV11()) Status.NOT_RUNNING
            else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) Status.READY
            else Status.NO_PERMISSION
        } catch (e: Throwable) { Status.NOT_RUNNING }
    }

    fun requestPermission() {
        try { Shizuku.requestPermission(REQUEST_CODE) } catch (_: Throwable) { }
    }

    fun openShizuku(ctx: Context) {
        val pm = ctx.packageManager
        val i = pm.getLeanbackLaunchIntentForPackage(SHIZUKU_PKG) ?: pm.getLaunchIntentForPackage(SHIZUKU_PKG) ?: return
        i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        try { ctx.startActivity(i) } catch (_: Exception) { }
    }

    /** Executa um comando como se fosse "adb shell <cmd>". Chamar fora da thread principal. */
    fun run(cmd: String): Result = try {
        val m = Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java,
        )
        m.isAccessible = true
        val p = m.invoke(null, arrayOf("sh", "-c", cmd), null, null) as Process
        val out = p.inputStream.bufferedReader().readText()
        val err = p.errorStream.bufferedReader().readText()
        val code = p.waitFor()
        Result(code, (out + err).trim())
    } catch (e: Throwable) {
        Result(-1, e.cause?.message ?: e.message ?: "erro")
    }
}
