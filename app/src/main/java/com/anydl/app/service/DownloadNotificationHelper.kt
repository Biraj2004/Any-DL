package com.anydl.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.anydl.app.MainActivity
import com.anydl.app.R

class DownloadNotificationHelper(private val context: Context) {

    private val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    companion object {
        const val CHANNEL_ID = "anydl_download_channel"
        const val NOTIFICATION_ID_BASE = 10000
    }

    init {
        createChannel()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    fun buildProgressNotification(
        title: String,
        progress: Int,
        max: Int = 100,
        isIndeterminate: Boolean = false
    ): NotificationCompat.Builder {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_anydl_logo)
            .setContentTitle(context.getString(R.string.downloading_notification_title, title))
            .setContentText(if (isIndeterminate) "Downloading…" else "$progress%")
            .setProgress(max, progress, isIndeterminate)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
    }

    fun showCompletionNotification(id: Int, title: String, displayPath: String? = null) {
        val intent = Intent(context, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val subtext = displayPath ?: context.getString(R.string.download_complete_title)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_anydl_logo)
            .setContentTitle("Download Complete: $title")
            .setContentText("Saved to: $subtext")
            .setStyle(NotificationCompat.BigTextStyle().bigText("File saved to:\n$subtext"))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify(id, notification)
    }

    fun showFailureNotification(id: Int, title: String, error: String) {
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_anydl_logo)
            .setContentTitle(context.getString(R.string.download_failed_title))
            .setContentText("$title: $error")
            .setAutoCancel(true)
            .build()

        notificationManager.notify(id, notification)
    }
}

