package com.anydl.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import com.anydl.app.R
import com.anydl.app.core.model.MediaType

class DownloadNotificationHelper(private val context: Context) {

    private val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    companion object {
        const val CHANNEL_ID = "anydl_download_channel"
        const val GROUP_KEY_DOWNLOADS = "com.anydl.app.DOWNLOADS"
        const val SUMMARY_NOTIFICATION_ID = 99999
    }

    init {
        createChannel()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notification_channel_desc)
                setShowBadge(true)
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    /**
     * Builds ongoing realtime progress notification.
     */
    fun buildProgressNotification(
        title: String,
        progress: Int,
        totalBytes: Long = 0,
        downloadedBytes: Long = 0,
        isIndeterminate: Boolean = false
    ): NotificationCompat.Builder {
        val contentText = if (isIndeterminate) {
            "Connecting to media stream…"
        } else if (totalBytes > 0) {
            "$progress% (${formatBytes(downloadedBytes)} of ${formatBytes(totalBytes)})"
        } else {
            "$progress%"
        }

        updateSummaryNotification()

        val displayTitle = if (title.startsWith("Downloading:")) title else "Downloading: $title"

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_anydl_logo)
            .setContentTitle(displayTitle)
            .setContentText(contentText)
            .setProgress(100, progress, isIndeterminate)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setGroup(GROUP_KEY_DOWNLOADS)
    }

    /**
     * Shows persistent completion notification that opens the device default Gallery or Media Player when tapped.
     * Does NOT auto-dismiss until user interacts with it. Matches reference: "{Type} by {author} / Download finished. Tap to open."
     */
    fun showCompletionNotification(
        id: Int,
        title: String,
        uriString: String,
        mediaType: MediaType
    ) {
        val pendingIntent = createViewPendingIntent(id, uriString, mediaType)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_anydl_logo)
            .setContentTitle(title)
            .setContentText("Download finished. Tap to open.")
            .setStyle(NotificationCompat.BigTextStyle().bigText("Download finished. Tap to open in Gallery."))
            .setOngoing(false)
            .setAutoCancel(false)
            .setContentIntent(pendingIntent)
            .setGroup(GROUP_KEY_DOWNLOADS)
            .build()

        notificationManager.notify(id, notification)
        updateSummaryNotification()
    }

    /**
     * Shows notification when a requested media file was already downloaded previously.
     * Tapping opens the existing file in the user's default Gallery.
     */
    fun showAlreadyDownloadedNotification(
        id: Int,
        title: String,
        uriString: String,
        mediaType: MediaType
    ) {
        val pendingIntent = createViewPendingIntent(id, uriString, mediaType)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_anydl_logo)
            .setContentTitle(title)
            .setContentText("Already downloaded. Tap to open.")
            .setStyle(NotificationCompat.BigTextStyle().bigText("This media is already downloaded.\nTap to open in Gallery."))
            .setOngoing(false)
            .setAutoCancel(false)
            .setContentIntent(pendingIntent)
            .setGroup(GROUP_KEY_DOWNLOADS)
            .build()

        notificationManager.notify(id, notification)
        updateSummaryNotification()
    }

    /**
     * Shows failure notification.
     */
    fun showFailureNotification(id: Int, title: String, error: String) {
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_anydl_logo)
            .setContentTitle(title)
            .setContentText("Download failed: $error")
            .setOngoing(false)
            .setAutoCancel(false)
            .setGroup(GROUP_KEY_DOWNLOADS)
            .build()

        notificationManager.notify(id, notification)
        updateSummaryNotification()
    }

    /**
     * Summary notification for native stacking in notification tray.
     */
    private fun updateSummaryNotification() {
        val summaryNotification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_anydl_logo)
            .setContentTitle("Any DL Downloads")
            .setContentText("Active & completed downloads")
            .setStyle(NotificationCompat.InboxStyle().setSummaryText("Downloads"))
            .setGroup(GROUP_KEY_DOWNLOADS)
            .setGroupSummary(true)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(SUMMARY_NOTIFICATION_ID, summaryNotification)
    }

    private fun createViewPendingIntent(requestCode: Int, uriString: String, mediaType: MediaType): PendingIntent? {
        if (uriString.isBlank()) return null
        return try {
            val uri = Uri.parse(uriString)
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
        } catch (_: Exception) {
            null
        }
    }

    private fun formatBytes(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format("%.2f GB", gb)
            mb >= 1.0 -> String.format("%.1f MB", mb)
            kb >= 1.0 -> String.format("%.0f KB", kb)
            else -> "$bytes B"
        }
    }
}
