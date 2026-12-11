package app.tail.ui.scan

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.tail.Load
import app.tail.data.HoldersResponse
import app.tail.data.TokenAnalysis
import app.tail.ui.components.Attribution
import app.tail.ui.components.AvatarSize
import app.tail.ui.components.CardList
import app.tail.ui.components.ErrorBox
import app.tail.ui.components.HolderRow
import app.tail.ui.components.HolderRowSkeleton
import app.tail.ui.components.StatTileSkeleton
import app.tail.ui.components.TailDivider
import app.tail.ui.components.SectionTitle
import app.tail.ui.components.StatTile
import app.tail.ui.components.TailCard
import app.tail.ui.components.TokenAvatar
import app.tail.ui.components.TopAppBar
import app.tail.ui.count
import app.tail.ui.pct2
import app.tail.ui.theme.Mono

/** Screen 06. Wallet list when Coingecko serves it (Analyst+), otherwise the supply distribution. */
@Composable
fun HoldersScreen(analysis: TokenAnalysis?, state: Load<HoldersResponse>, onBack: () -> Unit, onRetry: () -> Unit) {
    val context = LocalContext.current
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        TopAppBar("Top holders", onBack = onBack)
        when (state) {
            is Load.Err -> ErrorBox(state.message, onRetry)
            is Load.Ok -> {
                val r = state.value
                val top10 = analysis?.holders?.top10Pct ?: r.distribution["top_10"]
                Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (analysis != null) Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        TokenAvatar(analysis.name, analysis.imageUrl, size = AvatarSize.S)
                        Text("${analysis.name} · ${analysis.symbol}", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatTile("Holders", count(r.count ?: analysis?.holders?.count), "Beta data", Modifier.weight(1f))
                        StatTile("Top 10 hold", top10?.let { pct2(it) } ?: "n/a", "of total supply", Modifier.weight(1f))
                    }
                    val dist = orderedDistribution(r.distribution.ifEmpty { analysis?.holders?.distribution.orEmpty() })
                    if (dist.isNotEmpty()) SupplyDistribution(dist)
                    if (r.fromTopHolders && r.holders.isNotEmpty()) {
                        SectionTitle("Top ${r.holders.size} wallets")
                        CardList(r.holders) { h ->
                            HolderRow(h.rank, h.address, h.percentage, onClick = h.explorerUrl?.let { url -> { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } })
                        }
                        Text("Beta data from Coingecko top holders. Tap a wallet to open it in an explorer.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                    } else {
                        Text("The wallet list is not available for this token. The distribution above is from Coingecko token info.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                    }
                    Attribution()
                }
            }
            else -> Column(Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { repeat(2) { StatTileSkeleton(Modifier.weight(1f)) } }
                TailCard(Modifier.fillMaxWidth()) { repeat(8) { i -> HolderRowSkeleton(); if (i < 7) TailDivider() } }
            }
        }
    }
}

private fun orderedDistribution(m: Map<String, Double>): List<Pair<String, Double>> {
    fun rank(k: String) = when { k == "top_10" -> 0; k == "rest" -> 99; else -> k.takeWhile { it.isDigit() }.toIntOrNull() ?: 50 }
    return m.entries.sortedBy { rank(it.key) }.map { label(it.key) to it.value }
}

private fun label(k: String) = when {
    k == "top_10" -> "Top 10"
    k == "rest" -> "Rest"
    else -> k.replace("_", "–")
}

/** Figma "Distribution": a stacked bar and a legend of how the supply is split. */
@Composable
private fun SupplyDistribution(parts: List<Pair<String, Double>>) {
    val c = MaterialTheme.colorScheme
    val colors = listOf(c.primary, c.primaryContainer, c.outline, c.outlineVariant)
    TailCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Supply distribution", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
            Row(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape)) {
                parts.forEachIndexed { i, (_, v) -> if (v > 0) Box(Modifier.weight(v.toFloat().coerceAtLeast(0.01f)).fillMaxHeight().background(colors[i.coerceAtMost(colors.lastIndex)])) }
            }
            parts.forEachIndexed { i, (name, v) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(12.dp).clip(CircleShape).background(colors[i.coerceAtMost(colors.lastIndex)]))
                    Text(name, style = MaterialTheme.typography.bodyMedium, color = c.onSurface, modifier = Modifier.weight(1f))
                    Text(pct2(v), style = Mono.body, color = c.onSurface)
                }
            }
            Text("Share of total supply, including exchange and treasury wallets.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
    }
}
