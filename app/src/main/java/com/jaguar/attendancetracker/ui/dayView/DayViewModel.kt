package com.jaguar.attendancetracker.ui.dayView

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaguar.attendancetracker.backend.entities.AttendanceRecord
import com.jaguar.attendancetracker.backend.entities.AttendanceWithSubject
import com.jaguar.attendancetracker.backend.entities.Subject
import com.jaguar.attendancetracker.backend.enums.AttendanceStatus
import com.jaguar.attendancetracker.backend.enums.ClassType
import com.jaguar.attendancetracker.backend.repositories.AttendanceRepository
import com.jaguar.attendancetracker.backend.repositories.ScheduleRepository
import com.jaguar.attendancetracker.ui.components.asSemesterCaptions
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class DayViewModel @Inject constructor(
    private val attendanceRepo: AttendanceRepository, private val scheduleRepo: ScheduleRepository
) : ViewModel() {
    internal val semesterCaptions = scheduleRepo.observeSemesters().asSemesterCaptions()

    private val _currentDate = MutableStateFlow(LocalDate.now(ZoneId.systemDefault()))

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<DayState> = _currentDate.flatMapLatest { date ->
        attendanceRepo.getAttendanceWithSubjects(date)
            .map<List<AttendanceWithSubject>, DayState> { records ->
                DayState.Success(date, records)
            }.onStart {
                emit(DayState.Loading(date))
            }.catch { e ->
                emit(DayState.Error(date, e.message ?: "Unknown error"))
            }
    }.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), DayState.Loading(_currentDate.value)
    )

    init {
        viewModelScope.launch {
            ensureOperationalAttendanceForDate(_currentDate.value, attendanceRepo, scheduleRepo)
        }
    }

    fun loadDate(date: LocalDate) {
        _currentDate.value = date
        viewModelScope.launch {
            ensureOperationalAttendanceForDate(date, attendanceRepo, scheduleRepo)
        }
    }

    val subjects: Flow<List<Subject>> = scheduleRepo.getExtraClassSubjects()

    private val _extraRejected = MutableStateFlow(false)
    val extraRejected: StateFlow<Boolean> = _extraRejected

    fun dismissExtraRejected() { _extraRejected.value = false }

    private val _bulkInProgress = MutableStateFlow(false)
    val bulkInProgress: StateFlow<Boolean> = _bulkInProgress
    private val _bulkResult = MutableStateFlow<BulkResult?>(null)
    val bulkResult: StateFlow<BulkResult?> = _bulkResult

    fun dismissBulkResult() { _bulkResult.value = null }

    internal fun applyBulkMark(
        date: LocalDate,
        target: AttendanceStatus,
        replaceExisting: Boolean,
        expected: Set<AttendanceRecord>,
    ) {
        if (_bulkInProgress.value || expected.isEmpty()) return
        if (_currentDate.value != date) {
            _bulkResult.value = BulkResult.Unavailable
            return
        }
        _bulkInProgress.value = true
        viewModelScope.launch {
            try {
                _bulkResult.value = if (attendanceRepo.applyBulkMark(date, target, replaceExisting, expected)) {
                    BulkResult.Applied(expected.size)
                } else {
                    BulkResult.Unavailable
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _bulkResult.value = BulkResult.Failed
            } finally {
                _bulkInProgress.value = false
            }
        }
    }

    private val _moveResult = MutableStateFlow<Boolean?>(null)
    val moveResult: StateFlow<Boolean?> = _moveResult
    private val _moving = MutableStateFlow(false)
    val moving: StateFlow<Boolean> = _moving

    fun dismissMoveResult() { _moveResult.value = null }

    internal fun moveClass(expected: AttendanceRecord, destination: LocalDate) {
        if (_moving.value) return
        _moving.value = true
        viewModelScope.launch {
            try {
                _moveResult.value = _currentDate.value == expected.date &&
                    attendanceRepo.moveUnmarkedOccurrence(expected, destination, LocalDate.now())
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _moveResult.value = false
            } finally {
                _moving.value = false
            }
        }
    }

    fun markPresent(record: AttendanceWithSubject) {
        viewModelScope.launch { attendanceRepo.markPresent(record) }
    }

    fun markAbsent(record: AttendanceWithSubject) {
        viewModelScope.launch { attendanceRepo.markAbsent(record) }
    }

    fun markCancelled(record: AttendanceWithSubject) {
        viewModelScope.launch { attendanceRepo.markCancelled(record) }
    }

    fun addExtraClass(record: AttendanceRecord) {
        viewModelScope.launch {
            if (!attendanceRepo.addAttendance(record)) _extraRejected.value = true
        }
    }
}

sealed interface BulkResult {
    data class Applied(val count: Int) : BulkResult
    data object Unavailable : BulkResult
    data object Failed : BulkResult
}

internal suspend fun ensureOperationalAttendanceForDate(
    date: LocalDate,
    attendanceRepo: AttendanceRepository,
    scheduleRepo: ScheduleRepository,
) {
    val dayOfWeek = date.dayOfWeek.value

    val sessions = scheduleRepo.getSessionsByDay(dayOfWeek).sortedBy { it.orderNo }
    val existingRecords = attendanceRepo.getAttendanceByDate(date)
    val recordedSessionIds = existingRecords.map { it.sessionId }.toSet()

    sessions.forEach { session ->
        if (session.id !in recordedSessionIds && session.startDate <= date) {
            attendanceRepo.addAttendance(
                AttendanceRecord(
                    id = UUID.randomUUID(),
                    sessionId = session.id,
                    date = date,
                    status = null,
                    subjectId = session.subjectId,
                    classType = ClassType.REGULAR
                )
            )
        }
    }
}
