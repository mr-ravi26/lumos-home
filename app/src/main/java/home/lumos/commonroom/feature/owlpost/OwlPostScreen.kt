package home.lumos.commonroom.feature.owlpost

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import home.lumos.commonroom.core.data.Reminder
import home.lumos.commonroom.core.data.Repeats
import home.lumos.commonroom.core.design.BookField
import home.lumos.commonroom.core.design.BookHeading
import home.lumos.commonroom.core.design.BookLine
import home.lumos.commonroom.core.design.BookPage
import home.lumos.commonroom.core.design.OpenBook
import home.lumos.commonroom.engine.reminders.Reminders
import home.lumos.commonroom.engine.reminders.alertAt
import home.lumos.commonroom.engine.reminders.whenText
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private sealed interface Leaf {
    data object List : Leaf
    data class Write(val old: Reminder?) : Leaf
    data class Read(val reminder: Reminder) : Leaf
    data object Phone : Leaf
}

@Composable
fun OwlPostScreen(reminders: Reminders, onSay: (String) -> Unit) {
    val all by reminders.all.collectAsStateWithLifecycle(emptyList())
    var leaf by remember { mutableStateOf<Leaf>(Leaf.List) }
    val scope = rememberCoroutineScope()
    BackHandler(leaf != Leaf.List) { leaf = Leaf.List }
    key(leaf) {
        when (val l = leaf) {
            Leaf.List -> Letters(all, reminders, onSay) { leaf = it }
            is Leaf.Write -> WriteLetter(l.old) { r ->
                scope.launch { reminders.save(r); onSay("Reminder set: ${whenText(r.dueAt)}."); leaf = Leaf.List }
            }
            is Leaf.Read -> ReadLetter(l.reminder, { leaf = Leaf.Write(l.reminder) }) { reminders.delete(l.reminder); leaf = Leaf.List }
            Leaf.Phone -> FromPhone(reminders)
        }
    }
}

@Composable
private fun Letters(all: List<Reminder>, reminders: Reminders, onSay: (String) -> Unit, onOpen: (Leaf) -> Unit) {
    val first = remember { FocusRequester() }
    var about by remember { mutableStateOf("") }
    var covers by remember { mutableStateOf(reminders.mayCoverApps()) }
    LifecycleResumeEffect(Unit) { covers = reminders.mayCoverApps(); onPauseOrDispose { } }
    LaunchedEffect(Unit) { first.requestFocus() }
    OpenBook(
        left = { BookPage("Reminders", null, about) },
        right = {
            BookHeading("Your Reminders")
            BookLine("Write a reminder", null, { onOpen(Leaf.Write(null)) }, Modifier.focusRequester(first), onFocus = { about = "Choose what, when and how often. It appears on this TV, with a soft chime." })
            BookLine("Send one from a phone", null, { onOpen(Leaf.Phone) }, onFocus = { about = "Much easier than typing with the remote. The phone must be on the same Wi-Fi." })
            BookLine(
                "Over other apps", if (covers) "Allowed" else "Ask the TV",
                {
                    if (covers) onSay("Reminders already appear over Netflix, YouTube and other apps.")
                    else if (!reminders.askToCoverApps()) onSay("This TV has no page for that permission. It can be given once from a computer.")
                },
                onFocus = { about = if (covers) "Reminders also appear over Netflix and YouTube. The film keeps playing." else "Reminders appear only in The Common Room until the TV allows more." },
            )
            Column(Modifier.weight(1f, fill = false).padding(top = 8.dp).verticalScroll(rememberScrollState())) {
                all.sortedBy { it.alertAt }.forEach { r ->
                    key(r.id) { BookLine(r.title, whenText(r.alertAt), { onOpen(Leaf.Read(r)) }, height = 34.dp, onFocus = { about = r.title + if (r.repeats != Repeats.NEVER) ". ${r.repeats.label}." else "." }) }
                }
            }
        },
    )
}

@Composable
private fun ReadLetter(reminder: Reminder, onChange: () -> Unit, onDelete: () -> Unit) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.requestFocus() }
    OpenBook(
        left = { BookPage("Reminder", whenText(reminder.alertAt), reminder.title) },
        right = {
            BookHeading("This Reminder")
            BookLine("Change", null, onChange, Modifier.focusRequester(first))
            BookLine("Delete", null, onDelete)
        },
    )
}

