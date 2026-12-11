package com.jaguar.attendancetracker.ui.dayView

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaguar.attendancetracker.R
import com.jaguar.attendancetracker.backend.entities.AttendanceRecord
import com.jaguar.attendancetracker.backend.entities.AttendanceWithSubject
import com.jaguar.attendancetracker.backend.entities.Subject
import com.jaguar.attendancetracker.backend.enums.AttendanceStatus
import com.jaguar.attendancetracker.backend.enums.ClassType
import com.jaguar.attendancetracker.backend.repositories.bulkAttendanceTargets
import com.jaguar.attendancetracker.ui.components.LocalSemesterScope
import com.jaguar.attendancetracker.ui.components.PlannerAddButton
import com.jaguar.attendancetracker.ui.components.PlannerMoreActions
import com.jaguar.attendancetracker.ui.components.SessionCard
import com.jaguar.attendancetracker.ui.components.attendanceStatusLabel
import com.jaguar.attendancetracker.ui.components.fromPickerDateMillis
import com.jaguar.attendancetracker.ui.components.semesterCaptionLabel
import com.jaguar.attendancetracker.ui.components.toPickerDateMillis
import com.jaguar.attendancetracker.ui.theme.AppTypography
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DayView(
    viewModel: DayViewModel = hiltViewModel(),
    openManualEntry: Boolean = false,
    onManualEntryHandled: () -> Unit = {},
    onAddSubject: (() -> Unit)? = null,
) {
    val semesterId = LocalSemesterScope.current
    val haptic = LocalHapticFeedback.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val captions by viewModel.semesterCaptions.collectAsStateWithLifecycle(initialValue = emptyMap())
    val messages = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    var feedbackJob by remember { mutableStateOf<Job?>(null) }
    var writing by remember { mutableStateOf(false) }

    fun mark(record: AttendanceRecord, name: String, status: AttendanceStatus) {
        if (writing) return
        writing = true
        feedbackJob?.cancel()
        feedbackJob = scope.launch {
            val saved = try { viewModel.markReviewed(record, status) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { false }
            finally { writing = false }

            if (!saved) {
                messages.showSnackbar(resources.getString(R.string.handset_attendance_stale))
                return@launch
            }
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            val undoable = status != AttendanceStatus.CANCELLED
            if (messages.showSnackbar(
                message = if (status == AttendanceStatus.CANCELLED && record.classType == ClassType.EXTRA)
                    resources.getString(R.string.handset_extra_removed, name)
                else resources.getString(R.string.handset_attendance_saved, name, resources.getString(attendanceStatusLabel(status))),
                actionLabel = if (undoable) resources.getString(R.string.quick_class_undo) else null,
                withDismissAction = undoable,
                duration = if (undoable) SnackbarDuration.Long else SnackbarDuration.Short,
            ) == SnackbarResult.ActionPerformed) {
                val restored = try { viewModel.undoReviewedMark(record, status) }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { false }
                messages.showSnackbar(resources.getString(if (restored) R.string.handset_mark_undone else R.string.quick_class_undo_failed))
            }
        }
    }
    val loadedSubjects: List<Subject>? by viewModel.subjects.collectAsStateWithLifecycle(initialValue = null)
    val subjects = loadedSubjects.orEmpty()
    val extraRejected by viewModel.extraRejected.collectAsStateWithLifecycle()
    if (extraRejected) {
        AlertDialog(
            onDismissRequest = viewModel::dismissExtraRejected,
            title = { Text(stringResource(R.string.extra_unavailable_title)) },
            text = { Text(stringResource(R.string.extra_unavailable_message)) },
            confirmButton = {
                TextButton(onClick = viewModel::dismissExtraRejected) { Text(stringResource(android.R.string.ok)) }
            },
        )
    }
    val listState = rememberLazyListState()
    val currentDate = remember(uiState) {
        uiState.date
    }
    val bulkInProgress by viewModel.bulkInProgress.collectAsStateWithLifecycle()
    val bulkResult by viewModel.bulkResult.collectAsStateWithLifecycle()
    var bulkDraft by remember { mutableStateOf<BulkDraft?>(null) }
    LaunchedEffect(semesterId) { if (semesterId != null) bulkDraft = null }
    bulkDraft?.takeIf { semesterId == null }?.let { draft ->
        BulkAttendanceDialog(
            draft = draft,
            onDismiss = { bulkDraft = null },
            onConfirm = { replace, expected ->
                bulkDraft = null
                viewModel.applyBulkMark(draft.date, draft.target, replace, expected)
            },
        )
    }
    bulkResult?.let { result ->
        AlertDialog(
            onDismissRequest = viewModel::dismissBulkResult,
            title = { Text(stringResource(R.string.bulk_result_title)) },
            text = {
                Text(when (result) {
                    is BulkResult.Applied -> pluralStringResource(R.plurals.bulk_updated, result.count, result.count)
                    BulkResult.Unavailable -> stringResource(R.string.bulk_stale)
                    BulkResult.Failed -> stringResource(R.string.bulk_failed)
                })
            },
            confirmButton = {
                TextButton(onClick = viewModel::dismissBulkResult) { Text(stringResource(android.R.string.ok)) }
            },
        )
    }
    val moving by viewModel.moving.collectAsStateWithLifecycle()
    val moveResult by viewModel.moveResult.collectAsStateWithLifecycle()
    var moveSource by remember { mutableStateOf<AttendanceWithSubject?>(null) }
    LaunchedEffect(currentDate) { moveSource = null }
    moveSource?.let { source ->
        val today = LocalDate.now()
        val picker = rememberDatePickerState(initialSelectedDateMillis =
            maxOf(source.record.date.plusDays(1), today).toPickerDateMillis())
        val destination = picker.selectedDateMillis?.fromPickerDateMillis()
        DatePickerDialog(
            onDismissRequest = { moveSource = null },
            confirmButton = {
                TextButton(
                    enabled = destination != null && destination >= today && destination != source.record.date && !moving,
                    onClick = { moveSource = null; destination?.let { viewModel.moveClass(source.record, it) } },
                ) { Text(stringResource(R.string.class_move_action)) }
            },
            dismissButton = { TextButton(onClick = { moveSource = null }) { Text(stringResource(android.R.string.cancel)) } },
        ) {
            DatePicker(state = picker, title = {
                Text(stringResource(R.string.class_move_title, source.subject.name), Modifier.padding(16.dp))
            }, headline = {
                Text(stringResource(R.string.class_move_explanation), Modifier.padding(16.dp))
            })
        }
    }
    moveResult?.let { success ->
        AlertDialog(
            onDismissRequest = viewModel::dismissMoveResult,
            title = { Text(stringResource(if (success) R.string.class_move_saved else R.string.class_move_failed)) },
            text = { Text(stringResource(if (success) R.string.class_move_saved_detail else R.string.class_move_failed_detail)) },
            confirmButton = { TextButton(onClick = viewModel::dismissMoveResult) { Text(stringResource(android.R.string.ok)) } },
        )
    }

    var showAddClassDialog by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(openManualEntry, uiState is DayState.Success) {
        if (openManualEntry && uiState is DayState.Success) {
            showAddClassDialog = true
            onManualEntryHandled()
        }
    }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    Column {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
        ) {
            IconButton(
                onClick = {
                    viewModel.loadDate(currentDate.minusDays(1))
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                },
            ) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, stringResource(R.string.attendance_previous_day))
            }

            AnimatedContent(
                targetState = currentDate,
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center,
                transitionSpec = {
                    if (targetState.isAfter(initialState)) {
                        slideInHorizontally { width -> width } + fadeIn() togetherWith slideOutHorizontally { width -> -width } + fadeOut()
                    } else {
                        slideInHorizontally { width -> -width } + fadeIn() togetherWith slideOutHorizontally { width -> width } + fadeOut()
                    }.using(SizeTransform(clip = false))
                }, label = "DateAnimation"
            ) { targetDate ->
                Column(
                    verticalArrangement = Arrangement.SpaceAround,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(8.dp)
                ) {
                    TextButton(onClick = { showDatePicker = true }) {
                        Text(
                            targetDate.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)),
                            style = AppTypography.titleLarge,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Text(
                        targetDate.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()),
                        style = AppTypography.titleSmall,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            IconButton(
                onClick = {
                    viewModel.loadDate(currentDate.plusDays(1))
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                }) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, stringResource(R.string.attendance_next_day))
            }
        }

        if (uiState is DayState.Success) {
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                PlannerAddButton(R.string.day_view_add_extra) { showAddClassDialog = true }
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            when (uiState) {
                is DayState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))

                is DayState.Error -> Text(
                    stringResource(R.string.day_view_load_failed),
                    style = AppTypography.bodyMedium,
                    modifier = Modifier.align(Alignment.Center).padding(16.dp),
                )

                is DayState.Success -> {
                    val dayRecords = (uiState as DayState.Success).dayRecords
                    val visibleRecords = dayRecords.filter { semesterId == null || it.subject.semesterId == semesterId }
                    if (visibleRecords.isEmpty()) Text(
                        stringResource(if (semesterId == null) R.string.attendance_empty_day else R.string.semester_scope_empty_classes),
                        style = AppTypography.bodyMedium,
                        modifier = Modifier.align(Alignment.Center)
                    )
                    else {
                        LazyColumn(
                            state = listState,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (semesterId == null) item {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    val label = stringResource(R.string.handset_bulk_scope)
                                    Text(label, style = MaterialTheme.typography.labelLarge)
                                    PlannerMoreActions(label) { dismiss ->
                                        AttendanceStatus.entries.forEach { target ->
                                            DropdownMenuItem(
                                                text = { Text(bulkActionLabel(target)) },
                                                enabled = !bulkInProgress && !writing && bulkAttendanceTargets(
                                                    dayRecords.map { it.record }, target, replaceExisting = true,
                                                ).isNotEmpty(),
                                                onClick = {
                                                    dismiss()
                                                    bulkDraft = BulkDraft(currentDate, target, dayRecords.map { it.record })
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                            if (semesterId != null) item {
                                Text(stringResource(R.string.semester_scope_bulk_help), Modifier.padding(horizontal = 16.dp))
                            }
                            items(visibleRecords, key = { it.record.id }) {
                                SessionCard(
                                    modifier = Modifier.animateItem(),
                                    record = it.record,
                                    subject = it.subject,
                                    semester = semesterCaptionLabel(captions[it.subject.semesterId]),
                                    onMove = if (moving) null else ({ moveSource = it }),
                                    marking = writing || bulkInProgress || moving,
                                    onPresent = { mark(it.record, it.subject.name, AttendanceStatus.PRESENT) },
                                    onAbsent = { mark(it.record, it.subject.name, AttendanceStatus.ABSENT) },
                                    onCancel = { mark(it.record, it.subject.name, AttendanceStatus.CANCELLED) },
                                )
                            }
                            item { Spacer(modifier = Modifier.height(16.dp)) }
                        }
                    }

                    if (showAddClassDialog && loadedSubjects != null) {
                        if (subjects.isEmpty()) {
                            AlertDialog(onDismissRequest = { showAddClassDialog = false }, title = {
                                Text(
                                    stringResource(R.string.day_view_no_subjects),
                                    style = AppTypography.titleMedium,
                                )
                            }, text = {
                                Text(
                                    stringResource(R.string.extra_no_eligible_subjects),
                                    style = AppTypography.bodyMedium,
                                )
                            }, confirmButton = {
                                TextButton(onClick = {
                                    if (onAddSubject == null) showAddClassDialog = false else onAddSubject()
                                }) {
                                    Text(stringResource(if (onAddSubject == null) android.R.string.ok
                                        else R.string.today_add_subject))
                                }
                            }, dismissButton = {
                                TextButton(onClick = { showAddClassDialog = false }) {
                                    Text(stringResource(android.R.string.cancel))
                                }
                            })
                            return
                        } else {
                            var subjectSelectionMenu: Boolean by remember { mutableStateOf(false) }
                            var subjectId: UUID by remember { mutableStateOf(subjects[0].id) }

                            AlertDialog(
                                onDismissRequest = { showAddClassDialog = false },
                                dismissButton = {
                                    TextButton({ showAddClassDialog = false }) {
                                        Text(
                                            stringResource(android.R.string.cancel),
                                            style = AppTypography.labelMedium,
                                        )
                                    }
                                },
                                confirmButton = {
                                    TextButton(enabled = subjects.any { it.id == subjectId }, onClick = {
                                        viewModel.addExtraClass(
                                            AttendanceRecord(
                                                subjectId = subjectId,
                                                date = currentDate,
                                                sessionId = null,
                                                status = null,
                                                classType = ClassType.EXTRA
                                            )
                                        )
                                        showAddClassDialog = false
                                    }) {
                                        Text(
                                            stringResource(R.string.day_view_add_extra),
                                            style = AppTypography.labelMedium,
                                        )
                                    }
                                },
                                modifier = Modifier,
                                title = {
                                    Text(
                                        stringResource(R.string.day_view_extra_title),
                                        style = AppTypography.titleMedium,
                                    )
                                },
                                text = {
                                    ExposedDropdownMenuBox(
                                        expanded = subjectSelectionMenu,
                                        onExpandedChange = { subjectSelectionMenu = it },
                                    ) {
                                        TextField(
                                            subjects.firstOrNull { it.id == subjectId }?.name
                                                ?: stringResource(R.string.day_view_choose_subject),
                                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable),
                                            onValueChange = { },
                                            readOnly = true,
                                            label = {
                                                Text(
                                                    stringResource(R.string.day_view_subject),
                                                    style = AppTypography.titleSmall,
                                                )
                                            },
                                            trailingIcon = {
                                                ExposedDropdownMenuDefaults.TrailingIcon(
                                                    expanded = subjectSelectionMenu
                                                )
                                            },
                                            colors = ExposedDropdownMenuDefaults.textFieldColors()

                                        )
                                        ExposedDropdownMenu(
                                            expanded = subjectSelectionMenu,
                                            onDismissRequest = { subjectSelectionMenu = false }) {
                                            subjects.forEach { subject ->
                                                DropdownMenuItem({
                                                    Text(
                                                        subject.name,
                                                        style = AppTypography.labelLarge,
                                                    )
                                                }, onClick = {
                                                    subjectId = subject.id
                                                    subjectSelectionMenu = false
                                                })
                                            }
                                        }
                                    }
                                })
                        }
                    }

                }
            }
            SnackbarHost(messages, Modifier.align(Alignment.BottomCenter))
            if (showDatePicker) {
                val datePickerState = rememberDatePickerState(
                    initialSelectedDateMillis = currentDate.toPickerDateMillis(),
                )
                DatePickerDialog(onDismissRequest = {
                    showDatePicker = false
                }, confirmButton = {
                    TextButton(
                        enabled = datePickerState.selectedDateMillis != null,
                        onClick = {
                            showDatePicker = false
                            viewModel.loadDate(
                                date = datePickerState.selectedDateMillis?.fromPickerDateMillis() ?: currentDate
                            )
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        }) {
                        Text(
                            stringResource(android.R.string.ok),
                            style = AppTypography.labelMedium,
                        )
                    }
                }, dismissButton = {
                    TextButton(onClick = { showDatePicker = false }) {
                        Text(
                            stringResource(android.R.string.cancel),
                            style = AppTypography.labelMedium,
                        )
                    }
                }) {
                    DatePicker(state = datePickerState)
                }
            }
        }
    }
}

