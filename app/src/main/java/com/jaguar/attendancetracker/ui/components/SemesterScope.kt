package com.jaguar.attendancetracker.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaguar.attendancetracker.R
import com.jaguar.attendancetracker.backend.entities.Semester
import com.jaguar.attendancetracker.backend.repositories.ScheduleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.catch
import javax.inject.Inject
import java.util.UUID

internal val LocalSemesterScope = staticCompositionLocalOf<UUID?> { null }

@HiltViewModel
internal class SemesterScopeViewModel @Inject constructor(schedule: ScheduleRepository) : ViewModel() {
    val terms = schedule.observeSemesters().catch { emit(emptyList()) }
}

@Composable
internal fun PlannerSemesterScope(showPicker: Boolean, modifier: Modifier, content: @Composable (Modifier) -> Unit) {
    val scope: SemesterScopeViewModel = hiltViewModel()
    val terms by scope.terms.collectAsStateWithLifecycle(initialValue = null)
    var selectedTerm by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedId = terms?.firstOrNull { it.id.toString() == selectedTerm }?.id
    LaunchedEffect(terms, selectedTerm) {
        if (terms != null && selectedTerm != null && selectedId == null) selectedTerm = null
    }
    CompositionLocalProvider(LocalSemesterScope provides selectedId) {
        Column(modifier) {
            if (showPicker && !terms.isNullOrEmpty()) {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    SemesterScopePicker(terms.orEmpty(), selectedId) { selectedTerm = it?.toString() }
                }
            }
            content(Modifier.weight(1f))
        }
    }
}

@Composable
private fun SemesterScopePicker(terms: List<Semester>, selected: UUID?, choose: (UUID?) -> Unit) {
    if (terms.isEmpty()) return
    val ordered = remember(terms) { terms.sortedWith(compareBy<Semester> { it.isArchived }
        .thenByDescending { it.startDate }.thenBy { it.name }.thenBy { it.id }) }
    val captions = remember(terms) { semesterCaptionsFor(terms) }
    val all = stringResource(R.string.semester_scope_all)
    val labels = ordered.map { term ->
        val caption = semesterCaptionLabel(captions[term.id]) ?: term.name
        if (term.isArchived) stringResource(R.string.exams_archived_semester, caption) else caption
    }
    val counts = labels.groupingBy { it }.eachCount()
    val seen = mutableMapOf<String, Int>()
    val options = labels.map { label ->
        val index = (seen[label] ?: 0) + 1
        seen[label] = index
        if ((counts[label] ?: 0) > 1) stringResource(R.string.semester_scope_duplicate, label, index) else label
    }
    val current = options.getOrNull(ordered.indexOfFirst { it.id == selected }) ?: all
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(stringResource(R.string.semester_scope_button, current))
    }
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(stringResource(R.string.semester_scope_title)) },
        text = {
            LazyColumn(Modifier.heightIn(max = 320.dp)) {
                item {
                    Text(stringResource(R.string.semester_scope_description))
                    TextButton(onClick = { choose(null); open = false }) {
                        Text(if (selected == null) stringResource(R.string.semester_scope_selected, all) else all)
                    }
                }
                itemsIndexed(ordered, key = { _, term -> term.id }) { index, term ->
                    val label = options[index]
                    TextButton(onClick = { choose(term.id); open = false }) {
                        Text(if (selected == term.id) stringResource(R.string.semester_scope_selected, label) else label)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(android.R.string.cancel)) } },
    )
}
