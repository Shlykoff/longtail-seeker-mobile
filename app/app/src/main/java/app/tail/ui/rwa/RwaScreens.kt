package app.tail.ui.rwa

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tail.Load
import app.tail.data.*
import app.tail.ui.*
import app.tail.ui.components.*
import app.tail.ui.theme.Mono
import app.tail.ui.theme.tail

private val TYPES = listOf<Pair<String?, String>>(null to "All", "commodity" to "Commodities", "stock" to "Stocks", "etf" to "ETFs")

/** Screen 13. */
@Composable
fun RwaListScreen(wallet: String?, type: String?, state: Load<List<RwaRow>>, onType: (String?) -> Unit, onRetry: () -> Unit, onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())) {
        TailTopBar("RWA", trailing = { WalletPill(wallet) })
        Row(Modifier.padding(horizontal = 16.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TYPES.forEach { (t, label) -> TailChip(label, type == t) { onType(t) } }
        }
        Text("Tokenized real-world assets, priced by Coingecko", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
        when (state) {
            is Load.Err -> ErrorBox(state.message, onRetry)
            is Load.Ok -> if (state.value.isEmpty()) Text("Nothing here yet.", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) else TailCard(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
                state.value.forEachIndexed { i, r ->
                    Row(Modifier.fillMaxWidth().clickable { onOpen(r.id) }.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        TokenAvatar(r.name, r.imageUrl)
                        Column(Modifier.weight(1f)) {
                            Text(r.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(r.symbol, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(usd(r.priceUsd), style = Mono.body)
                            ChangeText(r.change24hPct)
                        }
                    }
                    if (i < state.value.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
            else -> LoadingBox()
        }
        Attribution()
    }
}

private val RANGES = listOf(1 to "24H", 7 to "7D", 30 to "30D", 90 to "90D", 365 to "1Y")

/** Screen 14. */
@Composable
fun RwaDetailScreen(state: Load<RwaDetail>, days: Int, onDays: (Int) -> Unit, onBack: () -> Unit, onRetry: () -> Unit, onBuy: (OnSolana) -> Unit) {
    val title = (state as? Load.Ok)?.value?.row?.name ?: "Asset"
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        TailTopBar(title, onBack = onBack)
        when (state) {
            is Load.Err -> ErrorBox(state.message, onRetry)
            is Load.Ok -> Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val d = state.value; val r = d.row
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    TokenAvatar(r.name, r.imageUrl, 56.dp)
                    Column(Modifier.weight(1f)) {
                        Text(r.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Text("${r.symbol} · ${r.assetType?.replaceFirstChar { it.uppercase() } ?: "Asset"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(usd(r.priceUsd), style = Mono.big(20.sp))
                        val rangeChange = if (d.chart.size > 1) (d.chart.last().price / d.chart.first().price - 1) * 100 else null
                        ChangeText(rangeChange, suffix = " · ${RANGES.firstOrNull { it.first == days }?.second ?: ""}")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { RANGES.forEach { (v, label) -> TailChip(label, days == v) { onDays(v) } } }
                TailCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (d.chart.size > 1) PriceChart(d.chart, Modifier.fillMaxWidth().height(160.dp))
                        else Text("No chart data for this range.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 56.dp))
                        Text("Last ${RANGES.firstOrNull { it.first == days }?.second ?: "$days d"} · prices from Coingecko RWA markets", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile("Market cap", usdCompact(r.marketCapUsd), "Tokenized, USD", Modifier.weight(1f))
                    StatTile("24h volume", usdCompact(r.volume24hUsd), "All chains, 24h", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val p = r.priceUsd
                    fun vs(x: Double?) = if (x != null && p != null && p > 0) pct((x / p - 1) * 100) + " vs. now" else null
                    StatTile("24h high", usd(r.high24hUsd), vs(r.high24hUsd), Modifier.weight(1f), MaterialTheme.tail.success)
                    StatTile("24h low", usd(r.low24hUsd), vs(r.low24hUsd), Modifier.weight(1f), MaterialTheme.colorScheme.error)
                }
                Text("On Solana", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
                if (d.onSolana.isEmpty()) Text("No Solana token tracks this asset yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
                else TailCard(Modifier.fillMaxWidth()) {
                    d.onSolana.forEachIndexed { i, s ->
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            TokenAvatar(s.name, null)
                            Column(Modifier.weight(1f)) {
                                Text(s.name.ifBlank { s.symbol }, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Liq. ${usdCompact(s.liquidityUsd)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(usd(s.priceUsd), style = Mono.body)
                                ChangeText(s.premiumPct)
                            }
                        }
                        if (i < d.onSolana.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
                d.onSolana.firstOrNull()?.let { PrimaryButton("Buy on Solana", { onBuy(it) }) }
                Attribution()
            }
            else -> LoadingBox()
        }
    }
}

@Composable
private fun PriceChart(points: List<ChartPoint>, modifier: Modifier) {
    val up = points.last().price >= points.first().price
    val line = if (up) MaterialTheme.tail.success else MaterialTheme.colorScheme.error
    Canvas(modifier) {
        val min = points.minOf { it.price }; val max = points.maxOf { it.price }
        val span = (max - min).takeIf { it > 0 } ?: 1.0
        val t0 = points.first().t.toDouble(); val t1 = points.last().t.toDouble()
        val tSpan = (t1 - t0).takeIf { it > 0 } ?: 1.0
        fun pos(p: ChartPoint) = Offset(((p.t - t0) / tSpan * size.width).toFloat(), (size.height - ((p.price - min) / span * (size.height - 8.dp.toPx()) + 4.dp.toPx())).toFloat())
        val path = Path()
        points.forEachIndexed { i, p -> val o = pos(p); if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y) }
        val fill = Path().apply { addPath(path); lineTo(size.width, size.height); lineTo(0f, size.height); close() }
        drawPath(fill, Brush.verticalGradient(listOf(line.copy(alpha = 0.25f), Color.Transparent)))
        drawPath(path, line, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
