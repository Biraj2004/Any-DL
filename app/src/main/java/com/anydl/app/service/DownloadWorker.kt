package com.anydl.app.service

import android.content.Context
import android.content.pm.ServiceInfo
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.anydl.app.core.database.AnyDlDatabase
import com.anydl.app.core.model.MediaType
import com.anydl.app.core.network.NetworkClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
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

        return ForegroundInfo(progressNotifId, initialNotification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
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

        try {
            setForeground(getForegroundInfo())
            val request = Request.Builder()
                .url(mediaUrl)
                .header("User-Agent", NetworkClient.USER_AGENT_DESKTOP)
                .build()

            val workContext = currentCoroutineContext()
            val saveResult = NetworkClient.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val message = "Media server returned HTTP ${response.code}."
                    database.downloadDao().markFailed(downloadId, message)
                    notificationHelper.showFailureNotification(alertNotifId, title, message)
                    return@withContext Result.failure()
                }
                val body = response.body ?: throw IOException("Empty response body")
                val contentType = body.contentType()
                if (contentType?.type == "text" || contentType?.subtype?.endsWith("json") == true) {
                    throw IOException("Media server returned a document.")
                }
                val totalBytes = body.contentLength()
                var lastReportedPercent = 0
                MediaStoreSaver.saveMediaStream(
                    context = applicationContext,
                    inputStream = body.byteStream(),
                    filename = filename,
                    mediaType = mediaType
                ) { written ->
                    workContext.ensureActive()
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
            }

            database.downloadDao().markCompleted(
                id = downloadId,
                filePath = saveResult.displayPath,
                uri = saveResult.uri.toString()
            )

            // Show persistent finished notification with separate alert ID so WorkManager does not clear it
            notificationHelper.showCompletionNotification(
                id = alertNotifId,
                title = title,
                uriString = saveResult.uri.toString(),
                mediaType = mediaType
            )

            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            val message = "Download interrupted or could not be saved."
            database.downloadDao().markFailed(downloadId, message)
            notificationHelper.showFailureNotification(alertNotifId, title, message)
            Result.failure()
        } finally {
            notificationHelper.cancel(progressNotifId)
        }
    }
}
