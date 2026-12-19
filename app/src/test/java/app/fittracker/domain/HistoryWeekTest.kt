package app.fittracker.domain

import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryWeekTest {
    private val sunday = LocalDate.of(2027, 1, 3)
    private val full = FocusDay(listOf(true), true)
    private val days = mapOf(sunday.minusDays(1) to full, sunday to FocusDay(listOf(false), true))

    @Test fun weekStartsOnTheLocalFirstDay() {
        val week = HistoryWeek(sunday, DayOfWeek.SUNDAY, days)
        assertEquals(sunday, week.dates.first())
        assertEquals(1, week.active)
        assertEquals(0, week.completed)
    }

    @Test fun previousWeekStopsBeforeTheSelectedWeek() {
        val week = HistoryWeek(sunday.minusWeeks(1), DayOfWeek.SUNDAY, days)
        assertEquals(sunday.minusDays(1), week.dates.last())
        assertEquals(1, week.active)
        assertEquals(1, week.completed)
    }

    @Test fun mondayWeekIncludesBothWeekendDaysAcrossNewYear() {
        val week = HistoryWeek(sunday, DayOfWeek.MONDAY, days)
        assertEquals(LocalDate.of(2026, 12, 28), week.dates.first())
        assertEquals(2, week.active)
        assertEquals(1, week.completed)
    }
}
