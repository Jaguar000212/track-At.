package com.jaguar.attendancetracker.ui.components

import com.jaguar.attendancetracker.backend.entities.Semester
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class SemesterContextTest {
    @Test fun sameNameSemestersKeepTheirOwnDatesAndIds() {
        val oldStart = LocalDate.of(2025, 1, 8)
        val newStart = LocalDate.of(2026, 1, 8)
        val old = Semester(name = "Spring", startDate = oldStart, endDate = null, isArchived = true)
        val new = Semester(name = " spring ", startDate = newStart, endDate = null)
        val fall = Semester(name = "Fall", startDate = newStart, endDate = null)
        val captions = semesterCaptionsFor(listOf(old, new, fall))
        assertEquals(oldStart, captions.getValue(old.id).disambiguatingStart)
        assertEquals(newStart, captions.getValue(new.id).disambiguatingStart)
        assertEquals("Fall", captions.getValue(fall.id).name)
        assertNull(captions.getValue(fall.id).disambiguatingStart)
    }

    @Test fun optionalSemesterLookupFailureDoesNotThrowIntoClassPresentation() = runBlocking {
        val labels = flow<List<Semester>> { error("Source unavailable") }.asSemesterCaptions().first()
        assertEquals(emptyMap<Any, Any>(), labels)
    }
}
