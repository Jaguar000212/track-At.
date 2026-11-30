package com.jaguar.attendancetracker.ui.imExport

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import com.jaguar.attendancetracker.R
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PlannerBackupContentTest {
    @get:Rule val compose = createComposeRule()

    @Test fun previewRequiresApplyAndNoChangePreviewCannotApply() {
        val withChanges = PlannerBackupState.Review(listOf(PlannerBackupCounts(
            R.string.exams_title, insert = 1, identical = 2, conflict = 3, blocked = 4,
        ), PlannerBackupCounts(
            R.string.board_checklist_title, insert = 2, identical = 1, conflict = 0, blocked = 1,
        )), includesExams = true, includesBoardDetails = true)
        val state = mutableStateOf<PlannerBackupState>(withChanges)
        var applies = 0
        var discards = 0
        compose.setContent {
            MaterialTheme {
                PlannerBackupContent(
                    state.value, save = {}, open = {},
                    discard = { discards++; state.value = PlannerBackupState.Idle },
                    apply = { applies++; state.value = PlannerBackupState.Idle },
                )
            }
        }
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        val apply = resources.getString(R.string.planner_backup_apply)
        val cancel = resources.getString(R.string.planner_backup_cancel)
        val preview = resources.getString(R.string.planner_backup_preview)
        compose.onNodeWithText(preview).assertIsDisplayed()
        compose.onNodeWithText(resources.getString(R.string.planner_backup_row,
            resources.getString(R.string.exams_title), 1, 2, 3, 4)).assertIsDisplayed()
        compose.onNodeWithText(resources.getString(R.string.planner_backup_row,
            resources.getString(R.string.board_checklist_title), 2, 1, 0, 1)).assertIsDisplayed()
        compose.onNodeWithText(resources.getString(R.string.planner_backup_no_exam_section)).assertDoesNotExist()
        compose.onNodeWithText(resources.getString(R.string.planner_backup_no_board_details)).assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, applies) }
        compose.onNodeWithText(cancel).performClick()
        compose.runOnIdle {
            assertEquals(1, discards)
            assertEquals(0, applies)
            state.value = withChanges
        }
        compose.onNodeWithText(apply).performClick()
        compose.runOnIdle {
            assertEquals(1, applies)
            state.value = PlannerBackupState.Review(emptyList(), includesExams = false)
        }
        compose.onNodeWithText(resources.getString(R.string.planner_backup_close)).assertIsDisplayed()
        compose.onNodeWithText(apply).assertDoesNotExist()
        compose.onNodeWithText(resources.getString(R.string.planner_backup_no_exam_section)).assertIsDisplayed()
        compose.onNodeWithText(resources.getString(R.string.planner_backup_no_board_details)).assertIsDisplayed()
    }

    @Test fun restoreReceiptShowsConfirmedCountsAndNoChangeSeparately() {
        val applied = PlannerBackupState.Receipt(
            applied = true,
            counts = listOf(PlannerBackupCounts(R.string.exams_title, 2, 3, 1, 2)),
            blockedReasons = mapOf(
                PlannerMergeBlockReason.SESSION_CONFLICT to 1,
                PlannerMergeBlockReason.SESSION_BLOCKED to 1,
            ),
            subjectsRecounted = 1,
        )
        val state = mutableStateOf<PlannerBackupState>(applied)
        var opens = 0
        compose.setContent {
            MaterialTheme {
                PlannerBackupContent(state.value, save = {}, open = { opens++ }, discard = {}, apply = {})
            }
        }
        val r = InstrumentationRegistry.getInstrumentation().targetContext.resources
        compose.onNodeWithText(r.getString(R.string.planner_receipt_complete)).assertIsDisplayed()
        val appliedTotals = r.getString(R.string.planner_receipt_totals, 2, 3, 1, 2)
        compose.onNodeWithText(appliedTotals).performScrollTo().assertIsDisplayed()
        val reason = r.getString(R.string.planner_receipt_reason, r.getString(R.string.planner_block_timetable), 2)
        compose.onNodeWithText(reason).performScrollTo().assertIsDisplayed()
        compose.runOnIdle {
            state.value = applied.copy(applied = false, counts = applied.counts.map { it.copy(insert = 0) },
                subjectsRecounted = 0)
        }
        compose.onNodeWithText(r.getString(R.string.planner_receipt_unchanged)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(appliedTotals).assertDoesNotExist()
        compose.onNodeWithText(r.getString(R.string.planner_receipt_totals, 0, 3, 1, 2)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(r.getString(R.string.planner_backup_open)).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, opens) }
    }
}
