package app.tail.push

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import app.tail.MainActivity
import app.tail.R

/** Alert notifications. The backend sends FCM with `data: { type: "alert", alertId, token, kind, value }` (see functions/API.md). */
object Push {
    const val CHANNEL = "alerts"
    const val EXTRA_TYPE = "type"
    const val EXTRA_TOKEN = "token"
    const val EXTRA_SYMBOL = "symbol"
    const val EXTRA_BUY = "buy"
    const val TYPE_ALERT = "alert"

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) != null) return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Token alerts", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Price, liquidity and holder alerts you set in Tail"
            },
        )
    }

    /** Android 13+ needs a runtime grant before notifications show. Below that it is always true. */
    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Posts the alert. Tapping it reopens Tail on that token's verdict. */
    fun show(context: Context, title: String, body: String, data: Map<String, String>) {
        if (!canNotify(context)) return
        ensureChannel(context)
        fun launch(buy: Boolean) = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            data[EXTRA_TYPE]?.let { putExtra(EXTRA_TYPE, it) }
            data[EXTRA_TOKEN]?.let { putExtra(EXTRA_TOKEN, it) }
            data[EXTRA_SYMBOL]?.let { putExtra(EXTRA_SYMBOL, it) }
            if (buy) putExtra(EXTRA_BUY, true)
        }
        val id = (data["alertId"] ?: title).hashCode()
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pending = PendingIntent.getActivity(context, id, launch(buy = false), flags)
        // Swap shortcut: a second intent with its own request code, so the two do not overwrite each other.
        val buy = if (data["swap"] == "1" && data[EXTRA_TOKEN] != null) PendingIntent.getActivity(context, id + 1, launch(buy = true), flags) else null
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_tail)
            .setColor(0xFF1A237E.toInt())
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .addAction(0, "Open", pending)
            .apply { if (buy != null) addAction(0, "Buy 1 SOL", buy) }
            .build()
        context.getSystemService(NotificationManager::class.java).notify(id, notification)
    }
}
