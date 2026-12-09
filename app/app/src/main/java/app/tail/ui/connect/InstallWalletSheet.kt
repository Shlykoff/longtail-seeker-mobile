package app.tail.ui.connect

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.tail.ui.components.PrimaryButton
import app.tail.ui.components.SecondaryButton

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
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstallWalletSheet(onRetry: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("No wallet found", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Tail signs everything in your wallet through Mobile Wallet Adapter. Seeker has one built in. On other phones, install a familiar wallet such as Solflare or Phantom, set it up, then come back and connect.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PrimaryButton("Get Solflare", { openStore(context, SOLFLARE) })
            SecondaryButton("Get Phantom", { openStore(context, PHANTOM) })
            TextButton(onClick = { onDismiss(); onRetry() }, Modifier.align(Alignment.CenterHorizontally)) { Text("I installed one, connect") }
        }
    }
}
