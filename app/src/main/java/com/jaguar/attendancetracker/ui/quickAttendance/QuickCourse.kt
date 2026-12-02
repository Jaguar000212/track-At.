package com.jaguar.attendancetracker.ui.quickAttendance

import java.time.LocalDate
import java.util.UUID

internal data class QuickCourse(
    val id: UUID,
    val name: String,
    val term: String,
    val termStart: LocalDate,
)
