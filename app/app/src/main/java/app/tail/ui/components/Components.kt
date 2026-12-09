package app.tail.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.tail.MainViewModel
import app.tail.Tab
import app.tail.data.Level
import app.tail.ui.pct
import app.tail.ui.shortAddress
import app.tail.ui.theme.Mono
import app.tail.ui.theme.tail
import coil3.compose.SubcomposeAsyncImage

@Composable
fun TailTopBar(title: String, onBack: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
        } else Spacer(Modifier.width(8.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        trailing()
        Spacer(Modifier.width(8.dp))
    }
}

/** Set by the app root: what "Disconnect" does. */
val LocalDisconnect = androidx.compose.runtime.staticCompositionLocalOf<() -> Unit> { {} }

@Composable
fun WalletPill(address: String?) {
    if (address == null) return
    var menu by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val disconnect = LocalDisconnect.current
    Box {
        Row(
            Modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).clickable { menu = true }.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Rounded.AccountBalanceWallet, null, Modifier.size(16.dp))
            Text(shortAddress(address, 4, 4), style = Mono.label)
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text("Disconnect wallet") }, onClick = { menu = false; disconnect() })
        }
    }
}

@Composable
fun TokenAvatar(name: String, imageUrl: String?, size: Dp = 40.dp) {
    val letter = name.trim().firstOrNull()?.uppercase() ?: "?"
    val fallback: @Composable () -> Unit = {
        Box(Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
            Text(letter, style = if (size >= 48.dp) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (imageUrl == null) fallback() else SubcomposeAsyncImage(
        model = imageUrl, contentDescription = name,
        modifier = Modifier.size(size).clip(CircleShape),
        loading = { fallback() }, error = { fallback() },
    )
}

@Composable
fun TailCard(modifier: Modifier = Modifier, container: Color = MaterialTheme.colorScheme.surfaceContainerLow, border: BorderStroke? = null, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier, shape = RoundedCornerShape(16.dp), color = container, border = border) {
        Column(content = content)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (action != null) Text(action, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable(onClick = onAction))
    }
}

@Composable
fun ChangeText(pct: Double?, modifier: Modifier = Modifier, suffix: String = "") {
    if (pct == null) { Text("n/a", style = Mono.label, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier); return }
    val up = pct >= 0
    val color = if (up) MaterialTheme.tail.success else MaterialTheme.colorScheme.error
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(if (up) Icons.AutoMirrored.Rounded.TrendingUp else Icons.AutoMirrored.Rounded.TrendingDown, null, tint = color, modifier = Modifier.size(16.dp))
        Text(pct(pct) + suffix, style = Mono.label, color = color)
    }
}

private data class BadgeStyle(val container: Color, val content: Color, val icon: ImageVector, val label: String)

@Composable
fun LevelBadge(level: Level, modifier: Modifier = Modifier, compact: Boolean = false) {
    val s = when (level) {
        Level.SAFE -> BadgeStyle(MaterialTheme.tail.successContainer, MaterialTheme.tail.onSuccessContainer, Icons.Rounded.VerifiedUser, "Safe")
        Level.CAUTION -> BadgeStyle(MaterialTheme.tail.warningContainer, MaterialTheme.tail.onWarningContainer, Icons.Rounded.WarningAmber, "Caution")
        Level.HIGH_RISK -> BadgeStyle(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer, Icons.Rounded.GppBad, "High risk")
    }
    Row(
        modifier.clip(RoundedCornerShape(50)).background(s.container).padding(horizontal = if (compact) 8.dp else 12.dp, vertical = if (compact) 3.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(s.icon, null, tint = s.content, modifier = Modifier.size(if (compact) 14.dp else 16.dp))
        Text(s.label, style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge, color = s.content)
    }
}

@Composable
fun TailChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        shape = RoundedCornerShape(8.dp),
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Box(Modifier.height(32.dp).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null) {
    Button(
        onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth().height(48.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh, disabledContentColor = MaterialTheme.colorScheme.outline,
        ),
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, filled: Boolean = false) {
    OutlinedButton(
        onClick = onClick, modifier = modifier.fillMaxWidth().height(48.dp), shape = CircleShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = if (filled) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent, contentColor = if (filled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary),
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun Attribution(modifier: Modifier = Modifier) {
    Text(
        "Data by Coingecko API", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center, modifier = modifier.fillMaxWidth().padding(vertical = 16.dp),
    )
}

@Composable
fun ErrorBox(message: String, onRetry: (() -> Unit)?, modifier: Modifier = Modifier) {
    TailCard(modifier.fillMaxWidth().padding(horizontal = 16.dp), container = MaterialTheme.colorScheme.errorContainer) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
            if (onRetry != null) Text("Try again", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.clickable(onClick = onRetry))
        }
    }
}

@Composable
fun LoadingBox(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(strokeWidth = 3.dp) }
}

@Composable
fun StatTile(label: String, value: String, caption: String?, modifier: Modifier = Modifier, captionColor: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    TailCard(modifier) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = Mono.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (caption != null) Text(caption, style = MaterialTheme.typography.bodySmall, color = captionColor)
        }
    }
}

@Composable
fun BottomBar(selected: Tab, onSelect: (Tab) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Row(Modifier.fillMaxWidth().navigationBarsPadding().height(80.dp), verticalAlignment = Alignment.CenterVertically) {
            for ((tab, icon, label) in listOf(
                Triple(Tab.SCAN, Icons.Rounded.QrCodeScanner, "Scan"),
                Triple(Tab.ALERTS, Icons.Rounded.Notifications, "Alerts"),
                Triple(Tab.PORTFOLIO, Icons.Rounded.AccountBalanceWallet, "Portfolio"),
                Triple(Tab.RWA, Icons.Rounded.AccountBalance, "RWA"),
            )) {
                val active = tab == selected
                Column(
                    Modifier.weight(1f).clickable(onClick = { onSelect(tab) }, indication = null, interactionSource = null),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        Modifier.width(64.dp).height(32.dp).clip(CircleShape).background(if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) { Icon(icon, label, tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant) }
                    Text(label, style = MaterialTheme.typography.labelMedium, color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium)
                }
            }
        }
    }
}
