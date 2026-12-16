package home.lumos.commonroom

import home.lumos.commonroom.core.data.Favourites
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FavouritesTest {
    @Test fun knownTvAppsKeepTheFamilysOrder() = assertEquals(
        (0..5).toList(),
        listOf("in.startv.hotstar", "com.google.android.youtube.tv", "com.google.android.youtube.tvkids", "com.amazon.amazonvideo.livingroom", "com.netflix.ninja", "com.android.vending")
            .map { Favourites.position(it, "") },
    )

    @Test fun labelsHelpWhenAMakerRenamesThePackage() {
        assertEquals(0, Favourites.position("x", "JioHotstar"))
        assertEquals(1, Favourites.position("x", "YouTube"))
        assertEquals(2, Favourites.position("x", "YouTube Kids"))
        assertEquals(5, Favourites.position("x", "Google Play Store"))
    }

    @Test fun otherAppsAreLeftAlone() {
        assertNull(Favourites.position("x", "YouTube Music"))
        assertNull(Favourites.position("x", "Settings"))
    }
}
