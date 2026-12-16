package home.lumos.commonroom.engine.ambience

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.RadialGradientShader
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import coil3.compose.AsyncImage
import home.lumos.commonroom.R
import home.lumos.commonroom.core.data.Scene
import home.lumos.commonroom.core.design.rememberNow
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

enum class DayPart { DAY, EVENING, NIGHT }

fun dayPart(hour: Int): DayPart = when (hour) {
    in 7..15 -> DayPart.DAY
    in 16..18 -> DayPart.EVENING
    else -> DayPart.NIGHT
}

/** The Common Room follows the light outside. */
fun artwork(part: DayPart): Int = when (part) {
    DayPart.DAY -> R.drawable.home_day
    DayPart.EVENING -> R.drawable.home_evening
    DayPart.NIGHT -> R.drawable.home_night
}

/** Flame position and height as fractions of the screen, taken from artwork/reference/home-night.png, clear of the date. */
private data class Candle(val x: Float, val y: Float, val height: Float, val phase: Float)

private val candles = listOf(
    117 to 365 to 92, 177 to 312 to 92, 566 to 297 to 85, 752 to 222 to 108, 769 to 418 to 68, 794 to 393 to 74,
    985 to 60 to 124, 935 to 437 to 60, 997 to 258 to 98, 1470 to 155 to 122, 1522 to 420 to 70, 1606 to 440 to 65,
    1617 to 258 to 98, 1753 to 441 to 73, 1823 to 70 to 124, 1857 to 308 to 86, 1884 to 437 to 50, 1991 to 170 to 116,
    2117 to 370 to 85, 2244 to 176 to 110, 2283 to 362 to 75,
).mapIndexed { i, (p, h) -> Candle(p.first / 2576f, p.second / 1449f, h / 1449f, i * 1.7f) }.sortedBy { it.height }

private data class Mote(val x: Float, val y: Float, val speed: Float, val size: Float, val phase: Float)

@Composable
fun SceneBackdrop(scene: Scene?, reducedMotion: Boolean, modifier: Modifier = Modifier) {
    val time = remember { mutableFloatStateOf(0f) }
    if (!reducedMotion) {
        // About 30 updates a second, and only while the window is visible. Read in the draw phase only.
        LaunchedEffect(Unit) {
            val start = withFrameNanos { it }
            var last = 0L
            while (true) withFrameNanos { now ->
                if (now - last >= 32_000_000L) { last = now; time.floatValue = (now - start) / 1e9f }
            }
        }
    }
    val glow = remember { glowSprite() }
    val candle = ImageBitmap.imageResource(R.drawable.candle)
    val part = dayPart(rememberNow().hour)
    val shown = scene?.let { it.id to artwork(part) }
    Crossfade(shown, modifier.fillMaxSize(), if (reducedMotion) snap() else tween(1200), label = "scene") { s ->
        if (s == null) return@Crossfade
        val (id, image) = s
        val indoors = id == "common_room"
        Box(Modifier.fillMaxSize()) {
            AsyncImage(
                image, null,
                Modifier.fillMaxSize().graphicsLayer {
                    // A slow breath, so a still painting never rests on the same pixels.
                    val z = 1.02f + 0.015f * sin(time.floatValue * 2 * PI.toFloat() / 90f)
                    scaleX = z; scaleY = z
                },
                contentScale = ContentScale.Crop,
            )
            Atmosphere(id, time, glow, if (indoors) candle else null)
        }
    }
}

@Composable
private fun Atmosphere(id: String, time: FloatState, glow: ImageBitmap, candle: ImageBitmap?) {
    val motes = remember(id) {
        val r = Random(id.hashCode())
        List(22) { Mote(r.nextFloat(), r.nextFloat(), 0.012f + r.nextFloat() * 0.03f, 0.6f + r.nextFloat() * 1.3f, r.nextFloat() * 6.28f) }
    }
    val moteColor = when (id) {
        "castle_grounds", "astronomy_tower" -> Color(0xFFD5E2FF)
        "enchanted_forest" -> Color(0xFFD4F0A0)
        else -> Color(0xFFFFB45A)
    }
    Canvas(Modifier.fillMaxSize()) {
        val t = time.floatValue
        if (candle != null) {
            // Firelight breathing over the hearth in the painting.
            val f = 0.7f + 0.16f * sin(t * 5.1f) * sin(t * 2.3f) + 0.08f * sin(t * 11f)
            sprite(glow, Offset(size.width * 0.795f, size.height * 0.65f), size.width * 0.17f, Color(0xFFFF8A2B), 0.42f * f)
        }
        motes.forEach { m ->
            val y = 1f - (m.y + t * m.speed) % 1f
            val a = (0.35f + 0.35f * sin(t * 1.7f + m.phase)) * (y * 1.4f).coerceAtMost(1f)
            sprite(glow, Offset((m.x + 0.02f * sin(t * 0.5f + m.phase)) * size.width, y * size.height), m.size * 5 * density, moteColor, a)
        }
        if (candle != null) candles.forEach { floatingCandle(candle, glow, it, t) }
    }
}

/** The supplied candle image. Only its flame, the top fifth of the picture, stretches as it flickers. */
private fun DrawScope.floatingCandle(image: ImageBitmap, glow: ImageBitmap, c: Candle, t: Float) {
    val h = c.height * size.height
    val w = h * image.width / image.height
    val flame = (image.height * FLAME).toInt()
    val flameHeight = h * FLAME
    val x = c.x * size.width
    val top = c.y * size.height + sin(t * 0.7f + c.phase) * h * 0.06f
    val flicker = 1f + 0.10f * sin(t * 9f + c.phase * 3) * sin(t * 4.3f + c.phase)
    val light = Offset(x, top + flameHeight * 0.6f)
    sprite(glow, light, h * 0.85f * flicker, Color(0xFFFF9E3D), 0.5f)
    drawImage(
        image, IntOffset(0, flame), IntSize(image.width, image.height - flame),
        IntOffset((x - w / 2).toInt(), (top + flameHeight).toInt()), IntSize(w.toInt(), (h - flameHeight).toInt()),
    )
    val stretched = flameHeight * flicker
    drawImage(
        image, IntOffset.Zero, IntSize(image.width, flame),
        IntOffset((x - w / 2).toInt(), (top + flameHeight - stretched).toInt()), IntSize(w.toInt(), stretched.toInt() + 1),
    )
    sprite(glow, light, h * 0.2f, Color(0xFFFFE0A0), 0.75f)
}

/** One soft white disc, tinted and reused for every light, so no gradients are built per frame. */
internal fun glowSprite(): ImageBitmap = ImageBitmap(SPRITE, SPRITE).also {
    val r = SPRITE / 2f
    Canvas(it).drawCircle(
        Offset(r, r), r,
        Paint().apply {
            shader = RadialGradientShader(
                Offset(r, r), r,
                listOf(Color.White, Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.12f), Color.Transparent),
                listOf(0f, 0.25f, 0.6f, 1f),
            )
        },
    )
}

internal fun DrawScope.sprite(glow: ImageBitmap, centre: Offset, radius: Float, tint: Color, alpha: Float) = drawImage(
    glow, IntOffset.Zero, IntSize(SPRITE, SPRITE),
    IntOffset((centre.x - radius).toInt(), (centre.y - radius).toInt()), IntSize((radius * 2).toInt(), (radius * 2).toInt()),
    alpha = alpha.coerceIn(0f, 1f), colorFilter = ColorFilter.tint(tint), blendMode = BlendMode.Plus,
)

private const val SPRITE = 128
private const val FLAME = 0.19f
