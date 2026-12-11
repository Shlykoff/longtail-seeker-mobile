package app.tail.ui.scan

import android.content.ClipData
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tail.Load
import app.tail.data.Check
import app.tail.data.CheckStatus
import app.tail.data.HoldersResponse
import app.tail.data.Level
import app.tail.data.TokenAnalysis
import app.tail.ui.components.AddressChip
import app.tail.ui.components.Attribution
import app.tail.ui.components.AvatarSize
import app.tail.ui.components.BadgeSize
import app.tail.ui.components.Banner
import app.tail.ui.components.ButtonStyle
import app.tail.ui.components.CardList
import app.tail.ui.components.CheckRow
import app.tail.ui.components.ErrorBox
import app.tail.ui.components.HolderRow
import app.tail.ui.components.HolderRowSkeleton
import app.tail.ui.components.TailDivider
import app.tail.ui.components.PriceChange
import app.tail.ui.components.ScoreGauge
import app.tail.ui.components.SectionTitle
import app.tail.ui.components.Skeleton
import app.tail.ui.components.StatTile
import app.tail.ui.components.TagChip
import app.tail.ui.components.TailButton
import app.tail.ui.components.TailCard
import app.tail.ui.components.TailIcons
import app.tail.ui.components.TokenAvatar
import app.tail.ui.components.TopAppBar
import app.tail.ui.components.VerdictBadge
import app.tail.ui.count
import app.tail.ui.decimal1
import app.tail.ui.pct
import app.tail.ui.shortAddress
import app.tail.ui.theme.Mono
import app.tail.ui.usd
import app.tail.ui.usdCompact
import kotlinx.coroutines.launch

/** Screens 03 (analyzing), 04 and 05 (verdict). */
@Composable
fun VerdictScreen(
    address: String,
    state: Load<TokenAnalysis>,
    holders: Load<HoldersResponse>,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onViewHolders: () -> Unit,
    onBuy: () -> Unit,
    onAlert: () -> Unit,
) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        TopAppBar(if (state is Load.Loading) "Analyzing token" else "Token verdict", onBack = onBack)
        when (state) {
            is Load.Ok -> VerdictContent(state.value, holders, onViewHolders, onBuy, onAlert)
            is Load.Err -> { Spacer(Modifier.height(16.dp)); ErrorBox(state.message, onRetry) }
            else -> AnalyzingContent(address)
        }
    }
}

// ---- 03 Analyzing ----

@Composable
private fun AnalyzingContent(address: String) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Skeleton(Modifier.size(56.dp), CircleShape)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Skeleton(Modifier.size(140.dp, 20.dp))
                Skeleton(Modifier.size(200.dp, 14.dp))
            }
        }
        AddressChip(shortAddress(address))
        TailCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Reading Coingecko data", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                ProgressStep("Token info", "Authorities, GT score, socials")
                ProgressStep("Top pools", "Liquidity, pool age, buys and sells")
                ProgressStep("Holders", "Distribution of the top wallets")
                ProgressStep("Recent trades", "Sell pressure")
            }
        }
        TailCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Skeleton(Modifier.size(128.dp), CircleShape)
                Skeleton(Modifier.size(200.dp, 20.dp))
            }
        }
    }
}

