package app.tail.ui.rwa

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tail.Load
import app.tail.data.OnSolana
import app.tail.data.RwaDetail
import app.tail.data.RwaRow
import app.tail.ui.components.Attribution
import app.tail.ui.components.AvatarSize
import app.tail.ui.components.CardList
import app.tail.ui.components.ErrorBox
import app.tail.ui.components.LoadingBox
import app.tail.ui.components.PriceChange
import app.tail.ui.components.SectionTitle
import app.tail.ui.components.Sparkline
import app.tail.ui.components.StatTile
import app.tail.ui.components.StatTone
import app.tail.ui.components.TailButton
import app.tail.ui.components.TailCard
import app.tail.ui.components.TailChip
import app.tail.ui.components.TokenAvatar
import app.tail.ui.components.TokenRow
import app.tail.ui.components.TopAppBar
import app.tail.ui.components.WalletChip
import app.tail.ui.pct
import app.tail.ui.theme.Mono
import app.tail.ui.usd
import app.tail.ui.usdCompact

private val TYPES = listOf<Pair<String?, String>>(null to "All", "commodity" to "Commodities", "stock" to "Stocks", "etf" to "ETFs")

/** Screen 13. */
@Composable
fun RwaListScreen(wallet: String?, type: String?, state: Load<List<RwaRow>>, onType: (String?) -> Unit, onRetry: () -> Unit, onOpen: (String) -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())) {
        TopAppBar("RWA", trailing = { WalletChip(wallet) })
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TYPES.forEach { (t, label) -> TailChip(label, type == t, { onType(t) }) }
            }
            Text("Tokenized real-world assets, priced by Coingecko", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            when (state) {
                is Load.Err -> ErrorBox(state.message, onRetry, inset = 0.dp)
                is Load.Ok -> if (state.value.isEmpty()) Text("Nothing here yet.", color = c.onSurfaceVariant) else CardList(state.value) { r ->
                    TokenRow(r.name, r.symbol, r.imageUrl, usd(r.priceUsd), r.change24hPct, onClick = { onOpen(r.id) })
                }
                else -> LoadingBox()
            }
        }
        Attribution()
    }
}

private val RANGES = listOf(1 to "24H", 7 to "7D", 30 to "30D", 90 to "90D", 365 to "1Y")

/** Screen 14. */
@Composable
fun RwaDetailScreen(state: Load<RwaDetail>, days: Int, onDays: (Int) -> Unit, onBack: () -> Unit, onRetry: () -> Unit, onBuy: (OnSolana) -> Unit) {
    val title = (state as? Load.Ok)?.value?.row?.name ?: "Asset"
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        TopAppBar(title, onBack = onBack)
        when (state) {
            is Load.Err -> ErrorBox(state.message, onRetry)
            is Load.Ok -> Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val d = state.value; val r = d.row
                val rangeLabel = RANGES.firstOrNull { it.first == days }?.second
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    TokenAvatar(r.name, r.imageUrl, size = AvatarSize.L)
                    Column(Modifier.weight(1f)) {
                        Text(r.name, style = MaterialTheme.typography.titleMedium, color = c.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${r.symbol} · ${r.assetType?.replaceFirstChar { it.uppercase() } ?: "Asset"}", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(usd(r.priceUsd), style = Mono.title, color = c.onSurface, maxLines = 1)
                        val rangeChange = if (d.chart.size > 1) (d.chart.last().price / d.chart.first().price - 1) * 100 else null
                        PriceChange(rangeChange, suffix = " · ${rangeLabel ?: ""}")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { RANGES.forEach { (v, label) -> TailChip(label, days == v, { onDays(v) }) } }
                TailCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (d.chart.size > 1) Sparkline(d.chart.map { it.price }, Modifier.fillMaxWidth().height(120.dp))
                        else Text("No chart data for this range.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.padding(vertical = 48.dp))
                        Text("Last ${rangeLabel ?: "$days d"} · prices from Coingecko RWA markets", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile("Market cap", usdCompact(r.marketCapUsd), "Tokenized, USD", Modifier.weight(1f))
                    StatTile("24h volume", usdCompact(r.volume24hUsd), "All chains, 24h", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val p = r.priceUsd
                    fun vs(x: Double?) = if (x != null && p != null && p > 0) pct((x / p - 1) * 100) + " vs. now" else null
                    StatTile("24h high", usd(r.high24hUsd), vs(r.high24hUsd), Modifier.weight(1f), StatTone.Positive)
                    StatTile("24h low", usd(r.low24hUsd), vs(r.low24hUsd), Modifier.weight(1f), StatTone.Negative)
                }
                SectionTitle("On Solana")
                if (d.onSolana.isEmpty()) Text("No Solana token tracks this asset yet.", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
                else CardList(d.onSolana) { s ->
                    TokenRow(s.name.ifBlank { s.symbol }, "Liq. ${usdCompact(s.liquidityUsd)}", null, usd(s.priceUsd), s.premiumPct)
                }
                d.onSolana.firstOrNull()?.let { TailButton("Buy on Solana", { onBuy(it) }, Modifier.fillMaxWidth()) }
                Attribution()
            }
            else -> LoadingBox()
        }
    }
}
