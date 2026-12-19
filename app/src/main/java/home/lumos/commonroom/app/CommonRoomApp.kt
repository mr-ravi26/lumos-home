package home.lumos.commonroom.app

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import home.lumos.commonroom.core.data.CommonRoomDatabase
import home.lumos.commonroom.core.data.Defaults
import home.lumos.commonroom.core.data.SettingsStore
import home.lumos.commonroom.core.design.Type
import home.lumos.commonroom.core.net.Web
import home.lumos.commonroom.core.platform.InstalledApps
import home.lumos.commonroom.engine.music.MusicPlayer
import home.lumos.commonroom.engine.reminders.Reminders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import okio.Path.Companion.toOkioPath

class CommonRoomApp : Application(), SingletonImageLoader.Factory {
    val database by lazy { CommonRoomDatabase.create(this) }
    val settings by lazy { SettingsStore(this) }
    val installedApps by lazy { InstalledApps(this) }
    val web by lazy { Web(this) }
    val music by lazy { MusicPlayer(this) }
    val reminders by lazy { Reminders(this, database.routines(), scope) }
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** When the TV was last turned on or woken, for the opening. Starting the app counts, since that happens when the TV starts. */
    val wokeAt = MutableStateFlow(SystemClock.elapsedRealtime())

    override fun onCreate() {
        super.onCreate()
        Type.use(assets)
        reminders.start()
        registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) { wokeAt.value = SystemClock.elapsedRealtime() }
        }, IntentFilter(Intent.ACTION_SCREEN_ON))
        scope.launch {
            database.scenes().seed(Defaults.scenes)
            database.launcher().seedWidgets(Defaults.widgets)
            database.launcher().seedSpells(Defaults.spells)
            // The Photos and Gallery tiles became one Gallery.
            database.launcher().renameSpell("gallery", "Photos", "Gallery")
            if (database.routines().count() == 0) database.routines().insertAll(Defaults.routines)
        }
    }

    override fun newImageLoader(context: PlatformContext) = ImageLoader.Builder(context)
        .components { add(OkHttpNetworkFetcherFactory(callFactory = { web.client })) }
        // Enough for several hundred gallery pictures, so the gallery still works without a connection.
        .diskCache { DiskCache.Builder().directory(cacheDir.resolve("pictures").toOkioPath()).maxSizeBytes(300L * 1024 * 1024).build() }
        .build()
}
