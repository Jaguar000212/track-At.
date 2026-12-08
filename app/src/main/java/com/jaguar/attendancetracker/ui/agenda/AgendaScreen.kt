package com.jaguar.attendancetracker.ui.agenda

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalConfiguration
import com.jaguar.attendancetracker.R
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import com.jaguar.attendancetracker.ui.components.LocalSemesterScope

@Composable
internal fun AgendaScreen(onBack: () -> Unit, onOpenItem: (AgendaItem) -> Unit, viewModel: AgendaViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showClasses by rememberSaveable { mutableStateOf(false) }
    val timetable = if (showClasses) viewModel.timetable.collectAsStateWithLifecycle(initialValue = null).value else null
    val observeWeek = remember(viewModel) { viewModel::observeCancellations }
    AgendaContent(state, LocalDate.now(), onBack, onOpenItem, timetable, showClasses, observeWeek) { showClasses = it }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AgendaContent(
    state: AgendaState,
    today: LocalDate,
    onBack: () -> Unit,
    onOpenItem: (AgendaItem) -> Unit = {},
    timetable: WeekTimetable? = null,
    showClasses: Boolean = false,
    observeCancellations: ((LocalDate, LocalDate) -> Flow<WeekCancellationState>)? = null,
    onShowClasses: ((Boolean) -> Unit)? = null,
) {
    val semesterId = LocalSemesterScope.current
    val visibleEntries = remember(state, semesterId) { (state as? AgendaState.Ready)?.entries?.forSemester(semesterId) }
    var showReview by rememberSaveable { mutableStateOf(false) }
    var selectedEpoch by rememberSaveable { mutableStateOf(today.toEpochDay()) }
    val selected = LocalDate.ofEpochDay(selectedEpoch)
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val full = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale)
    val dayNumber = DateTimeFormatter.ofPattern("d", locale).withDecimalStyle(java.time.format.DecimalStyle.of(locale))
    val days = agendaWeek(selected, WeekFields.of(locale).firstDayOfWeek)
    val bounds = days.first() to days.last()
    val watcher = remember(observeCancellations, showClasses, bounds) {
        if (showClasses) observeCancellations?.invoke(bounds.first, bounds.second) else null
    }
    val cancels = androidx.compose.runtime.key(bounds) {
        watcher?.collectAsStateWithLifecycle(initialValue = WeekCancellationState.Loading)?.value
            ?: WeekCancellationState.Ready(emptySet())
    }
    val weekClasses = remember(timetable, days, today, cancels, semesterId) {
        if (timetable?.available != true || cancels !is WeekCancellationState.Ready) emptyMap()
        else days.associateWith { timetable.classes(it, today, cancels.rows, semesterId, cancels.moves) }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().testTag("agenda-list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                OutlinedButton(onClick = onBack) { Text(stringResource(R.string.agenda_back)) }
                AgendaHeading(stringResource(R.string.agenda_title))
                Text(stringResource(R.string.agenda_description))
            }
            if (onShowClasses != null) item {
                FilterChip(
                    selected = showClasses,
                    onClick = { onShowClasses(!showClasses) },
                    label = { Text(stringResource(R.string.agenda_show_classes)) },
                )
            }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { selectedEpoch = selected.minusWeeks(1).toEpochDay() }) {
                        Text(stringResource(R.string.agenda_previous_week))
                    }
                    OutlinedButton(onClick = { selectedEpoch = selected.plusWeeks(1).toEpochDay() }) {
                        Text(stringResource(R.string.agenda_next_week))
                    }
                    OutlinedButton(onClick = { selectedEpoch = today.toEpochDay() }, enabled = selected != today) {
                        Text(stringResource(R.string.agenda_jump_today))
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    days.forEach { day ->
                        val label = if (day == today) stringResource(R.string.agenda_today_date, full.format(day))
                            else full.format(day)
                        val count = (visibleEntries?.dated?.get(day)?.size ?: 0) +
                            if (showClasses) weekClasses[day].orEmpty().size else 0
                        val description = if (count == 0) label else pluralStringResource(
                            R.plurals.agenda_day_item_description, count, label, count,
                        )
                        FilterChip(
                            selected = day == selected,
                            onClick = { selectedEpoch = day.toEpochDay() },
                            modifier = Modifier.testTag("agenda-day-$day").semantics { contentDescription = description },
                            label = {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(day.dayOfWeek.getDisplayName(TextStyle.SHORT, locale))
                                    Text(dayNumber.format(day))
                                    if (count > 0) Text(stringResource(R.string.agenda_day_item_count, count),
                                        style = MaterialTheme.typography.labelSmall)
                                    if (day == today) Text(stringResource(R.string.agenda_today_short), style = MaterialTheme.typography.labelSmall)
                                }
                            },
                        )
                    }
                }
            }
            when (state) {
                AgendaState.Loading -> item { CircularProgressIndicator() }
                AgendaState.Error -> item { Text(stringResource(R.string.agenda_unavailable), color = MaterialTheme.colorScheme.error) }
                is AgendaState.Ready -> {
                    val entries = requireNotNull(visibleEntries)
                    item {
                        FilterChip(
                            selected = showReview,
                            onClick = { showReview = !showReview },
                            label = { Text(stringResource(R.string.agenda_review_week)) },
                        )
                    }
                    if (showReview) {
                        val review = entries.review(days)
                        item {
                            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.secondaryContainer) {
                                Column(Modifier.fillMaxWidth().padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    AgendaHeading(stringResource(R.string.agenda_review_week_heading))
                                    Text(pluralStringResource(R.plurals.agenda_review_tasks, review.dueTasks, review.dueTasks))
                                    Text(pluralStringResource(R.plurals.agenda_review_exams, review.datedExams, review.datedExams))
                                    Text(pluralStringResource(R.plurals.agenda_review_undated, review.undated, review.undated))
                                }
                            }
                        }
                    }
                    item { AgendaHeading(full.format(selected)) }
                    val dated = entries.dated[selected].orEmpty()
                    val classes = if (showClasses) weekClasses[selected].orEmpty() else emptyList()
                    if (dated.isEmpty() && classes.isEmpty()) item { Text(stringResource(R.string.agenda_day_empty)) }
                    items(dated, key = { it.key }) { AgendaRow(it) { onOpenItem(it) } }
                    if (showClasses) {
                        item {
                            AgendaHeading(stringResource(R.string.agenda_class_heading))
                            Text(stringResource(if (selected < today) R.string.agenda_past_classes
                                else R.string.agenda_classes_preview))
                        }
                        if (timetable == null || cancels == WeekCancellationState.Loading) {
                            item { CircularProgressIndicator() }
                        } else if (!timetable.available || cancels == WeekCancellationState.Unavailable) {
                            item { Text(stringResource(R.string.agenda_classes_unavailable)) }
                        }
                        items(classes, key = { if (it.movedFrom == null) "class-${it.id}" else "moved-${it.id}" }) { row ->
                            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
                                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                                    Text(row.name, style = MaterialTheme.typography.titleMedium)
                                    Text(row.term, style = MaterialTheme.typography.bodyMedium)
                                    row.movedFrom?.let { Text(stringResource(R.string.class_move_from, full.format(it))) }
                                    if (row.cancelled) Text(stringResource(R.string.agenda_classes_cancelled))
                                }
                            }
                        }
                    }
                    if (entries.undated.isNotEmpty()) {
                        item {
                            AgendaHeading(stringResource(R.string.agenda_undated))
                            Text(stringResource(R.string.agenda_undated_description))
                        }
                        items(entries.undated, key = { it.key }) { AgendaRow(it) { onOpenItem(it) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun AgendaHeading(title: String) {
    Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
}

@Composable
private fun AgendaRow(item: AgendaItem, open: () -> Unit) {
    Surface(onClick = open, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Text(stringResource(if (item.kind == AgendaKind.TASK) R.string.agenda_task else R.string.agenda_exam),
                style = MaterialTheme.typography.labelMedium)
            Text(item.title, style = MaterialTheme.typography.titleMedium)
        }
    }
}
