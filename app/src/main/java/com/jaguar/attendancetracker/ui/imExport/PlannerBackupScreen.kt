package com.jaguar.attendancetracker.ui.imExport

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaguar.attendancetracker.R
import java.time.LocalDate

@Composable
internal fun PlannerBackupScreen(viewModel: PlannerBackupViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        viewModel.pickerResult(PlannerPicker.OPEN, it)
    }
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
        viewModel.pickerResult(PlannerPicker.CREATE, it)
    }
    DisposableEffect(viewModel) {
        onDispose { viewModel.discardPreview() }
    }

    fun choose(kind: PlannerPicker, launch: () -> Unit) {
        if (!viewModel.beginPicker(kind)) return
        try {
            launch()
        } catch (_: ActivityNotFoundException) {
            viewModel.pickerFailed(kind)
        } catch (_: SecurityException) {
            viewModel.pickerFailed(kind)
        }
    }

    PlannerBackupContent(
        state = state,
        save = {
            choose(PlannerPicker.CREATE) { create.launch("track-at-planner-${LocalDate.now()}.json") }
        },
        open = { choose(PlannerPicker.OPEN) { open.launch(arrayOf("*/*")) } },
        discard = viewModel::dismissReview,
        apply = viewModel::apply,
    )
}

@Composable
internal fun PlannerBackupContent(
    state: PlannerBackupState,
    save: () -> Unit,
    open: () -> Unit,
    discard: () -> Unit,
    apply: () -> Unit,
) {
    val ready = state.acceptsPicker()
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.planner_backup_title),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
            if (state is PlannerBackupState.Receipt) RestoreReceipt(state)
            Text(stringResource(R.string.planner_backup_scope))
            Text(stringResource(R.string.planner_backup_not_transfer))
            Text(stringResource(R.string.planner_backup_privacy))
            Text(stringResource(R.string.planner_backup_v3_compatibility))
            Button(onClick = save, enabled = ready, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.planner_backup_save))
            }
            OutlinedButton(onClick = open, enabled = ready, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.planner_backup_open))
            }
            if (state is PlannerBackupState.Busy) {
                CircularProgressIndicator()
                Text(
                    stringResource(state.message),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            if (state is PlannerBackupState.Notice) {
                Text(
                    stringResource(state.message),
                    color = if (state.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
    }

    if (state is PlannerBackupState.Review) {
        val canApply = state.canApply
        AlertDialog(
            onDismissRequest = discard,
            title = { Text(stringResource(R.string.planner_backup_preview)) },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(stringResource(R.string.planner_backup_keep_local))
                    for (counts in state.counts) {
                        Text(stringResource(
                            R.string.planner_backup_row,
                            stringResource(counts.label),
                            counts.insert, counts.identical, counts.conflict, counts.blocked,
                        ))
                    }
                    if (!state.includesExams) Text(stringResource(R.string.planner_backup_no_exam_section))
                    if (!state.includesBoardDetails) Text(stringResource(R.string.planner_backup_no_board_details))
                    if (state.counts.any { it.blocked > 0 }) {
                        Text(stringResource(R.string.planner_backup_block_explanation))
                        RestoreBlockReasons(state.blockedReasons)
                    }
                    if (!canApply) Text(stringResource(R.string.planner_backup_no_changes))
                }
            },
            confirmButton = {
                if (canApply) {
                    TextButton(onClick = apply) {
                        Text(stringResource(R.string.planner_backup_apply))
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = discard) {
                    Text(stringResource(
                        if (canApply) R.string.planner_backup_cancel else R.string.planner_backup_close,
                    ))
                }
            },
        )
    }
}


@Composable
private fun RestoreReceipt(state: PlannerBackupState.Receipt) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.large) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                stringResource(if (state.applied) R.string.planner_receipt_complete else R.string.planner_receipt_unchanged),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite },
            )
            Text(stringResource(
                R.string.planner_receipt_totals,
                state.counts.sumOf { it.insert },
                state.counts.sumOf { it.identical },
                state.counts.sumOf { it.conflict },
                state.counts.sumOf { it.blocked },
            ))
            state.counts.filter { it.insert > 0 }.forEach {
                Text(stringResource(R.string.planner_receipt_category, stringResource(it.label), it.insert))
            }
            if (state.subjectsRecounted > 0) {
                Text(stringResource(R.string.planner_receipt_recount, state.subjectsRecounted))
            }
            RestoreBlockReasons(state.blockedReasons)
        }
    }
}

@Composable
private fun RestoreBlockReasons(reasons: Map<PlannerMergeBlockReason, Int>) {
    val byLabel = reasons.entries.groupingBy { (reason, _) ->
        when (reason) {
            PlannerMergeBlockReason.BOARD_PARENT_CONFLICT -> R.string.planner_block_board
            PlannerMergeBlockReason.SEMESTER_CONFLICT -> R.string.planner_block_semester
            PlannerMergeBlockReason.SUBJECT_CONFLICT, PlannerMergeBlockReason.SUBJECT_BLOCKED -> R.string.planner_block_subject
            PlannerMergeBlockReason.SESSION_CONFLICT, PlannerMergeBlockReason.SESSION_BLOCKED -> R.string.planner_block_timetable
            PlannerMergeBlockReason.SESSION_SUBJECT_MISMATCH, PlannerMergeBlockReason.WOULD_MISLINK_LOCAL_ATTENDANCE ->
                R.string.planner_block_link
            PlannerMergeBlockReason.MOVED_OCCURRENCE_CONFLICT -> R.string.class_move_restore_conflict
            PlannerMergeBlockReason.INCONSISTENT_LOCAL_TOTALS -> R.string.planner_block_local_totals
            PlannerMergeBlockReason.INCONSISTENT_INCOMING_TOTALS -> R.string.planner_block_file_totals
        }
    }.fold(0) { total, item -> total + item.value }
    byLabel.forEach { (label, count) ->
        Text(stringResource(R.string.planner_receipt_reason, stringResource(label), count))
    }
}
