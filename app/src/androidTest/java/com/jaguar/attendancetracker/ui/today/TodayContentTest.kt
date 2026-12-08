package com.jaguar.attendancetracker.ui.today

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.platform.app.InstrumentationRegistry
import androidx.room.Room
import com.jaguar.attendancetracker.backend.AttendanceDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import com.jaguar.attendancetracker.R
import com.jaguar.attendancetracker.backend.entities.BoardItem
import com.jaguar.attendancetracker.backend.entities.Exam
import com.jaguar.attendancetracker.ui.agenda.AgendaContent
import com.jaguar.attendancetracker.ui.agenda.AgendaState
import com.jaguar.attendancetracker.ui.agenda.projectAgenda
import com.jaguar.attendancetracker.ui.theme.UITheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class TodayContentTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun emptyTodayOffersAttendanceExamsAndSubjectDashboardWithoutTimetable() {
        var attendanceOpens = 0
        var dashboardOpens = 0
        var examsOpens = 0
        var leaveOpens = 0
        var insightsOpens = 0
        var agendaOpens = 0
        compose.setContent {
            UITheme {
                TodayContent(
                    TodayState.Ready(LocalDate.of(2026, 11, 20), emptyList(), emptyList()),
                    openDayView = { attendanceOpens++ },
                    openDashboard = { dashboardOpens++ },
                    openExams = { examsOpens++ },
                    openLeave = { leaveOpens++ },
                    openInsights = { insightsOpens++ },
                    openAgenda = { agendaOpens++ },
                )
            }
        }
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        val list = compose.onNodeWithTag("today-list")
        val empty = resources.getString(R.string.today_empty)
        list.performScrollToNode(hasText(empty))
        compose.onNodeWithText(empty).assertIsDisplayed()
        for (id in listOf(R.string.today_open_day_view, R.string.today_open_dashboard, R.string.exams_title,
            R.string.leave_title, R.string.insights_title, R.string.agenda_title)) {
            val text = resources.getString(id)
            list.performScrollToNode(hasText(text))
            compose.onNodeWithText(text).performClick()
        }
        compose.runOnIdle {
            assertEquals(1, attendanceOpens)
            assertEquals(1, dashboardOpens)
            assertEquals(1, examsOpens)
            assertEquals(1, leaveOpens)
            assertEquals(1, insightsOpens)
            assertEquals(1, agendaOpens)
        }
    }

    @Test
    fun agendaUsesSavedCalendarDatesAndKeepsUndatedItemsSeparate() {
        val today = LocalDate.of(2026, 11, 18)
        val tomorrow = today.plusDays(1)
        val agenda = projectAgenda(
            listOf(BoardItem(title = "Read chapter", dueDate = today),
                BoardItem(title = "This is complete", dueDate = today, isDone = true)),
            listOf(Exam(title = "Exam without date"), Exam(title = "Tomorrow’s exam", date = tomorrow)),
        )
        var opened: String? = null
        compose.setContent { UITheme {
            AgendaContent(AgendaState.Ready(agenda), today, onBack = {}, onOpenItem = { opened = it.title })
        } }
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        val list = compose.onNodeWithTag("agenda-list")
        list.performScrollToNode(hasText("Read chapter"))
        compose.onNodeWithText("Read chapter").assertIsDisplayed()
        compose.onNodeWithText("This is complete").assertDoesNotExist()
        list.performScrollToNode(hasText("Exam without date"))
        compose.onNodeWithText("Exam without date").assertIsDisplayed()
        list.performScrollToNode(androidx.compose.ui.test.hasTestTag("agenda-day-$tomorrow"))
        compose.onNodeWithTag("agenda-day-$tomorrow").performClick().assertIsSelected()
        list.performScrollToNode(hasText("Tomorrow’s exam"))
        compose.onNodeWithText("Tomorrow’s exam").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals("Tomorrow’s exam", opened) }
        list.performScrollToNode(hasText(resources.getString(R.string.agenda_next_week)))
        compose.onNodeWithText(resources.getString(R.string.agenda_next_week)).performClick()
        list.performScrollToNode(hasText(resources.getString(R.string.agenda_day_empty)))
        compose.onNodeWithText(resources.getString(R.string.agenda_day_empty)).assertIsDisplayed()
        list.performScrollToNode(hasText(resources.getString(R.string.agenda_jump_today)))
        compose.onNodeWithText(resources.getString(R.string.agenda_jump_today)).performClick()
        compose.onNodeWithTag("agenda-day-$today").assertIsSelected()
    }

    @Test
    fun dailyBriefLinksToDueTaskAndExamWithoutTimetable() {
        val today = LocalDate.of(2026, 11, 20)
        val task = BoardItem(title = "Return book", dueDate = today.minusDays(1))
        val exam = Exam(title = "Physics quiz", date = today.plusDays(2))
        var boardOpens = 0
        var examOpens = 0
        compose.setContent {
            UITheme {
                TodayContent(
                    TodayState.Ready(today, emptyList(), emptyList()),
                    openDayView = {}, openDashboard = {}, openExams = { examOpens++ },
                    openLeave = {}, openInsights = {}, openAgenda = {}, openBoard = { boardOpens++ },
                    planning = TodayPlanning.Ready(today, task, exam),
                )
            }
        }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText(task.title))
        compose.onNodeWithText(task.title).assertIsDisplayed()
        val boardAction = context.getString(R.string.today_brief_open_board)
        list.performScrollToNode(hasText(boardAction))
        compose.onNodeWithText(boardAction).performClick()
        list.performScrollToNode(hasText(exam.title))
        compose.onNodeWithText(exam.title).assertIsDisplayed()
        val examAction = context.getString(R.string.today_brief_open_exams)
        list.performScrollToNode(hasText(examAction))
        compose.onNodeWithText(examAction).performClick()
        compose.runOnIdle {
            assertEquals(1, boardOpens)
            assertEquals(1, examOpens)
        }
    }

    @Test
    fun dailyBriefReadsOnlyOpenDueTasksAndUpcomingDatedExams() = runBlocking {
        val today = LocalDate.of(2026, 11, 20)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AttendanceDatabase::class.java).build()
        try {
            val taskDao = db.boardItemDao()
            val examDao = db.examDao()
            assertEquals(null, taskDao.observeDueTask(today).first())
            assertEquals(null, examDao.observeUpcomingExam(today).first())
            val overdue = BoardItem(title = "Open overdue", dueDate = today.minusDays(1))
            val next = Exam(title = "Next", date = today)
            listOf(overdue, BoardItem(title = "Undated"), BoardItem(title = "Future", dueDate = today.plusDays(1)),
                BoardItem(title = "Done", dueDate = today.minusDays(2), isDone = true)).forEach { taskDao.insert(it) }
            listOf(next, Exam(title = "Undated"), Exam(title = "Past", date = today.minusDays(1)),
                Exam(title = "Later", date = today.plusDays(1))).forEach { examDao.insert(it) }
            assertEquals(overdue, taskDao.observeDueTask(today).first())
            assertEquals(next, examDao.observeUpcomingExam(today).first())
            taskDao.setDone(overdue.id, true)
            assertEquals(null, taskDao.observeDueTask(today).first())
        } finally {
            db.close()
        }
    }

    @Test
    fun upcomingExamChoosesAfterApplyingSemesterScope() = runBlocking {
        val today = LocalDate.of(2026, 11, 20)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AttendanceDatabase::class.java).build()
        try {
            val a = com.jaguar.attendancetracker.backend.entities.Semester(name = "A", startDate = today, endDate = null)
            val b = a.copy(id = java.util.UUID.randomUUID(), name = "B")
            db.plannerRestoreDao().insertSemesters(listOf(a, b))
            val soon = Exam(title = "Earlier", date = today, semesterId = b.id)
            val match = Exam(title = "Selected", date = today.plusDays(1), semesterId = a.id)
            val global = Exam(title = "Unlinked", date = today.plusDays(2))
            val dao = db.examDao()
            listOf(soon, match, global).forEach { dao.insert(it) }
            assertEquals(soon, dao.observeUpcomingExam(today).first())
            assertEquals(match, dao.observeUpcomingExam(today, a.id).first())
            assertEquals(global, dao.observeUpcomingExam(today.plusDays(2), a.id).first())
        } finally {
            db.close()
        }
    }

    @Test fun todayQuickAddOffersTaskExamAndManualClassWithoutTimetable() {
        var task = 0
        var exam = 0
        var manual = 0
        compose.setContent { UITheme {
            TodayContent(TodayState.Ready(LocalDate.of(2026, 11, 20), emptyList(), emptyList()),
                openDayView = {}, openDashboard = {}, openExams = {}, openLeave = {},
                openInsights = {}, openAgenda = {}, addTask = { task++ },
                addExam = { exam++ }, logClass = { manual++ })
        } }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val list = compose.onNodeWithTag("today-list")
        val logClassTitle = context.getString(R.string.today_log_class)
        compose.onAllNodes(hasText(logClassTitle)).assertCountEquals(1)
        compose.onNodeWithText(logClassTitle).assertIsDisplayed().performClick()
        for (id in listOf(R.string.board_add, R.string.exams_add)) {
            val title = context.getString(id)
            list.performScrollToNode(hasText(title))
            compose.onNodeWithText(title).performClick()
        }
        compose.runOnIdle { assertEquals(listOf(1, 1, 1), listOf(task, exam, manual)) }
    }

    @Test fun todayQuickActionsRemainReachableInRtlAtLargeText() {
        var actions = 0
        val state = TodayState.Ready(LocalDate.of(2026, 11, 20), emptyList(), emptyList())
        val go: () -> Unit = { actions++ }
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(
                LocalDensity provides Density(density, fontScale = 2f),
                LocalLayoutDirection provides LayoutDirection.Rtl,
            ) {
                UITheme(darkTheme = true) {
                    TodayContent(state, go, go, go, go, go, go, addTask = go, addExam = go, logClass = go)
                }
            }
        }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val list = compose.onNodeWithTag("today-list")
        for (id in listOf(R.string.today_open_day_view, R.string.board_add, R.string.exams_add,
            R.string.today_log_class, R.string.today_open_dashboard, R.string.insights_title)) {
            val label = context.getString(id)
            list.performScrollToNode(hasText(label))
            compose.onNodeWithText(label).assertIsDisplayed().performClick()
        }
        compose.runOnIdle { assertEquals(6, actions) }
    }
}
