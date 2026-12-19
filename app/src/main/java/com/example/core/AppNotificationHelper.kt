package com.example.core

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

/**
 * Lightweight Android notification dispatcher for long-running APK / DEX / Archive operations.
 * Respects runtime POST_NOTIFICATIONS permission on Android 13+ and uses FLAG_IMMUTABLE PendingIntents.
 */
object AppNotificationHelper {
    const val CHANNEL_OPS_ID = "apksplit_ops"
    private const val CHANNEL_OPS_NAME = "APK & File Operations"
    private const val CHANNEL_OPS_DESC = "Shows live progress and completion status for ApkSplit dev tasks"

    const val NOTIF_ID_PROGRESS = 4101
    const val NOTIF_ID_RESULT = 4102

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_OPS_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_OPS_ID,
                    CHANNEL_OPS_NAME,
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = CHANNEL_OPS_DESC
                    setShowBadge(false)
                    enableVibration(false)
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    private fun contentPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(context, 1001, intent, flags)
    }

    fun showProgress(
        context: Context,
        title: String,
        message: String,
        progress: Int? = null,
        max: Int = 100
    ) {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return
        val builder = NotificationCompat.Builder(context, CHANNEL_OPS_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(message)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(contentPendingIntent(context))
        if (progress != null && progress in 0..max) {
            builder.setProgress(max, progress, false)
        } else {
            builder.setProgress(0, 0, true)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_PROGRESS, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked while task was running
        }
    }

    fun dismissProgress(context: Context) {
        try {
            NotificationManagerCompat.from(context).cancel(NOTIF_ID_PROGRESS)
        } catch (_: SecurityException) {
        }
    }

    fun showResult(
        context: Context,
        title: String,
        message: String,
        success: Boolean
    ) {
        dismissProgress(context)
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return
        val icon = if (success) android.R.drawable.stat_sys_download_done else android.R.drawable.stat_notify_error
        val builder = NotificationCompat.Builder(context, CHANNEL_OPS_ID)
            .setSmallIcon(icon)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(contentPendingIntent(context))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_RESULT, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked before completion notification
        }
    }
}
