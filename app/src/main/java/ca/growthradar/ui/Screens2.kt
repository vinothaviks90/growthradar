package ca.growthradar.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import ca.growthradar.core.DemoData
import ca.growthradar.data.SnapshotClient
import ca.growthradar.core.PortfolioMath
import ca.growthradar.core.Scoring
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun dateStr(ts: Long): String = SimpleDateFormat("yyyy-MM-dd", Locale.CANADA).format(Date(ts))

@Composable
fun PortfolioScreen(vm: GrowthViewModel, onOpen: (String) -> Unit) {
    val holdings by vm.holdings.collectAsState()
    val txs by vm.transactions.collectAsState()
    val recs by vm.recommendations.collectAsState()
    val totalValue = holdings.sumOf { h -> (DemoData.security(h.ticker)?.price ?: 0.0) * h.qty }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Portfolio", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        item { DemoBanner(vm) }
        if (holdings.isEmpty()) item { Text("No holdings yet. Open a stock and use Buy / Sell to record a position.") }
        items(holdings) { h ->
            val sec = DemoData.security(h.ticker)
            val price = sec?.price
            val value = (price ?: 0.0) * h.qty
            val allocation = if (totalValue > 0) value / totalValue * 100 else 0.0
            Card(modifier = Modifier.fillMaxWidth().clickable { onOpen(h.ticker) }) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("${h.ticker} · ${h.accountType.uppercase()} · ${h.qty} shares @ avg ${money(h.avgCost)}", fontWeight = FontWeight.Bold)
                    if (price != null) {
                        val gain = PortfolioMath.pctChange(h.avgCost, price)
                        Text("Now ${money(price)} [${sec?.dataStatus ?: "DEMO"}] · Value ${money(value)} · ${pct(gain)} · Allocation ${String.format("%.1f", allocation)}%")
                        val hits = PortfolioMath.milestonesHit(gain, vm.milestones)
                        if (hits.isNotEmpty()) Text("Profit milestone reached: +${hits.max().toInt()}% — REVIEW trigger (thesis, valuation, concentration), not a sell instruction.",
                            style = MaterialTheme.typography.bodySmall)
                    } else Text("Current price not available — value not assumed.")
                    Text("Realized P&L so far: ${money(h.realizedPnl)}", style = MaterialTheme.typography.bodySmall)
                    if (h.thesis.isNotBlank()) Text("Thesis: ${h.thesis}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (recs.isNotEmpty()) {
            item { Text("Recommendation history (permanent — never rewritten)", fontWeight = FontWeight.Bold) }
            items(recs.take(10)) { r ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("${r.ticker}: ${r.recommendation} — ${dateStr(r.timestamp)} at ${money(r.priceAtRecommendation)} [${DemoData.security(r.ticker)?.dataStatus ?: "DEMO"}], score ${r.score}")
                        val now = DemoData.security(r.ticker)?.price
                        if (now != null) Text("Since then: ${pct(PortfolioMath.pctChange(r.priceAtRecommendation, now))} (benchmark comparison pending live data)",
                            style = MaterialTheme.typography.bodySmall)
                        if (r.risks.isNotBlank()) Text("Risks noted: ${r.risks}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        if (txs.isNotEmpty()) {
            item { Text("Recent transactions", fontWeight = FontWeight.Bold) }
            items(txs.take(10)) { t ->
                Text("${dateStr(t.timestamp)} · ${t.side.uppercase()} ${t.qty} ${t.ticker} @ ${money(t.price)} (${t.accountType})",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun MissedScreen(vm: GrowthViewModel) {
    val sold by vm.soldPositions.collectAsState()
    var filter by remember { mutableStateOf("all") }
    val filtered = sold.filter { sp ->
        val cur = DemoData.security(sp.ticker)?.price
        val now = vm.scoreOf(sp.ticker)?.total ?: 0.0
        when (filter) {
            "gainers" -> cur != null && cur > sp.salePrice
            "reentry" -> now > sp.scoreAtSale + 5
            "deteriorating" -> now < sp.scoreAtSale - 5
            else -> true
        }
    }.sortedByDescending { sp ->
        val cur = DemoData.security(sp.ticker)?.price ?: sp.salePrice
        PortfolioMath.pctChange(sp.salePrice, cur)
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Missed Opportunity Tracker", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        item { Text("Sold companies stay monitored for at least 12 months, so a good company you exited is never lost from view.",
            style = MaterialTheme.typography.bodySmall) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("all" to "All", "gainers" to "Biggest gainers", "reentry" to "Re-entry", "deteriorating" to "Deteriorating").forEach { (k, lbl) ->
                    OutlinedButton(onClick = { filter = k }) { Text(if (filter == k) "$lbl ✓" else lbl) }
                }
            }
        }
        if (filtered.isEmpty()) item { Text("Nothing here yet — sell a holding and it will be tracked here automatically.") }
        items(filtered) { sp ->
            val sec = DemoData.security(sp.ticker)
            val cur = sec?.price
            val now = vm.scoreOf(sp.ticker)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("${sp.ticker} — sold ${sp.qtySold} @ ${money(sp.salePrice)} on ${dateStr(sp.saleDate)}", fontWeight = FontWeight.Bold)
                    Text("Bought at avg ${money(sp.purchasePrice)} · Realized P&L ${money(sp.realizedPnl)}")
                    if (sp.reasonForSelling.isNotBlank()) Text("Reason for selling: ${sp.reasonForSelling}", style = MaterialTheme.typography.bodySmall)
                    if (cur != null) {
                        val st = PortfolioMath.postSaleStats(sp.salePrice, cur, sp.qtySold)
                        Text("Now ${money(cur)} [${sec?.dataStatus ?: "DEMO"}] — ${pct(st.moveSinceSalePct)} since sale")
                        Text("${st.hypotheticalLabel}: ${money(st.hypotheticalDifference)}", style = MaterialTheme.typography.bodySmall)
                    } else Text("Current price not available.")
                    if (now != null) {
                        Text("GrowthRadar score: ${sp.scoreAtSale} at sale → ${now.total} now (${now.label})")
                        Text(when {
                            now.total > sp.scoreAtSale + 5 -> "Re-entry candidate: fundamentals/score improved since your exit. Re-check valuation and whether your original reason for selling still holds."
                            now.total < sp.scoreAtSale - 5 -> "Thesis deteriorating since sale, regardless of price."
                            else -> "No material change in score since sale."
                        }, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
fun MoreScreen(vm: GrowthViewModel, onOpen: (String) -> Unit) {
    var section by remember { mutableStateOf("menu") }
    when (section) {
        "watchlist" -> { WatchlistSection(vm, onOpen) { section = "menu" } }
        "alerts" -> { AlertsSection(vm) { section = "menu" } }
        "chat" -> { ChatSection(vm) { section = "menu" } }
        "settings" -> { SettingsSection(vm) { section = "menu" } }
        else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { Text("More", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
            item { Button(onClick = { section = "watchlist" }, modifier = Modifier.fillMaxWidth()) { Text("Watchlist") } }
            item { Button(onClick = { section = "alerts" }, modifier = Modifier.fillMaxWidth()) { Text("Alerts") } }
            item { Button(onClick = { section = "chat" }, modifier = Modifier.fillMaxWidth()) { Text("AI Research Chat") } }
            item { Button(onClick = { section = "settings" }, modifier = Modifier.fillMaxWidth()) { Text("Settings") } }
            item { Text("AI GrowthRadar v1.0.0 — research & decision support only. Not financial advice; no trading, no brokerage connection.",
                style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
fun WatchlistSection(vm: GrowthViewModel, onOpen: (String) -> Unit, onBack: () -> Unit) {
    val watch by vm.watchlist.collectAsState()
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { OutlinedButton(onClick = onBack) { Text("← Back") } }
        item { Text("Watchlist", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        if (watch.isEmpty()) item { Text("Empty — add companies from Discover or a stock page.") }
        items(watch) { w -> DemoData.security(w.ticker)?.let { sec -> SecurityRow(sec) { onOpen(sec.ticker) } } }
    }
}

@Composable
fun AlertsSection(vm: GrowthViewModel, onBack: () -> Unit) {
    val alerts by vm.alerts.collectAsState()
    val holdings by vm.holdings.collectAsState()
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { OutlinedButton(onClick = onBack) { Text("← Back") } }
        item { Text("Alerts", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        items(holdings) { h ->
            val p = DemoData.security(h.ticker)?.price
            if (p != null && h.avgCost > 0) {
                val gain = PortfolioMath.pctChange(h.avgCost, p)
                PortfolioMath.milestonesHit(gain, vm.milestones).forEach { ms ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text("${h.ticker}: +${ms.toInt()}% profit milestone (now ${pct(gain)}). Review thesis, valuation and concentration — a review trigger, not a sell instruction.",
                            modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        if (alerts.isEmpty()) item { Text("No recorded alerts yet. Assessments and sales create alerts here (deduplicated for 24h).") }
        items(alerts) { a ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("${a.category} · ${dateStr(a.timestamp)}", style = MaterialTheme.typography.labelSmall)
                    Text(a.message, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun ChatSection(vm: GrowthViewModel, onBack: () -> Unit) {
    var input by remember { mutableStateOf("") }
    var log by remember { mutableStateOf(listOf("Ask me about the data — try \"Find companies below $50\" or \"Which stocks I sold are attractive again?\"")) }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { OutlinedButton(onClick = onBack) { Text("← Back") } }
        item { Text("AI Research Chat", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        item { Text("Answers are computed from the app's data with sources labelled. The chat never invents prices, news or scores.",
            style = MaterialTheme.typography.bodySmall) }
        items(log) { line -> Card(modifier = Modifier.fillMaxWidth()) { Text(line, modifier = Modifier.padding(10.dp)) } }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(input, { input = it }, label = { Text("Ask a question") }, modifier = Modifier.weight(1f))
                Button(onClick = {
                    if (input.isNotBlank()) { log = log + ("You: " + input) + vm.chatAnswer(input); input = "" }
                }) { Text("Ask") }
            }
        }
    }
}

@Composable
fun SettingsSection(vm: GrowthViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    var weights by remember { mutableStateOf(vm.weights) }
    var capText by remember { mutableStateOf(vm.priceCap.toInt().toString()) }
    var urlText by remember { mutableStateOf(vm.backendUrl) }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { OutlinedButton(onClick = onBack) { Text("← Back") } }
        item { Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        item { Text("GrowthRadar scoring weights (deterministic engine — changes apply immediately and are shown on every score)") }
        items(Scoring.DEFAULT_WEIGHTS.keys.toList()) { key ->
            val w = weights[key] ?: 0
            Column {
                Text("${Scoring.FACTOR_LABELS[key]}: $w")
                Slider(value = w.toFloat(), onValueChange = { weights = weights + (key to it.toInt()) },
                    valueRange = 0f..40f, steps = 39)
            }
        }
        item {
            Button(onClick = { vm.weights = weights }) { Text("Apply weights") }
        }
        item {
            OutlinedTextField(capText, { capText = it }, label = { Text("Discover price cap (your listing currency)") }, modifier = Modifier.fillMaxWidth())
        }
        item {
            Button(onClick = { capText.toDoubleOrNull()?.let { vm.priceCap = it } }) { Text("Apply price cap") }
        }
        item { Text("Profit milestones (review triggers): ${vm.milestones.joinToString { "+${it.toInt()}%" }}") }
        item {
            OutlinedTextField(urlText, { urlText = it }, label = { Text("Backend URL (live data server)") }, modifier = Modifier.fillMaxWidth())
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    SnapshotClient.saveBackendUrl(context, urlText)
                    vm.backendUrl = urlText.trim().trimEnd('/')
                    vm.refreshData()
                }) { Text("Save & refresh data") }
                OutlinedButton(onClick = { vm.refreshData() }) { Text("Refresh now") }
            }
        }
        item { Text("Data: the app loads a snapshot from the GrowthRadar backend. US stocks are LIVE via Finnhub (key stays on the server, never in the APK). TSX names are not covered by the free Finnhub plan and still show DEMO fixtures, labelled per stock. If the backend is unreachable, the on-device demo fixtures are used and labelled DEMO.") }
        item { Text("Accounts: TFSA / RRSP / non-registered are tracked per holding. Eligibility, withholding tax and currency effects vary — verify independently. This app provides no tax or legal advice and never executes trades.") }
    }
}
