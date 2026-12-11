package app.tail.ui.alerts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.tail.Load
import app.tail.data.AlertItem
import app.tail.data.AlertKind
import app.tail.ui.components.AlertRow
import app.tail.ui.components.Attribution
import app.tail.ui.components.ButtonSize
import app.tail.ui.components.CardList
import app.tail.ui.components.ErrorBox
import app.tail.ui.components.AlertRowSkeleton
import app.tail.ui.components.TailDivider
import app.tail.ui.components.SectionTitle
import app.tail.ui.components.TailButton
import app.tail.ui.components.TailCard
import app.tail.ui.components.TailChip
import app.tail.ui.components.TailIcons
import app.tail.ui.components.TopAppBar
import app.tail.ui.components.WalletChip
import app.tail.ui.pct
import app.tail.ui.usd
import app.tail.ui.usdCompact

private enum class Filter(val label: String) { ALL("All"), PRICE("Price"), LIQUIDITY("Liquidity"), HOLDERS("Holders") }

fun alertTitle(a: AlertItem): String = when (a.kind) {
    AlertKind.PRICE_ABOVE -> "${a.symbol} price ≥ ${usd(a.threshold)}"
    AlertKind.PRICE_BELOW -> "${a.symbol} price ≤ ${usd(a.threshold)}"
    AlertKind.LIQUIDITY_BELOW -> "${a.symbol} liquidity ≤ ${usdCompact(a.threshold)}"
    AlertKind.TOP10_ABOVE -> "${a.symbol} top 10 ≥ ${pct(a.threshold, signed = false)}"
}

private fun firedTitle(a: AlertItem): String = when (a.kind) {
    AlertKind.PRICE_ABOVE -> "${a.symbol} price crossed ${usd(a.threshold)}"
    AlertKind.PRICE_BELOW -> "${a.symbol} price fell below ${usd(a.threshold)}"
    AlertKind.LIQUIDITY_BELOW -> "${a.symbol} liquidity fell below ${usdCompact(a.threshold)}"
    AlertKind.TOP10_ABOVE -> "${a.symbol} top 10 holders passed ${pct(a.threshold, signed = false)}"
}

fun ago(ms: Long, now: Long = System.currentTimeMillis()): String {
    val m = ((now - ms) / 60_000).coerceAtLeast(0)
    return when { m < 1 -> "just now"; m < 60 -> "$m min ago"; m < 60 * 24 -> "${m / 60} h ago"; else -> "${m / (60 * 24)} d ago" }
}

/** Screen 08. */
@Composable
fun AlertsScreen(wallet: String?, state: Load<List<AlertItem>>, onNew: () -> Unit, onDelete: (String) -> Unit, onRetry: () -> Unit, onOpenToken: (String) -> Unit) {
    var filter by remember { mutableStateOf(Filter.ALL) }
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())) {
        TopAppBar("Alerts", trailing = { WalletChip(wallet) })
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Filter.entries.forEach { f -> TailChip(f.label, filter == f, { filter = f }) }
            }
            when (val a = state) {
                is Load.Err -> ErrorBox(a.message, onRetry, inset = 0.dp)
                is Load.Ok -> {
                    val all = a.value.filter {
                        when (filter) {
                            Filter.ALL -> true
                            Filter.PRICE -> it.kind == AlertKind.PRICE_ABOVE || it.kind == AlertKind.PRICE_BELOW
                            Filter.LIQUIDITY -> it.kind == AlertKind.LIQUIDITY_BELOW
                            Filter.HOLDERS -> it.kind == AlertKind.TOP10_ABOVE
                        }
                    }
                    val active = all.filter { it.firedAt == null }
                    val fired = all.filter { it.firedAt != null }.sortedByDescending { it.firedAt }
                    if (active.isEmpty() && fired.isEmpty()) {
                        Text("No alerts yet. Scan a token and tap Set price alert, or create one here.", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    }
                    if (active.isNotEmpty()) CardList(active) { al ->
                        val nowText = when (al.kind) {
                            AlertKind.PRICE_ABOVE, AlertKind.PRICE_BELOW -> al.nowPriceUsd?.let { "Now ${usd(it)}" }
                            AlertKind.LIQUIDITY_BELOW -> al.nowLiquidityUsd?.let { "Now ${usdCompact(it)}" }
                            AlertKind.TOP10_ABOVE -> null
                        }
                        AlertRow(alertTitle(al), listOfNotNull(nowText, if (al.swap) "with swap" else "push only").joinToString(" · "), checked = true, onCheckedChange = { if (!it) onDelete(al.id) })
                    }
                    if (fired.isNotEmpty()) {
                        SectionTitle("Recently triggered")
                        TailCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                fired.forEach { al ->
                                    AlertEvent(
                                        firedTitle(al),
                                        listOfNotNull(al.firedAt?.let(::ago), al.firedValue?.let { v -> if (al.kind == AlertKind.TOP10_ABOVE) pct(v, signed = false) else if (al.kind == AlertKind.LIQUIDITY_BELOW) usdCompact(v) else usd(v) }).joinToString(" · "),
                                        onClick = { onOpenToken(al.token) },
                                    )
                                }
                            }
                        }
                    }
                }
                else -> TailCard(Modifier.fillMaxWidth()) { repeat(3) { i -> AlertRowSkeleton(); if (i < 2) TailDivider() } }
            }
            TailButton("New alert", onNew, size = ButtonSize.M, icon = TailIcons.Plus)
        }
        Attribution()
    }
}

/** Figma "Event": a past alert with when it fired. */
@Composable
private fun AlertEvent(title: String, detail: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(TailIcons.Clock, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
