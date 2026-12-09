package app.tail.ui.scan

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.tail.BuyUi
import app.tail.Load
import app.tail.ui.amount
import app.tail.ui.components.ButtonSize
import app.tail.ui.components.ButtonStyle
import app.tail.ui.components.TagChip
import app.tail.ui.components.TailButton
import app.tail.ui.components.TailCard
import app.tail.ui.components.TailIcons
import app.tail.ui.components.TailSheet
import app.tail.ui.components.VerdictBadge
import app.tail.ui.shortAddress
import app.tail.ui.theme.Mono
import app.tail.ui.usdCompact

/** Screen 07. The swap is a Jupiter order built by the backend; the wallet shows and signs the final route. */
@Composable
fun BuySheet(state: BuyUi, onAmount: (String) -> Unit, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val target = state.target ?: return
    val context = LocalContext.current
    val c = MaterialTheme.colorScheme
    if (state.doneSignature != null) {
        TailSheet(onDismiss, title = "Swap sent") {
            Text("Your wallet signed the swap and Jupiter submitted it to Solana.", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            if (state.doneSignature.length > 20) {
                Text(shortAddress(state.doneSignature, 8, 8), style = Mono.body, color = c.onSurface)
                TailButton("View on Solscan", { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://solscan.io/tx/${state.doneSignature}"))) }, Modifier.fillMaxWidth(), style = ButtonStyle.Outline)
            }
            TailButton("Done", onDismiss, Modifier.fillMaxWidth())
        }
        return
    }
    TailSheet(onDismiss, title = "Buy ${target.symbol}") {
        AmountCard("You pay", tag = "SOL", caption = if (state.solBalance != null) "Balance ${amount(state.solBalance)} SOL" else "Paid in SOL") {
            BasicTextField(
                value = state.amountSol, onValueChange = { onAmount(it.filter { ch -> ch.isDigit() || ch == '.' }.take(10)) },
                modifier = Modifier.weight(1f), singleLine = true,
                textStyle = Mono.title.copy(color = c.onSurface), cursorBrush = SolidColor(c.primary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Icon(TailIcons.Swap, null, Modifier.size(24.dp), tint = c.onSurfaceVariant) }
        AmountCard(
            "You receive (estimate)", tag = target.symbol,
            caption = "Estimated from the Coingecko market price. The final amount is set by the swap route you confirm in your wallet.",
        ) {
            Text(
                when (val e = state.estimate) { is Load.Ok -> "≈ " + amount(e.value); is Load.Loading -> "…"; is Load.Err -> "n/a"; else -> "–" },
                style = Mono.title, color = c.onSurface, modifier = Modifier.weight(1f),
            )
        }
        if (target.level != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            VerdictBadge(target.level)
            Text(
                listOfNotNull(target.score?.let { "Safety score $it" }, target.liquidityUsd?.let { "liquidity ${usdCompact(it)}" }).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
            )
        }
        if (state.error != null) Text(state.error, style = MaterialTheme.typography.bodySmall, color = c.error)
        TailButton(
            if (state.busy) "Waiting for wallet…" else "Confirm in wallet", onConfirm, Modifier.fillMaxWidth(), icon = TailIcons.Wallet,
            enabled = !state.busy && state.amountSol.toDoubleOrNull()?.let { it > 0 } == true,
        )
        TailButton("Cancel", onDismiss, Modifier.fillMaxWidth(), style = ButtonStyle.Text, size = ButtonSize.M)
    }
}

/** Figma "You pay" / "You receive": a label, the amount with its token tag, and a caption. */
@Composable
private fun AmountCard(label: String, tag: String, caption: String, amount: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    val c = MaterialTheme.colorScheme
    TailCard(Modifier.fillMaxWidth(), container = c.surfaceContainer) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                amount()
                TagChip(tag)
            }
            Text(caption, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
    }
}
