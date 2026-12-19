package home.lumos.commonroom.feature.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import home.lumos.commonroom.R
import home.lumos.commonroom.core.data.Defaults
import home.lumos.commonroom.core.data.FamilySettings
import home.lumos.commonroom.core.data.Reminder
import home.lumos.commonroom.core.data.WidgetConfig
import home.lumos.commonroom.core.data.WidgetPosition
import home.lumos.commonroom.core.design.ClockText
import home.lumos.commonroom.core.design.Crest
import home.lumos.commonroom.core.design.Flourish
import home.lumos.commonroom.core.design.FramedPicture
import home.lumos.commonroom.core.design.Palette
import home.lumos.commonroom.core.design.scripted
import home.lumos.commonroom.engine.music.MusicPlayer
import home.lumos.commonroom.engine.music.NowPlaying
import home.lumos.commonroom.engine.reminders.alertAt
import home.lumos.commonroom.engine.reminders.whenText
import home.lumos.commonroom.feature.music.PlayerStrip

enum class HouseRoom(val label: String, @DrawableRes val picture: Int) {
    GREAT_HALL("All Apps", R.drawable.tile_great_hall),
    OBSERVATORY("Gallery", R.drawable.tile_observatory),
    POTIONS("Music", R.drawable.tile_potions),
    OWL_POST("Reminders", R.drawable.tile_owl_post),
    SPELLBOOK("Shortcuts", R.drawable.tile_spellbook),
    GOODNIGHT("Goodnight", R.drawable.tile_goodnight),
}

@Composable
fun HomeScreen(
    settings: FamilySettings,
    widgets: List<WidgetConfig>,
    playing: NowPlaying?,
    upcoming: Reminder?,
    music: MusicPlayer,
    onRoom: (HouseRoom) -> Unit,
) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.requestFocus() }
    // When the music ends while someone is on its buttons, the remote goes back to the tiles.
    var onMusic by remember { mutableStateOf(false) }
    LaunchedEffect(playing == null) { if (playing == null && onMusic) { onMusic = false; first.requestFocus() } }
    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.35f), 0.25f to Color.Transparent, 0.62f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.82f))),
    ) {
        widgets.firstOrNull { it.id == "clock" && it.visible }?.let {
            ClockText(settings.use24Hour, showDate = true, modifier = Modifier.align(it.position.alignment()).padding(horizontal = 36.dp, vertical = 27.dp))
        }
        Column(Modifier.align(Alignment.TopEnd).padding(horizontal = 36.dp, vertical = 30.dp).widthIn(max = 250.dp), Arrangement.spacedBy(6.dp), Alignment.End) {
            upcoming?.let { Aside("${it.title}\n${whenText(it.alertAt)}") }
        }
        Column(Modifier.align(Alignment.TopCenter).padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Crest(Modifier.height(146.dp))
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
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (playing != null) PlayerStrip(playing, music, buttons = true, Modifier.padding(bottom = 8.dp).onFocusChanged { onMusic = it.hasFocus })
            // Narrower than the screen, so the frames sit lighter on the painting.
            Row(Modifier.widthIn(max = 880.dp).padding(horizontal = 24.dp), Arrangement.spacedBy(14.dp)) {
                HouseRoom.entries.forEachIndexed { i, room ->
                    RoomPicture(room, { onRoom(room) }, Modifier.weight(1f), if (i == 0) Modifier.focusRequester(first) else Modifier)
                }
            }
        }
    }
}

/** One quiet line at the edge, only when there is something to say. */
@Composable
private fun Aside(text: String) = Text(text, style = MaterialTheme.typography.displayMedium.copy(fontSize = 14.sp, lineHeight = 20.sp), color = Palette.Gold, textAlign = TextAlign.End, maxLines = 2, overflow = TextOverflow.Ellipsis)

@Composable
private fun RoomPicture(room: HouseRoom, onClick: () -> Unit, modifier: Modifier, frameModifier: Modifier) {
    var focused by remember { mutableStateOf(false) }
    val style = MaterialTheme.typography.labelMedium
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        FramedPicture(room.label, onClick, frameModifier.fillMaxWidth(), onFocus = { focused = it }) {
            Image(painterResource(room.picture), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Text(room.label, style = style, color = if (focused) Color.White else Palette.PaleGold, maxLines = 1)
    }
}

private fun WidgetPosition.alignment() = when (this) {
    WidgetPosition.TOP_START -> Alignment.TopStart
    WidgetPosition.TOP_END -> Alignment.TopEnd
    WidgetPosition.BOTTOM_START -> Alignment.BottomStart
    WidgetPosition.BOTTOM_END -> Alignment.BottomEnd
}
