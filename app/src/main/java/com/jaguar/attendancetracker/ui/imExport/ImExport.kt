package com.jaguar.attendancetracker.ui.imExport

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.jaguar.attendancetracker.R
import com.jaguar.attendancetracker.ui.theme.AppTypography
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
fun ImExport(
    openPlannerBackup: () -> Unit,
    viewModel: ImExportViewModel = hiltViewModel()
) {
    val haptic = LocalHapticFeedback.current
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()

    var isSubjectsChecked by rememberSaveable { mutableStateOf(true) }
    var isScheduleChecked by rememberSaveable { mutableStateOf(true) }
    var isAttendanceChecked by rememberSaveable { mutableStateOf(true) }
    // Capture the scope before the external picker opens, not when it returns.
    var exportScope by rememberSaveable { mutableStateOf<Int?>(null) }
    var importPicking by rememberSaveable { mutableStateOf(false) }
    val canInteract = !isLoading && exportScope == null && !importPicking

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val scope = exportScope
        exportScope = null
        if (uri != null && scope != null) {
            viewModel.exportData(uri, (scope and 1) != 0, (scope and 2) != 0, (scope and 4) != 0)
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val accepted = importPicking
        importPicking = false
        if (uri != null && accepted) viewModel.importData(uri)
    }

    Box(modifier = Modifier.fillMaxSize()) {

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 84.dp)
        ) {
            Text(stringResource(R.string.attendance_transfer_scope_heading), style = AppTypography.headlineMedium)
            Text(stringResource(R.string.attendance_transfer_scope_explanation), style = AppTypography.bodyMedium,
                modifier = Modifier.padding(vertical = 8.dp))
            OutlinedButton(
                onClick = openPlannerBackup,
                enabled = canInteract,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.planner_backup_title))
            }
            notice?.let { result ->
                Text(
                    stringResource(result.message),
                    color = if (result.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(text = stringResource(R.string.attendance_backup_export), style = AppTypography.headlineMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.attendance_backup_private),
                style = AppTypography.bodyMedium
            )
            Text(
                text = stringResource(R.string.attendance_backup_contents),
                style = AppTypography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp)
            )

            Text(
                stringResource(R.string.attendance_backup_select),
                style = AppTypography.titleMedium,
                modifier = Modifier.padding(vertical = 16.dp)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(enabled = canInteract, checked = isSubjectsChecked, onCheckedChange = {
                    isSubjectsChecked = it
                    if (!it) {
                        isScheduleChecked = false
                        isAttendanceChecked = false
                    }
                })
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.attendance_backup_subjects), style = AppTypography.bodyMedium)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(enabled = canInteract, checked = isScheduleChecked, onCheckedChange = {
                    isScheduleChecked = it
                    if (it) {
                        isSubjectsChecked = true
                    } else {
                        isAttendanceChecked = false
                    }
                })
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.attendance_backup_schedule), style = AppTypography.bodyMedium)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    enabled = canInteract, checked = isAttendanceChecked, onCheckedChange = {
                        isAttendanceChecked = it
                        if (it) {
                            isSubjectsChecked = true
                            isScheduleChecked = true
                        }
                    })
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.attendance_backup_marks), style = AppTypography.bodyMedium)
            }

            if (!isSubjectsChecked) {
                Text(stringResource(R.string.attendance_backup_select_required), style = AppTypography.bodySmall)
            }
            Button(
                enabled = canInteract && isSubjectsChecked,
                onClick = {
                    viewModel.clearNotice()
                    exportScope = 1 or (if (isScheduleChecked) 2 else 0) or (if (isAttendanceChecked) 4 else 0)
                    val timestamp =
                        LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm"))
                    try {
                        exportLauncher.launch("attendance_backup_$timestamp.json")
                    } catch (_: Exception) {
                        exportScope = null
                        viewModel.pickerFailed()
                    }
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                }, modifier = Modifier
                    .padding(16.dp)
                    .align(Alignment.End)
            ) {
                Icon(painterResource(R.drawable.export_data), contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(R.string.attendance_backup_export), style = AppTypography.labelMedium
                )
            }

        }

        Button(
            enabled = canInteract,
            onClick = {
                viewModel.clearNotice()
                importPicking = true
                try {
                    importLauncher.launch(arrayOf("application/json"))
                } catch (_: Exception) {
                    importPicking = false
                    viewModel.pickerFailed()
                }
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            }, modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp)
            ) {
                Icon(painterResource(R.drawable.import_data), contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(R.string.attendance_backup_import), style = AppTypography.labelMedium
                )
            }
        }
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(stringResource(R.string.attendance_backup_processing), style = AppTypography.titleMedium)
                }
            }
        }
    }
}
