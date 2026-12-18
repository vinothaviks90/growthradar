package ca.growthradar.core

/**
 * Deterministic GrowthRadar scoring engine — Kotlin mirror of the backend
 * engine (growthradar-backend/app/scoring.py). Same rules:
 * - Only this code computes scores; no AI invents or alters numbers.
 * - Missing data marks the factor unavailable, redistributes its weight and
 *   lowers confidence. Missing is never silently zero.
 * - Momentum is low-weight by design: a price run-up alone cannot score high.
 */
data class FactorResult(
    val key: String,
    val label: String,
    val weight: Int,
    val score: Double?,
    val explanation: String
)

data class ScoreResult(
    val total: Double,
    val label: String,
    val confidence: Double,
    val factors: List<FactorResult>,
    val missing: List<String>
)

object Scoring {
    val DEFAULT_WEIGHTS: Map<String, Int> = linkedMapOf(
        "revenue_earnings" to 20,
        "business_quality" to 15,
        "industry_growth" to 15,
        "financial_health" to 15,
        "valuation" to 15,
        "institutional" to 10,
        "momentum" to 5,
        "catalysts" to 5
    )

    val FACTOR_LABELS = mapOf(
        "revenue_earnings" to "Revenue growth & earnings acceleration",
        "business_quality" to "Competitive advantage & business quality",
        "industry_growth" to "Industry growth potential",
        "financial_health" to "Financial health",
        "valuation" to "Valuation & price attractiveness",
        "institutional" to "Institutional participation",
        "momentum" to "Momentum & relative strength",
        "catalysts" to "Upcoming catalysts"
    )

    private fun clamp(x: Double, lo: Double = 0.0, hi: Double = 100.0) = x.coerceIn(lo, hi)
    private fun scale(v: Double, low: Double, high: Double): Double =
        if (high == low) 50.0 else clamp((v - low) / (high - low) * 100.0)

    private fun avgFactor(key: String, weight: Int, parts: List<Double>, notes: List<String>, emptyNote: String): FactorResult =
        if (parts.isEmpty()) FactorResult(key, FACTOR_LABELS[key] ?: key, weight, null, emptyNote)
        else FactorResult(key, FACTOR_LABELS[key] ?: key, weight, parts.average(), notes.joinToString("; "))

