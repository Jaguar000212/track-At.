package com.jaguar.attendancetracker.backend.daos

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.jaguar.attendancetracker.backend.entities.AttendanceRecord
import com.jaguar.attendancetracker.backend.entities.AttendanceWithSubject
import com.jaguar.attendancetracker.backend.entities.SessionRecord
import com.jaguar.attendancetracker.backend.enums.AttendanceStatus
import com.jaguar.attendancetracker.backend.enums.ClassType
import com.jaguar.attendancetracker.backend.repositories.bulkAttendanceTargets
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.util.UUID

@Dao
interface AttendanceRecordDao {
    @Upsert
    suspend fun upsertAll(records: List<AttendanceRecord>)

    @Insert
    suspend fun insert(record: AttendanceRecord)

    @Query("""
        SELECT EXISTS(SELECT 1 FROM Subjects s JOIN Semesters t ON t.id = s.semesterId
        WHERE s.id = :subjectId AND t.isArchived = 0 AND (:requireOngoing = 0 OR s.isEnded = 0))
    """)
    suspend fun isOperationalSubjectEligible(subjectId: UUID, requireOngoing: Boolean): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM AttendanceRecords WHERE date = :date AND sessionId = :sessionId)")
    suspend fun hasMaterializedSession(date: LocalDate, sessionId: UUID): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM AttendanceRecords WHERE rescheduledFrom = :date AND sessionId = :sessionId)")
    suspend fun hasMovedOccurrence(date: LocalDate, sessionId: UUID): Boolean

    @Query("SELECT * FROM AttendanceRecords WHERE rescheduledFrom IS NOT NULL")
    suspend fun readMoves(): List<AttendanceRecord>

    @Transaction
    @Query("SELECT * FROM AttendanceRecords WHERE rescheduledFrom BETWEEN :first AND :last OR " +
        "(rescheduledFrom IS NOT NULL AND date BETWEEN :first AND :last)")
    fun observeMoves(first: LocalDate, last: LocalDate): Flow<List<AttendanceWithSubject>>

    /** Serialize the eligibility check with archive updates and the new record insert. */
    @Transaction
    suspend fun insertOperational(record: AttendanceRecord): Boolean {
        val extra = record.classType == ClassType.EXTRA
        if (!isOperationalSubjectEligible(record.subjectId, requireOngoing = !extra)) return false
        val session = record.sessionId
        if (!extra && session != null &&
            (hasMaterializedSession(record.date, session) || hasMovedOccurrence(record.date, session))
        ) return false
        insert(record)
        return true
    }

    @Query("SELECT * FROM AttendanceRecords WHERE id = :id")
    suspend fun findById(id: UUID): AttendanceRecord?

    @Query("""
        UPDATE Subjects SET totalClasses = totalClasses + :total,
            attendedClasses = attendedClasses + :present WHERE id = :id
    """)
    suspend fun adjustClassCounts(id: UUID, total: Int, present: Int)

    /** One confirmed manual log, including its optional mark and cached counts. */
    @Transaction
    suspend fun insertManualClass(record: AttendanceRecord): Boolean {
        require(record.classType == ClassType.EXTRA && record.sessionId == null)
        require(record.status != AttendanceStatus.CANCELLED)
        findById(record.id)?.let { return it == record }
        if (!insertOperational(record)) return false
        if (record.status != null) {
            adjustClassCounts(record.subjectId, 1, if (record.status == AttendanceStatus.PRESENT) 1 else 0)
        }
        return true
    }

    /** Don't undo a row that has been edited, or another extra on the same day. */
    @Transaction
    suspend fun undoManualClass(record: AttendanceRecord): Boolean {
        if (record.classType != ClassType.EXTRA || record.sessionId != null ||
            record.status == AttendanceStatus.CANCELLED || findById(record.id) != record
        ) return false
        delete(record)
        if (record.status != null) {
            adjustClassCounts(record.subjectId, -1, if (record.status == AttendanceStatus.PRESENT) -1 else 0)
        }
        return true
    }

    @Query("""
        SELECT r.* FROM SessionRecords r JOIN Subjects s ON r.subjectId = s.id
        JOIN Semesters t ON t.id = s.semesterId
        WHERE r.id = :id AND r.dayOfWeek = :weekday AND s.isEnded = 0 AND t.isArchived = 0
            AND r.startDate <= :date AND s.startDate <= :date AND t.startDate <= :date
            AND (t.endDate IS NULL OR t.endDate >= :date)
    """)
    suspend fun quickEligibleSession(id: UUID, weekday: Int, date: LocalDate): SessionRecord?

    @Query("SELECT * FROM AttendanceRecords WHERE date = :date AND sessionId = :id")
    suspend fun quickMatchingRecords(id: UUID, date: LocalDate): List<AttendanceRecord>

    @Query("""
        SELECT EXISTS(SELECT 1 FROM Subjects s JOIN Semesters t ON t.id = s.semesterId
        WHERE s.id = :subjectId AND s.isEnded = 0 AND t.isArchived = 0
            AND s.startDate <= :date AND t.startDate <= :date
            AND (t.endDate IS NULL OR t.endDate >= :date))
    """)
    suspend fun isMoveDestinationEligible(subjectId: UUID, date: LocalDate): Boolean

    /** Keep a single record identity and change only its date, never a recurring slot or a mark. */
    @Transaction
    suspend fun moveUnmarkedOccurrence(expected: AttendanceRecord, destination: LocalDate, today: LocalDate): Boolean {
        val sessionId = expected.sessionId ?: return false
        if (expected.status != null || expected.classType != ClassType.REGULAR || expected.rescheduledFrom != null ||
            destination == expected.date || destination < today || findById(expected.id) != expected
        ) return false
        val slot = quickEligibleSession(sessionId, expected.date.dayOfWeek.value, expected.date) ?: return false
        if (slot.subjectId != expected.subjectId || quickMatchingRecords(sessionId, expected.date) != listOf(expected) ||
            hasMovedOccurrence(expected.date, sessionId) || !isMoveDestinationEligible(expected.subjectId, destination)
        ) return false
        if (quickEligibleSession(sessionId, destination.dayOfWeek.value, destination) != null ||
            hasMaterializedSession(destination, sessionId) || hasMovedOccurrence(destination, sessionId)
        ) return false
        update(expected.copy(date = destination, rescheduledFrom = expected.date))
        return true
    }

    /** Reject a reviewed row if a concurrent move or mark has changed it. */
    @Transaction
    suspend fun markReviewedOccurrence(expected: AttendanceRecord, status: AttendanceStatus): Boolean {
        if (findById(expected.id) != expected) return false
        if (status == AttendanceStatus.CANCELLED && expected.classType == ClassType.EXTRA) delete(expected)
        else update(expected.copy(status = status))
        refreshBulkSubjectCounts(expected.subjectId)
        return true
    }

    /** Restore only the exact mark that was just written; never replace a newer edit or move. */
    @Transaction
    suspend fun undoReviewedMark(previous: AttendanceRecord, applied: AttendanceStatus): Boolean {
        if (applied == AttendanceStatus.CANCELLED || previous.status == applied ||
            findById(previous.id) != previous.copy(status = applied)
        ) return false
        update(previous)
        refreshBulkSubjectCounts(previous.subjectId)
        return true
    }

    /** A click represents one reviewed occurrence, not materialization of the entire day. */
    @Transaction
    suspend fun markQuickScheduled(
        sessionId: UUID, subjectId: UUID, date: LocalDate, expectedRecordId: UUID?, status: AttendanceStatus,
    ): QuickScheduledWrite? {
        if (status != AttendanceStatus.PRESENT && status != AttendanceStatus.ABSENT) return null
        if (hasMovedOccurrence(date, sessionId)) return null
        val session = quickEligibleSession(sessionId, date.dayOfWeek.value, date) ?: return null
        if (session.subjectId != subjectId) return null
        val existing = quickMatchingRecords(sessionId, date)
        if (existing.size > 1) return null
        val original = existing.singleOrNull()
        if (original?.id != expectedRecordId || original?.status != null ||
            (original != null && (original.subjectId != subjectId || original.classType != ClassType.REGULAR))
        ) return null
        val marked = original?.copy(status = status) ?: AttendanceRecord(
            subjectId = subjectId, sessionId = sessionId, date = date,
            classType = ClassType.REGULAR, status = status,
        )
        if (original == null) insert(marked) else update(marked)
        adjustClassCounts(subjectId, 1, if (status == AttendanceStatus.PRESENT) 1 else 0)
        return QuickScheduledWrite(marked, original == null)
    }

    @Transaction
    suspend fun undoQuickScheduled(write: QuickScheduledWrite): Boolean {
        val record = write.record
        if (record.classType != ClassType.REGULAR || record.sessionId == null ||
            (record.status != AttendanceStatus.PRESENT && record.status != AttendanceStatus.ABSENT) ||
            findById(record.id) != record
        ) return false
        if (write.inserted) delete(record) else update(record.copy(status = null))
        adjustClassCounts(record.subjectId, -1, if (record.status == AttendanceStatus.PRESENT) -1 else 0)
        return true
    }

    @Query("UPDATE AttendanceRecords SET status = :status WHERE id = :id")
    suspend fun updateBulkStatus(id: UUID, status: AttendanceStatus)

    @Query("""
        UPDATE Subjects
        SET totalClasses = (SELECT COUNT(*) FROM AttendanceRecords WHERE subjectId = :id AND status IN ('PRESENT', 'ABSENT')),
            attendedClasses = (SELECT COUNT(*) FROM AttendanceRecords WHERE subjectId = :id AND status = 'PRESENT')
        WHERE id = :id
    """)
    suspend fun refreshBulkSubjectCounts(id: UUID)

    /** Recheck the preview inside the same write transaction; never apply a partial batch. */
    @Transaction
    suspend fun applyBulkMark(
        date: LocalDate,
        target: AttendanceStatus,
        replaceExisting: Boolean,
        expected: Set<AttendanceRecord>,
    ): Boolean {
        if (expected.isEmpty()) return false
        val current = bulkAttendanceTargets(getByDate(date), target, replaceExisting)
        if (current != expected) return false
        val subjects = current.map { it.subjectId }.toSet()
        for (id in subjects) {
            if (!isOperationalSubjectEligible(id, requireOngoing = false)) return false
        }
        current.forEach { updateBulkStatus(it.id, target) }
        subjects.forEach { refreshBulkSubjectCounts(it) }
        return true
    }

    @Update
    suspend fun update(record: AttendanceRecord)

    @Delete
    suspend fun delete(record: AttendanceRecord)

    @Query("SELECT * FROM AttendanceRecords")
    fun getAll(): Flow<List<AttendanceRecord>>

    @Query("SELECT * FROM AttendanceRecords WHERE date BETWEEN :first AND :last ORDER BY date, id")
    suspend fun readDateWindow(first: LocalDate, last: LocalDate): List<AttendanceRecord>

    @Query("SELECT * FROM AttendanceRecords WHERE subjectId = :subjectId ORDER BY date DESC")
    suspend fun getBySubject(subjectId: UUID): List<AttendanceRecord>

    @Query("SELECT * FROM AttendanceRecords WHERE date = :date")
    suspend fun getByDate(date: LocalDate): List<AttendanceRecord>

    @Transaction
    @Query("SELECT * FROM AttendanceRecords WHERE date = :date")
    fun getWithSubjects(date: LocalDate): Flow<List<AttendanceWithSubject>>

    @Query("SELECT count(*) FROM AttendanceRecords WHERE subjectId = :subjectId AND status IN ('PRESENT', 'ABSENT')")
    suspend fun countTotalClasses(subjectId: UUID): Int

    @Query("SELECT count(*) FROM AttendanceRecords WHERE subjectId = :subjectId AND status = 'PRESENT'")
    suspend fun countAttendedClasses(subjectId: UUID): Int
}

/** Exact row and prior-existence flag for one reversible scheduled mark. */
data class QuickScheduledWrite(val record: AttendanceRecord, val inserted: Boolean)
