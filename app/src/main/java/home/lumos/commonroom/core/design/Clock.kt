package home.lumos.commonroom.core.design

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.key
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun rememberNow(): LocalDateTime {
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            delay(60_000L - System.currentTimeMillis() % 60_000L)
            value = LocalDateTime.now()
        }
    }
    return now
}

/** "Wednesday, the 16th of December" in English; other languages use their normal date order. */
fun storybookDate(date: LocalDate, locale: Locale = Locale.getDefault()): String {
    if (locale.language != "en") return date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", locale))
    val d = date.dayOfMonth
    val suffix = if (d in 11..13) "th" else when (d % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }
    return date.format(DateTimeFormatter.ofPattern("EEEE", locale)) + ", the $d$suffix of " +
        date.format(DateTimeFormatter.ofPattern("MMMM", locale))
}

@Composable
fun ClockText(
    use24Hour: Boolean?,
    showDate: Boolean,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.displayMedium,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    dateStyle: TextStyle = MaterialTheme.typography.titleMedium,
) {
    val is24 = use24Hour ?: DateFormat.is24HourFormat(LocalContext.current)
    val now = rememberNow()
    Column(modifier, horizontalAlignment = horizontalAlignment) {
        RollingText(now.format(DateTimeFormatter.ofPattern(if (is24) "HH:mm" else "h:mm a")), style.copy(fontFamily = Type.Numbers))
        if (showDate) Text(storybookDate(now.toLocalDate()), style = dateStyle, color = Palette.Gold)
    }
}

/**
 * Each character that changes drifts softly: the old one rises a little and fades, the new one rises from just below.
 * Characters are matched from the right, so "12:59 PM" to "1:00 PM" moves only the digits that changed.
 */
@Composable
private fun RollingText(text: String, style: TextStyle) {
    Row {
        text.forEachIndexed { i, c ->
            key(text.length - i) {
                AnimatedContent(
                    c, label = "clock",
                    transitionSpec = {
                        val ease = FastOutSlowInEasing
                        (slideInVertically(tween(900, delayMillis = 150, easing = ease)) { it / 3 } + fadeIn(tween(900, delayMillis = 150, easing = ease))) togetherWith
                            (slideOutVertically(tween(900, easing = ease)) { -it / 3 } + fadeOut(tween(600, easing = ease))) using
                            // No clipping and no width animation: the digits float, and the line never jolts.
                            SizeTransform(clip = false) { _, _ -> snap() }
                    },
                ) { Text(it.toString(), style = style, color = Palette.PaleGold) }
            }
        }
    }
}
