package app.tail.ui.portfolio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tail.Load
import app.tail.data.Level
import app.tail.data.Portfolio
import app.tail.data.PriceRow
import app.tail.ui.amount
import app.tail.ui.components.Attribution
import app.tail.ui.components.Banner
import app.tail.ui.components.CardList
import app.tail.ui.components.ErrorBox
import app.tail.ui.components.LoadingBox
import app.tail.ui.components.PriceChange
import app.tail.ui.components.SectionTitle
import app.tail.ui.components.StatTile
import app.tail.ui.components.StatTone
import app.tail.ui.components.TailCard
import app.tail.ui.components.TailIcons
import app.tail.ui.components.TokenRow
import app.tail.ui.components.TopAppBar
import app.tail.ui.components.WalletChip
import app.tail.ui.signedUsd
import app.tail.ui.theme.tail
import app.tail.ui.usdWhole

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
        TopAppBar("Portfolio", trailing = { WalletChip(wallet) })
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
    val c = MaterialTheme.colorScheme
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TailCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Total value", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                Text(usdWhole(p.totalValueUsd), style = MaterialTheme.typography.displaySmall, color = c.onSurface, maxLines = 1)
                if (change != null) PriceChange(change.second, suffix = " today")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val up = (change?.first ?: 0.0) >= 0
            StatTile("24h change", change?.let { signedUsd(it.first) } ?: "n/a", "${p.holdings.size} tokens", Modifier.weight(1f), if (up) StatTone.Positive else StatTone.Negative)
            val un = p.pnl?.unrealizedUsd
            StatTile("Unrealized PnL", un?.let { signedUsd(it) } ?: "n/a", if (un != null) "vs. cost basis" else "Not available for this wallet", Modifier.weight(1f), if ((un ?: 0.0) >= 0) StatTone.Positive else StatTone.Negative)
        }

        val flagged = p.holdings.firstOrNull { it.risk?.level == Level.HIGH_RISK } ?: p.holdings.firstOrNull { it.risk?.level == Level.CAUTION }
        if (flagged?.risk != null) {
            val high = flagged.risk.level == Level.HIGH_RISK
            val container = if (high) c.errorContainer else MaterialTheme.tail.warningContainer
            val on = if (high) c.onErrorContainer else MaterialTheme.tail.onWarningContainer
            Banner(TailIcons.AlertTriangle, container, on, onClick = { onOpenToken(flagged.address) }) {
                Text("${flagged.symbol} needs attention", style = MaterialTheme.typography.titleSmall, color = on)
                Text(flagged.risk.headline, style = MaterialTheme.typography.bodySmall, color = on, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }

        SectionTitle("Holdings")
        if (p.holdings.isEmpty()) Text("No tokens worth more than a cent in this wallet.", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
        else CardList(p.holdings) { h ->
            TokenRow(
                name = h.name, subtitle = "${amount(h.balance)} ${h.symbol}", imageUrl = null,
                price = usdWhole(h.valueUsd), change = prices[h.address]?.change24hPct, risk = h.risk?.level,
                onClick = if (!h.isNative && h.address.isNotBlank()) ({ onOpenToken(h.address) }) else null,
            )
        }
    }
}
