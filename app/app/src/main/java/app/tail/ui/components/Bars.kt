package app.tail.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tail.Tab
import app.tail.ui.shortAddress
import app.tail.ui.theme.Mono

/** Set by the app root: what "Disconnect" does. */
val LocalDisconnect = staticCompositionLocalOf<() -> Unit> { {} }

/** Figma "WalletChip": the connected wallet. Tapping it offers Disconnect. */
@Composable
fun WalletChip(address: String?, modifier: Modifier = Modifier) {
    if (address == null) return
    var menu by remember { mutableStateOf(false) }
    val disconnect = LocalDisconnect.current
    Box(modifier) {
        Row(
            Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable(role = Role.Button) { menu = true }.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(TailIcons.Wallet, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(shortAddress(address, 4, 4), style = Mono.label, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text("Disconnect wallet") },
                leadingIcon = { Icon(TailIcons.LogOut, null, Modifier.size(24.dp)) },
                onClick = { menu = false; disconnect() },
            )
        }
    }
}

/**
 * Figma "TopAppBar": Type Title (a tab's root screen, optional trailing slot) or Type Back (pass [onBack]).
 */
@Composable
fun TopAppBar(title: String, modifier: Modifier = Modifier, onBack: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null) {
    if (onBack != null) {
        Row(modifier.fillMaxWidth().height(64.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TailIconButton(TailIcons.ChevronLeft, onBack, contentDescription = "Back")
            Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            trailing?.invoke()
        }
    } else {
        Row(modifier.fillMaxWidth().height(64.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            trailing?.invoke()
        }
    }
}

/** Figma "NavItem": State Selected / Default. */
@Composable
fun NavItem(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Column(
        modifier.clickable(indication = null, interactionSource = null, role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            Modifier.size(64.dp, 32.dp).clip(CircleShape).background(if (selected) c.primaryContainer else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, label, Modifier.size(24.dp), tint = if (selected) c.onPrimaryContainer else c.onSurfaceVariant) }
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) c.onSurface else c.onSurfaceVariant)
    }
}

/** Figma "BottomNav": Active Scan / Alerts / Portfolio / RWA. */
@Composable
fun BottomNav(selected: Tab, onSelect: (Tab) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.fillMaxWidth().navigationBarsPadding().height(80.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            for ((tab, icon, label) in listOf(
                Triple(Tab.SCAN, TailIcons.Scan, "Scan"),
                Triple(Tab.ALERTS, TailIcons.Bell, "Alerts"),
                Triple(Tab.PORTFOLIO, TailIcons.Wallet, "Portfolio"),
                Triple(Tab.RWA, TailIcons.Landmark, "RWA"),
            )) NavItem(label, icon, tab == selected, { onSelect(tab) }, Modifier.weight(1f))
        }
    }
}
