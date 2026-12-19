package home.lumos.commonroom.core.data

import home.lumos.commonroom.BuildConfig

/** Editable starting content. Everything is seeded once and never overwrites the family's changes. */
object Defaults {
    const val FAMILY_NAME = BuildConfig.FAMILY_NAME
    const val HOUSE_NAME = "Common Room"

    val scenes = listOf(
        Scene("common_room", "Common Room", backgroundColor = 0xFF2A1014, accentColor = 0xFFD9A441, effect = "firelight", position = 0),
        Scene("castle_grounds", "Castle Grounds", backgroundColor = 0xFF14202B, accentColor = 0xFFB9C7A0, position = 1),
        Scene("astronomy_tower", "Astronomy Tower", backgroundColor = 0xFF0B1030, accentColor = 0xFFC9D4FF, effect = "stars", position = 2),
        Scene("library", "Library", backgroundColor = 0xFF23170D, accentColor = 0xFFE0B878, position = 3),
        Scene("enchanted_forest", "Enchanted Forest", backgroundColor = 0xFF0C1F18, accentColor = 0xFF9FD3A8, effect = "particles", position = 4),
        Scene("sacred_sanctuary", "Sacred Sanctuary", backgroundColor = 0xFF2B1A08, accentColor = 0xFFF2C14E, position = 5),
        Scene("family_gallery", "Family Gallery", backgroundColor = 0xFF15151C, accentColor = 0xFFEAD9B0, position = 6),
    )

    val widgets = listOf(
        WidgetConfig("clock", true, WidgetPosition.TOP_START),
        WidgetConfig("weather", false, WidgetPosition.TOP_END),
        WidgetConfig("music", true, WidgetPosition.BOTTOM_START),
    )

    val spells = listOf(
        "lumos" to ("Lumos" to "Show home"),
        "nox" to ("Nox" to "Pictures only"),
        "apps" to ("Accio Apps" to "All apps"),
        "music" to ("Accio Music" to "Music"),
        "gallery" to ("Expecto Patronum" to "Gallery"),
        "fireplace" to ("Incendio" to "Fireplace scene"),
        "settings" to ("Alohomora" to "Settings"),
        "refresh" to ("Reparo" to "Refresh screen"),
        "dismiss" to ("Mischief Managed" to "Close all"),
        "goodnight" to ("Goodnight" to "Goodnight"),
    ).mapIndexed { i, (id, labels) -> SpellMapping(id, labels.first, labels.second, position = i) }

    /** Schedules start disabled, so nothing changes by itself until someone turns it on. */
    val routines = listOf(
        Routine(name = "Morning", startMinute = 6 * 60 + 30, sceneId = "castle_grounds"),
        Routine(name = "Afternoon Calm", startMinute = 13 * 60, sceneId = "library"),
        Routine(name = "Krishna Sandhya", startMinute = 18 * 60, sceneId = "sacred_sanctuary"),
        Routine(name = "Common Room Evening", startMinute = 19 * 60 + 30, sceneId = "common_room"),
        Routine(name = "Movie Night", sceneId = "astronomy_tower"),
        Routine(name = "Nox", startMinute = 22 * 60 + 30, sceneId = "astronomy_tower", artMode = true, showDock = false),
    ).mapIndexed { i, r -> r.copy(position = i) }
}
