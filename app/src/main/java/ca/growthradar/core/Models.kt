package ca.growthradar.core

/** Market data model. Demo fixtures are labelled DEMO everywhere they appear. */
data class Security(
    val ticker: String,
    val name: String,
    val exchange: String,
    val currency: String,
    val sector: String,
    val sectorLabel: String,
    val sectorGrowthPct: Double,
    val price: Double,
    val marketCapM: Long,
    val dataStatus: String = "DEMO"
)

data class Metrics(
    val revenueGrowthPct: Double? = null,
    val revenueAccelerationPct: Double? = null,
    val epsGrowthPct: Double? = null,
    val grossMarginPct: Double? = null,
    val operatingMarginTrendPts: Double? = null,
    val fcfMarginPct: Double? = null,
    val debtToEquity: Double? = null,
    val currentRatio: Double? = null,
    val fcfPositive: Boolean? = null,
    val cashToDebt: Double? = null,
    val peVsSectorPct: Double? = null,
    val peg: Double? = null,
    val psVsSectorPct: Double? = null,
    val institutionalOwnershipPct: Double? = null,
    val institutionalChangePct: Double? = null,
    val insiderNetBuying: Boolean? = null,
    val relativeStrength6mPct: Double? = null,
    val volumeTrendPct: Double? = null,
    val catalysts: List<Catalyst> = emptyList()
)

data class Catalyst(val title: String, val verified: Boolean)
