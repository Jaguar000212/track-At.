package com.jaguar.attendancetracker.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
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
    marking: Boolean = false,
) {
    val extra = record.classType == ClassType.EXTRA
    var confirmingMarked by rememberSaveable(record.id.toString(), record.status?.name) { mutableStateOf(false) }
    var removing by rememberSaveable(record.id.toString()) { mutableStateOf(false) }
    ElevatedCard(
        modifier = modifier.fillMaxWidth().padding(horizontal = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(10.dp).background(
                    Color(SubjectColor.valueOf(subject.color).color(isSystemInDarkTheme())), CircleShape,
                ))
                Text(subject.name, style = AppTypography.titleLarge, color = MaterialTheme.colorScheme.primary)
            }
            semester?.let {
                Text(it, style = AppTypography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            SessionStatus(record.status, extra)
            record.rescheduledFrom?.let { date ->
                Text(stringResource(R.string.class_move_from,
                    date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))))
            }
            subject.roomNo?.let { Text(stringResource(R.string.attendance_room, it), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            subject.professor?.let { Text(stringResource(R.string.attendance_instructor, it), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            val status = record.status
            val mayMove = onMove != null && !extra && record.sessionId != null && status == null && record.rescheduledFrom == null
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AttendanceMarkButton(AttendanceStatus.PRESENT, selected = status == AttendanceStatus.PRESENT,
                    enabled = !marking, onClick = onPresent)
                AttendanceMarkButton(AttendanceStatus.ABSENT, selected = status == AttendanceStatus.ABSENT,
                    enabled = !marking, onClick = onAbsent)
                if (mayMove || extra || status != AttendanceStatus.CANCELLED) {
                    PlannerMoreActions(stringResource(R.string.handset_actions_for, subject.name)) { dismiss ->
                        if (mayMove) DropdownMenuItem(text = { Text(stringResource(R.string.class_move_action)) },
                            enabled = !marking, onClick = { dismiss(); onMove?.invoke() })
                        DropdownMenuItem(
                            text = { Text(stringResource(if (extra) R.string.attendance_remove_extra else R.string.attendance_cancel_regular)) },
                            enabled = !marking && (extra || status != AttendanceStatus.CANCELLED),
                            onClick = {
                                dismiss()
                                when {
                                    extra -> removing = true
                                    status == AttendanceStatus.PRESENT || status == AttendanceStatus.ABSENT -> confirmingMarked = true
                                    else -> onCancel()
                                }
                            },
                        )
                    }
                }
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

@Composable
internal fun AttendanceMarkButton(
    status: AttendanceStatus,
    selected: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val absent = status == AttendanceStatus.ABSENT
    val background by animateColorAsState(
        if (selected) (if (absent) colors.error else colors.primary)
        else (if (absent) colors.errorContainer else colors.secondaryContainer),
        animationSpec = tween(180), label = "Attendance action color",
    )
    val foreground = if (selected) (if (absent) colors.onError else colors.onPrimary)
        else (if (absent) colors.onErrorContainer else colors.onSecondaryContainer)
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled && !selected,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = background, contentColor = foreground,
            disabledContainerColor = if (selected) background else colors.surfaceContainerHigh,
            disabledContentColor = if (selected) foreground else colors.onSurfaceVariant,
        ),
        modifier = Modifier.heightIn(min = 48.dp).semantics {
            this.selected = selected
        },
    ) {
        Icon(if (absent) Icons.Outlined.Close else Icons.Outlined.Check, contentDescription = null,
            modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(stringResource(attendanceStatusLabel(status)))
    }
}

@Composable
private fun SessionStatus(status: AttendanceStatus?, extra: Boolean) {
    val colors = MaterialTheme.colorScheme
    val background by animateColorAsState(when (status) {
        AttendanceStatus.PRESENT -> colors.primaryContainer
        AttendanceStatus.ABSENT -> colors.errorContainer
        else -> colors.surfaceContainerHigh
    }, tween(180), label = "Attendance status color")
    Surface(color = background, contentColor = when (status) {
        AttendanceStatus.PRESENT -> colors.onPrimaryContainer
        AttendanceStatus.ABSENT -> colors.onErrorContainer
        else -> colors.onSurfaceVariant
    }, shape = MaterialTheme.shapes.small) {
        Text(
            stringResource(R.string.attendance_session_summary,
                stringResource(if (extra) R.string.attendance_extra_class else R.string.attendance_regular_class),
                stringResource(attendanceStatusLabel(status))),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
            style = AppTypography.labelLarge,
        )
    }
}

internal fun attendanceStatusLabel(status: AttendanceStatus?): Int = when (status) {
    AttendanceStatus.PRESENT -> R.string.attendance_present
    AttendanceStatus.ABSENT -> R.string.attendance_absent
    AttendanceStatus.CANCELLED -> R.string.attendance_cancelled
    null -> R.string.attendance_unmarked
}
