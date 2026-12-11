package app.tail.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tail.data.CheckStatus
import app.tail.data.Level
import app.tail.ui.pct
import app.tail.ui.shortAddress
import app.tail.ui.theme.Mono
import app.tail.ui.theme.tail

private fun Modifier.rowClick(onClick: (() -> Unit)?) = if (onClick != null) clickable(onClick = onClick) else this

// ---- TokenRow ----

/**
 * Figma "TokenRow": avatar, name with a subtitle (and a badge when risky), price and its 24h change.
 * Risk Caution / High risk shows the badge; Safe and unknown show none.
 */
@Composable
fun TokenRow(
    name: String,
    subtitle: String,
    imageUrl: String?,
    price: String,
    change: Double?,
    modifier: Modifier = Modifier,
    risk: Level? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().rowClick(onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TokenAvatar(name, imageUrl)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (risk == Level.CAUTION || risk == Level.HIGH_RISK) VerdictBadge(risk)
            }
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(price, style = Mono.body, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
            PriceChange(change)
        }
    }
}

/** [TokenRow] while its data loads: same height and layout, so the list does not jump when the real rows arrive. */
@Composable
fun TokenRowSkeleton(modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Skeleton(Modifier.size(AvatarSize.M.dp), CircleShape)
        Column(Modifier.weight(1f).height(44.dp), verticalArrangement = Arrangement.SpaceEvenly) {
            Skeleton(Modifier.fillMaxWidth(0.55f).height(16.dp))
            Skeleton(Modifier.fillMaxWidth(0.35f).height(12.dp))
        }
        Column(Modifier.height(44.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.SpaceEvenly) {
            Skeleton(Modifier.width(72.dp).height(16.dp))
            Skeleton(Modifier.width(48.dp).height(12.dp))
        }
    }
}

// ---- CheckRow ----

/** Figma "CheckRow": Status Pass / Warn / Fail / Unknown, with the check's value on the right. */
@Composable
fun CheckRow(label: String, detail: String, status: CheckStatus, value: String?, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.tail
    val icon = when (status) {
        CheckStatus.PASS -> TailIcons.CheckCircle
        CheckStatus.WARN -> TailIcons.AlertTriangle
        CheckStatus.FAIL -> TailIcons.XCircle
        CheckStatus.UNKNOWN -> TailIcons.HelpCircle
    }
    val container = when (status) {
        CheckStatus.PASS -> t.successContainer
        CheckStatus.WARN -> t.warningContainer
        CheckStatus.FAIL -> c.errorContainer
        CheckStatus.UNKNOWN -> c.surfaceContainerHigh
    }
    val onContainer = when (status) {
        CheckStatus.PASS -> t.onSuccessContainer
        CheckStatus.WARN -> t.onWarningContainer
        CheckStatus.FAIL -> c.onErrorContainer
        CheckStatus.UNKNOWN -> c.onSurfaceVariant
    }
    val valueColor = when (status) {
        CheckStatus.PASS -> t.success
        CheckStatus.WARN -> t.warning
        CheckStatus.FAIL -> c.error
        CheckStatus.UNKNOWN -> c.onSurfaceVariant
    }
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(container), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(20.dp), tint = onContainer)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = c.onSurface)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 6)
        }
        if (value != null) Text(value, style = Mono.body, color = valueColor, maxLines = 1)
    }
}

// ---- HolderRow ----

/** Figma "HolderRow": Concentration Normal / Elevated / High, set by how much of the supply this wallet holds. */
enum class Concentration { Normal, Elevated, High;
    companion object {
        fun of(percentage: Double?) = when { percentage == null -> Normal; percentage >= 20 -> High; percentage >= 10 -> Elevated; else -> Normal }
    }
}

@Composable
fun HolderRow(rank: Int, address: String, percentage: Double?, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val c = MaterialTheme.colorScheme
    val bar = when (Concentration.of(percentage)) {
        Concentration.Normal -> c.primary
        Concentration.Elevated -> MaterialTheme.tail.warning
        Concentration.High -> c.error
    }
    Row(
        modifier.fillMaxWidth().rowClick(onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("$rank", style = Mono.label, color = c.onSurfaceVariant, modifier = Modifier.width(16.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(shortAddress(address), style = Mono.body, color = c.onSurface, maxLines = 1)
            Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(c.outlineVariant)) {
                Box(Modifier.fillMaxWidth(((percentage ?: 0.0) / 100.0).toFloat().coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(bar))
            }
        }
        Text(pct(percentage, signed = false), style = Mono.body, color = c.onSurface, maxLines = 1)
    }
}

/** [HolderRow] while its data loads. */
@Composable
fun HolderRowSkeleton(modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Skeleton(Modifier.width(16.dp).height(16.dp))
        // 16 + 12 + 4 = the 20 + 8 + 4 of a real row, so the row is 56 dp either way.
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Skeleton(Modifier.width(120.dp).height(16.dp))
            Skeleton(Modifier.fillMaxWidth().height(4.dp), CircleShape)
        }
        Skeleton(Modifier.width(48.dp).height(16.dp))
    }
}

// ---- AlertRow ----

/** Figma "AlertRow": a bell, what it watches, and a switch. Switching it off removes the alert. */
@Composable
fun AlertRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(c.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(TailIcons.Bell, null, Modifier.size(20.dp), tint = c.onPrimaryContainer)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = c.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 2)
        }
        TailSwitch(checked, onCheckedChange)
    }
}

/** [AlertRow] while the list loads. */
@Composable
fun AlertRowSkeleton(modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Skeleton(Modifier.size(40.dp), CircleShape)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Skeleton(Modifier.fillMaxWidth(0.6f).height(16.dp))
            Skeleton(Modifier.fillMaxWidth(0.4f).height(12.dp))
        }
        Skeleton(Modifier.size(52.dp, 32.dp), CircleShape)
    }
}

/** Figma "StatTile" while its number loads. */
@Composable
fun StatTileSkeleton(modifier: Modifier = Modifier) {
    // Same box as StatTile (12 dp radius and padding): 12 + 12 + 20 + 12 + 12 = the 68 dp of its three text lines, so the tile is 92 dp either way.
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Skeleton(Modifier.width(72.dp).height(12.dp))
        Skeleton(Modifier.width(96.dp).height(20.dp))
        Skeleton(Modifier.width(64.dp).height(12.dp))
    }
}

// ---- StatTile ----

/** Figma "StatTile": Tone Neutral / Positive / Negative colors the caption. */
enum class StatTone { Neutral, Positive, Negative }

@Composable
fun StatTile(label: String, value: String, caption: String?, modifier: Modifier = Modifier, tone: StatTone = StatTone.Neutral) {
    val c = MaterialTheme.colorScheme
    val captionColor: Color = when (tone) {
        StatTone.Neutral -> c.onSurfaceVariant
        StatTone.Positive -> MaterialTheme.tail.success
        StatTone.Negative -> c.error
    }
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(c.surfaceContainerLow).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
        Text(value, style = Mono.title, color = c.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (caption != null) Text(caption, style = MaterialTheme.typography.bodySmall, color = captionColor)
    }
}
