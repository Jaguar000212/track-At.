package com.jaguar.attendancetracker.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jaguar.attendancetracker.R
import com.jaguar.attendancetracker.backend.entities.Semester
import com.jaguar.attendancetracker.backend.entities.Subject
import com.jaguar.attendancetracker.backend.enums.StatusColor
import com.jaguar.attendancetracker.backend.enums.SubjectColor
import com.jaguar.attendancetracker.ui.theme.AppTypography
import kotlin.math.absoluteValue


@OptIn(ExperimentalStdlibApi::class, ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SubjectCard(
    subject: Subject,
    modifier: Modifier = Modifier,
    availableSemesters: List<Semester> = emptyList(),
    onClick: (subject: Subject) -> Unit,
    onEdit: (subject: Subject) -> Unit,
    schedulingUpdating: Boolean,
    schedulingFailed: Boolean,
    onSetSchedulingPaused: (Boolean) -> Unit,
    onDelete: (subject: Subject) -> Unit
) {
    var showDeleteAlert by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    val isDark = isSystemInDarkTheme()

    val required = subject.requiredToMakeUp()
    val currentPercent = subject.attendancePercentage()
    var animationTarget by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(currentPercent) {
        animationTarget = (currentPercent / 100f).coerceIn(0f, 1f)
    }

    val animatedProgress by animateFloatAsState(
        targetValue = animationTarget,
        animationSpec = tween(durationMillis = 500),
        label = "ProgressAnimation"
    )

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clickable(onClick = { onClick(subject) }),
        colors = CardDefaults.cardColors()
            .copy(containerColor = Color(SubjectColor.valueOf(subject.color).color(isDark)))
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                Modifier
                    .padding(8.dp)
                    .weight(1f)
            ) {
                Text(
                    text = subject.name,
                    style = AppTypography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                if (subject.isEnded) {
                    Text(stringResource(R.string.subject_scheduling_paused), style = AppTypography.labelMedium)
                }
                if (schedulingFailed) {
                    Text(
                        stringResource(R.string.subject_scheduling_failed),
                        color = MaterialTheme.colorScheme.error, style = AppTypography.labelMedium,
                    )
                }
                Text(
                    when {
                        subject.totalClasses == 0 -> stringResource(R.string.subject_no_counted_classes)
                        required < 0 -> pluralStringResource(R.plurals.subject_classes_needed, required.absoluteValue, required.absoluteValue)
                        required > 0 -> pluralStringResource(R.plurals.subject_classes_spare, required, required)
                        else -> stringResource(R.string.subject_no_classes_to_spare)
                    },
                    style = AppTypography.labelMedium,
                )
                Text(
                    stringResource(R.string.subject_marked_summary, subject.attendedClasses, subject.totalClasses),
                    style = AppTypography.bodyMedium,
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = { showEditDialog = true }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Outlined.Create, stringResource(R.string.subject_edit_named, subject.name))
                    }
                    IconButton(onClick = { showDeleteAlert = true }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Outlined.Delete, stringResource(R.string.subject_delete_named, subject.name),
                            tint = MaterialTheme.colorScheme.error)
                    }
                    SubjectSchedulingAction(
                        subject.name, subject.isEnded, schedulingUpdating, onSetSchedulingPaused,
                    )
                }

            }
            if (subject.totalClasses > 0) Box(
                modifier = Modifier
                    .padding(8.dp)
                    .size(84.dp), contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier.fillMaxSize(),
                    strokeWidth = 8.dp,
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        "${"%.1f".format(currentPercent)}%", style = AppTypography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),

                        color = when {
                            currentPercent < subject.minAttendance - 5 -> Color(
                                StatusColor.ALERT.color(
                                    isSystemInDarkTheme()
                                )
                            )

                            currentPercent > subject.minAttendance + 5 -> Color(
                                StatusColor.GOOD.color(isSystemInDarkTheme())
                            )

                            else -> Color(
                                StatusColor.WARNING.color(
                                    isSystemInDarkTheme()
                                )
                            )
                        }
                    )
                    Text(
                        stringResource(R.string.attendance_present), style = AppTypography.bodySmall.copy(
                            fontWeight = FontWeight.Thin
                        ), color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showDeleteAlert) AlertDialog(
        onDismissRequest = { showDeleteAlert = false },
        dismissButton = {
            TextButton({ showDeleteAlert = false }) {
                Text(
                    stringResource(android.R.string.cancel),
                    style = AppTypography.labelMedium,
                )
            }
        },
        confirmButton = {
            TextButton({
                onDelete(subject)
                showDeleteAlert = false
            }) {
                Text(
                    stringResource(R.string.subject_delete_action),
                    style = AppTypography.labelMedium,
                )
            }
        },
        modifier = Modifier,
        title = {
            Text(
                stringResource(R.string.subject_delete_named, subject.name),
                style = AppTypography.titleMedium,
            )
        },
        text = {
            Text(
                stringResource(R.string.subject_delete_detail),
                style = AppTypography.bodyMedium,
            )
        })

    if (showEditDialog) {
        EditSubjectBottomSheet(
            subject = subject,
            onDismiss = { showEditDialog = false },
            onSave = {
                onEdit(it)
                showEditDialog = false
            },
            availableSemesters = availableSemesters
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SubjectSchedulingAction(
    name: String,
    paused: Boolean,
    updating: Boolean,
    onChange: (Boolean) -> Unit,
) {
    var confirm by rememberSaveable(paused) { mutableStateOf(false) }
    val action = if (paused) R.string.subject_scheduling_resume else R.string.subject_scheduling_pause
    val iconDescription = stringResource(
        if (paused) R.string.subject_scheduling_resume_named else R.string.subject_scheduling_pause_named,
        name,
    )
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(stringResource(action)) } },
        state = rememberTooltipState(),
    ) {
        IconButton(onClick = { confirm = true }, enabled = !updating, modifier = Modifier.size(48.dp)) {
            if (paused) {
                Icon(Icons.Outlined.PlayArrow, contentDescription = iconDescription)
            } else {
                Icon(androidx.compose.ui.res.painterResource(R.drawable.pause), contentDescription = iconDescription)
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text(stringResource(
            if (paused) R.string.subject_scheduling_resume_title else R.string.subject_scheduling_pause_title, name,
        )) },
        text = { Text(stringResource(
            if (paused) R.string.subject_scheduling_resume_detail else R.string.subject_scheduling_pause_detail,
        )) },
        confirmButton = {
            TextButton(enabled = !updating, onClick = { confirm = false; onChange(!paused) }) {
                Text(stringResource(action))
            }
        },
        dismissButton = {
            TextButton(onClick = { confirm = false }) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}
