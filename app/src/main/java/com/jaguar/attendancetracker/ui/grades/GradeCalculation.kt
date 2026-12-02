package com.jaguar.attendancetracker.ui.grades

import java.math.BigDecimal
import java.math.RoundingMode

/** One credit-bearing item: a course or a prior semester supplied as GPA and counted credits. */
internal data class GradeWeight(
    val credits: BigDecimal?,
    val points: BigDecimal?,
    val countsTowardGpa: Boolean = true,
)

internal data class GradeTotals(
    val weightedPoints: BigDecimal = BigDecimal.ZERO,
    val countedCredits: BigDecimal = BigDecimal.ZERO,
    val incompleteItems: Int = 0,
) {
    val isProvisional: Boolean get() = incompleteItems > 0

    /** Display rounding only; cumulative calculation uses the raw totals. */
    fun displayGpa(decimals: Int = 2): BigDecimal? {
        require(decimals in 0..4)
        return if (countedCredits.signum() == 0) null
        else weightedPoints.divide(countedCredits, decimals, RoundingMode.HALF_UP)
    }

    operator fun plus(other: GradeTotals) = GradeTotals(
        weightedPoints + other.weightedPoints,
        countedCredits + other.countedCredits,
        incompleteItems + other.incompleteItems,
    )
}

internal object GradeCalculation {
    /**
     * All inputs use the same selected point scale. A missing grade or missing credits
     * is provisional, not a failing grade. Explicitly excluded items carry no weight.
     */
    fun calculate(weights: Iterable<GradeWeight>, maxPoints: BigDecimal): GradeTotals {
        require(maxPoints > BigDecimal.ZERO && maxPoints <= BigDecimal("100"))
        var totals = GradeTotals()
        for (weight in weights) {
            if (!weight.countsTowardGpa) continue
            val credits = weight.credits
            val points = weight.points
            require(credits == null || credits >= BigDecimal.ZERO && credits <= BigDecimal("1000"))
            require(points == null || points >= BigDecimal.ZERO && points <= maxPoints)
            if (credits?.signum() == 0) continue
            totals += if (credits == null || points == null) GradeTotals(incompleteItems = 1)
            else GradeTotals(weightedPoints = credits * points, countedCredits = credits)
        }
        return totals
    }
}
