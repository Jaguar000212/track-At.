package com.jaguar.attendancetracker.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlannerScaffoldTest {
    @Test fun railNeedsEnoughWidthAndHeight() {
        assertFalse(usePlannerRail(719f, 800f, 1f))
        assertFalse(usePlannerRail(1000f, 479f, 1f))
        assertTrue(usePlannerRail(720f, 480f, 1f))
    }

    @Test fun largeTextNeedsAdditionalVerticalRoom() {
        assertFalse(usePlannerRail(840f, 599f, 2f))
        assertTrue(usePlannerRail(840f, 600f, 2f))
    }
}