/** Figma "Step": a request that is still running. */
@Composable
private fun ProgressStep(title: String, detail: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(TailIcons.Clock, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---- 04 / 05 Verdict ----

@Composable
private fun VerdictContent(t: TokenAnalysis, holders: Load<HoldersResponse>, onViewHolders: () -> Unit, onBuy: () -> Unit, onAlert: () -> Unit) {
    val v = t.verdict
    val c = MaterialTheme.colorScheme
    val highRisk = v.level == Level.HIGH_RISK
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TokenHeader(t)

        if (highRisk) {
            val fails = v.checks.filter { it.status == CheckStatus.FAIL }
            Banner(TailIcons.ShieldAlert, c.errorContainer, c.onErrorContainer, padding = 16) {
                Text(
                    if (fails.isNotEmpty()) "${fails.size} critical flag${if (fails.size > 1) "s" else ""}: " + fails.joinToString(", ") { it.label.lowercase() }
                    else "Critical risk flags found.",
                    style = MaterialTheme.typography.labelLarge, color = c.onErrorContainer,
                )
            }
        }

        // Verdict card
        TailCard(Modifier.fillMaxWidth(), border = if (highRisk) BorderStroke(1.dp, c.error) else null) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    ScoreGauge(v.score, v.level)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        VerdictBadge(v.level, size = BadgeSize.M)
                        Text("Tail verdict from ${v.checks.size} checks on Coingecko token, pool, holder and trade data.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                    }
                }
                Text(
                    when (v.level) { Level.SAFE -> "Looks reasonably safe"; Level.CAUTION -> "Be careful"; Level.HIGH_RISK -> "High risk: do not buy blind" },
                    style = MaterialTheme.typography.titleLarge, color = c.onSurface,
                )
                Text(v.headline, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                if (v.unknownCount > 0) Text("${v.unknownCount} check${if (v.unknownCount > 1) "s are" else " is"} unknown: Tail never counts unknown as a pass.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
        }

        SectionTitle("Risk checks")
        CardList(v.checks) { check -> CheckRow(check.label, check.detail, check.status, checkValue(check, t)) }

        SectionTitle("Market")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile("Liquidity", usdCompact(t.market.liquidityUsd), "Biggest pool", Modifier.weight(1f))
            StatTile("24h volume", usdCompact(t.market.volume24hUsd), "Biggest pool", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile("Holders", count(t.holders.count), "Beta data", Modifier.weight(1f))
            StatTile("GT score", t.gtScore?.let { decimal1(it) } ?: "n/a", "Trust score", Modifier.weight(1f))
        }

        SectionTitle("Top holders", action = "View all", onAction = onViewHolders)
        val rows = (holders as? Load.Ok)?.value?.holders?.take(3).orEmpty()
        when {
            holders is Load.Loading || holders is Load.Idle -> TailCard(Modifier.fillMaxWidth()) { repeat(3) { i -> HolderRowSkeleton(); if (i < 2) TailDivider() } }
            rows.isEmpty() -> TailCard(Modifier.fillMaxWidth()) {
                Text(
                    t.holders.top10Pct?.let { "The top 10 wallets hold ${pct(it, signed = false)} of the supply." } ?: "Wallet list is not available for this token.",
                    style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, modifier = Modifier.padding(16.dp),
                )
            }
            else -> CardList(rows) { h -> HolderRow(h.rank, h.address, h.percentage) }
        }

        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (highRisk) {
                TailButton("Watch with alerts", onAlert, Modifier.fillMaxWidth(), icon = TailIcons.Bell)
                TailButton("Buy anyway", onBuy, Modifier.fillMaxWidth(), style = ButtonStyle.Tonal, icon = TailIcons.Swap)
            } else {
                TailButton("Buy with wallet", onBuy, Modifier.fillMaxWidth(), icon = TailIcons.Swap)
                TailButton("Set price alert", onAlert, Modifier.fillMaxWidth(), style = ButtonStyle.Outline, icon = TailIcons.Bell)
            }
            Attribution()
        }
    }
}

/** Figma "Token header": avatar, name and address, price with its change, and the tags. */
@Composable
private fun TokenHeader(t: TokenAnalysis) {
    val c = MaterialTheme.colorScheme
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            TokenAvatar(t.name, t.imageUrl, size = AvatarSize.L)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(t.name, style = MaterialTheme.typography.titleLarge, color = c.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${t.symbol} · ${shortAddress(t.address)}", style = Mono.label, color = c.onSurfaceVariant)
                    Icon(
                        TailIcons.Copy, "Copy address",
                        Modifier.size(16.dp).clickable { scope.launch { clipboard.setClipEntry(ClipData.newPlainText("address", t.address).toClipEntry()) } },
                        tint = c.onSurfaceVariant,
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(usd(t.market.priceUsd), style = MaterialTheme.typography.displaySmall, color = c.onSurface, maxLines = 1)
            PriceChange(t.market.change24hPct)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TagChip(if (t.verified) "GT Verified" else "Not verified")
            if (t.established) TagChip("Established")
            if (t.launchpad) TagChip("Launchpad")
        }
    }
}

/** Short value shown on the right of a check row, derived from the verdict status and the token data. */
private fun checkValue(c: Check, t: TokenAnalysis): String? = when (c.id) {
    "mint_authority", "freeze_authority" -> when (c.status) { CheckStatus.PASS -> "No"; CheckStatus.UNKNOWN -> "n/a"; else -> "Yes" }
    "honeypot" -> when (c.status) { CheckStatus.PASS -> "No"; CheckStatus.UNKNOWN -> "n/a"; else -> "Yes" }
    "liquidity" -> usdCompact(t.market.liquidityUsd)
    "pool_age" -> Regex("(\\d+)\\s?([hd])").find(c.detail)?.let { "${it.groupValues[1]} ${it.groupValues[2]}" }
    "top10_holders" -> t.holders.top10Pct?.let { pct(it, signed = false) } ?: "n/a"
    "developer_holding" -> t.holders.devPct?.let { pct(it, signed = false) } ?: "n/a"
    "sell_pressure" -> Regex("(\\d+(?:\\.\\d+)?)%").find(c.detail)?.let { it.groupValues[1] + "%" } ?: "n/a"
    else -> null
}
