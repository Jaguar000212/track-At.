package com.jaguar.attendancetracker.ui.agenda

import com.jaguar.attendancetracker.backend.entities.BoardItem
import com.jaguar.attendancetracker.backend.entities.Exam
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.UUID

internal enum class AgendaKind { TASK, EXAM }

internal data class AgendaItem(val id: UUID, val title: String, val kind: AgendaKind, val date: LocalDate?, val semesterId: UUID? = null) {
    val key: String get() = if (kind == AgendaKind.TASK) "task-$id" else "exam-$id"
}

internal data class AgendaEntries(
    val dated: Map<LocalDate, List<AgendaItem>>,
    val undated: List<AgendaItem>,
)

internal data class AgendaWeekReview(val dueTasks: Int, val datedExams: Int, val undated: Int)

internal fun AgendaEntries.review(days: List<LocalDate>): AgendaWeekReview {
    val weekItems = days.flatMap { dated[it].orEmpty() }
    return AgendaWeekReview(
        dueTasks = weekItems.count { it.kind == AgendaKind.TASK },
        datedExams = weekItems.count { it.kind == AgendaKind.EXAM },
        undated = undated.size,
    )
}

internal fun projectAgenda(tasks: List<BoardItem>, exams: List<Exam>): AgendaEntries {
    val items = (
        tasks.filterNot { it.isDone }.map { AgendaItem(it.id, it.title, AgendaKind.TASK, it.dueDate) } +
            exams.map { AgendaItem(it.id, it.title, AgendaKind.EXAM, it.date, it.semesterId) }
        ).sortedWith(compareBy(AgendaItem::kind, AgendaItem::title, AgendaItem::key))
    return AgendaEntries(items.filter { it.date != null }.groupBy { requireNotNull(it.date) }, items.filter { it.date == null })
}

internal fun AgendaEntries.forSemester(semesterId: UUID?): AgendaEntries {
    if (semesterId == null) return this
    fun visible(item: AgendaItem) = item.kind == AgendaKind.TASK || item.semesterId == null || item.semesterId == semesterId
    return AgendaEntries(dated.mapValues { (_, items) -> items.filter(::visible) }, undated.filter(::visible))
}

internal fun agendaWeek(selected: LocalDate, firstDay: DayOfWeek): List<LocalDate> {
    val start = selected.with(TemporalAdjusters.previousOrSame(firstDay))
    return List(7) { start.plusDays(it.toLong()) }
}