private data class BulkDraft(
    val date: LocalDate,
    val target: AttendanceStatus,
    val records: List<AttendanceRecord>,
)

@Composable
private fun bulkActionLabel(target: AttendanceStatus): String = stringResource(when (target) {
    AttendanceStatus.PRESENT -> R.string.bulk_mark_present
    AttendanceStatus.ABSENT -> R.string.bulk_mark_absent
    AttendanceStatus.CANCELLED -> R.string.bulk_cancel_regular
})

@Composable
private fun BulkAttendanceDialog(
    draft: BulkDraft,
    onDismiss: () -> Unit,
    onConfirm: (Boolean, Set<AttendanceRecord>) -> Unit,
) {
    var replace by remember(draft) { mutableStateOf(false) }
    val selected = remember(draft, replace) { bulkAttendanceTargets(draft.records, draft.target, replace) }
    val canReplace = draft.target != AttendanceStatus.CANCELLED &&
        bulkAttendanceTargets(draft.records, draft.target, replaceExisting = true).any { it.status != null }
    val date = draft.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(bulkActionLabel(draft.target)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(pluralStringResource(R.plurals.bulk_review, selected.size, selected.size, date))
                Text(stringResource(when {
                    draft.target == AttendanceStatus.CANCELLED -> R.string.bulk_cancel_scope
                    replace -> R.string.bulk_replace_scope
                    else -> R.string.bulk_unmarked_scope
                }))
                if (canReplace) {
                    Row(
                        modifier = Modifier.fillMaxWidth().toggleable(
                            value = replace, role = Role.Checkbox, onValueChange = { replace = it },
                        ).padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = replace, onCheckedChange = null)
                        Text(stringResource(R.string.bulk_replace_option))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = selected.isNotEmpty(), onClick = { onConfirm(replace, selected) }) {
                Text(stringResource(R.string.bulk_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.bulk_go_back)) }
        },
    )
}
