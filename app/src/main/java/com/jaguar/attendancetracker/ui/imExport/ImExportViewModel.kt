package com.jaguar.attendancetracker.ui.imExport

import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaguar.attendancetracker.R
import com.jaguar.attendancetracker.backend.repositories.ImportExportRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

internal data class AttendanceTransferNotice(@param:StringRes val message: Int, val isError: Boolean)

@HiltViewModel
class ImExportViewModel @Inject constructor(
    private val ieRepo: ImportExportRepository,
    @param:ApplicationContext private val context: Context,
) : ViewModel() {
    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()
    private val _notice = MutableStateFlow<AttendanceTransferNotice?>(null)
    internal val notice = _notice.asStateFlow()

    internal fun clearNotice() { _notice.value = null }
    internal fun pickerFailed() { finish(R.string.attendance_backup_picker_failed, true) }

    private fun finish(@StringRes message: Int, error: Boolean = false) {
        _notice.value = AttendanceTransferNotice(message, error)
    }

    private fun transfer(block: suspend () -> Unit) {
        if (_isLoading.value) return
        _isLoading.value = true
        clearNotice()
        viewModelScope.launch {
            try {
                block()
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun exportData(uri: Uri, includeSubjects: Boolean, includeSchedule: Boolean, includeAttendance: Boolean) {
        if (!includeSubjects) {
            finish(R.string.attendance_backup_select_required, true)
            return
        }
        transfer {
            try {
                withContext(Dispatchers.IO) {
                    val backup = BackupData(
                        semesters = ieRepo.getAllSemesters().first(),
                        subjects = ieRepo.getAllSubjects().first(),
                        schedule = if (includeSchedule) ieRepo.getAllSessionRecords().first() else null,
                        attendance = if (includeAttendance) ieRepo.getAllAttendanceRecords().first() else null,
                    )
                    if (backup.attendance.orEmpty().any { it.rescheduledFrom != null }) throw PlannerBackupRequiresPlannerRestore()
                    AttendanceBackupFiles.write(backup) { context.contentResolver.openOutputStream(uri, "wt") }
                }
                finish(R.string.attendance_backup_saved)
            } catch (_: PlannerBackupRequiresPlannerRestore) {
                finish(R.string.class_move_use_planner_export, true)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                finish(R.string.attendance_backup_save_failed, true)
            }
        }
    }

    fun importData(uri: Uri) = transfer {
        val backup = try {
            withContext(Dispatchers.IO) {
                AttendanceBackupFiles.read { context.contentResolver.openInputStream(uri) }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: PlannerBackupRequiresPlannerRestore) {
            finish(R.string.planner_backup_use_planner, true)
            return@transfer
        } catch (_: Exception) {
            finish(R.string.attendance_backup_read_failed, true)
            return@transfer
        }

        try {
            ieRepo.upsertDataInTransaction(backup.semesters, backup.subjects, backup.schedule, backup.attendance)
            finish(R.string.attendance_backup_imported)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            finish(R.string.attendance_backup_import_failed, true)
        }
    }
}
