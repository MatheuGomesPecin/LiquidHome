package br.liquid.home.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.liquid.home.HomeItem
import br.liquid.home.LauncherState
import br.liquid.home.NetState
import br.liquid.home.Overlay
import br.liquid.home.R
import br.liquid.home.Repo
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val PT = Locale("pt", "BR")

/** Tela inicial inteira. Tamanhos pensados para uma tela de 960 x 540 dp. */
@Composable
fun HomeScreen(state: LauncherState) {
    val items = state.homeItems
    val focused = items.firstOrNull { it.id == state.focusedId } ?: items.first()
    val overlay = state.overlay
    val open = overlay != Overlay.None
    val requesters = remember { mutableMapOf<String, FocusRequester>() }

    val homeAlpha by animateFloatAsState(if (open) 0f else 1f, tween(450), label = "homeAlpha")
    val rowShift by animateDpAsState(
        if (open) 170.dp else 0.dp,
        spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow),
        label = "rowShift",
    )
    val orbShift by animateDpAsState(
        if (overlay is Overlay.Detail) (-40).dp else 0.dp,
        spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow),
        label = "orbShift",
    )
    val orbScale by animateFloatAsState(
        when (overlay) {
            is Overlay.Detail -> 1.12f
            Overlay.None -> 1f
            else -> 0.9f
        },
        spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow),
        label = "orbScale",
    )
    val orbAlpha by animateFloatAsState(if (overlay is Overlay.Detail || !open) 1f else 0f, tween(400), label = "orbAlpha")

    // Volta o foco para o item certo sempre que uma camada fecha (ou ao abrir o app).
    LaunchedEffect(open, state.loaded) {
        if (!open && state.loaded) {
            delay(80)
            val fr = requesters[state.focusedId] ?: requesters[LauncherState.SLOT_PC]
            try { fr?.requestFocus() } catch (_: Exception) { }
        }
    }

    Box(Modifier.fillMaxSize()) {
        LiquidBackground(if (overlay == Overlay.Drawer) Color(0xFF26414F) else focused.color)

        // Relógio
        Box(
            Modifier
                .padding(start = 44.dp, top = 28.dp)
                .graphicsLayer {
                    alpha = homeAlpha
                    translationY = (1f - homeAlpha) * -30f
                },
        ) { Clock() }

        StatusPill(state, Modifier.align(Alignment.TopEnd).padding(top = 28.dp, end = 44.dp), canFocus = !open)

        // Título grande do item em foco
        Box(
            Modifier
                .padding(start = 44.dp, top = 196.dp)
                .width(480.dp)
                .alpha(homeAlpha),
        ) {
            AnimatedContent(
                targetState = focused,
                transitionSpec = {
                    (fadeIn(tween(520)) + slideInHorizontally(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow)) { it / 10 }) togetherWith
                        (fadeOut(tween(260)) + slideOutHorizontally(tween(320)) { -it / 12 })
                },
                contentKey = { it.id },
                label = "hero",
            ) { item -> Hero(state, item) }
        }

        // Cartão de vidro à direita com o ícone grande
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(top = 112.dp, end = 60.dp)
                .graphicsLayer {
                    translationX = orbShift.toPx()
                    scaleX = orbScale
                    scaleY = orbScale
                    alpha = orbAlpha
                }
                .size(280.dp, 230.dp)
                .glass(RoundedCornerShape(36.dp), 0.4f),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = focused,
                transitionSpec = {
                    (fadeIn(tween(420)) + scaleIn(spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow), initialScale = 0.78f)) togetherWith
                        (fadeOut(tween(220)) + scaleOut(tween(260), targetScale = 1.1f))
                },
                contentKey = { it.id },
                label = "orb",
            ) { item -> BigIcon(item) }
        }

        // Fileira de entradas e apps
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(bottom = 26.dp)
                .offset(y = rowShift)
                .alpha(homeAlpha),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 44.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                T("Entradas e aplicativos", 14.sp, weight = FontWeight.SemiBold)
                T("OK abre  ·  segure OK para opções", 10.sp, color = InkSoft)
            }
            val listState = rememberLazyListState()
            LazyRow(
                state = listState,
                contentPadding = PaddingValues(horizontal = 44.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(items, key = { it.id }) { item ->
                    val fr = requesters.getOrPut(item.id) { FocusRequester() }
                    HomeTile(
                        state = state,
                        item = item,
                        isFocused = item.id == state.focusedId,
                        modifier = Modifier
                            .focusRequester(fr)
                            .focusProperties { canFocus = !open }
                            .onFocusChanged { if (it.isFocused) state.focusedId = item.id },
                        onClick = { state.activate(item) },
                        onLong = {
                            if (item is HomeItem.AllApps) state.overlay = Overlay.Drawer
                            else state.overlay = Overlay.Detail(item.id)
                        },
                    )
                }
            }
        }

        DetailPanel(state)
        Drawer(state)
        Picker(state)
        OptimizerPanel(state)
    }
}

