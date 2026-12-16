package home.lumos.commonroom.engine.reminders

import home.lumos.commonroom.core.data.Reminder
import home.lumos.commonroom.core.data.Repeats
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/** When the owl should come: the time set, or later if someone asked for that. */
val Reminder.alertAt: Long get() = snoozedUntil ?: dueAt

/** Null when a reminder that does not repeat has been dealt with. Counting from [Reminder.startAt] keeps "the 31st" from sliding to the 28th for good. */
fun Reminder.afterDone(now: Long, zone: ZoneId): Reminder? {
    if (repeats == Repeats.NEVER) return null
    val start = Instant.ofEpochMilli(startAt).atZone(zone)
    var n = 1L
    var next: ZonedDateTime
    do {
        next = when (repeats) {
            Repeats.DAILY -> start.plusDays(n)
            Repeats.WEEKLY -> start.plusWeeks(n)
            Repeats.MONTHLY -> start.plusMonths(n)
            else -> start.plusYears(n)
        }
        n++
    } while (next.toInstant().toEpochMilli() <= maxOf(now, dueAt))
    return copy(dueAt = next.toInstant().toEpochMilli(), snoozedUntil = null)
}

/** The next moment worth waking for, or null. Unanswered letters come round again for a few hours, then wait quietly in the Common Room. */
fun nextAlarm(reminders: List<Reminder>, now: Long): Long? {
    val coming = reminders.map { it.alertAt }.filter { it > now }.minOrNull()
    val again = (now + AGAIN).takeIf { reminders.any { r -> r.alertAt <= now && now - r.alertAt < GIVE_UP } }
    return listOfNotNull(coming, again).minOrNull()
}

const val LATER = 10 * 60_000L
private const val AGAIN = 15 * 60_000L
private const val GIVE_UP = 3 * 60 * 60_000L
