package com.jaguar.attendancetracker.ui.dayView

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.jaguar.attendancetracker.backend.AttendanceDatabase
import com.jaguar.attendancetracker.backend.entities.AttendanceRecord
import com.jaguar.attendancetracker.backend.entities.Semester
import com.jaguar.attendancetracker.backend.entities.Subject
import com.jaguar.attendancetracker.backend.enums.AttendanceStatus.ABSENT
import com.jaguar.attendancetracker.backend.enums.AttendanceStatus.CANCELLED
import com.jaguar.attendancetracker.backend.enums.AttendanceStatus.PRESENT
import com.jaguar.attendancetracker.backend.enums.ClassType.EXTRA
import com.jaguar.attendancetracker.backend.enums.ClassType.REGULAR
import com.jaguar.attendancetracker.backend.repositories.AttendanceRepository
import com.jaguar.attendancetracker.backend.repositories.ScheduleRepository
import com.jaguar.attendancetracker.backend.repositories.bulkAttendanceTargets
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BulkAttendanceTest {
    private val date = LocalDate.of(2025, 8, 1)
    private val term = Semester(name = "Term", startDate = date, endDate = null)
    private val subject = Subject(
        name = "Chemistry", semesterId = term.id, startDate = date, isEnded = false,
        color = "BLUE", professor = null, roomNo = null, notes = null,
        totalClasses = 1, attendedClasses = 1,
    )
    private val pending = AttendanceRecord(
        subjectId = subject.id, sessionId = null, date = date, status = null, classType = REGULAR,
    )
    private val extra = pending.copy(id = UUID.randomUUID(), classType = EXTRA)
    private val present = pending.copy(id = UUID.randomUUID(), status = PRESENT)
    private val cancelled = pending.copy(id = UUID.randomUUID(), status = CANCELLED)
    private val baseline = listOf(pending, extra, present, cancelled)

    @Test fun bulkDefaultsPreserveMarksAndCancellationKeepsExtras() = runBlocking {
        withFixture { db, repo ->
            val cancelTargets = bulkAttendanceTargets(baseline, CANCELLED, false)
            assertEquals(setOf(pending), cancelTargets)
            assertTrue(repo.applyBulkMark(date, CANCELLED, false, cancelTargets))

            val current = repo.getAttendanceByDate(date)
            val absentTargets = bulkAttendanceTargets(current, ABSENT, false)
            assertEquals(setOf(extra), absentTargets)
            assertTrue(repo.applyBulkMark(date, ABSENT, false, absentTargets))
            assertEquals(subject.copy(totalClasses = 2), db.subjectDao().getOne(subject.id))

            val replace = bulkAttendanceTargets(repo.getAttendanceByDate(date), ABSENT, true)
            assertEquals(setOf(present), replace)
            assertTrue(repo.applyBulkMark(date, ABSENT, true, replace))
            assertEquals(subject.copy(totalClasses = 2, attendedClasses = 0), db.subjectDao().getOne(subject.id))
            val rows = repo.getAttendanceByDate(date).associateBy { it.id }
            assertEquals(setOf(pending.id, extra.id, present.id, cancelled.id), rows.keys)
            assertEquals(CANCELLED, rows[pending.id]?.status)
            assertEquals(CANCELLED, rows[cancelled.id]?.status)
            assertEquals(ABSENT, rows[extra.id]?.status)
            assertEquals(EXTRA, rows[extra.id]?.classType)
        }
    }

    @Test fun bulkStalePreviewAndArchivedSubjectWriteNothing() = runBlocking {
        withFixture { db, repo ->
            val preview = bulkAttendanceTargets(baseline, PRESENT, false)
            assertEquals(setOf(pending, extra), preview)
            val changed = extra.copy(status = ABSENT)
            db.attendanceRecordDao().update(changed)
            assertFalse(repo.applyBulkMark(date, PRESENT, false, preview))
            assertFalse(repo.applyBulkMark(date.plusDays(1), PRESENT, false, setOf(pending)))

            val schedule = ScheduleRepository(db.sessionRecordDao(), db.subjectDao(), db.semesterDao())
            schedule.setSemesterArchived(term.id, true)
            assertFalse(repo.applyBulkMark(date, PRESENT, false, setOf(pending)))
            assertEquals(setOf(pending, changed, present, cancelled), repo.getAttendanceByDate(date).toSet())
            assertEquals(subject, db.subjectDao().getOne(subject.id))
        }
    }

    private suspend fun withFixture(block: suspend (AttendanceDatabase, AttendanceRepository) -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AttendanceDatabase::class.java).build()
        try {
            db.plannerRestoreDao().apply {
                insertSemesters(listOf(term))
                insertSubjects(listOf(subject))
                insertAttendance(baseline)
            }
            block(db, AttendanceRepository(db.attendanceRecordDao(), db.subjectDao()))
        } finally {
            db.close()
        }
    }
}
