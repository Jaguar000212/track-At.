package com.jaguar.attendancetracker.ui.today

import com.jaguar.attendancetracker.backend.entities.AttendanceWithSubject
import com.jaguar.attendancetracker.backend.entities.BoardItem
import com.jaguar.attendancetracker.backend.entities.Exam
import com.jaguar.attendancetracker.backend.entities.SessionsWithSubject
import com.jaguar.attendancetracker.backend.enums.AttendanceStatus
import com.jaguar.attendancetracker.backend.enums.ClassType
import java.util.UUID
import java.time.LocalDate

internal sealed interface TodayState {
    val date: LocalDate

    data class Loading(override val date: LocalDate) : TodayState
    data class Error(override val date: LocalDate) : TodayState
    data class Ready(
        override val date: LocalDate,
        val records: List<AttendanceWithSubject>,
        val scheduled: List<SessionsWithSubject>,
        val eligibleSessionIds: Set<UUID> = emptySet(),
    ) : TodayState {
        val attendanceFocusSubject = records.firstOrNull { it.record.status == null }?.subject
            ?: scheduled.firstOrNull()?.subject
        val attendanceFocus = attendanceFocusSubject?.name
        val pendingCount = records.count { it.record.status == null } + scheduled.size
        val quickScheduled: QuickScheduledTarget? get() {
            if (pendingCount != 1) return null
            val new = scheduled.singleOrNull()
            if (new != null) return QuickScheduledTarget(new.session.id, new.subject.id, null, date)
            val pending = records.singleOrNull { it.record.status == null }?.record ?: return null
            val sessionId = pending.sessionId ?: return null
            if (pending.classType != ClassType.REGULAR || sessionId !in eligibleSessionIds ||
                records.count { it.record.sessionId == sessionId } != 1) return null
            return QuickScheduledTarget(sessionId, pending.subjectId, pending.id, date)
        }

        fun forDisplay(semesterId: UUID?): Ready = if (semesterId == null) this else copy(
            records = records.filter { it.subject.semesterId == semesterId },
            scheduled = scheduled.filter { it.subject.semesterId == semesterId },
        )

        fun quickForDisplay(semesterId: UUID?): QuickScheduledTarget? = quickScheduled?.takeIf {
            semesterId == null || attendanceFocusSubject?.semesterId == semesterId
        }

        val markedCount = records.count {
            it.record.status == AttendanceStatus.PRESENT || it.record.status == AttendanceStatus.ABSENT
        }
    }
}

internal data class QuickScheduledTarget(
    val sessionId: UUID, val subjectId: UUID, val recordId: UUID?, val date: LocalDate,
)

// Match Day View's eligibility. A saved record (even a cancelled one) supersedes the
// corresponding timetable slot. Extra classes have no session ID and remain independent.
internal fun todaySnapshot(
    date: LocalDate,
    records: List<AttendanceWithSubject>,
    timetable: List<SessionsWithSubject>,
    movedFromToday: Set<UUID> = emptySet(),
): TodayState.Ready {
    val todayRecords = records.filter { it.record.date == date }
    val savedSessions = todayRecords.mapNotNull { it.record.sessionId }.toHashSet()
    val eligible = timetable.filter {
        it.session.id !in movedFromToday && it.session.dayOfWeek == date.dayOfWeek.value &&
            !it.session.startDate.isAfter(date) && !it.subject.startDate.isAfter(date)
    }.sortedBy { it.session.orderNo }
    val scheduled = eligible.filter { it.session.id !in savedSessions }
    return TodayState.Ready(date, todayRecords, scheduled, eligible.mapTo(hashSetOf()) { it.session.id })
}

internal sealed interface TodayPlanning {
    data object Loading : TodayPlanning
    data class Unavailable(val date: LocalDate) : TodayPlanning
    data class Ready(val date: LocalDate, val dueTask: BoardItem?, val nextExam: Exam?) : TodayPlanning
}
