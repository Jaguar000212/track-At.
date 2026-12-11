package com.jaguar.attendancetracker.backend

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.jaguar.attendancetracker.backend.entities.AttendanceRecord
import com.jaguar.attendancetracker.backend.entities.Semester
import com.jaguar.attendancetracker.backend.entities.SessionRecord
import com.jaguar.attendancetracker.backend.entities.Subject
import com.jaguar.attendancetracker.backend.enums.AttendanceStatus
import com.jaguar.attendancetracker.backend.enums.ClassType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class QuickAttendanceWriteTest {
    @Test
    fun scheduledQuickMarkTouchesOnlyExpectedOccurrenceAndUndoRestoresOriginalPresence() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AttendanceDatabase::class.java).build()
        try {
            val date = LocalDate.of(2026, 12, 2)
            val term = Semester(name = "Term", startDate = date, endDate = null)
            val subject = Subject(name = "Math", semesterId = term.id, startDate = date, isEnded = false,
                color = "PINK", professor = null, roomNo = null, notes = null)
            db.semesterDao().insert(term)
            db.subjectDao().insert(subject)
            val target = SessionRecord(subjectId = subject.id, dayOfWeek = date.dayOfWeek.value, startDate = date)
            db.sessionRecordDao().insert(target)
            db.sessionRecordDao().insert(target.copy(id = java.util.UUID.randomUUID(), orderNo = 2))
            val dao = db.attendanceRecordDao()
            val first = requireNotNull(dao.markQuickScheduled(target.id, subject.id, date, null, AttendanceStatus.PRESENT))
            assertEquals(listOf(first.record), dao.getByDate(date))
            assertNull(dao.markQuickScheduled(target.id, subject.id, date, null, AttendanceStatus.ABSENT))
            assertTrue(dao.undoQuickScheduled(first))
            assertTrue(dao.getByDate(date).isEmpty())
            val unmarked = first.record.copy(status = null)
            assertTrue(dao.insertOperational(unmarked))
            assertNull(dao.markQuickScheduled(target.id, subject.id, date, null, AttendanceStatus.PRESENT))
            val second = requireNotNull(dao.markQuickScheduled(target.id, subject.id, date, unmarked.id, AttendanceStatus.ABSENT))
            assertEquals(1, db.subjectDao().getOne(subject.id).totalClasses)
            assertTrue(dao.undoQuickScheduled(second))
            assertEquals(listOf(unmarked), dao.getByDate(date))
            assertEquals(subject, db.subjectDao().getOne(subject.id))
        } finally {
            db.close()
        }
    }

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
    @Test
    fun moveKeepsRecordIdentityAndRejectsStaleAttendanceActions() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AttendanceDatabase::class.java).build()
        try {
            val monday = LocalDate.of(2026, 12, 7)
            val wednesday = monday.plusDays(2)
            val term = Semester(name = "Term", startDate = monday, endDate = monday.plusMonths(1))
            val subject = Subject(name = "Math", semesterId = term.id, startDate = monday, isEnded = false,
                color = "PINK", professor = null, roomNo = null, notes = null)
            db.semesterDao().insert(term)
            db.subjectDao().insert(subject)
            val slot = SessionRecord(subjectId = subject.id, dayOfWeek = monday.dayOfWeek.value, startDate = monday)
            db.sessionRecordDao().insert(slot)
            val dao = db.attendanceRecordDao()
            val source = AttendanceRecord(subjectId = subject.id, sessionId = slot.id, date = monday,
                status = null, classType = ClassType.REGULAR)
            val next = source.copy(id = java.util.UUID.randomUUID(), date = monday.plusWeeks(1))
            val marked = next.copy(status = AttendanceStatus.PRESENT)
            assertTrue(dao.insertOperational(source))
            assertTrue(dao.insertOperational(next))
            assertFalse(dao.moveUnmarkedOccurrence(source, monday.plusWeeks(2), monday))
            assertFalse(dao.moveUnmarkedOccurrence(source, wednesday.minusWeeks(1), monday))
            assertTrue(dao.markReviewedOccurrence(next, AttendanceStatus.PRESENT))
            assertFalse(dao.moveUnmarkedOccurrence(marked, wednesday, monday))

            assertTrue(dao.moveUnmarkedOccurrence(source, wednesday, monday))
            assertFalse(dao.moveUnmarkedOccurrence(source, wednesday.plusDays(1), monday))
            assertFalse(dao.markReviewedOccurrence(source, AttendanceStatus.ABSENT))
            assertFalse(dao.insertOperational(source.copy(id = java.util.UUID.randomUUID())))
            assertNull(dao.markQuickScheduled(slot.id, subject.id, monday, null, AttendanceStatus.PRESENT))
            assertTrue(dao.getByDate(monday).isEmpty())
            val moved = source.copy(date = wednesday, rescheduledFrom = monday)
            assertEquals(listOf(moved), dao.getByDate(wednesday))
            assertEquals(listOf(marked), dao.getByDate(next.date))
            assertEquals(listOf(slot), db.sessionRecordDao().getBySubject(subject.id))
            assertEquals(1, db.subjectDao().getOne(subject.id).totalClasses)
            assertTrue(dao.markReviewedOccurrence(moved, AttendanceStatus.PRESENT))
            assertEquals(2, db.subjectDao().getOne(subject.id).totalClasses)
        } finally {
            db.close()
        }
    }

    @Test
    fun dayMarkUndoRestoresTheExactPreviousStatusAndRejectsNewerMarks() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AttendanceDatabase::class.java).build()
        try {
            val date = LocalDate.of(2026, 12, 2)
            val term = Semester(name = "Term", startDate = date, endDate = null)
            val subject = Subject(name = "Math", semesterId = term.id, startDate = date, isEnded = false,
                color = "PINK", professor = null, roomNo = null, notes = null)
            db.semesterDao().insert(term)
            db.subjectDao().insert(subject)
            val dao = db.attendanceRecordDao()
            val before = AttendanceRecord(subjectId = subject.id, sessionId = null, date = date,
                status = null, classType = ClassType.EXTRA)
            assertTrue(dao.insertOperational(before))
            val present = before.copy(status = AttendanceStatus.PRESENT)
            assertTrue(dao.markReviewedOccurrence(before, AttendanceStatus.PRESENT))
            assertTrue(dao.markReviewedOccurrence(present, AttendanceStatus.ABSENT))
            assertFalse(dao.undoReviewedMark(before, AttendanceStatus.PRESENT))
            assertTrue(dao.undoReviewedMark(present, AttendanceStatus.ABSENT))
            assertEquals(present, dao.findById(before.id))
            assertEquals(1, db.subjectDao().getOne(subject.id).attendedClasses)
            assertTrue(dao.undoReviewedMark(before, AttendanceStatus.PRESENT))
            assertEquals(before, dao.findById(before.id))
            assertEquals(0, db.subjectDao().getOne(subject.id).totalClasses)
            assertFalse(dao.undoReviewedMark(before, AttendanceStatus.PRESENT))
        } finally {
            db.close()
        }
    }
}
