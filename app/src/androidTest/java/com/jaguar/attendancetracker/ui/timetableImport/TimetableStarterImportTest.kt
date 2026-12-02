package com.jaguar.attendancetracker.ui.timetableImport

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.jaguar.attendancetracker.backend.AttendanceDatabase
import com.jaguar.attendancetracker.backend.entities.Semester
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
}
