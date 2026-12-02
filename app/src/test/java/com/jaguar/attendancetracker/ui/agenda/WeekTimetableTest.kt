package com.jaguar.attendancetracker.ui.agenda

import com.jaguar.attendancetracker.backend.daos.TimetableEntry
import com.jaguar.attendancetracker.backend.daos.TimetableOrderRow
import com.jaguar.attendancetracker.backend.entities.Semester
import com.jaguar.attendancetracker.backend.entities.SessionRecord
import com.jaguar.attendancetracker.backend.entities.Subject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WeekTimetableTest {
    @Test fun keepsOnlyCurrentEligibleSlotsInOrder() {
        val date = LocalDate.of(2026, 12, 2)
        val term = Semester(name = "Semester", startDate = date.minusDays(7), endDate = date.plusDays(6))
        fun slot(name: String, order: Int, paused: Boolean = false, archived: Boolean = false,
                 eligible: LocalDate = date): TimetableEntry {
            val subject = Subject(name = name, semesterId = term.id, startDate = eligible,
                isEnded = paused, color = "PINK", professor = null, roomNo = null, notes = null)
            return TimetableEntry(TimetableOrderRow(SessionRecord(
                subjectId = subject.id, orderNo = order, dayOfWeek = date.dayOfWeek.value, startDate = eligible,
            ), term.id, archived), subject)
        }
        val preview = WeekTimetable(
            listOf(slot("Second", 2), slot("First", 1), slot("Paused", 0, paused = true),
                slot("Archived", 0, archived = true), slot("Future start", 0, eligible = date.plusDays(1))),
            mapOf(term.id to term),
        )
        assertEquals(listOf("First", "Second"), preview.classes(date, date).map { it.name })
        val first = preview.classes(date, date).first()
        val marked = preview.classes(date, date, setOf(WeekCancellation(first.id, date)))
        assertEquals(listOf(true, false), marked.map { it.cancelled })
        assertTrue(preview.classes(date, date, setOf(WeekCancellation(first.id, date.plusWeeks(1))))
            .none { it.cancelled })
        assertTrue(preview.classes(date.minusWeeks(1), date).isEmpty())
        assertTrue(preview.classes(date.plusWeeks(1), date).isEmpty())
        assertTrue(preview.classes(date.plusDays(1), date).isEmpty())
    }
}
