package app.tail.ui.alerts

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.tail.data.AlertKind
import app.tail.ui.*
import app.tail.ui.components.*
import app.tail.ui.theme.Mono

/** What an alert is created for. [address] is null when the sheet starts from the Alerts tab and the user pastes it. */
data class AlertTarget(
    val address: String?, val name: String? = null, val symbol: String? = null, val imageUrl: String? = null,
    val priceUsd: Double? = null, val change24hPct: Double? = null,
)

private enum class What(val label: String) { PRICE("Price"), LIQUIDITY("Liquidity"), TOP10("Top 10 holders") }

/** Screen 09. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateAlertSheet(target: AlertTarget, error: String?, busy: Boolean, onCreate: (address: String, AlertKind, Double) -> Unit, onDismiss: () -> Unit) {
    var addressText by remember { mutableStateOf(target.address.orEmpty()) }
    var what by remember { mutableStateOf(What.PRICE) }
    var rises by remember { mutableStateOf(true) }
    var threshold by remember { mutableStateOf("") }

    val kind = when (what) {
        What.PRICE -> if (rises) AlertKind.PRICE_ABOVE else AlertKind.PRICE_BELOW
        What.LIQUIDITY -> AlertKind.LIQUIDITY_BELOW
        What.TOP10 -> AlertKind.TOP10_ABOVE
    }
    val address = if (target.address != null) target.address else extractAddress(addressText)
    val value = threshold.toDoubleOrNull()
    val valid = address != null && value != null && value > 0 && (kind != AlertKind.TOP10_ABOVE || value <= 100)

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp).navigationBarsPadding().imePadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("New alert", style = MaterialTheme.typography.headlineSmall)
            if (target.address != null) {
                TailCard(Modifier.fillMaxWidth(), container = MaterialTheme.colorScheme.surfaceContainer) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        TokenAvatar(target.name ?: "?", target.imageUrl)
                        Column(Modifier.weight(1f)) {
                            Text(target.name ?: shortAddress(target.address), style = MaterialTheme.typography.titleMedium)
                            Text(target.symbol ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(usd(target.priceUsd), style = Mono.body)
                            ChangeText(target.change24hPct)
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = addressText, onValueChange = { addressText = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp), label = { Text("Token address") }, textStyle = Mono.body,
                    supportingText = { Text("Solana token mint address") },
                )
            }
            Text("Alert me when", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { What.entries.forEach { w -> TailChip(w.label, what == w) { what = w } } }
            if (what == What.PRICE) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TailChip("Rises above", rises) { rises = true }
                TailChip("Falls below", !rises) { rises = false }
            }
            OutlinedTextField(
                value = threshold, onValueChange = { threshold = it.filter { c -> c.isDigit() || c == '.' }.take(14) },
                singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), textStyle = Mono.title,
                label = { Text(if (what == What.TOP10) "Threshold (%)" else "Threshold (USD)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                supportingText = {
                    Text(
                        when {
                            what == What.PRICE && target.priceUsd != null -> "Current ${usd(target.priceUsd)} (Coingecko onchain price)"
                            what == What.LIQUIDITY -> "Alert when liquidity in the biggest pool falls below this"
                            what == What.TOP10 -> "Alert when the top 10 wallets hold more than this share"
                            else -> "Coingecko onchain price"
                        },
                    )
                },
            )
            if (error != null) Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            PrimaryButton(if (busy) "Creating…" else "Create alert", onClick = { onCreate(address!!, kind, value!!) }, enabled = valid && !busy)
            TextButton(onClick = onDismiss, Modifier.align(Alignment.CenterHorizontally)) { Text("Cancel") }
        }
    }
}
