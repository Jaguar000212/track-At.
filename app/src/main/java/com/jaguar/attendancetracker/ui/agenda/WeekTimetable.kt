package com.jaguar.attendancetracker.ui.agenda

import com.jaguar.attendancetracker.backend.daos.TimetableEntry
import com.jaguar.attendancetracker.backend.entities.Semester
import com.jaguar.attendancetracker.backend.entities.AttendanceWithSubject
import com.jaguar.attendancetracker.backend.enums.AttendanceStatus
import java.time.LocalDate
import java.util.UUID

internal data class WeekClass(val id: UUID, val name: String, val term: String, val cancelled: Boolean = false, val movedFrom: LocalDate? = null)

internal data class WeekCancellation(val sessionId: UUID, val date: LocalDate)

internal sealed interface WeekCancellationState {
    data object Loading : WeekCancellationState
    data object Unavailable : WeekCancellationState
    data class Ready(val rows: Set<WeekCancellation>, val moves: List<AttendanceWithSubject> = emptyList()) : WeekCancellationState
}

internal data class WeekTimetable(
    val slots: List<TimetableEntry> = emptyList(),
    val terms: Map<UUID, Semester> = emptyMap(),
    val available: Boolean = true,
) {
    /** Current schedule only; never materialize rows or represent it as historical attendance. */
    fun classes(
        date: LocalDate,
        today: LocalDate,
        cancelled: Set<WeekCancellation> = emptySet(),
        semesterId: UUID? = null,
        moves: List<AttendanceWithSubject> = emptyList(),
    ): List<WeekClass> {
        if (date < today) return emptyList()
        val origins = moves.mapNotNull { row ->
            row.record.sessionId?.takeIf { row.record.rescheduledFrom == date }
        }.toSet()
        val recurring = slots.asSequence()
            .filter { entry ->
                val row = entry.order
                val term = terms[row.termId]
                (semesterId == null || row.termId == semesterId) && row.session.id !in origins && !row.archived && !entry.subject.isEnded && term != null && !term.isArchived &&
                    row.session.dayOfWeek == date.dayOfWeek.value && row.session.startDate <= date &&
                    entry.subject.startDate <= date && term.startDate <= date &&
                    (term.endDate?.let { date <= it } ?: true)
            }
            .sortedWith(compareBy({ it.order.session.orderNo }, { it.order.session.id }))
            .map { row ->
                val id = row.order.session.id
                WeekClass(id, row.subject.name, terms.getValue(row.order.termId).name,
                    WeekCancellation(id, date) in cancelled)
            }
            .toList()
        return recurring + moves.filter { row ->
            val term = terms[row.subject.semesterId]
            (semesterId == null || row.subject.semesterId == semesterId) &&
                row.record.date == date && row.record.rescheduledFrom != null &&
                term != null && !term.isArchived && !row.subject.isEnded &&
                row.subject.startDate <= date && term.startDate <= date && (term.endDate?.let { date <= it } ?: true)
        }.sortedBy { it.record.id }.map { row ->
            WeekClass(row.record.id, row.subject.name, terms.getValue(row.subject.semesterId).name,
                row.record.status == AttendanceStatus.CANCELLED, row.record.rescheduledFrom)
        }
    }
}
