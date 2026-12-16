package home.lumos.commonroom.core.design

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Typography
import androidx.tv.material3.darkColorScheme
import home.lumos.commonroom.R

object Palette {
    val Ink = Color(0xFF0B0806)
    /** What is chosen, on dark backgrounds. Reds turn pink on the family's TV, so there are none. */
    val Bronze = Color(0xFF6E4B1B)
    /** Titles and what is chosen, on parchment. */
    val Chestnut = Color(0xFF5A2E0C)
    val Gold = Color(0xFFE2B765)
    val PaleGold = Color(0xFFF6DFA6)
    val Parchment = Color(0xFFF0E0BC)
    val InkBrown = Color(0xFF2E1A0C)
}

/** Script letters reach past their measured width and get cut off, so give them a little room on each side. */
fun scripted(text: String) = "\u00A0$text\u00A0"

object Type {
    /** Film-title capitals for the family name and page titles. */
    val Script = FontFamily(Font(R.font.cinzel_decorative_bold))
    /** Plain capitals from the same family for labels, headings and the clock. */
    val Caps = FontFamily(Font(R.font.cinzel_semibold))
    /** Everything that is read as a sentence. There is no slanted cut, and a computed one looks untidy, so italics stay upright. */
    val Pen = FontFamily(Font(R.font.marcellus), Font(R.font.cinzel_semibold, FontWeight.Bold), Font(R.font.marcellus, style = FontStyle.Italic))
}

private val shade = Shadow(Color.Black.copy(alpha = 0.95f), Offset(0f, 3f), 12f)

private val typography = Typography(
    displayLarge = TextStyle(fontFamily = Type.Script, fontSize = 46.sp, lineHeight = 56.sp, shadow = shade),
    displayMedium = TextStyle(fontFamily = Type.Caps, fontSize = 29.sp, lineHeight = 36.sp, shadow = shade),
    headlineMedium = TextStyle(fontFamily = Type.Script, fontSize = 34.sp, lineHeight = 44.sp, shadow = shade),
    titleMedium = TextStyle(fontFamily = Type.Pen, fontSize = 18.sp, lineHeight = 22.sp, shadow = shade),
    bodyLarge = TextStyle(fontFamily = Type.Pen, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 24.sp, shadow = shade),
    bodyMedium = TextStyle(fontFamily = Type.Pen, fontStyle = FontStyle.Italic, fontSize = 18.sp, lineHeight = 23.sp, shadow = shade),
    labelMedium = TextStyle(fontFamily = Type.Pen, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 22.sp, shadow = shade),
)

@Composable
fun CommonRoomTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(
        primary = Palette.Gold, onPrimary = Palette.Ink, background = Palette.Ink, onBackground = Palette.Parchment,
        surface = Palette.Ink, onSurface = Palette.Parchment, border = Palette.Gold,
    ),
    typography = typography,
    content = content,
)
