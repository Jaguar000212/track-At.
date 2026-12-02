package com.jaguar.attendancetracker.ui.agenda

import com.jaguar.attendancetracker.backend.daos.TimetableEntry
import com.jaguar.attendancetracker.backend.entities.Semester
import java.time.LocalDate
import java.util.UUID

internal data class WeekClass(val id: UUID, val name: String, val term: String)

internal data class WeekTimetable(
    val slots: List<TimetableEntry> = emptyList(),
    val terms: Map<UUID, Semester> = emptyMap(),
) {
    /** Current schedule only; never materialize rows or represent it as historical attendance. */
    fun classes(date: LocalDate, today: LocalDate): List<WeekClass> {
        if (date < today) return emptyList()
        return slots.asSequence()
            .filter { entry ->
                val row = entry.order
                val term = terms[row.termId]
                !row.archived && !entry.subject.isEnded && term != null && !term.isArchived &&
                    row.session.dayOfWeek == date.dayOfWeek.value && row.session.startDate <= date &&
                    entry.subject.startDate <= date && term.startDate <= date &&
                    (term.endDate?.let { date <= it } ?: true)
            }
            .sortedWith(compareBy({ it.order.session.orderNo }, { it.order.session.id }))
            .map { WeekClass(it.order.session.id, it.subject.name, terms.getValue(it.order.termId).name) }
            .toList()
    }
}
