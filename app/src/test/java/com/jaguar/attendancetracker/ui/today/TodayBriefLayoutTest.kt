package com.jaguar.attendancetracker.ui.today

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TodayBriefLayoutTest {
    @Test fun wideContentPairsCardsWithoutForcingLargeTextIntoNarrowColumns() {
        assertFalse(useTodayBriefPair(719f, 1f))
        assertTrue(useTodayBriefPair(720f, 1.3f))
        assertFalse(useTodayBriefPair(1024f, 2f))
    }
}
