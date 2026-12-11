package app.tail.ui.alerts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.tail.data.AlertKind
import app.tail.ui.components.ButtonSize
import app.tail.ui.components.ButtonStyle
import app.tail.ui.components.TailButton
import app.tail.ui.components.TailCard
import app.tail.ui.components.TailChip
import app.tail.ui.components.TailSheet
import app.tail.ui.components.TailSwitch
import app.tail.ui.components.TailTextField
import app.tail.ui.components.TokenRow
import app.tail.ui.extractAddress
import app.tail.ui.shortAddress
import app.tail.ui.usd

/** What an alert is created for. [address] is null when the sheet starts from the Alerts tab and the user pastes it. */
data class AlertTarget(
    val address: String?, val name: String? = null, val symbol: String? = null, val imageUrl: String? = null,
    val priceUsd: Double? = null, val change24hPct: Double? = null,
)

private enum class What(val label: String) { PRICE("Price"), LIQUIDITY("Liquidity"), TOP10("Top 10 holders") }

/** Screen 09. */
@Composable
fun CreateAlertSheet(target: AlertTarget, error: String?, busy: Boolean, onCreate: (address: String, AlertKind, Double, swap: Boolean) -> Unit, onDismiss: () -> Unit) {
    var addressText by remember { mutableStateOf(target.address.orEmpty()) }
    var what by remember { mutableStateOf(What.PRICE) }
    var rises by remember { mutableStateOf(true) }
    var threshold by remember { mutableStateOf("") }
    var swap by remember { mutableStateOf(true) }
    val c = MaterialTheme.colorScheme

    val kind = when (what) {
        What.PRICE -> if (rises) AlertKind.PRICE_ABOVE else AlertKind.PRICE_BELOW
        What.LIQUIDITY -> AlertKind.LIQUIDITY_BELOW
        What.TOP10 -> AlertKind.TOP10_ABOVE
    }
    val address = if (target.address != null) target.address else extractAddress(addressText)
    val value = threshold.toDoubleOrNull()
    val valid = address != null && value != null && value > 0 && (kind != AlertKind.TOP10_ABOVE || value <= 100)

    TailSheet(onDismiss, title = "New alert") {
        if (target.address != null) {
            TailCard(Modifier.fillMaxWidth(), container = c.surfaceContainer) {
                TokenRow(target.name ?: shortAddress(target.address), target.symbol.orEmpty(), target.imageUrl, usd(target.priceUsd), target.change24hPct)
            }
        } else {
            TailTextField(addressText, { addressText = it }, label = "Token address", placeholder = "Paste a token address", supportingText = "Solana token mint address")
        }
        Text("Alert me when", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { What.entries.forEach { w -> TailChip(w.label, what == w, { what = w }) } }
        if (what == What.PRICE) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TailChip("Rises above", rises, { rises = true })
            TailChip("Falls below", !rises, { rises = false })
        }
        TailTextField(
            value = threshold, onValueChange = { threshold = it.filter { ch -> ch.isDigit() || ch == '.' }.take(14) },
            label = if (what == What.TOP10) "Threshold (%)" else "Threshold (USD)",
            placeholder = "0.00",
            supportingText = when {
                what == What.PRICE && target.priceUsd != null -> "Current ${usd(target.priceUsd)} (Coingecko onchain price)"
                what == What.LIQUIDITY -> "Alert when liquidity in the biggest pool falls below this"
                what == What.TOP10 -> "Alert when the top 10 wallets hold more than this share"
                else -> "Coingecko onchain price"
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Swap shortcut", style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                Text("Add a one-tap Buy action to the notification", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
            TailSwitch(swap, { swap = it })
        }
        if (error != null) Text(error, style = MaterialTheme.typography.bodySmall, color = c.error)
        TailButton(if (busy) "Creating…" else "Create alert", { onCreate(address!!, kind, value!!, swap) }, Modifier.fillMaxWidth(), enabled = valid && !busy)
        TailButton("Cancel", onDismiss, Modifier.fillMaxWidth(), style = ButtonStyle.Text, size = ButtonSize.M)
    }
}
