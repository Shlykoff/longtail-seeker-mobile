package app.tail.data

import org.json.JSONArray
import org.json.JSONObject

// Models for the backend contract in functions/API.md. Every number can be null: unknown is shown as unknown, never as a pass.

enum class Level { SAFE, CAUTION, HIGH_RISK;
    companion object {
        fun parse(s: String?) = when (s) { "safe" -> SAFE; "high_risk" -> HIGH_RISK; else -> CAUTION }
    }
}

enum class CheckStatus { PASS, WARN, FAIL, UNKNOWN;
    companion object {
        fun parse(s: String?) = when (s) { "pass" -> PASS; "warn" -> WARN; "fail" -> FAIL; else -> UNKNOWN }
    }
}

data class Check(val id: String, val label: String, val status: CheckStatus, val detail: String)

data class Verdict(val score: Int, val level: Level, val headline: String, val checks: List<Check>, val unknownCount: Int)

data class Market(
    val priceUsd: Double?, val change24hPct: Double?, val liquidityUsd: Double?, val volume24hUsd: Double?,
    val poolAddress: String?, val poolName: String?,
)

data class HolderStats(val count: Double?, val top10Pct: Double?, val devPct: Double?, val distribution: Map<String, Double>)

data class TokenAnalysis(
    val address: String, val name: String, val symbol: String, val imageUrl: String?,
    val verified: Boolean, val established: Boolean, val gtScore: Double?,
    val market: Market, val holders: HolderStats, val verdict: Verdict, val launchpad: Boolean,
)

data class HolderRow(val rank: Int, val address: String, val percentage: Double?, val explorerUrl: String?)

data class HoldersResponse(
    val fromTopHolders: Boolean, val holders: List<HolderRow>, val distribution: Map<String, Double>, val count: Double?,
)

data class PriceRow(val priceUsd: Double?, val change24hPct: Double?, val reserveUsd: Double?)

data class RiskBrief(val level: Level, val score: Int, val headline: String)

data class Holding(
    val address: String, val symbol: String, val name: String, val isNative: Boolean,
    val balance: Double?, val priceUsd: Double?, val valueUsd: Double?, val change24hPct: Double?, val risk: RiskBrief?,
)

/** Identity of a row in the paged list. A holding always has an address; the fallback only keeps a malformed row from sharing a key. */
val Holding.key: String get() = address.ifBlank { "symbol:$symbol" }

data class Pnl(val realizedUsd: Double?, val unrealizedUsd: Double?)

/** One page of holdings. The total value, PnL and [total] describe the whole wallet; [redFlagCount] only this page's checked rows. */
data class Portfolio(
    val totalValueUsd: Double?, val holdings: List<Holding>, val redFlagCount: Int, val pnl: Pnl?,
    val total: Int?, val next: String?,
)

data class RwaRow(
    val id: String, val symbol: String, val name: String, val assetType: String?, val imageUrl: String?,
    val priceUsd: Double?, val change24hPct: Double?, val change7dPct: Double?,
    val marketCapUsd: Double?, val volume24hUsd: Double?, val high24hUsd: Double?, val low24hUsd: Double?,
)

data class ChartPoint(val t: Long, val price: Double)

data class OnSolana(
    val address: String, val symbol: String, val name: String, val issuer: String?,
    val priceUsd: Double?, val liquidityUsd: Double?, val premiumPct: Double?,
)

data class RwaDetail(val row: RwaRow, val chartDays: Int, val chart: List<ChartPoint>, val onSolana: List<OnSolana>)

enum class AlertKind(val wire: String) {
    PRICE_ABOVE("price_above"), PRICE_BELOW("price_below"), LIQUIDITY_BELOW("liquidity_below"), TOP10_ABOVE("top10_above");
    companion object { fun parse(s: String?) = entries.firstOrNull { it.wire == s } ?: PRICE_ABOVE }
}

data class AlertItem(
    val id: String, val token: String, val symbol: String, val name: String, val kind: AlertKind,
    val threshold: Double, val createdAt: Long, val firedAt: Long?, val firedValue: Double?,
    /** Live price and liquidity of the token for an active alert (null once it fired, or when unavailable). */
    val nowPriceUsd: Double?, val nowLiquidityUsd: Double?,
    /** Swap shortcut: the push for this alert carries a "Buy 1 SOL" action. */
    val swap: Boolean = false,
)

data class SwapOrder(val transactionBase64: String?, val requestId: String?, val outAmount: Long?, val inAmount: Long?)

// ---- JSON helpers ----

fun JSONObject.num(key: String): Double? =
    if (!has(key) || isNull(key)) null else when (val v = get(key)) {
        is Number -> v.toDouble()
        is String -> v.toDoubleOrNull()
        else -> null
    }

fun JSONObject.strOrNull(key: String): String? = if (!has(key) || isNull(key)) null else optString(key).ifEmpty { null }

fun JSONObject.obj(key: String): JSONObject? = optJSONObject(key)

fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

private fun JSONObject.numMap(): Map<String, Double> =
    keys().asSequence().mapNotNull { k -> num(k)?.let { k to it } }.toMap()

