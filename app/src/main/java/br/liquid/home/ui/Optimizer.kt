package br.liquid.home.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.liquid.home.Candidate
import br.liquid.home.Cleaner
import br.liquid.home.LauncherState
import br.liquid.home.Overlay
import br.liquid.home.Prefs
import br.liquid.home.Repo
import br.liquid.home.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Good = Color(0xFF9FE6C0)
private val Warn = Color(0xFFFFC58A)

/** Tela "Otimizar TV": tira a tela da Marson e os apps de anúncio com um botão. */
@Composable
fun OptimizerPanel(state: LauncherState) {
    AnimatedVisibility(
        visible = state.overlay == Overlay.Optimizer,
        modifier = Modifier.fillMaxSize(),
        enter = fadeIn(tween(350)) + scaleIn(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow), initialScale = 0.94f),
        exit = fadeOut(tween(250)) + scaleOut(tween(250), targetScale = 0.96f),
    ) {
        OptimizerContent(state)
    }
}

@Composable
private fun OptimizerContent(state: LauncherState) {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    val scope = rememberCoroutineScope()

    var status by remember { mutableStateOf(Shell.status(ctx)) }
    var candidates by remember { mutableStateOf<List<Candidate>?>(null) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var busy by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    fun rescan(resetSelection: Boolean) {
        scope.launch {
            val list = withContext(Dispatchers.IO) { Cleaner.scan(ctx, prefs.disabledByUs) }
            candidates = list
            if (resetSelection) selected = list.filter { it.recommended && it.enabled }.map { it.pkg }.toSet()
            else selected = selected.filter { p -> list.any { it.pkg == p && it.enabled } }.toSet()
        }
    }

    LaunchedEffect(Unit) {
        rescan(true)
        while (true) {
            status = Shell.status(ctx)
            delay(1500)
        }
    }

    fun optimize() {
        val pkgs = candidates.orEmpty().filter { it.enabled && it.pkg in selected }.map { it.pkg }
        scope.launch {
            busy = "Começando…"
            val (ok, fail) = withContext(Dispatchers.IO) {
                Cleaner.optimize(ctx, pkgs) { msg -> scope.launch { busy = msg } }
            }
            prefs.disabledByUs = prefs.disabledByUs + ok
            busy = null
            message = buildString {
                append("Pronto! ${ok.size} app(s) desativado(s). O Liquid Home agora é a tela inicial.")
                if (fail.isNotEmpty()) append(" ${fail.size} não puderam ser desativados (o sistema não deixou).")
            }
            rescan(false)
            state.reload()
        }
    }

    fun restoreAll() {
        val pkgs = prefs.disabledByUs
        if (pkgs.isEmpty()) {
            message = "Nada para restaurar."
            return
        }
        scope.launch {
            busy = "Restaurando…"
            val n = withContext(Dispatchers.IO) { Cleaner.restore(pkgs) { msg -> scope.launch { busy = msg } } }
            prefs.disabledByUs = emptySet()
            busy = null
            message = "$n app(s) reativado(s). A tela da Marson voltou a funcionar."
            rescan(true)
            state.reload()
        }
    }

    fun reenable(pkg: String) {
        if (status != Shell.Status.READY) return
        scope.launch {
            withContext(Dispatchers.IO) { Shell.run("pm enable $pkg") }
            prefs.disabledByUs = prefs.disabledByUs - pkg
            rescan(false)
            state.reload()
        }
    }

    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(160)
        try { first.requestFocus() } catch (_: Exception) { }
    }

    Row(
        Modifier
            .fillMaxSize()
            .padding(20.dp)
            .glass(RoundedCornerShape(30.dp), 0.15f)
            .padding(28.dp),
        horizontalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        // Coluna da esquerda: explicação, estado e botões
        Column(Modifier.width(330.dp).fillMaxHeight()) {
            T("Otimizar TV", 30.sp, weight = FontWeight.SemiBold, spacing = (-0.5).sp)
            Spacer(Modifier.height(6.dp))
            T(
                "Desativa a tela inicial da Marson e os apps de anúncio, e deixa o Liquid Home como tela inicial. Nada é apagado: \"Restaurar tudo\" desfaz.",
                12.sp, color = InkSoft, lines = 4,
            )
            Spacer(Modifier.height(16.dp))

            val (title, detail, color) = when (status) {
                Shell.Status.READY -> Triple("Pronto para otimizar", "Shizuku conectado.", Good)
                Shell.Status.NO_PERMISSION -> Triple("Falta permitir", "Aperte \"Permitir acesso\" e confirme na janela do Shizuku.", Warn)
                Shell.Status.NOT_RUNNING -> Triple("Shizuku desligado", "Abra o Shizuku e inicie ele (veja o LEIA-ME).", Warn)
                Shell.Status.NOT_INSTALLED -> Triple("Falta o app Shizuku", "Instale o Shizuku na TV (veja o LEIA-ME) e volte aqui.", Warn)
            }
            Row(
                Modifier.fillMaxWidth().glass(RoundedCornerShape(16.dp), 0.2f).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                Column {
                    T(title, 14.sp, weight = FontWeight.SemiBold)
                    T(detail, 11.sp, color = InkSoft, lines = 2)
                }
            }
            Spacer(Modifier.height(16.dp))

            val count = candidates.orEmpty().count { it.enabled && it.pkg in selected }
            val primaryLabel = when (status) {
                Shell.Status.READY -> if (busy != null) "Otimizando…" else "Otimizar agora ($count apps)"
                Shell.Status.NO_PERMISSION -> "Permitir acesso"
                Shell.Status.NOT_RUNNING -> "Abrir Shizuku"
                Shell.Status.NOT_INSTALLED -> "Instale o Shizuku primeiro"
            }
            GlassButton(primaryLabel, primary = true, modifier = Modifier.focusRequester(first)) {
                if (busy != null) return@GlassButton
                when (status) {
                    Shell.Status.READY -> optimize()
                    Shell.Status.NO_PERMISSION -> Shell.requestPermission()
                    Shell.Status.NOT_RUNNING -> Shell.openShizuku(ctx)
                    Shell.Status.NOT_INSTALLED -> Repo.toast(ctx, "Instale o app Shizuku na TV primeiro")
                }
            }
            Spacer(Modifier.height(8.dp))
            GlassButton("Restaurar tudo") {
                if (busy != null) return@GlassButton
                if (status == Shell.Status.READY) restoreAll() else Repo.toast(ctx, "O Shizuku precisa estar pronto para restaurar")
            }
            Spacer(Modifier.height(8.dp))
            GlassButton("Configurações do Android") { state.openSettings() }

            Spacer(Modifier.height(14.dp))
            val note = busy ?: message
            if (note != null) T(note, 12.sp, color = if (busy != null) Ink else Good, lines = 4)
        }

        // Coluna da direita: o que vai ser desativado
        Column(Modifier.weight(1f).fillMaxHeight()) {
            T("O que será desativado", 14.sp, weight = FontWeight.SemiBold)
            T("OK marca ou desmarca. Itens do sistema essencial (imagem, HDMI, Wi-Fi, controle) nunca aparecem aqui.", 11.sp, color = InkSoft, lines = 2)
            Spacer(Modifier.height(10.dp))
            val list = candidates
            when {
                list == null -> T("Procurando apps…", 13.sp, color = InkSoft)
                list.isEmpty() -> T("Nenhum app de fábrica encontrado para desativar.", 13.sp, color = InkSoft)
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(list, key = { it.pkg }) { c ->
                        CandidateRow(
                            c = c,
                            checked = c.pkg in selected,
                            onClick = {
                                if (!c.enabled) reenable(c.pkg)
                                else selected = if (c.pkg in selected) selected - c.pkg else selected + c.pkg
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassButton(label: String, primary: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val f by animateFloatAsState(
        if (focused) 1f else 0f,
        spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "btn",
    )
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .onFocusChanged { focused = it.isFocused }
            .tvClickable(onClick = onClick)
            .graphicsLayer {
                scaleX = 1f + 0.04f * f
                scaleY = 1f + 0.04f * f
            }
            .fillMaxWidth()
            .height(46.dp)
            .then(
                if (primary) Modifier.clip(shape).background(Accent.copy(alpha = 0.75f + 0.25f * f))
                else Modifier.glass(shape, f),
            )
            .border(1.5.dp, (if (primary) Color.White else Accent).copy(alpha = f), shape)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        T(label, 15.sp, weight = FontWeight.SemiBold, color = if (primary) Color(0xFF0A0C10) else Ink)
    }
}

@Composable
private fun CandidateRow(c: Candidate, checked: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val f by animateFloatAsState(if (focused) 1f else 0f, tween(240), label = "cand")
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .onFocusChanged { focused = it.isFocused }
            .tvClickable(onClick = onClick)
            .fillMaxWidth()
            .height(50.dp)
            .then(if (f > 0.01f) Modifier.glass(shape, f) else Modifier)
            .border(1.5.dp, Accent.copy(alpha = f), shape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Caixinha de marcar
        Box(
            Modifier
                .size(20.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (checked && c.enabled) Accent else Color.White.copy(alpha = 0.10f))
                .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (checked && c.enabled) T("✓", 13.sp, weight = FontWeight.Bold, color = Color(0xFF0A0C10))
        }
        Column(Modifier.weight(1f)) {
            T(c.label, 14.sp, weight = FontWeight.Medium)
            T("${c.reason}  ·  ${c.pkg}", 10.sp, color = InkSoft)
        }
        if (!c.enabled) {
            T("Desativado · OK reativa", 11.sp, weight = FontWeight.SemiBold, color = Good)
        } else if (c.recommended) {
            T("Recomendado", 11.sp, weight = FontWeight.SemiBold, color = Warn)
        }
    }
}
