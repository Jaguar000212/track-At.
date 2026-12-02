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
        val courses by viewModel.choices.collectAsStateWithLifecycle()
        QuickClassDialog(
            id = id,
            courses = courses,
            result = result,
            onSave = viewModel::save,
            onClose = { editorId = null; viewModel.clearResult() },
            onAddSubject = onAddSubject,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickClassDialog(
    id: String,
    courses: List<QuickCourse>?,
    result: QuickSaveState,
    onSave: (AttendanceRecord) -> Unit,
    onClose: () -> Unit,
    onAddSubject: () -> Unit,
) {
    var dateValue by rememberSaveable(id) { mutableStateOf(LocalDate.now().toString()) }
    val date = LocalDate.parse(dateValue)
    var subjectId by rememberSaveable(id) { mutableStateOf<String?>(null) }
    var markIndex by rememberSaveable(id) { mutableStateOf(0) }
    var showDatePicker by rememberSaveable(id) { mutableStateOf(false) }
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
                    courses.isEmpty() -> Text(stringResource(R.string.extra_no_eligible_subjects))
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
                TextButton(onClick = onAddSubject) { Text(stringResource(R.string.today_add_subject)) }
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
