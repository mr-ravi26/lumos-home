package home.lumos.commonroom.feature.music

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import home.lumos.commonroom.R
import home.lumos.commonroom.core.design.Palette
import home.lumos.commonroom.core.design.wandTarget
import home.lumos.commonroom.engine.music.MusicKind
import home.lumos.commonroom.engine.music.MusicPlayer
import home.lumos.commonroom.engine.music.NowPlaying
import kotlinx.coroutines.delay

/** What is playing, how far it has come, and previous, play and next. Without [buttons] the symbols only show what the remote does, as on the screensaver. */
@Composable
fun PlayerStrip(now: NowPlaying, player: MusicPlayer, buttons: Boolean, modifier: Modifier = Modifier, shuffle: Boolean = false) {
    val type = MaterialTheme.typography
    val small = type.titleMedium.copy(fontSize = 12.sp, lineHeight = 15.sp)
    val progress by produceState<Pair<Long?, Long?>>(null to null, now.uri, now.playing) {
        while (true) { value = player.progress(); if (!now.playing) break; delay(1_000) }
    }
    Column(
        modifier.width(250.dp), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(now.title, style = type.displayMedium.copy(fontSize = 15.sp, lineHeight = 20.sp), color = Palette.PaleGold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        val about = if (now.failed) "Can't be played just now" else if (now.loading) "Tuning in..." else now.detail
        if (about.isNotBlank()) Text(about, style = small, color = Palette.Parchment, maxLines = 1, overflow = TextOverflow.Ellipsis)
        // A song fills the bar as it goes. Stations and background sounds have no end, so theirs is simply lit.
        val (at, length) = progress
        val part = if (length != null && at != null) at.toFloat() / length else if (now.kind != MusicKind.SONG && now.playing) 1f else 0f
        Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f))) {
            Box(Modifier.fillMaxWidth(part.coerceIn(0f, 1f)).fillMaxHeight().background(Palette.Gold))
        }
        if (now.kind != MusicKind.AMBIENCE) Row(Modifier.fillMaxWidth().padding(top = 2.dp), Arrangement.SpaceBetween) {
            Text(at?.let(::clock).orEmpty(), style = small, color = Palette.Gold)
            Text(if (length != null && at != null) "-" + clock(length - at) else if (now.kind == MusicKind.RADIO) "Live" else "", style = small, color = Palette.Gold)
        }
        val play = remember { FocusRequester() }
        Row(
            (if (buttons) Modifier.focusProperties { onEnter = { play.requestFocus() } }.focusGroup() else Modifier).fillMaxWidth().padding(top = 2.dp),
            Arrangement.SpaceEvenly, Alignment.CenterVertically,
        ) {
            val mixing = shuffle && now.kind == MusicKind.SONG
            if (mixing) Spacer(Modifier.width(54.dp)) // keeps play in the middle
            Symbol(R.drawable.ic_previous, "Previous", 22.dp, buttons, player::previous)
            val on = now.playing || now.loading
            Symbol(if (on) R.drawable.ic_pause else R.drawable.ic_play, if (on) "Pause" else "Play", 27.dp, buttons, player::toggle, Modifier.focusRequester(play))
            Symbol(R.drawable.ic_next, "Next", 22.dp, buttons, player::next)
            if (mixing) Symbol(R.drawable.ic_shuffle, if (now.shuffle) "Shuffle is on" else "Shuffle is off", 19.dp, buttons, player::shuffle, lit = now.shuffle)
        }
    }
}

@Composable
private fun Symbol(@DrawableRes picture: Int, name: String, size: Dp, button: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, lit: Boolean? = null) {
    var focused by remember { mutableStateOf(false) }
    val press = if (!button) Modifier else modifier.wandTarget().onFocusChanged { focused = it.isFocused }
        .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onClick)
    // No frame or colour behind it: the chosen symbol simply grows and brightens, like a candle.
    val grow by animateFloatAsState(if (focused) 1.4f else 1f, label = "symbol")
    Box(press.size(54.dp, 36.dp).graphicsLayer { scaleX = grow; scaleY = grow }, Alignment.Center) {
        Image(painterResource(picture), null, Modifier.offset(y = 1.5.dp).size(size), alpha = 0.6f, colorFilter = ColorFilter.tint(Color.Black))
        Image(painterResource(picture), name, Modifier.size(size), alpha = if (lit == false) 0.45f else if (button && !focused) 0.8f else 1f, colorFilter = ColorFilter.tint(if (focused) Color.White else Palette.Gold))
        if (lit == true) Box(Modifier.align(Alignment.BottomCenter).size(4.dp).background(Palette.PaleGold, CircleShape))
    }
}

private fun clock(ms: Long) = (ms.coerceAtLeast(0) / 1000).let { s -> if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60) }
