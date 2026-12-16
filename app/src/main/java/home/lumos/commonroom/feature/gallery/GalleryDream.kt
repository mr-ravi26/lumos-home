package home.lumos.commonroom.feature.gallery

import android.service.dreams.DreamService
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import home.lumos.commonroom.app.CommonRoomApp
import home.lumos.commonroom.core.design.CommonRoomTheme
import home.lumos.commonroom.core.platform.WindowOwner
import home.lumos.commonroom.engine.music.MusicPlayer
import home.lumos.commonroom.engine.reminders.OwlLetter
import home.lumos.commonroom.engine.reminders.alertAt
import home.lumos.commonroom.feature.music.PlayerStrip
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The gallery as the TV's screensaver. Any button ends it and goes back to whatever was on, except that OK, left and right
 * control the music if any was playing.
 * Android draws a screensaver above every other window, so a reminder that comes due is shown in here.
 */
class GalleryDream : DreamService() {
    private val app get() = application as CommonRoomApp
    private val owner = WindowOwner()
    private lateinit var model: GalleryViewModel
    private var playing: Job? = null
    /** Music paused before the screensaver began does not count: then OK should simply wake the TV. */
    private var musical by mutableStateOf(false)

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = true // Buttons come to dispatchKeyEvent, so a reminder can be answered.
        isFullscreen = true
        model = ViewModelProvider(owner, ViewModelProvider.AndroidViewModelFactory.getInstance(application))[GalleryViewModel::class.java]
        owner.moveTo(Lifecycle.State.CREATED)
        setContentView(ComposeView(this).apply {
            owner.attachTo(this)
            setContent {
                val settings by app.settings.settings.collectAsStateWithLifecycle(null)
                val now by app.music.now.collectAsStateWithLifecycle()
                val letters by app.reminders.onScreensaver.collectAsStateWithLifecycle()
                CommonRoomTheme {
                    Box(Modifier.fillMaxSize().background(Color.Black)) {
                        settings?.let { GalleryPictures(it, model, now?.takeIf { musical }?.let { n -> { place -> PlayerStrip(n, app.music, buttons = false, place) } }) }
                        letters.firstOrNull()?.let { letter ->
                            key(letter.id, letter.alertAt) {
                                // Unanswered, it leaves the picture alone again and comes back later.
                                LaunchedEffect(Unit) { delay(60_000); app.reminders.clearScreensaver() }
                                Box(Modifier.fillMaxSize(), Alignment.TopCenter) {
                                    OwlLetter(letter, letters.size - 1, { app.reminders.done(letter); app.reminders.nextOnScreensaver() }, { app.reminders.later(letter); app.reminders.nextOnScreensaver() })
                                }
                            }
                        }
                    }
                }
            }
        })
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        app.reminders.screensaver = true
        owner.moveTo(Lifecycle.State.RESUMED)
        playing = owner.lifecycleScope.launch {
            launch { app.music.now.collect { if (it == null) musical = false else if (it.playing) musical = true } }
            model.play(null, info = true)
        }
    }

    override fun onDreamingStopped() {
        rest()
        super.onDreamingStopped()
    }

    override fun onDetachedFromWindow() {
        rest()
        owner.moveTo(Lifecycle.State.DESTROYED)
        super.onDetachedFromWindow()
    }

    private fun rest() {
        playing?.cancel()
        playing = null
        app.reminders.screensaver = false
        app.reminders.clearScreensaver()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (app.reminders.onScreensaver.value.isNotEmpty()) return super.dispatchKeyEvent(event)
        if (musical) controls[event.keyCode]?.let { act ->
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) app.music.act()
            return true
        }
        // On release, so the app underneath does not receive the second half of the press. Releases left over from answering a reminder do not count.
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) pressed = event.keyCode
        else if (event.action == KeyEvent.ACTION_UP && event.keyCode == pressed) wakeUp()
        return true
    }
    private var pressed = 0
    private val controls: Map<Int, MusicPlayer.() -> Unit> = mapOf(
        KeyEvent.KEYCODE_DPAD_CENTER to { toggle() }, KeyEvent.KEYCODE_ENTER to { toggle() }, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE to { toggle() },
        KeyEvent.KEYCODE_DPAD_LEFT to { previous() }, KeyEvent.KEYCODE_DPAD_RIGHT to { next() },
    )

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (app.reminders.onScreensaver.value.isNotEmpty()) return super.dispatchTouchEvent(event)
        wakeUp()
        return true
    }
}
