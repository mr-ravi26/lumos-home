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

private val sources = listOf(
    Choice(PictureSource.DEVICE, "My Folders", "The folders on your USB stick, inside the one called Gallery. They never leave the TV."),
    Choice(PictureSource.NATURE, "Nature", "Mountains, lakes and waterfalls around the world. Award-winning HD photographs."),
    Choice(PictureSource.PLACES, "Famous Places", "Castles, palaces and cities around the world. Award-winning HD photographs."),
    Choice(PictureSource.DEFAULT, "Common Room", "The room behind the home page, by day, evening and night. Needs no USB stick and no internet."),
)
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
private enum class Line { SOURCE, FOLDER, ALLOW, CHANGE, CLOCK, TOWN, CAPTIONS, ZOOM }

/** OK steps through the choices on each line; the left page explains the one that is set. */
@Composable
fun GalleryOptions(settings: FamilySettings, only: PictureSource?, model: GalleryViewModel, onAllowPhotos: () -> Unit) {
    val folders by model.folders.collectAsStateWithLifecycle()
    var line by remember { mutableStateOf(if (only == null) Line.SOURCE else Line.CHANGE) }
    var choosingTown by remember { mutableStateOf(false) }
    val source = only ?: settings.pictureSource
    val chosen = settings.photoFolder?.takeIf { id -> folders.any { it.id == id || it.group == id } }
    val folderName = chosen?.substringAfterLast('/') ?: "Surprise me"
    var choosingFolder by remember { mutableStateOf(false) }

    if (choosingFolder) {
        FolderPages(folders, chosen, { choosingFolder = false }) { id ->
            model.change { it.copy(photoFolder = id) }
            choosingFolder = false
        }
        return
    }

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
                Line.SOURCE -> sources.of(settings.pictureSource).let { it.name to it.about }
                Line.FOLDER -> folderName to when {
                    chosen == null -> "A different folder each time the gallery opens or the TV wakes up."
                    folders.count { it.group == chosen } > 1 -> "A different folder inside it each time the gallery opens or the TV wakes up."
                    else -> "Always this folder."
                }
                Line.ALLOW -> "Our photos" to "The TV will ask whether this app may see your photos. If it no longer asks, allow it in the TV's Settings, under Apps."
                Line.CHANGE -> "Change every" to "How long each picture stays. Left and right change it at any time."
                Line.CLOCK -> "The Clock" to clocks.of(settings.galleryClock).about
                Line.TOWN -> "The Weather" to "The temperature and the sky over your town, from Open-Meteo. Refreshed every ten minutes."
                Line.CAPTIONS -> "Names" to "The name of each picture and who made it, at the bottom right."
                Line.ZOOM -> "Soft zoom" to "Each picture drifts very slowly. Turn it off if the TV ever feels slow."
            }
            BookPage(title, null, about)
        },
        right = {
            BookHeading("Gallery Options")
            val first = remember { FocusRequester() }
            // Coming back from the town list lands on the Weather line again.
            val start = remember { line }
            LaunchedEffect(Unit) { first.requestFocus() }
            @Composable
            fun Option(id: Line, label: String, value: String, onClick: () -> Unit) =
                BookLine(label, value, onClick, if (id == start) Modifier.focusRequester(first) else Modifier, onFocus = { line = id })

            if (only == null) {
                Option(Line.SOURCE, "Gallery", sources.of(settings.pictureSource).name) {
                    val next = sources.map { it.value }.after(settings.pictureSource)
                    model.change { it.copy(pictureSource = next) }
                }
            }
            Option(Line.CHANGE, "Change every", if (settings.slideMinutes == 1) "1 minute" else "${settings.slideMinutes} minutes") {
                val next = minutes.after(settings.slideMinutes)
                model.change { it.copy(slideMinutes = next) }
            }
            if (source == PictureSource.DEVICE) {
                if (!model.photosAllowed() && folders.isEmpty()) {
                    Option(Line.ALLOW, "Allow photos", "Ask the TV", onClick = onAllowPhotos)
                } else if (folders.size > 1) {
                    Option(Line.FOLDER, "Folder", folderName) { choosingFolder = true }
                }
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

/** First the folders inside "Gallery", then, for one that holds several albums, the albums. [onChoose] gets null for a surprise from everywhere. */
@Composable
private fun FolderPages(folders: List<PhotoFolder>, chosen: String?, onClose: () -> Unit, onChoose: (String?) -> Unit) {
    var inside by remember { mutableStateOf<String?>(null) }
    BackHandler { if (inside != null) inside = null else onClose() }
    val group = inside
    val lines: List<Triple<String?, String, String>> = if (group == null) {
        listOf(Triple(null, "Surprise me", "")) + folders.groupBy { it.group }.map { (id, albums) ->
            Triple(id, albums[0].groupName, if (albums.size > 1) "${albums.size} folders" else pictures(albums[0].photos.size))
        }
    } else {
        listOf(Triple(group, "Surprise me", "")) + folders.filter { it.group == group }.map { Triple(it.id, if (it.id == group) "Other pictures" else it.name, pictures(it.photos.size)) }
    }
    OpenBook(
        left = {
            BookPage(
                group?.substringAfterLast('/') ?: "Folders", null,
                if (group == null) "Choose a folder, or be surprised by a different one each time." else "Choose one, or be surprised by a different one from here each time.",
            )
        },
        right = {
            BookHeading(if (group == null) "Your Folders" else "Inside ${group.substringAfterLast('/')}")
            key(group) {
                val first = remember { FocusRequester() }
                LaunchedEffect(Unit) { first.requestFocus() }
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    lines.forEachIndexed { i, (id, name, note) ->
                        val opens = group == null && folders.count { it.group == id } > 1
                        // "Surprise me" inside a folder and "Other pictures" share the folder's path, so only the first of them is marked.
                        val marked = id == chosen && !opens && (i == 0 || lines[0].first != id)
                        BookLine(name, if (marked) "Chosen" else note.ifBlank { null }, { if (opens) inside = id else onChoose(id) }, if (i == 0) Modifier.focusRequester(first) else Modifier)
                    }
                }
            }
        },
    )
}

private fun pictures(n: Int) = if (n == 1) "1 picture" else "$n pictures"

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
