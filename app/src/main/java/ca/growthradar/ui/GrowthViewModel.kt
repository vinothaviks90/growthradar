package ca.growthradar.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ca.growthradar.core.DemoData
import ca.growthradar.core.PortfolioMath
import ca.growthradar.core.Scoring
import ca.growthradar.data.AlertEntity
import ca.growthradar.data.GrowthDatabase
import ca.growthradar.data.HoldingEntity
import ca.growthradar.data.RecommendationEntity
import ca.growthradar.data.SoldPositionEntity
import ca.growthradar.data.TransactionEntity
import ca.growthradar.data.WatchlistEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GrowthViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = GrowthDatabase.get(app).dao()

    val holdings = dao.holdings().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val transactions = dao.transactions().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val watchlist = dao.watchlist().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val soldPositions = dao.soldPositions().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val recommendations = dao.recommendations().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val alerts = dao.alerts().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    var weights: Map<String, Int> = Scoring.DEFAULT_WEIGHTS
    var priceCap: Double = 50.0
    var milestones: List<Double> = listOf(25.0, 50.0, 75.0, 100.0)

    var backendUrl: String = ca.growthradar.data.SnapshotClient.backendUrl(app)

    /** Pull the latest backend snapshot (live provider data). The backend
     *  runs on a free tier that sleeps when idle: a cold start serves an
     *  all-DEMO fallback instantly while the live snapshot builds in the
     *  background (a few minutes, paced by the data plan's rate limit).
     *  So when a refresh lands with zero LIVE records — or fails outright
     *  because the server is still waking — keep retrying every 30 s
     *  (up to ~6 minutes) and swap in live data the moment it arrives,
     *  instead of leaving the session stuck on demo fixtures. */
    private var liveRetryRunning = false

    private val _refreshing = kotlinx.coroutines.flow.MutableStateFlow(false)
    val refreshing: kotlinx.coroutines.flow.StateFlow<Boolean> = _refreshing

    fun refreshData() = viewModelScope.launch {
        _refreshing.value = true
        try {
            ca.growthradar.data.SnapshotClient.refresh(getApplication())
            if (DemoData.liveCount > 0 || liveRetryRunning) return@launch
            liveRetryRunning = true
            try {
                var attempts = 0
                while (DemoData.liveCount == 0 && attempts < 12) {
                    kotlinx.coroutines.delay(30_000)
                    ca.growthradar.data.SnapshotClient.refresh(getApplication())
                    attempts++
                }
            } finally {
                liveRetryRunning = false
            }
        } finally {
            _refreshing.value = false
        }
    }

    init { refreshData() }

    fun scoreOf(ticker: String) = DemoData.security(ticker)?.let { DemoData.score(it, weights) }

    fun toggleWatch(ticker: String, watching: Boolean) = viewModelScope.launch {
        if (watching) dao.unwatch(ticker) else dao.watch(WatchlistEntity(ticker))
    }

    fun buy(ticker: String, qty: Double, price: Double, account: String, thesis: String) = viewModelScope.launch {
        val existing = dao.holding(ticker, account)
        val pos = PortfolioMath.Position(existing?.qty ?: 0.0, existing?.avgCost ?: 0.0, existing?.realizedPnl ?: 0.0)
        pos.buy(qty, price)
        dao.upsertHolding(HoldingEntity(existing?.id ?: 0, ticker, account, pos.qty, pos.avgCost, pos.realizedPnl,
            if (thesis.isNotBlank()) thesis else existing?.thesis ?: ""))
        dao.addTransaction(TransactionEntity(ticker = ticker, side = "buy", qty = qty, price = price, accountType = account))
    }

    fun sell(ticker: String, qty: Double, price: Double, account: String, reason: String) = viewModelScope.launch {
        val existing = dao.holding(ticker, account) ?: return@launch
        val pos = PortfolioMath.Position(existing.qty, existing.avgCost, existing.realizedPnl)
        val avgBefore = pos.avgCost
        val pnl = pos.sell(qty, price)
        dao.upsertHolding(existing.copy(qty = pos.qty, avgCost = pos.avgCost, realizedPnl = pos.realizedPnl))
        dao.addTransaction(TransactionEntity(ticker = ticker, side = "sell", qty = qty, price = price, accountType = account,
            note = reason))
        val sec = DemoData.security(ticker)
        val score = sec?.let { DemoData.score(it, weights) }
        val rec = if (sec != null && score != null) Scoring.recommendation(score, DemoData.metricsFor(ticker)) else ""
        dao.addSoldPosition(SoldPositionEntity(
            ticker = ticker, purchasePrice = avgBefore, qtySold = qty, salePrice = price,
            realizedPnl = Math.round(pnl * 100) / 100.0, thesis = existing.thesis,
            reasonForSelling = reason, scoreAtSale = score?.total ?: 0.0, recommendationAtSale = rec))
        addAlertOnce(ticker, "post_sale_opportunity",
            "$ticker moved into the Missed Opportunity Tracker — it stays monitored for at least 12 months.",
            "sold:$ticker:${System.currentTimeMillis() / 86_400_000}")
    }

    fun generateRecommendation(ticker: String) = viewModelScope.launch {
        val sec = DemoData.security(ticker) ?: return@launch
        val score = DemoData.score(sec, weights)
        val m = DemoData.metricsFor(ticker)
        val totalValue = holdings.value.sumOf { h -> (DemoData.security(h.ticker)?.price ?: 0.0) * h.qty }
        val thisValue = sec.price * (holdings.value.firstOrNull { it.ticker == ticker }?.qty ?: 0.0)
        val concentration = if (totalValue > 0) thisValue / totalValue * 100 else null
        val label = Scoring.recommendation(score, m, concentration)
        val risks = buildList {
            if (m.fcfPositive == false) add("Negative free cash flow")
            if ((m.psVsSectorPct ?: 0.0) > 100) add("Valuation multiple far above sector median")
            if ((m.debtToEquity ?: 0.0) > 2.0) add("High debt relative to equity")
            if (score.missing.isNotEmpty()) add("Missing data: ${score.missing.joinToString()}")
        }
        dao.addRecommendation(RecommendationEntity(
            ticker = ticker, recommendation = label, priceAtRecommendation = sec.price,
            score = score.total, confidence = score.confidence,
            thesis = "GrowthRadar score ${score.total} (${score.label}), confidence ${score.confidence}",
            risks = risks.joinToString("; ")))
        addAlertOnce(ticker, "buy_candidate",
            "$ticker assessment recorded: $label at ${sec.price} ${sec.currency} (${sec.dataStatus} price). History is permanent and never rewritten.",
            "rec:$ticker:$label:${System.currentTimeMillis() / 86_400_000}")
    }

    private suspend fun addAlertOnce(ticker: String, category: String, message: String, dedupeKey: String) {
        val since = System.currentTimeMillis() - 24 * 3600 * 1000L
        if (dao.alertCountSince(dedupeKey, since) == 0) {
            dao.addAlert(AlertEntity(ticker = ticker, category = category, message = message, dedupeKey = dedupeKey))
        }
    }

    /** Rule-based research chat over the app's own verified/demo-labelled data. */
    fun chatAnswer(q: String): String {
        val query = q.lowercase()
        val secs = DemoData.securities
        fun fmt(ticker: String): String {
            val s = DemoData.security(ticker) ?: return ticker
            val sc = DemoData.score(s, weights)
            return "${s.ticker} — score ${sc.total} (${sc.label}), ${s.price} ${s.currency} [${s.dataStatus}]"
        }
        return when {
            "below" in query && ("50" in query || "$" in query) -> {
                val list = secs.filter { it.price < 50 }.sortedByDescending { DemoData.score(it, weights).total }
                "Under $50 in the current universe (DEMO data):\n" + list.joinToString("\n") { fmt(it.ticker) }
            }
            "accelerat" in query -> {
                val list = secs.filter { (DemoData.metricsFor(it.ticker).revenueAccelerationPct ?: 0.0) > 3 }
                if (list.isEmpty()) "No company in the current data shows revenue acceleration above 3 points."
                else "Revenue accelerating:\n" + list.joinToString("\n") {
                    "${it.ticker} — acceleration ${DemoData.metricsFor(it.ticker).revenueAccelerationPct} pts, revenue growth ${DemoData.metricsFor(it.ticker).revenueGrowthPct}%"
                }
            }
            "sold" in query || "re-entry" in query || "reentry" in query -> {
                if (soldPositions.value.isEmpty()) "You have no sold positions in the Missed Opportunity Tracker yet. When you sell a holding, it is tracked there automatically."
                else soldPositions.value.joinToString("\n") { sp ->
                    val cur = DemoData.security(sp.ticker)?.price
                    if (cur == null) "${sp.ticker}: current price not available"
                    else {
                        val st = PortfolioMath.postSaleStats(sp.salePrice, cur, sp.qtySold)
                        val now = scoreOf(sp.ticker)?.total ?: 0.0
                        "${sp.ticker}: sold at ${sp.salePrice}, now $cur (${st.moveSinceSalePct}% since sale). Score at sale ${sp.scoreAtSale}, now $now. ${st.hypotheticalLabel}: ${st.hypotheticalDifference}"
                    }
                }
            }
            "compare" in query -> {
                val found = secs.filter { query.contains(it.ticker.lowercase().replace(".to", "")) || query.contains(it.ticker.lowercase()) }
                if (found.size >= 2) found.take(2).joinToString("\n") { fmt(it.ticker) } +
                    "\nCompare factor by factor on each stock's detail screen — scores are deterministic, not AI opinion."
                else "Name two tickers to compare, e.g. \"Compare POET and INDI\"."
            }
            "risk" in query -> {
                val t = secs.firstOrNull { query.contains(it.ticker.lowercase()) }
                if (t == null) "Name a ticker, e.g. \"Explain the risks of POET\"."
                else {
                    val m = DemoData.metricsFor(t.ticker); val sc = DemoData.score(t, weights)
                    buildString {
                        append("${t.ticker} risks from its data:\n")
                        if (m.fcfPositive == false) append("• Negative free cash flow (cash burn)\n")
                        if ((m.psVsSectorPct ?: 0.0) > 100) append("• Valuation far above sector median\n")
                        if ((m.debtToEquity ?: 0.0) > 1.0) append("• Elevated debt/equity ${m.debtToEquity}\n")
                        if (sc.missing.isNotEmpty()) append("• Data gaps: ${sc.missing.joinToString()}\n")
                        append("Score ${sc.total}, confidence ${sc.confidence}. Full factor breakdown is on the stock detail screen.")
                    }
                }
            }
            "portfolio" in query || "today" in query -> {
                if (holdings.value.isEmpty()) "No holdings yet. Add a buy from any stock's detail screen."
                else {
                    val total = holdings.value.sumOf { h -> (DemoData.security(h.ticker)?.price ?: 0.0) * h.qty }
                    "Portfolio (latest prices): total value ${Math.round(total * 100) / 100.0}. " +
                    holdings.value.joinToString("; ") { h ->
                        val p = DemoData.security(h.ticker)?.price
                        if (p == null) "${h.ticker}: price not available"
                        else "${h.ticker} ${PortfolioMath.pctChange(h.avgCost, p).let { Math.round(it * 10) / 10.0 }}%"
                    }
                }
            }
            "improving" in query -> {
                val list = secs.filter { s ->
                    val m = DemoData.metricsFor(s.ticker)
                    (m.revenueAccelerationPct ?: 0.0) > 0 && (m.operatingMarginTrendPts ?: 0.0) > 0
                }
                "Improving fundamentals (growth accelerating AND margins improving):\n" +
                    list.joinToString("\n") { fmt(it.ticker) }
            }
            else -> "I answer from the app's data only. Try: \"Find companies below $50\", \"Which companies have accelerating revenue?\", \"Which stocks I sold are attractive again?\", \"Compare POET and INDI\", \"Explain the risks of JOBY\", \"What changed in my portfolio?\""
        }
    }
}
