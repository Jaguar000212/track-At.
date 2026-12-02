package com.jaguar.attendancetracker.backend.repositories

import com.jaguar.attendancetracker.backend.daos.AttendanceRecordDao
import com.jaguar.attendancetracker.backend.daos.SubjectDao
import com.jaguar.attendancetracker.backend.daos.QuickScheduledWrite
import com.jaguar.attendancetracker.backend.entities.AttendanceRecord
import com.jaguar.attendancetracker.backend.entities.AttendanceWithSubject
import com.jaguar.attendancetracker.backend.enums.AttendanceStatus
import com.jaguar.attendancetracker.backend.enums.ClassType
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

class AttendanceRepository @Inject constructor(
    private val attendanceRecordDao: AttendanceRecordDao,
    private val subjectDao: SubjectDao,
) {
    suspend fun getAttendanceByDate(date: LocalDate): List<AttendanceRecord> =
        attendanceRecordDao.getByDate(date)

    fun getAttendanceWithSubjects(date: LocalDate) = attendanceRecordDao.getWithSubjects(date)

    suspend fun addAttendance(record: AttendanceRecord): Boolean =
        attendanceRecordDao.insertOperational(record)

    suspend fun addManualClass(record: AttendanceRecord): Boolean =
        attendanceRecordDao.insertManualClass(record)

    suspend fun undoManualClass(record: AttendanceRecord): Boolean =
        attendanceRecordDao.undoManualClass(record)

    suspend fun markQuickScheduled(
        sessionId: UUID, subjectId: UUID, date: LocalDate, expectedRecordId: UUID?, status: AttendanceStatus,
    ) = attendanceRecordDao.markQuickScheduled(sessionId, subjectId, date, expectedRecordId, status)

    suspend fun undoQuickScheduled(write: QuickScheduledWrite) = attendanceRecordDao.undoQuickScheduled(write)

    suspend fun applyBulkMark(
        date: LocalDate,
        target: AttendanceStatus,
        replaceExisting: Boolean,
        expected: Set<AttendanceRecord>,
    ): Boolean = attendanceRecordDao.applyBulkMark(date, target, replaceExisting, expected)

    private suspend fun updateSubjectStats(subjectId: UUID) {
        val total = attendanceRecordDao.countTotalClasses(subjectId)
        val attended = attendanceRecordDao.countAttendedClasses(subjectId)
        subjectDao.updateAttendanceCounts(subjectId, total, attended)
    }

    suspend fun markPresent(recordWithSubject: AttendanceWithSubject) {
        val record = recordWithSubject.record.copy(status = AttendanceStatus.PRESENT)
        attendanceRecordDao.update(record)
        updateSubjectStats(record.subjectId)
    }

    suspend fun markAbsent(recordWithSubject: AttendanceWithSubject) {
        val record = recordWithSubject.record.copy(status = AttendanceStatus.ABSENT)
        attendanceRecordDao.update(record)
        updateSubjectStats(record.subjectId)
    }

    suspend fun markCancelled(recordWithSubject: AttendanceWithSubject) {
        if (recordWithSubject.record.classType == ClassType.REGULAR) {
            val record = recordWithSubject.record.copy(status = AttendanceStatus.CANCELLED)
            attendanceRecordDao.update(record)
        } else attendanceRecordDao.delete(recordWithSubject.record)
        updateSubjectStats(recordWithSubject.record.subjectId)
    }

    suspend fun getAttendanceBySubject(
        subjectId: UUID
    ): List<AttendanceRecord> = attendanceRecordDao.getBySubject(subjectId)

}
