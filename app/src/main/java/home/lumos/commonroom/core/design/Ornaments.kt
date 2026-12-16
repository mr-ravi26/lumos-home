package home.lumos.commonroom.core.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import home.lumos.commonroom.R

/** Where the picture sits inside frame.webp, as fractions of the image. */
private const val OPEN_LEFT = 0.1425f
private const val OPEN_TOP = 0.2044f
private const val OPEN_RIGHT = 0.858f
private const val OPEN_BOTTOM = 0.7989f
const val FRAME_RATIO = 640f / 435f

@Composable
fun Crest(modifier: Modifier = Modifier) = Image(painterResource(R.drawable.crest), null, modifier, contentScale = ContentScale.Fit)

@Composable
fun Flourish(modifier: Modifier = Modifier, tint: Color? = null) = Image(
    painterResource(R.drawable.flourish), null, modifier, contentScale = ContentScale.Fit,
    colorFilter = tint?.let { ColorFilter.tint(it) },
)

private fun DrawScope.candlelight(strength: Float, spread: Float) {
    if (strength <= 0f) return
    val r = size.width * spread
    scale(1f, size.height / size.width * 1.15f, center) {
        drawCircle(Brush.radialGradient(0f to Palette.Gold.copy(alpha = 0.85f * strength), 0.62f to Color(0xFFFFA63A).copy(alpha = 0.42f * strength), 1f to Color.Transparent, center = center, radius = r), r)
    }
}

/** A picture in the gilt frame. Focus swaps in the polished frame and lights it from behind. */
@Composable
fun FramedPicture(
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onFocus: (Boolean) -> Unit = {},
    picture: @Composable () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val lit by animateFloatAsState(if (focused) 1f else 0f, label = "lit")
    Card(
        onClick = onClick,
        onLongClick = onLongClick,
        // Lit from outside the card, which would otherwise clip the glow to a rectangle.
        modifier = modifier.wandTarget().aspectRatio(FRAME_RATIO).drawBehind { candlelight(lit, 0.74f) }.onFocusChanged { focused = it.isFocused; onFocus(it.isFocused) }
            .semantics { contentDescription = description },
        shape = CardDefaults.shape(androidx.compose.ui.graphics.RectangleShape),
        colors = CardDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Color.Transparent, pressedContainerColor = Color.Transparent),
        scale = CardDefaults.scale(focusedScale = 1.12f),
        border = CardDefaults.border(focusedBorder = androidx.tv.material3.Border.None, pressedBorder = androidx.tv.material3.Border.None),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // Tuck the picture a hair under the frame so no gap can show.
            Box(
                Modifier.offset(maxWidth * OPEN_LEFT - 1.dp, maxHeight * OPEN_TOP - 1.dp)
                    .size(maxWidth * (OPEN_RIGHT - OPEN_LEFT) + 2.dp, maxHeight * (OPEN_BOTTOM - OPEN_TOP) + 2.dp),
            ) { picture() }
            Image(
                painterResource(if (focused) R.drawable.frame_selected else R.drawable.frame), null,
                Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds,
            )
        }
    }
}
