package home.lumos.commonroom.feature.gallery

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import home.lumos.commonroom.core.design.Flourish
import home.lumos.commonroom.core.design.Type
import home.lumos.commonroom.core.design.Crest
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import home.lumos.commonroom.app.Surface
import home.lumos.commonroom.core.data.Defaults
import home.lumos.commonroom.core.data.FamilySettings
import home.lumos.commonroom.core.data.OverlayLevel
import home.lumos.commonroom.core.data.PictureSource
import home.lumos.commonroom.core.design.ClockText
import home.lumos.commonroom.core.design.Palette
import home.lumos.commonroom.core.design.scripted
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.random.Random

/**
 * The gallery opens on the list of everything it can show; Nox goes straight to the screensaver's pictures with nothing written on them.
 * In a slideshow, left/right changes the picture, OK opens the options and Back returns to the list.
 */
@Composable
fun GalleryScreen(surface: Surface, settings: FamilySettings, model: GalleryViewModel = viewModel()) {
    if (surface == Surface.NOX) return Slideshow(null, quiet = true, settings, model)
    var pick by remember { mutableStateOf<Pick?>(null) }
    var options by remember { mutableStateOf(false) }
    val askForPhotos = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { model.photoAccessChanged() }
    LifecycleResumeEffect(Unit) { model.photoAccessChanged(); onPauseOrDispose { } }
    // Asked once, on the way in, since the family's own folders are the first thing on the list.
    LaunchedEffect(Unit) { if (!model.photosAllowed()) askForPhotos.launch(LocalPhotos.PERMISSION) }
    val p = pick
    when {
        p != null -> { BackHandler { pick = null }; Slideshow(p, quiet = false, settings, model) }
        options -> { BackHandler { options = false }; Box(Modifier.fillMaxSize().background(Color.Black)) { GalleryOptions(settings, model) } }
        else -> GalleryPicker(settings, model, { pick = it }, { askForPhotos.launch(LocalPhotos.PERMISSION) }) { options = true }
    }
}

@Composable
private fun Slideshow(pick: Pick?, quiet: Boolean, settings: FamilySettings, model: GalleryViewModel) {
    val source = pick?.source ?: settings.pictureSource
    val shown by model.shown.collectAsStateWithLifecycle()
    val trouble by model.trouble.collectAsStateWithLifecycle()
    var options by remember { mutableStateOf(false) }
    val owner = LocalLifecycleOwner.current
    val view = LocalView.current

    LaunchedEffect(pick) { owner.repeatOnLifecycle(Lifecycle.State.STARTED) { model.play(pick, info = !quiet) } }
    // A picture frame that falls asleep is no use, so the TV's own screensaver waits.
    DisposableEffect(Unit) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }

    val askForPhotos = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { model.photoAccessChanged() }
    // Also covers access given in the TV's own settings while this screen was waiting underneath.
    LifecycleResumeEffect(Unit) { model.photoAccessChanged(); onPauseOrDispose { } }
    // Asked once, when someone settles on their own photos; stepping past that choice in the options does not ask.
    var asked by remember { mutableStateOf(false) }
    LaunchedEffect(source, options) {
        if (source == PictureSource.DEVICE && !options && !asked && !model.photosAllowed()) { asked = true; askForPhotos.launch(LocalPhotos.PERMISSION) }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        PictureWall(shown, settings.reducedMotion, settings.softZoom && !settings.reducedMotion && !options)
        if (options) {
            BackHandler { options = false }
            GalleryOptions(settings, model)
        } else {
            val focus = remember { FocusRequester() }
            LaunchedEffect(Unit) { focus.requestFocus() }
            Box(
                Modifier.fillMaxSize().focusRequester(focus).onKeyEvent {
                    val handled = it.key in setOf(Key.DirectionLeft, Key.DirectionRight, Key.DirectionCenter, Key.Enter)
                    if (handled && it.type == KeyEventType.KeyUp) when (it.key) {
                        Key.DirectionLeft -> model.step(-1)
                        Key.DirectionRight -> model.step(1)
                        else -> options = true
                    }
                    handled
                }.focusable(),
            ) { if (!quiet) Information(settings, shown, trouble, model) }
        }
    }
}

