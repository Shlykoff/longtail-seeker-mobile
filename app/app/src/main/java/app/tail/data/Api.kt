package app.tail.data

import app.tail.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder

/** [retryable]: failed fast, so asking again may work (dropped connection, 502-504). A timeout is never retried: the user already waited long enough. */
class ApiException(val code: String, message: String, val status: Int = 0, val retryable: Boolean = false) : Exception(message)

/** Thin client over the Cloud Functions backend. No accounts: the install id is the only identity. */
class Api(private val installId: String, private val base: String = BuildConfig.API_BASE) {

    /** Requests are read-only unless they change data, so GETs get one more try after a fast failure. */
    private suspend fun call(method: String, path: String, query: Map<String, String> = emptyMap(), body: JSONObject? = null): JSONObject {
        val attempts = if (method == "GET") 2 else 1
        var n = 0
        while (true) {
            try {
                return once(method, path, query, body)
            } catch (e: ApiException) {
                if (!e.retryable || ++n >= attempts) throw e
                delay(RETRY_PAUSE_MS)
            }
        }
    }

    private suspend fun once(method: String, path: String, query: Map<String, String>, body: JSONObject?): JSONObject =
        withContext(Dispatchers.IO) {
            val qs = if (query.isEmpty()) "" else "?" + query.entries.joinToString("&") { "${it.key}=${URLEncoder.encode(it.value, "UTF-8")}" }
            val conn = URL(base + path + qs).openConnection() as HttpURLConnection
            try {
                conn.requestMethod = method
                conn.connectTimeout = CONNECT_TIMEOUT_MS
                conn.readTimeout = READ_TIMEOUT_MS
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
                    throw ApiException(e?.optString("code") ?: "http_$status", e?.optString("message") ?: "Request failed ($status).", status, retryable = status in 502..504)
                }
                json ?: throw ApiException("bad_response", "The server sent an unreadable response.", status)
            } catch (e: SocketTimeoutException) {
                throw ApiException("timeout", "The server is taking too long. Try again in a moment.")
            } catch (e: IOException) {
                throw ApiException("network", "No connection to the server. Check your network and try again.", retryable = true)
            } finally {
                conn.disconnect()
            }
        }

    /** The request and its parsing both run off the main thread: a 100-row list is a lot of JSON to walk on the UI thread. */
    private suspend fun <T> get(path: String, query: Map<String, String> = emptyMap(), parse: (JSONObject) -> T): T {
        val json = call("GET", path, query)
        return withContext(Dispatchers.Default) {
            try { parse(json) } catch (e: JSONException) { throw ApiException("bad_response", "The server sent an unreadable response.") }
        }
    }

    suspend fun token(address: String) = get("/token/$address", parse = ::parseTokenAnalysis)
    suspend fun holders(address: String, limit: Int = 10) = get("/token/$address/holders", mapOf("limit" to "$limit"), ::parseHolders)
    suspend fun prices(addresses: List<String>) = get("/prices", mapOf("addresses" to addresses.joinToString(",")), ::parsePrices)

    /** One page of holdings, biggest first; [cursor] is the previous page's `next` (null = the first page). */
    suspend fun portfolio(wallet: String, limit: Int = 50, cursor: String? = null) = get("/portfolio/$wallet", pageQuery(limit, cursor), ::parsePortfolio)

    /** One page of tokenized assets by market cap, or search matches best first when [q] is not empty. */
    suspend fun rwaPage(type: String?, q: String, limit: Int, cursor: String?) =
        get("/rwa", pageQuery(limit, cursor) + listOfNotNull(type?.let { "type" to it }, q.takeIf { it.isNotEmpty() }?.let { "q" to it }), ::parseRwaPage)

    suspend fun rwaDetail(id: String, days: Int) = get("/rwa/$id", mapOf("days" to "$days"), ::parseRwaDetail)

    suspend fun alerts() = get("/alerts") { j -> j.optJSONArray("alerts").objects().map(::parseAlert) }
    suspend fun createAlert(token: String, kind: AlertKind, threshold: Double, swap: Boolean) =
        parseAlert(call("POST", "/alerts", body = JSONObject().put("token", token).put("kind", kind.wire).put("threshold", threshold).put("swap", swap)).getJSONObject("alert"))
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

    private fun pageQuery(limit: Int, cursor: String?) = buildMap { put("limit", "$limit"); if (cursor != null) put("cursor", cursor) }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 10_000
        const val READ_TIMEOUT_MS = 25_000
        const val RETRY_PAUSE_MS = 400L
    }
}
