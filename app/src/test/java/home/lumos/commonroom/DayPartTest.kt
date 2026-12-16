package home.lumos.commonroom

import home.lumos.commonroom.engine.ambience.DayPart
import home.lumos.commonroom.engine.ambience.dayPart
import org.junit.Assert.assertEquals
import org.junit.Test

class DayPartTest {
    @Test fun theRoomFollowsTheClock() {
        assertEquals(listOf(DayPart.NIGHT, DayPart.DAY, DayPart.DAY, DayPart.EVENING, DayPart.EVENING, DayPart.NIGHT), listOf(6, 7, 15, 16, 18, 19).map(::dayPart))
    }
}
