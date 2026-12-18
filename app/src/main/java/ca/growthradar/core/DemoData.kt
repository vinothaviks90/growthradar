package ca.growthradar.core

import androidx.compose.runtime.mutableStateOf

/** Market data store. Starts with DEMO FIXTURES (illustrative test data
 *  only, NOT real market data; mirrors growthradar-backend/app/demo_data.py).
 *  When the backend snapshot loads, installSnapshot() replaces prices and
 *  metrics with provider data; every record keeps its own dataStatus
 *  ("LIVE" or "DEMO") and screens label it per stock. */
object DemoData {
    /** Bumped on every snapshot install so Compose screens re-read data. */
    val version = mutableStateOf(0)
    @Volatile var liveCount: Int = 0
    @Volatile var lastSyncLabel: String = ""

    private val FIXTURE_SECURITIES: List<Security> = listOf(
        Security("POET", "POET Technologies", "NASDAQ", "USD", "semiconductors", "Semiconductors & Chip Manufacturing", 18.0, 4.4, 380L),
        Security("INDI", "indie Semiconductor", "NASDAQ", "USD", "semiconductors", "Semiconductors & Chip Manufacturing", 18.0, 1.84, 370L),
        Security("SOUN", "SoundHound AI", "NASDAQ", "USD", "ai_infrastructure", "AI Infrastructure & Software", 28.0, 3.06, 1250L),
        Security("BBAI", "BigBear.ai", "NYSE", "USD", "defence_aerospace", "Defence & Aerospace", 8.0, 1.8, 640L),
        Security("AI", "C3.ai", "NYSE", "USD", "ai_infrastructure", "AI Infrastructure & Software", 28.0, 10.05, 1420L),
        Security("QBTS", "D-Wave Quantum", "NYSE", "USD", "nextgen_computing", "Next-Generation Computing & Emerging Tech", 22.0, 8.08, 2900L),
        Security("RGTI", "Rigetti Computing", "NASDAQ", "USD", "nextgen_computing", "Next-Generation Computing & Emerging Tech", 22.0, 8.46, 2750L),
        Security("JOBY", "Joby Aviation", "NYSE", "USD", "defence_aerospace", "Defence & Aerospace", 8.0, 4.38, 3900L),
        Security("ACHR", "Archer Aviation", "NYSE", "USD", "defence_aerospace", "Defence & Aerospace", 8.0, 3.52, 2100L),
        Security("BB", "BlackBerry", "NYSE", "USD", "cybersecurity", "Cybersecurity", 13.0, 8.16, 4800L),
        Security("NVDA", "NVIDIA", "NASDAQ", "USD", "semiconductors", "Semiconductors & Chip Manufacturing", 18.0, 155.46, 3800000L),
        Security("SHOP.TO", "Shopify", "TSX", "CAD", "data_centers_cloud", "Data Centers & Cloud Infrastructure", 20.0, 148.2, 192000L),
        Security("WELL.TO", "WELL Health Technologies", "TSX", "CAD", "biotech_healthcare", "Biotechnology & Healthcare Innovation", 11.0, 4.12, 1030L),
        Security("LMN.TO", "Lumine Group", "TSXV", "CAD", "ai_infrastructure", "AI Infrastructure & Software", 28.0, 38.6, 9200L),
        Security("XUS.TO", "iShares Core S&P 500 Index ETF", "TSX", "CAD", "broad_market_etf", "Broad Market / ETF", 7.0, 92.4, 9800L),
        Security("NANO.TO", "Nano One Materials", "TSX", "CAD", "critical_minerals", "Critical Minerals & Strategic Resources", 10.0, 0.86, 95L),
    )

