package com.jaguar.attendancetracker.ui.agenda

import com.jaguar.attendancetracker.backend.entities.BoardItem
import com.jaguar.attendancetracker.backend.entities.Exam
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class AgendaWeekReviewTest {
    @Test fun countsOnlyOpenTasksAndExamsInTheSelectedWeek() {
        val day = LocalDate.of(2026, 12, 2)
        val data = projectAgenda(
            listOf(BoardItem(title = "Current", dueDate = day), BoardItem(title = "Done", dueDate = day, isDone = true),
                BoardItem(title = "Undated"), BoardItem(title = "Next week", dueDate = day.plusWeeks(1))),
            listOf(Exam(title = "Exam", date = day.plusDays(1)), Exam(title = "Undated exam")),
        )
        assertEquals(AgendaWeekReview(1, 1, 2), data.review(agendaWeek(day, DayOfWeek.MONDAY)))
        assertEquals(AgendaWeekReview(1, 0, 2), data.review(agendaWeek(day.plusWeeks(1), DayOfWeek.MONDAY)))
    }
}
