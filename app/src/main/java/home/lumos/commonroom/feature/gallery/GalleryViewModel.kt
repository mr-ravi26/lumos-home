package home.lumos.commonroom.feature.gallery

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Precision
import coil3.size.Scale
import coil3.toBitmap
import home.lumos.commonroom.app.CommonRoomApp
import home.lumos.commonroom.core.data.FamilySettings
import home.lumos.commonroom.core.data.PictureSource
import home.lumos.commonroom.core.data.Place
import home.lumos.commonroom.engine.ambience.DayPart
import home.lumos.commonroom.engine.ambience.artwork
import home.lumos.commonroom.engine.ambience.dayPart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalTime

/** [fill] is false for upright and very wide photos, which are shown whole over a soft wash of their own colours ([blurred]). */
data class Shown(val picture: Picture, val image: Bitmap, val blurred: Bitmap, val fill: Boolean)

data class WeatherNow(val place: String, val weather: Weather, val at: Long)

/** What to show: a set of pictures, and for the family's own photos, one folder or null for a different one each time. */
data class Pick(val source: PictureSource, val folder: String?)

/** Why the chosen pictures are not on screen, if they are not. */
enum class Trouble { NO_PERMISSION, NO_PHOTOS, OFFLINE }

@OptIn(ExperimentalCoroutinesApi::class)
class GalleryViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as CommonRoomApp
    private val loader get() = SingletonImageLoader.get(app)
    private val local = LocalPhotos(app)
    private val settings = app.settings.settings
    private val steps = Channel<Int>(Channel.CONFLATED)
    private val access = MutableStateFlow(0)

    private val _shown = MutableStateFlow<Shown?>(null)
    val shown: StateFlow<Shown?> = _shown.asStateFlow()
    private val _trouble = MutableStateFlow<Trouble?>(null)
    val trouble: StateFlow<Trouble?> = _trouble.asStateFlow()
    private val _weather = MutableStateFlow<WeatherNow?>(null)
    val weather: StateFlow<WeatherNow?> = _weather.asStateFlow()

    /** Read again when photo access is granted, because Android does not announce that. */
    private val localFolders = access.flatMapLatest { local.folders }
    val folders: StateFlow<List<PhotoFolder>> = localFolders.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun step(by: Int) { steps.trySend(by) }
    fun photosAllowed() = local.allowed()

    /** The photo index can take a moment to notice new access, so an empty answer is asked again a few times. */
    fun photoAccessChanged() {
        rereading?.cancel()
        rereading = viewModelScope.launch {
            for (wait in listOf(0L, 2_000L, 5_000L)) {
                delay(wait)
                if (wait > 0 && (folders.value.isNotEmpty() || !local.allowed())) break
                access.value++
            }
        }
    }
    private var rereading: Job? = null

    fun change(edit: (FamilySettings) -> FamilySettings) { viewModelScope.launch { app.settings.update(edit) } }
    suspend fun findPlaces(name: String): List<Place>? = app.web.live(OpenMeteo.searchUrl(name), OpenMeteo::parsePlaces)

    /** Runs only while the gallery is on screen: the caller cancels it when the gallery goes away. Without a [pick], shows the screensaver's choice. */
    suspend fun play(pick: Pick?, info: Boolean) = coroutineScope {
        launch {
            settings.map { if (pick != null) pick.source to pick.folder else it.pictureSource to it.photoFolder }.distinctUntilChanged().collectLatest { (source, folder) ->
                if (source == PictureSource.DEVICE) {
                    // Access is part of what is compared, so granting it clears the message even when there are no photos.
                    // A surprise is drawn once each time the gallery opens or the TV wakes up, and then kept.
                    var drawn: String? = null
                    localFolders.map { all ->
                        val one = all.firstOrNull { it.id == drawn } ?: all.draw(folder, lastDrawn)?.also { drawn = it.id; lastDrawn = it.id }
                        local.allowed() to one?.photos.orEmpty()
                    }.distinctUntilChanged().collectLatest { (_, photos) -> slideshow(source, photos) }
                } else {
                    slideshow(source, emptyList())
                }
            }
        }
        if (info) {
            launch { settings.map { it.weatherPlace }.distinctUntilChanged().collectLatest { keepWeather(it) } }
        }
    }

    private suspend fun slideshow(source: PictureSource, photos: List<Picture>): Unit = coroutineScope {
        // A slow or missing connection must not leave the screen empty.
        launch {
            delay(FIRST_WAIT)
            if (_shown.value == null) load(backgrounds[dayPart(LocalTime.now().hour).ordinal])?.let { _shown.compareAndSet(null, it) }
        }
        var pictures = gather(source, photos)
        var usable = pictures.isNotEmpty()
        val problem = when {
            source == PictureSource.DEVICE && !local.allowed() -> Trouble.NO_PERMISSION
            source == PictureSource.DEVICE && !usable -> Trouble.NO_PHOTOS
            !usable -> Trouble.OFFLINE
            else -> null
        }
        _trouble.value = problem
        if (!usable) pictures = backgrounds.shuffled()
        var i = 0
        var failures = 0
        var direction = 1
        var cutOffAt = 0L
        val failed = mutableSetOf<Picture>()
        while (true) {
            val next = load(pictures[i.mod(pictures.size)])
            if (next == null) {
                failed += pictures[i.mod(pictures.size)]
                if (++failures >= GIVE_UP) {
                    // Offline: carry on with everything already saved on the TV, or the Common Room.
                    val saved = pool(source, photos).filter { it !in failed && isSaved(it) }.shuffled()
                    pictures = saved.ifEmpty { backgrounds.shuffled() }
                    if (saved.isEmpty()) usable = false
                    if (saved.all { it in backgrounds }) _trouble.value = if (source == PictureSource.DEVICE) Trouble.NO_PHOTOS else Trouble.OFFLINE
                    cutOffAt = System.currentTimeMillis()
                    failures = 0
                }
                i += direction
                continue
            }
            failures = 0
            _shown.value = next
            val preload = launch { load(pictures[(i + 1).mod(pictures.size)]) }
            // Changing the interval in the options restarts the wait.
            val step = waitForStep()
            preload.cancel()
            val retryDue = cutOffAt > 0 && System.currentTimeMillis() - cutOffAt > RETRY
            if (retryDue || !usable && source != PictureSource.DEFAULT) {
                val retry = gather(source, photos)
                cutOffAt = 0
                failed.clear()
                if (retry.isNotEmpty()) { pictures = retry; usable = true; _trouble.value = null; i = 0; continue }
            }
            direction = if (step < 0) -1 else 1
            i += step
        }
    }

    private suspend fun waitForStep(): Int = coroutineScope {
        val timer = launch { settings.map { it.slideMinutes }.distinctUntilChanged().collectLatest { delay(it * 60_000L); steps.send(1) } }
        steps.receive().also { timer.cancel() }
    }

    /** Everything this gallery could show. */
    private suspend fun pool(source: PictureSource, photos: List<Picture>): List<Picture> = when (source) {
        PictureSource.DEFAULT -> backgrounds
        PictureSource.DEVICE -> photos
        PictureSource.NATURE -> photographs("nature", HdLists.nature)
        PictureSource.PLACES -> photographs("places", HdLists.places)
    }

    /** One question after another: Commons turns away callers who hurry. The key changes with the list, so an update is never hidden by an old answer. */
    private suspend fun photographs(name: String, list: Map<String, String>): List<Picture> = HdPhotos.urls(list).flatMapIndexed { i, url ->
        app.web.cached("hd-$name-$i-${list.hashCode()}", WEEK, { url }, { HdPhotos.parse(it, list) })?.value.orEmpty()
    }

    private suspend fun gather(source: PictureSource, photos: List<Picture>): List<Picture> {
        val all = pool(source, photos).shuffled()
        if (source != PictureSource.DEFAULT) return all
        // Begin with the Common Room in the light outside right now.
        val now = backgrounds[dayPart(LocalTime.now().hour).ordinal]
        return listOf(now) + (all - now)
    }

    private suspend fun keepWeather(place: Place?) {
        _weather.value = null
        if (place == null) return
        val key = "${place.latitude}_${place.longitude}"
        while (true) {
            val w = app.web.cached("now-$key", FRESH, { OpenMeteo.weatherUrl(place) }, OpenMeteo::parseWeather)
            val now = System.currentTimeMillis()
            // Yesterday's weather is worse than none.
            _weather.value = w?.takeIf { now - it.at < STALE }?.let { WeatherNow(place.name.substringBefore(','), it.value, it.at) }
            delay(REFRESH)
        }
    }

    private suspend fun load(picture: Picture): Shown? {
        val request = ImageRequest.Builder(app).data(picture.data).size(1920, 1080).precision(Precision.INEXACT)
            .scale(if (picture.fit == Fit.FILL) Scale.FILL else Scale.FIT).allowHardware(false).build()
        val image = (loader.execute(request) as? SuccessResult)?.image?.toBitmap() ?: return null
        val ratio = image.width.toFloat() / image.height
        // Just the photo's colours, three across and two down: stretched over the screen they make a smooth wash with no shapes or faces in it.
        val tiny = Bitmap.createScaledBitmap(Bitmap.createScaledBitmap(image, 48, 32, true), 3, 2, true)
        val fill = when (picture.fit) {
            Fit.FILL -> true
            Fit.AUTO -> ratio in 1.25f..2.4f
        }
        return Shown(picture, image, tiny, fill)
    }

    private fun isSaved(picture: Picture): Boolean = when (val d = picture.data) {
        is String -> loader.diskCache?.openSnapshot(d)?.use { true } ?: false
        else -> true // Photos and paintings are already on the TV.
    }

    private companion object {
        /** Shared with the screensaver, so the two never show the same folder one after the other. */
        @Volatile var lastDrawn: String? = null

        const val FIRST_WAIT = 600L
        const val GIVE_UP = 3
        const val RETRY = 10 * 60_000L
        const val REFRESH = 10 * 60_000L
        const val FRESH = REFRESH - 60_000L
        const val HOUR = 60 * 60_000L
        const val DAY = 24 * HOUR
        const val WEEK = 7 * DAY
        const val STALE = 12 * HOUR

        /** The three paintings behind the home screen, in the order of the day. All other pictures come from the USB stick or the internet. */
        val backgrounds = DayPart.entries.map { Picture(artwork(it), "The Common Room, ${it.name.lowercase()}") }
    }
}
