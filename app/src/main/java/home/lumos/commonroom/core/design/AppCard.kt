package home.lumos.commonroom.core.design

import android.graphics.drawable.Drawable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text

/** An app hung as a gilt-framed portrait: aged and dim until focus wakes it into full colour. */
@Composable
fun AppCard(
    label: String,
    banner: Drawable?,
    icon: Drawable?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val wake by animateFloatAsState(if (focused) 1f else 0f, label = "wake")
    FramedPicture(label, onClick, modifier, onLongClick, { focused = it }) {
        val filter = ColorFilter.colorMatrix(blend(SEPIA, wake))
        Box(Modifier.fillMaxSize().background(Color(0xFF1A0E06)), Alignment.Center) {
            if (banner != null) {
                val bitmap = remember(banner) { banner.toBitmap(320, 180).asImageBitmap() }
                Image(bitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, colorFilter = filter)
            } else if (icon != null) {
                val bitmap = remember(icon) { icon.toBitmap(144, 144).asImageBitmap() }
                Image(bitmap, null, Modifier.size(44.dp), colorFilter = filter)
            }
        }
    }
}

/** A frame holding words, for something without a picture of its own, such as the TV's settings. */
@Composable
fun WordCard(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) = FramedPicture(label, onClick, modifier) {
    Box(Modifier.fillMaxSize().background(Color(0xFF1A0E06)), Alignment.Center) {
        Text(label, color = Palette.PaleGold, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium.copy(fontSize = 19.sp, lineHeight = 22.sp))
    }
}

/** A small button with a thin gold edge. */
@Composable
fun WordPlaque(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(5.dp)
    Card(
        onClick = onClick,
        modifier = modifier.wandTarget().size(80.dp, 45.dp).semantics { contentDescription = label },
        shape = CardDefaults.shape(shape),
        colors = CardDefaults.colors(containerColor = Color(0xFF1A0E06), focusedContainerColor = Palette.Bronze),
        scale = CardDefaults.scale(focusedScale = 1.1f),
        border = CardDefaults.border(
            border = Border(BorderStroke(1.dp, Palette.Gold.copy(alpha = 0.7f)), shape = shape),
            focusedBorder = Border(BorderStroke(2.5.dp, Palette.PaleGold), shape = shape),
        ),
        glow = CardDefaults.glow(focusedGlow = Glow(Palette.Gold, 12.dp)),
    ) {
        Box(Modifier.fillMaxSize(), Alignment.Center) {
            Text(
                label, Modifier.padding(horizontal = 4.dp), color = Palette.PaleGold, textAlign = TextAlign.Center, maxLines = 2,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp, lineHeight = 15.sp),
            )
        }
    }
}

private val SEPIA = floatArrayOf(
    0.30f, 0.38f, 0.10f, 0f, 0f,
    0.22f, 0.31f, 0.08f, 0f, 0f,
    0.13f, 0.19f, 0.05f, 0f, 0f,
    0f, 0f, 0f, 1f, 0f,
)

/** From the aged look at 0 to the picture's own colours at 1. */
private fun blend(aged: FloatArray, wake: Float): ColorMatrix {
    val own = ColorMatrix().values
    return ColorMatrix(FloatArray(20) { aged[it] + (own[it] - aged[it]) * wake })
}
