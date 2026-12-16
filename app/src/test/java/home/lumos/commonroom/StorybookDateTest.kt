package home.lumos.commonroom

import home.lumos.commonroom.core.design.storybookDate
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class StorybookDateTest {
    private fun day(d: Int) = storybookDate(LocalDate.of(2026, 12, d), Locale.UK).substringAfter("the ").substringBefore(" of")

    @Test fun usesTheRightEnding() = assertEquals(
        listOf("1st", "2nd", "3rd", "4th", "11th", "12th", "13th", "21st", "22nd", "23rd", "31st"),
        listOf(1, 2, 3, 4, 11, 12, 13, 21, 22, 23, 31).map(::day),
    )

    @Test fun readsAsASentence() =
        assertEquals("Wednesday, the 16th of December", storybookDate(LocalDate.of(2026, 12, 16), Locale.UK))
}
