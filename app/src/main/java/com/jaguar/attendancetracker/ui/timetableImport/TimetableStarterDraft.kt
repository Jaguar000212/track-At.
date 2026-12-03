package com.jaguar.attendancetracker.ui.timetableImport

import java.util.Locale

internal const val STARTER_MAX_ORDER = 20
internal const val STARTER_MAX_NAME = 100

internal fun validStarterName(value: String): Boolean =
    value.isNotBlank() && value.length <= STARTER_MAX_NAME && value.none { it.isISOControl() }

internal enum class StarterDraftIssue { INVALID_NAME, DUPLICATE_NAME, INVALID_SLOT, DUPLICATE_SLOT }

internal data class StarterDraftRow(val id: Int, val slot: StarterSlot, val included: Boolean = true)

/** IDs are local to the loaded file and never change when the student moves a row. */
internal data class TimetableStarterDraft(
    val courses: List<StarterCourse>,
    val rows: List<StarterDraftRow>,
    val unresolved: List<String>,
) {
    fun renameCourse(key: String, name: String) =
        copy(courses = courses.map { if (it.key == key) it.copy(name = name) else it })

    fun editSlot(id: Int, slot: StarterSlot) =
        copy(rows = rows.map { if (it.id == id) it.copy(slot = slot) else it })

    fun includeSlot(id: Int, include: Boolean) =
        copy(rows = rows.map { if (it.id == id) it.copy(included = include) else it })

    fun issue(): StarterDraftIssue? {
        if (courses.any { !validStarterName(it.name) }) return StarterDraftIssue.INVALID_NAME
        if (courses.distinctBy { it.name.trim().lowercase(Locale.ROOT) }.size != courses.size) {
            return StarterDraftIssue.DUPLICATE_NAME
        }
        val keys = courses.map { it.key }.toSet()
        val slots = rows.filter { it.included }.map { it.slot }
        if (slots.any { it.courseKey !in keys || it.weekday !in 1..7 || it.order !in 1..STARTER_MAX_ORDER }) {
            return StarterDraftIssue.INVALID_SLOT
        }
        if (slots.distinctBy { it.weekday to it.order }.size != slots.size) return StarterDraftIssue.DUPLICATE_SLOT
        return null
    }

    fun selection(): TimetableStarter? {
        if (issue() != null) return null
        return TimetableStarter(
            courses.map { it.copy(name = it.name.trim()) },
            rows.filter { it.included }.map { it.slot }.sortedWith(compareBy({ it.weekday }, { it.order })),
            unresolved,
        )
    }

    companion object {
        fun from(file: TimetableStarter) = TimetableStarterDraft(
            file.courses, file.slots.mapIndexed { index, slot -> StarterDraftRow(index, slot) }, file.unresolved,
        )
    }
}
