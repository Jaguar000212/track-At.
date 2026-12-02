package com.jaguar.attendancetracker.ui.grades

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class GradeCalculationTest {
    @Test fun cumulativeUsesCreditsInsteadOfAveragingSemesters() {
        val first = calculate(row("24", "9"))
        val second = calculate(row("16", "7"))
        val cumulative = first + second
        assertEquals(BigDecimal("8.20"), cumulative.displayGpa())
        assertEquals(BigDecimal("40"), cumulative.countedCredits)
        assertFalse(cumulative.isProvisional)
    }

    @Test fun incompleteExcludedAndZeroCreditRowsHaveDifferentMeaning() {
        val result = calculate(
            row("3.5", "8"), row("2", null), row(null, "10"),
            row("20", null).copy(countsTowardGpa = false), row("0", null),
        )
        assertTrue(result.isProvisional)
        assertEquals(2, result.incompleteItems)
        assertEquals(BigDecimal("3.5"), result.countedCredits)
        assertEquals(BigDecimal("8.00"), result.displayGpa())
        assertNull(calculate(row("3", null)).displayGpa())
        assertEquals(BigDecimal("0.00"), calculate(row("3", "0")).displayGpa())
    }

    @Test fun cumulativeDoesNotAverageRoundedDisplayValues() {
        val first = calculate(row("1", "4"), row("2", "3"))
        assertEquals(BigDecimal("3.33"), first.displayGpa())
        assertEquals(BigDecimal("3.3333"), (first + calculate(row("3", "3.3333"))).displayGpa(4))
    }

    @Test fun rejectsPointsOutsideSelectedScaleAndNegativeCredits() {
        assertThrows(IllegalArgumentException::class.java) { calculate(row("2", "11")) }
        assertThrows(IllegalArgumentException::class.java) { calculate(row("-2", "7")) }
    }

    private fun calculate(vararg rows: GradeWeight) =
        GradeCalculation.calculate(rows.asList(), BigDecimal.TEN)

    private fun row(credits: String?, points: String?) =
        GradeWeight(credits?.let(::BigDecimal), points?.let(::BigDecimal))
}
