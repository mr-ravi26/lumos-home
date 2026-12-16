package home.lumos.commonroom

import home.lumos.commonroom.feature.gallery.HdPhotos
import home.lumos.commonroom.feature.gallery.arrange
import home.lumos.commonroom.feature.gallery.draw
import home.lumos.commonroom.feature.gallery.PhotoFolder
import home.lumos.commonroom.feature.gallery.Weather
import home.lumos.commonroom.feature.gallery.OpenMeteo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GallerySourcesTest {
    private val list = mapOf("Lake one.jpg" to "Lake One, Norway")

    @Test fun photographsUseOurNameAndKeepTheCredit() {
        val json = """{"query":{"pages":{"1":{"title":"File:Lake one.jpg","imageinfo":[{"thumburl":"https://x/t.jpg",
            "extmetadata":{"Artist":{"value":"<a href='x'>A &amp; B</a>"},"LicenseShortName":{"value":"CC BY-SA 4.0"}}}]},
            "2":{"title":"File:Somebody else.jpg","imageinfo":[{"thumburl":"https://x/u.jpg"}]}}}}"""
        val p = HdPhotos.parse(json, list)!!.single()
        assertEquals("Lake One, Norway", p.title)
        assertEquals("A & B, CC BY-SA 4.0, Wikimedia Commons", p.credit)
        assertNull(HdPhotos.parse("""{"batchcomplete":""}""", list))
    }

    @Test fun neverAsksForMoreThanFiftyAtOnce() {
        assertEquals(3, HdPhotos.urls((1..101).associate { "$it.jpg" to "$it" }).size)
    }

    private val stick = "/storage/1A2B-3C4D/Gallery"
    private fun albums(vararg paths: String) = arrange(paths.map { it to it })

    @Test fun foldersInsideFoldersAreAlbums() {
        val all = albums("$stick/Family/Beach Trip/IMG_1.jpg", "$stick/Family/Beach Trip/day 2/IMG_2.jpg", "$stick/Family/Mountain Trip/IMG_3.jpg", "$stick/Family/Grandma.jpg",
            "$stick/Space/Saturn.jpg", "/storage/emulated/0/Pictures/gallery/Diwali/IMG_4.jpg", "/storage/emulated/0/DCIM/Camera/IMG_5.jpg")
        assertEquals(listOf("Diwali" to "Diwali", "Family" to "Family", "Family" to "Beach Trip", "Family" to "Mountain Trip", "Space" to "Space"), all.map { it.groupName to it.name })
        assertEquals(2, all.first { it.name == "Beach Trip" }.photos.size)
        assertEquals("Beach Trip", all.first { it.name == "Beach Trip" }.photos[0].title)
        assertEquals("Saturn", all.last().photos[0].title)
        // Without a Gallery folder every folder is offered.
        assertEquals(listOf("Camera"), albums("/storage/emulated/0/DCIM/Camera/IMG_5.jpg").map { it.name })
        assertEquals(listOf("Gallery"), albums("$stick/loose.jpg").map { it.name })
    }

    @Test fun drawsOneAlbumFromWhatWasChosen() {
        val all = albums(*(1..20).map { "$stick/Family/Trip $it/a.jpg" }.toTypedArray(), "$stick/Space/a.jpg")
        repeat(50) {
            assertEquals("Family", all.draw("$stick/Family", null)!!.groupName)
            assertEquals("Trip 7", all.draw("$stick/Family/Trip 7", "$stick/Family/Trip 7")!!.name)
            assertEquals("Family", all.draw(null, "$stick/Space")!!.groupName) // never the same twice running
        }
        assertTrue((1..400).count { all.draw(null, null)!!.name == "Space" } in 120..280) // twenty trips do not crowd out Space
        assertTrue(all.draw("/storage/OTHER/Gallery/Gone", null) != null)
        assertNull(emptyList<PhotoFolder>().draw(null, null))
    }

    @Test fun weatherAndTowns() {
        assertEquals(Weather(23, "Partly cloudy"), OpenMeteo.parseWeather("""{"current":{"temperature_2m":22.6,"weather_code":2}}"""))
        assertTrue(OpenMeteo.parsePlaces("{}").isEmpty())
    }
}
