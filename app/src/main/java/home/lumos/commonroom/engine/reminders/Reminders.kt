package home.lumos.commonroom.engine.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import home.lumos.commonroom.R
import home.lumos.commonroom.app.CommonRoomApp
import home.lumos.commonroom.core.data.Reminder
import home.lumos.commonroom.core.data.RoutineDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId

/** Keeps the family's reminders, sets Android's alarm for the next one, and brings the letter when it is time. */
class Reminders(private val context: Context, private val dao: RoutineDao, private val scope: CoroutineScope) {
    val all: Flow<List<Reminder>> = dao.reminders()
    private val clock = MutableStateFlow(System.currentTimeMillis())

    /** Letters whose time has come and that nobody has answered, oldest first. */
    val waiting: Flow<List<Reminder>> = combine(all, clock) { list, now -> list.filter { it.alertAt <= now }.sortedBy { it.alertAt } }.distinctUntilChanged()

    /** True while The Common Room itself is on screen; it then shows the letter, and no window over other apps is needed. */
    @Volatile var inFront = false

    /** True while our gallery is the screensaver. It covers every other window, so it shows the letters itself. */
    @Volatile var screensaver = false
    private val _onScreensaver = MutableStateFlow<List<Reminder>>(emptyList())
    val onScreensaver = _onScreensaver.asStateFlow()
    fun nextOnScreensaver() { _onScreensaver.update { it.drop(1) } }
    fun clearScreensaver() { _onScreensaver.value = emptyList() }

    private val window by lazy { LetterWindow(context, ::done, ::later) }

    fun start() { scope.launch { all.distinctUntilChanged().collect { tick(); setAlarm(it) } } }

    /** After the TV starts, an update or a clock change, because Android forgets or misplaces alarms then. */
    suspend fun refresh() { tick(); setAlarm(all.first()) }
    fun tick() { clock.value = System.currentTimeMillis() }

    fun done(r: Reminder) { scope.launch { r.afterDone(System.currentTimeMillis(), ZoneId.systemDefault())?.let { dao.saveReminder(it) } ?: dao.deleteReminder(r) } }
    fun later(r: Reminder) { scope.launch { dao.saveReminder(r.copy(snoozedUntil = System.currentTimeMillis() + LATER)) } }
    suspend fun save(r: Reminder) = dao.saveReminder(r)
    fun delete(r: Reminder) { scope.launch { dao.deleteReminder(r) } }

    /** The alarm rang. */
    suspend fun deliver() {
        tick()
        val list = all.first()
        val letters = list.filter { it.alertAt <= System.currentTimeMillis() }.sortedBy { it.alertAt }
        setAlarm(list)
        val awake = context.getSystemService(PowerManager::class.java).isInteractive
        if (letters.isEmpty() || !awake) return
        if (screensaver) { _onScreensaver.value = letters; withContext(Dispatchers.Main) { chime() }; return }
        if (inFront || !mayCoverApps()) return
        withContext(Dispatchers.Main) { window.show(letters); chime() }
    }

    fun closeWindow() { window.close() }

    fun mayCoverApps() = Settings.canDrawOverlays(context)

    /** Returns false on TVs whose settings leave this page out. */
    fun askToCoverApps(): Boolean = try {
        context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }

    /** Plays over whatever is on without pausing it. */
    fun chime() {
        val sound = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        MediaPlayer.create(context, R.raw.chime, sound, 0)?.run { setOnCompletionListener { it.release() }; start() }
    }

    private fun setAlarm(list: List<Reminder>) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val ring = PendingIntent.getBroadcast(
            context, 0, Intent(context, ReminderReceiver::class.java).setAction(ReminderReceiver.RING), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val at = nextAlarm(list, System.currentTimeMillis()) ?: return alarms.cancel(ring)
        if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, ring)
        else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, ring)
    }
}

/** For start-up and clock changes it is enough that the app process starts or looks again; only [RING] brings a letter. Start-up also opens the Common Room. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as CommonRoomApp
        // Google's launcher outranks this one as the TV's home, so when the TV has started the Common Room opens itself, with its opening.
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            (context.packageManager.getLeanbackLaunchIntentForPackage(context.packageName) ?: context.packageManager.getLaunchIntentForPackage(context.packageName))?.let {
                try { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: RuntimeException) { }
            }
        }
        val hold = goAsync()
        app.scope.launch {
            try {
                if (intent.action == RING) app.reminders.deliver() else app.reminders.refresh()
            } finally {
                hold.finish()
            }
        }
    }

    companion object { const val RING = "home.lumos.commonroom.RING" }
}
