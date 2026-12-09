package app.tail.ui.scan

import android.content.ClipData
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tail.Load
import app.tail.data.*
import app.tail.ui.*
import app.tail.ui.components.*
import app.tail.ui.theme.Mono
import app.tail.ui.theme.tail
import kotlinx.coroutines.launch

@Composable
fun levelColor(level: Level): Color = when (level) {
    Level.SAFE -> MaterialTheme.tail.success
    Level.CAUTION -> MaterialTheme.tail.warning
    Level.HIGH_RISK -> MaterialTheme.colorScheme.error
}

@Composable
fun statusColor(s: CheckStatus): Color = when (s) {
    CheckStatus.PASS -> MaterialTheme.tail.success
    CheckStatus.WARN -> MaterialTheme.tail.warning
    CheckStatus.FAIL -> MaterialTheme.colorScheme.error
    CheckStatus.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
}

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
        TailTopBar(if (state is Load.Loading) "Analyzing token" else "Token verdict", onBack = onBack)
        when (state) {
            is Load.Ok -> VerdictContent(state.value, holders, onViewHolders, onBuy, onAlert)
            is Load.Err -> { Spacer(Modifier.height(16.dp)); ErrorBox(state.message, onRetry) }
            else -> AnalyzingContent(address)
        }
    }
}

@Composable
private fun AnalyzingContent(address: String) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.width(140.dp).height(16.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh))
                Box(Modifier.width(200.dp).height(12.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh))
            }
        }
        Box(Modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(shortAddress(address), style = Mono.label)
        }
        TailCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Reading Coingecko data", style = MaterialTheme.typography.titleMedium)
                for ((title, sub) in listOf(
                    "Token info" to "Authorities, GT score, socials",
                    "Top pools" to "Liquidity, pool age, buys and sells",
                    "Holders" to "Distribution of the top wallets",
                )) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Column { Text(title, style = MaterialTheme.typography.titleSmall); Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
        }
    }
}

