package home.lumos.commonroom.core.design

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Column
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
) {
    val is24 = use24Hour ?: DateFormat.is24HourFormat(LocalContext.current)
    val now = rememberNow()
    Column(modifier, horizontalAlignment = horizontalAlignment) {
        Text(now.format(DateTimeFormatter.ofPattern(if (is24) "HH:mm" else "h:mm a")), style = style, color = Palette.PaleGold)
        if (showDate) Text(storybookDate(now.toLocalDate()), style = MaterialTheme.typography.titleMedium, color = Palette.Gold)
    }
}
