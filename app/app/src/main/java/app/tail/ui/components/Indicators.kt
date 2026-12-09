package app.tail.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.tail.data.Level
import app.tail.ui.pct
import app.tail.ui.theme.Mono
import app.tail.ui.theme.tail
import coil3.compose.SubcomposeAsyncImage
import kotlin.math.abs

@Composable
fun levelColor(level: Level): Color = when (level) {
    Level.SAFE -> MaterialTheme.tail.success
    Level.CAUTION -> MaterialTheme.tail.warning
    Level.HIGH_RISK -> MaterialTheme.colorScheme.error
}

// ---- VerdictBadge ----

enum class BadgeSize { S, M }

private data class BadgeStyle(val container: Color, val content: Color, val icon: ImageVector, val label: String)

/** Figma "VerdictBadge": Level x Size. `level == null` is the Unknown variant. */
@Composable
fun VerdictBadge(level: Level?, modifier: Modifier = Modifier, size: BadgeSize = BadgeSize.S) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.tail
    val s = when (level) {
        Level.SAFE -> BadgeStyle(t.successContainer, t.onSuccessContainer, TailIcons.ShieldCheck, "Safe")
        Level.CAUTION -> BadgeStyle(t.warningContainer, t.onWarningContainer, TailIcons.AlertTriangle, "Caution")
        Level.HIGH_RISK -> BadgeStyle(c.errorContainer, c.onErrorContainer, TailIcons.ShieldAlert, "High risk")
        null -> BadgeStyle(c.surfaceContainerHigh, c.onSurfaceVariant, TailIcons.HelpCircle, "Unknown")
    }
    val small = size == BadgeSize.S
    Row(
        modifier.clip(CircleShape).background(s.container).padding(horizontal = if (small) 8.dp else 12.dp, vertical = if (small) 4.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(s.icon, null, Modifier.size(if (small) 16.dp else 20.dp), tint = s.content)
        Text(s.label, style = if (small) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge, color = s.content, maxLines = 1)
    }
}

// ---- Chip ----

enum class ChipState { Default, Selected, Tag }

@Composable
private fun Chip(label: String, state: ChipState, modifier: Modifier, onClick: (() -> Unit)?) {
    val c = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(8.dp)
    val (container, content) = when (state) {
        ChipState.Default -> Color.Transparent to c.onSurfaceVariant
        ChipState.Selected -> c.primaryContainer to c.onPrimaryContainer
        ChipState.Tag -> c.surfaceContainerHigh to c.onSurfaceVariant
    }
    Box(
        modifier.height(32.dp).clip(shape).background(container)
            .then(if (state == ChipState.Default) Modifier.border(1.dp, c.outlineVariant, shape) else Modifier)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = content, maxLines = 1)
    }
}

/** Figma "Chip" Default / Selected: a filter or option the user can pick. */
@Composable
fun TailChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) =
    Chip(label, if (selected) ChipState.Selected else ChipState.Default, modifier, onClick)

/** Figma "Chip" Tag: a read-only label. */
@Composable
fun TagChip(label: String, modifier: Modifier = Modifier) = Chip(label, ChipState.Tag, modifier, null)

// ---- PriceChange ----

/** Figma "PriceChange": Direction Up / Down / Flat. A missing value shows "n/a". */
@Composable
fun PriceChange(pct: Double?, modifier: Modifier = Modifier, suffix: String = "") {
    val c = MaterialTheme.colorScheme
    if (pct == null) {
        Text("n/a", style = Mono.label, color = c.onSurfaceVariant, modifier = modifier)
        return
    }
    val flat = abs(pct) < 0.05
    val up = pct > 0
    val color = when { flat -> c.onSurfaceVariant; up -> MaterialTheme.tail.success; else -> c.error }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (!flat) Icon(if (up) TailIcons.TrendingUp else TailIcons.TrendingDown, null, Modifier.size(16.dp), tint = color)
        Text((if (flat) pct(0.0, signed = false) else pct(pct)) + suffix, style = Mono.label, color = color, maxLines = 1)
    }
}

// ---- TokenAvatar ----

enum class AvatarSize(val dp: Dp) { S(32.dp), M(40.dp), L(56.dp) }

/** Figma "TokenAvatar": Size S / M / L. Shows the token image, or its first letter while loading or when there is none. */
@Composable
fun TokenAvatar(name: String, imageUrl: String?, modifier: Modifier = Modifier, size: AvatarSize = AvatarSize.M) {
    val letter = name.trim().firstOrNull()?.uppercase() ?: "?"
    val fallback: @Composable () -> Unit = {
        Box(modifier.size(size.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
            Text(
                letter, color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = if (size == AvatarSize.L) MaterialTheme.typography.titleLarge else MaterialTheme.typography.labelLarge,
            )
        }
    }
    if (imageUrl == null) fallback() else SubcomposeAsyncImage(
        model = imageUrl, contentDescription = name,
        modifier = modifier.size(size.dp).clip(CircleShape),
        loading = { fallback() }, error = { fallback() },
    )
}

// ---- Sparkline ----

/** Figma "Sparkline": a 2px price line, green when it ends above where it starts, red otherwise. */
@Composable
fun Sparkline(values: List<Double>, modifier: Modifier = Modifier.size(72.dp, 28.dp), up: Boolean? = null) {
    if (values.size < 2) { Box(modifier); return }
    val rising = up ?: (values.last() >= values.first())
    val color = if (rising) MaterialTheme.tail.success else MaterialTheme.colorScheme.error
    Canvas(modifier) {
        val min = values.min(); val max = values.max()
        val span = (max - min).takeIf { it > 0 } ?: 1.0
        val inset = 2.dp.toPx()
        val w = size.width - 2 * inset; val h = size.height - 2 * inset
        val path = Path()
        values.forEachIndexed { i, v ->
            val x = inset + w * i / (values.size - 1)
            val y = inset + h * (1 - ((v - min) / span).toFloat())
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

// ---- ScoreGauge ----

/** Figma "ScoreGauge": a 128 dp ring (9 dp thick) filled to the score, with the number and caption inside. */
@Composable
fun ScoreGauge(score: Int, level: Level, modifier: Modifier = Modifier) {
    val track = MaterialTheme.colorScheme.outlineVariant
    val arc = levelColor(level)
    Box(modifier.size(128.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = 9.dp.toPx()
            val topLeft = Offset(w / 2, w / 2)
            val arcSize = Size(size.width - w, size.height - w)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(w))
            drawArc(arc, -90f, 360f * score.coerceIn(0, 100) / 100f, false, topLeft, arcSize, style = Stroke(w))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$score", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
            Text("Safety score", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---- Switch ----

/** Figma "Switch": State On / Off. 52 x 32 track with a 24 dp thumb. */
@Composable
fun TailSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Box(
        modifier.size(52.dp, 32.dp).clip(CircleShape)
            .background(if (checked) c.primary else c.surfaceContainerHighest)
            .then(if (checked) Modifier else Modifier.border(1.dp, c.outline, CircleShape))
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(4.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(Modifier.size(24.dp).clip(CircleShape).background(if (checked) c.onPrimary else c.outline))
    }
}