    fun compute(m: Metrics, sectorGrowthPct: Double?, weights: Map<String, Int> = DEFAULT_WEIGHTS): ScoreResult {
        val factors = mutableListOf<FactorResult>()
        fun w(key: String) = weights[key] ?: 0

        run {
            val parts = mutableListOf<Double>(); val notes = mutableListOf<String>()
            m.revenueGrowthPct?.let { parts += scale(it, -10.0, 50.0); notes += "Revenue growth $it% YoY" }
            m.revenueAccelerationPct?.let { parts += scale(it, -15.0, 25.0); notes += "Acceleration $it pts" }
            m.epsGrowthPct?.let { parts += scale(it, -20.0, 60.0); notes += "EPS growth $it%" }
            factors += avgFactor("revenue_earnings", w("revenue_earnings"), parts, notes, "Revenue/EPS data not available")
        }
        run {
            val parts = mutableListOf<Double>(); val notes = mutableListOf<String>()
            m.grossMarginPct?.let { parts += scale(it, 5.0, 75.0); notes += "Gross margin $it%" }
            m.operatingMarginTrendPts?.let { parts += scale(it, -5.0, 8.0); notes += "Operating margin trend $it pts" }
            m.fcfMarginPct?.let { parts += scale(it, -20.0, 30.0); notes += "FCF margin $it%" }
            factors += avgFactor("business_quality", w("business_quality"), parts, notes, "Margin data not available")
        }
        run {
            if (sectorGrowthPct == null) factors += FactorResult("industry_growth", FACTOR_LABELS["industry_growth"]!!, w("industry_growth"), null, "Sector growth rate not configured")
            else factors += FactorResult("industry_growth", FACTOR_LABELS["industry_growth"]!!, w("industry_growth"), scale(sectorGrowthPct, 0.0, 25.0), "Sector growth rate $sectorGrowthPct% (configured sector data)")
        }
        run {
            val parts = mutableListOf<Double>(); val notes = mutableListOf<String>()
            m.debtToEquity?.let { parts += scale(-it, -3.0, 0.0); notes += "Debt/equity $it" }
            m.currentRatio?.let { parts += scale(it, 0.5, 2.5); notes += "Current ratio $it" }
            m.fcfPositive?.let { parts += if (it) 85.0 else 25.0; notes += if (it) "Positive free cash flow" else "Negative free cash flow" }
            m.cashToDebt?.let { parts += scale(it, 0.0, 1.5); notes += "Cash/debt $it" }
            factors += avgFactor("financial_health", w("financial_health"), parts, notes, "Balance-sheet data not available")
        }
        run {
            val parts = mutableListOf<Double>(); val notes = mutableListOf<String>()
            m.peVsSectorPct?.let { parts += scale(-it, -60.0, 40.0); notes += "P/E $it% vs sector median" }
            m.peg?.let { if (it > 0) { parts += scale(-it, -3.0, -0.5); notes += "PEG $it" } }
            m.psVsSectorPct?.let { parts += scale(-it, -80.0, 40.0); notes += "P/S $it% vs sector median" }
            factors += avgFactor("valuation", w("valuation"), parts, notes, "Valuation multiples not available")
        }
        run {
            val parts = mutableListOf<Double>(); val notes = mutableListOf<String>()
            m.institutionalOwnershipPct?.let { parts += scale(it, 5.0, 80.0); notes += "Institutional ownership $it%" }
            m.institutionalChangePct?.let { parts += scale(it, -10.0, 10.0); notes += "Ownership change $it pts" }
            m.insiderNetBuying?.let { parts += if (it) 80.0 else 45.0; notes += if (it) "Net insider buying reported" else "No net insider buying reported" }
            factors += avgFactor("institutional", w("institutional"), parts, notes, "Institutional/insider data not available")
        }
        run {
            val parts = mutableListOf<Double>(); val notes = mutableListOf<String>()
            m.relativeStrength6mPct?.let { parts += scale(it, -30.0, 40.0); notes += "6M relative strength $it% vs benchmark" }
            m.volumeTrendPct?.let { parts += scale(it, -20.0, 60.0); notes += "Volume trend $it%" }
            factors += avgFactor("momentum", w("momentum"), parts, notes, "Price/volume history not available")
        }
        run {
            val verified = m.catalysts.count { it.verified }
            if (m.catalysts.isEmpty()) factors += FactorResult("catalysts", FACTOR_LABELS["catalysts"]!!, w("catalysts"), null, "No catalysts on record")
            else factors += FactorResult("catalysts", FACTOR_LABELS["catalysts"]!!, w("catalysts"),
                clamp(40.0 + 20.0 * verified + 5.0 * (m.catalysts.size - verified)),
                "$verified verified catalyst(s), ${m.catalysts.size - verified} unverified")
        }

        val totalWeight = weights.values.sum()
        var avail = 0; var weighted = 0.0
        val missing = mutableListOf<String>()
        for (f in factors) {
            if (f.score == null) missing += f.key
            else { avail += f.weight; weighted += f.score * f.weight }
        }
        val total = if (avail == 0) 0.0 else weighted / avail
        val rounded = Math.round(total * 10) / 10.0
        return ScoreResult(
            total = rounded,
            label = bandLabel(rounded),
            confidence = if (totalWeight == 0) 0.0 else Math.round(avail.toDouble() / totalWeight * 100) / 100.0,
            factors = factors,
            missing = missing
        )
    }

    fun bandLabel(total: Double): String = when {
        total >= 85 -> "Exceptional research candidate"
        total >= 75 -> "Strong research candidate"
        total >= 65 -> "Promising, requires further evaluation"
        total >= 50 -> "Moderate or uncertain opportunity"
        else -> "Weak current investment profile"
    }

    /** Rule-based assessment over the deterministic score — never sentiment alone. */
    fun recommendation(score: ScoreResult, m: Metrics, concentrationPct: Double? = null): String {
        val psHot = (m.psVsSectorPct ?: 0.0) > 100
        var label = when {
            score.confidence < 0.5 -> "Watch closely"
            score.total >= 75 && !psHot -> "Buy candidate"
            score.total >= 65 -> "Accumulate gradually"
            score.total >= 50 -> "Hold"
            score.total >= 35 -> "Watch closely"
            else -> "Reduce exposure"
        }
        if (psHot && (label == "Buy candidate" || label == "Accumulate gradually")) label = "Watch closely"
        if (concentrationPct != null && concentrationPct > 25 && label == "Buy candidate") label = "Hold"
        return label
    }
}
