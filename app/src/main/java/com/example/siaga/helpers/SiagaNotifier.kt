package com.example.siaga.helpers

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.siaga.R
import com.example.siaga.activities.MainActivity
import com.example.siaga.models.TingkatPeringatan

/**
 * Posts local Android notifications for active early warnings (`UC20`) while respecting
 * `POST_NOTIFICATIONS` permission on Android 13+ and deduplicating repeated alerts.
 */
object SiagaNotifier {

    const val CHANNEL_ID = "siaga_early_warning"
    const val EXTRA_OPEN_WARNING = Config.EXTRA_OPEN_WARNING
    const val EXTRA_OPEN_CREATE_REPORT = Config.EXTRA_OPEN_CREATE_REPORT

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notification_channel_desc)
        }
        manager.createNotificationChannel(channel)
    }

    fun notifyNewWarnings(
        context: Context,
        sessionHandler: SessionHandler,
        items: List<EvaluatedWarningItem>,
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)

        val notifiedIds = sessionHandler.readNotifiedWarningIds()
        val pendingItems = items.filter { item ->
            (item.warning.tingkat == TingkatPeringatan.AWAS ||
                item.warning.tingkat == TingkatPeringatan.SIAGA ||
                !item.warning.isOtomatis) &&
                !notifiedIds.contains(item.warning.id)
        }
        if (pendingItems.isEmpty()) return

        val manager = NotificationManagerCompat.from(context)
        pendingItems.take(2).forEach { evaluated ->
            val warning = evaluated.warning
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_WARNING, true)
            }
            val openPending = PendingIntent.getActivity(
                context,
                warning.id.hashCode(),
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val reportIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_CREATE_REPORT, true)
            }
            val reportPending = PendingIntent.getActivity(
                context,
                warning.id.hashCode() + 1,
                reportIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val overrideSuffix = if (evaluated.isSafetyOverride) " [Prioritas Keselamatan]" else ""
            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_earthquake)
                .setContentTitle("${warning.tingkat.label}: ${warning.jenisBahaya}$overrideSuffix")
                .setContentText(warning.pesan)
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .bigText("${warning.pesan}\nSaran: ${warning.saranKewaspadaan}"),
                )
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(openPending)
                .addAction(
                    R.drawable.ic_nav_add,
                    context.getString(R.string.warning_action_report),
                    reportPending,
                )

            try {
                manager.notify(warning.id.hashCode(), builder.build())
                sessionHandler.markWarningNotified(warning.id)
            } catch (_: SecurityException) {
                // Permission may have been revoked asynchronously between check and post.
            }
        }
    }
}
