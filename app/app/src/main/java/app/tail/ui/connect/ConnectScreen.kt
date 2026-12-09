package app.tail.ui.connect

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.tail.BuildConfig
import app.tail.ui.components.Attribution
import app.tail.ui.components.ButtonStyle
import app.tail.ui.components.TailButton
import app.tail.ui.components.TailIcons

/** Screen 01. */
@Composable
fun ConnectScreen(seeker: Boolean, busy: Boolean, message: String?, onConnect: () -> Unit, onSkip: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
        ) {
            LogoMark()
            Text("Tail", style = MaterialTheme.typography.displaySmall, color = c.onSurface)
            Text("Know the token before you touch it.", style = MaterialTheme.typography.titleMedium, color = c.onSurfaceVariant, textAlign = TextAlign.Center)
            Column(Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Benefit(TailIcons.Scan, "Scan any token and get a plain-language verdict")
                Benefit(TailIcons.Bell, "Alerts on price, liquidity and holders that actually arrive")
                Benefit(TailIcons.Wallet, "Your keys stay in your wallet. You sign everything")
            }
        }
        Column(Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (message != null) Text(message, style = MaterialTheme.typography.bodySmall, color = c.error, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            TailButton(
                if (busy) "Connecting…" else if (seeker) "Connect with Seeker" else "Connect wallet", onConnect,
                Modifier.fillMaxWidth(), icon = TailIcons.Wallet, enabled = !busy,
            )
            Text(
                "We never see your keys. Every transaction is signed in your wallet.",
                style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
            if (BuildConfig.DEBUG) TailButton("Debug: continue without wallet", onSkip, Modifier.align(Alignment.CenterHorizontally), style = ButtonStyle.Text, size = app.tail.ui.components.ButtonSize.M)
            Attribution()
        }
    }
}

/** Figma "Logo mark": the shield on a 56 dp indigo tile. */
@Composable
private fun LogoMark() {
    Box(Modifier.size(56.dp).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
        Icon(TailIcons.ShieldCheck, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

/** Figma "Benefit": an icon and one sentence. */
@Composable
private fun Benefit(icon: ImageVector, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
    }
}
