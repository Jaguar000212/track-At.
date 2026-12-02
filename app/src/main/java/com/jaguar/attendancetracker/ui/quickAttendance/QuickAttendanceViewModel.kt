package com.jaguar.attendancetracker.ui.quickAttendance

import androidx.lifecycle.ViewModel
import androidx.room.withTransaction
import com.jaguar.attendancetracker.backend.AttendanceDatabase
import com.jaguar.attendancetracker.backend.entities.Semester
import com.jaguar.attendancetracker.backend.entities.Subject
import java.time.LocalDate
import java.util.UUID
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
    private val db: AttendanceDatabase,
) : ViewModel() {
    val termSnapshot = scheduleRepository.getActiveSemesters()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val choices = termSnapshot.map { terms ->
        terms?.flatMap { term ->
            term.subjects.map { QuickCourse(it.id, it.name, term.semester.name, term.semester.startDate) }
        }?.sortedWith(compareBy({ it.name }, { it.term }, { it.termStart }, { it.id }))
    }

    /** Explicit setup only. The attendance editor never invokes this on open or cancel. */
    suspend fun createFirstCourse(termId: UUID?, newTerm: String, course: String, date: LocalDate): Boolean =
        try {
            val name = course.trim()
            val termName = newTerm.trim()
            if (name.isEmpty() || name.length > 100 || termName.length > 100) false
            else db.withTransaction {
                val dao = db.plannerRestoreDao()
                val term = if (termId != null) {
                    db.semesterDao().find(termId)?.takeUnless { it.isArchived } ?: return@withTransaction false
                } else {
                    if (termName.isEmpty() || dao.semesters().any { !it.isArchived }) return@withTransaction false
                    Semester(name = termName, startDate = date, endDate = null).also { dao.insertSemesters(listOf(it)) }
                }
                if (term.startDate > date || term.endDate?.let { date > it } == true) return@withTransaction false
                if (db.subjectDao().readInSemester(term.id).any { it.name.trim().equals(name, ignoreCase = true) }) {
                    return@withTransaction false
                }
                dao.insertSubjects(listOf(Subject(
                    name = name, semesterId = term.id, startDate = date,
                    isEnded = false, color = "PINK", professor = null, roomNo = null,
                    notes = null, minAttendance = term.targetAttendance,
                )))
                true
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }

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