private val ideas = listOf("Medicine", "Homework", "Puja", "Birthday", "Pay a bill", "Call home", "Something else")

@Composable
private fun WriteLetter(old: Reminder?, onSave: (Reminder) -> Unit) {
    val zone = ZoneId.systemDefault()
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.requestFocus() }
    var idea by remember { mutableIntStateOf(if (old == null) 0 else ideas.lastIndex) }
    var words by remember { mutableStateOf(old?.title.orEmpty()) }
    var at by remember {
        mutableStateOf(old?.let { Instant.ofEpochMilli(it.dueAt).atZone(zone).toLocalDateTime() } ?: LocalDateTime.now().truncatedTo(ChronoUnit.HOURS).plusHours(1))
    }
    var repeats by remember { mutableStateOf(old?.repeats ?: Repeats.NEVER) }
    var help by remember { mutableStateOf("") }
    val own = idea == ideas.lastIndex
    val title = when { own -> words.trim(); words.isBlank() -> ideas[idea]; else -> "${ideas[idea]}: ${words.trim()}" }
    val arrows = "Left and right change it."
    fun format(pattern: String) = at.format(DateTimeFormatter.ofPattern(pattern))

    OpenBook(
        left = { BookPage("Reminder", format("EEE d MMM yyyy, h:mm a"), listOf(title, help).filter { it.isNotBlank() }.joinToString("\n\n")) },
        right = {
            BookHeading(if (old == null) "New Reminder" else "Change Reminder")
            @Composable
            fun Dial(label: String, value: String, modifier: Modifier = Modifier, turn: (Int) -> Unit) =
                BookLine(label, "‹  $value  ›", { turn(1) }, modifier, onFocus = { help = arrows }, onTurn = turn)
            Dial("What", ideas[idea], Modifier.focusRequester(first)) { idea = (idea + it).mod(ideas.size) }
            BookField(words, { words = it.take(80) }, if (own) "Write what it is about" else "Add a few words, if you like")
            Dial("Day", format("EEE d")) { at = at.plusDays(it.toLong()) }
            Dial("Month", format("MMMM yyyy")) { at = at.plusMonths(it.toLong()) }
            Dial("Hour", format("h a")) { at = at.withHour((at.hour + it).mod(24)) }
            Dial("Minutes", format("mm")) { at = at.withMinute(((at.minute / 5 + it) * 5).mod(60)) }
            Dial("Repeat", repeats.label) { repeats = Repeats.entries[(repeats.ordinal + it).mod(Repeats.entries.size)] }
            val time = at.atZone(zone).toInstant().toEpochMilli()
            BookLine("Save", null, {
                help = when {
                    title.isBlank() -> "Please write what it is about first."
                    time <= System.currentTimeMillis() -> "That time has already passed."
                    else -> { onSave(Reminder(old?.id ?: 0, title, time, time, repeats)); "" }
                }
            }, onFocus = { help = "" })
        },
    )
}

@Composable
private fun FromPhone(reminders: Reminders) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var address by remember { mutableStateOf<String?>("") }
    var arrived by remember { mutableStateOf<Reminder?>(null) }
    var count by remember { mutableIntStateOf(0) }
    // The page for phones closes as soon as this screen is left.
    LaunchedEffect(Unit) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            PhonePost(context.applicationContext) { r -> reminders.save(r); arrived = r; count++ }.open { address = it }
        }
    }
    OpenBook(
        left = {
            BookPage(
                "From a Phone", null,
                arrived?.let { "${if (count == 1) "Reminder added" else "$count reminders added"}: ${it.title}, ${whenText(it.dueAt)}." }
                    ?: "Point the phone's camera at the code. The phone must be on the same Wi-Fi as the TV.",
            )
        },
        right = {
            BookHeading("Scan This")
            QrCode(address)
        },
    )
}

@Composable
private fun ColumnScope.QrCode(address: String?) {
    val text = address ?: return BookHeading("No Wi-Fi network was found.")
    if (text.isEmpty()) return
    val code = remember(text) {
        val bits = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 3))
        val dots = IntArray(bits.width * bits.height) { if (bits[it % bits.width, it / bits.width]) 0xFF000000.toInt() else -1 }
        Bitmap.createBitmap(dots, bits.width, bits.height, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
    Image(code, "QR code for adding reminders", Modifier.align(Alignment.CenterHorizontally).size(250.dp).background(Color.White), filterQuality = FilterQuality.None)
}
