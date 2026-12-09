package app.tail.widget

import android.content.Context
import app.tail.data.Api
import app.tail.data.Level
import app.tail.data.Portfolio
import app.tail.data.PriceRow
import app.tail.data.Store
import app.tail.ui.portfolio.dayChange

/** What the home-screen widget shows. [worst] is the highest risk among holdings, null when every holding is Safe. */
data class PortfolioSnapshot(val totalUsd: Double, val changePct: Double?, val flagged: Int, val worst: Level?, val updatedAt: Long)

/** The widget cannot reach the app's ViewModel, so the app leaves a small snapshot and the wallet address here. */
class WidgetStore(context: Context) {
    private val prefs = context.getSharedPreferences("tail_widget", Context.MODE_PRIVATE)

    var wallet: String?
        get() = prefs.getString("wallet", null)
        set(v) { prefs.edit().putString("wallet", v).apply() }

    fun snapshot(): PortfolioSnapshot? {
        val total = prefs.getString("total", null)?.toDoubleOrNull() ?: return null
        return PortfolioSnapshot(
            totalUsd = total,
            changePct = prefs.getString("change", null)?.toDoubleOrNull(),
            flagged = prefs.getInt("flagged", 0),
            worst = prefs.getString("worst", null)?.let { Level.parse(it) },
            updatedAt = prefs.getLong("updated", 0L),
        )
    }

    /** Stores the snapshot and appends it to the value history that feeds the sparkline (one point per 5 minutes at most). */
    fun save(s: PortfolioSnapshot) {
        val points = historyPoints().toMutableList()
        if (points.isNotEmpty() && s.updatedAt - points.last().first < HISTORY_STEP_MS) points[points.lastIndex] = s.updatedAt to s.totalUsd
        else points.add(s.updatedAt to s.totalUsd)
        prefs.edit()
            .putString("total", s.totalUsd.toString())
            .putString("change", s.changePct?.toString()).putInt("flagged", s.flagged)
            .putString("worst", when (s.worst) { Level.HIGH_RISK -> "high_risk"; Level.CAUTION -> "caution"; Level.SAFE -> "safe"; null -> null })
            .putLong("updated", s.updatedAt)
            .putString("history", points.takeLast(HISTORY_MAX).joinToString(",") { "${it.first}:${it.second}" })
            .apply()
    }

    fun history(): List<Double> = historyPoints().map { it.second }

    /** Disconnect: the widget must not keep showing a wallet the user signed out of. */
    fun clear() = prefs.edit().clear().apply()

    private fun historyPoints(): List<Pair<Long, Double>> =
        prefs.getString("history", "").orEmpty().split(",").mapNotNull {
            val (t, v) = it.split(":").takeIf { p -> p.size == 2 } ?: return@mapNotNull null
            (t.toLongOrNull() ?: return@mapNotNull null) to (v.toDoubleOrNull() ?: return@mapNotNull null)
        }

    companion object {
        private const val HISTORY_MAX = 48
        private const val HISTORY_STEP_MS = 5 * 60_000L
    }
}

object WidgetData {
    fun snapshotOf(p: Portfolio, prices: Map<String, PriceRow>, now: Long = System.currentTimeMillis()): PortfolioSnapshot? {
        val total = p.totalValueUsd ?: return null
        val levels = p.holdings.mapNotNull { it.risk?.level }
        val worst = when { Level.HIGH_RISK in levels -> Level.HIGH_RISK; Level.CAUTION in levels -> Level.CAUTION; else -> null }
        return PortfolioSnapshot(total, dayChange(p, prices)?.second, p.redFlagCount, worst, now)
    }

    /** Same two calls as the Portfolio tab. Null on any failure: the widget then keeps the last snapshot. */
    suspend fun fetch(context: Context, wallet: String): PortfolioSnapshot? = runCatching {
        val api = Api(Store(context).installId)
        val p = api.portfolio(wallet)
        val addrs = p.holdings.map { it.address }.filter { it.isNotBlank() }.distinct().take(30)
        val prices = if (addrs.isEmpty()) emptyMap() else runCatching { api.prices(addrs) }.getOrDefault(emptyMap())
        snapshotOf(p, prices)
    }.getOrNull()
}
