package com.jaguar.attendancetracker.ui.agenda

import com.jaguar.attendancetracker.backend.daos.TimetableEntry
import com.jaguar.attendancetracker.backend.daos.TimetableOrderRow
import com.jaguar.attendancetracker.backend.entities.AttendanceRecord
import com.jaguar.attendancetracker.backend.entities.AttendanceWithSubject
import com.jaguar.attendancetracker.backend.enums.ClassType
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
    @Test fun movedDestinationAndOriginalBothRespectSemesterScope() {
        val monday = LocalDate.of(2026, 12, 7)
        val wednesday = monday.plusDays(2)
        val a = Semester(name = "A", startDate = monday, endDate = null)
        val b = Semester(name = "B", startDate = monday, endDate = null)
        val subject = Subject(name = "Networks", semesterId = a.id, startDate = monday,
            isEnded = false, color = "PINK", professor = null, roomNo = null, notes = null)
        val slot = SessionRecord(subjectId = subject.id, dayOfWeek = monday.dayOfWeek.value, startDate = monday)
        val entry = TimetableEntry(TimetableOrderRow(slot, a.id, false), subject)
        val week = WeekTimetable(listOf(entry), mapOf(a.id to a, b.id to b))
        val moved = AttendanceWithSubject(AttendanceRecord(subjectId = subject.id, sessionId = slot.id,
            date = wednesday, status = null, classType = ClassType.REGULAR, rescheduledFrom = monday), subject)

        assertTrue(week.classes(monday, monday, semesterId = a.id, moves = listOf(moved)).isEmpty())
        assertTrue(week.classes(wednesday, monday, semesterId = b.id, moves = listOf(moved)).isEmpty())
        val destination = week.classes(wednesday, monday, semesterId = a.id, moves = listOf(moved)).single()
        assertEquals(moved.record.id, destination.id)
        assertEquals(monday, destination.movedFrom)
        assertEquals(slot.id, week.classes(monday.plusWeeks(1), monday, semesterId = a.id,
            moves = listOf(moved)).single().id)
    }
}
