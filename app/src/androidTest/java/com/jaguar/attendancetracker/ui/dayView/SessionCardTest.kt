package com.jaguar.attendancetracker.ui.dayView

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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
        val extra = regular.copy(id = UUID.randomUUID(), classType = ClassType.EXTRA, status = AttendanceStatus.PRESENT)
        var regularActions = 0
        var extraActions = 0
        val context = compose.activity
        compose.setContent {
            Column {
                SessionCard(regular, subject, onPresent = {}, onAbsent = {}, onCancel = { regularActions++ })
                SessionCard(extra, subject, onPresent = {}, onAbsent = {}, onCancel = { extraActions++ })
            }
        }
        val remove = context.getString(R.string.attendance_remove_extra)
        val detail = context.getString(R.string.attendance_remove_extra_detail)
        compose.onNodeWithText(context.getString(R.string.attendance_cancel_regular)).performClick()
        compose.runOnIdle { assertEquals(1, regularActions); assertEquals(0, extraActions) }
        compose.onNodeWithText(remove).performClick()
        compose.onNodeWithText(detail).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.attendance_keep_extra)).performClick()
        compose.runOnIdle { assertEquals(0, extraActions) }
        compose.onNodeWithText(remove).performClick()
        // Scope the positive action to the dialog, not the button under it.
        compose.onNode(hasText(remove) and
            hasAnyAncestor(isDialog())).performClick()
        compose.runOnIdle { assertEquals(1, extraActions) }
    }
}
