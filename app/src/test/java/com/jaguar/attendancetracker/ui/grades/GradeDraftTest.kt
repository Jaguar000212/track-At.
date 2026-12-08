package com.jaguar.attendancetracker.ui.grades

import java.math.BigDecimal
import java.text.DecimalFormatSymbols
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GradeDraftTest {
    @Test
    fun commaDecimalDraftKeepsItsValuesAfterSwitchToPeriodLocale() {
        val row = GradeDraft(label = "Networks", credits = "3,5", points = "8,0")
        val draft = GradeSnapshot("10,0", listOf(row))
        val source = DecimalFormatSymbols.getInstance(Locale.FRANCE).decimalSeparator
        val destination = DecimalFormatSymbols.getInstance(Locale.US).decimalSeparator
        val saved = draft.forStorage(source)

        assertEquals("10.0", saved.scale)
        assertEquals(listOf(row.copy(credits = "3.5", points = "8.0")), saved.rows)
        assertEquals(BigDecimal("3.5"), parseGradeDecimal(saved.rows.single().credits, destination))
        assertEquals(BigDecimal("8.0"), parseGradeDecimal(saved.rows.single().points, destination))
        assertEquals("3,5", draft.rows.single().credits)
    }

    @Test
    fun storagePreservesRowMetadataAndIncompleteOrInvalidInput() {
        val row = GradeDraft(prior = true, label = "Term A", credits = "3,", points = "1,2,3", counts = false)
        val blank = GradeDraft(credits = " ", points = "")
        val draft = GradeSnapshot("", listOf(row, blank))

        assertEquals(draft, draft.forStorage(','))
        assertNull(parseGradeDecimal(row.points, ','))
        assertNull(parseGradeDecimal("1,000", '.'))
    }

    @Test
    fun storageNormalizesLocalizedDigitsWithoutGrowingInput() {
        val draft = GradeSnapshot("١٠", listOf(GradeDraft(credits = "٫٥", points = "٨٫٢٥")))
        val saved = draft.forStorage('٫')

        assertEquals("10", saved.scale)
        assertEquals(".5", saved.rows.single().credits)
        assertEquals("8.25", saved.rows.single().points)
        assertEquals(saved, saved.forStorage('.'))
    }
}
