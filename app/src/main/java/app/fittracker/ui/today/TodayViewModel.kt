package app.fittracker.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.fittracker.FitApp
import app.fittracker.data.DayView
import app.fittracker.domain.LogSource
import app.fittracker.domain.Streak
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TodayUiState(
    val day: DayView,
    val sets: Int,
    val streak: Int,
    val newMoves: Set<Long>,
    val nextReminderAt: Instant?,
    val missedReminderAt: Instant?,
    val paused: Boolean,
)

/** How far back history is loaded for the streak; a longer streak simply shows as this many days. */
private const val STREAK_LOOKBACK_DAYS = 400L

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModel(private val app: FitApp) : ViewModel() {
    private val repo = app.repository

    val state: StateFlow<TodayUiState?> = repo.observeToday().flatMapLatest { day ->
        flow {
            repo.ensureFocus(day)
            emitAll(
                combine(
                    repo.observeDay(day),
                    repo.observeHistory(day.minusDays(STREAK_LOOKBACK_DAYS), day),
                    app.settings.settings,
                    repo.observeSetCount(),
                ) { view, history, settings, sets ->
                    TodayUiState(
                        day = view,
                        sets = sets,
                        streak = Streak.length(history.days, day),
                        // Re-evaluated on every change so a swapped-in move gets its "new" badge too.
                        newMoves = view.focus.map { it.exercise.id }.filter { repo.isNewMove(it, day) }.toSet(),
                        nextReminderAt = settings.nextReminderAt,
                        missedReminderAt = settings.missedReminderAt,
                        paused = settings.paused,
                    )
                },
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun addSet(exerciseId: Long, amount: Int) = viewModelScope.launch { repo.log(exerciseId, amount, LogSource.APP) }

    fun undo(exerciseId: Long, day: LocalDate) = viewModelScope.launch { repo.undoLast(exerciseId, day) }

    fun swap(exerciseId: Long, day: LocalDate) = viewModelScope.launch { repo.swapFocus(day, exerciseId) }

    fun dismissMissedReminder() = viewModelScope.launch { app.settings.setMissedReminderAt(null) }
}
