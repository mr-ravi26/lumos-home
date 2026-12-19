package home.lumos.commonroom.feature.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import home.lumos.commonroom.core.data.Defaults
import home.lumos.commonroom.core.data.FamilySettings
import home.lumos.commonroom.core.design.Crest
import home.lumos.commonroom.core.design.Flourish
import home.lumos.commonroom.core.design.Palette
import home.lumos.commonroom.core.design.scripted
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The opening when the TV wakes: in the dark a warm light grows behind the crest, the crest and then the family name come up,
 * and the dark lifts to show the home page. Everything sits exactly where the home page has it, so the dark simply lifts away.
 */
@Composable
fun WakeUp(settings: FamilySettings, onDone: () -> Unit) {
    val glow = remember { Animatable(0f) }
    val crest = remember { Animatable(0f) }
    val name = remember { Animatable(0f) }
    val dark = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        // The first moments after the TV starts are busy; waiting a few frames keeps the light from jumping in.
        repeat(20) { withFrameNanos { } }
        launch { glow.animateTo(1f, tween(1_400, easing = FastOutSlowInEasing)) }
        launch { delay(250); crest.animateTo(1f, tween(1_300, easing = FastOutSlowInEasing)) }
        launch { delay(1_000); name.animateTo(1f, tween(1_000, easing = FastOutSlowInEasing)) }
        delay(2_600)
        launch { glow.animateTo(0f, tween(900)) }
        dark.animateTo(0f, tween(900, easing = LinearEasing))
        onDone()
    }
    Header(settings, glow.value, crest.value, name.value, dark.value)
}

/**
 * Goodnight: the home page darkens around the crest, "Goodnight" is written under it, then the light behind the crest goes out
 * like a candle and everything fades to black. [onDark] is called once the screen is black.
 */
@Composable
fun Goodnight(settings: FamilySettings, onDark: () -> Unit) {
    val dark = remember { Animatable(0f) }
    val glow = remember { Animatable(0f) }
    val words = remember { Animatable(0f) }
    val crest = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        launch { glow.animateTo(1f, tween(900)) }
        dark.animateTo(0.92f, tween(900, easing = FastOutSlowInEasing))
        words.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
        delay(1_200)
        // The candle goes out first, then the crest and the words fade with it.
        glow.animateTo(0f, tween(700, easing = FastOutSlowInEasing))
        launch { words.animateTo(0f, tween(1_100)) }
        crest.animateTo(0f, tween(1_100, easing = LinearEasing))
        dark.snapTo(1f)
        delay(300)
        onDark()
    }
    Header(settings, glow.value, crest.value, crest.value, dark.value, goodnight = words.value)
}

@Composable
private fun Header(settings: FamilySettings, glow: Float, crest: Float, name: Float, dark: Float, goodnight: Float = 0f) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dark))) {
        // The same place and sizes as the home page's header.
        Column(Modifier.align(Alignment.TopCenter).padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            // The glow is drawn behind the crest without taking any room, so everything lines up with the home page underneath.
            Crest(
                Modifier.height(146.dp)
                    .drawBehind {
                        val r = size.height * 0.95f
                        drawCircle(Brush.radialGradient(0f to Palette.Gold.copy(alpha = 0.55f * glow), 0.55f to Color(0xFFFFA63A).copy(alpha = 0.22f * glow), 1f to Color.Transparent, center = center, radius = r), r)
                    }
                    .graphicsLayer { alpha = crest; scaleX = 0.94f + 0.06f * crest; scaleY = 0.94f + 0.06f * crest },
            )
            Column(Modifier.graphicsLayer { alpha = name; translationY = (1f - name) * 14f }, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    scripted(settings.familyName.ifBlank { Defaults.FAMILY_NAME }), Modifier.offset(y = (-4).dp),
                    style = MaterialTheme.typography.displayLarge, color = Palette.PaleGold, textAlign = TextAlign.Center, maxLines = 1,
                )
                Text(
                    settings.welcomeLine.ifBlank { Defaults.HOUSE_NAME }, Modifier.offset(y = (-8).dp),
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, letterSpacing = 4.sp), color = Palette.PaleGold,
                )
                Flourish(Modifier.width(150.dp).offset(y = (-6).dp))
            }
            if (goodnight > 0f) Text(
                "Goodnight", Modifier.padding(top = 28.dp).graphicsLayer { alpha = goodnight },
                style = MaterialTheme.typography.headlineMedium, color = Palette.PaleGold,
            )
        }
    }
}
