package com.jaguar.attendancetracker.ui.timetableImport

import androidx.room.withTransaction
import com.jaguar.attendancetracker.backend.AttendanceDatabase
import com.jaguar.attendancetracker.backend.daos.TimetableOrderRow
import com.jaguar.attendancetracker.backend.entities.Semester
import com.jaguar.attendancetracker.backend.entities.SessionRecord
import com.jaguar.attendancetracker.backend.entities.Subject
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

internal enum class StarterCourseAction { ADD, REUSE, SKIP_AMBIGUOUS }
internal enum class StarterSlotAction { ADD, ALREADY_EXISTS, SKIP_AMBIGUOUS, SKIP_PAUSED }

internal data class StarterCourseReview(val course: StarterCourse, val action: StarterCourseAction)
internal data class StarterSlotReview(
    val slot: StarterSlot,
    val name: String,
    val action: StarterSlotAction,
    val appendsAfterExisting: Boolean,
)

internal data class TimetableStarterPreview(
    val term: Semester,
    val start: LocalDate,
    val courses: List<StarterCourseReview>,
    val slots: List<StarterSlotReview>,
    val unresolved: List<String>,
    val createsTerm: Boolean = false,
) {
    val hasChanges get() = courses.any { it.action == StarterCourseAction.ADD } ||
        slots.any { it.action == StarterSlotAction.ADD }
}

internal enum class TimetableStarterResult { APPLIED, NOTHING_TO_ADD, STALE }

internal interface PreparedTimetableStarter {
    val preview: TimetableStarterPreview
    suspend fun apply(): TimetableStarterResult
}

/** Preview without writes, then recheck the exact term/structure in an insert-only transaction. */
internal class TimetableStarterImport(private val db: AttendanceDatabase) {
    suspend fun prepare(
        starter: TimetableStarter,
        termId: UUID,
        start: LocalDate,
    ): PreparedTimetableStarter? = db.withTransaction {
        val baseline = snapshot(starter, termId, start) ?: return@withTransaction null
        val plan = buildPlan(starter, baseline, start)
        object : PreparedTimetableStarter {
            override val preview = plan.preview
            override suspend fun apply(): TimetableStarterResult = db.withTransaction apply@{
                if (snapshot(starter, termId, start) != baseline) return@apply TimetableStarterResult.STALE
                if (!preview.hasChanges) return@apply TimetableStarterResult.NOTHING_TO_ADD
                val dao = db.plannerRestoreDao()
                if (plan.subjects.isNotEmpty()) dao.insertSubjects(plan.subjects)
                if (plan.slots.isNotEmpty()) dao.insertSchedule(plan.slots)
                TimetableStarterResult.APPLIED
            }
        }
    }

    /** First-run path: a new term is only persisted with the confirmed import. */
    suspend fun prepareFirstSemester(
        starter: TimetableStarter,
        termName: String,
        start: LocalDate,
    ): PreparedTimetableStarter? = db.withTransaction {
        val name = termName.trim()
        if (name.isEmpty() || name.length > 100 || db.plannerRestoreDao().semesters().any { !it.isArchived }) {
            return@withTransaction null
        }
        val term = Semester(name = name, startDate = start, endDate = null)
        val weekdays = starter.slots.map { it.weekday }.toSet()
        suspend fun readOrder() = if (weekdays.isEmpty()) emptyList() else
            db.sessionRecordDao().readTimetableOrder(weekdays).sortedBy { it.session.id }
        val baseline = ImportBaseline(term, emptyList(), readOrder())
        val plan = buildPlan(starter, baseline, start)
        object : PreparedTimetableStarter {
            override val preview = plan.preview.copy(createsTerm = true)
            override suspend fun apply(): TimetableStarterResult = db.withTransaction confirm@{
                val dao = db.plannerRestoreDao()
                if (dao.semesters().any { !it.isArchived } || readOrder() != baseline.sessions) {
                    return@confirm TimetableStarterResult.STALE
                }
                dao.insertSemesters(listOf(term))
                dao.insertSubjects(plan.subjects)
                if (plan.slots.isNotEmpty()) dao.insertSchedule(plan.slots)
                TimetableStarterResult.APPLIED
            }
        }
    }

