package com.jaguar.attendancetracker.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SharedBoardDraftTest {
    @Test fun acceptsOnlyBoundedNonBlankTitleAndNormalizesLineBreaks() {
        assertEquals("Read chapter https://example.test", normalizeSharedBoardTitle("  Read chapter\nhttps://example.test  "))
        assertNull(normalizeSharedBoardTitle(null))
        assertNull(normalizeSharedBoardTitle("  \n "))
        assertNull(normalizeSharedBoardTitle("a".repeat(301)))
        assertNull(normalizeSharedBoardTitle("bad\u0000text"))
    }
}
