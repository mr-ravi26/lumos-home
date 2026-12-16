package home.lumos.commonroom.feature.gallery

import org.json.JSONObject
import java.net.URLEncoder

/** FILL always covers the screen. AUTO shows upright and very wide pictures whole. */
enum class Fit { AUTO, FILL }

/** [data] is anything the image loader can open: a web address, a content Uri or one of our own drawables. */
data class Picture(val data: Any, val title: String = "", val credit: String = "", val fit: Fit = Fit.AUTO)

private fun String.words() = replace(Regex("<[^>]*>"), " ").replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&#039;", "'")
    .replace("&nbsp;", " ").replace(Regex("\\s+"), " ").trim()

private fun q(text: String) = URLEncoder.encode(text, "UTF-8")

/**
 * Photographs voted "Featured picture" on Wikimedia Commons, each at least 3840 pixels wide and close to the shape of a TV.
 * Every one was looked at before it was put on the lists in HdLists.kt: automatic choices mix in road signs and street lamps.
 */
object HdPhotos {
    private const val AT_ONCE = 50 // The most names Commons accepts in one question.

    fun urls(list: Map<String, String>) = list.keys.chunked(AT_ONCE).map { names ->
        "https://commons.wikimedia.org/w/api.php?action=query&format=json&titles=${q(names.joinToString("|") { "File:$it" })}" +
            "&prop=imageinfo&iiprop=${q("url|extmetadata")}&iiextmetadatafilter=${q("LicenseShortName|Artist")}&iiurlwidth=1920"
    }

    fun parse(json: String, list: Map<String, String>): List<Picture>? {
        val pages = JSONObject(json).optJSONObject("query")?.optJSONObject("pages") ?: return null
        return pages.keys().asSequence().mapNotNull { id ->
            val page = pages.getJSONObject(id)
            val name = list[page.optString("title").removePrefix("File:")] ?: return@mapNotNull null
            val info = page.optJSONArray("imageinfo")?.optJSONObject(0) ?: return@mapNotNull null
            val link = info.optString("thumburl").ifBlank { return@mapNotNull null }
            val meta = info.optJSONObject("extmetadata")
            fun field(key: String) = meta?.optJSONObject(key)?.optString("value").orEmpty().words()
            val credit = listOf(field("Artist").let { if (it.length > 26) it.take(25).trim() + "…" else it }, field("LicenseShortName"), "Wikimedia Commons")
            Picture(link, name, credit.filter { it.isNotBlank() }.joinToString(", "), Fit.FILL)
        }.toList().ifEmpty { null }
    }
}
