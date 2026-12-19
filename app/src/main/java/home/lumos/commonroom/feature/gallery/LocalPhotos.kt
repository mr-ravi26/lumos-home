package home.lumos.commonroom.feature.gallery

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import home.lumos.commonroom.core.platform.usbFiles
import home.lumos.commonroom.core.platform.watchMedia
import kotlinx.coroutines.flow.Flow
import kotlin.random.Random

/**
 * One album, whose pictures are shown together. [id] is its path. [group] is the folder directly inside "Gallery" that it belongs to:
 * ".../Gallery/Family" for ".../Gallery/Family/Beach Trip", and the album itself where there is nothing deeper.
 */
data class PhotoFolder(val id: String, val group: String, val photos: List<Picture>) {
    val name get() = id.substringAfterLast('/')
    val groupName get() = group.substringAfterLast('/')
}

/** Photos on the TV, from Android's own media index, and in the Gallery folder of any USB drive. They are read in place and never leave the TV. */
class LocalPhotos(private val context: Context) {
    fun allowed() = context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED

    /** Folder titles are never logged. */
    val folders: Flow<List<PhotoFolder>> = context.watchMedia(collection, ::read)

    @Suppress("DEPRECATION") // The file path is the only way to learn the folders on Android 9. It is only read, never opened.
    private fun read(): List<PhotoFolder> {
        if (!allowed()) return emptyList()
        val photos = mutableListOf<Pair<String, Any>>()
        try {
            context.contentResolver.query(
                collection, arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.DATA), null, null, "${MediaStore.Images.Media.DATE_ADDED} DESC",
            )?.use { c -> while (c.moveToNext()) c.getString(1).orEmpty().let { photos += it to ContentUris.withAppendedId(collection, c.getLong(0)) } }
        } catch (_: RuntimeException) {
            return emptyList() // Permission revoked or the drive pulled out while reading.
        }
        val known = photos.mapTo(HashSet()) { it.first }
        val fromUsb = try {
            usbFiles(PICTURES, listOf("Gallery", "Pictures/Gallery")).filter { it.path !in known }.map { it.path to (it as Any) }
        } catch (_: SecurityException) { emptyList() }
        return arrange(photos + fromUsb)
    }

    companion object {
        private val PICTURES = setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "gif", "bmp")
        val PERMISSION = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE
        private val collection = if (Build.VERSION.SDK_INT >= 29) MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL) else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    }
}

/**
 * Groups files into albums. When there is a folder called "Gallery" at the top of a drive (or in Pictures), only what is inside it counts:
 * Gallery/Family/Beach Trip is an album of its own, together with everything deeper down, and so are pictures lying loose in Gallery/Family.
 */
fun arrange(files: List<Pair<String, Any>>): List<PhotoFolder> {
    val inGallery = files.mapNotNull { (path, file) -> ALBUM.find(path)?.let { Triple(it.groupValues[1] + it.groupValues[2], it.groupValues[1], path to file) } }
    return inGallery.ifEmpty { files.map { (path, file) -> path.substringBeforeLast('/').let { Triple(it, it, path to file) } } }
        .groupBy({ it.first to it.second }, { it.third })
        .map { (album, found) -> PhotoFolder(album.first, album.second, found.map { (path, file) -> Picture(file, title(path, album.first)) }) }
        .sortedWith(compareBy({ it.groupName.lowercase() }, { it.group }, { it.id.lowercase() }))
}

/** Group 1 is Gallery/Family, or Gallery itself for pictures lying loose in it. Group 2 is /Beach Trip, or empty. */
private val ALBUM = Regex("^(/storage/(?:emulated/\\d+|[^/]+)/(?:Pictures/)?Gallery(?:/[^/]+(?=/))?)((?:/[^/]+(?=/))?)/.*", RegexOption.IGNORE_CASE)

/** "Diagon Alley.jpg" was named by a person; "IMG_2041.jpg" was named by a camera, and then the album says more. */
private fun title(path: String, album: String): String {
    val file = path.substringAfterLast('/').substringBeforeLast('.')
    return if (file.length > 3 && file.none { it.isDigit() || it == '_' }) file else album.substringAfterLast('/')
}

/**
 * The album to show. [chosen] is an album, a folder of albums, or null for all of them. The folder is drawn first and then one album in it,
 * so twenty trips under Family do not crowd out Space. The album shown last time is left out if there is any other.
 */
fun List<PhotoFolder>.draw(chosen: String?, last: String?, random: Random = Random): PhotoFolder? {
    val open = filter { chosen == null || it.id == chosen || it.group == chosen }.ifEmpty { this } // A different USB stick may not have the chosen folder.
    val fresh = open.filter { it.id != last }.ifEmpty { open }
    return fresh.groupBy { it.group }.values.randomOrNull(random)?.randomOrNull(random)
}
