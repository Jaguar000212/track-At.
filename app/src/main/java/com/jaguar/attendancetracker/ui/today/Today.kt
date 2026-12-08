package com.jaguar.attendancetracker.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaguar.attendancetracker.R
import com.jaguar.attendancetracker.backend.daos.QuickScheduledWrite
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.jaguar.attendancetracker.backend.enums.AttendanceStatus
import com.jaguar.attendancetracker.ui.components.SemesterCaption
import com.jaguar.attendancetracker.ui.components.semesterCaptionLabel
import com.jaguar.attendancetracker.ui.components.LocalSemesterScope
import java.util.UUID
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun Today(
    openDayView: () -> Unit,
    openDashboard: () -> Unit,
    openExams: () -> Unit,
    openLeave: () -> Unit,
    openInsights: () -> Unit,
    openAgenda: () -> Unit,
    openBoard: () -> Unit,
    addTask: () -> Unit,
    addExam: () -> Unit,
    logClass: () -> Unit,
    viewModel: TodayViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val semesterId = LocalSemesterScope.current
    val planningFlow = remember(viewModel, semesterId) { viewModel.observePlanning(semesterId) }
    val planning by androidx.compose.runtime.key(semesterId) {
        planningFlow.collectAsStateWithLifecycle(initialValue = TodayPlanning.Loading)
    }
    val captions by viewModel.semesterCaptions.collectAsStateWithLifecycle(initialValue = emptyMap())
    TodayContent(state, openDayView, openDashboard, openExams, openLeave, openInsights, openAgenda,
        planning, openBoard, addTask, addExam, logClass, viewModel::quickMark, viewModel::undoQuickMark, captions, semesterId)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TodayContent(
    state: TodayState,
    openDayView: () -> Unit,
    openDashboard: () -> Unit,
    openExams: () -> Unit,
    openLeave: () -> Unit,
    openInsights: () -> Unit,
    openAgenda: () -> Unit,
    planning: TodayPlanning = TodayPlanning.Loading,
    openBoard: () -> Unit = {},
    addTask: () -> Unit = {},
    addExam: () -> Unit = {},
    logClass: () -> Unit = {},
    onQuickMark: (suspend (QuickScheduledTarget, AttendanceStatus) -> QuickScheduledWrite?)? = null,
    onQuickUndo: (suspend (QuickScheduledWrite) -> Boolean)? = null,
    captions: Map<UUID, SemesterCaption> = emptyMap(),
    semesterId: UUID? = null,
) {
    val scope = rememberCoroutineScope()
    val feedback = remember { SnackbarHostState() }
    var quickBusy by remember { mutableStateOf(false) }
    val markedNotice = stringResource(R.string.today_quick_mark_saved)
    val unavailable = stringResource(R.string.today_quick_mark_unavailable)
    val undo = stringResource(R.string.quick_class_undo)
    val cannotUndo = stringResource(R.string.quick_class_undo_failed)
    fun mark(target: QuickScheduledTarget, status: AttendanceStatus) {
        if (onQuickMark == null || onQuickUndo == null || quickBusy) return
        quickBusy = true
        scope.launch {
            val written = try { onQuickMark(target, status) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { null }
            finally { quickBusy = false }
            if (written == null) feedback.showSnackbar(unavailable)
            else if (feedback.showSnackbar(markedNotice, actionLabel = undo, withDismissAction = true) ==
                SnackbarResult.ActionPerformed) {
                val undone = try { onQuickUndo(written) }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { false }
                if (!undone) feedback.showSnackbar(cannotUndo)
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val roomy = useTodayBriefPair(maxWidth.value, LocalDensity.current.fontScale)
        LazyColumn(
            modifier = Modifier.widthIn(max = if (roomy) 840.dp else 640.dp)
                .fillMaxWidth().testTag("today-list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val wholeDay = state as? TodayState.Ready
            val ready = wholeDay?.forDisplay(semesterId)
            val attendanceFocus = ready?.attendanceFocus
            val quick = wholeDay?.quickForDisplay(semesterId)
            val daily = (planning as? TodayPlanning.Ready)?.takeIf { it.date == state.date }
            val hasBrief = attendanceFocus != null || daily?.dueTask != null || daily?.nextExam != null
            val showQuickStart = state is TodayState.Ready && !hasBrief && semesterId == null
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = RoundedCornerShape(topStart = 32.dp, topEnd = 16.dp, bottomEnd = 32.dp, bottomStart = 16.dp),
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            stringResource(R.string.nav_today),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            state.date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()),
                            style = MaterialTheme.typography.displaySmall,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(state.date.briefDate(), style = MaterialTheme.typography.bodyLarge)
                        if (ready != null) {
                            if (ready.markedCount > 0) Text(
                                pluralStringResource(R.plurals.today_marked, ready.markedCount, ready.markedCount),
                            )
                            if (ready.pendingCount > 0) Text(
                                pluralStringResource(R.plurals.today_pending, ready.pendingCount, ready.pendingCount),
                            )
                        }
                        if (showQuickStart) {
                            Button(onClick = logClass, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text(stringResource(R.string.today_log_class))
                            }
                        }
                    }
                }
            }
            if (hasBrief) {
                item { TodayHeading(stringResource(R.string.today_brief_heading)) }
            }
            if (attendanceFocus != null) item {
                BriefCard(
                    stringResource(R.string.today_brief_attendance), attendanceFocus,
                    MaterialTheme.colorScheme.secondaryContainer,
                    MaterialTheme.colorScheme.onSecondaryContainer,
                    supporting = semesterCaptionLabel(ready?.attendanceFocusSubject?.let { captions[it.semesterId] }),
                ) {
                    if (quick != null && onQuickMark != null && onQuickUndo != null) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(enabled = !quickBusy, onClick = { mark(quick, AttendanceStatus.PRESENT) },
                                modifier = Modifier.heightIn(min = 48.dp)) {
                                Text(stringResource(R.string.today_present))
                            }
                            OutlinedButton(enabled = !quickBusy, onClick = { mark(quick, AttendanceStatus.ABSENT) },
                                modifier = Modifier.heightIn(min = 48.dp)) {
                                Text(stringResource(R.string.today_absent))
                            }
                        }
                        TextButton(onClick = openDayView) { Text(stringResource(R.string.today_open_day_view)) }
                    } else {
                        Button(onClick = openDayView, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.today_open_day_view))
                        }
                    }
                }
            }
            val task = daily?.dueTask
            val taskDate = task?.dueDate
            val exam = daily?.nextExam
            val examDate = exam?.date
            if (roomy && task != null && taskDate != null && exam != null && examDate != null) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.weight(1f)) { DueTaskBrief(task.title, taskDate, state.date, openBoard) }
                        Box(Modifier.weight(1f)) { NextExamBrief(exam.title, examDate, openExams) }
                    }
                }
            } else {
                if (task != null && taskDate != null) item {
                    DueTaskBrief(task.title, taskDate, state.date, openBoard)
                }
                if (exam != null && examDate != null) item { NextExamBrief(exam.title, examDate, openExams) }
            }
            if (planning is TodayPlanning.Unavailable && planning.date == state.date) item {
                Text(stringResource(R.string.today_brief_planner_unavailable),
                    color = MaterialTheme.colorScheme.error)
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TodayHeading(stringResource(R.string.today_quick_add))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = addTask, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.board_add)) }
                        OutlinedButton(onClick = addExam, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.exams_add)) }
                        if (!showQuickStart) {
                            OutlinedButton(onClick = logClass, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text(stringResource(R.string.today_log_class))
                            }
                        }
                    }
                }
            }
            when (state) {
                is TodayState.Loading -> item {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is TodayState.Error -> item {
                    Text(stringResource(R.string.today_load_error), color = MaterialTheme.colorScheme.error)
                }
                is TodayState.Ready -> {
                    val display = requireNotNull(ready)
                    if (display.records.isEmpty() && display.scheduled.isEmpty()) {
                        item {
                            Text(stringResource(if (semesterId == null) R.string.today_empty else R.string.semester_scope_empty_classes), style = MaterialTheme.typography.bodyLarge)
                        }
                        item {
                            OutlinedButton(onClick = openDashboard, modifier = Modifier.fillMaxWidth()) {
                                Text(stringResource(R.string.today_open_dashboard))
                            }
                        }
                    } else {
                        item {
                            Text(
                                stringResource(R.string.today_classes),
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.semantics { heading() },
                            )
                        }
                        items(display.records, key = { "record-${it.record.id}" }) {
                            TodayClass(
                                it.subject.name,
                                when (it.record.status) {
                                    AttendanceStatus.PRESENT -> R.string.today_present
                                    AttendanceStatus.ABSENT -> R.string.today_absent
                                    AttendanceStatus.CANCELLED -> R.string.today_cancelled
                                    null -> R.string.today_not_marked
                                },
                                semesterCaptionLabel(captions[it.subject.semesterId]),
                            )
                        }
                        items(display.scheduled, key = { "session-${it.session.id}" }) {
                            TodayClass(it.subject.name, R.string.today_scheduled, semesterCaptionLabel(captions[it.subject.semesterId]))
                        }
                    }
                }
            }
            if (attendanceFocus == null) item {
                OutlinedButton(onClick = openDayView, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.today_open_day_view))
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TodayHeading(stringResource(R.string.today_brief_explore))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = openAgenda) { Text(stringResource(R.string.agenda_title)) }
                        OutlinedButton(onClick = openExams) { Text(stringResource(R.string.exams_title)) }
                        OutlinedButton(onClick = openLeave) { Text(stringResource(R.string.leave_title)) }
                        OutlinedButton(onClick = openInsights) { Text(stringResource(R.string.insights_title)) }
                    }
                }
            }
        }
        SnackbarHost(feedback, Modifier.align(Alignment.BottomCenter))
    }
}

