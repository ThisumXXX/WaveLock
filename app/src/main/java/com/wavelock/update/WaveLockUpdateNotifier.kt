package com.wavelock.update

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
import com.wavelock.MainActivity
import com.wavelock.R

/**
 * Posts a high-priority Android notification whenever a new GitHub Release of
 * WaveLock is published. Tapping the notification opens WaveLock directly into
 * the In-App Update Installer sheet without needing a browser or GitHub visit.
 */
object WaveLockUpdateNotifier {

    const val EXTRA_OPEN_UPDATE = "com.wavelock.EXTRA_OPEN_UPDATE"
    private const val CHANNEL_ID = "wavelock_updates_v1"
    private const val NOTIF_ID = 8202

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "WaveLock App Updates",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts you when a new free WaveLock update is ready to install in-app"
                setShowBadge(true)
            }
            nm.createNotificationChannel(channel)
        }
    }

    fun notifyUpdateAvailable(context: Context, update: AppUpdateInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_UPDATE, true)
        }
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val contentPendingIntent = PendingIntent.getActivity(context, 8202, openIntent, piFlags)

        val bodyText = "Tap to download & install right inside WaveLock. ${update.notes}"

        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_wavelock)
            .setContentTitle("WaveLock v${update.versionName} Update Ready")
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(contentPendingIntent)
            .addAction(0, "Update In-App", contentPendingIntent)
            .build()

        runCatching { nm.notify(NOTIF_ID, notif) }
    }
}
