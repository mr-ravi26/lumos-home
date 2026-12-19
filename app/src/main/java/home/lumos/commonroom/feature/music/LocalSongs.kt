package home.lumos.commonroom.feature.music

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import home.lumos.commonroom.core.platform.usbFiles
import home.lumos.commonroom.core.platform.watchMedia
import home.lumos.commonroom.engine.music.Tune
import kotlinx.coroutines.flow.Flow

data class SongFolder(val name: String, val songs: List<Tune>)

/** Songs on the TV, from Android's own media index, and on any USB drive. Played in place; nothing leaves the TV. */
class LocalSongs(private val context: Context) {
    fun allowed() = context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED

    val folders: Flow<List<SongFolder>> = context.watchMedia(collection, ::read)

    @Suppress("DEPRECATION") // The file path is the only way to learn the folder on Android 9. It is only read, never opened.
    private fun read(): List<SongFolder> {
        if (!allowed()) return emptyList()
        val songs = mutableListOf<Pair<String, Tune>>()
        val known = HashSet<String>()
        try {
            context.contentResolver.query(
                collection, arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.DATA),
                "${MediaStore.Audio.Media.IS_MUSIC} != 0", null, "${MediaStore.Audio.Media.TRACK}, ${MediaStore.Audio.Media.TITLE} COLLATE NOCASE",
            )?.use { c ->
                while (c.moveToNext()) {
                    known += c.getString(3).orEmpty()
                    val folder = c.getString(3).orEmpty().substringBeforeLast('/').ifBlank { "Songs" }
                    val artist = c.getString(2).orEmpty().takeIf { it != MediaStore.UNKNOWN_STRING }.orEmpty()
                    songs += folder to Tune(ContentUris.withAppendedId(collection, c.getLong(0)), c.getString(1) ?: "Unnamed song", artist)
                }
            }
        } catch (_: RuntimeException) {
            return emptyList() // Permission revoked or the drive pulled out while reading.
        }
        // Some TVs keep USB drives out of the index, so the drives are also read directly. A file's name is its title there.
        try {
            usbFiles(SONGS).filter { it.path !in known }.forEach { f ->
                songs += f.parent.orEmpty().ifBlank { "Songs" } to Tune(Uri.fromFile(f), f.nameWithoutExtension, "")
            }
        } catch (_: SecurityException) { }
        return songs.groupBy({ it.first }, { it.second }).map { (path, all) -> SongFolder(path.substringAfterLast('/'), all) }.sortedBy { it.name.lowercase() }
    }

    companion object {
        private val SONGS = setOf("mp3", "m4a", "aac", "flac", "ogg", "opus", "wav")
        val PERMISSION = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
        private val collection = if (Build.VERSION.SDK_INT >= 29) MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL) else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    }
}
