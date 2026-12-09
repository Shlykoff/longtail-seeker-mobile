package app.tail.ui.scan

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.tail.Load
import app.tail.data.HoldersResponse
import app.tail.data.Level
import app.tail.data.TokenAnalysis
import app.tail.ui.*
import app.tail.ui.components.*
import app.tail.ui.theme.Mono

/** Screen 06. Wallet list when Coingecko serves it (Analyst+), otherwise the supply distribution. */
@Composable
fun HoldersScreen(analysis: TokenAnalysis?, state: Load<HoldersResponse>, onBack: () -> Unit, onRetry: () -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        TailTopBar("Top holders", onBack = onBack)
        when (state) {
            is Load.Err -> ErrorBox(state.message, onRetry)
            is Load.Ok -> {
                val r = state.value
                val top10 = analysis?.holders?.top10Pct ?: r.distribution["top_10"]
                Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (analysis != null) Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        TokenAvatar(analysis.name, analysis.imageUrl, 32.dp)
                        Text("${analysis.name} · ${analysis.symbol}", style = MaterialTheme.typography.titleSmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatTile("Holders", count(r.count ?: analysis?.holders?.count), "Beta data", Modifier.weight(1f))
                        StatTile("Top 10 hold", top10?.let { pct2(it) } ?: "n/a", "of total supply", Modifier.weight(1f))
                    }
                    val dist = orderedDistribution(r.distribution.ifEmpty { analysis?.holders?.distribution.orEmpty() })
                    if (dist.isNotEmpty()) DistributionCard(dist)
                    if (r.fromTopHolders && r.holders.isNotEmpty()) {
                        Text("Top ${r.holders.size} wallets", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp))
                        TailCard(Modifier.fillMaxWidth()) {
                            r.holders.forEachIndexed { i, h ->
                                HolderRowItem(h, analysis?.verdict?.level, onClick = h.explorerUrl?.let { url -> { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } })
                                if (i < r.holders.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                        Text("Beta data from Coingecko top holders. Tap a wallet to open it in an explorer.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
                    } else {
                        Text("The wallet list is not available for this token. The distribution above is from Coingecko token info.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
                    }
                    Attribution()
                }
            }
            else -> LoadingBox()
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

@Composable
private fun DistributionCard(parts: List<Pair<String, Double>>) {
    val colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.outline, MaterialTheme.colorScheme.surfaceContainerHighest)
    TailCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Supply distribution", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape)) {
                parts.forEachIndexed { i, (_, v) -> if (v > 0) Box(Modifier.weight(v.toFloat().coerceAtLeast(0.01f)).fillMaxHeight().background(colors[i.coerceAtMost(colors.lastIndex)])) }
            }
            parts.forEachIndexed { i, (name, v) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(12.dp).clip(CircleShape).background(colors[i.coerceAtMost(colors.lastIndex)]))
                    Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(pct2(v), style = Mono.body)
                }
            }
            Text("Share of total supply, including exchange and treasury wallets.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