/** Only the pictures and what is written on them, for the screensaver. [card] sits at the bottom in the middle. */
@Composable
fun GalleryPictures(settings: FamilySettings, model: GalleryViewModel, card: (@Composable (Modifier) -> Unit)?) {
    val shown by model.shown.collectAsStateWithLifecycle()
    PictureWall(shown, settings.reducedMotion, settings.softZoom && !settings.reducedMotion)
    Information(settings, shown, null, model, hint = false, card, header = true)
}

@Composable
private fun PictureWall(shown: Shown?, still: Boolean, zoom: Boolean) {
    // The very first picture arrives quickly; later ones melt into each other.
    var arrived by remember { mutableStateOf(false) }
    LaunchedEffect(shown != null) { if (shown != null) { delay(500); arrived = true } }
    Crossfade(shown, animationSpec = if (still) snap() else tween(if (arrived) 1_800 else 400), label = "picture") { s ->
        if (s == null) return@Crossfade
        val drift = remember { mutableFloatStateOf(0f) }
        val way = remember { Random.nextInt(4) }
        if (zoom) LaunchedEffect(Unit) { softly { drift.floatValue += it } }
        val image = remember(s) { s.image.asImageBitmap() }
        val blurred = remember(s) { s.blurred.asImageBitmap() }
        Box(Modifier.fillMaxSize()) {
            if (!s.fill) {
                Image(blurred, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = FilterQuality.High)
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)))
            }
            Image(
                image, s.picture.title.ifBlank { null },
                Modifier.fillMaxSize().graphicsLayer {
                    // In and out again, starting and turning gently. A picture shown whole stays inside the screen's edges.
                    val p = (1f - cos(drift.floatValue * PI.toFloat() / ZOOM_SECONDS)) / 2f
                    val z = if (s.fill) 1f + 0.09f * p else 1f - 0.05f * (1f - p)
                    scaleX = z; scaleY = z
                    if (s.fill) {
                        translationX = (if (way % 2 == 0) 1 else -1) * (z - 1f) * size.width * 0.3f
                        translationY = (if (way < 2) 1 else -1) * (z - 1f) * size.height * 0.3f
                    }
                },
                contentScale = if (s.fill) ContentScale.Crop else ContentScale.Fit, filterQuality = FilterQuality.Medium,
            )
        }
    }
}

/** Every second screen refresh is plenty for movement this slow, and halves the work for the TV. */
private suspend fun softly(step: (Float) -> Unit) {
    var last = withFrameNanos { it }
    while (true) withFrameNanos { now ->
        if (now - last >= 30_000_000L) { step(((now - last) / 1e9f).coerceAtMost(0.1f)); last = now }
    }
}

private const val ZOOM_SECONDS = 45f

