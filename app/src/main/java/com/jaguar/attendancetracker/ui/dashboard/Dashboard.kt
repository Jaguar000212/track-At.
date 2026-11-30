package com.jaguar.attendancetracker.ui.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.jaguar.attendancetracker.R
import com.jaguar.attendancetracker.backend.entities.Semester
import com.jaguar.attendancetracker.backend.entities.SemesterWithSubjects
import com.jaguar.attendancetracker.backend.entities.Subject
import com.jaguar.attendancetracker.backend.enums.StatusColor
import com.jaguar.attendancetracker.navigation.Destinations
import com.jaguar.attendancetracker.ui.components.EditSemesterBottomSheet
import com.jaguar.attendancetracker.ui.components.EditSubjectBottomSheet
import com.jaguar.attendancetracker.ui.components.SubjectCard
import com.jaguar.attendancetracker.ui.theme.AppTypography
import java.time.LocalDate
import java.util.UUID


@Composable
fun SemesterHeader(
    semester: Semester,
    expanded: Boolean,
    onToggle: () -> Unit,
    onEdit: (Semester) -> Unit,
    onDelete: (Semester) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isDark = isSystemInDarkTheme()
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteAlert by remember { mutableStateOf(false) }
    var showSemesterOptions by remember { mutableStateOf(false) }

    val rotationState = animateFloatAsState(if (expanded) 180f else 0f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = semester.name,
            style = AppTypography.titleSmall,
            modifier = Modifier.weight(1f)
        )

        ElevatedButton(
            {
                showEditDialog = true
                haptic.performHapticFeedback(HapticFeedbackType.ToggleOn)
            },
            shape = CircleShape,
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                Icons.Outlined.Create,
                contentDescription = "Edit semester",
                tint = Color(StatusColor.GOOD.color(isDark)),
                modifier = Modifier.padding(6.dp)
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Box {
            IconButton(onClick = { showSemesterOptions = true }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Outlined.MoreVert, stringResource(R.string.terms_more_actions, semester.name))
            }
            DropdownMenu(expanded = showSemesterOptions, onDismissRequest = { showSemesterOptions = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.terms_delete_menu)) },
                    onClick = { showSemesterOptions = false; showDeleteAlert = true },
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Icon(
            imageVector = Icons.Default.KeyboardArrowDown,
            contentDescription = null,
            modifier = Modifier.rotate(rotationState.value)
        )
    }

    if (showDeleteAlert) AlertDialog(
        onDismissRequest = { showDeleteAlert = false },
        dismissButton = {
            TextButton({ showDeleteAlert = false }) {
                Text(
                    stringResource(R.string.bulk_go_back),
                    style = AppTypography.labelMedium,
                )
            }
        },
        confirmButton = {
            TextButton({
                onDelete(semester)
                showDeleteAlert = false
            }) {
                Text(
                    stringResource(R.string.terms_delete_permanently),
                    style = AppTypography.labelMedium,
                )
            }
        },
        title = {
            Text(
                stringResource(R.string.terms_delete_title, semester.name),
                style = AppTypography.titleMedium,
            )
        },
        text = {
            Text(
                stringResource(R.string.terms_delete_detail),
                style = AppTypography.bodyMedium,
            )
        })

    if (showEditDialog) {
        EditSemesterBottomSheet(
            semester = semester,
            onDismiss = { showEditDialog = false },
            onSave = {
                onEdit(it)
                showEditDialog = false
            }
        )
    }
}

@Composable
fun Dashboard(
    viewModel: DashboardViewModel = hiltViewModel(), navController: NavHostController
) {
    val startRollover: (UUID) -> Unit = { term ->
        navController.navigate("${Destinations.TERM_ROLLOVER.route}/$term") { launchSingleTop = true }
    }
    SemesterBrowser { showArchived ->
        if (showArchived) {
            val archived by viewModel.archivedState.collectAsStateWithLifecycle()
            ArchivedTerms(archived, viewModel::setSemesterArchived, startRollover)
        } else {
            ActiveDashboard(viewModel, navController, startRollover)
        }
    }
}

