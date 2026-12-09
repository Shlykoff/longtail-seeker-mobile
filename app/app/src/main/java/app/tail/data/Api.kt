package app.tail.data

import app.tail.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class ApiException(val code: String, message: String, val status: Int = 0) : Exception(message)

/** Thin client over the Cloud Functions backend. No accounts: the install id is the only identity. */
class Api(private val installId: String, private val base: String = BuildConfig.API_BASE) {

    private suspend fun call(method: String, path: String, query: Map<String, String> = emptyMap(), body: JSONObject? = null): JSONObject =
        withContext(Dispatchers.IO) {
            val qs = if (query.isEmpty()) "" else "?" + query.entries.joinToString("&") { "${it.key}=${URLEncoder.encode(it.value, "UTF-8")}" }
            val conn = URL(base + path + qs).openConnection() as HttpURLConnection
            try {
                conn.requestMethod = method
                conn.connectTimeout = 15_000
                conn.readTimeout = 30_000
                conn.setRequestProperty("accept", "application/json")
                conn.setRequestProperty("x-install-id", installId)
                if (body != null) {
                    conn.doOutput = true
                    conn.setRequestProperty("content-type", "application/json")
                    conn.outputStream.use { it.write(body.toString().toByteArray()) }
                }
                val status = conn.responseCode
                val text = (if (status in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val json = runCatching { JSONObject(text) }.getOrNull()
                if (status !in 200..299) {
                    val e = json?.optJSONObject("error")
                    throw ApiException(e?.optString("code") ?: "http_$status", e?.optString("message") ?: "Request failed ($status).", status)
                }
                json ?: throw ApiException("bad_response", "The server sent an unreadable response.", status)
            } catch (e: IOException) {
                throw ApiException("network", "No connection to the server. Check your network and try again.")
            } finally {
                conn.disconnect()
            }
        }

    suspend fun token(address: String) = parseTokenAnalysis(call("GET", "/token/$address"))
    suspend fun holders(address: String, limit: Int = 10) = parseHolders(call("GET", "/token/$address/holders", mapOf("limit" to "$limit")))
    suspend fun prices(addresses: List<String>) = parsePrices(call("GET", "/prices", mapOf("addresses" to addresses.joinToString(","))))
    suspend fun portfolio(wallet: String) = parsePortfolio(call("GET", "/portfolio/$wallet"))
    suspend fun rwaList(type: String?) = parseRwaList(call("GET", "/rwa", if (type == null) emptyMap() else mapOf("type" to type)))
    suspend fun rwaDetail(id: String, days: Int) = parseRwaDetail(call("GET", "/rwa/$id", mapOf("days" to "$days")))

    suspend fun alerts() = call("GET", "/alerts").optJSONArray("alerts").objects().map(::parseAlert)
    suspend fun createAlert(token: String, kind: AlertKind, threshold: Double) =
        parseAlert(call("POST", "/alerts", body = JSONObject().put("token", token).put("kind", kind.wire).put("threshold", threshold)).getJSONObject("alert"))
    suspend fun deleteAlert(id: String) { call("DELETE", "/alerts/$id") }
    suspend fun registerDevice(fcmToken: String) { call("PUT", "/device", body = JSONObject().put("fcmToken", fcmToken)) }

    suspend fun swapOrder(inputMint: String, outputMint: String, amount: Long, taker: String? = null): SwapOrder {
        val q = mutableMapOf("inputMint" to inputMint, "outputMint" to outputMint, "amount" to "$amount")
        if (taker != null) q["taker"] = taker
        return parseSwapOrder(call("GET", "/swap/order", q))
    }
    suspend fun swapExecute(signedTransactionBase64: String, requestId: String): JSONObject =
        call("POST", "/swap/execute", body = JSONObject().put("signedTransaction", signedTransactionBase64).put("requestId", requestId))

    suspend fun health() = call("GET", "/health")
}
