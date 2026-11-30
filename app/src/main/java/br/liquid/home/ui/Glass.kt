package br.liquid.home.ui

import android.view.KeyEvent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Ink = Color(0xFFF6F7F9)
val InkSoft = Color(0xC7F6F7F9)
val Base = Color(0xFF07080C)
val Accent = Color(0xFF9CC8FF)

/**
 * Vidro líquido: corpo translúcido com degradê, borda clara que imita o reflexo
 * nas quinas (como no iOS) e intensidade que sobe quando o item está em foco.
 */
fun Modifier.glass(shape: Shape, strength: Float = 0f): Modifier = this
    .clip(shape)
    .background(
        Brush.linearGradient(
            0f to Color.White.copy(alpha = 0.20f + 0.14f * strength),
            0.40f to Color.White.copy(alpha = 0.07f + 0.08f * strength),
            0.62f to Color.White.copy(alpha = 0.04f + 0.06f * strength),
            1f to Color.White.copy(alpha = 0.13f + 0.10f * strength),
        ),
        shape,
    )
    .border(
        1.dp,
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.70f),
                Color.White.copy(alpha = 0.10f),
                Color.White.copy(alpha = 0.10f),
                Color.White.copy(alpha = 0.38f),
            ),
        ),
        shape,
    )

/** Faixa de brilho que atravessa o vidro (progress de 0 a 1). */
fun Modifier.sheen(progress: Float): Modifier = drawWithContent {
    drawContent()
    if (progress > 0f && progress < 1f) {
        val band = size.width * 0.45f
        val x = -band + progress * (size.width + band * 2)
        drawRect(
            Brush.linearGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = 0.22f), Color.Transparent),
                start = Offset(x - band / 2, 0f),
                end = Offset(x + band / 2, size.height),
            ),
        )
    }
}

private val OK_KEYS = setOf(
    KeyEvent.KEYCODE_DPAD_CENTER,
    KeyEvent.KEYCODE_ENTER,
    KeyEvent.KEYCODE_NUMPAD_ENTER,
    KeyEvent.KEYCODE_BUTTON_A,
)

/**
 * Clique para controle remoto: OK = clique, segurar OK ou botão Menu = clique longo.
 * Também funciona com mouse/air mouse. Já deixa o item focável (coloque
 * focusRequester / onFocusChanged ANTES dele na cadeia).
 */
fun Modifier.tvClickable(onClick: () -> Unit, onLongClick: (() -> Unit)? = null): Modifier = composed {
    val click by rememberUpdatedState(onClick)
    val long by rememberUpdatedState(onLongClick)
    var downAt by remember { mutableLongStateOf(0L) }
    var longFired by remember { mutableStateOf(false) }
    var armed by remember { mutableStateOf(false) }
    this
        .onPreviewKeyEvent { e ->
            val k = e.nativeKeyEvent
            when {
                k.keyCode == KeyEvent.KEYCODE_MENU -> {
                    val l = long ?: return@onPreviewKeyEvent false
                    if (k.action == KeyEvent.ACTION_UP) l()
                    true
                }
                k.keyCode !in OK_KEYS -> false
                k.action == KeyEvent.ACTION_DOWN -> {
                    if (k.repeatCount == 0) {
                        downAt = k.eventTime
                        longFired = false
                        armed = true
                    } else if (armed && !longFired && long != null && k.eventTime - downAt > 550) {
                        longFired = true
                        long?.invoke()
                    }
                    true
                }
                k.action == KeyEvent.ACTION_UP -> {
                    if (armed && !longFired) click()
                    armed = false
                    true
                }
                else -> false
            }
        }
        .pointerInput(Unit) {
            detectTapGestures(
                onTap = { click() },
                onLongPress = { long?.invoke() },
            )
        }
        .focusable()
}

/** Fundo com cores que acompanham o item em foco e se movem bem devagar. */
@Composable
fun LiquidBackground(color: Color) {
    val deep = lerp(color, Base, 0.42f)
    val c1 by animateColorAsState(deep, tween(1400), label = "bg1")
    val c2 by animateColorAsState(shiftHue(deep, 38f), tween(1600), label = "bg2")
    val c3 by animateColorAsState(shiftHue(deep, -30f), tween(1800), label = "bg3")
    val drift = rememberInfiniteTransition(label = "drift")
    val t by drift.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(26000, easing = LinearEasing), RepeatMode.Reverse),
        label = "t",
    )
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Base)
        fun blob(c: Color, cx: Float, cy: Float, r: Float, a: Float) {
            val center = Offset(size.width * cx, size.height * cy)
            drawCircle(
                Brush.radialGradient(listOf(c.copy(alpha = a), Color.Transparent), center, size.width * r),
                radius = size.width * r,
                center = center,
            )
        }
        blob(c1, 0.16f + 0.06f * t, 0.12f + 0.08f * t, 0.62f, 1f)
        blob(c2, 0.88f - 0.05f * t, 0.80f - 0.06f * t, 0.55f, 0.9f)
        blob(c3, 0.55f + 0.04f * t, 0.42f, 0.40f, 0.55f)
        drawRect(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Base.copy(alpha = 0.6f)))
    }
}

fun shiftHue(c: Color, deg: Float): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.RGBToHSV((c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt(), hsv)
    hsv[0] = (hsv[0] + deg + 360f) % 360f
    return Color(android.graphics.Color.HSVToColor(hsv))
}

@Composable
fun T(
    text: String,
    size: TextUnit,
    modifier: Modifier = Modifier,
    weight: FontWeight = FontWeight.Normal,
    color: Color = Ink,
    spacing: TextUnit = 0.sp,
    lines: Int = 1,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = TextStyle(color = color, fontSize = size, fontWeight = weight, letterSpacing = spacing),
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
    )
}
