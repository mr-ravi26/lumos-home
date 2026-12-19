package home.lumos.commonroom.engine.reminders

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import home.lumos.commonroom.R
import home.lumos.commonroom.core.data.Reminder
import home.lumos.commonroom.core.design.Palette
import home.lumos.commonroom.core.design.Type
import home.lumos.commonroom.core.design.WordPlaque
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** The same letter at home and over other apps. Back means "later". */
@Composable
fun OwlLetter(reminder: Reminder, more: Int, onDone: () -> Unit, onLater: () -> Unit) {
    val first = remember { FocusRequester() }
    val arrived = remember { System.currentTimeMillis() }
    LaunchedEffect(Unit) { first.requestFocus() }
    // Whoever is pressing buttons in a film at this very moment should not answer a letter they have not read.
    fun read(action: () -> Unit) { if (System.currentTimeMillis() - arrived > 1_200) action() }
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier.onPreviewKeyEvent {
            if (it.key == Key.Back) { if (it.type == KeyEventType.KeyUp) read(onLater); true } else false
        }.padding(24.dp).background(Palette.Ink.copy(alpha = 0.94f), shape).border(BorderStroke(1.5.dp, Palette.Gold), shape).padding(16.dp),
        Arrangement.spacedBy(18.dp), Alignment.CenterVertically,
    ) {
        Image(painterResource(R.drawable.tile_owl_post), null, Modifier.size(150.dp, 100.dp).clip(RoundedCornerShape(6.dp)), contentScale = ContentScale.Crop)
        Column(Modifier.width(380.dp)) {
            Text("Reminder", style = MaterialTheme.typography.headlineMedium.merge(Type.title(18f, 24f)), color = Palette.Gold)
            Text(reminder.title, style = MaterialTheme.typography.displayMedium.copy(fontSize = 24.sp, lineHeight = 31.sp), color = Palette.Parchment, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Text(
                whenText(reminder.dueAt) + if (more > 0) ".  $more more waiting" else "",
                style = MaterialTheme.typography.displayMedium.copy(fontSize = 14.sp, lineHeight = 20.sp), color = Palette.Gold,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            WordPlaque("Done", { read(onDone) }, Modifier.focusRequester(first))
            WordPlaque("In 10 minutes", { read(onLater) })
        }
    }
}

fun whenText(at: Long, today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): String {
    val t = Instant.ofEpochMilli(at).atZone(zone)
    val day = when (t.toLocalDate()) {
        today -> "Today"
        today.plusDays(1) -> "Tomorrow"
        today.minusDays(1) -> "Yesterday"
        else -> t.format(DateTimeFormatter.ofPattern(if (t.year == today.year) "EEE d MMM" else "EEE d MMM yyyy"))
    }
    return "$day, ${t.format(DateTimeFormatter.ofPattern("h:mm a"))}"
}
