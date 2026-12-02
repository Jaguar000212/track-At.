package com.jaguar.attendancetracker.ui.quickAttendance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaguar.attendancetracker.R
import com.jaguar.attendancetracker.backend.entities.AttendanceRecord
import com.jaguar.attendancetracker.backend.entities.Semester
import com.jaguar.attendancetracker.ui.components.PlannerEditorGuide
import com.jaguar.attendancetracker.backend.enums.AttendanceStatus
import com.jaguar.attendancetracker.backend.enums.ClassType
import com.jaguar.attendancetracker.ui.components.fromPickerDateMillis
import com.jaguar.attendancetracker.ui.components.toPickerDateMillis
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.UUID

@Composable
internal fun QuickAttendanceHost(
    onAddSubject: () -> Unit,
    onImportTimetable: () -> Unit,
    viewModel: QuickAttendanceViewModel = hiltViewModel(),
    content: @Composable (openEditor: () -> Unit) -> Unit,
) {
    var editorId by rememberSaveable { mutableStateOf<String?>(null) }
    val result by viewModel.state.collectAsStateWithLifecycle()
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val saved = stringResource(R.string.quick_class_saved)
    val undo = stringResource(R.string.quick_class_undo)
    val undoFailed = stringResource(R.string.quick_class_undo_failed)
    LaunchedEffect(result) {
        val success = result as? QuickSaveState.Saved ?: return@LaunchedEffect
        editorId = null
        viewModel.clearResult()
        scope.launch {
            if (snackbars.showSnackbar(saved, actionLabel = undo, withDismissAction = true) ==
                SnackbarResult.ActionPerformed && !viewModel.undo(success.record)
            ) snackbars.showSnackbar(undoFailed)
        }
    }
    Box(Modifier.fillMaxSize()) {
        content {
            if (editorId == null && result !is QuickSaveState.Saved) {
                viewModel.clearResult()
                editorId = UUID.randomUUID().toString()
            }
        }
        SnackbarHost(snackbars, Modifier.align(Alignment.BottomCenter))
    }
    editorId?.let { id ->
        val courses by viewModel.choices.collectAsStateWithLifecycle(initialValue = null)
        val terms by viewModel.termSnapshot.collectAsStateWithLifecycle()
        QuickClassDialog(
            id = id,
            courses = courses,
            result = result,
            terms = terms?.map { it.semester },
            onCreateCourse = viewModel::createFirstCourse,
            onSave = viewModel::save,
            onClose = { editorId = null; viewModel.clearResult() },
            onAddSubject = onAddSubject,
            onImportTimetable = onImportTimetable,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickClassDialog(
    id: String,
    courses: List<QuickCourse>?,
    result: QuickSaveState,
    terms: List<Semester>?,
    onCreateCourse: suspend (UUID?, String, String, LocalDate) -> Boolean,
    onSave: (AttendanceRecord) -> Unit,
    onClose: () -> Unit,
    onAddSubject: () -> Unit,
    onImportTimetable: () -> Unit,
) {
    var dateValue by rememberSaveable(id) { mutableStateOf(LocalDate.now().toString()) }
    val date = LocalDate.parse(dateValue)
    var subjectId by rememberSaveable(id) { mutableStateOf<String?>(null) }
    var markIndex by rememberSaveable(id) { mutableStateOf(0) }
    var showDatePicker by rememberSaveable(id) { mutableStateOf(false) }
    var settingUp by rememberSaveable(id) { mutableStateOf(false) }
    if (settingUp) {
        FirstCourseDialog(
            terms = terms,
            date = date,
            onSetup = onCreateCourse,
            onReturn = { settingUp = false },
            onOpenDashboard = onAddSubject,
        )
        return
    }
    val selected = if (subjectId == null) courses?.singleOrNull()
        else courses?.firstOrNull { it.id.toString() == subjectId }
    val saving = result == QuickSaveState.Saving || result is QuickSaveState.Saved
    val format = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    val marks = listOf(
        stringResource(R.string.quick_class_unmarked),
        stringResource(R.string.quick_class_present),
        stringResource(R.string.quick_class_absent),
    )
    AlertDialog(
        onDismissRequest = { if (!saving) onClose() },
        title = { Text(stringResource(R.string.quick_class_title)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(enabled = !saving, onClick = { showDatePicker = true }) {
                    Text(stringResource(R.string.quick_class_date, date.format(format)))
                }
                when {
                    courses == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    courses.isEmpty() -> {
                        Text(stringResource(R.string.extra_no_eligible_subjects))
                        TextButton(onClick = onImportTimetable) {
                            Text(stringResource(R.string.starter_title))
                        }
                    }
                    else -> {
                        val rows = courses.map { course ->
                            if (courses.count { it.name.equals(course.name, ignoreCase = true) } == 1) course.name
                            else if (courses.count {
                                it.name.equals(course.name, ignoreCase = true) && it.term == course.term
                            } > 1) stringResource(
                                R.string.quick_class_course_term_date, course.name, course.term,
                                course.termStart.format(format),
                            )
                            else stringResource(R.string.quick_class_course_term, course.name, course.term)
                        }
                        QuickPicker(
                            label = stringResource(R.string.day_view_subject),
                            values = rows,
                            selectedIndex = courses.indexOf(selected),
                            enabled = !saving,
                            onSelect = { subjectId = courses[it].id.toString() },
                        )
                        QuickPicker(
                            label = stringResource(R.string.quick_class_mark),
                            values = marks,
                            selectedIndex = markIndex,
                            enabled = !saving,
                            onSelect = { markIndex = it },
                        )
                    }
                }
                if (result == QuickSaveState.Failed) {
                    Text(
                        stringResource(R.string.quick_class_save_failed),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !saving, onClick = onClose) {
                Text(stringResource(android.R.string.cancel))
            }
        },
        confirmButton = {
            if (courses?.isEmpty() == true && !saving) {
                TextButton(onClick = { settingUp = true }) { Text(stringResource(R.string.today_add_subject)) }
            } else {
                TextButton(enabled = selected != null && !saving, onClick = {
                    selected?.let {
                        onSave(AttendanceRecord(
                            id = UUID.fromString(id),
                            subjectId = it.id,
                            sessionId = null,
                            date = date,
                            status = when (markIndex) {
                                1 -> AttendanceStatus.PRESENT
                                2 -> AttendanceStatus.ABSENT
                                else -> null
                            },
                            classType = ClassType.EXTRA,
                        ))
                    }
                }) { Text(stringResource(R.string.quick_class_save)) }
            }
        },
    )
    if (showDatePicker) {
        val picker = rememberDatePickerState(initialSelectedDateMillis = date.toPickerDateMillis())
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let { dateValue = it.fromPickerDateMillis().toString() }
                    showDatePicker = false
                }) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        ) { DatePicker(picker) }
    }
}

@Composable
private fun FirstCourseDialog(
    terms: List<Semester>?,
    date: LocalDate,
    onSetup: suspend (UUID?, String, String, LocalDate) -> Boolean,
    onReturn: () -> Unit,
    onOpenDashboard: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf("") }
    val defaultName = stringResource(R.string.quick_setup_term_default)
    var termName by rememberSaveable { mutableStateOf(defaultName) }
    var chosenId by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val eligible = terms.orEmpty().filter { it.startDate <= date && (it.endDate?.let { end -> date <= end } ?: true) }
    val selected = if (chosenId == null) eligible.singleOrNull()
        else eligible.firstOrNull { it.id.toString() == chosenId }
    val newTerm = terms?.isEmpty() == true
    val canSave = !busy && name.isNotBlank() && (selected != null || (newTerm && termName.isNotBlank()))
    val formatter = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    AlertDialog(
        onDismissRequest = { if (!busy) onReturn() },
        title = { Text(stringResource(R.string.quick_setup_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PlannerEditorGuide(stringResource(R.string.planner_editor_optional), stringResource(R.string.quick_setup_guide))
                if (newTerm) {
                    OutlinedTextField(value = termName, onValueChange = { termName = it.take(100) },
                        label = { Text(stringResource(R.string.quick_setup_term)) }, singleLine = true, enabled = !busy)
                } else if (eligible.isNotEmpty()) {
                    QuickPicker(stringResource(R.string.quick_setup_term), eligible.map {
                        stringResource(R.string.quick_class_course_term, it.name, it.startDate.format(formatter))
                    }, eligible.indexOf(selected), !busy, onSelect = { chosenId = eligible[it].id.toString() })
                } else if (terms != null) {
                    Text(stringResource(R.string.quick_setup_no_term_for_date))
                    TextButton(enabled = !busy, onClick = onOpenDashboard) {
                        Text(stringResource(R.string.today_open_dashboard))
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it.take(100) },
                    label = { Text(stringResource(R.string.day_view_subject)) }, singleLine = true, enabled = !busy)
                if (failed) Text(stringResource(R.string.quick_setup_failed), color = MaterialTheme.colorScheme.error)
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(enabled = canSave, onClick = {
                if (busy) return@TextButton
                busy = true
                scope.launch {
                    val saved = onSetup(selected?.id, termName, name, date)
                    busy = false
                    if (saved) onReturn() else failed = true
                }
            }) { Text(stringResource(R.string.quick_setup_save)) }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onReturn) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickPicker(
    label: String,
    values: List<String>,
    selectedIndex: Int,
    enabled: Boolean,
    onSelect: (Int) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded && enabled, { expanded = it && enabled }) {
        OutlinedTextField(
            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled),
            value = values.getOrNull(selectedIndex).orEmpty(),
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded && enabled) },
        )
        ExposedDropdownMenu(expanded && enabled, { expanded = false }) {
            values.forEachIndexed { index, value ->
                DropdownMenuItem(text = { Text(value) }, onClick = {
                    onSelect(index)
                    expanded = false
                })
            }
        }
    }
}
