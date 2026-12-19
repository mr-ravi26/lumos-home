package home.lumos.commonroom.feature.spellbook

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import home.lumos.commonroom.core.data.SpellMapping
import home.lumos.commonroom.core.design.BookHeading
import home.lumos.commonroom.core.design.BookLine
import home.lumos.commonroom.core.design.BookPage
import home.lumos.commonroom.core.design.OpenBook

private val about = mapOf(
    "lumos" to "Closes everything and goes back to the home screen.",
    "nox" to "Pictures on the whole screen, with no clock and no music.",
    "apps" to "Every app on this TV, with TV Settings and HDMI.",
    "music" to "Your songs, radio and background sounds.",
    "gallery" to "Your folders from the USB stick, and the Common Room's own pictures. Choose one to show now or to be the screensaver.",
    "fireplace" to "The Common Room by the fire.",
    "settings" to "The TV's own settings: Wi-Fi, sound, picture and apps.",
    "refresh" to "Starts the home screen afresh.",
    "dismiss" to "Closes this page.",
    "goodnight" to "Puts out the light, then opens the TV's power menu to turn it off.",
)

/** The open book: the chosen shortcut is explained on the left page, the list is on the right. */
@Composable
fun Spellbook(spells: List<SpellMapping>, onCast: (SpellMapping) -> Unit) {
    val first = remember { FocusRequester() }
    var chosen by remember { mutableStateOf<SpellMapping?>(null) }
    LaunchedEffect(spells.isNotEmpty()) { if (spells.isNotEmpty()) first.requestFocus() }
    OpenBook(
        left = { (chosen ?: spells.firstOrNull())?.let { BookPage(it.plainLabel, null, about[it.actionId]) } },
        right = {
            BookHeading("Shortcuts")
            spells.forEachIndexed { i, spell ->
                BookLine(spell.plainLabel, null, { onCast(spell) }, if (i == 0) Modifier.focusRequester(first) else Modifier, onFocus = { chosen = spell })
            }
        },
    )
}
