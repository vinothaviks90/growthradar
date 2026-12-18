package ca.growthradar.data

import android.content.Context
import ca.growthradar.core.Catalyst
import ca.growthradar.core.DemoData
import ca.growthradar.core.Metrics
import ca.growthradar.core.Security
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Fetches the backend /snapshot payload and installs it into DemoData.
 *  The API key lives only on the backend server, never in the app.
 *  On any failure the on-device demo fixtures stay in place, still
 *  labelled DEMO. */
object SnapshotClient {
    const val DEFAULT_URL = "https://growthradar-backend.onrender.com"
    private const val PREFS = "growthradar"
    private const val KEY_URL = "backend_url"

    fun backendUrl(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_URL, DEFAULT_URL) ?: DEFAULT_URL

    fun saveBackendUrl(context: Context, url: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_URL, url.trim().trimEnd('/')).apply()
    }

    private fun JSONObject.optD(key: String): Double? =
        if (isNull(key)) null else optDouble(key, Double.NaN).takeIf { !it.isNaN() }

    private fun JSONObject.optB(key: String): Boolean? =
        if (isNull(key)) null else optBoolean(key)

    suspend fun refresh(context: Context): Boolean = withContext(Dispatchers.IO) {
        try {
            val base = backendUrl(context).trimEnd('/')
            val conn = URL("$base/snapshot").openConnection() as HttpURLConnection
            conn.connectTimeout = 60_000
            conn.readTimeout = 60_000
            if (conn.responseCode != 200) return@withContext false
            val root = JSONObject(conn.inputStream.bufferedReader().readText())
            val items = root.getJSONArray("items")
            val secs = ArrayList<Security>()
            val mets = HashMap<String, Metrics>()
            for (i in 0 until items.length()) {
                val item = items.getJSONObject(i)
                val s = item.getJSONObject("security")
                val ticker = s.getString("ticker")
                val fixture = DemoData.fixtureSecurity(ticker)
                val price = s.optD("price") ?: fixture?.price ?: continue
                val cap = s.optD("market_cap_m")?.toLong() ?: fixture?.marketCapM ?: 0L
                val name = s.optString("name").takeIf { it.isNotBlank() } ?: fixture?.name ?: ticker
                secs += if (fixture != null) {
                    Security(
                        ticker = ticker,
                        name = name,
                        exchange = fixture.exchange,
                        currency = fixture.currency,
                        sector = fixture.sector,
                        sectorLabel = fixture.sectorLabel,
                        sectorGrowthPct = fixture.sectorGrowthPct,
                        price = price,
                        marketCapM = cap,
                        dataStatus = s.optString("data_status", "DEMO")
                    )
                } else {
                    // Ticker beyond the built-in fixtures (expanded backend
                    // universe): identity comes from the snapshot payload,
                    // sector taxonomy from DemoData.SECTOR_INFO.
                    val sectorKey = s.optString("sector").takeIf { it in DemoData.SECTOR_INFO } ?: "other"
                    val info = DemoData.SECTOR_INFO.getValue(sectorKey)
                    val rawExchange = s.optString("exchange")
                    Security(
                        ticker = ticker,
                        name = name,
                        exchange = when {
                            rawExchange.contains("NASDAQ", true) -> "NASDAQ"
                            rawExchange.contains("NYSE", true) ||
                                rawExchange.contains("NEW YORK", true) -> "NYSE"
                            rawExchange.contains("TSX", true) -> "TSX"
                            rawExchange.isNotBlank() -> rawExchange
                            else -> "NASDAQ"
                        },
                        currency = s.optString("currency").takeIf { it.isNotBlank() } ?: "USD",
                        sector = sectorKey,
                        sectorLabel = info.first,
                        sectorGrowthPct = s.optD("sector_growth_pct") ?: info.second,
                        price = price,
                        marketCapM = cap,
                        dataStatus = s.optString("data_status", "DEMO")
                    )
                }
                val m = item.getJSONObject("metrics")
                val cats = ArrayList<Catalyst>()
                val catArr = m.optJSONArray("catalysts")
                if (catArr != null) {
                    for (j in 0 until catArr.length()) {
                        val c = catArr.getJSONObject(j)
                        cats += Catalyst(c.optString("title"), c.optBoolean("verified"))
                    }
                }
                mets[ticker.uppercase()] = Metrics(
                    revenueGrowthPct = m.optD("revenue_growth_pct"),
                    revenueAccelerationPct = m.optD("revenue_acceleration_pct"),
                    epsGrowthPct = m.optD("eps_growth_pct"),
                    grossMarginPct = m.optD("gross_margin_pct"),
                    operatingMarginTrendPts = m.optD("operating_margin_trend_pts"),
                    fcfMarginPct = m.optD("fcf_margin_pct"),
                    debtToEquity = m.optD("debt_to_equity"),
                    currentRatio = m.optD("current_ratio"),
                    fcfPositive = m.optB("fcf_positive"),
                    cashToDebt = m.optD("cash_to_debt"),
                    peVsSectorPct = m.optD("pe_vs_sector_pct"),
                    peg = m.optD("peg"),
                    psVsSectorPct = m.optD("ps_vs_sector_pct"),
                    institutionalOwnershipPct = m.optD("institutional_ownership_pct"),
                    institutionalChangePct = m.optD("institutional_change_pct"),
                    insiderNetBuying = m.optB("insider_net_buying"),
                    relativeStrength6mPct = m.optD("relative_strength_6m_pct"),
                    volumeTrendPct = m.optD("volume_trend_pct"),
                    catalysts = cats
                )
            }
            if (secs.isEmpty()) return@withContext false
            val label = SimpleDateFormat("MMM d, h:mm a", Locale.US).format(Date())
            DemoData.installSnapshot(secs, mets, label)
            true
        } catch (e: Exception) {
            false
        }
    }
}
