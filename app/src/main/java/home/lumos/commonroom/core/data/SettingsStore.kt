package home.lumos.commonroom.core.data

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class OverlayLevel { OFF, MINIMAL, ON }

/** The four galleries. */
enum class PictureSource { DEFAULT, NATURE, PLACES, DEVICE }

/** A town chosen by the family. Only these coordinates are sent to the weather service. */
data class Place(val name: String, val latitude: Double, val longitude: Double)

data class FamilySettings(
    val familyName: String = "",
    val welcomeLine: String = "",
    val use24Hour: Boolean? = null, // null follows the TV's own setting
    val activeSceneId: String = "common_room",
    val pictureSource: PictureSource = PictureSource.DEVICE,
    val photoFolder: String? = null, // An album, or a folder of albums to draw from; null draws from all of them
    val slideMinutes: Int = 5,
    val galleryClock: OverlayLevel = OverlayLevel.ON,
    val weatherPlace: Place? = null, // null hides the weather
    val captions: Boolean = true,
    val softZoom: Boolean = true,
    val reducedMotion: Boolean = false,
    val ambientVolume: Int = 40,
    val autoplay: Boolean = false,
    val setupComplete: Boolean = false,
)

private val Context.settingsStore by preferencesDataStore(
    name = "settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class SettingsStore(context: Context) {
    private val store = context.applicationContext.settingsStore

    val settings: Flow<FamilySettings> = store.data.map(::read)

    suspend fun update(change: (FamilySettings) -> FamilySettings) {
        store.edit { p ->
            val s = change(read(p))
            p[FAMILY] = s.familyName
            p[WELCOME] = s.welcomeLine
            if (s.use24Hour == null) p.remove(H24) else p[H24] = s.use24Hour
            p[SCENE] = s.activeSceneId
            p[SOURCE] = s.pictureSource.name
            if (s.photoFolder == null) p.remove(FOLDER) else p[FOLDER] = s.photoFolder
            p[SLIDE] = s.slideMinutes.coerceIn(1, 1440)
            p[GALLERY_CLOCK] = s.galleryClock.name
            if (s.weatherPlace == null) {
                p.remove(PLACE); p.remove(PLACE_LAT); p.remove(PLACE_LON)
            } else {
                p[PLACE] = s.weatherPlace.name; p[PLACE_LAT] = s.weatherPlace.latitude; p[PLACE_LON] = s.weatherPlace.longitude
            }
            p[CAPTIONS] = s.captions
            p[ZOOM] = s.softZoom
            p[MOTION] = s.reducedMotion
            p[VOLUME] = s.ambientVolume.coerceIn(0, 100)
            p[AUTOPLAY] = s.autoplay
            p[SETUP] = s.setupComplete
        }
    }

    private fun read(p: Preferences): FamilySettings {
        val d = FamilySettings()
        return FamilySettings(
            familyName = p[FAMILY] ?: d.familyName,
            welcomeLine = p[WELCOME] ?: d.welcomeLine,
            use24Hour = p[H24],
            activeSceneId = p[SCENE] ?: d.activeSceneId,
            pictureSource = PictureSource.entries.firstOrNull { it.name == p[SOURCE] } ?: d.pictureSource,
            photoFolder = p[FOLDER],
            slideMinutes = p[SLIDE] ?: d.slideMinutes,
            galleryClock = OverlayLevel.entries.firstOrNull { it.name == p[GALLERY_CLOCK] } ?: d.galleryClock,
            weatherPlace = p[PLACE]?.let { name -> Place(name, p[PLACE_LAT] ?: return@let null, p[PLACE_LON] ?: return@let null) },
            captions = p[CAPTIONS] ?: d.captions,
            softZoom = p[ZOOM] ?: d.softZoom,
            reducedMotion = p[MOTION] ?: d.reducedMotion,
            ambientVolume = p[VOLUME] ?: d.ambientVolume,
            autoplay = p[AUTOPLAY] ?: d.autoplay,
            setupComplete = p[SETUP] ?: d.setupComplete,
        )
    }

    private companion object {
        val FAMILY = stringPreferencesKey("family_name")
        val WELCOME = stringPreferencesKey("welcome_line")
        val H24 = booleanPreferencesKey("use_24_hour")
        val SCENE = stringPreferencesKey("active_scene")
        val SOURCE = stringPreferencesKey("picture_source")
        val FOLDER = stringPreferencesKey("photo_folder")
        val SLIDE = intPreferencesKey("slide_minutes")
        val GALLERY_CLOCK = stringPreferencesKey("gallery_clock")
        val PLACE = stringPreferencesKey("weather_place")
        val PLACE_LAT = doublePreferencesKey("weather_latitude")
        val PLACE_LON = doublePreferencesKey("weather_longitude")
        val ZOOM = booleanPreferencesKey("gallery_zoom")
        val CAPTIONS = booleanPreferencesKey("gallery_captions")
        val MOTION = booleanPreferencesKey("reduced_motion")
        val VOLUME = intPreferencesKey("ambient_volume")
        val AUTOPLAY = booleanPreferencesKey("autoplay")
        val SETUP = booleanPreferencesKey("setup_complete")
    }
}
