package home.lumos.commonroom.feature.music

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RawRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import home.lumos.commonroom.R
import home.lumos.commonroom.core.design.Palette
import home.lumos.commonroom.core.design.Type
import home.lumos.commonroom.core.design.wandTarget
import home.lumos.commonroom.core.net.Web
import home.lumos.commonroom.engine.music.MusicKind
import home.lumos.commonroom.engine.music.MusicPlayer
import home.lumos.commonroom.engine.music.Tune

private enum class Sound(val title: String, val about: String, @RawRes val file: Int) {
    FIREPLACE("Fireplace", "A crackling fire", R.raw.sound_fireplace),
    RAIN("Rain on the windows", "A wet evening indoors", R.raw.sound_rain),
    STORM("Distant storm", "Soft rain and far thunder", R.raw.sound_storm),
    FOREST("Forest at dawn", "Birds waking up", R.raw.sound_forest),
}

/** Where we are in the room. A folder is remembered by name, so the list can refresh underneath. */
private sealed interface Shelf {
    data object Doors : Shelf
    data object Folders : Shelf
    data class Songs(val folder: String?) : Shelf
    data object Stations : Shelf
    data object Sounds : Shelf
}

private class Entry(val title: String, val note: String = "", val uri: String? = null, val onClick: () -> Unit)

@Composable
fun MusicScreen(player: MusicPlayer, web: Web) {
    val context = LocalContext.current
    val now by player.now.collectAsStateWithLifecycle()
    val local = remember { LocalSongs(context.applicationContext) }
    var reading by remember { mutableIntStateOf(0) }
    val folders by produceState<List<SongFolder>?>(null, reading) { local.folders.collect { value = it } }
    val addresses by produceState(emptyMap<String, String>()) { value = web.cached("radio", 24 * 3_600_000L, { Radio.url }, Radio::parse)?.value.orEmpty() }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { reading++ }
    var shelf by remember { mutableStateOf<Shelf>(Shelf.Doors) }

    BackHandler(shelf != Shelf.Doors) { shelf = if (shelf is Shelf.Songs && folders.orEmpty().size > 1) Shelf.Folders else Shelf.Doors }

    fun play(tunes: List<Tune>, i: Int) = player.play(tunes, i)
    val (title, entries) = when (val s = shelf) {
        Shelf.Doors -> null to listOf(
            Entry("Our songs", "USB or this TV") {
                if (!local.allowed()) ask.launch(LocalSongs.PERMISSION)
                shelf = if (folders.orEmpty().size > 1) Shelf.Folders else Shelf.Songs(null)
            },
            Entry("Radio", "${Radio.stations.size} stations") { shelf = Shelf.Stations },
            Entry("Background sounds", "Fire, rain, forest") { shelf = Shelf.Sounds },
        )
        Shelf.Folders -> "Our songs" to listOf(Entry("All songs", "${folders.orEmpty().sumOf { it.songs.size }}") { shelf = Shelf.Songs(null) }) +
            folders.orEmpty().map { f -> Entry(f.name, "${f.songs.size}") { shelf = Shelf.Songs(f.name) } }
        is Shelf.Songs -> {
            val songs = folders.orEmpty().filter { s.folder == null || it.name == s.folder }.flatMap { it.songs }
            (s.folder ?: "Our songs") to songs.mapIndexed { i, t -> Entry(t.title, t.artist, t.uri.toString()) { play(songs, i) } }
        }
        Shelf.Stations -> "Radio" to Radio.stations.map { it.tune(addresses) }.let { all -> all.mapIndexed { i, t -> Entry(t.title, t.artist, t.uri.toString()) { play(all, i) } } }
        Shelf.Sounds -> "Background sounds" to Sound.entries.map { x -> Tune("android.resource://${context.packageName}/${x.file}".toUri(), x.title, x.about, MusicKind.AMBIENCE) }
            .let { all -> all.mapIndexed { i, t -> Entry(t.title, t.artist, t.uri.toString()) { play(all, i) } } }
    }

    Box(Modifier.fillMaxSize()) {
        Image(painterResource(R.drawable.page_music), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Column(
            Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = 24.dp).padding(end = 36.dp).width(440.dp)
                .background(Palette.Ink.copy(alpha = 0.82f), RoundedCornerShape(10.dp)).border(1.dp, Palette.Gold.copy(alpha = 0.6f), RoundedCornerShape(10.dp)).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Music", style = MaterialTheme.typography.headlineMedium.merge(Type.title(32f, 40f)), color = Palette.PaleGold)
            if (title != null) Text(title, style = MaterialTheme.typography.titleMedium, color = Palette.Gold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            now?.let { PlayerStrip(it, player, buttons = true, Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp), shuffle = true) }
            key(shelf) { Entries(entries, now?.uri?.toString(), Modifier.weight(1f)) }
            if (shelf is Shelf.Songs && entries.isEmpty()) {
                Text(
                    when {
                        !local.allowed() -> "Your songs need permission. Go back, choose \"Our songs\" again and allow it. If the TV no longer asks, allow it in TV Settings, under Apps."
                        folders == null -> "Looking for songs..."
                        else -> "No songs found yet. Plug in a USB stick with your music. It can take the TV a minute to read it."
                    },
                    Modifier.padding(bottom = 60.dp), style = MaterialTheme.typography.titleMedium, color = Palette.Parchment,
                )
            }
        }
    }
}

@Composable
private fun Entries(entries: List<Entry>, current: String?, modifier: Modifier) {
    val first = remember { FocusRequester() }
    val ready = entries.isNotEmpty()
    LaunchedEffect(ready) { if (ready) first.requestFocus() }
    LazyColumn(modifier.fillMaxWidth().padding(top = 6.dp), rememberLazyListState(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        itemsIndexed(entries) { i, e -> Line(e, e.uri != null && e.uri == current, if (i == 0) Modifier.focusRequester(first) else Modifier) }
    }
}

@Composable
private fun Line(entry: Entry, playing: Boolean, modifier: Modifier) {
    var focused by remember { mutableStateOf(false) }
    val type = MaterialTheme.typography.titleMedium
    Row(
        modifier.wandTarget().fillMaxWidth().height(40.dp).onFocusChanged { focused = it.isFocused }
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = entry.onClick)
            .background(Brush.horizontalGradient(listOf(Palette.Gold.copy(alpha = if (focused) 0.36f else 0f), Palette.Gold.copy(alpha = if (focused) 0.08f else 0f))), RoundedCornerShape(5.dp)).padding(horizontal = 12.dp),
        Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
    ) {
        Text(if (playing) "♪ ${entry.title}" else entry.title, Modifier.weight(1f), style = type.copy(fontSize = 18.sp), color = if (playing || focused) Palette.PaleGold else Palette.Parchment, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (entry.note.isNotBlank()) Text(entry.note, style = type.copy(fontSize = 13.sp), color = Palette.Gold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(0.7f, fill = false))
    }
}