@Composable
private fun VerdictContent(t: TokenAnalysis, holders: Load<HoldersResponse>, onViewHolders: () -> Unit, onBuy: () -> Unit, onAlert: () -> Unit) {
    val v = t.verdict
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Header
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            TokenAvatar(t.name, t.imageUrl, 56.dp)
            Column {
                Text(t.name, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${t.symbol} · ${shortAddress(t.address)}", style = Mono.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Icon(Icons.Rounded.ContentCopy, "Copy address", Modifier.size(16.dp).clickable {
                        scope.launch { clipboard.setClipEntry(ClipData.newPlainText("address", t.address).toClipEntry()) }
                    }, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(usd(t.market.priceUsd), style = Mono.big(32.sp), color = MaterialTheme.colorScheme.onSurface)
            ChangeText(t.market.change24hPct, Modifier.padding(bottom = 6.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InfoChip(if (t.verified) "GT Verified" else "Not verified")
            if (t.established) InfoChip("Established")
            if (t.launchpad) InfoChip("Launchpad")
        }

        if (v.level == Level.HIGH_RISK) {
            val fails = v.checks.filter { it.status == CheckStatus.FAIL }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.errorContainer).padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top,
            ) {
                Icon(Icons.Rounded.GppBad, null, tint = MaterialTheme.colorScheme.onErrorContainer)
                Text(
                    if (fails.isNotEmpty()) "${fails.size} critical flag${if (fails.size > 1) "s" else ""}: " + fails.joinToString(", ") { it.label.lowercase() }
                    else "Critical risk flags found.",
                    style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }

        // Score card
        val color = levelColor(v.level)
        TailCard(Modifier.fillMaxWidth(), border = if (v.level == Level.HIGH_RISK) BorderStroke(1.dp, MaterialTheme.colorScheme.error) else null) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(128.dp), contentAlignment = Alignment.Center) {
                        val track = MaterialTheme.colorScheme.surfaceContainerHighest
                        Canvas(Modifier.fillMaxSize()) {
                            val w = 10.dp.toPx(); val inset = w / 2
                            val arcSize = Size(size.width - w, size.height - w)
                            drawArc(track, -90f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(w))
                            drawArc(color, -90f, 360f * v.score / 100f, false, Offset(inset, inset), arcSize, style = Stroke(w, cap = StrokeCap.Round))
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${v.score}", style = MaterialTheme.typography.headlineMedium)
                            Text("Safety score", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LevelBadge(v.level)
                        Text("Tail verdict from ${v.checks.size} checks on Coingecko token, pool, holder and trade data.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text(
                    when (v.level) { Level.SAFE -> "Looks reasonably safe"; Level.CAUTION -> "Be careful"; Level.HIGH_RISK -> "High risk: do not buy blind" },
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(v.headline, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (v.unknownCount > 0) Text("${v.unknownCount} check${if (v.unknownCount > 1) "s are" else " is"} unknown: Tail never counts unknown as a pass.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Checks
        Text("Risk checks", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp))
        TailCard(Modifier.fillMaxWidth()) {
            v.checks.forEachIndexed { i, c ->
                CheckRow(c, checkValue(c, t))
                if (i < v.checks.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        // Market
        Text("Market", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile("Liquidity", usdCompact(t.market.liquidityUsd), "Biggest pool", Modifier.weight(1f))
            StatTile("24h volume", usdCompact(t.market.volume24hUsd), "Biggest pool", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile("Holders", count(t.holders.count), "Beta data", Modifier.weight(1f))
            StatTile("GT score", t.gtScore?.let { decimal1(it) } ?: "n/a", "Trust score", Modifier.weight(1f))
        }

        // Top holders
        Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Top holders", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text("View all", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable(onClick = onViewHolders))
        }
        TailCard(Modifier.fillMaxWidth()) {
            val rows = (holders as? Load.Ok)?.value?.holders?.take(3).orEmpty()
            when {
                holders is Load.Loading || holders is Load.Idle -> LoadingBox(Modifier.padding(0.dp))
                rows.isEmpty() -> Text(
                    t.holders.top10Pct?.let { "The top 10 wallets hold ${pct(it, signed = false)} of the supply." } ?: "Wallet list is not available for this token.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp),
                )
                else -> rows.forEachIndexed { i, h ->
                    HolderRowItem(h, t.verdict.level)
                    if (i < rows.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }

        // Actions
        if (v.level == Level.HIGH_RISK) {
            PrimaryButton("Watch with alerts", onAlert, icon = Icons.Rounded.NotificationsActive)
            SecondaryButton("Buy anyway", onBuy, icon = Icons.Rounded.SwapVert, filled = true)
        } else {
            PrimaryButton("Buy with wallet", onBuy, icon = Icons.Rounded.SwapVert)
            SecondaryButton("Set price alert", onAlert, icon = Icons.Rounded.NotificationsActive)
        }
        Attribution(Modifier.padding(bottom = 8.dp))
    }
}

@Composable
private fun InfoChip(text: String) {
    Box(Modifier.clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 12.dp, vertical = 6.dp)) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun CheckRow(c: Check, value: String?) {
    val color = statusColor(c.status)
    val icon = when (c.status) {
        CheckStatus.PASS -> Icons.Rounded.CheckCircleOutline
        CheckStatus.WARN -> Icons.Rounded.WarningAmber
        CheckStatus.FAIL -> Icons.Rounded.Cancel
        CheckStatus.UNKNOWN -> Icons.Rounded.HelpOutline
    }
    val container = when (c.status) {
        CheckStatus.PASS -> MaterialTheme.tail.successContainer
        CheckStatus.WARN -> MaterialTheme.tail.warningContainer
        CheckStatus.FAIL -> MaterialTheme.colorScheme.errorContainer
        CheckStatus.UNKNOWN -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(container), contentAlignment = Alignment.Center) { Icon(icon, null, tint = color) }
        Column(Modifier.weight(1f)) {
            Text(c.label, style = MaterialTheme.typography.titleSmall)
            Text(c.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 6)
        }
        if (value != null) Text(value, style = Mono.body, color = color)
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

@Composable
fun HolderRowItem(h: HolderRow, level: Level?, onClick: (() -> Unit)? = null) {
    val bar = if (level == Level.HIGH_RISK) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("${h.rank}", style = Mono.label, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(20.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(shortAddress(h.address), style = Mono.body)
            LinearProgressIndicator(progress = { ((h.percentage ?: 0.0) / 100.0).toFloat().coerceIn(0f, 1f) }, Modifier.fillMaxWidth().height(4.dp).clip(CircleShape), color = bar, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest, gapSize = 0.dp, drawStopIndicator = {})
        }
        Text(pct(h.percentage, signed = false), style = Mono.body, textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.width(64.dp))
    }
}
