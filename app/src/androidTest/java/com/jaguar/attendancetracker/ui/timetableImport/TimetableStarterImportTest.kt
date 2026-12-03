package com.jaguar.attendancetracker.ui.timetableImport

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.jaguar.attendancetracker.backend.AttendanceDatabase
import com.jaguar.attendancetracker.backend.entities.Semester
import com.jaguar.attendancetracker.backend.entities.SessionRecord
import com.jaguar.attendancetracker.backend.entities.Subject
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class TimetableStarterImportTest {
    @Test fun previewIsReadOnlyApplyIsIdempotentAndArchivedChangeInvalidatesReview() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AttendanceDatabase::class.java).build()
        try {
            val start = LocalDate.of(2026, 12, 2)
            val term = Semester(name = "Term", startDate = start, endDate = null)
            val importer = TimetableStarterImport(db)
            val file = TimetableStarter(listOf(StarterCourse("math", "Math")),
                listOf(StarterSlot("math", 1, 1), StarterSlot("math", 1, 2)), listOf("Unclear Friday"))
            val first = requireNotNull(importer.prepareFirstSemester(file, term.name, start))
            assertTrue(first.preview.createsTerm)
            assertTrue(db.plannerRestoreDao().semesters().isEmpty())
            val termId = first.preview.term.id
            assertTrue(first.preview.hasChanges)
            val dao = db.plannerRestoreDao()
            assertTrue(dao.subjects().isEmpty())
            assertTrue(dao.schedule().isEmpty())
            assertEquals(TimetableStarterResult.APPLIED, first.apply())
            assertEquals(listOf(termId), dao.semesters().map { it.id })
            assertEquals(1, dao.subjects().size)
            assertEquals(2, dao.schedule().size)
            assertTrue(dao.attendance().isEmpty())
            val repeat = requireNotNull(importer.prepare(file, termId, start))
            assertFalse(repeat.preview.hasChanges)
            assertEquals(TimetableStarterResult.NOTHING_TO_ADD, repeat.apply())
            val future = requireNotNull(importer.prepare(file.copy(
                slots = file.slots + StarterSlot("math", 2, 1),
            ), termId, start))
            db.semesterDao().setArchived(termId, true)
            assertEquals(TimetableStarterResult.STALE, future.apply())
            assertEquals(2, dao.schedule().size)
            assertTrue(dao.attendance().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test fun editedDraftAppendsToAnOccupiedDayWithoutMovingSavedClasses() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AttendanceDatabase::class.java).build()
        try {
            val start = LocalDate.of(2026, 12, 2)
            val term = Semester(name = "Term", startDate = start, endDate = null)
            val physics = Subject(semesterId = term.id, name = "Physics", startDate = start,
                isEnded = false, color = "PINK", professor = null, roomNo = null, notes = null)
            val existing = SessionRecord(subjectId = physics.id, dayOfWeek = 1, orderNo = 0, startDate = start)
            val dao = db.plannerRestoreDao()
            dao.insertSemesters(listOf(term))
            dao.insertSubjects(listOf(physics))
            dao.insertSchedule(listOf(existing))

            val draft = TimetableStarterDraft.from(TimetableStarter(
                listOf(StarterCourse("math", "Math"), StarterCourse("physics", "Physics")),
                listOf(StarterSlot("math", 2, 1), StarterSlot("physics", 5, 1)), emptyList(),
            )).renameCourse("math", "Algebra")
                .editSlot(0, StarterSlot("math", 1, 1))
                .includeSlot(1, false).editSlot(1, StarterSlot("physics", 1, 2))
            val corrected = requireNotNull(draft.selection())
            val importer = TimetableStarterImport(db)
            val plan = requireNotNull(importer.prepare(corrected, term.id, start))
            assertEquals(listOf(existing), dao.schedule())
            val row = plan.preview.slots.single()
            assertEquals("Algebra", row.name)
            assertTrue(row.appendsAfterExisting)
            assertEquals(TimetableStarterResult.APPLIED, plan.apply())
            val slots = dao.schedule().sortedBy { it.orderNo }
            assertEquals(existing, slots.first())
            assertEquals(listOf(0, 1), slots.map { it.orderNo })
            assertTrue(slots.all { it.dayOfWeek == 1 })
            assertTrue(dao.attendance().isEmpty())
            val repeat = requireNotNull(importer.prepare(corrected, term.id, start))
            assertFalse(repeat.preview.hasChanges)
            assertEquals(TimetableStarterResult.NOTHING_TO_ADD, repeat.apply())
        } finally {
            db.close()
        }
    }
}
