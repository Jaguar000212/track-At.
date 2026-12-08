package com.jaguar.attendancetracker.ui.components

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jaguar.attendancetracker.R
import com.jaguar.attendancetracker.backend.entities.AttendanceRecord
import com.jaguar.attendancetracker.backend.entities.Subject
import com.jaguar.attendancetracker.backend.enums.AttendanceStatus
import com.jaguar.attendancetracker.backend.enums.ClassType
import com.jaguar.attendancetracker.backend.enums.SubjectColor
import com.jaguar.attendancetracker.ui.theme.AppTypography
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SessionCard(
    record: AttendanceRecord,
    subject: Subject,
    modifier: Modifier = Modifier,
    semester: String? = null,
    onPresent: () -> Unit,
    onAbsent: () -> Unit,
    onCancel: () -> Unit,
    onMove: (() -> Unit)? = null,
) {
    val extra = record.classType == ClassType.EXTRA
    var confirmingMarked by rememberSaveable(record.id.toString(), record.status?.name) { mutableStateOf(false) }
    var removing by rememberSaveable(record.id.toString()) { mutableStateOf(false) }
    ElevatedCard(
        modifier = modifier.fillMaxWidth().padding(horizontal = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(SubjectColor.valueOf(subject.color).color(isSystemInDarkTheme())),
        ),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(subject.name, style = AppTypography.titleLarge)
            semester?.let { Text(it, style = AppTypography.labelMedium) }
            Text(
                stringResource(
                    R.string.attendance_session_summary,
                    stringResource(if (extra) R.string.attendance_extra_class else R.string.attendance_regular_class),
                    stringResource(attendanceStatusLabel(record.status)),
                ),
                style = AppTypography.labelLarge,
            )
            record.rescheduledFrom?.let { date ->
                Text(stringResource(R.string.class_move_from,
                    date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))))
            }
            subject.roomNo?.let { Text(stringResource(R.string.attendance_room, it)) }
            subject.professor?.let { Text(stringResource(R.string.attendance_instructor, it)) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onMove != null && !extra && record.sessionId != null &&
                    record.status == null && record.rescheduledFrom == null
                ) TextButton(onClick = onMove, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.class_move_action))
                }
                TextButton(
                    onClick = onPresent, enabled = record.status != AttendanceStatus.PRESENT,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.attendance_present)) }
                TextButton(
                    onClick = onAbsent, enabled = record.status != AttendanceStatus.ABSENT,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.attendance_absent)) }
                TextButton(
                    onClick = {
                        when {
                            extra -> removing = true
                            record.status == AttendanceStatus.PRESENT || record.status == AttendanceStatus.ABSENT ->
                                confirmingMarked = true
                            else -> onCancel()
                        }
                    },
                    enabled = extra || record.status != AttendanceStatus.CANCELLED,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(if (extra) R.string.attendance_remove_extra else R.string.attendance_cancel_regular)) }
            }
        }
    }
    if (confirmingMarked) AlertDialog(
        onDismissRequest = { confirmingMarked = false },
        title = { Text(stringResource(R.string.attendance_cancel_marked_title, subject.name)) },
        text = { Text(stringResource(R.string.attendance_cancel_marked_detail)) },
        confirmButton = {
            TextButton(onClick = { confirmingMarked = false; onCancel() }) {
                Text(stringResource(R.string.attendance_cancel_regular))
            }
        },
        dismissButton = {
            TextButton(onClick = { confirmingMarked = false }) { Text(stringResource(R.string.attendance_keep_mark)) }
        },
    )
    if (removing) AlertDialog(
        onDismissRequest = { removing = false },
        title = { Text(stringResource(R.string.attendance_remove_extra_title, subject.name)) },
        text = { Text(stringResource(R.string.attendance_remove_extra_detail)) },
        confirmButton = {
            TextButton(onClick = { removing = false; onCancel() }) {
                Text(stringResource(R.string.attendance_remove_extra), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = { removing = false }) { Text(stringResource(R.string.attendance_keep_extra)) }
        },
    )
}

internal fun attendanceStatusLabel(status: AttendanceStatus?): Int = when (status) {
    AttendanceStatus.PRESENT -> R.string.attendance_present
    AttendanceStatus.ABSENT -> R.string.attendance_absent
    AttendanceStatus.CANCELLED -> R.string.attendance_cancelled
    null -> R.string.attendance_unmarked
}
