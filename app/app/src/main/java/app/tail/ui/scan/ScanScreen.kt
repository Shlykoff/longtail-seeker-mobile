package app.tail.ui.scan

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.tail.data.Store
import app.tail.ui.components.Attribution
import app.tail.ui.components.CardList
import app.tail.ui.components.IconButtonStyle
import app.tail.ui.components.SectionTitle
import app.tail.ui.components.TailButton
import app.tail.ui.components.TailIconButton
import app.tail.ui.components.TailIcons
import app.tail.ui.components.TailTextField
import app.tail.ui.components.TokenRow
import app.tail.ui.components.TopAppBar
import app.tail.ui.components.WalletChip
import app.tail.ui.extractAddress
import app.tail.ui.usd

/** Screen 02. */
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
        TopAppBar("Scan", trailing = { WalletChip(wallet) })
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            CameraViewport(
                hasCamera = hasCamera, torch = torch,
                onTorch = { if (hasCamera) torch = !torch else permission.launch(Manifest.permission.CAMERA) },
                onRequestCamera = { permission.launch(Manifest.permission.CAMERA) },
                onCode = { raw ->
                    val a = extractAddress(raw)
                    if (a != null && !handled) { handled = true; onAnalyze(a) }
                },
            )
            TailTextField(
                value = text, onValueChange = { text = it }, label = "Token address",
                placeholder = "Paste or scan a token address",
                supportingText = error ?: "Solana token mint address", isError = error != null,
                leadingIcon = TailIcons.Search,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { address?.let(onAnalyze) }),
            )
            TailButton("Analyze token", { address?.let(onAnalyze) }, Modifier.fillMaxWidth(), enabled = address != null)
            if (recents.isNotEmpty()) {
                SectionTitle("Recent scans", action = "Clear", onAction = onClearRecents)
                CardList(recents) { r ->
                    TokenRow(r.name, r.symbol, r.imageUrl, usd(r.priceUsd), r.change24hPct, risk = r.level, onClick = { onAnalyze(r.address) })
                }
            }
        }
        Attribution()
    }
}

/** Figma "Camera viewport": 232 dp, rounded 24, with the viewfinder, a hint and the flashlight button. */
@Composable
private fun CameraViewport(hasCamera: Boolean, torch: Boolean, onTorch: () -> Unit, onRequestCamera: () -> Unit, onCode: (String) -> Unit) {
    val c = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    Box(
        Modifier.fillMaxWidth().height(232.dp).clip(shape).background(c.surfaceContainerLowest).border(1.dp, c.outlineVariant, shape)
            .then(if (hasCamera) Modifier else Modifier.clickable(onClick = onRequestCamera)),
    ) {
        if (hasCamera) QrScannerView(torch, onCode = onCode, modifier = Modifier.fillMaxSize())
        Icon(TailIcons.Viewfinder, null, Modifier.align(Alignment.TopCenter).padding(top = 38.dp).size(120.dp), tint = c.primary)
        Text(
            if (hasCamera) "Point the camera at a token QR code" else "Tap to allow camera access",
            style = MaterialTheme.typography.bodyMedium,
            color = if (hasCamera) c.onSurfaceVariant else c.primary,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 174.dp),
        )
        TailIconButton(
            TailIcons.Zap, onTorch, Modifier.align(Alignment.TopEnd).padding(8.dp), style = IconButtonStyle.Tonal,
            contentDescription = "Flashlight", tint = if (torch) c.primary else null,
        )
    }
}
