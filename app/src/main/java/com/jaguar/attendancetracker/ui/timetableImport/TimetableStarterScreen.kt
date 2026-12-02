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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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

private fun StarterSlot.selectionKey() = weekday * 100 + order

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
    var excluded by rememberSaveable(state.file) { mutableStateOf(arrayListOf<Int>()) }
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
    val file = state.file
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
            if (file != null) {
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
                if (file.unresolved.isNotEmpty()) {
                    item { Text(stringResource(R.string.starter_unresolved), style = MaterialTheme.typography.titleLarge) }
                    items(file.unresolved) { Text(it) }
                }
                if (review == null) {
                    val names = file.courses.associate { it.key to it.name }
                    item { Text(stringResource(R.string.starter_courses, file.courses.size)) }
                    items(file.slots, key = { it.selectionKey() }) { slot ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val label = stringResource(R.string.starter_slot_label, dayName(slot.weekday), slot.order, names.getValue(slot.courseKey))
                            Checkbox(
                                checked = slot.selectionKey() !in excluded,
                                onCheckedChange = if (state.busy) null else { checked ->
                                    excluded = ArrayList(excluded.filterNot { it == slot.selectionKey() }).apply {
                                        if (!checked) add(slot.selectionKey())
                                    }
                                },
                            )
                            Text(label)
                        }
                    }
                    item {
                        Button(enabled = !state.busy && (selected != null || (firstSemester && firstTermName.isNotBlank())),
                            onClick = {
                                viewModel.preview(
                                    selected?.id, date, file.slots.filter { it.selectionKey() !in excluded },
                                    newTermName = firstTermName,
                                )
                            }) { Text(stringResource(R.string.starter_review)) }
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
                    items(review.slots, key = { it.slot.selectionKey() }) { row ->
                        val label = stringResource(R.string.starter_slot_label, dayName(row.slot.weekday), row.slot.order, row.name)
                        Text(stringResource(R.string.starter_review_row, label, stringResource(when (row.action) {
                            StarterSlotAction.ADD -> R.string.starter_add
                            StarterSlotAction.ALREADY_EXISTS -> R.string.starter_reuse
                            StarterSlotAction.SKIP_AMBIGUOUS -> R.string.starter_ambiguous
                            StarterSlotAction.SKIP_PAUSED -> R.string.starter_paused
                        })))
                    }
                    item {
                        TextButton(enabled = !state.busy, onClick = viewModel::clearReview) {
                            Text(stringResource(R.string.starter_edit_selection))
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

private fun dayName(day: Int): String = DayOfWeek.of(day).getDisplayName(TextStyle.FULL, Locale.getDefault())
