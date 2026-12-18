package ca.growthradar.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import ca.growthradar.core.DemoData
import ca.growthradar.core.PortfolioMath
import ca.growthradar.core.Scoring
import ca.growthradar.core.Security

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) { GrowthApp() }
            }
        }
    }
}

fun money(v: Double): String = String.format("%,.2f", v)
fun pct(v: Double): String = (if (v >= 0) "+" else "") + String.format("%.1f%%", v)

@Composable
fun DemoBanner(vm: GrowthViewModel) {
    val version = DemoData.version.value
    val refreshing by vm.refreshing.collectAsState()
    if (DemoData.liveCount > 0) {
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1B4332)), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(10.dp)) {
                Text("LIVE DATA — ${DemoData.liveCount} US stocks live via Finnhub (backend snapshot ${DemoData.lastSyncLabel}). TSX names still show DEMO fixtures: not covered by the free Finnhub plan.",
                    style = MaterialTheme.typography.bodySmall, color = Color(0xFFB7E4C7))
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = { vm.refreshData() }, enabled = !refreshing) {
                    Text(if (refreshing) "Refreshing…" else "Refresh now")
                }
            }
        }
    } else {
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF5A3B00)), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(10.dp)) {
                Text("DEMO DATA — showing test fixtures while the live server wakes up. Live prices swap in automatically within a few minutes; no need to reopen the app.",
                    style = MaterialTheme.typography.bodySmall, color = Color(0xFFFFD98A))
                Spacer(Modifier.height(6.dp))
                Button(onClick = { vm.refreshData() }, enabled = !refreshing) {
                    Text(if (refreshing) "Waking the server… keep the app open" else "Wake server / Refresh")
                }
            }
        }
    }
}

@Composable
fun ScoreChip(score: Double) {
    val color = when {
        score >= 75 -> Color(0xFF2E7D32); score >= 65 -> Color(0xFF558B2F)
        score >= 50 -> Color(0xFFEF6C00); else -> Color(0xFFC62828)
    }
    Card(colors = CardDefaults.cardColors(containerColor = color)) {
        Text(String.format("%.0f", score), modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            fontWeight = FontWeight.Bold, color = Color.White)
    }
}

@Composable
fun SecurityRow(sec: Security, onClick: () -> Unit) {
    val score = DemoData.score(sec)
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${sec.ticker} — ${sec.name}", fontWeight = FontWeight.Bold)
                Text("${sec.exchange} · ${sec.sectorLabel}", style = MaterialTheme.typography.bodySmall)
                Text("${money(sec.price)} ${sec.currency} · Mkt cap ${sec.marketCapM}M · ${sec.dataStatus}",
                    style = MaterialTheme.typography.bodySmall)
            }
            Column { ScoreChip(score.total); Text(score.label, style = MaterialTheme.typography.labelSmall) }
        }
    }
}

@Composable
fun GrowthApp(vm: GrowthViewModel = viewModel()) {
    var tab by remember { mutableStateOf(0) }
    var selected by remember { mutableStateOf<String?>(null) }
    val tabs = listOf("Dashboard", "Discover", "Portfolio", "Missed", "More")
    val tabIcons = listOf(
        Icons.Filled.Home,
        Icons.Filled.Search,
        Icons.Filled.PieChart,
        Icons.Filled.History,
        Icons.Filled.MoreHoriz
    )
    Scaffold(bottomBar = {
        NavigationBar {
            tabs.forEachIndexed { i, label ->
                NavigationBarItem(selected = tab == i, onClick = { tab = i; selected = null },
                    label = { Text(label) },
                    icon = { Icon(tabIcons[i], contentDescription = label) },
                    alwaysShowLabel = true)
            }
        }
    }) { pad ->
        Column(modifier = Modifier.padding(pad).padding(12.dp)) {
            val sel = selected
            key(DemoData.version.value) {
            if (sel != null) {
                StockDetailScreen(sel, vm, onBack = { selected = null })
            } else when (tab) {
                0 -> DashboardScreen(vm, onOpen = { selected = it })
                1 -> DiscoverScreen(vm, onOpen = { selected = it })
                2 -> PortfolioScreen(vm, onOpen = { selected = it })
                3 -> MissedScreen(vm)
                else -> MoreScreen(vm, onOpen = { selected = it })
            }
            }
        }
    }
}

