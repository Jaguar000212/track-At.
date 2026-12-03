package com.jaguar.attendancetracker.ui.timetableImport

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaguar.attendancetracker.R
import com.jaguar.attendancetracker.ui.components.PlannerEditorGuide
import com.jaguar.attendancetracker.ui.components.fromPickerDateMillis
import com.jaguar.attendancetracker.ui.components.toPickerDateMillis
import androidx.compose.runtime.rememberCoroutineScope
import android.content.ClipData
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimetableStarterScreen(
    onCreateTerm: () -> Unit,
    viewModel: TimetableStarterViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    val availableTerms by viewModel.terms.collectAsStateWithLifecycle(initialValue = null)
    val terms = availableTerms.orEmpty()
    val firstSemester = availableTerms?.isEmpty() == true
    val defaultTerm = stringResource(R.string.quick_setup_term_default)
    var firstTermName by rememberSaveable { mutableStateOf(defaultTerm) }
    var chosenId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = terms.firstOrNull { it.id.toString() == chosenId } ?: terms.singleOrNull()
    var showCourses by rememberSaveable { mutableStateOf(false) }
    var editingCourse by rememberSaveable { mutableStateOf<String?>(null) }
    var editingSlot by rememberSaveable { mutableStateOf<Int?>(null) }
    var termMenu by remember { mutableStateOf(false) }
    var datePicker by rememberSaveable { mutableStateOf(false) }
    var dateText by rememberSaveable(chosenId) { mutableStateOf<String?>(null) }
    val today = LocalDate.now()
    val date = dateText?.let(LocalDate::parse)
        ?: selected?.let { maxOf(today, it.startDate).let { first -> minOf(first, it.endDate ?: first) } }
        ?: today
    val dateFormat = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    val doc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::read)
    }
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val prompt = stringResource(R.string.starter_copyable_prompt)
    val title = stringResource(R.string.starter_title)
    val draft = state.draft
    val draftIssue = remember(draft) { draft?.issue() }
    val review = state.review
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 640.dp).fillMaxWidth(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(title, style = MaterialTheme.typography.headlineMedium)
                PlannerEditorGuide(stringResource(R.string.starter_guide_title), stringResource(R.string.starter_guide))
            }
            item {
                OutlinedButton(enabled = !state.busy, onClick = {
                    scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(title, prompt))) }
                }) { Text(stringResource(R.string.starter_copy)) }
                Button(enabled = !state.busy, onClick = {
                    try {
                        doc.launch(arrayOf("application/json", "application/octet-stream", "text/plain"))
                    } catch (_: android.content.ActivityNotFoundException) {
                        viewModel.pickerUnavailable()
                    }
                }) { Text(stringResource(R.string.starter_choose)) }
            }
            if (state.busy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            state.message?.let { item { Text(stringResource(it)) } }
            if (draft != null) {
                item {
                    if (availableTerms == null) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    } else if (firstSemester) {
                        Text(stringResource(R.string.starter_first_semester))
                        OutlinedTextField(
                            value = firstTermName, onValueChange = {
                                firstTermName = it.take(100)
                                viewModel.clearReview()
                            }, enabled = !state.busy, singleLine = true,
                            label = { Text(stringResource(R.string.quick_setup_term)) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedButton(enabled = !state.busy, onClick = { datePicker = true }) {
                            Text(stringResource(R.string.starter_start, date.format(dateFormat)))
                        }
                        TextButton(enabled = !state.busy, onClick = onCreateTerm) {
                            Text(stringResource(R.string.today_open_dashboard))
                        }
                    } else {
                        Box {
                            OutlinedButton(enabled = !state.busy, onClick = { termMenu = true }) {
                                Text(selected?.let { stringResource(R.string.starter_term_label, it.name, it.startDate.format(dateFormat)) }
                                    ?: stringResource(R.string.starter_choose_term))
                            }
                            DropdownMenu(expanded = termMenu, onDismissRequest = { termMenu = false }) {
                                terms.forEach { term ->
                                    DropdownMenuItem(text = {
                                        Text(stringResource(R.string.starter_term_label, term.name, term.startDate.format(dateFormat)))
                                    }, onClick = {
                                        chosenId = term.id.toString()
                                        dateText = null
                                        termMenu = false
                                        viewModel.clearReview()
                                    })
                                }
                            }
                        }
                        OutlinedButton(enabled = !state.busy, onClick = { datePicker = true }) {
                            Text(stringResource(R.string.starter_start, date.format(dateFormat)))
                        }
                    }
                }
                if (draft.unresolved.isNotEmpty()) {
                    item { Text(stringResource(R.string.starter_unresolved), style = MaterialTheme.typography.titleLarge) }
                    items(draft.unresolved) { Text(it) }
                }
                if (review == null) {
                    val names = draft.courses.associate { it.key to it.name }
                    item {
                        Text(stringResource(R.string.starter_courses, draft.courses.size))
                        TextButton(enabled = !state.busy, onClick = { showCourses = !showCourses }) {
                            Text(stringResource(if (showCourses) R.string.starter_hide_names else R.string.starter_edit_names))
                        }
                    }
                    if (showCourses) items(draft.courses, key = { "course-${it.key}" }) { course ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(course.name, Modifier.weight(1f))
                            IconButton(enabled = !state.busy, onClick = { editingCourse = course.key }) {
                                Icon(Icons.Outlined.Create, stringResource(R.string.starter_rename_course, course.name))
                            }
                        }
                    }
                    items(draft.rows, key = { "draft-${it.id}" }) { row ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val slot = row.slot
                            val label = stringResource(R.string.starter_slot_label,
                                dayName(slot.weekday), slot.order, names.getValue(slot.courseKey))
                            Row(Modifier.weight(1f).heightIn(min = 48.dp).toggleable(
                                value = row.included, enabled = !state.busy, role = Role.Checkbox,
                                onValueChange = { viewModel.includeSlot(row.id, it) },
                            ), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = row.included, onCheckedChange = null)
                                Text(label)
                            }
                            IconButton(enabled = !state.busy, onClick = { editingSlot = row.id }) {
                                Icon(Icons.Outlined.Create, stringResource(R.string.starter_edit_slot_named, label))
                            }
                        }
                    }
                    item {
                        if (draftIssue != null) {
                            Text(stringResource(draftIssue.label()), color = MaterialTheme.colorScheme.error)
                        }
                        Button(
                            enabled = !state.busy && draftIssue == null &&
                                (selected != null || (firstSemester && firstTermName.isNotBlank())),
                            onClick = { viewModel.preview(selected?.id, date, newTermName = firstTermName) },
                        ) { Text(stringResource(R.string.starter_review)) }
                    }
                } else {
                    item {
                        Text(stringResource(R.string.starter_review), style = MaterialTheme.typography.titleLarge)
                        Text(stringResource(
                            if (review.createsTerm) R.string.starter_create_named_semester else R.string.starter_target_semester,
                            review.term.name, review.start.format(dateFormat),
                        ))
                    }
                    items(review.courses, key = { it.course.key }) { row ->
                        Text(stringResource(R.string.starter_review_row, row.course.name, stringResource(when (row.action) {
                            StarterCourseAction.ADD -> R.string.starter_add
                            StarterCourseAction.REUSE -> R.string.starter_reuse
                            StarterCourseAction.SKIP_AMBIGUOUS -> R.string.starter_ambiguous
                        })))
                    }
                    items(review.slots, key = { "review-${it.slot.weekday}-${it.slot.order}" }) { row ->
                        val label = stringResource(R.string.starter_review_slot, dayName(row.slot.weekday), row.name)
                        Text(stringResource(R.string.starter_review_row, label, stringResource(when (row.action) {
                            StarterSlotAction.ADD -> if (row.appendsAfterExisting) R.string.starter_append else R.string.starter_add
                            StarterSlotAction.ALREADY_EXISTS -> R.string.starter_reuse
                            StarterSlotAction.SKIP_AMBIGUOUS -> R.string.starter_ambiguous
                            StarterSlotAction.SKIP_PAUSED -> R.string.starter_paused
                        })))
                    }
                    item {
                        TextButton(enabled = !state.busy, onClick = viewModel::clearReview) {
                            Text(stringResource(R.string.starter_edit_draft))
                        }
                        Button(enabled = !state.busy && review.hasChanges,
                            modifier = Modifier.heightIn(min = 48.dp), onClick = viewModel::apply) {
                            Text(stringResource(R.string.starter_apply))
                        }
                        if (!review.hasChanges) Text(stringResource(R.string.starter_nothing))
                    }
                }
            }
        }
    }
    if (draft != null && review == null) {
        draft.courses.firstOrNull { it.key == editingCourse }?.let { course ->
            StarterCourseEditor(course, onDismiss = { editingCourse = null }) { name ->
                viewModel.renameCourse(course.key, name)
                editingCourse = null
            }
        }
        draft.rows.firstOrNull { it.id == editingSlot }?.let { row ->
            StarterSlotEditor(row, draft.courses, onDismiss = { editingSlot = null }) { slot ->
                viewModel.editSlot(row.id, slot)
                editingSlot = null
            }
        }
    }
    if (datePicker) {
        val picker = rememberDatePickerState(initialSelectedDateMillis = date.toPickerDateMillis())
        DatePickerDialog(onDismissRequest = { datePicker = false }, confirmButton = {
            TextButton(onClick = {
                dateText = picker.selectedDateMillis?.fromPickerDateMillis()?.toString()
                datePicker = false
                viewModel.clearReview()
            }) { Text(stringResource(android.R.string.ok)) }
        }, dismissButton = {
            TextButton(onClick = { datePicker = false }) { Text(stringResource(android.R.string.cancel)) }
        }) { DatePicker(picker) }
    }
}

internal fun dayName(day: Int): String = DayOfWeek.of(day).getDisplayName(TextStyle.FULL, Locale.getDefault())


private fun StarterDraftIssue.label(): Int = when (this) {
    StarterDraftIssue.INVALID_NAME -> R.string.starter_invalid_name
    StarterDraftIssue.DUPLICATE_NAME -> R.string.starter_duplicate_name
    StarterDraftIssue.INVALID_SLOT -> R.string.starter_invalid_slot
    StarterDraftIssue.DUPLICATE_SLOT -> R.string.starter_duplicate_slot
}
