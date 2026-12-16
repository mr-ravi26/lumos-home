package home.lumos.commonroom

import home.lumos.commonroom.core.data.Reminder
import home.lumos.commonroom.core.data.Repeats
import home.lumos.commonroom.engine.reminders.afterDone
import home.lumos.commonroom.engine.reminders.nextAlarm
import home.lumos.commonroom.feature.music.Radio
import home.lumos.commonroom.feature.owlpost.phonePage
import home.lumos.commonroom.feature.owlpost.readLetter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class RemindersTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private fun t(text: String) = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()
    private fun r(at: String, repeats: Repeats = Repeats.NEVER) = Reminder(1, "Medicine", t(at), t(at), repeats)

    @Test fun answeringMovesARepeatAndEndsASingle() {
        assertNull(r("2026-12-16T20:00").afterDone(t("2026-12-16T20:01"), zone))
        // Three days missed still means one letter, then tomorrow's.
        assertEquals(t("2026-12-20T20:00"), r("2026-12-16T20:00", Repeats.DAILY).afterDone(t("2026-12-19T21:00"), zone)!!.dueAt)
        assertEquals(t("2027-12-16T20:00"), r("2026-12-16T20:00", Repeats.YEARLY).afterDone(t("2026-12-16T20:05"), zone)!!.dueAt)
    }

    @Test fun theThirtyFirstComesBack() {
        val feb = r("2027-01-31T09:00", Repeats.MONTHLY).afterDone(t("2027-01-31T09:01"), zone)!!
        assertEquals(t("2027-02-28T09:00"), feb.dueAt)
        assertEquals(t("2027-03-31T09:00"), feb.afterDone(t("2027-02-28T09:01"), zone)!!.dueAt)
    }

    @Test fun alarmsGoToTheNextLetterAndComeBackForUnansweredOnes() {
        val now = t("2026-12-16T20:00")
        assertNull(nextAlarm(emptyList(), now))
        assertEquals(t("2026-12-17T08:00"), nextAlarm(listOf(r("2026-12-17T08:00"), r("2026-12-18T08:00")), now))
        assertEquals(now + 15 * 60_000, nextAlarm(listOf(r("2026-12-16T19:55"), r("2026-12-17T08:00")), now))
        assertNull(nextAlarm(listOf(r("2026-12-16T09:00")), now))
        assertEquals(now + 60_000, nextAlarm(listOf(r("2026-12-16T19:00").copy(snoozedUntil = now + 60_000)), now))
    }

    @Test fun lettersFromAPhoneAreChecked() {
        val now = t("2026-12-16T20:00")
        val ok = readLetter("title=Puja+%26+aarti&when=2026-12-17T06%3A30&repeats=DAILY", zone, now)!!
        assertEquals("Puja & aarti", ok.title)
        assertEquals(t("2026-12-17T06:30"), ok.dueAt)
        assertEquals(Repeats.DAILY, ok.repeats)
        assertNull(readLetter("title=Late&when=2026-12-15T06%3A30", zone, now))
        assertNull(readLetter("title=+&when=2026-12-17T06%3A30", zone, now))
        assertNull(readLetter("title=%ZZ&when=x", zone, now))
        assertFalse(phonePage("<script>").contains("<script>"))
    }

    @Test fun radioKeepsOnlyWorkingEncryptedStations() {
        val json = """[{"stationuuid":"a","lastcheckok":1,"url_resolved":"https://x/a?visitor=1"},{"stationuuid":"b","lastcheckok":1,"url_resolved":"http://x/b"},{"stationuuid":"c","lastcheckok":0,"url_resolved":"https://x/c"}]"""
        assertEquals(mapOf("a" to "https://x/a"), Radio.parse(json))
        assertTrue(Radio.stations.all { it.address.startsWith("https://") })
    }
}