    private suspend fun snapshot(starter: TimetableStarter, termId: UUID, start: LocalDate): ImportBaseline? {
        val term = db.semesterDao().find(termId) ?: return null
        if (term.isArchived || start < term.startDate || term.endDate?.let { start > it } == true) return null
        val weekdays = starter.slots.map { it.weekday }.toSet()
        return ImportBaseline(
            term, db.subjectDao().readInSemester(termId).sortedBy { it.id },
            if (weekdays.isEmpty()) emptyList() else db.sessionRecordDao().readTimetableOrder(weekdays)
                .sortedBy { it.session.id },
        )
    }

    private data class ImportBaseline(
        val term: Semester,
        val subjects: List<Subject>,
        val sessions: List<TimetableOrderRow>,
    )

    private data class ImportPlan(
        val preview: TimetableStarterPreview,
        val subjects: List<Subject>,
        val slots: List<SessionRecord>,
    )

    private fun buildPlan(starter: TimetableStarter, baseline: ImportBaseline, start: LocalDate): ImportPlan {
        val subjectsByName = baseline.subjects.groupBy { it.name.trim().lowercase(Locale.ROOT) }
        val courseMatches = mutableMapOf<String, Subject>()
        val newSubjects = mutableListOf<Subject>()
        val courseReviews = starter.courses.map { course ->
            val matches = subjectsByName[course.name.lowercase(Locale.ROOT)].orEmpty()
            val action = when (matches.size) {
                0 -> {
                    val subject = Subject(
                        name = course.name, semesterId = baseline.term.id, startDate = start,
                        isEnded = false, color = "PINK", professor = null, roomNo = null,
                        notes = null, minAttendance = baseline.term.targetAttendance,
                    )
                    courseMatches[course.key] = subject
                    newSubjects.add(subject)
                    StarterCourseAction.ADD
                }
                1 -> {
                    courseMatches[course.key] = matches.single()
                    StarterCourseAction.REUSE
                }
                else -> StarterCourseAction.SKIP_AMBIGUOUS
            }
            StarterCourseReview(course, action)
        }
        val names = starter.courses.associate { it.key to it.name }
        val days = baseline.sessions.map { it.session }.groupBy { it.dayOfWeek }
        val orderByDay = days.mapValues { (_, slots) -> slots.maxOf { it.orderNo } }.toMutableMap()
        val existingCounts = baseline.sessions.groupingBy { it.session.subjectId to it.session.dayOfWeek }.eachCount()
        val seenCounts = mutableMapOf<Pair<UUID, Int>, Int>()
        val newSlots = mutableListOf<SessionRecord>()
        val slotReviews = starter.slots.map { slot ->
            val subject = courseMatches[slot.courseKey]
            val action = when {
                subject == null -> StarterSlotAction.SKIP_AMBIGUOUS
                subject.isEnded -> StarterSlotAction.SKIP_PAUSED
                else -> {
                    val key = subject.id to slot.weekday
                    val seen = (seenCounts[key] ?: 0) + 1
                    seenCounts[key] = seen
                    if (seen <= (existingCounts[key] ?: 0)) StarterSlotAction.ALREADY_EXISTS else {
                        val order = Math.addExact(orderByDay[slot.weekday] ?: -1, 1)
                        orderByDay[slot.weekday] = order
                        newSlots.add(SessionRecord(
                            subjectId = subject.id, dayOfWeek = slot.weekday, orderNo = order,
                            startDate = maxOf(start, subject.startDate),
                        ))
                        StarterSlotAction.ADD
                    }
                }
            }
            StarterSlotReview(slot, names.getValue(slot.courseKey), action,
                action == StarterSlotAction.ADD && slot.weekday in days)
        }
        return ImportPlan(TimetableStarterPreview(baseline.term, start, courseReviews, slotReviews, starter.unresolved),
            newSubjects, newSlots)
    }
}
