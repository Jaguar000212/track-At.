package com.jaguar.attendancetracker.backend.repositories

import com.jaguar.attendancetracker.backend.daos.AttendanceRecordDao
import com.jaguar.attendancetracker.backend.daos.QuickScheduledWrite
import com.jaguar.attendancetracker.backend.entities.AttendanceRecord
import com.jaguar.attendancetracker.backend.entities.AttendanceWithSubject
import com.jaguar.attendancetracker.backend.enums.AttendanceStatus
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

class AttendanceRepository @Inject constructor(
    private val attendanceRecordDao: AttendanceRecordDao,
) {
    suspend fun getAttendanceByDate(date: LocalDate): List<AttendanceRecord> =
        attendanceRecordDao.getByDate(date)

    fun getAttendanceWithSubjects(date: LocalDate) = attendanceRecordDao.getWithSubjects(date)

    fun observeMoves(first: LocalDate, last: LocalDate) = attendanceRecordDao.observeMoves(first, last)

    suspend fun moveUnmarkedOccurrence(expected: AttendanceRecord, destination: LocalDate, today: LocalDate): Boolean =
        attendanceRecordDao.moveUnmarkedOccurrence(expected, destination, today)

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

    suspend fun markPresent(recordWithSubject: AttendanceWithSubject) {
        attendanceRecordDao.markReviewedOccurrence(recordWithSubject.record, AttendanceStatus.PRESENT)
    }

    suspend fun markAbsent(recordWithSubject: AttendanceWithSubject) {
        attendanceRecordDao.markReviewedOccurrence(recordWithSubject.record, AttendanceStatus.ABSENT)
    }

    suspend fun markCancelled(recordWithSubject: AttendanceWithSubject) {
        attendanceRecordDao.markReviewedOccurrence(recordWithSubject.record, AttendanceStatus.CANCELLED)
    }

    suspend fun getAttendanceBySubject(
        subjectId: UUID
    ): List<AttendanceRecord> = attendanceRecordDao.getBySubject(subjectId)

}
