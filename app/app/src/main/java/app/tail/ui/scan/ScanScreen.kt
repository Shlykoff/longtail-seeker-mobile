package app.tail.ui.scan

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.tail.data.Level
import app.tail.data.Store
import app.tail.ui.*
import app.tail.ui.components.*
import app.tail.ui.theme.Mono

@Composable
fun ScanScreen(
    wallet: String?,
    recents: List<Store.Recent>,
    error: String?,
    onAnalyze: (String) -> Unit,
    onClearRecents: () -> Unit,
) {
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    var torch by remember { mutableStateOf(false) }
    var handled by remember { mutableStateOf(false) }
    var hasCamera by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasCamera = it }
    val address = extractAddress(text)

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).imePadding()) {
        TailTopBar("Scan", trailing = { WalletPill(wallet) })
        Box(
            Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(256.dp)
                .clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceContainerLowest),
        ) {
            if (hasCamera) {
                QrScannerView(torch, onCode = { raw ->
                    val a = extractAddress(raw)
                    if (a != null && !handled) { handled = true; onAnalyze(a) }
                }, modifier = Modifier.fillMaxSize())
            }
            val bracket = MaterialTheme.colorScheme.primary
            Canvas(Modifier.align(Alignment.Center).offset(y = (-28).dp).size(96.dp)) {
                val c = bracket
                val len = 24.dp.toPx(); val w = 3.dp.toPx()
                fun corner(x: Float, y: Float, dx: Float, dy: Float) {
                    drawLine(c, Offset(x, y), Offset(x + dx * len, y), w, StrokeCap.Round)
                    drawLine(c, Offset(x, y), Offset(x, y + dy * len), w, StrokeCap.Round)
                }
                corner(0f, 0f, 1f, 1f); corner(size.width, 0f, -1f, 1f); corner(0f, size.height, 1f, -1f); corner(size.width, size.height, -1f, -1f)
            }
            if (!hasCamera) {
                Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Point the camera at a token QR code", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = { permission.launch(Manifest.permission.CAMERA) }) { Text("Allow camera") }
                }
            } else {
                Text("Point the camera at a token QR code", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp))
                FilledIconButton(onClick = { torch = !torch }, modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest)) {
                    Icon(if (torch) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff, "Flashlight")
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("Token address", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp))
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = text, onValueChange = { text = it }, singleLine = true,
            modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            placeholder = { Text("Paste or scan a token address") },
            textStyle = Mono.body,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { address?.let(onAnalyze) }),
            colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant),
        )
        Text(
            error ?: "Solana token mint address", style = MaterialTheme.typography.bodySmall,
            color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        Spacer(Modifier.height(8.dp))
        PrimaryButton("Analyze token", onClick = { address?.let(onAnalyze) }, enabled = address != null, modifier = Modifier.padding(horizontal = 16.dp))

        if (recents.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            SectionTitle("Recent scans", action = "Clear", onAction = onClearRecents)
            TailCard(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
                recents.forEachIndexed { i, r ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onAnalyze(r.address) }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        TokenAvatar(r.name, r.imageUrl)
                        Column(Modifier.weight(1f)) {
                            Text(r.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(r.symbol, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (r.level == Level.HIGH_RISK || r.level == Level.CAUTION) LevelBadge(r.level, compact = true)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(usd(r.priceUsd), style = Mono.body)
                            ChangeText(r.change24hPct)
                        }
                    }
                    if (i < recents.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
        Attribution()
        Spacer(Modifier.height(8.dp))
    }
}
