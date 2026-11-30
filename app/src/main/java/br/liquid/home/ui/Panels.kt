package br.liquid.home.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.liquid.home.AppInfo
import br.liquid.home.HomeItem
import br.liquid.home.LauncherState
import br.liquid.home.Overlay
import br.liquid.home.R
import br.liquid.home.SlotTarget
import kotlinx.coroutines.delay

private class Action(val label: String, val run: () -> Unit)

private fun focusSoon(fr: FocusRequester): suspend () -> Unit = {
    delay(140)
    try { fr.requestFocus() } catch (_: Exception) { }
}

// ───────────────────────── Painel de opções (desliza da esquerda) ─────────────────────────

@Composable
fun DetailPanel(state: LauncherState) {
    val ov = state.overlay
    var lastId by remember { mutableStateOf<String?>(null) }
    val currentId = (ov as? Overlay.Detail)?.id
    SideEffect { if (currentId != null) lastId = currentId }
    val shownId = currentId ?: lastId

    AnimatedVisibility(
        visible = ov is Overlay.Detail,
        modifier = Modifier.fillMaxSize(),
        enter = slideInHorizontally(spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessLow)) { -it / 2 } + fadeIn(tween(320)),
        exit = slideOutHorizontally(tween(380)) { -it / 2 } + fadeOut(tween(300)),
    ) {
        val item = shownId?.let { state.item(it) } ?: return@AnimatedVisibility
        DetailContent(state, item)
    }
}

@Composable
private fun DetailContent(state: LauncherState, item: HomeItem) {
    val stats: List<Pair<String, String>>
    val actions: List<Action>
    val kind: String
    when (item) {
        is HomeItem.Slot -> {
            kind = "ATALHO"
            stats = listOf("Abre" to state.slotLabel(item.id), "Tipo" to state.slotKind(item.id))
            actions = listOf(
                Action("Trocar agora") { state.close(); state.openSlot(item.id) },
                Action("Escolher entrada ou app") { state.overlay = Overlay.Picker(item.id) },
                Action("Configurações da TV") { state.close(); state.openSettings() },
            )
        }
        is HomeItem.App -> {
            kind = "APLICATIVO"
            val pos = state.favorites.indexOf(item.app.pkg) + 1
            stats = listOf("Versão" to item.app.version, "Na fileira" to "${pos}º")
            actions = listOf(
                Action("Abrir") { state.close(); state.openApp(item.app) },
                Action("Mover para a esquerda") { state.move(item.app.pkg, -1); state.close() },
                Action("Mover para a direita") { state.move(item.app.pkg, 1); state.close() },
                Action("Remover da tela inicial") { state.unpin(item.app.pkg); state.close() },
                Action("Informações do app") { state.close(); state.openAppInfo(item.app.pkg) },
            )
        }
        is HomeItem.AllApps -> {
            kind = "BIBLIOTECA"
            stats = listOf("Instalados" to "${item.count}")
            actions = listOf(Action("Ver todos os apps") { state.overlay = Overlay.Drawer })
        }
    }

    Column(
        Modifier
            .padding(20.dp)
            .width(400.dp)
            .fillMaxHeight()
            .glass(RoundedCornerShape(30.dp), 0.35f)
            .padding(horizontal = 28.dp, vertical = 26.dp),
    ) {
        T("‹  Botão Voltar para sair", 11.sp, color = InkSoft)
        Spacer(Modifier.height(24.dp))
        T(kind, 11.sp, weight = FontWeight.SemiBold, color = InkSoft, spacing = 0.6.sp)
        T(item.name, 38.sp, weight = FontWeight.SemiBold, spacing = (-1).sp)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            stats.forEach { (label, value) ->
                Column {
                    T(label, 10.sp, weight = FontWeight.Medium, color = InkSoft)
                    T(value, 17.sp, weight = FontWeight.SemiBold, modifier = Modifier.width(150.dp))
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        T("Opções", 11.sp, weight = FontWeight.SemiBold, color = InkSoft)
        Spacer(Modifier.height(8.dp))
        ActionList(actions)
    }
}

@Composable
private fun ActionList(actions: List<Action>) {
    var sel by remember { mutableIntStateOf(0) }
    val rowH = 46.dp
    val gap = 6.dp
    val y by animateDpAsState(
        (rowH + gap) * sel,
        spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "sel",
    )
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusSoon(first)() }

    Box(Modifier.fillMaxWidth()) {
        // Destaque de vidro que desliza entre as opções (como no vídeo)
        Box(
            Modifier
                .offset(y = y)
                .fillMaxWidth()
                .height(rowH)
                .glass(RoundedCornerShape(16.dp), 1f)
                .border(1.5.dp, Accent, RoundedCornerShape(16.dp)),
        )
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            actions.forEachIndexed { i, a ->
                Row(
                    Modifier
                        .then(if (i == 0) Modifier.focusRequester(first) else Modifier)
                        .onFocusChanged { if (it.isFocused) sel = i }
                        .tvClickable(onClick = a.run)
                        .fillMaxWidth()
                        .height(rowH)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    T(a.label, 15.sp, weight = FontWeight.Medium)
                    T("›", 18.sp, color = InkSoft)
                }
            }
        }
    }
}

