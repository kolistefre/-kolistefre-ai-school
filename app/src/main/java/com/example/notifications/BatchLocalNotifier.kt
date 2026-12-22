package com.example.notifications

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
import com.example.MainActivity
import com.example.R
import com.example.data.CloudBatchNotification

object BatchLocalNotifier {

    private const val CHANNEL_ID = "batch_updates"
    private const val CHANNEL_NAME = "Batch Updates & Alerts"
    private const val PREFS_NAME = "batch_notif_prefs"
    private const val KEY_DELIVERED_PREFIX = "delivered_"
    private const val KEY_READ_PREFIX = "read_"

    fun hasNotificationPermission(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
    }

    fun getSavedReadIds(context: Context, uid: String): Set<String> {
        if (uid.isBlank()) return emptySet()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet("$KEY_READ_PREFIX$uid", emptySet())?.toSet() ?: emptySet()
    }

    fun saveReadIds(context: Context, uid: String, readIds: Set<String>) {
        if (uid.isBlank()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putStringSet("$KEY_READ_PREFIX$uid", readIds.take(200).toSet())
            .apply()
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Alerts from your enrolled batch manager & teachers"
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun notifyNewBatchAlerts(
        context: Context,
        uid: String,
        enrolledBatchIds: Set<String>,
        notifications: List<CloudBatchNotification>
    ) {
        if (uid.isBlank() || enrolledBatchIds.isEmpty() || notifications.isEmpty()) return
        val filtered = notifications.filter { enrolledBatchIds.contains(it.batchId) }
        if (filtered.isEmpty()) return

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val deliveredKey = "$KEY_DELIVERED_PREFIX$uid"
        val alreadyDelivered = prefs.getStringSet(deliveredKey, emptySet())?.toMutableSet()
            ?: mutableSetOf()

        val unseen = filtered.filter { it.id.isNotBlank() && !alreadyDelivered.contains(it.id) }
        if (unseen.isEmpty()) return

        if (hasNotificationPermission(context)) {
            ensureChannel(context)
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                1001,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            unseen.take(3).forEach { notif ->
                val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.kolistefre_icon_emblem)
                    .setContentTitle("${notif.batchTitle}: ${notif.title}")
                    .setContentText(notif.message)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(notif.message))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setAutoCancel(true)
                    .setContentIntent(pendingIntent)

                runCatching {
                    NotificationManagerCompat.from(context).notify(
                        notif.id.hashCode(),
                        builder.build()
                    )
                }
            }
        }

        // Record delivered IDs so they are not repeatedly popped on every recomposition
        unseen.forEach { alreadyDelivered.add(it.id) }
        prefs.edit()
            .putStringSet(deliveredKey, alreadyDelivered.toList().takeLast(200).toSet())
            .apply()
    }
}
