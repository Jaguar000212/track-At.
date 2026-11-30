package com.jaguar.attendancetracker.ui.board

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.jaguar.attendancetracker.R
import com.jaguar.attendancetracker.backend.AttendanceDatabase
import com.jaguar.attendancetracker.backend.entities.BoardItem
import com.jaguar.attendancetracker.backend.entities.BoardChecklistItem
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class BoardScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun titleOnlyTaskCanBeEditedCompletedAndReopened() {
        val items = mutableStateOf<List<BoardItem>>(emptyList())
        compose.setContent {
            MaterialTheme {
                BoardContent(BoardState.Ready(items.value), saveTask = { id, title, dueDate ->
                    items.value = if (id == null) listOf(BoardItem(title = title, dueDate = dueDate))
                    else items.value.map { if (it.id == id) it.copy(title = title, dueDate = dueDate) else it }
                    true
                }, changeDone = { id, done ->
                    items.value = items.value.map { if (it.id == id) it.copy(isDone = done) else it }
                    true
                })
            }
        }
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        val add = resources.getString(R.string.board_add)
        val save = resources.getString(R.string.board_save)
        val original = "Submit assignment"
        val edited = "Submit history assignment"
        compose.onNodeWithText(resources.getString(R.string.board_open_empty)).assertIsDisplayed()
        compose.onNodeWithText(add).performClick()
        compose.onNodeWithText(save).assertIsNotEnabled()
        compose.onNode(hasSetTextAction()).performTextInput(original)
        compose.onNodeWithText(save).performClick()
        compose.onNodeWithText(original).assertIsDisplayed()

        compose.onNodeWithContentDescription(resources.getString(R.string.board_edit_named, original)).performClick()
        compose.onNode(hasSetTextAction()).performTextClearance()
        compose.onNode(hasSetTextAction()).performTextInput(edited)
        compose.onNodeWithText(save).performClick()
        compose.onNodeWithText(edited).assertIsDisplayed()

        compose.onNodeWithContentDescription(resources.getString(R.string.board_complete_named, edited)).performClick()
        compose.onNodeWithText(resources.getString(R.string.board_open_empty)).assertIsDisplayed()
        compose.onNodeWithText(resources.getString(R.string.board_done_tasks)).performClick()
        compose.onNodeWithContentDescription(resources.getString(R.string.board_reopen_named, edited)).performClick()
        compose.onNodeWithText(resources.getString(R.string.board_done_empty)).assertIsDisplayed()
        compose.onNodeWithText(resources.getString(R.string.board_open_tasks)).performClick()
        compose.onNodeWithText(edited).assertIsDisplayed()
    }
    @Test fun quickPinCancelDoesNotWriteAndExplicitSaveMakesOneUndatedBoardTask() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AttendanceDatabase::class.java).build()
        val model = BoardViewModel(db)
        val capture = mutableStateOf(true)
        try {
            compose.setContent {
                MaterialTheme {
                    BoardContent(
                        BoardState.Ready(emptyList()), model::save, model::setDone,
                        quickCapture = capture.value, onQuickCaptureHandled = { capture.value = false },
                    )
                }
            }
            val title = context.getString(R.string.quick_pin_composer_title)
            val save = context.getString(R.string.board_save)
            compose.onNodeWithText(title).assertIsDisplayed()
            compose.onNodeWithText(save).assertIsNotEnabled()
            compose.onNode(hasSetTextAction()).performTextInput("Canceled capture")
            compose.onNodeWithText(context.getString(R.string.board_cancel)).performClick()
            compose.onNodeWithText(title).assertDoesNotExist()
            val receipt = context.getString(R.string.board_quick_pin_saved)
            compose.onNodeWithText(receipt).assertDoesNotExist()
            assertTrue(runBlocking { db.plannerRestoreDao().board() }.isEmpty())

            compose.runOnIdle { capture.value = true }
            compose.onNodeWithText(title).assertIsDisplayed()
            compose.onNode(hasSetTextAction()).performTextInput("Saved capture")
            compose.onNodeWithText(save).performClick()
            compose.waitUntil(timeoutMillis = 5000) { runBlocking { db.plannerRestoreDao().board() }.isNotEmpty() }
            val stored = runBlocking { db.plannerRestoreDao().board() }.single()
            assertEquals("Saved capture", stored.title)
            assertNull(stored.dueDate)
            compose.waitUntil(timeoutMillis = 5000) {
                compose.onAllNodes(hasText(receipt)).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText(receipt).assertIsDisplayed()
            compose.onNodeWithText(context.getString(R.string.board_quick_pin_dismiss)).performClick()
            compose.onNodeWithText(receipt).assertDoesNotExist()
        } finally { db.close() }
    }
    @Test fun boardDueLabelsUseLocalDateAndDoNotCallCompletedTasksOverdue() {
        val today = LocalDate.of(2026, 11, 30)
        val due = today.minusDays(1)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val formatted = due.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
        val items = listOf(
            BoardItem(title = "Late task", dueDate = due),
            BoardItem(title = "Today task", dueDate = today),
            BoardItem(title = "Completed task", dueDate = due, isDone = true),
        )
        compose.setContent {
            MaterialTheme {
                BoardContent(BoardState.Ready(items), saveTask = { _, _, _ -> false },
                    changeDone = { _, _ -> false }, today = today)
            }
        }
        val list = compose.onNodeWithTag("board-list")
        val overdue = context.getString(R.string.board_overdue_on, formatted)
        val dueToday = context.getString(R.string.board_due_today,
            today.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)))
        list.performScrollToNode(hasText(overdue))
        compose.onNodeWithText(overdue).assertIsDisplayed()
        list.performScrollToNode(hasText(dueToday))
        compose.onNodeWithText(dueToday).assertIsDisplayed()
        val doneFilter = context.getString(R.string.board_done_tasks)
        list.performScrollToNode(hasText(doneFilter))
        compose.onNodeWithText(doneFilter).performClick()
        val completedDue = context.getString(R.string.board_due_display, formatted)
        list.performScrollToNode(hasText(completedDue))
        compose.onNodeWithText(completedDue).assertIsDisplayed()
        compose.onNodeWithText(overdue).assertDoesNotExist()
    }

    @Test fun boardPinsAndEditsChecklistWithoutChangingTaskCompletion() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AttendanceDatabase::class.java).build()
        val task = BoardItem(title = "Briefing")
        val sooner = BoardItem(title = "Sooner", dueDate = LocalDate.of(2026, 12, 1))
        val imported = BoardChecklistItem(boardItemId = task.id, position = Int.MAX_VALUE, text = "Imported step")
        val model = BoardViewModel(db)
        try {
            runBlocking {
                db.plannerRestoreDao().insertBoard(listOf(task, sooner))
                db.plannerRestoreDao().insertBoardChecklist(listOf(imported))
            }
            val portable = BoardPortabilityActions(model::setPinned, model::observeChecklist,
                model::saveChecklist, model::setChecklistDone)
            compose.setContent {
                val board by model.state.collectAsStateWithLifecycle()
                MaterialTheme { BoardContent(board, model::save, model::setDone, portability = portable) }
            }
            val pin = context.getString(R.string.board_pin_named, task.title)
            compose.waitUntil(timeoutMillis = 5000) {
                compose.onAllNodesWithContentDescription(context.getString(R.string.board_pin_named, sooner.title))
                    .fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("board-list").performScrollToNode(hasContentDescription(pin))
            compose.onNodeWithContentDescription(pin).performClick()
            compose.waitUntil(timeoutMillis = 5000) {
                runBlocking { db.plannerRestoreDao().board().single { it.id == task.id }.isPinned }
            }
            val unpin = context.getString(R.string.board_unpin_named, task.title)
            val openChecklist = context.getString(R.string.board_checklist_named, task.title)
            val list = compose.onNodeWithTag("board-list")
            list.performScrollToNode(hasContentDescription(unpin))
            compose.onNodeWithContentDescription(unpin).assertIsDisplayed()
            val initialProgress = context.getString(R.string.board_checklist_progress, 0, 1)
            list.performScrollToNode(hasText(initialProgress))
            compose.onNodeWithText(initialProgress).assertIsDisplayed()
            list.performScrollToNode(hasContentDescription(openChecklist))
            compose.onNodeWithContentDescription(openChecklist).assertIsDisplayed()
                .performSemanticsAction(SemanticsActions.OnClick)
            compose.onNodeWithTag("board-checklist-dialog").assertIsDisplayed()
            compose.waitUntil(timeoutMillis = 5000) { compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
            compose.onNode(hasSetTextAction()).performTextInput("Second step")
            compose.onNodeWithText(context.getString(R.string.board_checklist_add)).performClick()
            val edit = context.getString(R.string.board_checklist_edit_named, "Second step")
            compose.waitUntil(timeoutMillis = 5000) {
                runBlocking { db.boardItemDao().checklistItems(task.id).size == 2 }
            }
            compose.onNodeWithTag("board-checklist-items").performScrollToNode(hasContentDescription(edit))
            compose.onNodeWithContentDescription(edit).performSemanticsAction(SemanticsActions.OnClick)
            compose.onNode(hasSetTextAction()).performTextClearance()
            compose.onNode(hasSetTextAction()).performTextInput("Edited step")
            compose.onNodeWithText(context.getString(R.string.board_checklist_save)).performClick()
            val checked = context.getString(R.string.board_checklist_mark_named, "Edited step")
            compose.waitUntil(timeoutMillis = 5000) {
                runBlocking { db.boardItemDao().checklistItems(task.id).last().text == "Edited step" }
            }
            compose.onNodeWithTag("board-checklist-items").performScrollToNode(hasContentDescription(checked))
            compose.onNodeWithContentDescription(checked).performSemanticsAction(SemanticsActions.OnClick)
            compose.waitUntil(timeoutMillis = 5000) {
                runBlocking { db.boardItemDao().checklistItems(task.id).last().isDone }
            }
            val cards = runBlocking { db.boardItemDao().observeCards().first() }
            val card = cards.single { it.item.id == task.id }
            assertEquals(1, card.checklistDone)
            assertEquals(2, card.checklistTotal)
            assertEquals(0, cards.single { it.item.id == sooner.id }.checklistTotal)
            val rows = runBlocking { db.boardItemDao().checklistItems(task.id) }
            assertEquals(imported.copy(position = 0), rows.first())
            assertEquals(listOf(0, 1), rows.map { it.position })
            assertEquals("Edited step", rows.last().text)
            val persisted = runBlocking { db.plannerRestoreDao().board().single { it.id == task.id } }
            assertTrue(persisted.isPinned)
            assertFalse(persisted.isDone)
        } finally { db.close() }
    }
}
