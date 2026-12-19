package home.lumos.commonroom.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import home.lumos.commonroom.core.data.AppShortcut
import home.lumos.commonroom.core.data.FamilySettings
import home.lumos.commonroom.core.platform.Sleep
import home.lumos.commonroom.core.data.Favourites
import home.lumos.commonroom.core.data.Reminder
import home.lumos.commonroom.core.data.Scene
import home.lumos.commonroom.core.data.SpellMapping
import home.lumos.commonroom.core.data.WidgetConfig
import home.lumos.commonroom.core.platform.InstalledApp
import home.lumos.commonroom.core.platform.TvControls
import home.lumos.commonroom.core.platform.TvInput
import home.lumos.commonroom.engine.reminders.alertAt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AppEntry(val app: InstalledApp, val label: String, val favourite: Boolean)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as CommonRoomApp
    private val launcher = app.database.launcher()
    private val tv = TvControls(app)

    private val _nav = MutableStateFlow(NavState())
    val nav: StateFlow<NavState> = _nav.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    val music = app.music
    val wokeAt = app.wokeAt

    private val _goodnight = MutableStateFlow(false)
    /** True while the Goodnight curtain falls. */
    val goodnight: StateFlow<Boolean> = _goodnight.asStateFlow()
    fun goodnight() { music.pause(); goHome(); _goodnight.value = true }
    /** At the end of the curtain: the TV's own power menu, where the family chooses to turn it off. */
    fun asleep() {
        _goodnight.value = false
        if (!Sleep.powerMenu()) say("The TV's power menu didn't open. Use the remote's power button.")
    }
    fun notAllowedYet() {
        _goodnight.value = false
        if (Sleep.ask(app)) say("Turn on \"Common Room Goodnight\" here, then choose Goodnight again.")
        // Xiaomi's TVs leave the Accessibility page out.
        else say("This TV's settings have no Accessibility page, so Goodnight has to be switched on from a computer. The README explains how.")
    }
    val reminders = app.reminders
    val web = app.web
    val waiting = app.reminders.waiting.state(emptyList<Reminder>())
    val upcoming = app.reminders.all.map { all -> all.filter { it.alertAt > System.currentTimeMillis() }.minByOrNull { it.alertAt } }.state(null)

    val settings = app.settings.settings.state(FamilySettings())
    val scenes = app.database.scenes().scenes().state(emptyList<Scene>())
    val widgets = launcher.widgets().state(emptyList<WidgetConfig>())
    val spells = launcher.spells().state(emptyList<SpellMapping>())
    private val shortcuts = launcher.shortcuts().state(emptyList<AppShortcut>())

    val apps = combine(app.installedApps.apps, shortcuts) { installed, saved ->
        val byPackage = saved.associateBy { it.packageName }
        installed.filter { byPackage[it.packageName]?.hidden != true }.map {
            val s = byPackage[it.packageName]
            AppEntry(it, s?.labelOverride ?: it.label, s?.favourite == true)
        }.sortedWith(compareBy({ !it.favourite }, { byPackage[it.app.packageName]?.takeIf { s -> s.favourite }?.position ?: 0 }))
    }.state(emptyList())

    init {
        // Only apps without a saved entry are touched, so removing one from favourites sticks.
        viewModelScope.launch {
            combine(app.installedApps.apps, launcher.shortcuts()) { installed, saved ->
                val known = saved.map { it.packageName }.toSet()
                installed.filter { it.packageName !in known }.mapNotNull { a ->
                    Favourites.position(a.packageName, a.label)?.let { AppShortcut(a.packageName, favourite = true, position = it) }
                }
            }.collect { if (it.isNotEmpty()) launcher.saveShortcuts(it) }
        }
    }

    private fun <T> Flow<T>.state(initial: T) =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    /** The wand's light is seen first, then the thing happens. A newer wish replaces one still on its way. */
    private fun soon(action: () -> Unit) {
        coming?.cancel()
        coming = viewModelScope.launch { if (!settings.value.reducedMotion) delay(WAND); action() }
    }
    private var coming: Job? = null

    fun back() { coming?.cancel(); _nav.update { it.back() } }
    fun goHome() { coming?.cancel(); _nav.value = NavState() }
    fun open(surface: Surface) = soon { _nav.update { it.open(surface) } }
    fun toggleSpellbook() = soon { _nav.update { it.toggleSpellbook() } }
    fun say(text: String) { _message.value = text }
    fun clearMessage() { _message.value = null }

    fun launchApp(entry: AppEntry) = soon {
        if (!app.installedApps.launch(entry.app.packageName)) {
            _message.value = "${entry.label} can't be opened. Hold OK on it to move it out of your favourites."
        }
    }

    fun tvInputs(): List<TvInput> = tv.inputs()
    /** What is plugged in brings its own sound, and the TV does not always ask ours to be quiet. */
    fun openInput(input: TvInput) = soon { if (tv.openInput(input.id)) music.pause() else say("The TV won't open ${input.name} from here.") }
    fun openTvSettings() = soon { if (!tv.openSettings()) say("The TV's settings can't be opened from here.") }

    fun toggleFavourite(entry: AppEntry) {
        viewModelScope.launch {
            val saved = shortcuts.value
            val current = saved.firstOrNull { it.packageName == entry.app.packageName }
                ?: AppShortcut(entry.app.packageName)
            val next = maxOf(saved.maxOfOrNull { it.position } ?: 0, Favourites.size) + 1
            launcher.saveShortcuts(
                listOf(current.copy(favourite = !current.favourite, position = if (current.favourite) current.position else next)),
            )
        }
    }

    fun selectScene(id: String) {
        viewModelScope.launch { app.settings.update { it.copy(activeSceneId = id) } }
    }

    fun cast(spell: SpellMapping) {
        when (spell.actionId) {
            "lumos", "dismiss" -> goHome()
            "nox" -> { music.pause(); open(Surface.NOX) }
            "music" -> open(Surface.MUSIC)
            "gallery" -> open(Surface.GALLERY)
            "apps" -> open(Surface.APPS)
            "settings" -> openTvSettings()
            "fireplace" -> { selectScene("common_room"); goHome() }
            "refresh" -> goHome()
            "goodnight" -> goodnight()
        }
    }

    companion object {
        private const val WAND = 170L

        /** Only spells that already do something are offered (REM-04). */
        val AVAILABLE = setOf("lumos", "nox", "apps", "music", "gallery", "fireplace", "settings", "refresh", "dismiss", "goodnight")
    }
}
