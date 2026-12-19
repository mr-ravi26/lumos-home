package home.lumos.commonroom.feature.gallery

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import home.lumos.commonroom.core.data.FamilySettings
import home.lumos.commonroom.core.data.PictureSource
import home.lumos.commonroom.core.design.BookHeading
import home.lumos.commonroom.core.design.BookLine
import home.lumos.commonroom.core.design.BookPage
import home.lumos.commonroom.core.design.OpenBook

/** One thing the gallery can show. [opens] is set for a folder that holds several albums: OK opens it instead. */
private data class Entry(val pick: Pick, val name: String, val count: String?, val about: String, val opens: String? = null)

private val builtIn = listOf(
    Entry(Pick(PictureSource.DEFAULT, null), "Common Room", null, "The room behind the home page, by day, evening and night. Needs no USB stick and no internet."),
    Entry(Pick(PictureSource.NATURE, null), "Nature", null, "Mountains, lakes and waterfalls around the world. HD photographs from the internet."),
    Entry(Pick(PictureSource.PLACES, null), "Famous Places", null, "Castles, palaces and cities around the world. HD photographs from the internet."),
)

/**
 * Everything the gallery can show, in one list: the family's folders first, then the built-in pictures.
 * OK on one offers to show it now or to make it the screensaver; the screensaver's choice is marked.
 */
@Composable
fun GalleryPicker(settings: FamilySettings, model: GalleryViewModel, onShow: (Pick) -> Unit, onAllowPhotos: () -> Unit, onOptions: () -> Unit) {
    val folders by model.folders.collectAsStateWithLifecycle()
    var inside by remember { mutableStateOf<String?>(null) }
    var acting by remember { mutableStateOf<Entry?>(null) }
    var focused by remember { mutableStateOf<Entry?>(null) }
    // Coming back to the list lands on the line that was chosen.
    var returnTo by remember { mutableStateOf<Entry?>(null) }

    val groups = folders.groupBy { it.group }
    // "All my folders" with only one folder is that folder.
    fun isScreensaver(p: Pick) = settings.pictureSource == p.source &&
        (p.source != PictureSource.DEVICE || settings.photoFolder == p.folder || settings.photoFolder == null && groups.size == 1 && p.folder == groups.keys.first())

    val action = acting
    if (action != null) {
        BackHandler { returnTo = action; acting = null }
        val chosen = isScreensaver(action.pick)
        OpenBook(
            left = { BookPage(action.name, action.count, action.about) },
            right = {
                BookHeading(action.name)
                val first = remember { FocusRequester() }
                LaunchedEffect(Unit) { first.requestFocus() }
                BookLine("Show now", null, { onShow(action.pick) }, Modifier.focusRequester(first))
                BookLine("Use as screensaver", if (chosen) "Chosen" else null, {
                    val p = action.pick
                    model.change { it.copy(pictureSource = p.source, photoFolder = if (p.source == PictureSource.DEVICE) p.folder else it.photoFolder) }
                    returnTo = action
                    acting = null
                })
            },
        )
        return
    }

    val group = inside
    BackHandler(enabled = group != null) { inside = null }
    val entries: List<Entry> = if (group != null) {
        val albums = folders.filter { it.group == group }
        listOf(Entry(Pick(PictureSource.DEVICE, group), "All of ${group.substringAfterLast('/')}", pictures(albums.sumOf { it.photos.size }), "A different folder from here each time.")) +
            albums.map { Entry(Pick(PictureSource.DEVICE, it.id), if (it.id == group) "Other pictures" else it.name, pictures(it.photos.size), "Only the pictures in this folder.") }
    } else {
        val mine = groups.map { (id, albums) ->
            val many = albums.size > 1
            Entry(
                Pick(PictureSource.DEVICE, id), albums[0].groupName, if (many) "${albums.size} folders" else pictures(albums[0].photos.size),
                if (many) "Open it to choose one of its folders, or all of them." else "Only the pictures in this folder.", opens = id.takeIf { many },
            )
        }
        val everything = if (groups.size > 1) listOf(Entry(Pick(PictureSource.DEVICE, null), "All my folders", null, "A different one of your folders each time.")) else emptyList()
        mine + everything + builtIn
    }

    OpenBook(
        left = {
            val f = focused
            when {
                f != null -> BookPage(f.name, f.count, f.about + if (f.opens == null) "\n\nOK: show it now, or make it the screensaver." else "")
                group != null -> BookPage(group.substringAfterLast('/'), null, "Choose one of its folders, or all of them.")
                else -> BookPage("Gallery", null, "Your folders from the USB stick, and the pictures that come with the Common Room.")
            }
        },
        right = {
            BookHeading(group?.let { "Inside ${it.substringAfterLast('/')}" } ?: "Gallery")
            key(group) {
                val first = remember { FocusRequester() }
                val start = returnTo?.let { r -> entries.indexOfFirst { it.pick == r.pick && it.name == r.name } }?.takeIf { it >= 0 } ?: 0
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    var line = 0
                    if (group == null && folders.isEmpty() && !model.photosAllowed()) {
                        BookLine("Allow photos", "Ask the TV", onAllowPhotos, onFocus = { focused = null })
                    }
                    entries.forEach { e ->
                        val here = line++ == start
                        val note = when {
                            e.opens == null && isScreensaver(e.pick) -> "Screensaver"
                            else -> e.count
                        }
                        key(e.pick, e.name) {
                            BookLine(
                                e.name, note, { if (e.opens != null) inside = e.opens else acting = e },
                                if (here) Modifier.focusRequester(first) else Modifier, onFocus = { focused = e },
                            )
                        }
                    }
                    // The folders arrive a moment after the page: the first line is asked for again when they do.
                    LaunchedEffect(entries.getOrNull(start)) { first.requestFocus() }
                    if (group == null) BookLine("Clock, weather and more", null, onOptions, onFocus = { focused = null })
                }
            }
        },
    )
}

private fun pictures(n: Int) = if (n == 1) "1 picture" else "$n pictures"
