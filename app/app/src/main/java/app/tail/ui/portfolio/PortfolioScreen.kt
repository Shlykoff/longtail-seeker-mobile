package app.tail.ui.portfolio

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tail.Load
import app.tail.data.*
import app.tail.ui.*
import app.tail.ui.components.*
import app.tail.ui.theme.Mono
import app.tail.ui.theme.tail

/** 24h change of the whole portfolio from per-token 24h percentages: value now minus value a day ago. */
fun dayChange(p: Portfolio, prices: Map<String, PriceRow>): Pair<Double, Double>? {
    var now = 0.0; var before = 0.0; var any = false
    for (h in p.holdings) {
        val v = h.valueUsd ?: continue
        val c = prices[h.address]?.change24hPct
        now += v
        if (c != null && c > -100) { before += v / (1 + c / 100); any = true } else before += v
    }
    if (!any || before <= 0) return null
    return (now - before) to ((now / before - 1) * 100)
}

/** Screen 11. */
@Composable
fun PortfolioScreen(wallet: String?, state: Load<Portfolio>, prices: Map<String, PriceRow>, onRetry: () -> Unit, onOpenToken: (String) -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())) {
        TailTopBar("Portfolio", trailing = { WalletPill(wallet) })
        when {
            wallet == null -> Text("Connect a wallet to see your portfolio.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(20.dp))
            state is Load.Err -> ErrorBox(state.message, onRetry)
            state is Load.Ok -> PortfolioContent(state.value, prices, onOpenToken)
            else -> LoadingBox()
        }
        Attribution()
    }
}

@Composable
private fun PortfolioContent(p: Portfolio, prices: Map<String, PriceRow>, onOpenToken: (String) -> Unit) {
    val change = dayChange(p, prices)
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TailCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Total value", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(usdWhole(p.totalValueUsd), style = Mono.big(32.sp), maxLines = 1)
                if (change != null) ChangeText(change.second, suffix = " today")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val up = (change?.first ?: 0.0) >= 0
            StatTile("24h change", change?.let { signedUsd(it.first) } ?: "n/a", "${p.holdings.size} tokens", Modifier.weight(1f), if (up) MaterialTheme.tail.success else MaterialTheme.colorScheme.error)
            val un = p.pnl?.unrealizedUsd
            StatTile("Unrealized PnL", un?.let { signedUsd(it) } ?: "n/a", if (un != null) "vs. cost basis" else "Not available for this wallet", Modifier.weight(1f), if ((un ?: 0.0) >= 0) MaterialTheme.tail.success else MaterialTheme.colorScheme.error)
        }

        val flagged = p.holdings.firstOrNull { it.risk?.level == Level.HIGH_RISK } ?: p.holdings.firstOrNull { it.risk?.level == Level.CAUTION }
        if (flagged?.risk != null) {
            val high = flagged.risk.level == Level.HIGH_RISK
            TailCard(Modifier.fillMaxWidth().clickable { onOpenToken(flagged.address) }, container = if (high) MaterialTheme.colorScheme.errorContainer else MaterialTheme.tail.warningContainer) {
                val on = if (high) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.tail.onWarningContainer
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.WarningAmber, null, tint = on)
                    Column(Modifier.weight(1f)) {
                        Text("${flagged.symbol} needs attention", style = MaterialTheme.typography.titleSmall, color = on)
                        Text(flagged.risk.headline, style = MaterialTheme.typography.bodySmall, color = on, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = on)
                }
            }
        }

        Text("Holdings", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
        if (p.holdings.isEmpty()) Text("No tokens worth more than a cent in this wallet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
        else TailCard(Modifier.fillMaxWidth()) {
            p.holdings.forEachIndexed { i, h ->
                Row(
                    Modifier.fillMaxWidth().then(if (!h.isNative && h.address.isNotBlank()) Modifier.clickable { onOpenToken(h.address) } else Modifier).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    TokenAvatar(h.name, null)
                    Column(Modifier.weight(1f)) {
                        Text(h.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${amount(h.balance)} ${h.symbol}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            val r = h.risk
                            if (r != null && r.level != Level.SAFE) LevelBadge(r.level, compact = true)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(usdWhole(h.valueUsd), style = Mono.body)
                        ChangeText(prices[h.address]?.change24hPct)
                    }
                }
                if (i < p.holdings.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}
