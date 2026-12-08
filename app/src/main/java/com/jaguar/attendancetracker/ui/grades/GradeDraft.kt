package com.jaguar.attendancetracker.ui.grades

import java.math.BigDecimal
import java.util.UUID

internal const val MAX_GRADE_ROWS = 50

internal data class GradeDraft(
    val id: String = UUID.randomUUID().toString(),
    val prior: Boolean = false,
    val label: String = "",
    val credits: String = "",
    val points: String = "",
    val counts: Boolean = true,
)

internal data class GradeSnapshot(val scale: String, val rows: List<GradeDraft>) {
    // Persist accepted decimal inputs in a locale-independent form. Keep unfinished
    // or invalid input exactly as typed so it can still be edited after loading.
    fun forStorage(separator: Char): GradeSnapshot = copy(
        scale = storageDecimal(scale, separator),
        rows = rows.map { row ->
            row.copy(
                credits = storageDecimal(row.credits, separator),
                points = storageDecimal(row.points, separator),
            )
        },
    )
}

private val gradeDecimalPattern = Regex("(?:[0-9]+(?:[.][0-9]+)?|[.][0-9]+)")

private fun normalizedGradeDecimal(value: String, separator: Char): String? =
    value.trim().map { char ->
        when {
            char == separator -> '.'
            char.isDigit() -> char.digitToInt().digitToChar()
            else -> char
        }
    }.joinToString("").takeIf(gradeDecimalPattern::matches)

internal fun parseGradeDecimal(value: String, separator: Char): BigDecimal? =
    normalizedGradeDecimal(value, separator)?.toBigDecimalOrNull()

private fun storageDecimal(value: String, separator: Char): String =
    normalizedGradeDecimal(value, separator) ?: value
