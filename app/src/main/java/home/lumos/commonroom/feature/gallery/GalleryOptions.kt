package home.lumos.commonroom.feature.gallery

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import home.lumos.commonroom.core.data.FamilySettings
import home.lumos.commonroom.core.data.OverlayLevel
import home.lumos.commonroom.core.data.PictureSource
import home.lumos.commonroom.core.data.Place
import home.lumos.commonroom.core.design.BookField
import home.lumos.commonroom.core.design.BookHeading
import home.lumos.commonroom.core.design.BookLine
import home.lumos.commonroom.core.design.BookPage
import home.lumos.commonroom.core.design.OpenBook
import home.lumos.commonroom.core.design.Palette
import home.lumos.commonroom.core.design.Type
import kotlinx.coroutines.launch

private data class Choice<T>(val value: T, val name: String, val about: String)

private val clocks = listOf(
    Choice(OverlayLevel.ON, "Time and date", "The time, with the date underneath."),
    Choice(OverlayLevel.MINIMAL, "Time only", "Just the time."),
    Choice(OverlayLevel.OFF, "Off", "No clock."),
)
private val minutes = listOf(1, 5, 10, 30, 60)

private val towns = listOf(
    Place("Ahmedabad", 23.0225, 72.5714), Place("Bengaluru", 12.9716, 77.5946), Place("Chennai", 13.0827, 80.2707), Place("Delhi", 28.6139, 77.2090),
    Place("Hyderabad", 17.3850, 78.4867), Place("Jaipur", 26.9124, 75.7873), Place("Kolkata", 22.5726, 88.3639), Place("Lucknow", 26.8467, 80.9462),
    Place("Mumbai", 19.0760, 72.8777), Place("Pune", 18.5204, 73.8567),
)

private fun <T> List<Choice<T>>.of(value: T) = first { it.value == value }
private fun <T> List<T>.after(value: T) = this[(indexOf(value) + 1) % size]
private enum class Line { CHANGE, CLOCK, TOWN, CAPTIONS, ZOOM }

/** How the pictures are shown, in the gallery and on the screensaver. Which pictures is chosen on the gallery's list. OK steps through the choices on each line. */
@Composable
fun GalleryOptions(settings: FamilySettings, model: GalleryViewModel) {
    var line by remember { mutableStateOf(Line.CHANGE) }
    var choosingTown by remember { mutableStateOf(false) }

    if (choosingTown) {
        BackHandler { choosingTown = false }
        OpenBook(
            left = { BookPage("The Weather", null, "Choose your town, or search for it. Only the town's position is sent to the weather service.") },
            right = {
                TownList(settings.weatherPlace, model) { place ->
                    model.change { it.copy(weatherPlace = place) }
                    choosingTown = false
                }
            },
        )
        return
    }

    OpenBook(
        left = {
            val (title, about) = when (line) {
                Line.CHANGE -> "Change every" to "How long each picture stays. Left and right change it at any time."
                Line.CLOCK -> "The Clock" to clocks.of(settings.galleryClock).about
                Line.TOWN -> "The Weather" to "The temperature and the sky over your town, from Open-Meteo. Refreshed every ten minutes."
                Line.CAPTIONS -> "Names" to "The name of each picture and who made it, at the bottom right."
                Line.ZOOM -> "Soft zoom" to "Each picture drifts very slowly. Turn it off if the TV ever feels slow."
            }
            BookPage(title, null, about)
        },
        right = {
            BookHeading("Clock, weather and more")
            val first = remember { FocusRequester() }
            // Coming back from the town list lands on the Weather line again.
            val start = remember { line }
            LaunchedEffect(Unit) { first.requestFocus() }
            @Composable
            fun Option(id: Line, label: String, value: String, onClick: () -> Unit) =
                BookLine(label, value, onClick, if (id == start) Modifier.focusRequester(first) else Modifier, onFocus = { line = id })

            Option(Line.CHANGE, "Change every", if (settings.slideMinutes == 1) "1 minute" else "${settings.slideMinutes} minutes") {
                val next = minutes.after(settings.slideMinutes)
                model.change { it.copy(slideMinutes = next) }
            }
            Option(Line.CLOCK, "Clock", clocks.of(settings.galleryClock).name) {
                val next = clocks.map { it.value }.after(settings.galleryClock)
                model.change { it.copy(galleryClock = next) }
            }
            Option(Line.TOWN, "Weather", settings.weatherPlace?.name?.substringBefore(',') ?: "Choose your town") { choosingTown = true }
            Option(Line.CAPTIONS, "Picture names", if (settings.captions) "On" else "Off") { model.change { it.copy(captions = !settings.captions) } }
            Option(Line.ZOOM, "Soft zoom", if (settings.softZoom) "On" else "Off") { model.change { it.copy(softZoom = !settings.softZoom) } }
        },
    )
}

@Composable
private fun ColumnScope.TownList(current: Place?, model: GalleryViewModel, onChoose: (Place?) -> Unit) {
    var name by remember { mutableStateOf("") }
    var found by remember { mutableStateOf<List<Place>?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val first = remember { FocusRequester() }
    LaunchedEffect(found) { first.requestFocus() }

    BookHeading("Your Town")
    BookField(name, { name = it }, "Search for another town", ImeAction.Search) {
        if (name.isNotBlank()) scope.launch {
            note = "Searching..."
            val places = model.findPlaces(name.trim())
            note = when { places == null -> "The internet can't be reached."; places.isEmpty() -> "No town found with that name."; else -> null }
            if (!places.isNullOrEmpty()) found = places
        }
    }
    note?.let { Text(it, Modifier.padding(start = 40.dp, top = 4.dp), style = TextStyle(fontFamily = Type.Pen, fontSize = 16.sp), color = Palette.Chestnut) }
    Column(Modifier.weight(1f, fill = false).padding(top = 6.dp).verticalScroll(rememberScrollState())) {
        (found ?: towns).forEachIndexed { i, p ->
            key(p) {
                BookLine(p.name.substringBefore(','), if (p == current) "Chosen" else p.name.substringAfter(", ", "").ifBlank { null }, { onChoose(p) }, if (i == 0) Modifier.focusRequester(first) else Modifier, 33.dp)
            }
        }
        if (current != null) BookLine("No weather", null, { onChoose(null) }, height = 33.dp)
    }
}
