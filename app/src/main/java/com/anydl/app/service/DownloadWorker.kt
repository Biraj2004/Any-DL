package com.anydl.app.service

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.anydl.app.core.database.AnyDlDatabase
import com.anydl.app.core.model.MediaType
import com.anydl.app.core.network.NetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.IOException

class DownloadWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    private val notificationHelper = DownloadNotificationHelper(appContext)
    private val database = AnyDlDatabase.getInstance(appContext)

    companion object {
        const val KEY_DOWNLOAD_ID = "key_download_id"
        const val KEY_MEDIA_URL = "key_media_url"
        const val KEY_FILENAME = "key_filename"
        const val KEY_MEDIA_TYPE = "key_media_type"
        const val KEY_TITLE = "key_title"
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val downloadId = inputData.getString(KEY_DOWNLOAD_ID) ?: "default"
        val title = inputData.getString(KEY_TITLE) ?: "Media"
        val progressNotifId = downloadId.hashCode()

        val initialNotification = notificationHelper.buildProgressNotification(
            title = title,
            progress = 0,
            isIndeterminate = true
        ).build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(progressNotifId, initialNotification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(progressNotifId, initialNotification)
        }
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val downloadId = inputData.getString(KEY_DOWNLOAD_ID) ?: return@withContext Result.failure()
        val mediaUrl = inputData.getString(KEY_MEDIA_URL) ?: return@withContext Result.failure()
        val filename = inputData.getString(KEY_FILENAME) ?: "AnyDL_${System.currentTimeMillis()}"
        val mediaTypeStr = inputData.getString(KEY_MEDIA_TYPE) ?: MediaType.VIDEO.name
        val title = inputData.getString(KEY_TITLE) ?: "Media"

        val mediaType = try {
            MediaType.valueOf(mediaTypeStr)
        } catch (e: Exception) {
            MediaType.VIDEO
        }

        val progressNotifId = downloadId.hashCode()
        val alertNotifId = (downloadId + "_alert").hashCode()

        // Set Foreground Service with initial connecting notification
        val initialNotification = notificationHelper.buildProgressNotification(
            title = title,
            progress = 0,
            isIndeterminate = true
        ).build()

        val foregroundInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(progressNotifId, initialNotification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(progressNotifId, initialNotification)
        }
        setForeground(foregroundInfo)

        try {
            val request = Request.Builder()
                .url(mediaUrl)
                .header("User-Agent", NetworkClient.USER_AGENT_DESKTOP)
                .build()

            val response = NetworkClient.client.newCall(request).execute()
            if (!response.isSuccessful) {
                database.downloadDao().markFailed(downloadId, "HTTP ${response.code}")
                notificationHelper.cancel(progressNotifId)
                notificationHelper.showFailureNotification(alertNotifId, title, "HTTP ${response.code}")
                return@withContext Result.failure()
            }

            val responseBody = response.body ?: throw IOException("Empty response body")
            val totalBytes = responseBody.contentLength()
            val inputStream = responseBody.byteStream()

            var lastReportedPercent = 0
            val saveResult = MediaStoreSaver.saveMediaStream(
                context = applicationContext,
                inputStream = inputStream,
                filename = filename,
                mediaType = mediaType,
                onProgress = { written ->
                    if (totalBytes > 0) {
                        val progressPercent = ((written * 100) / totalBytes).toInt().coerceIn(0, 100)
                        if (progressPercent > lastReportedPercent) {
                            lastReportedPercent = progressPercent
                            // Update Notification smoothly in tray
                            val updatedNotif = notificationHelper.buildProgressNotification(
                                title = title,
                                progress = progressPercent,
                                totalBytes = totalBytes,
                                downloadedBytes = written
                            ).build()

                            notificationHelper.notify(progressNotifId, updatedNotif)
                        }
                    }
                }
            )

            database.downloadDao().markCompleted(
                id = downloadId,
                filePath = saveResult.displayPath,
                uri = saveResult.uri.toString()
            )

            // Cancel the ongoing progress notification
            notificationHelper.cancel(progressNotifId)

            // Show persistent finished notification with separate alert ID so WorkManager does not clear it
            notificationHelper.showCompletionNotification(
                id = alertNotifId,
                title = title,
                uriString = saveResult.uri.toString(),
                mediaType = mediaType
            )

            Result.success()
        } catch (e: Exception) {
            database.downloadDao().markFailed(downloadId, e.message ?: "Download failed")
            notificationHelper.cancel(progressNotifId)
            notificationHelper.showFailureNotification(alertNotifId, title, e.message ?: "Failed")
            Result.failure()
        }
    }
}
