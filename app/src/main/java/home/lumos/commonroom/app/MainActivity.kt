package home.lumos.commonroom.app

import android.content.Intent
import android.os.SystemClock
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import home.lumos.commonroom.core.platform.Sleep
import home.lumos.commonroom.feature.home.Goodnight
import home.lumos.commonroom.feature.home.WakeUp
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import home.lumos.commonroom.core.data.Reminder
import home.lumos.commonroom.core.design.CommonRoomTheme
import home.lumos.commonroom.core.design.LocalWand
import home.lumos.commonroom.core.design.Palette
import home.lumos.commonroom.core.design.WandLight
import home.lumos.commonroom.core.design.castOnOk
import home.lumos.commonroom.engine.ambience.SceneBackdrop
import home.lumos.commonroom.engine.reminders.OwlLetter
import home.lumos.commonroom.engine.reminders.Reminders
import home.lumos.commonroom.engine.reminders.alertAt
import home.lumos.commonroom.feature.apps.AppsScreen
import home.lumos.commonroom.feature.gallery.GalleryScreen
import home.lumos.commonroom.feature.home.HomeScreen
import home.lumos.commonroom.feature.home.HouseRoom
import home.lumos.commonroom.feature.inputs.InputsScreen
import home.lumos.commonroom.feature.music.MusicScreen
import home.lumos.commonroom.feature.owlpost.OwlPostScreen
import home.lumos.commonroom.feature.spellbook.Spellbook
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val model: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { CommonRoomTheme { Root(model) } }
    }

    /** The Home button re-delivers our launch intent, so it always lands on the Common Room. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        model.goHome()
    }

    override fun onResume() {
        super.onResume()
        model.reminders.inFront = true
        model.reminders.closeWindow()
        model.reminders.tick()
    }

    override fun onPause() {
        model.reminders.inFront = false
        super.onPause()
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            model.toggleSpellbook()
            return true
        }
        return super.onKeyUp(keyCode, event)
    }
}

/** Its own window, so whatever was on screen keeps its place and gets the remote back afterwards. */
@Composable
private fun Letter(letter: Reminder, more: Int, reminders: Reminders) {
    LaunchedEffect(letter.id, letter.alertAt) { reminders.chime() }
    Dialog({ reminders.later(letter) }, DialogProperties(usePlatformDefaultWidth = false)) {
        key(letter.id, letter.alertAt) { OwlLetter(letter, more, { reminders.done(letter) }, { reminders.later(letter) }) }
    }
}

@Composable
private fun Root(model: MainViewModel) {
    val nav by model.nav.collectAsStateWithLifecycle()
    val settings by model.settings.collectAsStateWithLifecycle()
    val scenes by model.scenes.collectAsStateWithLifecycle()
    val widgets by model.widgets.collectAsStateWithLifecycle()
    val apps by model.apps.collectAsStateWithLifecycle()
    val spells by model.spells.collectAsStateWithLifecycle()
    val playing by model.music.now.collectAsStateWithLifecycle()
    val waiting by model.waiting.collectAsStateWithLifecycle()
    val upcoming by model.upcoming.collectAsStateWithLifecycle()
    val message by model.message.collectAsStateWithLifecycle()

    BackHandler { model.back() }
    val wand = LocalWand.current
    Box(Modifier.fillMaxSize().background(Palette.Ink).castOnOk(wand, !settings.reducedMotion)) {
        val pictures = nav.surface in setOf(Surface.GALLERY, Surface.NOX)
        // The gallery covers the whole screen, so the room behind it rests.
        if (!pictures) SceneBackdrop(scenes.firstOrNull { it.id == settings.activeSceneId } ?: scenes.firstOrNull(), settings.reducedMotion)
        // Recomposing on overlay close gives focus back to the screen underneath.
        key(nav.spellbookOpen) {
            when (nav.surface) {
                Surface.HOME -> HomeScreen(settings, widgets, playing, upcoming, model.music) { room ->
                    when (room) {
                        HouseRoom.GREAT_HALL -> model.open(Surface.APPS)
                        HouseRoom.OBSERVATORY -> model.open(Surface.GALLERY)
                        HouseRoom.SPELLBOOK -> model.toggleSpellbook()
                        HouseRoom.POTIONS -> model.open(Surface.MUSIC)
                        HouseRoom.OWL_POST -> model.open(Surface.OWL_POST)
                        HouseRoom.GOODNIGHT -> model.goodnight()
                    }
                }
                Surface.GALLERY, Surface.NOX -> GalleryScreen(nav.surface, settings)
                Surface.MUSIC -> MusicScreen(model.music, model.web)
                Surface.OWL_POST -> OwlPostScreen(model.reminders, model::say)
                Surface.INPUTS -> InputsScreen(remember { model.tvInputs() }, model::openInput, model::openTvSettings)
                Surface.APPS -> AppsScreen(apps, model::launchApp, model::toggleFavourite, model::openTvSettings) { model.open(Surface.INPUTS) }
            }
        }
        if (nav.spellbookOpen) {
            Spellbook(spells.filter { it.enabled && it.actionId in MainViewModel.AVAILABLE }, model::cast)
        }
        WandLight(wand, nav)

        // The opening, each time the TV is turned on or woken, if the home page is what it wakes to. A cold start can take this TV 20 seconds and more.
        val woke by model.wokeAt.collectAsStateWithLifecycle()
        var opening by remember(woke) { mutableStateOf(!settings.reducedMotion && SystemClock.elapsedRealtime() - woke < 60_000) }
        if (opening && nav.surface == Surface.HOME && !nav.spellbookOpen) WakeUp(settings) { opening = false }

        // Goodnight lets the curtain fall, then turns the TV off. Until it is switched on in the TV's accessibility settings, it opens them instead.
        val night by model.goodnight.collectAsStateWithLifecycle()
        if (night) {
            if (Sleep.allowed()) Goodnight(settings) { model.asleep() }
            else LaunchedEffect(Unit) { model.notAllowedYet() }
        }
        waiting.firstOrNull()?.let { letter -> Letter(letter, waiting.size - 1, model.reminders) }
        message?.let {
            LaunchedEffect(it) { delay(5_000); model.clearMessage() }
            Text(
                it,
                Modifier.align(Alignment.TopCenter).padding(27.dp).background(Palette.Bronze, RoundedCornerShape(8.dp)).padding(16.dp),
                color = Palette.Parchment,
            )
        }
    }
}
