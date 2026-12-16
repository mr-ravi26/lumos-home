package home.lumos.commonroom.core.data

/** The family's chosen apps. Each is hung on the home screen the first time it is found installed. */
object Favourites {
    private class Choice(val keyword: String, vararg val packages: String)

    // Order matters: "YouTube Kids" must not be taken for "YouTube".
    private val choices = listOf(
        Choice("hotstar", "in.startv.hotstar"),
        Choice("youtube", "com.google.android.youtube.tv"),
        Choice("youtube kids", "com.google.android.youtube.tvkids"),
        Choice("prime video", "com.amazon.amazonvideo.livingroom"),
        Choice("netflix", "com.netflix.ninja"),
        Choice("play store", "com.android.vending"),
    )
    val size get() = choices.size

    /** Place in the row, or null. Labels are a fallback because TV makers ship apps under other package names. */
    fun position(packageName: String, label: String): Int? {
        choices.indexOfFirst { packageName in it.packages }.takeIf { it >= 0 }?.let { return it }
        val name = label.trim().lowercase()
        return choices.indexOfFirst { if (it.keyword == "hotstar") it.keyword in name else name == it.keyword || name == "google ${it.keyword}" }
            .takeIf { it >= 0 }
    }
}