    private val FIXTURE_METRICS: Map<String, Metrics> = mapOf(
        "POET" to Metrics(revenueGrowthPct = 120.0, revenueAccelerationPct = 18.0, epsGrowthPct = 12.0, grossMarginPct = 38.0, operatingMarginTrendPts = 3.0, fcfMarginPct = -25.0, debtToEquity = 0.4, currentRatio = 2.1, fcfPositive = false, cashToDebt = 0.8, peVsSectorPct = null, peg = null, psVsSectorPct = 45.0, institutionalOwnershipPct = 18.0, institutionalChangePct = 2.0, insiderNetBuying = true, relativeStrength6mPct = -12.0, volumeTrendPct = 25.0, catalysts = listOf(Catalyst("Record quarterly revenue reported", true))),
        "INDI" to Metrics(revenueGrowthPct = 8.0, revenueAccelerationPct = -4.0, epsGrowthPct = -10.0, grossMarginPct = 42.0, operatingMarginTrendPts = 1.0, fcfMarginPct = -18.0, debtToEquity = 0.9, currentRatio = 1.6, fcfPositive = false, cashToDebt = 0.5, peVsSectorPct = null, peg = null, psVsSectorPct = -20.0, institutionalOwnershipPct = 55.0, institutionalChangePct = -3.0, insiderNetBuying = false, relativeStrength6mPct = -25.0, volumeTrendPct = -5.0, catalysts = listOf(Catalyst("Automotive product launches announced", true))),
        "SOUN" to Metrics(revenueGrowthPct = 68.0, revenueAccelerationPct = 9.0, epsGrowthPct = 20.0, grossMarginPct = 55.0, operatingMarginTrendPts = 2.0, fcfMarginPct = -30.0, debtToEquity = 0.2, currentRatio = 3.4, fcfPositive = false, cashToDebt = 2.0, peVsSectorPct = null, peg = null, psVsSectorPct = 120.0, institutionalOwnershipPct = 22.0, institutionalChangePct = 4.0, insiderNetBuying = false, relativeStrength6mPct = -20.0, volumeTrendPct = 10.0, catalysts = listOf(Catalyst("New enterprise voice-AI deployments announced", false))),
        "NVDA" to Metrics(revenueGrowthPct = 62.0, revenueAccelerationPct = 4.0, epsGrowthPct = 60.0, grossMarginPct = 73.0, operatingMarginTrendPts = 1.0, fcfMarginPct = 42.0, debtToEquity = 0.2, currentRatio = 3.2, fcfPositive = true, cashToDebt = 1.4, peVsSectorPct = 10.0, peg = 1.1, psVsSectorPct = 30.0, institutionalOwnershipPct = 66.0, institutionalChangePct = 1.0, insiderNetBuying = false, relativeStrength6mPct = 8.0, volumeTrendPct = 5.0, catalysts = listOf(Catalyst("Data-center revenue beat and raised guidance", true), Catalyst("Next-gen platform ramp", true))),
        "WELL.TO" to Metrics(revenueGrowthPct = 24.0, revenueAccelerationPct = 3.0, epsGrowthPct = 15.0, grossMarginPct = 42.0, operatingMarginTrendPts = 2.5, fcfMarginPct = 9.0, debtToEquity = 0.7, currentRatio = 1.3, fcfPositive = true, cashToDebt = 0.3, peVsSectorPct = -25.0, peg = 0.9, psVsSectorPct = -30.0, institutionalOwnershipPct = 30.0, institutionalChangePct = 3.0, insiderNetBuying = true, relativeStrength6mPct = 2.0, volumeTrendPct = 8.0, catalysts = listOf(Catalyst("Clinic network expansion", true))),
        "NANO.TO" to Metrics(revenueGrowthPct = null, revenueAccelerationPct = null, epsGrowthPct = null, grossMarginPct = null, operatingMarginTrendPts = null, fcfMarginPct = -60.0, debtToEquity = 0.1, currentRatio = 4.0, fcfPositive = false, cashToDebt = 3.0, peVsSectorPct = null, peg = null, psVsSectorPct = null, institutionalOwnershipPct = 6.0, institutionalChangePct = 0.0, insiderNetBuying = false, relativeStrength6mPct = -8.0, volumeTrendPct = 40.0, catalysts = listOf()),
        "BBAI" to Metrics(revenueGrowthPct = 46.0, revenueAccelerationPct = 11.0, epsGrowthPct = 8.0, grossMarginPct = 31.0, operatingMarginTrendPts = 2.0, fcfMarginPct = -22.0, debtToEquity = 0.6, currentRatio = 1.8, fcfPositive = false, cashToDebt = 0.6, peVsSectorPct = null, peg = null, psVsSectorPct = 60.0, institutionalOwnershipPct = 28.0, institutionalChangePct = 5.0, insiderNetBuying = false, relativeStrength6mPct = -18.0, volumeTrendPct = 15.0, catalysts = listOf(Catalyst("Defence AI contract activity reported", false))),
        "AI" to Metrics(revenueGrowthPct = 19.0, revenueAccelerationPct = 1.0, epsGrowthPct = 5.0, grossMarginPct = 70.0, operatingMarginTrendPts = 0.5, fcfMarginPct = -8.0, debtToEquity = 0.1, currentRatio = 4.2, fcfPositive = false, cashToDebt = 5.0, peVsSectorPct = -10.0, peg = null, psVsSectorPct = 10.0, institutionalOwnershipPct = 48.0, institutionalChangePct = -1.0, insiderNetBuying = false, relativeStrength6mPct = -22.0, volumeTrendPct = 0.0, catalysts = listOf()),
        "QBTS" to Metrics(revenueGrowthPct = 40.0, revenueAccelerationPct = 6.0, epsGrowthPct = -5.0, grossMarginPct = 65.0, operatingMarginTrendPts = 1.5, fcfMarginPct = -45.0, debtToEquity = 0.3, currentRatio = 5.0, fcfPositive = false, cashToDebt = 2.5, peVsSectorPct = null, peg = null, psVsSectorPct = 200.0, institutionalOwnershipPct = 40.0, institutionalChangePct = 6.0, insiderNetBuying = false, relativeStrength6mPct = -15.0, volumeTrendPct = 20.0, catalysts = listOf(Catalyst("Government quantum initiatives", false))),
        "RGTI" to Metrics(revenueGrowthPct = 12.0, revenueAccelerationPct = -2.0, epsGrowthPct = -8.0, grossMarginPct = 55.0, operatingMarginTrendPts = 0.0, fcfMarginPct = -50.0, debtToEquity = 0.2, currentRatio = 6.0, fcfPositive = false, cashToDebt = 3.0, peVsSectorPct = null, peg = null, psVsSectorPct = 180.0, institutionalOwnershipPct = 45.0, institutionalChangePct = 2.0, insiderNetBuying = false, relativeStrength6mPct = -16.0, volumeTrendPct = 12.0, catalysts = listOf()),
        "JOBY" to Metrics(revenueGrowthPct = null, revenueAccelerationPct = null, epsGrowthPct = null, grossMarginPct = null, operatingMarginTrendPts = null, fcfMarginPct = -80.0, debtToEquity = 0.1, currentRatio = 8.0, fcfPositive = false, cashToDebt = 6.0, peVsSectorPct = null, peg = null, psVsSectorPct = null, institutionalOwnershipPct = 52.0, institutionalChangePct = 3.0, insiderNetBuying = false, relativeStrength6mPct = -28.0, volumeTrendPct = 5.0, catalysts = listOf(Catalyst("FAA certification progress", false))),
        "ACHR" to Metrics(revenueGrowthPct = null, revenueAccelerationPct = null, epsGrowthPct = null, grossMarginPct = null, operatingMarginTrendPts = null, fcfMarginPct = -70.0, debtToEquity = 0.2, currentRatio = 6.5, fcfPositive = false, cashToDebt = 4.0, peVsSectorPct = null, peg = null, psVsSectorPct = null, institutionalOwnershipPct = 38.0, institutionalChangePct = 1.0, insiderNetBuying = false, relativeStrength6mPct = -24.0, volumeTrendPct = 8.0, catalysts = listOf()),
        "BB" to Metrics(revenueGrowthPct = 3.0, revenueAccelerationPct = 2.0, epsGrowthPct = 10.0, grossMarginPct = 72.0, operatingMarginTrendPts = 3.0, fcfMarginPct = 12.0, debtToEquity = 0.4, currentRatio = 1.4, fcfPositive = true, cashToDebt = 0.9, peVsSectorPct = 15.0, peg = 1.8, psVsSectorPct = 5.0, institutionalOwnershipPct = 58.0, institutionalChangePct = 0.0, insiderNetBuying = false, relativeStrength6mPct = 18.0, volumeTrendPct = 6.0, catalysts = listOf(Catalyst("QNX design wins reported", false))),
        "SHOP.TO" to Metrics(revenueGrowthPct = 27.0, revenueAccelerationPct = 2.0, epsGrowthPct = 25.0, grossMarginPct = 51.0, operatingMarginTrendPts = 2.0, fcfMarginPct = 18.0, debtToEquity = 0.1, currentRatio = 5.5, fcfPositive = true, cashToDebt = 4.0, peVsSectorPct = 30.0, peg = 2.2, psVsSectorPct = 25.0, institutionalOwnershipPct = 62.0, institutionalChangePct = 1.0, insiderNetBuying = false, relativeStrength6mPct = 10.0, volumeTrendPct = 3.0, catalysts = listOf(Catalyst("Merchant solutions growth", false))),
        "LMN.TO" to Metrics(revenueGrowthPct = 22.0, revenueAccelerationPct = 4.0, epsGrowthPct = 30.0, grossMarginPct = 60.0, operatingMarginTrendPts = 3.0, fcfMarginPct = 25.0, debtToEquity = 0.8, currentRatio = 1.2, fcfPositive = true, cashToDebt = 0.4, peVsSectorPct = 20.0, peg = 1.5, psVsSectorPct = 15.0, institutionalOwnershipPct = 35.0, institutionalChangePct = 4.0, insiderNetBuying = false, relativeStrength6mPct = 6.0, volumeTrendPct = 4.0, catalysts = listOf(Catalyst("Acquisition-led growth", false))),
        "XUS.TO" to Metrics(revenueGrowthPct = null, revenueAccelerationPct = null, epsGrowthPct = null, grossMarginPct = null, operatingMarginTrendPts = null, fcfMarginPct = null, debtToEquity = null, currentRatio = null, fcfPositive = null, cashToDebt = null, peVsSectorPct = 0.0, peg = null, psVsSectorPct = 0.0, institutionalOwnershipPct = null, institutionalChangePct = null, insiderNetBuying = null, relativeStrength6mPct = 4.0, volumeTrendPct = 0.0, catalysts = listOf()),
    )

