package com.jaguar.attendancetracker.ui.timetableImport

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.jaguar.attendancetracker.R

@Composable
internal fun StarterCourseEditor(course: StarterCourse, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by rememberSaveable(course.key) { mutableStateOf(course.name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.starter_course_editor_title)) },
        text = {
            OutlinedTextField(
                value = name, onValueChange = { name = it.take(STARTER_MAX_NAME) },
                label = { Text(stringResource(R.string.starter_course_name)) },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(enabled = validStarterName(name), onClick = { onSave(name.trim()) }) {
                Text(stringResource(R.string.starter_save_draft))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@Composable
internal fun StarterSlotEditor(
    row: StarterDraftRow,
    courses: List<StarterCourse>,
    onDismiss: () -> Unit,
    onSave: (StarterSlot) -> Unit,
) {
    var key by rememberSaveable(row.id) { mutableStateOf(row.slot.courseKey) }
    var day by rememberSaveable(row.id) { mutableStateOf(row.slot.weekday) }
    var orderText by rememberSaveable(row.id) { mutableStateOf(row.slot.order.toString()) }
    val order = orderText.toIntOrNull()?.takeIf { it in 1..STARTER_MAX_ORDER }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.starter_edit_slot)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StarterOption(stringResource(R.string.starter_course_name), key, courses.map { it.key to it.name }) { key = it }
                StarterOption(stringResource(R.string.starter_weekday), day, (1..7).map { it to dayName(it) }) { day = it }
                OutlinedTextField(
                    value = orderText,
                    onValueChange = { orderText = it.filter { digit -> digit in '0'..'9' }.take(2) },
                    label = { Text(stringResource(R.string.starter_proposed_order)) },
                    supportingText = { Text(stringResource(R.string.starter_proposed_order_hint, STARTER_MAX_ORDER)) },
                    singleLine = true, isError = order == null, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = order != null, onClick = { order?.let { onSave(StarterSlot(key, day, it)) } }) {
                Text(stringResource(R.string.starter_save_draft))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@Composable
private fun <T> StarterOption(label: String, selected: T, options: List<Pair<T, String>>, onSelect: (T) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text(label)
        Box {
            OutlinedButton(onClick = { expanded = true }) {
                Text(options.first { it.first == selected }.second)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { (value, text) ->
                    DropdownMenuItem(text = { Text(text) }, onClick = {
                        onSelect(value)
                        expanded = false
                    })
                }
            }
        }
    }
}
