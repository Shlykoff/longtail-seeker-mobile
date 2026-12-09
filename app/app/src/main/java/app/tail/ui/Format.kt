package app.tail.ui

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10

private val US = DecimalFormatSymbols(Locale.US)
private fun fmt(pattern: String, v: Double) = DecimalFormat(pattern, US).format(v)

/** $0.0231, $0.000042, $4,572.12. Tiny prices keep two significant digits. */
fun usd(v: Double?): String {
    if (v == null) return "n/a"
    val a = abs(v)
    return when {
        a == 0.0 -> "$0"
        a >= 1000 -> "$" + fmt("#,##0.00", v)
        a >= 1 -> "$" + fmt("0.00", v)
        a >= 0.01 -> "$" + fmt("0.0000", v).trimEnd('0').let { if (it.endsWith(".")) it + "00" else it }.let { if (it.substringAfter('.').length < 2) it + "0" else it }
        else -> {
            val digits = (-floor(log10(a))).toInt() + 1
            "$" + fmt("0." + "0".repeat(digits.coerceAtMost(10)), v)
        }
    }
}

/** $1.02M, $12.0K, $412. */
fun usdCompact(v: Double?): String {
    if (v == null) return "n/a"
    val a = abs(v)
    return when {
        a >= 1e12 -> "$" + fmt("0.00", v / 1e12) + "T"
        a >= 1e9 -> "$" + fmt("0.00", v / 1e9) + "B"
        a >= 1e6 -> "$" + fmt("0.00", v / 1e6) + "M"
        a >= 1e3 -> "$" + fmt("0.0", v / 1e3) + "K"
        else -> "$" + fmt("0", v)
    }
}

fun usdWhole(v: Double?): String = if (v == null) "n/a" else "$" + fmt("#,##0.00", v)

fun signedUsd(v: Double?): String = if (v == null) "n/a" else (if (v >= 0) "+" else "-") + "$" + fmt("#,##0.00", abs(v))

fun pct(v: Double?, signed: Boolean = true): String =
    if (v == null) "n/a" else (if (signed && v >= 0) "+" else "") + fmt("0.0", v) + "%"

fun pct2(v: Double?): String = if (v == null) "n/a" else fmt("0.00", v) + "%"

fun count(v: Double?): String = if (v == null) "n/a" else fmt("#,##0", v)

fun amount(v: Double?): String = when {
    v == null -> "n/a"
    abs(v) >= 100 -> fmt("#,##0", v)
    abs(v) >= 1 -> fmt("#,##0.##", v)
    else -> fmt("0.####", v)
}

fun decimal1(v: Double): String = fmt("0.0", v)

fun shortAddress(a: String, head: Int = 4, tail: Int = 4) = if (a.length <= head + tail + 1) a else a.take(head) + "…" + a.takeLast(tail)

val ADDRESS_REGEX = Regex("[1-9A-HJ-NP-Za-km-z]{32,44}")

/** QR codes and pasted text come as a bare address, a solana: URI or a link. Pull the mint out. */
fun extractAddress(text: String): String? = ADDRESS_REGEX.find(text.trim())?.value
