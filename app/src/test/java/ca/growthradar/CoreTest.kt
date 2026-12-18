package ca.growthradar

import ca.growthradar.core.Catalyst
import ca.growthradar.core.Metrics
import ca.growthradar.core.PortfolioMath
import ca.growthradar.core.Scoring
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class CoreTest {
    private val full = Metrics(
        revenueGrowthPct = 40.0, revenueAccelerationPct = 10.0, epsGrowthPct = 30.0,
        grossMarginPct = 60.0, operatingMarginTrendPts = 3.0, fcfMarginPct = 20.0,
        debtToEquity = 0.3, currentRatio = 2.5, fcfPositive = true, cashToDebt = 1.0,
        peVsSectorPct = -20.0, peg = 0.9, psVsSectorPct = -10.0,
        institutionalOwnershipPct = 60.0, institutionalChangePct = 5.0, insiderNetBuying = true,
        relativeStrength6mPct = 20.0, volumeTrendPct = 30.0,
        catalysts = listOf(Catalyst("x", true)))

    @Test fun strongCompanyScoresHigh() {
        val r = Scoring.compute(full, 20.0)
        assertTrue("total=${r.total}", r.total >= 75)
        assertEquals(1.0, r.confidence, 0.001)
    }

    @Test fun missingDataLowersConfidence() {
        val r = Scoring.compute(Metrics(), 20.0)
        assertTrue(r.confidence < 0.3)
        assertTrue(r.missing.contains("revenue_earnings"))
        assertEquals(null, r.factors.first { it.key == "revenue_earnings" }.score)
    }

    @Test fun momentumWeightIsCapped() {
        val low = Scoring.compute(full.copy(relativeStrength6mPct = -30.0, volumeTrendPct = -20.0), 20.0)
        val high = Scoring.compute(full, 20.0)
        assertTrue(high.total - low.total <= 5.5)
    }

    @Test fun averageCostAndPartialSell() {
        val p = PortfolioMath.Position()
        p.buy(100.0, 10.0); p.buy(100.0, 20.0)
        assertEquals(15.0, p.avgCost, 0.001); assertEquals(200.0, p.qty, 0.001)
        val pnl = p.sell(50.0, 30.0)
        assertEquals(750.0, pnl, 0.001); assertEquals(150.0, p.qty, 0.001)
    }

    @Test fun sellTooMuchThrows() {
        val p = PortfolioMath.Position(); p.buy(10.0, 5.0)
        try { p.sell(11.0, 5.0); fail("expected throw") } catch (e: IllegalArgumentException) { }
    }

    @Test fun currencyRequiresRate() {
        assertEquals(136.0, PortfolioMath.convert(100.0, 1.36), 0.001)
        try { PortfolioMath.convert(100.0, null); fail("expected throw") } catch (e: IllegalArgumentException) { }
    }

    @Test fun milestones() {
        assertEquals(listOf(25.0, 50.0), PortfolioMath.milestonesHit(60.0, listOf(25.0, 50.0, 75.0, 100.0)))
    }

    @Test fun postSaleHypothetical() {
        val s = PortfolioMath.postSaleStats(10.0, 14.0, 100.0)
        assertEquals(40.0, s.moveSinceSalePct, 0.001)
        assertEquals(400.0, s.hypotheticalDifference, 0.001)
        assertTrue(s.hypotheticalLabel.contains("not a realized return"))
    }

    @Test fun demoUniverseScores() {
        val nvda = ca.growthradar.core.DemoData.security("NVDA")!!
        val r = ca.growthradar.core.DemoData.score(nvda)
        assertTrue(r.total in 65.0..85.0)
        val nano = ca.growthradar.core.DemoData.security("NANO.TO")!!
        val rn = ca.growthradar.core.DemoData.score(nano)
        assertTrue(rn.confidence < 0.8 && rn.missing.isNotEmpty())
    }
}
