package com.anydl.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import com.anydl.app.MainActivity
import com.anydl.app.R
import com.anydl.app.core.model.MediaType
import java.io.File

class DownloadNotificationHelper(private val context: Context) {

    private val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    companion object {
        const val CHANNEL_PROGRESS_ID = "anydl_download_progress"
        const val CHANNEL_COMPLETE_ID = "anydl_download_complete"
        const val GROUP_KEY_DOWNLOADS = "com.anydl.app.DOWNLOADS"
    }

    init {
        createChannels()
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // Channel 1: Progress (Low importance, totally silent, no vibration)
            val progressChannel = NotificationChannel(
                CHANNEL_PROGRESS_ID,
                "Download Progress",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Realtime status bar progress for active media downloads"
                setShowBadge(false)
                enableVibration(false)
                vibrationPattern = null
                setSound(null, null)
            }

            // Channel 2: Completed / Alerts (Default importance, no vibration)
            val completeChannel = NotificationChannel(
                CHANNEL_COMPLETE_ID,
                "Download Alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifications for finished downloads with one-tap gallery opening"
                setShowBadge(true)
                enableVibration(false)
                vibrationPattern = null
                setSound(null, null)
            }

            notificationManager.createNotificationChannel(progressChannel)
            notificationManager.createNotificationChannel(completeChannel)
        }
    }

    fun notify(id: Int, notification: Notification) {
        try {
            notificationManager.notify(id, notification)
        } catch (_: Exception) {}
    }

    fun cancel(id: Int) {
        try {
            notificationManager.cancel(id)
        } catch (_: Exception) {}
    }

    /**
     * Builds ongoing realtime progress notification for a specific media item.
     * Non-swipeable while transferring (setOngoing = true).
     * Strictly zero vibration or sound while progress ticks.
     */
    fun buildProgressNotification(
        title: String,
        progress: Int,
        totalBytes: Long = 0,
        downloadedBytes: Long = 0,
        isIndeterminate: Boolean = false
    ): NotificationCompat.Builder {
        val contentText = if (isIndeterminate) {
            "Any DL is downloading..."
        } else if (totalBytes > 0) {
            "$progress% (${formatBytes(downloadedBytes)} / ${formatBytes(totalBytes)})"
        } else {
            "$progress%"
        }

        val largeIcon = try {
            BitmapFactory.decodeResource(context.resources, R.mipmap.ic_launcher)
        } catch (_: Exception) {
            null
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_PROGRESS_ID)
            .setSmallIcon(R.drawable.ic_notification_stat)
            .setLargeIcon(largeIcon)
            .setSubText("Any DL")
            .setContentTitle(title)
            .setContentText(contentText)
            .setProgress(100, progress, isIndeterminate)
            .setOngoing(true)
            .setAutoCancel(false)
            .setGroup(GROUP_KEY_DOWNLOADS)
            .setContentIntent(openAppPendingIntent)
            .setOnlyAlertOnce(true)
            .setVibrate(null)
            .setSound(null)
    }

    /**
     * Shows media-specific completion notification.
     * Uses a distinct notification ID separate from the foreground worker ID so WorkManager doesn't clear it.
     * Persists in tray until user taps or swipes (setOngoing = false, setAutoCancel = true).
     * Single tap directly opens the file in device default Gallery or Media Player.
     */
    fun showCompletionNotification(
        id: Int,
        title: String,
        uriString: String,
        mediaType: MediaType
    ) {
        val pendingIntent = createViewPendingIntent(id, uriString, mediaType)

        val largeIcon = try {
            BitmapFactory.decodeResource(context.resources, R.mipmap.ic_launcher)
        } catch (_: Exception) {
            null
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_COMPLETE_ID)
            .setSmallIcon(R.drawable.ic_notification_stat)
            .setLargeIcon(largeIcon)
            .setSubText("Any DL")
            .setContentTitle(title)
            .setContentText("Download finished. Tap to open.")
            .setStyle(NotificationCompat.BigTextStyle().bigText("Download finished. Tap to open."))
            .setOngoing(false)
            .setAutoCancel(true)
            .setGroup(GROUP_KEY_DOWNLOADS)
            .setContentIntent(pendingIntent)
            .setOnlyAlertOnce(true)
            .setVibrate(null)
            .setSound(null)
            .build()

        notificationManager.notify(id, notification)
    }

    /**
     * Shows notification when a requested media item is already downloaded.
     * Swipe-dismissible (setOngoing = false, setAutoCancel = true).
     * Single tap opens the existing file in device default Gallery.
     */
    fun showAlreadyDownloadedNotification(
        id: Int,
        title: String,
        uriString: String,
        mediaType: MediaType
    ) {
        val pendingIntent = createViewPendingIntent(id, uriString, mediaType)

        val largeIcon = try {
            BitmapFactory.decodeResource(context.resources, R.mipmap.ic_launcher)
        } catch (_: Exception) {
            null
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_COMPLETE_ID)
            .setSmallIcon(R.drawable.ic_notification_stat)
            .setLargeIcon(largeIcon)
            .setSubText("Any DL")
            .setContentTitle(title)
            .setContentText("Already downloaded. Tap to open.")
            .setStyle(NotificationCompat.BigTextStyle().bigText("This media is already downloaded.\nTap to open in Gallery."))
            .setOngoing(false)
            .setAutoCancel(true)
            .setGroup(GROUP_KEY_DOWNLOADS)
            .setContentIntent(pendingIntent)
            .setOnlyAlertOnce(true)
            .setVibrate(null)
            .setSound(null)
            .build()

        notificationManager.notify(id, notification)
    }

    /**
     * Shows failure notification for a specific media transfer.
     * Swipe-dismissible (setOngoing = false, setAutoCancel = true).
     */
    fun showFailureNotification(id: Int, title: String, error: String) {
        val largeIcon = try {
            BitmapFactory.decodeResource(context.resources, R.mipmap.ic_launcher)
        } catch (_: Exception) {
            null
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_COMPLETE_ID)
            .setSmallIcon(R.drawable.ic_notification_stat)
            .setLargeIcon(largeIcon)
            .setSubText("Any DL")
            .setContentTitle(title)
            .setContentText("Download failed: $error")
            .setOngoing(false)
            .setAutoCancel(true)
            .setGroup(GROUP_KEY_DOWNLOADS)
            .setOnlyAlertOnce(true)
            .setVibrate(null)
            .setSound(null)
            .build()

        notificationManager.notify(id, notification)
    }

    private fun createViewPendingIntent(requestCode: Int, uriString: String, mediaType: MediaType): PendingIntent? {
        if (uriString.isBlank()) return null
        return try {
            val uri = if (uriString.startsWith("content://")) {
                Uri.parse(uriString)
            } else {
                val cleanPath = uriString.removePrefix("file://")
                val file = File(cleanPath)
                if (file.exists()) {
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                } else {
                    Uri.parse(uriString)
                }
            }

            val mimeType = when (mediaType) {
                MediaType.VIDEO -> "video/*"
                MediaType.IMAGE, MediaType.CAROUSEL -> "image/*"
                MediaType.AUDIO -> "audio/*"
            }
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            PendingIntent.getActivity(
                context,
                requestCode,
                viewIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun formatBytes(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB")
        var size = bytes.toDouble()
        var unitIdx = 0
        while (size >= 1024 && unitIdx < units.size - 1) {
            size /= 1024.0
            unitIdx++
        }
        return "%.1f %s".format(size, units[unitIdx])
    }
}
