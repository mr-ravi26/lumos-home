package home.lumos.commonroom.engine.music

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

enum class MusicKind { SONG, RADIO, AMBIENCE }

data class Tune(val uri: Uri, val title: String, val artist: String = "", val kind: MusicKind = MusicKind.SONG)

data class NowPlaying(
    val title: String, val detail: String, val kind: MusicKind, val uri: Uri?,
    val playing: Boolean, val loading: Boolean, val failed: Boolean, val shuffle: Boolean,
)

/** The one remote control for the music. Nothing is started, and no memory used, until something is played. */
class MusicPlayer(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controller: MediaController? = null
    private var leaving: Job? = null
    private val _now = MutableStateFlow<NowPlaying?>(null)
    val now: StateFlow<NowPlaying?> = _now.asStateFlow()

    fun play(tunes: List<Tune>, start: Int) {
        val tune = tunes.getOrNull(start) ?: return
        scope.launch {
            val c = connect() ?: return@launch
            c.repeatMode = if (tune.kind == MusicKind.SONG) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_ONE
            if (tune.kind != MusicKind.SONG) c.shuffleModeEnabled = false
            c.setMediaItems(tunes.map(::item), start, 0)
            c.prepare()
            c.play()
        }
    }

    fun toggle() = with { c ->
        if (c.isPlaying || c.playbackState == Player.STATE_BUFFERING && c.playWhenReady) c.pause() else {
            // A live station has moved on while it was paused, so join it again where it is now.
            if (kind(c.currentMediaItem) == MusicKind.RADIO) { c.stop(); c.seekToDefaultPosition() }
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
            c.play()
        }
    }
    /** How far it has come and how long it is, in milliseconds. A station has no length, and some do not say how long they have been playing. */
    fun progress(): Pair<Long?, Long?> {
        val c = controller ?: return null to null
        return when (kind(c.currentMediaItem)) {
            MusicKind.SONG -> if (c.duration > 0) c.currentPosition to c.duration else null to null
            MusicKind.RADIO -> c.currentPosition.takeIf { !c.isCurrentMediaItemLive } to null
            MusicKind.AMBIENCE -> null to null
        }
    }
    fun pause() = with { it.pause() }
    fun next() = change { c -> if (c.hasNextMediaItem()) c.seekToNextMediaItem() else c.seekToDefaultPosition(0) }
    /** For a song that is well under way this goes back to its beginning first; stations and sounds have none. */
    fun previous() = change { c ->
        if (kind(c.currentMediaItem) == MusicKind.SONG) c.seekToPrevious()
        else if (c.hasPreviousMediaItem()) c.seekToPreviousMediaItem() else c.seekToDefaultPosition(c.mediaItemCount - 1)
    }
    private inline fun change(move: (MediaController) -> Unit) = with { c ->
        if (c.mediaItemCount == 0) return@with
        move(c)
        if (c.playbackState == Player.STATE_IDLE) c.prepare()
        c.play()
    }
    fun shuffle() = with { it.shuffleModeEnabled = !it.shuffleModeEnabled }

    /** Ends the music and lets the player go, which gives its memory back to the TV. */
    fun stop() {
        leaving?.cancel()
        leaving = null
        controller?.run { stop(); clearMediaItems(); release() }
        controller = null
        _now.value = null
    }

    private inline fun with(action: (MediaController) -> Unit) { controller?.let(action) }

    private suspend fun connect(): MediaController? {
        controller?.takeIf { it.isConnected }?.let { return it }
        val coming = MediaController.Builder(context, SessionToken(context, ComponentName(context, MusicService::class.java)))
            .setListener(object : MediaController.Listener {
                override fun onDisconnected(gone: MediaController) { if (controller === gone) { controller = null; _now.value = null } }
            }).buildAsync()
        val c = suspendCancellableCoroutine<MediaController?> { next ->
            coming.addListener({ next.resume(runCatching { coming.get() }.getOrNull()) }, context.mainExecutor)
        } ?: return null
        c.addListener(object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) { if (controller === c) publish(c) }
        })
        controller = c
        return c
    }

    private fun publish(c: MediaController) {
        val item = c.currentMediaItem ?: run { _now.value = null; return }
        val name = item.mediaMetadata.title?.toString().orEmpty()
        // Stations announce the song they are playing.
        val song = c.mediaMetadata.title?.toString().orEmpty().takeIf { it.isNotBlank() && it != name }
        _now.value = NowPlaying(
            name, song ?: item.mediaMetadata.artist?.toString().orEmpty(), kind(item), item.requestMetadata.mediaUri,
            playing = c.isPlaying, loading = c.playbackState == Player.STATE_BUFFERING && c.playWhenReady,
            failed = c.playerError != null, shuffle = c.shuffleModeEnabled,
        )
        // Forgotten on pause, it clears itself away and gives the TV its memory back.
        val resting = _now.value?.let { !it.playing && !it.loading } == true
        if (!resting) { leaving?.cancel(); leaving = null } else if (leaving == null) leaving = scope.launch { delay(FORGOTTEN); leaving = null; stop() }
    }

    private fun kind(item: MediaItem?) = MusicKind.entries.firstOrNull { it.name == item?.mediaId?.substringBefore(':') } ?: MusicKind.SONG

    private fun item(t: Tune) = MediaItem.Builder().setMediaId("${t.kind}:${t.uri}")
        .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(t.uri).build())
        .setMediaMetadata(MediaMetadata.Builder().setTitle(t.title).setArtist(t.artist.ifBlank { null }).build()).build()
}

private const val FORGOTTEN = 10 * 60_000L