internal fun useTodayBriefPair(contentWidthDp: Float, fontScale: Float): Boolean =
    contentWidthDp >= 720f && fontScale <= 1.3f

@Composable
private fun DueTaskBrief(title: String, date: LocalDate, today: LocalDate, open: () -> Unit) {
    BriefCard(
        stringResource(if (date < today) R.string.today_brief_overdue else R.string.today_brief_due, date.briefDate()),
        title, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer,
    ) {
        TextButton(onClick = open, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.today_brief_open_board))
        }
    }
}

@Composable
private fun NextExamBrief(title: String, date: LocalDate, open: () -> Unit) {
    BriefCard(
        stringResource(R.string.today_brief_next_exam, date.briefDate()),
        title, MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurface,
    ) {
        TextButton(onClick = open, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.today_brief_open_exams))
        }
    }
}

@Composable
private fun TodayClass(name: String, status: Int, semester: String?) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(name, style = MaterialTheme.typography.titleMedium)
            semester?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
            Text(stringResource(status), style = MaterialTheme.typography.bodyMedium)
        }
    }
}


private fun LocalDate.briefDate(): String = format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

@Composable
private fun TodayHeading(title: String) {
    Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
}

@Composable
private fun BriefCard(
    label: String,
    title: String,
    color: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    supporting: String? = null,
    action: @Composable () -> Unit,
) {
    Surface(color = color, contentColor = contentColor, shape = MaterialTheme.shapes.large) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(title, style = MaterialTheme.typography.headlineSmall)
            supporting?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
            action()
        }
    }
}
