package com.jaguar.attendancetracker.backend

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.jaguar.attendancetracker.backend.entities.AttendanceRecord
import com.jaguar.attendancetracker.backend.entities.Semester
import com.jaguar.attendancetracker.backend.entities.Subject
import com.jaguar.attendancetracker.backend.enums.AttendanceStatus
import com.jaguar.attendancetracker.backend.enums.ClassType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class QuickAttendanceWriteTest {
    @Test
    fun retryAndUndoAreExactAndPreserveLegacyCountsAndOtherExtras() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AttendanceDatabase::class.java).build()
        try {
            val date = LocalDate.of(2026, 12, 2)
            val term = Semester(name = "Term", startDate = date, endDate = null)
            val subject = Subject(
                name = "Math", semesterId = term.id, startDate = date, isEnded = false,
                color = "PINK", professor = null, roomNo = null, notes = null,
                totalClasses = 4, attendedClasses = 3,
            )
            db.semesterDao().insert(term)
            db.subjectDao().insert(subject)
            val dao = db.attendanceRecordDao()
            val first = AttendanceRecord(
                subjectId = subject.id, sessionId = null, date = date,
                status = AttendanceStatus.PRESENT, classType = ClassType.EXTRA,
            )
            val extra = first.copy(id = java.util.UUID.randomUUID(), status = null)
            assertTrue(dao.insertManualClass(first))
            assertTrue(dao.insertManualClass(first))
            assertFalse(dao.insertManualClass(first.copy(status = AttendanceStatus.ABSENT)))
            assertTrue(dao.insertManualClass(extra))
            assertEquals(setOf(first, extra), dao.getByDate(date).toSet())
            assertEquals(subject.copy(totalClasses = 5, attendedClasses = 4), db.subjectDao().getOne(subject.id))
            assertFalse(dao.undoManualClass(first.copy(status = AttendanceStatus.ABSENT)))
            assertTrue(dao.undoManualClass(first))
            assertFalse(dao.undoManualClass(first))
            assertEquals(listOf(extra), dao.getByDate(date))
            assertEquals(subject, db.subjectDao().getOne(subject.id))
            db.semesterDao().setArchived(term.id, true)
            assertFalse(dao.insertManualClass(extra.copy(id = java.util.UUID.randomUUID())))
        } finally {
            db.close()
        }
    }
}
