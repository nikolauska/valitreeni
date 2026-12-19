package app.fittracker.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

class HistoryWeek(date: LocalDate, firstDay: DayOfWeek, days: Map<LocalDate, FocusDay>) {
    private val start = date.with(TemporalAdjusters.previousOrSame(firstDay))
    val dates = (0L..6L).map(start::plusDays)
    val active = dates.count { days[it]?.anythingLogged == true }
    val completed = dates.count { Streak.status(days[it]) == DayStatus.ALL_GOALS }
}
