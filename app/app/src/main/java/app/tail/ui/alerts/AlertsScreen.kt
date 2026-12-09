package app.tail.ui.alerts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.tail.AlertsUi
import app.tail.Load
import app.tail.data.AlertItem
import app.tail.data.AlertKind
import app.tail.ui.*
import app.tail.ui.components.*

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

@Composable
fun AlertsScreen(wallet: String?, state: AlertsUi, onNew: () -> Unit, onDelete: (String) -> Unit, onRetry: () -> Unit, onOpenToken: (String) -> Unit) {
    var filter by remember { mutableStateOf(Filter.ALL) }
    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())) {
        TailTopBar("Alerts", trailing = { WalletPill(wallet) })
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Filter.entries.forEach { f -> TailChip(f.label, filter == f) { filter = f } }
        }
        Spacer(Modifier.height(12.dp))
        when (val a = state.alerts) {
            is Load.Err -> ErrorBox(a.message, onRetry)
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
                    Text("No alerts yet. Scan a token and tap Set price alert, or create one here.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                }
                if (active.isNotEmpty()) TailCard(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
                    active.forEachIndexed { i, al ->
                        val now = state.nowPrices[al.token]
                        val nowText = when (al.kind) {
                            AlertKind.PRICE_ABOVE, AlertKind.PRICE_BELOW -> now?.priceUsd?.let { "Now ${usd(it)}" }
                            AlertKind.LIQUIDITY_BELOW -> now?.reserveUsd?.let { "Now ${usdCompact(it)}" }
                            AlertKind.TOP10_ABOVE -> null
                        }
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Notifications, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(alertTitle(al), style = MaterialTheme.typography.titleSmall)
                                Text(listOfNotNull(nowText, "push only").joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { onDelete(al.id) }) { Icon(Icons.Rounded.DeleteOutline, "Delete alert", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                        if (i < active.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
                if (fired.isNotEmpty()) {
                    SectionTitle("Recently triggered", Modifier.padding(top = 12.dp))
                    TailCard(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
                        fired.forEachIndexed { i, al ->
                            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                Icon(Icons.Rounded.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Column(Modifier.weight(1f)) {
                                    Text(firedTitle(al), style = MaterialTheme.typography.titleSmall)
                                    Text(listOfNotNull(al.firedAt?.let(::ago), al.firedValue?.let { v -> if (al.kind == AlertKind.TOP10_ABOVE) pct(v, signed = false) else if (al.kind == AlertKind.LIQUIDITY_BELOW) usdCompact(v) else usd(v) }).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = { onOpenToken(al.token) }) { Text("Open") }
                            }
                            if (i < fired.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
            else -> LoadingBox()
        }
        Spacer(Modifier.height(16.dp))
        FilledTonalButton(
            onClick = onNew, modifier = Modifier.padding(horizontal = 16.dp), shape = CircleShape,
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
        ) { Icon(Icons.Rounded.Add, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text("New alert") }
        Attribution()
    }
}
