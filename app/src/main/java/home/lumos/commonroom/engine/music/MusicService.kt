package home.lumos.commonroom.engine.music

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/** Plays on while other screens are open. Gives way by itself when a video app asks for the sound. */
@OptIn(UnstableApi::class)
class MusicService : MediaSessionService() {
    private var session: MediaSession? = null

    /** Turning the TV off should end the music, not play it to a dark room. */
    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) { session?.player?.pause() }
    }

    override fun onCreate() {
        super.onCreate()
        val web = DefaultHttpDataSource.Factory().setUserAgent("AndroidTV-PictureFrame/1.0")
        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(this, web)))
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        player.addListener(SkipBroken(player))
        session = MediaSession.Builder(this, player).setCallback(Rebuild()).build()
        registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF))
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    override fun onDestroy() {
        unregisterReceiver(screenOff)
        session?.run { player.release(); release() }
        session = null
        super.onDestroy()
    }

    /** One damaged song should not end the whole list, but a list of nothing else must not spin for ever. */
    private class SkipBroken(private val player: Player) : Player.Listener {
        private var inARow = 0
        override fun onIsPlayingChanged(isPlaying: Boolean) { if (isPlaying) inARow = 0 }
        override fun onPlayerError(error: PlaybackException) {
            // Only songs repeat as a whole list. A station that fails says so instead of turning into another one.
            if (player.repeatMode == Player.REPEAT_MODE_ALL && player.mediaItemCount > 1 && player.hasNextMediaItem() && ++inARow < minOf(5, player.mediaItemCount)) {
                player.seekToNextMediaItem()
                player.prepare()
            }
        }
    }

    /** Addresses do not survive the trip through the session, so they travel in the request and are put back here. */
    private inner class Rebuild : MediaSession.Callback {
        override fun onAddMediaItems(session: MediaSession, controller: MediaSession.ControllerInfo, items: MutableList<MediaItem>): ListenableFuture<MutableList<MediaItem>> {
            if (controller.packageName != packageName) return Futures.immediateFailedFuture(SecurityException("Only this app chooses the music"))
            return Futures.immediateFuture(items.map { it.buildUpon().setUri(it.requestMetadata.mediaUri).build() }.toMutableList())
        }
    }
}