@Composable
fun DashboardScreen(vm: GrowthViewModel, onOpen: (String) -> Unit) {
    val holdings by vm.holdings.collectAsState()
    val sold by vm.soldPositions.collectAsState()
    val alerts by vm.alerts.collectAsState()
    val totalValue = holdings.sumOf { h -> (DemoData.security(h.ticker)?.price ?: 0.0) * h.qty }
    val totalCost = holdings.sumOf { h -> h.avgCost * h.qty }
    val unreal = totalValue - totalCost
    val top = DemoData.securities.sortedByDescending { DemoData.score(it, vm.weights).total }.take(5)
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("AI GrowthRadar", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        item { DemoBanner(vm) }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Portfolio value (latest prices): ${money(totalValue)}")
                    Text("Unrealized: ${money(unreal)} (${if (totalCost > 0) pct(unreal / totalCost * 100) else "—"})")
                    Text("Holdings needing review: ${holdings.count { h -> val p = DemoData.security(h.ticker)?.price ?: 0.0; PortfolioMath.milestonesHit(PortfolioMath.pctChange(h.avgCost, p), vm.milestones).isNotEmpty() }} at a profit milestone")
                    Text("Missed Opportunity Tracker: ${sold.size} sold compan${if (sold.size == 1) "y" else "ies"} still monitored")
                    Text("Alerts: ${alerts.size} recorded")
                }
            }
        }
        item { Text("Top GrowthRadar candidates", fontWeight = FontWeight.Bold) }
        items(top) { sec -> SecurityRow(sec) { onOpen(sec.ticker) } }
        item {
            Text("Research tool only — not financial advice. Scores are deterministic and evidence-based; demo figures are fixtures.",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun DiscoverScreen(vm: GrowthViewModel, onOpen: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    var sector by remember { mutableStateOf<String?>(null) }
    var underCap by remember { mutableStateOf(false) }
    val sectors = DemoData.securities.map { it.sectorLabel }.distinct()
    val list = DemoData.securities.filter { s ->
        (query.isBlank() || s.ticker.contains(query, true) || s.name.contains(query, true)) &&
        (sector == null || s.sectorLabel == sector) &&
        (!underCap || s.price <= vm.priceCap)
    }.sortedByDescending { DemoData.score(it, vm.weights).total }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("AI Discover", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        item { DemoBanner(vm) }
        item {
            OutlinedTextField(query, { query = it }, label = { Text("Search ticker or company") }, modifier = Modifier.fillMaxWidth())
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { sector = null }) { Text("All sectors") }
                sectors.take(3).forEach { s -> OutlinedButton(onClick = { sector = s }) { Text(s.take(14)) } }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { underCap = !underCap }) {
                    Text(if (underCap) "Under $${vm.priceCap.toInt()} ✓ (tap to show all)" else "Showing all prices (tap for under $${vm.priceCap.toInt()})")
                }
            }
        }
        if (list.isEmpty()) item { Text("No companies match these filters in the current data.") }
        items(list) { sec -> SecurityRow(sec) { onOpen(sec.ticker) } }
    }
}

