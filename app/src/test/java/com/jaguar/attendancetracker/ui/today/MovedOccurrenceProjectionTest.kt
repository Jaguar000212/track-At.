package com.jaguar.attendancetracker.ui.today

import com.jaguar.attendancetracker.backend.entities.AttendanceRecord
import com.jaguar.attendancetracker.backend.entities.AttendanceWithSubject
import com.jaguar.attendancetracker.backend.entities.Semester
import com.jaguar.attendancetracker.backend.entities.SessionRecord
import com.jaguar.attendancetracker.backend.entities.SessionsWithSubject
import com.jaguar.attendancetracker.backend.entities.Subject
import com.jaguar.attendancetracker.backend.enums.ClassType
import com.jaguar.attendancetracker.ui.leave.LeaveDateRange
import com.jaguar.attendancetracker.ui.leave.LeaveSnapshot
import com.jaguar.attendancetracker.ui.leave.leaveFacts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class MovedOccurrenceProjectionTest {
    private val monday = LocalDate.of(2026, 12, 7)
    private val wednesday = monday.plusDays(2)
    private val term = Semester(name = "Term", startDate = monday, endDate = monday.plusMonths(1))
    private val subject = Subject(name = "Math", semesterId = term.id, startDate = monday, isEnded = false,
        color = "PINK", professor = null, roomNo = null, notes = null)
    private val slot = SessionRecord(subjectId = subject.id, dayOfWeek = monday.dayOfWeek.value, startDate = monday)
    private val moved = AttendanceRecord(subjectId = subject.id, sessionId = slot.id, date = wednesday,
        status = null, classType = ClassType.REGULAR, rescheduledFrom = monday)

    @Test
    fun todayHasOneDestinationAndDoesNotChangeNextWeek() {
        val timetable = listOf(SessionsWithSubject(slot, subject))
        assertEquals(0, todaySnapshot(monday, emptyList(), timetable, setOf(slot.id)).pendingCount)
        val destination = todaySnapshot(wednesday, listOf(AttendanceWithSubject(moved, subject)), timetable)
        assertEquals(1, destination.pendingCount)
        assertNull(destination.quickScheduled)
        assertEquals(listOf(moved), destination.records.map { it.record })
        assertEquals(1, todaySnapshot(monday.plusWeeks(1), emptyList(), timetable).pendingCount)
    }

    @Test
    fun leaveCountsTheMovedDateOnceAndDoesNotCountTheSource() {
        val snapshot = LeaveSnapshot(listOf(term), listOf(subject), listOf(slot), listOf(moved), emptyList())
        fun known(date: LocalDate) = leaveFacts(snapshot, LeaveDateRange(date, date), monday)
            .subjects.single().knownTimetableMisses
        assertEquals(0, known(monday))
        assertEquals(1, known(wednesday))
        assertEquals(1, known(monday.plusWeeks(1)))
    }
}
