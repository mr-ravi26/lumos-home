package home.lumos.commonroom

import home.lumos.commonroom.app.NavState
import home.lumos.commonroom.app.Surface
import org.junit.Assert.assertEquals
import org.junit.Test

class NavStateTest {
    @Test fun backClosesTheOverlayBeforeLeavingTheScreen() {
        val gallery = NavState(Surface.GALLERY, spellbookOpen = true)
        assertEquals(NavState(Surface.GALLERY), gallery.back())
        assertEquals(NavState(Surface.HOME), gallery.back().back())
    }

    @Test fun backAtHomeStaysAtHome() = assertEquals(NavState(), NavState().back())

    @Test fun openingAScreenClosesTheSpellbook() =
        assertEquals(NavState(Surface.APPS), NavState(Surface.GALLERY, true).open(Surface.APPS))
}