@Composable
fun StockDetailScreen(ticker: String, vm: GrowthViewModel, onBack: () -> Unit) {
    val sec = DemoData.security(ticker) ?: run { Text("Unknown ticker"); return }
    val m = DemoData.metricsFor(ticker)
    val score = DemoData.score(sec, vm.weights)
    val watchlist by vm.watchlist.collectAsState()
    val watching = watchlist.any { it.ticker == ticker }
    var showTrade by remember { mutableStateOf(false) }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { OutlinedButton(onClick = onBack) { Text("← Back") } }
        item {
            Column {
                Text("${sec.ticker} — ${sec.name}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("${sec.exchange} · ${sec.currency} · ${sec.sectorLabel}")
                Text("Price: ${money(sec.price)} ${sec.currency} [DEMO fixture — not a live price]")
                Text("Market cap: ${sec.marketCapM}M")
            }
        }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ScoreChip(score.total)
                        Column {
                            Text(score.label, fontWeight = FontWeight.Bold)
                            Text("Confidence ${score.confidence} · Weights configurable in Settings")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    score.factors.forEach { f ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${f.label} (${f.weight})", style = MaterialTheme.typography.bodySmall)
                            Text(f.score?.let { String.format("%.0f", it) } ?: "Not available",
                                style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        }
                        Text(f.explanation, style = MaterialTheme.typography.labelSmall)
                    }
                    if (score.missing.isNotEmpty()) Text("Missing data lowers confidence: ${score.missing.joinToString()}",
                        style = MaterialTheme.typography.labelSmall, color = Color(0xFFFFB74D))
                }
            }
        }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Assessment: ${Scoring.recommendation(score, m)}", fontWeight = FontWeight.Bold)
                    Text("Rule-based over the deterministic score, valuation and financial health — never sentiment alone. Entry range: not calculated (insufficient valuation history) — never invented.")
                    Text("Early growth signals:")
                    val signals = buildList {
                        if ((m.revenueAccelerationPct ?: 0.0) > 3) add("• Revenue accelerating (${m.revenueAccelerationPct} pts)")
                        if ((m.institutionalChangePct ?: 0.0) > 2) add("• Institutional ownership rising")
                        if (m.insiderNetBuying == true) add("• Net insider buying reported")
                        if ((m.volumeTrendPct ?: 0.0) > 20) add("• Unusual volume trend")
                    }
                    if (signals.isEmpty()) Text("• None detected in current data") else signals.forEach { Text(it) }
                    Text("Risks:")
                    buildList {
                        if (m.fcfPositive == false) add("• Negative free cash flow (cash burn)")
                        if ((m.psVsSectorPct ?: 0.0) > 100) add("• Valuation far above sector median")
                        if ((m.debtToEquity ?: 0.0) > 1.0) add("• Elevated debt/equity (${m.debtToEquity})")
                        if (score.missing.isNotEmpty()) add("• Data gaps reduce confidence")
                    }.ifEmpty { listOf("• No major risks flagged in current data") }.forEach { Text(it) }
                    Text("Sources: demo provider fixture (labelled DEMO), retrieved on device. With a licensed provider, each claim links to its filing/release with publication date.")
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.toggleWatch(ticker, watching) }) { Text(if (watching) "Watching ✓" else "Add to watchlist") }
                Button(onClick = { vm.generateRecommendation(ticker) }) { Text("Record assessment") }
                Button(onClick = { showTrade = !showTrade }) { Text("Buy / Sell") }
            }
        }
        if (showTrade) item { TradeCard(ticker, vm) }
    }
}

@Composable
fun TradeCard(ticker: String, vm: GrowthViewModel) {
    var qty by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var account by remember { mutableStateOf("tfsa") }
    var reason by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Record a transaction (manual entry — no brokerage connection, no trading)", fontWeight = FontWeight.Bold)
            OutlinedTextField(qty, { qty = it }, label = { Text("Quantity") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(price, { price = it }, label = { Text("Price per share") }, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("tfsa", "rrsp", "non-registered").forEach { a ->
                    OutlinedButton(onClick = { account = a }) { Text(if (account == a) "$a ✓" else a) }
                }
            }
            OutlinedTextField(reason, { reason = it }, label = { Text("Reason (for sells — kept with the record)") }, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val q = qty.toDoubleOrNull(); val p = price.toDoubleOrNull()
                    if (q != null && p != null && q > 0) { vm.buy(ticker, q, p, account, ""); msg = "Buy recorded." }
                    else msg = "Enter a valid quantity and price."
                }) { Text("Buy") }
                Button(onClick = {
                    val q = qty.toDoubleOrNull(); val p = price.toDoubleOrNull()
                    if (q != null && p != null && q > 0) { vm.sell(ticker, q, p, account, reason); msg = "Sale recorded — position moved to Missed Opportunity Tracker." }
                    else msg = "Enter a valid quantity and price."
                }) { Text("Sell") }
            }
            if (msg.isNotEmpty()) Text(msg, style = MaterialTheme.typography.bodySmall)
            Text("Account note: TFSA/RRSP eligibility, withholding tax and currency effects vary by security — verify independently; this app does not give tax advice.",
                style = MaterialTheme.typography.labelSmall)
        }
    }
}
