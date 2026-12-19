package home.lumos.commonroom.core.design

import android.content.res.AssetManager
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

/**
 * The app's lettering. A title font of the family's own choosing, put in assets/fonts/family-name.otf (or .ttf), is used for the family
 * name and page titles when it is there, drawn bold, larger and widely spaced ([title]); otherwise the film-title capitals. Labels and
 * sentences keep clear fonts: a handwritten font is hard to read small. That file is kept out of git, since such fonts are often licensed
 * for personal use only.
 */
object Type {
    @Volatile private var assets: AssetManager? = null
    /** Called once when the app starts, before anything is drawn. */
    fun use(assets: AssetManager) { this.assets = assets }

    private val own: FontFamily? by lazy {
        val a = assets ?: return@lazy null
        val file = a.list("fonts").orEmpty().firstOrNull { it.startsWith("family-name.") } ?: return@lazy null
        FontFamily(Font("fonts/$file", a))
    }

    /** Film-title capitals for the family name and page titles. */
    val Script by lazy { own ?: FontFamily(Font(R.font.cinzel_decorative_bold)) }
    /** Plain capitals from the same family for labels and headings. */
    val Caps = FontFamily(Font(R.font.cinzel_semibold))
    /** Everything that is read as a sentence. There is no slanted cut, and a computed one looks untidy, so italics stay upright. */
    val Pen = FontFamily(Font(R.font.marcellus), Font(R.font.cinzel_semibold, FontWeight.Bold), Font(R.font.marcellus, style = FontStyle.Italic))
    /** A title in [Script]. The family's own font is a light hand, so it is made bold, about a sixth larger and spaced wide. */
    fun title(size: Float, line: Float): TextStyle = if (own == null) TextStyle(fontFamily = Script, fontSize = size.sp, lineHeight = line.sp)
    else TextStyle(fontFamily = Script, fontWeight = FontWeight.Bold, fontSize = (size * 1.18f).sp, lineHeight = (line * 1.18f).sp, letterSpacing = 1.5.sp)

    /** The clock's figures, always the clear capitals. */
    val Numbers = FontFamily(Font(R.font.cinzel_semibold))
}

private val shade = Shadow(Color.Black.copy(alpha = 0.95f), Offset(0f, 3f), 12f)

private val typography by lazy { Typography(
    displayLarge = Type.title(46f, 56f).copy(shadow = shade),
    displayMedium = TextStyle(fontFamily = Type.Caps, fontSize = 29.sp, lineHeight = 36.sp, shadow = shade),
    headlineMedium = Type.title(34f, 44f).copy(shadow = shade),
    titleMedium = TextStyle(fontFamily = Type.Pen, fontSize = 18.sp, lineHeight = 22.sp, shadow = shade),
    bodyLarge = TextStyle(fontFamily = Type.Pen, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 24.sp, shadow = shade),
    bodyMedium = TextStyle(fontFamily = Type.Pen, fontStyle = FontStyle.Italic, fontSize = 18.sp, lineHeight = 23.sp, shadow = shade),
    labelMedium = TextStyle(fontFamily = Type.Pen, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 22.sp, shadow = shade),
) }

@Composable
fun CommonRoomTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(
        primary = Palette.Gold, onPrimary = Palette.Ink, background = Palette.Ink, onBackground = Palette.Parchment,
        surface = Palette.Ink, onSurface = Palette.Parchment, border = Palette.Gold,
    ),
    typography = typography,
    content = content,
)
