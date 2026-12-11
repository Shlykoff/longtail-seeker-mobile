package app.tail.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Figma "Divider": 1 dp, outline-variant. */
@Composable
fun TailDivider(modifier: Modifier = Modifier) = HorizontalDivider(modifier, thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

/** Figma "Attribution": the "Powered by Coingecko API" line (Coingecko attribution guide wording) under every screen showing Coingecko data. Tapping opens coingecko.com/en/api. */
@Composable
fun Attribution(modifier: Modifier = Modifier) {
    val uri = LocalUriHandler.current
    Box(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
        Text(
            "Powered by Coingecko API",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.clickable { runCatching { uri.openUri("https://www.coingecko.com/en/api?utm_source=tail&utm_medium=referral") } },
        )
    }
}

/** Figma "Section title" frame: a 16 sp title with an optional text action on the right. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        if (action != null) Text(action, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable(onClick = onAction))
    }
}

/** A rounded 16 dp surface: the frame behind Figma's lists, score card, sheets' amount boxes. */
@Composable
fun TailCard(
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    border: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(modifier, shape = RoundedCornerShape(16.dp), color = container, border = border) { Column(content = content) }
}

/** A [TailCard] holding rows separated by [TailDivider]s, like Figma's "Checks", "Holders" and "Active alerts" frames. */
@Composable
fun <T> CardList(items: List<T>, modifier: Modifier = Modifier, row: @Composable (T) -> Unit) {
    TailCard(modifier.fillMaxWidth()) {
        items.forEachIndexed { i, item ->
            row(item)
            if (i < items.lastIndex) TailDivider()
        }
    }
}

/** Figma "Flag banner" / "Critical banner": an icon and text on a colored card, optionally tappable with a chevron. */
@Composable
fun Banner(
    icon: ImageVector,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    padding: Int = 12,
    onClick: (() -> Unit)? = null,
    text: @Composable ColumnScope.() -> Unit,
) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(container)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(padding.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, Modifier.size(24.dp), tint = content)
        Column(Modifier.weight(1f), content = text)
        if (onClick != null) Icon(TailIcons.ChevronRight, null, Modifier.size(24.dp), tint = content)
    }
}

/** Figma "Address" chip: a monospace address on a pill, without the wallet icon. */
@Composable
fun AddressChip(text: String, modifier: Modifier = Modifier) {
    Box(modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Text(text, style = app.tail.ui.theme.Mono.label, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}

/** Figma "skeleton": a placeholder block shown while data loads. It pulses slowly, so a wait never looks frozen. */
@Composable
fun Skeleton(modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(8.dp)) {
    val alpha by rememberInfiniteTransition(label = "skeleton").animateFloat(
        initialValue = 0.5f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 900), RepeatMode.Reverse), label = "skeleton alpha",
    )
    Box(modifier.clip(shape).graphicsLayer { this.alpha = alpha }.background(MaterialTheme.colorScheme.surfaceContainerHigh))
}

/**
 * One row of a long list that scrolls as a single [TailCard]: the first row rounds the top corners, the last one the bottom,
 * and a [TailDivider] sits between rows. Use it for lists in a LazyColumn, where one card around all rows is not possible.
 */
@Composable
fun CardListRow(first: Boolean, last: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val top = if (first) 16.dp else 0.dp
    val bottom = if (last) 16.dp else 0.dp
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)).background(MaterialTheme.colorScheme.surfaceContainerLow)) {
        content()
        if (!last) TailDivider()
    }
}

/** Pull down to refresh a list. [refreshing] shows the spinner while the reload runs; the old rows stay on screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TailRefreshBox(refreshing: Boolean, onRefresh: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh, modifier = modifier) { content() }
}

/** Figma "Sheet": a 24 dp rounded bottom sheet with a handle, an optional title and 16 dp gaps. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TailSheet(onDismiss: () -> Unit, title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = { Box(Modifier.padding(top = 12.dp).size(32.dp, 4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant)) },
    ) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp).navigationBarsPadding().imePadding(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (title != null) Text(title, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
            content()
        }
    }
}

@Composable
fun ErrorBox(message: String, onRetry: (() -> Unit)?, modifier: Modifier = Modifier, inset: Dp = 16.dp) {
    TailCard(modifier.fillMaxWidth().padding(horizontal = inset), container = MaterialTheme.colorScheme.errorContainer) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
            if (onRetry != null) Text("Try again", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.clickable(onClick = onRetry))
        }
    }
}
