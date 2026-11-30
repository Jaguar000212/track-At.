package com.jaguar.attendancetracker.ui.subject

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.saveable.rememberSaveable
import com.jaguar.attendancetracker.R
import com.jaguar.attendancetracker.backend.enums.ClassType
import com.jaguar.attendancetracker.ui.components.attendanceStatusLabel
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaguar.attendancetracker.backend.entities.AttendanceRecord
import com.jaguar.attendancetracker.backend.enums.AttendanceStatus
import com.jaguar.attendancetracker.backend.enums.StatusColor
import com.jaguar.attendancetracker.ui.theme.AppTypography
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Subject(
    viewModel: SubjectViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Box(Modifier.fillMaxSize()) {
        when (val state = uiState) {
            is SubjectState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))

            is SubjectState.Error -> {
                Text(
                    "Something went wrong :(",
                    style = AppTypography.bodyMedium,
                    modifier = Modifier.align(Alignment.Center)
                )
                Text(
                    (uiState as SubjectState.Error).message,
                    style = AppTypography.bodyMedium,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            is SubjectState.Success -> {
                val subject = state.subject
                var filter by rememberSaveable { mutableStateOf(HistoryFilter.MARKED.name) }
                val mode = HistoryFilter.valueOf(filter)
                val records = remember(state.attendanceRecords, mode) {
                    state.attendanceRecords.filter { record -> when (mode) {
                        HistoryFilter.MARKED -> record.status != null
                        HistoryFilter.PRESENT -> record.status == AttendanceStatus.PRESENT
                        HistoryFilter.ABSENT -> record.status == AttendanceStatus.ABSENT
                        HistoryFilter.CANCELLED -> record.status == AttendanceStatus.CANCELLED
                        HistoryFilter.PENDING -> record.status == null
                    } }
                }

                val currentPercent = subject.attendancePercentage()
                var animationTarget by remember { mutableFloatStateOf(0f) }
                LaunchedEffect(currentPercent) {
                    animationTarget = (currentPercent / 100f).coerceIn(0f, 1f)
                }
                val animatedProgress by animateFloatAsState(
                    targetValue = animationTarget,
                    animationSpec = ProgressIndicatorDefaults.ProgressAnimationSpec,
                    label = "ProgressAnimation"
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    item {
                        Text(
                            subject.name,
                            style = AppTypography.displaySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (subject.professor != null) {
                            Text(
                                "Prof. ${subject.professor}",
                                style = AppTypography.bodyMedium,
                                color = Color.Gray
                            )
                        }
                        if (subject.roomNo != null) {
                            Text(
                                "at Room ${subject.roomNo}",
                                style = AppTypography.bodyMedium,
                                color = Color.Gray
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    "Overview",
                                    style = AppTypography.titleLarge,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    modifier = Modifier.padding(start = 16.dp)
                                ) {
                                    Text(
                                        subject.totalClasses.toString(),
                                        style = AppTypography.bodyLarge.copy(
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    Text(
                                        " Classes", style = AppTypography.bodySmall.copy(
                                            fontWeight = FontWeight.Thin
                                        ), color = Color.Gray
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    modifier = Modifier.padding(start = 16.dp)
                                ) {
                                    Text(
                                        subject.attendedClasses.toString(),
                                        style = AppTypography.bodyLarge.copy(
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    Text(
                                        " Present", style = AppTypography.bodySmall.copy(
                                            fontWeight = FontWeight.Thin
                                        ), color = Color.Gray
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    modifier = Modifier.padding(start = 16.dp)
                                ) {
                                    Text(
                                        (subject.totalClasses - subject.attendedClasses).toString(),
                                        style = AppTypography.bodyLarge.copy(
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    Text(
                                        " Absent", style = AppTypography.bodySmall.copy(
                                            fontWeight = FontWeight.Thin
                                        ), color = Color.Gray
                                    )
                                }
                            }

                            if (subject.totalClasses > 0) Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(end = 16.dp)
                            ) {
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        "${subject.minAttendance}%",
                                        style = AppTypography.bodyLarge.copy(
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    Text(
                                        " Required", style = AppTypography.bodySmall.copy(
                                            fontWeight = FontWeight.Thin
                                        ), color = Color.Gray
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .padding(8.dp)
                                        .size(120.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        progress = { animatedProgress },
                                        modifier = Modifier.fillMaxSize(),
                                        strokeWidth = 8.dp,
                                    )
                                    Canvas(modifier = Modifier.matchParentSize()) {
                                        val strokeWidthPx = 8.dp.toPx()
                                        val sweepAngle = 2f

                                        val startAngle =
                                            (subject.minAttendance / 100f * 360f) - 90f - (sweepAngle / 2)

                                        drawArc(
                                            color = Color.Gray,
                                            startAngle = startAngle,
                                            sweepAngle = sweepAngle,
                                            useCenter = false,
                                            style = Stroke(width = strokeWidthPx)
                                        )
                                    }
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            "${"%.1f".format(currentPercent)}%",
                                            style = AppTypography.bodyLarge.copy(
                                                fontWeight = FontWeight.Bold
                                            ),

                                            color = when {
                                                currentPercent < subject.minAttendance - 5 -> Color(
                                                    StatusColor.ALERT.color(
                                                        isSystemInDarkTheme()
                                                    )
                                                )

                                                currentPercent > subject.minAttendance + 5 -> Color(
                                                    StatusColor.GOOD.color(isSystemInDarkTheme())
                                                )

                                                else -> Color(
                                                    StatusColor.WARNING.color(
                                                        isSystemInDarkTheme()
                                                    )
                                                )
                                            }
                                        )
                                        Text(
                                            "PRESENT", style = AppTypography.bodySmall.copy(
                                                fontWeight = FontWeight.Thin
                                            ), color = Color.Gray
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Text(stringResource(R.string.subject_history_heading), style = AppTypography.titleLarge)
                        Text(stringResource(R.string.subject_history_explanation), style = AppTypography.bodyMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HistoryFilter.entries.forEach { option ->
                                FilterChip(
                                    selected = option == mode,
                                    onClick = { filter = option.name },
                                    label = { Text(stringResource(option.label)) },
                                )
                            }
                        }
                    }
                    if (records.isEmpty()) {
                        item { Text(stringResource(R.string.subject_history_empty)) }
                    }
                    items(records, key = { it.id }) { it.Card() }

                }
            }
        }
    }
}

private enum class HistoryFilter(val label: Int) {
    MARKED(R.string.subject_history_marked),
    PRESENT(R.string.attendance_present),
    ABSENT(R.string.attendance_absent),
    CANCELLED(R.string.attendance_cancelled),
    PENDING(R.string.attendance_unmarked),
}

@Composable
private fun AttendanceRecord.Card() {
    ElevatedCard(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(date.format(DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM)),
                style = AppTypography.titleMedium)
            Text(stringResource(
                R.string.attendance_session_summary,
                stringResource(if (classType == ClassType.EXTRA) R.string.attendance_extra_class else R.string.attendance_regular_class),
                stringResource(attendanceStatusLabel(status)),
            ))
        }
    }
}
