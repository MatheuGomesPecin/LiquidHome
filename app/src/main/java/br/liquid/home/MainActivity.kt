package br.liquid.home

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.core.content.ContextCompat
import br.liquid.home.ui.HomeScreen
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val scope = MainScope()
    private lateinit var state: LauncherState

    /** Recarrega a lista quando um app é instalado, atualizado ou removido. */
    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            scope.launch { state.reload() }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        state = LauncherState(applicationContext)

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(this, packageReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)

        scope.launch { state.reload() }

        setContent {
            // Desenha tudo numa "tela" de 960 x 540 dp, em qualquer resolução (HD, Full HD ou 4K).
            val metrics = resources.displayMetrics
            val widthPx = maxOf(metrics.widthPixels, metrics.heightPixels)
            CompositionLocalProvider(LocalDensity provides Density(widthPx / 960f, 1f)) {
                // Como é a tela inicial, o botão Voltar só fecha painéis abertos.
                BackHandler(enabled = true) {
                    if (state.overlay != Overlay.None) state.close()
                }
                HomeScreen(state)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Entradas HDMI podem mudar (ex.: um aparelho foi ligado).
        scope.launch { state.reloadInputs() }
    }

    /** Apertar o botão Home com o launcher aberto volta ao início. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (Intent.ACTION_MAIN == intent.action) {
            state.close()
        }
    }

    override fun onDestroy() {
        try { unregisterReceiver(packageReceiver) } catch (_: Exception) { }
        scope.cancel()
        super.onDestroy()
    }
}
