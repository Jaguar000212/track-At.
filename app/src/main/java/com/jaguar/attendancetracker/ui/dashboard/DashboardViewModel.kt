package com.jaguar.attendancetracker.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaguar.attendancetracker.backend.entities.Semester
import com.jaguar.attendancetracker.backend.entities.SemesterWithSubjects
import com.jaguar.attendancetracker.backend.entities.Subject
import com.jaguar.attendancetracker.backend.repositories.ScheduleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val scheduleRepo: ScheduleRepository
) : ViewModel() {

    val uiState = dashboardState(scheduleRepo.getActiveSemesters())
    val archivedState = dashboardState(scheduleRepo.getArchivedSemesters())

    private fun dashboardState(semesters: Flow<List<SemesterWithSubjects>>): StateFlow<DashboardState> =
        semesters.map<List<SemesterWithSubjects>, DashboardState> {
            DashboardState.Success(it)
        }.onStart {
            emit(DashboardState.Loading)
        }.catch {
            emit(DashboardState.Error(it.message ?: "Unknown error"))
        }.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardState.Loading
        )

    fun newSubject(semesterId: UUID): Subject {
        return Subject(
            name = "",
            semesterId = semesterId,
            startDate = LocalDate.now(ZoneId.systemDefault()),
            isEnded = false,
            color = "PINK",
            professor = null,
            roomNo = null,
            notes = null
        )
    }

    fun addSubject(subject: Subject) {
        viewModelScope.launch {
            scheduleRepo.addSubject(subject)
        }
    }

    fun editSubject(subject: Subject) {
        viewModelScope.launch {
            scheduleRepo.editSubject(subject)
        }
    }

    fun deleteSubject(subject: Subject) {
        viewModelScope.launch {
            scheduleRepo.deleteSubject(subject)
        }
    }

    private val _schedulingChanges = MutableStateFlow<Set<UUID>>(emptySet())
    val schedulingChanges = _schedulingChanges.asStateFlow()
    private val _schedulingFailures = MutableStateFlow<Set<UUID>>(emptySet())
    val schedulingFailures = _schedulingFailures.asStateFlow()

    fun setSchedulingPaused(subjectId: UUID, paused: Boolean) {
        if (subjectId in _schedulingChanges.value) return
        _schedulingChanges.update { it + subjectId }
        _schedulingFailures.update { it - subjectId }
        viewModelScope.launch {
            try {
                if (!scheduleRepo.setSchedulingPaused(subjectId, paused)) {
                    _schedulingFailures.update { it + subjectId }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _schedulingFailures.update { it + subjectId }
            } finally {
                _schedulingChanges.update { it - subjectId }
            }
        }
    }

    fun newSemester(): Semester {
        return Semester(
            name = "",
            startDate = LocalDate.now(ZoneId.systemDefault()),
            endDate = null
        )
    }

    fun addSemester(semester: Semester) {
        viewModelScope.launch {
            scheduleRepo.addSemester(semester)
        }
    }

    fun updateSemester(semester: Semester) {
        viewModelScope.launch {
            scheduleRepo.updateSemester(semester)
        }
    }

    fun setSemesterArchived(id: UUID, archived: Boolean) {
        viewModelScope.launch { scheduleRepo.setSemesterArchived(id, archived) }
    }

    fun deleteSemester(semester: Semester) {
        viewModelScope.launch {
            scheduleRepo.deleteSemester(semester)
        }
    }
}
