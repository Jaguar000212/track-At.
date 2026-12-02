package com.jaguar.attendancetracker.ui.exams

import android.content.Intent
import android.provider.CalendarContract
import com.jaguar.attendancetracker.backend.entities.Exam
import com.jaguar.attendancetracker.ui.components.toPickerDateMillis

/** Hand an editable, date-only event to the Calendar app; never query or write the provider. */
internal fun examCalendarDraft(exam: Exam): Intent? {
    val date = exam.date ?: return null
    return Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
        .putExtra(CalendarContract.Events.TITLE, exam.title)
        .putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, date.toPickerDateMillis())
        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, date.plusDays(1).toPickerDateMillis())
}
