package com.jaguar.attendancetracker.navigation

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import com.jaguar.attendancetracker.ui.agenda.AgendaKind
import com.jaguar.attendancetracker.ui.agenda.AgendaScreen
import com.jaguar.attendancetracker.ui.board.BoardScreen
import com.jaguar.attendancetracker.ui.components.PlannerReadingWidth
import com.jaguar.attendancetracker.ui.components.PlannerSemesterScope
import com.jaguar.attendancetracker.ui.dashboard.Dashboard
import com.jaguar.attendancetracker.ui.dayView.DayView
import com.jaguar.attendancetracker.ui.exams.ExamsScreen
import com.jaguar.attendancetracker.ui.grades.GradesScreen
import com.jaguar.attendancetracker.ui.helpPage.HelpPage
import com.jaguar.attendancetracker.ui.imExport.ImExport
import com.jaguar.attendancetracker.ui.imExport.PlannerBackupScreen
import com.jaguar.attendancetracker.ui.insights.InsightsScreen
import com.jaguar.attendancetracker.ui.leave.LeaveScreen
import com.jaguar.attendancetracker.ui.quickAttendance.QuickAttendanceHost
import com.jaguar.attendancetracker.ui.rollover.RolloverScreen
import com.jaguar.attendancetracker.ui.scheduleView.ScheduleView
import com.jaguar.attendancetracker.ui.subject.Subject
import com.jaguar.attendancetracker.ui.timetableImport.TimetableStarterScreen
import com.jaguar.attendancetracker.ui.today.Today
import java.util.UUID

private val topLevelRoutes = Destinations.entries.filter { it.showInDrawer }.map { it.route }.toSet()
private fun isTabSwitch(from: String?, to: String?): Boolean =
    from != null && to != null && from in topLevelRoutes && to in topLevelRoutes