@Composable
private fun ActiveDashboard(
    viewModel: DashboardViewModel, navController: NavHostController, onRollover: (UUID) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var showAddSubjectDialog by remember { mutableStateOf(false) }
    var showAddSemesterDialog by remember { mutableStateOf(false) }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val schedulingChanges by viewModel.schedulingChanges.collectAsStateWithLifecycle()
    val schedulingFailures by viewModel.schedulingFailures.collectAsStateWithLifecycle()
    // Keep expansion choices outside Loading/Success so a new query does not clear them.
    var expanded by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var collapsed by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val listState = rememberLazyListState()
    val isAtTop by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (uiState) {
            DashboardState.Loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))

            is DashboardState.Error -> {
                Text(
                    "Something went wrong :(",
                    style = AppTypography.bodyMedium,
                    modifier = Modifier.align(Alignment.Center)
                )
                Text(
                    (uiState as DashboardState.Error).message,
                    style = AppTypography.bodyMedium,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            is DashboardState.Success -> {
                val semesters: List<SemesterWithSubjects> =
                    (uiState as DashboardState.Success).semesters
                
                LaunchedEffect(semesters) {
                    val newIds = semesters.map { it.semester.id.toString() }
                        .filterNot { it in expanded || it in collapsed }
                    if (newIds.isNotEmpty()) {
                        val firstId = semesters.first().semester.id.toString()
                        if (firstId in newIds) expanded = ArrayList(expanded + firstId)
                        collapsed = ArrayList(collapsed + newIds.filterNot { it == firstId })
                    }
                }

                if (semesters.isEmpty()) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            "No semesters yet.",
                            style = AppTypography.bodyMedium
                        )
                        TextButton(onClick = {
                            viewModel.addSemester(
                                Semester(
                                    name = "Semester 1",
                                    startDate = LocalDate.now(),
                                    endDate = null
                                )
                            )
                        }) {
                            Text("Create Semester 1")
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        semesters.forEach { semesterWithSubjects ->
                            val semester = semesterWithSubjects.semester
                            val id = semester.id.toString()
                            val isExpanded = id in expanded || (id !in collapsed && semester == semesters.first().semester)
                            item(key = "header_${semester.id}") {
                                SemesterHeader(
                                    semester = semester,
                                    expanded = isExpanded,
                                    onToggle = {
                                        if (isExpanded) {
                                            expanded = ArrayList(expanded - id)
                                            collapsed = ArrayList(collapsed + id)
                                        } else {
                                            collapsed = ArrayList(collapsed - id)
                                            expanded = ArrayList(expanded + id)
                                        }
                                    },
                                    onEdit = { viewModel.updateSemester(it) },
                                    onDelete = { viewModel.deleteSemester(it) })
                            }

                            if (isExpanded) {
                                item(key = "archive_${semester.id}") {
                                    Column(Modifier.padding(horizontal = 16.dp)) {
                                        SemesterArchiveAction(semester, viewModel::setSemesterArchived)
                                        if (semesterWithSubjects.subjects.any { it.name.isNotBlank() }) {
                                            TermRolloverAction(semester.id, onRollover)
                                        }
                                    }
                                }
                                if (semesterWithSubjects.subjects.isEmpty()) {
                                    item {
                                        Text(
                                            "No subjects in this semester.",
                                            style = AppTypography.bodySmall,
                                            modifier = Modifier.padding(start = 32.dp, top = 8.dp, bottom = 8.dp)
                                        )
                                    }
                                } else {
                                    items(
                                        items = semesterWithSubjects.subjects, key = { it.id }) { subject ->
                                        SubjectCard(
                                            modifier = Modifier.animateItem(),
                                            subject = subject,
                                            availableSemesters = semesters.map { it.semester },
                                            onClick = {
                                                navController.navigate("${Destinations.SUBJECT.route}/${it.id}") {
                                                    popUpTo(Destinations.TODAY.route) {
                                                        inclusive = false
                                                    }
                                                }
                                            },
                                            onEdit = { viewModel.editSubject(it) },
                                            schedulingUpdating = subject.id in schedulingChanges,
                                            schedulingFailed = subject.id in schedulingFailures,
                                            onSetSchedulingPaused = { viewModel.setSchedulingPaused(subject.id, it) },
                                            onDelete = { viewModel.deleteSubject(it) })
                                    }
                                }
                            }
                        }
                        item(key = "add_semester") {
                            TextButton(
                                onClick = { showAddSemesterDialog = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Add Semester", style = AppTypography.labelMedium)
                            }
                        }
                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }
                AnimatedVisibility(
                    visible = isAtTop,
                    enter = slideInHorizontally { it } + scaleIn(),
                    exit = slideOutHorizontally { it } + scaleOut(),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp)) {
                    FloatingActionButton(
                        onClick = {
                            showAddSubjectDialog = true
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        }, modifier = Modifier.align(Alignment.BottomEnd)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Add Subject",
                                style = AppTypography.labelMedium,
                            )
                        }
                    }
                }
                if (showAddSubjectDialog && semesters.isNotEmpty()) {
                    val newSubject = viewModel.newSubject(semesters.first().semester.id)
                    EditSubjectBottomSheet(
                        subject = newSubject,
                        onDismiss = { showAddSubjectDialog = false },
                        onSave = {
                            viewModel.addSubject(it)
                            showAddSubjectDialog = false
                        },
                        availableSemesters = semesters.map { it.semester })
                }
                if (showAddSemesterDialog) {
                    EditSemesterBottomSheet(
                        semester = viewModel.newSemester(),
                        onDismiss = { showAddSemesterDialog = false },
                        onSave = {
                            viewModel.addSemester(it)
                            showAddSemesterDialog = false
                        })
                }
            }
        }
    }
}

@Composable
internal fun TermRolloverAction(termId: UUID, onRollover: (UUID) -> Unit) {
    TextButton(onClick = { onRollover(termId) }) { Text(stringResource(R.string.rollover_action)) }
}
