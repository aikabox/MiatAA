package com.example.ble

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
import com.example.MainActivity
import com.example.R

/**
 * Sends a standalone reminder notification when an active OBD2 BLE connection
 * drops unexpectedly so the user remembers to unplug the Nexlink dongle.
 */
object DisconnectReminderNotifier {
    private const val CHANNEL_ID = "miataa_disconnect_reminder"
    private const val NOTIFICATION_ID = 4202

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showDisconnectReminder(context: Context, deviceName: String) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val body = if (deviceName.isNotBlank()) {
            "Collegamento con $deviceName perso. Ricordati di staccare il dongle dalla presa OBD2."
        } else {
            context.getString(R.string.disconnect_reminder_body)
        }
        manager.notify(
            NOTIFICATION_ID,
            buildNotification(context, context.getString(R.string.disconnect_reminder_title), body)
        )
    }

    fun showTestNotification(context: Context): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannel(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        manager.notify(
            NOTIFICATION_ID,
            buildNotification(
                context,
                context.getString(R.string.disconnect_reminder_title),
                context.getString(R.string.disconnect_reminder_body)
            )
        )
        return true
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.disconnect_reminder_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.disconnect_reminder_channel_desc)
                enableVibration(true)
            }
            context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(context: Context, title: String, body: String) =
        NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_aa_style)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    context,
                    1,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            )
            .build()
}
