package app.tail.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.tail.MainActivity
import app.tail.R
import app.tail.data.Level
import app.tail.ui.pct
import app.tail.ui.theme.Amber
import app.tail.ui.theme.Green
import app.tail.ui.theme.Indigo
import app.tail.ui.theme.Neutral
import app.tail.ui.theme.Red
import kotlinx.coroutines.withTimeoutOrNull
import java.text.DateFormat
import java.util.Date
import kotlin.math.abs

/** Figma screen 12: 2x2 and 4x2 portfolio widgets, built from the same palette as the app. */
class PortfolioWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(COMPACT, WIDE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val store = WidgetStore(context)
        val wallet = store.wallet
        var snap = store.snapshot()
        if (wallet != null && (snap == null || System.currentTimeMillis() - snap.updatedAt > STALE_MS)) {
            withTimeoutOrNull(FETCH_TIMEOUT_MS) { WidgetData.fetch(context, wallet) }?.let { store.save(it); snap = it }
        }
        val history = store.history()
        val shown = snap
        provideContent { WidgetContent(connected = wallet != null, snap = shown, history = history) }
    }

    companion object {
        const val EXTRA_TAB = "tab"
        const val TAB_PORTFOLIO = "portfolio"
        private val COMPACT = DpSize(110.dp, 110.dp)
        private val WIDE = DpSize(250.dp, 110.dp)
        private const val STALE_MS = 10 * 60_000L
        private const val FETCH_TIMEOUT_MS = 25_000L
    }
}

class PortfolioWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = PortfolioWidget()
}

private fun cp(c: Color) = ColorProvider(c)

@Composable
private fun WidgetContent(connected: Boolean, snap: PortfolioSnapshot?, history: List<Double>) {
    val context = LocalContext.current
    val wide = LocalSize.current.width >= 250.dp
    val open = actionStartActivity(
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(PortfolioWidget.EXTRA_TAB, PortfolioWidget.TAB_PORTFOLIO),
    )
    Column(
        GlanceModifier.fillMaxSize().background(cp(Neutral.N800)).cornerRadius(24.dp).padding(16.dp).clickable(open),
        verticalAlignment = Alignment.Vertical.Top,
    ) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Vertical.CenterVertically) {
            Image(ImageProvider(R.drawable.ic_w_shield_check), null, GlanceModifier.size(16.dp), colorFilter = ColorFilter.tint(cp(Indigo.I300)))
            Spacer(GlanceModifier.width(8.dp))
            Text(if (wide) "Tail portfolio" else "Tail", style = TextStyle(color = cp(Neutral.N50), fontSize = 14.sp, fontWeight = FontWeight.Medium))
            if (wide && snap != null) {
                Spacer(GlanceModifier.defaultWeight())
                FlagBadge(snap)
            }
        }
        Spacer(GlanceModifier.defaultWeight())
        when {
            !connected -> Hint("Connect a wallet in Tail to see your portfolio.")
            snap == null -> Hint("Open Tail to load your portfolio.")
            else -> Body(snap, history, wide)
        }
    }
}

@Composable
private fun Hint(text: String) = Text(text, style = TextStyle(color = cp(Neutral.N300), fontSize = 12.sp))

@Composable
private fun ColumnScope.Body(snap: PortfolioSnapshot, history: List<Double>, wide: Boolean) {
    val value = "$" + java.text.NumberFormat.getNumberInstance(java.util.Locale.US).apply { minimumFractionDigits = 2; maximumFractionDigits = 2 }.format(snap.totalUsd)
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Vertical.CenterVertically) {
        Column(GlanceModifier.defaultWeight()) {
            Text(value, style = TextStyle(color = cp(Neutral.N50), fontSize = if (wide) 28.sp else 22.sp, fontWeight = FontWeight.Bold), maxLines = 1)
            Change(snap.changePct, if (wide) " today" else "")
        }
        if (wide && history.size >= 2) {
            Image(ImageProvider(sparkline(LocalContext.current, history)), null, GlanceModifier.size(72.dp, 28.dp))
        }
    }
    Spacer(GlanceModifier.defaultWeight())
    if (wide) {
        val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(snap.updatedAt))
        Text("Updated $time · Data by Coingecko API", style = TextStyle(color = cp(Neutral.N300), fontSize = 11.sp), maxLines = 1)
    } else {
        FlagBadge(snap)
    }
}

@Composable
private fun Change(value: Double?, suffix: String) {
    val flat = value == null || abs(value) < 0.05
    val color = when { flat -> Neutral.N300; value!! > 0 -> Green.G300; else -> Red.R300 }
    Row(verticalAlignment = Alignment.Vertical.CenterVertically) {
        if (!flat) {
            Image(ImageProvider(if (value!! > 0) R.drawable.ic_w_trend_up else R.drawable.ic_w_trend_down), null, GlanceModifier.size(16.dp), colorFilter = ColorFilter.tint(cp(color)))
            Spacer(GlanceModifier.width(4.dp))
        }
        Text(if (value == null) "n/a" else pct(value, signed = !flat) + suffix, style = TextStyle(color = cp(color), fontSize = 12.sp, fontWeight = FontWeight.Medium, fontFamily = FontFamily.Monospace), maxLines = 1)
    }
}

/** Figma "VerdictBadge" Size S: red when a holding is High risk, amber for Caution, green when every holding is Safe. */
@Composable
private fun FlagBadge(snap: PortfolioSnapshot) {
    val (bg, fg, icon, label) = when {
        snap.flagged > 0 && snap.worst == Level.HIGH_RISK -> Badge(Red.R900, Red.R100, R.drawable.ic_w_shield_alert, "${snap.flagged} flagged")
        snap.flagged > 0 -> Badge(Amber.A900, Amber.A100, R.drawable.ic_w_shield_alert, "${snap.flagged} flagged")
        else -> Badge(Green.G900, Green.G100, R.drawable.ic_w_shield_check, "All clear")
    }
    Row(GlanceModifier.background(cp(bg)).cornerRadius(12.dp).padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.Vertical.CenterVertically) {
        Image(ImageProvider(icon), null, GlanceModifier.size(14.dp), colorFilter = ColorFilter.tint(cp(fg)))
        Spacer(GlanceModifier.width(4.dp))
        Text(label, style = TextStyle(color = cp(fg), fontSize = 11.sp, fontWeight = FontWeight.Medium), maxLines = 1)
    }
}

private data class Badge(val bg: Color, val fg: Color, val icon: Int, val label: String)

/** Figma "Sparkline" (72x28, 2dp line) drawn to a bitmap: Glance has no Canvas. */
private fun sparkline(context: Context, values: List<Double>): Bitmap {
    val d = context.resources.displayMetrics.density
    val w = (72 * d).toInt(); val h = (28 * d).toInt()
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 2 * d; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        color = (if (values.last() >= values.first()) Green.G300 else Red.R300).toArgb()
    }
    val min = values.min(); val max = values.max()
    val span = (max - min).takeIf { it > 0 } ?: 1.0
    val inset = 2 * d
    val path = Path()
    values.forEachIndexed { i, v ->
        val x = inset + (w - 2 * inset) * i / (values.size - 1)
        val y = inset + (h - 2 * inset) * (1 - ((v - min) / span).toFloat())
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    Canvas(bmp).drawPath(path, paint)
    return bmp
}
