package com.jaguar.attendancetracker.ui.agenda

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaguar.attendancetracker.backend.AttendanceDatabase
import com.jaguar.attendancetracker.backend.entities.AttendanceRecord
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

internal sealed interface AgendaState {
    data object Loading : AgendaState
    data object Error : AgendaState
    data class Ready(val entries: AgendaEntries) : AgendaState
}

@HiltViewModel
internal class AgendaViewModel @Inject constructor(private val db: AttendanceDatabase) : ViewModel() {
    val timetable = combine(db.sessionRecordDao().observeTimetable(), db.semesterDao().getAll()) { slots, terms ->
        WeekTimetable(slots, terms.associateBy { it.id })
    }.catch { emit(WeekTimetable(available = false)) }

    fun observeCancellations(first: LocalDate, last: LocalDate): Flow<WeekCancellationState> =
        db.sessionRecordDao().observeCancelledOccurrences(first, last)
            .map<List<AttendanceRecord>, WeekCancellationState> { entries ->
                WeekCancellationState.Ready(entries.mapNotNull { row ->
                    row.sessionId?.let { WeekCancellation(it, row.date) }
                }.toSet())
            }.onStart { emit(WeekCancellationState.Loading) }
            .catch { emit(WeekCancellationState.Unavailable) }

    val state = combine(db.boardItemDao().observeAll(), db.examDao().observeAll()) { tasks, exams ->
        val result: AgendaState = AgendaState.Ready(projectAgenda(tasks, exams))
        result
    }.catch { emit(AgendaState.Error) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000, replayExpirationMillis = 0), AgendaState.Loading)
}
