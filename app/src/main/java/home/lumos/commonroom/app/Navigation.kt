package home.lumos.commonroom.app

/** PHOTOS is the gallery showing only the family's photos; NOX is the gallery with pictures and nothing else. */
enum class Surface { HOME, GALLERY, PHOTOS, NOX, APPS, INPUTS, MUSIC, OWL_POST }

/** What is on screen. The Spellbook is an overlay above any surface. */
data class NavState(val surface: Surface = Surface.HOME, val spellbookOpen: Boolean = false) {
    /** REM-07: close the overlay first, then return to home; home itself never exits. */
    fun back(): NavState = when {
        spellbookOpen -> copy(spellbookOpen = false)
        else -> NavState()
    }

    fun open(target: Surface) = NavState(target)
    fun toggleSpellbook() = copy(spellbookOpen = !spellbookOpen)
}