// ───────────────────────── Todos os apps ─────────────────────────

@Composable
fun Drawer(state: LauncherState) {
    AnimatedVisibility(
        visible = state.overlay == Overlay.Drawer,
        modifier = Modifier.fillMaxSize(),
        enter = fadeIn(tween(350)) + scaleIn(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow), initialScale = 0.94f),
        exit = fadeOut(tween(250)) + scaleOut(tween(250), targetScale = 0.96f),
    ) {
        val first = remember { FocusRequester() }
        LaunchedEffect(Unit) { focusSoon(first)() }
        Column(
            Modifier
                .fillMaxSize()
                .padding(20.dp)
                .glass(RoundedCornerShape(30.dp), 0.15f)
                .padding(start = 28.dp, end = 28.dp, top = 24.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                T("Todos os apps", 30.sp, weight = FontWeight.SemiBold, spacing = (-0.5).sp)
                T("OK abre  ·  segure OK para fixar ou tirar da tela inicial", 11.sp, color = InkSoft)
            }
            if (state.apps.isEmpty()) {
                Spacer(Modifier.height(24.dp))
                T("Nenhum app encontrado.", 15.sp, color = InkSoft)
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(6),
                contentPadding = PaddingValues(vertical = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                itemsIndexed(state.apps, key = { _, a -> a.pkg }) { i, app ->
                    DrawerTile(
                        app = app,
                        pinned = state.isPinned(app.pkg),
                        modifier = if (i == 0) Modifier.focusRequester(first) else Modifier,
                        onClick = { state.close(); state.openApp(app) },
                        onLong = { state.togglePin(app.pkg) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerTile(app: AppInfo, pinned: Boolean, modifier: Modifier, onClick: () -> Unit, onLong: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val lift by animateFloatAsState(
        if (focused) 1f else 0f,
        spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
        label = "dlift",
    )
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier
            .onFocusChanged { focused = it.isFocused }
            .tvClickable(onClick = onClick, onLongClick = onLong)
            .graphicsLayer {
                scaleX = 1f + 0.08f * lift
                scaleY = 1f + 0.08f * lift
            }
            .fillMaxWidth()
            .height(100.dp)
            .glass(shape, lift)
            .border(2.dp, Accent.copy(alpha = lift), shape)
            .padding(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxSize()) {
            Image(app.icon, null, Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)))
            T(app.label, 12.sp, weight = FontWeight.SemiBold)
        }
        if (pinned) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(Accent),
            )
        }
    }
}

// ───────────────────────── Escolher o que PC / Console abrem ─────────────────────────

@Composable
fun Picker(state: LauncherState) {
    val ov = state.overlay
    var lastSlot by remember { mutableStateOf(LauncherState.SLOT_PC) }
    val current = (ov as? Overlay.Picker)?.slot
    SideEffect { if (current != null) lastSlot = current }
    val slot = current ?: lastSlot

    AnimatedVisibility(
        visible = ov is Overlay.Picker,
        modifier = Modifier.fillMaxSize(),
        enter = slideInHorizontally(spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessLow)) { it / 2 } + fadeIn(tween(320)),
        exit = slideOutHorizontally(tween(360)) { it / 2 } + fadeOut(tween(280)),
    ) {
        val first = remember { FocusRequester() }
        LaunchedEffect(Unit) { focusSoon(first)() }
        val name = if (slot == LauncherState.SLOT_PC) "Meu PC" else "Console"
        val chosen = state.slots[slot]
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
            Column(
                Modifier
                    .padding(20.dp)
                    .width(440.dp)
                    .fillMaxHeight()
                    .glass(RoundedCornerShape(30.dp), 0.35f)
                    .padding(horizontal = 24.dp, vertical = 24.dp),
            ) {
                T("O que “$name” abre?", 26.sp, weight = FontWeight.SemiBold, spacing = (-0.5).sp)
                Spacer(Modifier.height(4.dp))
                T("Escolha a entrada HDMI onde ele está ligado", 12.sp, color = InkSoft)
                Spacer(Modifier.height(14.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item { Header("Entradas da TV") }
                    if (state.inputs.isEmpty()) {
                        item {
                            T(
                                "A TV não informou nenhuma entrada. Se a Marson tiver um app de \"Fonte\" ou \"TV\", escolha ele abaixo.",
                                12.sp, color = InkSoft, lines = 3,
                                modifier = Modifier.padding(vertical = 6.dp),
                            )
                        }
                    }
                    itemsIndexed(state.inputs, key = { _, it -> "in:" + it.id }) { i, input ->
                        PickRow(
                            label = input.label,
                            selected = chosen?.type == SlotTarget.INPUT && chosen?.value == input.id,
                            modifier = if (i == 0) Modifier.focusRequester(first) else Modifier,
                            leading = { Image(painterResource(R.drawable.ic_pc), null, Modifier.size(20.dp), colorFilter = ColorFilter.tint(Ink)) },
                        ) {
                            state.setSlot(slot, SlotTarget(SlotTarget.INPUT, input.id))
                            state.close()
                        }
                    }
                    item { Header("Ou um aplicativo") }
                    itemsIndexed(state.apps, key = { _, it -> "app:" + it.pkg }) { i, app ->
                        PickRow(
                            label = app.label,
                            selected = chosen?.type == SlotTarget.APP && chosen?.value == app.pkg,
                            modifier = if (i == 0 && state.inputs.isEmpty()) Modifier.focusRequester(first) else Modifier,
                            leading = { Image(app.icon, null, Modifier.size(22.dp).clip(RoundedCornerShape(6.dp))) },
                        ) {
                            state.setSlot(slot, SlotTarget(SlotTarget.APP, app.pkg))
                            state.close()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(text: String) {
    T(text.uppercase(), 10.sp, weight = FontWeight.SemiBold, color = InkSoft, spacing = 0.6.sp,
        modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))
}

@Composable
private fun PickRow(
    label: String,
    selected: Boolean,
    modifier: Modifier,
    leading: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val f by animateFloatAsState(if (focused) 1f else 0f, tween(260), label = "pick")
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier
            .onFocusChanged { focused = it.isFocused }
            .tvClickable(onClick = onClick)
            .fillMaxWidth()
            .height(44.dp)
            .then(if (f > 0.01f) Modifier.glass(shape, f) else Modifier)
            .border(1.5.dp, Accent.copy(alpha = f), shape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        leading()
        T(label, 14.sp, weight = FontWeight.Medium, modifier = Modifier.weight(1f))
        if (selected) T("✓", 16.sp, weight = FontWeight.Bold, color = Accent)
    }
}