@Composable
private fun Clock() {
    val now by produceState(Date()) {
        while (true) {
            value = Date()
            delay(1000 - System.currentTimeMillis() % 1000)
        }
    }
    val hh = SimpleDateFormat("HH", PT).format(now)
    val mm = SimpleDateFormat("mm", PT).format(now)
    val hour = SimpleDateFormat("H", PT).format(now).toInt()
    val greeting = if (hour < 12) "Bom dia" else if (hour < 18) "Boa tarde" else "Boa noite"
    val date = SimpleDateFormat("EEEE, d 'de' MMMM", PT).format(now).replaceFirstChar { it.uppercase() }
    val blink by animateFloatAsState(
        if ((now.time / 1000) % 2 == 0L) 1f else 0.35f,
        tween(900, easing = FastOutSlowInEasing),
        label = "colon",
    )
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            T(hh, 66.sp, weight = FontWeight.Light, spacing = (-2).sp)
            T(":", 66.sp, weight = FontWeight.Light, modifier = Modifier.alpha(blink))
            T(mm, 66.sp, weight = FontWeight.Light, spacing = (-2).sp)
        }
        T("$greeting · $date", 14.sp, color = InkSoft)
    }
}

@Composable
private fun StatusPill(state: LauncherState, modifier: Modifier, canFocus: Boolean) {
    val ctx = LocalContext.current
    val net by produceState(NetState.OFFLINE) {
        while (true) {
            value = Repo.netState(ctx)
            delay(5000)
        }
    }
    var focused by remember { mutableStateOf(false) }
    val glow by animateFloatAsState(if (focused) 1f else 0f, tween(300), label = "pill")
    Row(
        modifier
            .graphicsLayer {
                scaleX = 1f + 0.06f * glow
                scaleY = 1f + 0.06f * glow
            }
            .glass(CircleShape, glow)
            .then(if (focused) Modifier.border(1.5.dp, Accent, CircleShape) else Modifier)
            .focusProperties { this.canFocus = canFocus }
            .onFocusChanged { focused = it.isFocused }
            .tvClickable(onClick = { state.overlay = Overlay.Optimizer })
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val icon = when (net) {
            NetState.WIFI -> R.drawable.ic_wifi
            NetState.ETHERNET -> R.drawable.ic_ethernet
            NetState.OFFLINE -> R.drawable.ic_offline
        }
        Image(painterResource(icon), null, Modifier.size(14.dp), colorFilter = ColorFilter.tint(Ink))
        T(if (net == NetState.OFFLINE) "Sem internet" else "Conectado", 11.sp, weight = FontWeight.Medium)
        T("·  Ajustes", 11.sp, weight = FontWeight.Medium, color = InkSoft)
        Image(painterResource(R.drawable.ic_settings), "Configurações", Modifier.size(14.dp), colorFilter = ColorFilter.tint(Ink))
    }
}

@Composable
private fun Hero(state: LauncherState, item: HomeItem) {
    val kind: String
    val sub: String
    when (item) {
        is HomeItem.Slot -> {
            kind = "ATALHO  ·  ${state.slotLabel(item.id).uppercase()}"
            sub = "OK para trocar de entrada"
        }
        is HomeItem.App -> {
            kind = "APLICATIVO"
            sub = "OK para abrir"
        }
        is HomeItem.AllApps -> {
            kind = "BIBLIOTECA"
            sub = "${item.count} apps instalados"
        }
    }
    Column {
        T(kind, 11.sp, weight = FontWeight.SemiBold, color = InkSoft, spacing = 0.6.sp)
        Spacer(Modifier.height(4.dp))
        T(item.name, 52.sp, weight = FontWeight.SemiBold, spacing = (-1.5).sp)
        Spacer(Modifier.height(6.dp))
        T(sub, 14.sp, color = InkSoft)
    }
}

@Composable
private fun BigIcon(item: HomeItem) {
    when (item) {
        is HomeItem.Slot -> Image(painterResource(item.iconRes), null, Modifier.size(120.dp), colorFilter = ColorFilter.tint(Ink))
        is HomeItem.AllApps -> Image(painterResource(R.drawable.ic_grid), null, Modifier.size(110.dp), colorFilter = ColorFilter.tint(Ink))
        is HomeItem.App -> Image(item.app.icon, null, Modifier.size(120.dp).clip(RoundedCornerShape(28.dp)))
    }
}

@Composable
private fun HomeTile(
    state: LauncherState,
    item: HomeItem,
    isFocused: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
    onLong: () -> Unit,
) {
    val lift by animateFloatAsState(
        if (isFocused) 1f else 0f,
        spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
        label = "lift",
    )
    val sheen = remember { Animatable(0f) }
    LaunchedEffect(isFocused) {
        if (isFocused) {
            sheen.snapTo(0f)
            sheen.animateTo(1f, tween(1300, easing = FastOutSlowInEasing))
        } else {
            sheen.snapTo(0f)
        }
    }
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier
            .tvClickable(onClick = onClick, onLongClick = onLong)
            .graphicsLayer {
                val s = 1f + 0.12f * lift
                scaleX = s
                scaleY = s
                translationY = -8.dp.toPx() * lift
            }
            .size(92.dp),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .glass(shape, lift)
                .sheen(sheen.value)
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(item.color.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) {
                when (item) {
                    is HomeItem.App -> Image(item.app.icon, null, Modifier.fillMaxSize())
                    is HomeItem.Slot -> Image(painterResource(item.iconRes), null, Modifier.size(18.dp), colorFilter = ColorFilter.tint(Ink))
                    is HomeItem.AllApps -> Image(painterResource(R.drawable.ic_grid), null, Modifier.size(16.dp), colorFilter = ColorFilter.tint(Ink))
                }
            }
            T(item.name, 11.sp, weight = FontWeight.SemiBold)
        }
        // Anel de foco
        Box(
            Modifier
                .fillMaxSize()
                .alpha(lift)
                .border(2.dp, Accent, shape),
        )
    }
}
