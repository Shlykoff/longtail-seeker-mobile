package app.tail.ui.portfolio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import app.tail.data.Holding
import app.tail.data.Level
import app.tail.data.Portfolio
import app.tail.data.key
import app.tail.ui.amount
import app.tail.ui.components.Attribution
import app.tail.ui.components.Banner
import app.tail.ui.components.ButtonSize
import app.tail.ui.components.TailButton
import app.tail.ui.components.ErrorBox
import app.tail.ui.components.Skeleton
import app.tail.ui.components.StatTileSkeleton
import app.tail.ui.components.TailRefreshBox
import app.tail.ui.components.TokenRowSkeleton
import app.tail.ui.components.pagedCard
import app.tail.ui.components.skeletonCard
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

/** 24h change of the portfolio from the loaded rows' own 24h percentages: value now minus value a day ago. A row without a 24h figure counts as unchanged. */
fun dayChange(p: Portfolio): Pair<Double, Double>? {
    var now = 0.0; var before = 0.0; var any = false
    for (h in p.holdings) {
        val v = h.valueUsd ?: continue
        val c = h.change24hPct
        now += v
        if (c != null && c > -100) { before += v / (1 + c / 100); any = true } else before += v
    }
    if (!any || before <= 0) return null
    return (now - before) to ((now / before - 1) * 100)
}

/**
 * Screen 11. [head] is the wallet's figures from the first page (total value, PnL, flags); [items] are the holdings, loaded while the user scrolls.
 * The total and PnL come from the whole wallet; the 24h change is worked out from the first page, the biggest positions.
 */
@Composable
fun PortfolioScreen(
    wallet: String?, head: Portfolio?, items: LazyPagingItems<Holding>, listState: LazyListState,
    onOpenToken: (String) -> Unit, isStale: () -> Boolean, onRefreshFailed: (String) -> Unit,
    onConnect: () -> Unit = {}, connecting: Boolean = false,
) {
    val c = MaterialTheme.colorScheme
    val refresh = items.loadState.refresh
    val hasRows = items.itemCount > 0

    // Coming back to the tab after a while: show what we have, and reload it in the background.
    LaunchedEffect(hasRows) { if (hasRows && isStale()) items.refresh() }
    LaunchedEffect(refresh) { if (refresh is LoadState.Error && hasRows) onRefreshFailed(refresh.error.message ?: "Could not refresh.") }

    TailRefreshBox(refreshing = refresh is LoadState.Loading && hasRows, onRefresh = { items.refresh() }) {
        LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), state = listState) {
            item(key = "bar") { TopAppBar("Portfolio", trailing = { WalletChip(wallet) }) }
            when {
                wallet == null -> item(key = "connect") {
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("Connect a wallet to see your portfolio.", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                        TailButton("Connect wallet", onConnect, size = ButtonSize.M, icon = TailIcons.Wallet, enabled = !connecting)
                    }
                }
                head == null && refresh is LoadState.Error -> item(key = "error") { ErrorBox(refresh.error.message ?: "Could not load the portfolio.", { items.retry() }) }
                head == null -> {
                    item(key = "summary-skeleton") { SummarySkeleton() }
                    skeletonCard(5) { TokenRowSkeleton() }
                }
                else -> {
                    item(key = "summary") { Summary(head, onOpenToken) }
                    when {
                        refresh is LoadState.Error && !hasRows -> item(key = "error") { ErrorBox(refresh.error.message ?: "Could not load holdings.", { items.retry() }) }
                        hasRows -> pagedCard(items, key = { it.key }, skeleton = { TokenRowSkeleton() }) { h ->
                            TokenRow(
                                name = h.name, subtitle = "${amount(h.balance)} ${h.symbol}", imageUrl = null,
                                price = usdWhole(h.valueUsd), change = h.change24hPct, risk = h.risk?.level,
                                onClick = if (!h.isNative && h.address.isNotBlank()) ({ onOpenToken(h.address) }) else null,
                            )
                        }
                        refresh is LoadState.Loading -> skeletonCard(3) { TokenRowSkeleton() }
                        else -> item(key = "empty") { Text("No tokens worth more than a cent in this wallet.", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, modifier = Modifier.padding(start = 20.dp, end = 16.dp)) }
                    }
                }
            }
            item(key = "attribution") { Attribution() }
        }
    }
}

@Composable
private fun Summary(p: Portfolio, onOpenToken: (String) -> Unit) {
    val change = dayChange(p)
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
            StatTile("24h change", change?.let { signedUsd(it.first) } ?: "n/a", "${p.total ?: p.holdings.size} tokens", Modifier.weight(1f), if (up) StatTone.Positive else StatTone.Negative)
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
    }
}

/** The summary cards while the first page loads: same blocks and sizes, so nothing moves when the numbers arrive. */
@Composable
private fun SummarySkeleton() {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TailCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Skeleton(Modifier.width(80.dp).height(14.dp))
                Skeleton(Modifier.width(200.dp).height(36.dp))
                Skeleton(Modifier.width(96.dp).height(16.dp))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { repeat(2) { StatTileSkeleton(Modifier.weight(1f)) } }
        SectionTitle("Holdings")
    }
}
