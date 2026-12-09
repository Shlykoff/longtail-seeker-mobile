package app.tail.ui.scan

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.tail.BuyUi
import app.tail.Load
import app.tail.ui.*
import app.tail.ui.components.*
import app.tail.ui.theme.Mono

/** Screen 07. The swap is a Jupiter order built by the backend; the wallet shows and signs the final route. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuySheet(state: BuyUi, onAmount: (String) -> Unit, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val target = state.target ?: return
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp).navigationBarsPadding().imePadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (state.doneSignature != null) {
                Text("Swap sent", style = MaterialTheme.typography.headlineSmall)
                Text("Your wallet signed the swap and Jupiter submitted it to Solana.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (state.doneSignature.length > 20) {
                    Text(shortAddress(state.doneSignature, 8, 8), style = Mono.body)
                    SecondaryButton("View on Solscan", { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://solscan.io/tx/${state.doneSignature}"))) })
                }
                PrimaryButton("Done", onDismiss)
                return@Column
            }
            Text("Buy ${target.symbol}", style = MaterialTheme.typography.headlineSmall)
            TailCard(Modifier.fillMaxWidth(), container = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("You pay", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = state.amountSol, onValueChange = { onAmount(it.filter { c -> c.isDigit() || c == '.' }.take(10)) },
                            modifier = Modifier.weight(1f), singleLine = true, textStyle = Mono.title,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent, focusedBorderColor = androidx.compose.ui.graphics.Color.Transparent),
                        )
                        Pill("SOL")
                    }
                    Text(if (state.solBalance != null) "Balance ${amount(state.solBalance)} SOL" else "Paid in SOL", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Icon(Icons.Rounded.SwapVert, null, Modifier.align(Alignment.CenterHorizontally))
            TailCard(Modifier.fillMaxWidth(), container = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("You receive (estimate)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            when (val e = state.estimate) { is Load.Ok -> "≈ " + amount(e.value); is Load.Loading -> "…"; is Load.Err -> "n/a"; else -> "–" },
                            style = Mono.title, modifier = Modifier.weight(1f),
                        )
                        Pill(target.symbol)
                    }
                    Text("Estimated from the Coingecko market price. The final amount is set by the swap route you confirm in your wallet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (target.level != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LevelBadge(target.level, compact = true)
                Text(listOfNotNull(target.score?.let { "Safety score $it" }, target.liquidityUsd?.let { "liquidity ${usdCompact(it)}" }).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (state.error != null) Text(state.error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            PrimaryButton(if (state.busy) "Waiting for wallet…" else "Confirm in wallet", onConfirm, enabled = !state.busy && state.amountSol.toDoubleOrNull()?.let { it > 0 } == true, icon = Icons.Rounded.AccountBalanceWallet)
            TextButton(onClick = onDismiss, Modifier.align(Alignment.CenterHorizontally)) { Text("Cancel") }
        }
    }
}

@Composable
private fun Pill(text: String) {
    Box(Modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}
