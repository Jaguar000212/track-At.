package com.jaguar.attendancetracker.ui.timetableImport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class TimetableStarterDraftTest {
    private val file = TimetableStarter(
        listOf(StarterCourse("math", "Math"), StarterCourse("physics", "Physics")),
        listOf(StarterSlot("math", 1, 1), StarterSlot("physics", 2, 1)), listOf("Unclear Friday"),
    )

    @Test fun movingAnExcludedRowDoesNotTransferTheExclusionToAnotherRow() {
        val draft = TimetableStarterDraft.from(file).includeSlot(0, false)
            .editSlot(0, StarterSlot("math", 7, 1))
            .editSlot(1, StarterSlot("physics", 1, 1))
        assertEquals(listOf(0, 1), draft.rows.map { it.id })
        assertFalse(draft.rows.first().included)
        assertEquals(listOf(StarterSlot("physics", 1, 1)), draft.selection()!!.slots)
        assertEquals(file.unresolved, draft.selection()!!.unresolved)
    }

    @Test fun duplicateCoordinatesAreRejectedOnlyIfBothRowsAreSelected() {
        val draft = TimetableStarterDraft.from(file).editSlot(1, StarterSlot("physics", 1, 1))
        assertEquals(StarterDraftIssue.DUPLICATE_SLOT, draft.issue())
        assertNull(draft.selection())
        assertNull(draft.includeSlot(0, false).issue())
        assertEquals(StarterDraftIssue.INVALID_SLOT,
            draft.editSlot(1, StarterSlot("unknown", 1, 2)).issue())
    }

    @Test fun changingCourseNamesKeepsKeysAndResortsMovedSlotsForReview() {
        val draft = TimetableStarterDraft.from(file)
            .renameCourse("math", " Algebra ")
            .editSlot(0, StarterSlot("math", 7, 8))
        val selected = draft.selection()!!
        assertEquals(StarterCourse("math", "Algebra"), selected.courses.first())
        assertEquals(listOf(2, 7), selected.slots.map { it.weekday })
        assertEquals(StarterDraftIssue.DUPLICATE_NAME, draft.renameCourse("math", " physics ").issue())
        assertEquals(StarterDraftIssue.INVALID_NAME, draft.renameCourse("math", "   ").issue())
    }
}
