package com.jaguar.attendancetracker.ui.board

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaguar.attendancetracker.R
import com.jaguar.attendancetracker.ui.components.PlannerEditorGuide
import com.jaguar.attendancetracker.ui.components.fromPickerDateMillis
import com.jaguar.attendancetracker.ui.components.toPickerDateMillis
import com.jaguar.attendancetracker.backend.entities.BoardItem
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.UUID
import com.jaguar.attendancetracker.navigation.PlannerEntryRequest
import com.jaguar.attendancetracker.navigation.SharedBoardDraft

private data class BoardEditor(
    val id: UUID? = null, val title: String = "", val dueDate: LocalDate? = null, val titleOnly: Boolean = false,
)

@Composable
internal fun BoardScreen(
    quickCapture: Boolean = false,
    onQuickCaptureHandled: () -> Unit = {},
    entryRequest: PlannerEntryRequest? = null,
    onEntryHandled: () -> Unit = {},
    viewModel: BoardViewModel = hiltViewModel(),
    sharedDraft: SharedBoardDraft? = null,
    onSharedDraftHandled: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val portable = remember(viewModel) {
        BoardPortabilityActions(viewModel::setPinned, viewModel::observeChecklist,
            viewModel::saveChecklist, viewModel::setChecklistDone)
    }
    BoardContent(state, viewModel::save, viewModel::setDone, quickCapture, onQuickCaptureHandled, portable, entryRequest, onEntryHandled, sharedDraft = sharedDraft,
        onSharedDraftHandled = onSharedDraftHandled)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BoardContent(
    state: BoardState,
    saveTask: suspend (UUID?, String, LocalDate?) -> Boolean,
    changeDone: suspend (UUID, Boolean) -> Boolean,
    quickCapture: Boolean = false,
    onQuickCaptureHandled: () -> Unit = {},
    portability: BoardPortabilityActions? = null,
    entryRequest: PlannerEntryRequest? = null,
    onEntryHandled: () -> Unit = {},
    today: LocalDate = LocalDate.now(),
    sharedDraft: SharedBoardDraft? = null,
    onSharedDraftHandled: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var showDone by rememberSaveable { mutableStateOf(false) }
    var editor by remember { mutableStateOf<BoardEditor?>(null) }
    var writeFailed by remember { mutableStateOf(false) }
    var quickPinSaved by rememberSaveable { mutableStateOf(false) }
    var changing by remember { mutableStateOf<UUID?>(null) }
    var checklistParent by remember { mutableStateOf<UUID?>(null) }
    var queuedShare by remember { mutableStateOf<String?>(null) }
    var invalidShare by remember { mutableStateOf(false) }
    val loading = state is BoardState.Loading
    LaunchedEffect(sharedDraft, loading) {
        if (sharedDraft == null || loading) return@LaunchedEffect
        val text = sharedDraft.title
        if (text == null || state !is BoardState.Ready) {
            invalidShare = true
        } else if (editor == null && checklistParent == null) {
            showDone = false
            editor = BoardEditor(title = text)
        } else {
            queuedShare = text
        }
        onSharedDraftHandled()
    }
    LaunchedEffect(entryRequest, loading) {
        if (entryRequest == null || loading) return@LaunchedEffect
        if (state is BoardState.Ready && editor == null && checklistParent == null) {
            val id = entryRequest.itemId
            val task = state.items.firstOrNull { it.id == id }
            if (id == null || task != null) {
                showDone = false
                editor = if (task == null) BoardEditor() else BoardEditor(task.id, task.title, task.dueDate)
            }
        }
        onEntryHandled()
    }
    LaunchedEffect(quickCapture, loading) {
        if (quickCapture && !loading) {
            if (editor == null && checklistParent == null && state is BoardState.Ready) {
                showDone = false
                quickPinSaved = false
                editor = BoardEditor(titleOnly = true)
            }
            onQuickCaptureHandled()
        }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 620.dp).fillMaxSize()) {
            if (invalidShare) {
                Text(stringResource(R.string.board_share_invalid), modifier = Modifier.padding(horizontal = 20.dp))
                TextButton(onClick = { invalidShare = false }) { Text(stringResource(android.R.string.ok)) }
            }
            if (queuedShare != null && editor == null && checklistParent == null) {
                TextButton(onClick = {
                    val title = queuedShare
                    queuedShare = null
                    if (title != null) { showDone = false; editor = BoardEditor(title = title) }
                }) { Text(stringResource(R.string.board_share_review)) }
            }
            if (quickPinSaved) {
                Surface(color = MaterialTheme.colorScheme.secondaryContainer) {
                    FlowRow(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(stringResource(R.string.board_quick_pin_saved),
                            modifier = Modifier.align(Alignment.CenterVertically)
                                .semantics { liveRegion = LiveRegionMode.Polite })
                        TextButton(
                            onClick = { quickPinSaved = false },
                            modifier = Modifier.align(Alignment.CenterVertically),
                        ) { Text(stringResource(R.string.board_quick_pin_dismiss)) }
                    }
                }
            }
            LazyColumn(
                Modifier.fillMaxWidth().weight(1f).testTag("board-list"),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.extraLarge,
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(stringResource(R.string.board_title),
                                style = MaterialTheme.typography.headlineLarge,
                                modifier = Modifier.semantics { heading() })
                            Text(stringResource(R.string.board_description))
                        }
                    }
                }
                if (state is BoardState.Ready) {
                    item {
                        Button(onClick = { editor = BoardEditor() }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.board_add))
                        }
                    }
                    item {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = !showDone, onClick = { showDone = false },
                                label = { Text(stringResource(R.string.board_open_tasks)) })
                            FilterChip(selected = showDone, onClick = { showDone = true },
                                label = { Text(stringResource(R.string.board_done_tasks)) })
                        }
                    }
                    if (writeFailed) item { BoardWriteError() }
                    val visible = state.items.filter { it.isDone == showDone }
                        .sortedWith(compareByDescending<BoardItem> { it.isPinned }
                            .thenBy { it.dueDate == null }.thenBy { it.dueDate }.thenBy { it.id })
                    if (visible.isEmpty()) item {
                        Text(stringResource(if (showDone) R.string.board_done_empty else R.string.board_open_empty))
                    }
                    items(visible, key = { it.id.toString() }) { task ->
                        Surface(color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = MaterialTheme.shapes.large) {
                            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                                Text(task.title, style = MaterialTheme.typography.titleLarge)
                                if (task.isPinned) Text(stringResource(R.string.board_pinned), style = MaterialTheme.typography.labelMedium)
                                val due = task.dueDate
                                if (due != null) {
                                    val overdue = !task.isDone && due < today
                                    val dueLabel = when {
                                        overdue -> R.string.board_overdue_on
                                        !task.isDone && due == today -> R.string.board_due_today
                                        else -> R.string.board_due_display
                                    }
                                    Text(
                                        stringResource(dueLabel, due.displayDate()),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    Text(stringResource(R.string.board_no_due), style = MaterialTheme.typography.bodyMedium)
                                }
                                state.checklistProgress[task.id]?.let { progress ->
                                    Text(stringResource(R.string.board_checklist_progress, progress.done, progress.total),
                                        style = MaterialTheme.typography.labelMedium)
                                }
                                val editDescription = stringResource(R.string.board_edit_named, task.title)
                                val toggleDescription = stringResource(
                                    if (task.isDone) R.string.board_reopen_named else R.string.board_complete_named, task.title,
                                )
                                TextButton(
                                    enabled = changing == null,
                                    modifier = Modifier.semantics { contentDescription = toggleDescription },
                                    onClick = {
                                        if (changing == null) {
                                            changing = task.id
                                            writeFailed = false
                                            scope.launch {
                                                try { writeFailed = !changeDone(task.id, !task.isDone) }
                                                finally { changing = null }
                                            }
                                        }
                                    },
                                ) {
                                    Text(stringResource(if (task.isDone) R.string.board_reopen else R.string.board_complete))
                                }
                                TextButton(
                                    onClick = { editor = BoardEditor(task.id, task.title, task.dueDate) },
                                    modifier = Modifier.semantics { contentDescription = editDescription },
                                ) {
                                    Text(stringResource(R.string.board_edit))
                                }
                                if (portability != null) {
                                    val pinResource = if (task.isPinned) R.string.board_unpin else R.string.board_pin
                                    val pinLabel = stringResource(
                                        if (task.isPinned) R.string.board_unpin_named else R.string.board_pin_named, task.title,
                                    )
                                    val checklistLabel = stringResource(R.string.board_checklist_named, task.title)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(
                                            enabled = changing == null,
                                            modifier = Modifier.semantics { contentDescription = pinLabel },
                                            onClick = {
                                                if (changing == null) {
                                                    changing = task.id
                                                    writeFailed = false
                                                    scope.launch {
                                                        try { writeFailed = !portability.setPinned(task.id, !task.isPinned) }
                                                        finally { changing = null }
                                                    }
                                                }
                                            },
                                        ) { Text(stringResource(pinResource)) }
                                        TextButton(
                                            onClick = { checklistParent = task.id },
                                            modifier = Modifier.semantics { contentDescription = checklistLabel },
                                        ) { Text(stringResource(R.string.board_checklist_title)) }
                                    }
                                }
                            }
                        }
                    }
                } else if (state is BoardState.Loading) {
                    item { CircularProgressIndicator() }
                } else {
                    item { Text(stringResource(R.string.board_load_error), color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
    editor?.let { item ->
        BoardEditorDialog(
            item, close = { editor = null },
            save = { title, due ->
                saveTask(item.id, title, due).also { saved ->
                    if (saved && item.titleOnly) quickPinSaved = true
                }
            },
        )
    }
    checklistParent?.let { id ->
        if (portability != null) BoardChecklistDialog(id, close = { checklistParent = null }, actions = portability)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BoardEditorDialog(
    initial: BoardEditor,
    close: () -> Unit,
    save: suspend (String, LocalDate?) -> Boolean,
) {
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf(initial.title) }
    var dueDate by remember { mutableStateOf(initial.dueDate) }
    var showDatePicker by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val titleFocus = remember { FocusRequester() }

    if (showDatePicker) {
        val selectableYears = 1900..2100
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = dueDate?.takeIf { it.year in selectableYears }
                ?.toPickerDateMillis(),
            yearRange = selectableYears,
        )
        DatePickerDialog(onDismissRequest = { showDatePicker = false }, confirmButton = {
            TextButton(enabled = picker.selectedDateMillis != null, onClick = {
                picker.selectedDateMillis?.let { dueDate = it.fromPickerDateMillis() }
                showDatePicker = false
            }) { Text(stringResource(R.string.board_set_date)) }
        }, dismissButton = {
            TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.board_cancel)) }
        }) { DatePicker(state = picker) }
    } else {
        AlertDialog(
            onDismissRequest = { if (!saving) close() },
            title = { Text(stringResource(when {
                initial.titleOnly -> R.string.quick_pin_composer_title
                initial.id == null -> R.string.board_add
                else -> R.string.board_edit
            })) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title, onValueChange = { title = it }, enabled = !saving, singleLine = true,
                        label = { Text(stringResource(R.string.board_task_title)) },
                        modifier = if (initial.titleOnly) Modifier.focusRequester(titleFocus) else Modifier,
                    )
                    if (initial.titleOnly) {
                        LaunchedEffect(Unit) { titleFocus.requestFocus() }
                    } else {
                        if (dueDate == null) PlannerEditorGuide(
                            stringResource(R.string.planner_editor_optional),
                            stringResource(R.string.planner_editor_task_hint),
                        )
                        Text(dueDate?.let { stringResource(R.string.board_due_display, it.displayDate()) }
                            ?: stringResource(R.string.board_no_due))
                        TextButton(enabled = !saving, onClick = { showDatePicker = true }) {
                            Text(stringResource(R.string.board_pick_date))
                        }
                        if (dueDate != null) {
                            TextButton(enabled = !saving, onClick = { dueDate = null }) {
                                Text(stringResource(R.string.board_remove_date))
                            }
                        }
                    }
                    if (failed) BoardWriteError()
                    if (saving) CircularProgressIndicator()
                }
            },
            confirmButton = {
                TextButton(enabled = title.isNotBlank() && !saving, onClick = {
                    if (!saving && title.isNotBlank()) {
                        saving = true
                        failed = false
                        scope.launch {
                            try {
                                if (save(title, dueDate)) close()
                                else failed = true
                            } finally { saving = false }
                        }
                    }
                }) { Text(stringResource(R.string.board_save)) }
            },
            dismissButton = {
                TextButton(enabled = !saving, onClick = close) { Text(stringResource(R.string.board_cancel)) }
            },
        )
    }
}

@Composable
internal fun BoardWriteError() {
    Text(stringResource(R.string.board_write_error), color = MaterialTheme.colorScheme.error,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}

private fun LocalDate.displayDate(): String = format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
