package com.jaguar.attendancetracker.backend.repositories

import com.jaguar.attendancetracker.backend.entities.AttendanceRecord
import com.jaguar.attendancetracker.backend.enums.AttendanceStatus
import com.jaguar.attendancetracker.backend.enums.ClassType

/** Select the exact rows shown in confirmation. Cancellation never applies to extra classes. */
internal fun bulkAttendanceTargets(
    records: List<AttendanceRecord>,
    target: AttendanceStatus,
    replaceExisting: Boolean,
): Set<AttendanceRecord> = records.filterTo(mutableSetOf()) { record ->
    when (target) {
        AttendanceStatus.CANCELLED -> record.classType == ClassType.REGULAR && record.status == null
        AttendanceStatus.PRESENT, AttendanceStatus.ABSENT ->
            record.status == null || (
                replaceExisting && record.status != target && record.status != AttendanceStatus.CANCELLED
            )
    }
}
