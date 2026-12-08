package com.jaguar.attendancetracker.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaguar.attendancetracker.backend.AttendanceDatabase
import com.jaguar.attendancetracker.backend.daos.QuickScheduledWrite
import com.jaguar.attendancetracker.backend.enums.AttendanceStatus
import com.jaguar.attendancetracker.backend.repositories.AttendanceRepository
import com.jaguar.attendancetracker.backend.repositories.ScheduleRepository
import com.jaguar.attendancetracker.ui.components.asSemesterCaptions
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
internal class TodayViewModel @Inject constructor(
    private val attendance: AttendanceRepository,
    schedule: ScheduleRepository,
    database: AttendanceDatabase,
) : ViewModel() {
    internal val semesterCaptions = schedule.observeSemesters().asSemesterCaptions()

    suspend fun quickMark(target: QuickScheduledTarget, status: AttendanceStatus): QuickScheduledWrite? {
        if (target.date != LocalDate.now()) return null
        return attendance.markQuickScheduled(target.sessionId, target.subjectId, target.date, target.recordId, status)
    }

    suspend fun undoQuickMark(write: QuickScheduledWrite) = attendance.undoQuickScheduled(write)

    // Only poll the calendar while the screen is observed. Neither this flow nor the projection
    // materializes attendance records: Day View retains ownership of that existing behavior.
    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<TodayState> = flow {
        while (true) {
            emit(LocalDate.now())
            delay(30_000)
        }
    }.distinctUntilChanged().flatMapLatest { date ->
        combine(
            attendance.getAttendanceWithSubjects(date),
            schedule.getOperationalSessionsWithSubjects(),
            attendance.observeMoves(date, date),
        ) { records, timetable, moves ->
            val movedFrom = moves.mapNotNull { row -> row.record.sessionId?.takeIf { row.record.rescheduledFrom == date } }.toSet()
            val snapshot: TodayState = todaySnapshot(date, records, timetable, movedFrom)
            snapshot
        }.onStart { emit(TodayState.Loading(date)) }
            .catch { emit(TodayState.Error(date)) }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(replayExpirationMillis = 0),
        TodayState.Loading(LocalDate.now()),
    )

    // Independent read: planner failures must not hide attendance or reset Today navigation.
    @OptIn(ExperimentalCoroutinesApi::class)
    val planning: StateFlow<TodayPlanning> = state.map { it.date }.distinctUntilChanged()
        .flatMapLatest { date ->
            combine(database.boardItemDao().observeDueTask(date), database.examDao().observeUpcomingExam(date)) { task, exam ->
                val result: TodayPlanning = TodayPlanning.Ready(date, task, exam)
                result
            }.onStart { emit(TodayPlanning.Loading) }
                .catch { emit(TodayPlanning.Unavailable(date)) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0), TodayPlanning.Loading)
}
