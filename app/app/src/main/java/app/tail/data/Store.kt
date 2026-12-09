package app.tail.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Local state: install id (the backend's only identity) and recent scans. */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("tail", Context.MODE_PRIVATE)

    val installId: String
        get() = prefs.getString("install_id", null) ?: UUID.randomUUID().toString().also { prefs.edit().putString("install_id", it).apply() }

    data class Recent(val address: String, val name: String, val symbol: String, val imageUrl: String?, val level: Level?, val priceUsd: Double?, val change24hPct: Double?)

    fun recents(): List<Recent> {
        val arr = runCatching { JSONArray(prefs.getString("recents", "[]")) }.getOrDefault(JSONArray())
        return arr.objects().map {
            Recent(it.optString("address"), it.optString("name"), it.optString("symbol"), it.strOrNull("imageUrl"),
                it.strOrNull("level")?.let { l -> Level.parse(l) }, it.num("priceUsd"), it.num("change24hPct"))
        }
    }

    fun addRecent(t: TokenAnalysis) {
        val levelWire = when (t.verdict.level) { Level.SAFE -> "safe"; Level.CAUTION -> "caution"; Level.HIGH_RISK -> "high_risk" }
        val item = JSONObject().put("address", t.address).put("name", t.name).put("symbol", t.symbol)
            .put("level", levelWire)
        t.imageUrl?.let { item.put("imageUrl", it) }
        t.market.priceUsd?.let { item.put("priceUsd", it) }
        t.market.change24hPct?.let { item.put("change24hPct", it) }
        val out = JSONArray().put(item)
        recents().filter { it.address != t.address }.take(9).forEach { r ->
            out.put(JSONObject().put("address", r.address).put("name", r.name).put("symbol", r.symbol).apply {
                r.imageUrl?.let { put("imageUrl", it) }
                r.level?.let { put("level", when (it) { Level.SAFE -> "safe"; Level.CAUTION -> "caution"; Level.HIGH_RISK -> "high_risk" }) }
                r.priceUsd?.let { put("priceUsd", it) }
                r.change24hPct?.let { put("change24hPct", it) }
            })
        }
        prefs.edit().putString("recents", out.toString()).apply()
    }

    fun clearRecents() = prefs.edit().remove("recents").apply()
}
