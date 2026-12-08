package com.jaguar.attendancetracker.ui.scheduleView

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Add
import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaguar.attendancetracker.R
import com.jaguar.attendancetracker.backend.daos.TimetableEntry
import com.jaguar.attendancetracker.backend.daos.group
import com.jaguar.attendancetracker.ui.components.AddSessionBottomSheet
import com.jaguar.attendancetracker.ui.components.ScheduleCard
import com.jaguar.attendancetracker.ui.components.semesterCaptionLabel
import com.jaguar.attendancetracker.ui.components.LocalSemesterScope
import com.jaguar.attendancetracker.ui.theme.AppTypography
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun DayHeader(
    day: Int, expanded: Boolean, onToggle: () -> Unit
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f, label = "ArrowRotation"
    )

    val state = stringResource(if (expanded) R.string.timetable_expanded else R.string.timetable_collapsed)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
            .semantics { stateDescription = state }
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = DayOfWeek.of(day).getDisplayName(TextStyle.FULL, Locale.getDefault()),
            style = AppTypography.titleSmall,
            modifier = Modifier.weight(1f)
        )

        Icon(
            imageVector = Icons.Default.KeyboardArrowDown,
            contentDescription = null,
            modifier = Modifier.rotate(rotation)
        )
    }
}

@OptIn(ExperimentalAnimationApi::class, ExperimentalLayoutApi::class)
@Composable
fun ScheduleView(
    viewModel: ScheduleViewModel = hiltViewModel(),
    onImportTimetable: (() -> Unit)? = null,
) {
    val semesterId = LocalSemesterScope.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val captions by viewModel.semesterCaptions.collectAsStateWithLifecycle(initialValue = emptyMap())
    val reorderError by viewModel.reorderError.collectAsStateWithLifecycle()
    reorderError?.let { error ->
        AlertDialog(
            onDismissRequest = viewModel::dismissReorderError,
            title = { Text(stringResource(R.string.timetable_order_not_saved)) },
            text = { Text(stringResource(if (error == ScheduleViewModel.ReorderError.STALE)
                R.string.timetable_order_stale else R.string.timetable_order_error)) },
            confirmButton = {
                TextButton(onClick = viewModel::dismissReorderError) { Text(stringResource(android.R.string.ok)) }
            },
        )
    }
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val isAtTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 }
    }

    val subjectsSchedulable by viewModel.getAllSubjects().collectAsStateWithLifecycle(emptyList())

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = uiState,
            contentKey = { if (it is ScheduleState.Success) "timetable" else it::class },
            transitionSpec = {
                fadeIn(animationSpec = tween(300)) togetherWith fadeOut(animationSpec = tween(300))
            }, label = "ScheduleStateAnimation", modifier = Modifier.fillMaxSize()
        ) { targetState ->
            when (targetState) {
                ScheduleState.Loading -> Box(modifier = Modifier.fillMaxSize()) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }

                is ScheduleState.Error -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                stringResource(R.string.timetable_load_failed),
                                style = AppTypography.bodyMedium,
                            )
                            Text(
                                targetState.message,
                                style = AppTypography.bodyMedium,
                            )
                        }
                    }
                }

                is ScheduleState.Success -> {
                    var showAddScheduleDialog by remember { mutableStateOf(false) }
                    var baseline by remember { mutableStateOf<List<TimetableEntry>?>(null) }
                    var draft by remember { mutableStateOf<List<TimetableEntry>?>(null) }
                    LaunchedEffect(semesterId) {
                        if (semesterId != null) { draft = null; baseline = null }
                    }
                    val isEditMode = draft != null && semesterId == null
                    val entries = if (semesterId == null) draft ?: targetState.sessionRecords
                        else targetState.sessionRecords.filter { it.order.termId == semesterId }
                    fun move(fromKey: Any, toKey: Any): Boolean {
                        val current = draft ?: targetState.sessionRecords
                        val from = current.indexOfFirst { it.order.session.id == fromKey }
                        val to = current.indexOfFirst { it.order.session.id == toKey }
                        if (from !in current.indices || to !in current.indices || from == to ||
                            current[from].order.group != current[to].order.group
                        ) return false
                        if (baseline == null) baseline = current
                        draft = current.toMutableList().apply { add(to, removeAt(from)) }
                        return true
                    }

                    fun stopReordering() {
                        draft = null
                        baseline = null
                    }
                    BackHandler(enabled = isEditMode) { stopReordering() }

                    val reorderableLazyColumnState =
                        rememberReorderableLazyListState(listState) { from, to ->
                            if (move(from.key, to.key)) {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            }
                        }

                    val entriesByDay = remember(entries) { entries.groupBy { it.order.session.dayOfWeek } }
                    val expandedDays = remember { mutableStateMapOf<Int, Boolean>() }
                    val moveUp = stringResource(R.string.timetable_move_up)
                    val moveDown = stringResource(R.string.timetable_move_down)

                    Box(modifier = Modifier.fillMaxSize()) {
                        if (entries.isEmpty()) {
                            Column(
                                modifier = Modifier.align(Alignment.Center).padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(stringResource(if (semesterId == null) R.string.timetable_empty else R.string.semester_scope_empty_classes), style = AppTypography.bodyMedium)
                                if (!isEditMode && onImportTimetable != null) {
                                    Button(onClick = onImportTimetable) { Text(stringResource(R.string.starter_title)) }
                                }
                            }
                        } else {
                            Column(Modifier.fillMaxSize()) {
                                Column(Modifier.padding(horizontal = 16.dp)) {
                                    if (isEditMode) {
                                        Text(stringResource(R.string.timetable_reorder_help))
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            TextButton(onClick = { stopReordering() }) {
                                                Text(stringResource(R.string.timetable_discard_order))
                                            }
                                            Button(
                                                enabled = baseline != draft,
                                                onClick = {
                                                    val before = baseline
                                                    val after = draft
                                                    if (before != null && after != null) viewModel.updateSessionOrder(before, after)
                                                    stopReordering()
                                                },
                                            ) { Text(stringResource(R.string.timetable_save_order)) }
                                        }
                                    } else if (semesterId != null) {
                                        Text(stringResource(R.string.semester_scope_reorder_help))
                                    } else {
                                        TextButton(
                                            onClick = { baseline = entries; draft = entries },
                                            enabled = entries.groupingBy { it.order.group }.eachCount().values.any { it > 1 },
                                        ) { Text(stringResource(R.string.timetable_reorder_action)) }
                                    }
                                }
                                LazyColumn(
                                    state = listState,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f).fillMaxWidth()
                                ) {
                                    if (!isEditMode && onImportTimetable != null) item(key = "starter_import") {
                                        TextButton(onClick = onImportTimetable, modifier = Modifier.heightIn(min = 48.dp)) {
                                            Text(stringResource(R.string.starter_title))
                                        }
                                    }

                                    entriesByDay.toSortedMap().forEach { (day, dayEntries) ->
                                        item(key = "header_$day") {
                                            DayHeader(
                                                day = day,
                                                expanded = expandedDays[day] != false,
                                                onToggle = {
                                                    expandedDays[day] = !(expandedDays[day] ?: true)
                                                })
                                        }

                                        if (expandedDays[day] != false) {
                                            items(dayEntries, key = { it.order.session.id }) { entry ->
                                                val session = entry.order.session
                                                ReorderableItem(
                                                    state = reorderableLazyColumnState,
                                                    key = session.id,
                                                    modifier = Modifier.animateItem(),
                                                ) {
                                                    val interactionSource = remember { MutableInteractionSource() }
                                                    Column(
                                                        modifier = if (isEditMode) {
                                                            Modifier.draggableHandle(
                                                                onDragStarted = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                                                                onDragStopped = { haptic.performHapticFeedback(HapticFeedbackType.GestureEnd) },
                                                                interactionSource = interactionSource,
                                                            )
                                                        } else {
                                                            Modifier.pointerInput(entries) {
                                                                detectTapGestures(onLongPress = {
                                                                    baseline = entries
                                                                    draft = entries
                                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                })
                                                            }
                                                        },
                                                    ) {
                                                        if (entry.order.archived || entry.subject.isEnded) {
                                                            Text(
                                                                stringResource(if (entry.order.archived) R.string.timetable_archived_session
                                                                    else R.string.subject_scheduling_paused),
                                                                style = AppTypography.labelMedium,
                                                                modifier = Modifier.padding(horizontal = 16.dp),
                                                            )
                                                        }
                                                        val index = entries.indexOfFirst { it.order.session.id == session.id }
                                                        val previous = entries.getOrNull(index - 1)?.order?.takeIf { it.group == entry.order.group }
                                                        val next = entries.getOrNull(index + 1)?.order?.takeIf { it.group == entry.order.group }
                                                        val actions = buildList {
                                                            if (previous != null) add(CustomAccessibilityAction(moveUp) { move(session.id, previous.session.id) })
                                                            if (next != null) add(CustomAccessibilityAction(moveDown) { move(session.id, next.session.id) })
                                                        }
                                                        ScheduleCard(
                                                            sessionRecord = session,
                                                            subject = entry.subject,
                                                            onDelete = viewModel::deleteSession,
                                                            modifier = Modifier.semantics { customActions = actions },
                                                            reordering = isEditMode,
                                                            semester = semesterCaptionLabel(captions[entry.order.termId]),
                                                        )
                                                        if (isEditMode) FlowRow(Modifier.padding(horizontal = 16.dp)) {
                                                            TextButton(onClick = { previous?.let { move(session.id, it.session.id) } },
                                                                enabled = previous != null) { Text(moveUp) }
                                                            TextButton(onClick = { next?.let { move(session.id, it.session.id) } },
                                                                enabled = next != null) { Text(moveDown) }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    item { Spacer(modifier = Modifier.height(16.dp)) }
                                }
                            }
                        }
                        AnimatedVisibility(
                            visible = isAtTop && !isEditMode,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(16.dp),
                            enter = slideInHorizontally { it } + scaleIn(),
                            exit = slideOutHorizontally { it } + scaleOut(),
                        ) {
                            FloatingActionButton(
                                onClick = {
                                    showAddScheduleDialog = true
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                },
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        stringResource(R.string.timetable_add_class),
                                        style = AppTypography.labelMedium,
                                    )
                                }
                            }
                        }
                    }
                    if (showAddScheduleDialog) {
                        AddSessionBottomSheet(
                            subjectsSchedulable,
                            { showAddScheduleDialog = false },
                            { viewModel.addSession(it) })
                    }
                }
            }
        }
    }
}
