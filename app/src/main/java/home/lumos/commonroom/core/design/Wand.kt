package home.lumos.commonroom.core.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import home.lumos.commonroom.engine.ambience.glowSprite

/** Remembers what is chosen, so a press of OK can send its light there. */
class Wand {
    internal var target: () -> Rect? = { null }
    internal var cast by mutableStateOf<Cast?>(null)
    internal var count = 0
        private set

    internal class Cast(val on: Rect?, val id: Int)

    fun cast() { cast = Cast(target(), count++) }
}

val LocalWand = staticCompositionLocalOf { Wand() }

/** Put this before whatever takes the focus. */
@Composable
fun Modifier.wandTarget(): Modifier {
    val wand = LocalWand.current
    val place = remember { arrayOfNulls<LayoutCoordinates>(1) }
    return onGloballyPositioned { place[0] = it }.onFocusChanged {
        if (it.hasFocus) wand.target = { place[0]?.takeIf { c -> c.isAttached }?.boundsInRoot() }
    }
}

/** Watches for OK without taking it away from the screen underneath. */
fun Modifier.castOnOk(wand: Wand, enabled: Boolean) = onPreviewKeyEvent {
    if (enabled && it.type == KeyEventType.KeyDown && it.nativeKeyEvent.repeatCount == 0 && (it.key == Key.DirectionCenter || it.key == Key.Enter)) wand.cast()
    false
}

/**
 * The chosen thing glows for a moment, like a candle catching, in its own shape and place. Nothing flies, bursts or sparkles:
 * those were tried and felt like a toy. One small reused image, two draws a frame, and nothing running in between.
 */
@Composable
fun WandLight(wand: Wand, screen: Any) {
    // The light belongs to the screen it was cast on, and goes out in the same frame as that screen.
    val before = remember(screen) { wand.count }
    val cast = wand.cast?.takeIf { it.id >= before } ?: return
    key(cast.id) {
        val time = remember { mutableFloatStateOf(0f) }
        val glow = remember { glowSprite() }
        LaunchedEffect(Unit) {
            val start = withFrameNanos { it }
            while (time.floatValue < 1f) withFrameNanos { time.floatValue = ((it - start) / LASTS).coerceAtMost(1f) }
            if (wand.cast === cast) wand.cast = null
        }
        Canvas(Modifier.fillMaxSize()) {
            val t = time.floatValue
            val on = cast.on ?: return@Canvas
            val light = if (t < PEAK) 0.5f + 0.5f * t / PEAK else (1f - (t - PEAK) / (1f - PEAK)).let { it * it }
            glow(glow, on, 1.7f + 0.2f * t, Amber, 0.75f * light)
            glow(glow, on, 1.0f, Cream, 0.4f * light)
        }
    }
}

/** A soft light in the proportions of [on], [spread] times as large. It adds to what is behind it, as real light does. */
private fun DrawScope.glow(glow: ImageBitmap, on: Rect, spread: Float, color: Color, alpha: Float) {
    // Long rows would otherwise get a flat smear, small symbols hardly anything.
    val w = on.width.coerceAtLeast(60 * density) * spread
    val h = on.height.coerceAtLeast(60 * density) * spread
    drawImage(
        glow, dstOffset = IntOffset((on.center.x - w / 2).toInt(), (on.center.y - h / 2).toInt()), dstSize = IntSize(w.toInt(), h.toInt()),
        alpha = alpha.coerceIn(0f, 1f), colorFilter = ColorFilter.tint(color), blendMode = BlendMode.Plus,
    )
}

private val Amber = Color(0xFFFFB347)
private val Cream = Color(0xFFFFE9C2)
private const val PEAK = 0.22f
private const val LASTS = 320e6f
