package home.lumos.commonroom.core.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.io.File

/** Reads now and again whenever Android's media index changes, or a USB drive is plugged in or removed. */
@OptIn(FlowPreview::class)
fun <T> Context.watchMedia(collection: Uri, read: () -> T): Flow<T> = callbackFlow {
    val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) { trySend(Unit) }
    }
    val drives = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) { trySend(Unit) }
    }
    contentResolver.registerContentObserver(collection, true, observer)
    registerReceiver(drives, IntentFilter().apply {
        listOf(Intent.ACTION_MEDIA_MOUNTED, Intent.ACTION_MEDIA_UNMOUNTED, Intent.ACTION_MEDIA_REMOVED, Intent.ACTION_MEDIA_EJECT).forEach(::addAction)
        addDataScheme("file")
    })
    trySend(Unit)
    awaitClose { contentResolver.unregisterContentObserver(observer); unregisterReceiver(drives) }
}.conflate().debounce(300).map { read() }.distinctUntilChanged().flowOn(Dispatchers.IO)

/**
 * Files on USB drives, read straight from the drive. Some TVs (Xiaomi among them) keep USB drives out of Android's media index,
 * so the index alone would never show them. [under] limits the search to those folders at the top of each drive, matched without
 * regard to case; null searches the whole drive. Hidden folders are skipped, and the search stops at [limit] files.
 */
fun usbFiles(extensions: Set<String>, under: List<String>? = null, limit: Int = 5_000): List<File> {
    val drives = File("/storage").listFiles().orEmpty().filter { it.isDirectory && it.name != "emulated" && it.name != "self" }
    val found = mutableListOf<File>()
    fun walk(dir: File, depth: Int) {
        if (depth > 6 || found.size >= limit) return
        for (f in dir.listFiles().orEmpty().sortedBy { it.name.lowercase() }) {
            if (f.name.startsWith(".") || f.name == "LOST.DIR") continue
            if (f.isDirectory) walk(f, depth + 1)
            else if (f.extension.lowercase() in extensions && found.size < limit) found += f
        }
    }
    for (drive in drives) {
        if (under == null) { walk(drive, 0); continue }
        for (path in under) {
            // Each step of the path is matched without regard to case: "gallery" and "Gallery" are the same folder.
            val dir = path.split('/').fold<String, File?>(drive) { at, part -> at?.listFiles()?.firstOrNull { it.isDirectory && it.name.equals(part, ignoreCase = true) } }
            if (dir != null) walk(dir, 0)
        }
    }
    return found
}