@Composable
internal fun Navigation(
    navController: NavHostController,
    modifier: Modifier,
    quickCaptureEntry: NavBackStackEntry? = null,
    onQuickCaptureHandled: (NavBackStackEntry) -> Unit = {},
    sharedCapture: Pair<NavBackStackEntry, SharedBoardDraft>? = null,
    onSharedCaptureHandled: (NavBackStackEntry) -> Unit = {},
    examReminderEntry: Pair<NavBackStackEntry, UUID>? = null,
    onExamReminderHandled: (NavBackStackEntry) -> Unit = {},
) {
    // NavHost remembers the graph builder. Its destination must observe updated request
    // state rather than closing over the request value from graph construction.
    val latestReminder = rememberUpdatedState(examReminderEntry)
    val latestReminderHandled = rememberUpdatedState(onExamReminderHandled)
    val latestSharedCapture = rememberUpdatedState(sharedCapture)
    val latestSharedHandled = rememberUpdatedState(onSharedCaptureHandled)
    val latestCapture = rememberUpdatedState(quickCaptureEntry)
    val latestHandled = rememberUpdatedState(onQuickCaptureHandled)
    var entryAction by remember { mutableStateOf<Pair<NavBackStackEntry, PlannerEntryRequest>?>(null) }
    val visibleEntry by navController.currentBackStackEntryAsState()
    LaunchedEffect(visibleEntry) {
        if (entryAction?.first != navController.currentBackStackEntry) entryAction = null
    }
    fun openWithAction(destination: Destinations, action: PlannerEntryRequest = PlannerEntryRequest()) {
        navController.navigate(destination.route) { launchSingleTop = true }
        val entry = navController.currentBackStackEntry
        if (entry != null && entry.destination.route == destination.route) entryAction = entry to action
    }
    fun requestFor(entry: NavBackStackEntry) =
        entryAction?.takeIf { it.first == entry && visibleEntry == entry }?.second
    fun consume(entry: NavBackStackEntry) {
        if (entryAction?.first == entry) entryAction = null
    }

    val todayListState = rememberLazyListState()
    val forward = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    val motionDirection = rememberUpdatedState(forward)
    val showScope = when (visibleEntry?.destination?.route) {
        Destinations.TODAY.route, Destinations.DAYVIEW.route, Destinations.SCHEDULE.route,
        Destinations.AGENDA.route, Destinations.EXAMS.route -> true
        else -> false
    }

    PlannerSemesterScope(showScope, modifier) { hostModifier ->
        NavHost(
            navController = navController,
            startDestination = Destinations.TODAY.route,
            modifier = hostModifier,
            enterTransition = {
                val fade = fadeIn(tween(if (isTabSwitch(initialState.destination.route, targetState.destination.route)) 180 else 220))
                if (isTabSwitch(initialState.destination.route, targetState.destination.route)) fade
                else fade + slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { it / 7 * motionDirection.value }
            },
            exitTransition = {
                val fade = fadeOut(tween(150))
                if (isTabSwitch(initialState.destination.route, targetState.destination.route)) fade
                else fade + slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { -it / 12 * motionDirection.value }
            },
            popEnterTransition = {
                val fade = fadeIn(tween(200))
                if (isTabSwitch(initialState.destination.route, targetState.destination.route)) fade
                else fade + slideInHorizontally(tween(230, easing = FastOutSlowInEasing)) { -it / 12 * motionDirection.value }
            },
            popExitTransition = {
                val fade = fadeOut(tween(150))
                if (isTabSwitch(initialState.destination.route, targetState.destination.route)) fade
                else fade + slideOutHorizontally(tween(190, easing = FastOutSlowInEasing)) { it / 7 * motionDirection.value }
            },
        ) {
            composable(Destinations.TODAY.route) {
                QuickAttendanceHost(
                    onAddSubject = { navController.navigate(Destinations.DASHBOARD.route) { launchSingleTop = true } },
                    onImportTimetable = { navController.navigate(Destinations.TIMETABLE_IMPORT.route) { launchSingleTop = true } },
                ) { openQuickClass ->
                    Today(
                        listState = todayListState,
                        addTask = { openWithAction(Destinations.BOARD) },
                        addExam = { openWithAction(Destinations.EXAMS) },
                        logClass = openQuickClass,
                        openBoard = { navController.navigate(Destinations.BOARD.route) { launchSingleTop = true } },
                        openAgenda = { navController.navigate(Destinations.AGENDA.route) { launchSingleTop = true } },
                        openDayView = {
                            // The Today shortcut opens today's date rather than restoring a historical tab.
                            navController.navigate(Destinations.DAYVIEW.route) { launchSingleTop = true }
                        },
                        openInsights = {
                            navController.navigate(Destinations.INSIGHTS.route) { launchSingleTop = true }
                        },
                        openLeave = {
                            navController.navigate(Destinations.LEAVE.route) { launchSingleTop = true }
                        },
                        openExams = {
                            navController.navigate(Destinations.EXAMS.route) { launchSingleTop = true }
                        },
                        openDashboard = {
                            navController.navigate(Destinations.DASHBOARD.route) { launchSingleTop = true }
                        },
                    )
                }
            }
            composable(Destinations.AGENDA.route) {
                AgendaScreen(onBack = { navController.popBackStack() }, onOpenItem = { item ->
                    val target = if (item.kind == AgendaKind.TASK) Destinations.BOARD else Destinations.EXAMS
                    openWithAction(target, PlannerEntryRequest(item.id))
                })
            }
            composable(Destinations.INSIGHTS.route) {
                InsightsScreen(onOpenGrades = {
                    navController.navigate(Destinations.GRADES.route) { launchSingleTop = true }
                })
            }
            composable(Destinations.GRADES.route) { GradesScreen() }
            composable(Destinations.LEAVE.route) { LeaveScreen() }
            composable(Destinations.EXAMS.route) { entry ->
                ExamsScreen(
                    entryRequest = requestFor(entry),
                    onEntryHandled = { consume(entry) },
                    reminderExamId = latestReminder.value?.takeIf { it.first == entry && visibleEntry == entry }?.second,
                    onReminderExamHandled = { latestReminderHandled.value(entry) },
                )
            }
            composable(Destinations.BOARD.route) { entry ->
                val current = navController.currentBackStackEntryAsState().value
                BoardScreen(
                    entryRequest = requestFor(entry),
                    onEntryHandled = { consume(entry) },
                    quickCapture = latestCapture.value == entry && current == entry,
                    onQuickCaptureHandled = { latestHandled.value(entry) },
                    sharedDraft = latestSharedCapture.value?.takeIf { it.first == entry && current == entry }?.second,
                    onSharedDraftHandled = { latestSharedHandled.value(entry) },
                )
            }
            composable(Destinations.DASHBOARD.route) {
                PlannerReadingWidth { Dashboard(navController = navController) }
            }
            composable(
                "${Destinations.TERM_ROLLOVER.route}/{termId}",
                arguments = listOf(navArgument("termId") { type = NavType.StringType }),
            ) { PlannerReadingWidth { RolloverScreen(onDone = { navController.popBackStack() }) } }
            composable(Destinations.DAYVIEW.route) { entry ->
                PlannerReadingWidth {
                    DayView(openManualEntry = requestFor(entry) != null, onManualEntryHandled = { consume(entry) },
                        onAddSubject = { navController.navigate(Destinations.DASHBOARD.route) { launchSingleTop = true } })
                }
            }
            composable(Destinations.SCHEDULE.route) {
                PlannerReadingWidth {
                    ScheduleView(onImportTimetable = {
                        navController.navigate(Destinations.TIMETABLE_IMPORT.route) { launchSingleTop = true }
                    })
                }
            }
            composable(Destinations.TIMETABLE_IMPORT.route) {
                TimetableStarterScreen(onCreateTerm = {
                    navController.navigate(Destinations.DASHBOARD.route) { launchSingleTop = true }
                })
            }
            composable(
                "${Destinations.SUBJECT.route}/{subjectId}", arguments = listOf(
                    navArgument("subjectId") { type = NavType.StringType })
            ) {
                PlannerReadingWidth { Subject() }
            }
            composable(Destinations.IM_EXPORT.route) {
                PlannerReadingWidth {
                    ImExport(openPlannerBackup = { navController.navigate(Destinations.PLANNER_BACKUP.route) {
                        launchSingleTop = true
                    } })
                }
            }
            composable(Destinations.PLANNER_BACKUP.route) {
                PlannerBackupScreen()
            }
            composable(Destinations.HELP.route) {
                PlannerReadingWidth { HelpPage() }
            }
        }
    }
}
