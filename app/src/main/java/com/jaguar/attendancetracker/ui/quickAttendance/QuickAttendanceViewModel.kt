package com.jaguar.attendancetracker.ui.quickAttendance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaguar.attendancetracker.backend.entities.AttendanceRecord
import com.jaguar.attendancetracker.backend.repositories.AttendanceRepository
import com.jaguar.attendancetracker.backend.repositories.ScheduleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
internal class QuickAttendanceViewModel @Inject constructor(
    scheduleRepository: ScheduleRepository,
    private val attendanceRepository: AttendanceRepository,
) : ViewModel() {
    val choices = scheduleRepository.getActiveSemesters()
        .map { terms ->
            terms.flatMap { term ->
                term.subjects.map { QuickCourse(it.id, it.name, term.semester.name, term.semester.startDate) }
            }.sortedWith(compareBy({ it.name }, { it.term }, { it.termStart }, { it.id }))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _state = MutableStateFlow<QuickSaveState>(QuickSaveState.Idle)
    val state = _state.asStateFlow()

    fun save(record: AttendanceRecord) {
        if (_state.value == QuickSaveState.Saving || _state.value is QuickSaveState.Saved) return
        _state.value = QuickSaveState.Saving
        viewModelScope.launch {
            _state.value = try {
                if (attendanceRepository.addManualClass(record)) QuickSaveState.Saved(record)
                else QuickSaveState.Failed
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                QuickSaveState.Failed
            }
        }
    }

    fun clearResult() {
        if (_state.value != QuickSaveState.Saving) _state.value = QuickSaveState.Idle
    }

    suspend fun undo(record: AttendanceRecord) = try {
        attendanceRepository.undoManualClass(record)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }
}

internal sealed interface QuickSaveState {
    data object Idle : QuickSaveState
    data object Saving : QuickSaveState
    data object Failed : QuickSaveState
    data class Saved(val record: AttendanceRecord) : QuickSaveState
}