    @Volatile private var currentSecurities: List<Security> = FIXTURE_SECURITIES
    @Volatile private var currentMetrics: Map<String, Metrics> = FIXTURE_METRICS

    val securities: List<Security> get() = currentSecurities
    val metrics: Map<String, Metrics> get() = currentMetrics

    fun fixtureSecurity(ticker: String): Security? =
        FIXTURE_SECURITIES.firstOrNull { it.ticker.equals(ticker, true) }

    /** Replace the working dataset with a backend snapshot. Sector identity
     *  (labels, growth assumptions) always comes from the fixtures; only
     *  market data (price, cap, metrics, status) comes from the snapshot. */
    fun installSnapshot(secs: List<Security>, mets: Map<String, Metrics>, syncLabel: String) {
        currentSecurities = secs
        currentMetrics = mets
        liveCount = secs.count { it.dataStatus == "LIVE" }
        lastSyncLabel = syncLabel
        version.value++
    }

    fun security(ticker: String): Security? = securities.firstOrNull { it.ticker.equals(ticker, true) }

    /** Sector key -> (label, growth %): mirrors the backend sectors.yaml so
     *  snapshot tickers beyond the built-in fixtures still get the right
     *  sector identity in the UI and scoring. */
    val SECTOR_INFO: Map<String, Pair<String, Double>> = mapOf(
        "semiconductors" to ("Semiconductors & Chip Manufacturing" to 18.0),
        "ai_infrastructure" to ("AI Infrastructure & Software" to 28.0),
        "data_centers_cloud" to ("Data Centers & Cloud Infrastructure" to 20.0),
        "energy_grid" to ("Energy, Electricity & Grid Infrastructure" to 9.0),
        "robotics_automation" to ("Robotics & Industrial Automation" to 14.0),
        "defence_aerospace" to ("Defence & Aerospace" to 8.0),
        "biotech_healthcare" to ("Biotechnology & Healthcare Innovation" to 11.0),
        "cybersecurity" to ("Cybersecurity" to 13.0),
        "critical_minerals" to ("Critical Minerals & Strategic Resources" to 10.0),
        "nextgen_computing" to ("Next-Generation Computing & Emerging Tech" to 22.0),
        "broad_market_etf" to ("Broad Market / ETF" to 7.0),
        "fintech" to ("Fintech & Digital Finance" to 14.0),
        "other" to ("Other" to 6.0)
    )
    fun metricsFor(ticker: String): Metrics = metrics[ticker.uppercase()] ?: Metrics()
    fun score(sec: Security, weights: Map<String, Int> = Scoring.DEFAULT_WEIGHTS): ScoreResult =
        Scoring.compute(metricsFor(sec.ticker), sec.sectorGrowthPct, weights)
}