fun parseVerdict(j: JSONObject) = Verdict(
    score = j.optInt("score"),
    level = Level.parse(j.optString("level")),
    headline = j.optString("headline"),
    checks = j.optJSONArray("checks").objects().map {
        Check(it.optString("id"), it.optString("label"), CheckStatus.parse(it.optString("status")), it.optString("detail"))
    },
    unknownCount = j.optInt("unknownCount"),
)

fun parseTokenAnalysis(j: JSONObject): TokenAnalysis {
    val m = j.obj("market") ?: JSONObject()
    val h = j.obj("holders") ?: JSONObject()
    return TokenAnalysis(
        address = j.optString("address"), name = j.optString("name"), symbol = j.optString("symbol"),
        imageUrl = j.strOrNull("imageUrl"), verified = j.optBoolean("verified"), established = j.optBoolean("established"),
        gtScore = j.num("gtScore"),
        market = Market(m.num("priceUsd"), m.num("change24hPct"), m.num("liquidityUsd"), m.num("volume24hUsd"), m.strOrNull("poolAddress"), m.strOrNull("poolName")),
        holders = HolderStats(h.num("count"), h.num("top10Pct"), h.num("devPct"), h.obj("distribution")?.numMap() ?: emptyMap()),
        verdict = parseVerdict(j.getJSONObject("verdict")),
        launchpad = j.has("launchpad") && !j.isNull("launchpad"),
    )
}

fun parseHolders(j: JSONObject) = HoldersResponse(
    fromTopHolders = j.optString("source") == "top_holders",
    holders = j.optJSONArray("holders").objects().map { HolderRow(it.optInt("rank"), it.optString("address"), it.num("percentage"), it.strOrNull("explorerUrl")) },
    distribution = j.obj("distribution")?.numMap() ?: emptyMap(),
    count = j.num("count"),
)

fun parsePrices(j: JSONObject): Map<String, PriceRow> {
    val p = j.obj("prices") ?: return emptyMap()
    return p.keys().asSequence().associateWith { k ->
        val r = p.getJSONObject(k); PriceRow(r.num("priceUsd"), r.num("change24hPct"), r.num("reserveUsd"))
    }
}

fun parsePortfolio(j: JSONObject) = Portfolio(
    totalValueUsd = j.num("totalValueUsd"),
    holdings = j.optJSONArray("holdings").objects().map {
        val r = it.obj("risk")
        Holding(
            it.optString("address"), it.optString("symbol"), it.optString("name"), it.optBoolean("isNative"),
            it.num("balance"), it.num("priceUsd"), it.num("valueUsd"), it.num("change24hPct"),
            r?.let { x -> RiskBrief(Level.parse(x.optString("level")), x.optInt("score"), x.optString("headline")) },
        )
    },
    redFlagCount = j.optInt("redFlagCount"),
    pnl = j.obj("pnl")?.let { Pnl(it.num("realizedUsd"), it.num("unrealizedUsd")) },
    total = j.num("total")?.toInt(),
    next = j.strOrNull("nextCursor"),
)

fun parseRwaRow(it: JSONObject) = RwaRow(
    id = it.optString("id"), symbol = it.optString("symbol"), name = it.optString("name"),
    assetType = it.strOrNull("assetType"), imageUrl = it.strOrNull("imageUrl"),
    priceUsd = it.num("priceUsd"), change24hPct = it.num("change24hPct"), change7dPct = it.num("change7dPct"),
    marketCapUsd = it.num("marketCapUsd"), volume24hUsd = it.num("volume24hUsd"),
    high24hUsd = it.num("high24hUsd"), low24hUsd = it.num("low24hUsd"),
)

fun parseRwaPage(j: JSONObject) = CursorPage(j.optJSONArray("items").objects().map(::parseRwaRow), j.num("total")?.toInt(), j.strOrNull("nextCursor"))

fun parseRwaDetail(j: JSONObject): RwaDetail {
    val chart = j.obj("chart")
    return RwaDetail(
        row = parseRwaRow(j),
        chartDays = chart?.optString("days")?.toIntOrNull() ?: 7,
        chart = chart?.optJSONArray("points").objects().map { ChartPoint(it.optLong("t"), it.optDouble("price")) },
        onSolana = j.optJSONArray("onSolana").objects().map {
            OnSolana(it.optString("address"), it.optString("symbol"), it.optString("name"), it.strOrNull("issuer"),
                it.num("priceUsd"), it.num("liquidityUsd"), it.num("premiumPct"))
        },
    )
}

fun parseAlert(it: JSONObject) = AlertItem(
    id = it.optString("id"), token = it.optString("token"), symbol = it.optString("symbol"), name = it.optString("name"),
    kind = AlertKind.parse(it.optString("kind")), threshold = it.optDouble("threshold"),
    createdAt = it.optLong("createdAt"), firedAt = if (it.isNull("firedAt")) null else it.optLong("firedAt"),
    firedValue = it.num("firedValue"),
    nowPriceUsd = it.obj("now")?.num("priceUsd"), nowLiquidityUsd = it.obj("now")?.num("liquidityUsd"),
    swap = it.optBoolean("swap"),
)

fun parseSwapOrder(j: JSONObject): SwapOrder {
    val o = j.optJSONObject("order") ?: JSONObject()
    return SwapOrder(o.strOrNull("transaction"), o.strOrNull("requestId"), o.num("outAmount")?.toLong(), o.num("inAmount")?.toLong())
}
