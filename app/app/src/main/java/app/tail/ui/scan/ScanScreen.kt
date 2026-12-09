package app.tail.ui.scan

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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

    LaunchedEffect(Unit) { if (!hasCamera) permission.launch(Manifest.permission.CAMERA) }

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).imePadding()) {
        TailTopBar("Scan", trailing = { WalletPill(wallet) })
        Spacer(Modifier.height(8.dp))
        // Camera viewport, 328 x 232: Figma "Camera viewport"
        val viewportShape = RoundedCornerShape(24.dp)
        Box(
            Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(232.dp)
                .clip(viewportShape).background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, viewportShape)
                .then(if (hasCamera) Modifier else Modifier.clickable { permission.launch(Manifest.permission.CAMERA) }),
        ) {
            if (hasCamera) {
                QrScannerView(torch, onCode = { raw ->
                    val a = extractAddress(raw)
                    if (a != null && !handled) { handled = true; onAnalyze(a) }
                }, modifier = Modifier.fillMaxSize())
            }
            Icon(TailIcons.Viewfinder, null, Modifier.align(Alignment.TopCenter).padding(top = 38.dp).size(120.dp), tint = MaterialTheme.colorScheme.primary)
            Text(
                if (hasCamera) "Point the camera at a token QR code" else "Tap to allow camera access",
                style = MaterialTheme.typography.bodyMedium,
                color = if (hasCamera) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 174.dp),
            )
            Box(
                Modifier.align(Alignment.TopEnd).padding(8.dp).size(48.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable { if (hasCamera) torch = !torch else permission.launch(Manifest.permission.CAMERA) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(TailIcons.Bolt, "Flashlight", tint = if (torch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("Token address", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp))
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            value = text, onValueChange = { text = it }, singleLine = true,
            modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = if (text.isNotEmpty()) ({ IconButton(onClick = { text = "" }) { Icon(Icons.Rounded.Close, "Clear") } }) else null,
            placeholder = { Text("Paste or scan a token address") },
            textStyle = Mono.body,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { address?.let(onAnalyze) }),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        )
        Text(
            error ?: "Solana token mint address", style = MaterialTheme.typography.bodySmall,
            color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp),
        )
        Spacer(Modifier.height(16.dp))
        PrimaryButton("Analyze token", onClick = { address?.let(onAnalyze) }, enabled = address != null, modifier = Modifier.padding(horizontal = 16.dp))

        if (recents.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            SectionTitle("Recent scans", action = "Clear", onAction = onClearRecents)
            Spacer(Modifier.height(8.dp))
            TailCard(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
                recents.forEach { r ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onAnalyze(r.address) }.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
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
                }
            }
        }
        Attribution()
        Spacer(Modifier.height(8.dp))
    }
}
