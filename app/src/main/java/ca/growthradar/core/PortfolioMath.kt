package ca.growthradar.core

/** Portfolio and missed-opportunity math — mirror of the backend module. */
object PortfolioMath {

    data class Position(var qty: Double = 0.0, var avgCost: Double = 0.0, var realizedPnl: Double = 0.0) {
        fun buy(qty: Double, price: Double) {
            require(qty > 0 && price >= 0) { "buy qty must be > 0 and price >= 0" }
            val total = avgCost * this.qty + price * qty
            this.qty += qty
            avgCost = if (this.qty == 0.0) 0.0 else total / this.qty
        }

        /** Returns realized P&L of this sale. */
        fun sell(qty: Double, price: Double): Double {
            require(qty > 0 && qty <= this.qty + 1e-9) { "sell qty must be > 0 and <= held qty" }
            val pnl = (price - avgCost) * qty
            realizedPnl += pnl
            this.qty -= qty
            if (this.qty <= 1e-9) { this.qty = 0.0; avgCost = 0.0 }
            return pnl
        }
    }

    fun pctChange(old: Double, new: Double): Double {
        require(old != 0.0) { "pct_change base is zero" }
        return (new - old) / old * 100.0
    }

    fun unrealizedPnl(pos: Position, currentPrice: Double): Double = (currentPrice - pos.avgCost) * pos.qty

    fun convert(amount: Double, rate: Double?): Double {
        require(rate != null) { "exchange rate not available" }
        return amount * rate
    }

    /** Profit milestones are REVIEW triggers, not sell instructions. */
    fun milestonesHit(gainPct: Double, milestones: List<Double>): List<Double> =
        milestones.sorted().filter { gainPct >= it }

    data class PostSaleStats(val moveSinceSalePct: Double, val hypotheticalDifference: Double) {
        val hypotheticalLabel: String =
            "Hypothetical comparison on the quantity actually sold — not a realized return"
    }

    fun postSaleStats(salePrice: Double, currentPrice: Double, qtySold: Double): PostSaleStats =
        PostSaleStats(
            moveSinceSalePct = Math.round(pctChange(salePrice, currentPrice) * 100) / 100.0,
            hypotheticalDifference = Math.round((currentPrice - salePrice) * qtySold * 100) / 100.0
        )
}
