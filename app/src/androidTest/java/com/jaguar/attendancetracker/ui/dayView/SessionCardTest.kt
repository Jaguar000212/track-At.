package com.jaguar.attendancetracker.ui.dayView

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.jaguar.attendancetracker.R
import com.jaguar.attendancetracker.backend.entities.AttendanceRecord
import com.jaguar.attendancetracker.backend.entities.Subject
import com.jaguar.attendancetracker.backend.enums.AttendanceStatus
import com.jaguar.attendancetracker.backend.enums.ClassType
import com.jaguar.attendancetracker.ui.components.SessionCard
import java.time.LocalDate
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SessionCardTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun regularCancellationAndExtraRemovalHaveDistinctConfirmation() {
        val date = LocalDate.of(2026, 11, 30)
        val subject = Subject(
            name = "Chemistry", semesterId = UUID.randomUUID(), startDate = date, isEnded = false,
            color = "BLUE", professor = null, roomNo = null, notes = null,
            totalClasses = 1, attendedClasses = 1,
        )
        val regular = AttendanceRecord(
            subjectId = subject.id, sessionId = null, date = date, status = null, classType = ClassType.REGULAR,
        )
        val regularStatus = mutableStateOf<AttendanceStatus?>(null)
        val extra = regular.copy(id = UUID.randomUUID(), classType = ClassType.EXTRA, status = AttendanceStatus.PRESENT)
        var regularActions = 0
        var extraActions = 0
        val context = compose.activity
        compose.setContent {
            Column {
                SessionCard(regular.copy(status = regularStatus.value), subject, onPresent = {}, onAbsent = {}, onCancel = { regularActions++ })
                SessionCard(extra, subject, onPresent = {}, onAbsent = {}, onCancel = { extraActions++ })
            }
        }
        val remove = context.getString(R.string.attendance_remove_extra)
        val detail = context.getString(R.string.attendance_remove_extra_detail)
        val more = context.getString(R.string.handset_actions_for, subject.name)
        fun openMenu(index: Int) {
            compose.onAllNodes(hasContentDescription(more))[index].performClick()
        }
        openMenu(0)
        compose.onNodeWithText(context.getString(R.string.attendance_cancel_regular)).performClick()
        compose.runOnIdle { assertEquals(1, regularActions); assertEquals(0, extraActions) }
        openMenu(1)
        compose.onNodeWithText(remove).performClick()
        compose.onNodeWithText(detail).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.attendance_keep_extra)).performClick()
        compose.runOnIdle { assertEquals(0, extraActions) }
        openMenu(1)
        compose.onNodeWithText(remove).performClick()
        // Scope the positive action to the dialog, not the button under it.
        compose.onNode(hasText(remove) and
            hasAnyAncestor(isDialog())).performClick()
        compose.runOnIdle {
            assertEquals(1, extraActions)
            regularStatus.value = AttendanceStatus.PRESENT
        }
        val regularLabel = context.getString(R.string.attendance_cancel_regular)
        openMenu(0)
        compose.onNodeWithText(regularLabel).performClick()
        compose.onNodeWithText(context.getString(R.string.attendance_cancel_marked_detail)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.attendance_keep_mark)).performClick()
        compose.runOnIdle { assertEquals(1, regularActions) }
        openMenu(0)
        compose.onNodeWithText(regularLabel).performClick()
        compose.onNode(hasText(regularLabel) and hasAnyAncestor(isDialog())).performClick()
        compose.runOnIdle { assertEquals(2, regularActions) }
    }
    @Test fun moveActionOnlyAppearsForAnUnmarkedScheduledClass() {
        val date = LocalDate.of(2026, 12, 7)
        val subject = Subject(name = "Networks", semesterId = UUID.randomUUID(), startDate = date, isEnded = false,
            color = "BLUE", professor = null, roomNo = null, notes = null)
        val unmarked = AttendanceRecord(subjectId = subject.id, sessionId = UUID.randomUUID(),
            date = date, status = null, classType = ClassType.REGULAR)
        val shown = mutableStateOf(unmarked)
        var requested = 0
        val label = compose.activity.getString(R.string.class_move_action)
        compose.setContent {
            SessionCard(shown.value, subject, onPresent = {}, onAbsent = {}, onCancel = {}, onMove = { requested++ })
        }
        val menu = compose.activity.getString(R.string.handset_actions_for, subject.name)
        val cancel = compose.activity.getString(R.string.attendance_cancel_regular)
        val remove = compose.activity.getString(R.string.attendance_remove_extra)
        fun assertMoveHidden(closeBy: String) {
            compose.onNodeWithContentDescription(menu).performClick()
            compose.onNodeWithText(label).assertDoesNotExist()
            // Change the menu's owning item only after it is closed.
            compose.onNodeWithText(closeBy).performClick()
        }
        compose.onNodeWithContentDescription(menu).performClick()
        compose.onNodeWithText(label).assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1, requested); shown.value = unmarked.copy(status = AttendanceStatus.PRESENT) }
        assertMoveHidden(cancel)
        compose.onNodeWithText(compose.activity.getString(R.string.attendance_keep_mark)).performClick()
        compose.runOnIdle { shown.value = unmarked.copy(classType = ClassType.EXTRA, sessionId = null) }
        assertMoveHidden(remove)
        compose.onNodeWithText(compose.activity.getString(R.string.attendance_keep_extra)).performClick()
        compose.runOnIdle { shown.value = unmarked.copy(rescheduledFrom = date.minusDays(1)) }
        assertMoveHidden(cancel)
    }
}