@Composable
private fun Information(settings: FamilySettings, shown: Shown?, trouble: Trouble?, model: GalleryViewModel, hint: Boolean = true, card: (@Composable (Modifier) -> Unit)? = null, header: Boolean = false) {
    val weather by model.weather.collectAsStateWithLifecycle()
    val is24 = settings.use24Hour ?: DateFormat.is24HourFormat(LocalContext.current)
    val clock = DateTimeFormatter.ofPattern(if (is24) "HH:mm" else "h:mm a")
    val type = MaterialTheme.typography
    val small = type.titleMedium.copy(fontSize = 14.sp, lineHeight = 19.sp)
    val named = settings.captions && shown != null && trouble == null
    val bare = settings.galleryClock == OverlayLevel.OFF && weather == null && !named

    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                0f to Color.Black.copy(alpha = 0.65f), (if (header) 0.24f else 0.2f) to Color.Transparent,
                0.72f to Color.Transparent, 1f to Color.Black.copy(alpha = if (bare) 0f else 0.7f),
            ),
        ),
    ) {
        // Nothing written on the picture moves when the minute changes: it looked like a glitch, and the TVs this is for are LCD, which do not burn in.
        Box(Modifier.fillMaxSize().padding(horizontal = 42.dp, vertical = 26.dp)) {
            if (header) {
                // The home page's crest, name, welcome line and flourish, about half the size and close to the top, so the photo stays clear.
                Column(Modifier.align(Alignment.TopCenter).offset(y = (-16).dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Crest(Modifier.height(72.dp))
                    Text(
                        scripted(settings.familyName.ifBlank { Defaults.FAMILY_NAME }), Modifier.offset(y = (-2).dp),
                        style = type.displayLarge.merge(Type.title(28f, 34f)), color = Palette.PaleGold, textAlign = TextAlign.Center, maxLines = 1,
                    )
                    Text(
                        settings.welcomeLine.ifBlank { Defaults.HOUSE_NAME }, Modifier.offset(y = (-4).dp),
                        style = type.bodyLarge.copy(fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 3.sp), color = Palette.PaleGold,
                    )
                    Flourish(Modifier.width(80.dp).offset(y = (-2).dp))
                }
            } else Text(
                scripted(settings.familyName.ifBlank { Defaults.FAMILY_NAME }), Modifier.align(Alignment.TopCenter).offset(y = (-14).dp),
                style = type.headlineMedium.merge(Type.title(34f, 42f)), color = Palette.PaleGold, maxLines = 1,
            )
            trouble?.let { Text(explain(it), Modifier.align(Alignment.TopStart).widthIn(max = 320.dp), style = type.titleMedium, color = Palette.PaleGold) }
            if (hint) Hint(Modifier.align(Alignment.TopStart), trouble == null)

            // As high as on the home page, where the pictures stand below it.
            // On the screensaver there are no pictures to stand above, so it sits on the bottom line with the clock.
            card?.invoke(Modifier.align(Alignment.BottomCenter).padding(bottom = if (header) 4.dp else 116.dp))

            // Time and weather share one left edge; the picture's name sits on the same bottom line, across the screen.
            Column(Modifier.align(Alignment.BottomStart).widthIn(max = 480.dp)) {
                if (settings.galleryClock != OverlayLevel.OFF) {
                    ClockText(
                        settings.use24Hour, showDate = settings.galleryClock == OverlayLevel.ON,
                        // Big, to be read from across the room.
                        style = type.displayMedium.copy(fontSize = 64.sp, lineHeight = 72.sp),
                        dateStyle = type.titleMedium.copy(fontSize = 22.sp, lineHeight = 28.sp),
                    )
                }
                weather?.let { w ->
                    Text(
                        listOf("${w.weather.now}°", w.place, w.weather.sky).filter { it.isNotBlank() }.joinToString("  "),
                        style = type.titleMedium.copy(fontSize = 22.sp, lineHeight = 28.sp), color = Palette.Parchment, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    if (System.currentTimeMillis() - w.at > 2 * 3_600_000L) {
                        Text("Last updated ${Instant.ofEpochMilli(w.at).atZone(ZoneId.systemDefault()).format(clock)}", style = small, color = Palette.Gold)
                    }
                }
            }
            if (named) {
                val p = shown!!.picture
                Column(Modifier.align(Alignment.BottomEnd).widthIn(max = 380.dp), horizontalAlignment = Alignment.End) {
                    if (p.title.isNotBlank()) Text(p.title, style = small.copy(fontSize = 21.sp, lineHeight = 27.sp, fontStyle = FontStyle.Italic), color = Palette.Parchment, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (p.credit.isNotBlank()) Text(p.credit, style = small.copy(fontSize = 14.sp, lineHeight = 19.sp), color = Palette.Parchment.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Shown for a few seconds on arrival, then gone. */
@Composable
private fun Hint(modifier: Modifier, allowed: Boolean) {
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) { delay(7_000); visible = false }
    if (visible && allowed) {
        Text("Left or right: change picture.  OK: options.", modifier, style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp), color = Palette.PaleGold)
    }
}

private fun explain(trouble: Trouble) = when (trouble) {
    Trouble.NO_PERMISSION -> "Your photos need permission. Press OK, then choose \"Allow photos\"."
    Trouble.NO_PHOTOS -> "No pictures found yet. Plug in a USB stick with a folder called Gallery, and put your folders inside it."
    Trouble.OFFLINE -> "The internet can't be reached, so here is the Common Room for now."
}
