package app.tail.ui.connect

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import app.tail.ui.components.ButtonSize
import app.tail.ui.components.ButtonStyle
import app.tail.ui.components.TailButton
import app.tail.ui.components.TailSheet

private const val SOLFLARE = "com.solflare.mobile"
private const val PHANTOM = "app.phantom"

private fun openStore(context: Context, pkg: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** Shown when no Mobile Wallet Adapter wallet is installed (a Seeker has one built in; other phones need Solflare or Phantom). */
@Composable
fun InstallWalletSheet(onRetry: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    TailSheet(onDismiss, title = "No wallet found") {
        Text(
            "Tail signs everything in your wallet through Mobile Wallet Adapter. Seeker has one built in. On other phones, install a familiar wallet such as Solflare or Phantom, set it up, then come back and connect.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TailButton("Get Solflare", { openStore(context, SOLFLARE) }, Modifier.fillMaxWidth())
        TailButton("Get Phantom", { openStore(context, PHANTOM) }, Modifier.fillMaxWidth(), style = ButtonStyle.Outline)
        TailButton("I installed one, connect", { onDismiss(); onRetry() }, Modifier.fillMaxWidth(), style = ButtonStyle.Text, size = ButtonSize.M)
    }
}
