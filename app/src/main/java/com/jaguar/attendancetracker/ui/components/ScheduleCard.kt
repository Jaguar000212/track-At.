package com.jaguar.attendancetracker.ui.components

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.jaguar.attendancetracker.R
import androidx.compose.ui.unit.dp
import com.jaguar.attendancetracker.backend.entities.SessionRecord
import com.jaguar.attendancetracker.backend.entities.Subject
import com.jaguar.attendancetracker.backend.enums.SubjectColor
import com.jaguar.attendancetracker.ui.theme.AppTypography

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleCard(
    sessionRecord: SessionRecord,
    subject: Subject,
    onDelete: (sessionRecord: SessionRecord) -> Unit,
    modifier: Modifier = Modifier,
    reordering: Boolean = false,
    semester: String? = null,
) {
    val haptic = LocalHapticFeedback.current
    var showDeleteAlert by remember { mutableStateOf(false) }
    val isDark = isSystemInDarkTheme()

    val dragTooltipState = rememberTooltipState()
    LaunchedEffect(dragTooltipState.isVisible) {
        if (dragTooltipState.isVisible) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    val deleteTooltipState = rememberTooltipState()
    LaunchedEffect(deleteTooltipState.isVisible) {
        if (deleteTooltipState.isVisible) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = Color(SubjectColor.GRAY.color(isDark)),
        ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround,
            modifier = Modifier
                .padding(8.dp)
                .fillMaxWidth()
        ) {
            if (reordering) TooltipBox(
                positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                tooltip = {
                    PlainTooltip { Text(stringResource(R.string.timetable_reorder_help)) }
                },
                state = dragTooltipState
            ) {
                Icon(
                    Icons.Outlined.Menu, "", tint = Color.Gray
                )
            }
            Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                Text(subject.name, style = AppTypography.titleLarge,
                    color = MaterialTheme.colorScheme.primary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                semester?.let { Text(it, style = AppTypography.labelMedium) }
            }
            if (!reordering) TooltipBox(
                positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                tooltip = { PlainTooltip { Text(stringResource(R.string.timetable_remove_slot)) } },
                state = deleteTooltipState,
            ) {
                IconButton(
                    onClick = { showDeleteAlert = true; haptic.performHapticFeedback(HapticFeedbackType.Confirm) },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(Icons.Outlined.Delete, stringResource(R.string.timetable_remove_slot_named, subject.name),
                        tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (showDeleteAlert && !reordering) AlertDialog(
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
            TextButton({ showDeleteAlert = false; onDelete(sessionRecord) }) {
                Text(
                    stringResource(R.string.timetable_remove_slot),
                    style = AppTypography.labelMedium,
                )
            }
        },
        title = {
            Text(
                stringResource(R.string.timetable_remove_slot_named, subject.name),
                style = AppTypography.titleMedium,
            )
        },
        text = {
            Text(
                stringResource(R.string.timetable_remove_slot_detail),
                style = AppTypography.bodyMedium,
            )
        })
}
