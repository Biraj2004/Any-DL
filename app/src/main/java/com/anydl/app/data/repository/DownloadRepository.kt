package com.anydl.app.data.repository

import android.content.Context
import android.net.Uri
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import com.anydl.app.core.database.AnyDlDatabase
import com.anydl.app.core.database.entity.DownloadEntity
import com.anydl.app.core.model.DownloadStatus
import com.anydl.app.core.model.MediaItem
import com.anydl.app.core.model.MediaType
import com.anydl.app.core.model.Platform
import com.anydl.app.core.model.PostMetadata
import com.anydl.app.service.DownloadNotificationHelper
import com.anydl.app.service.DownloadWorker
import kotlinx.coroutines.flow.Flow
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.File
import java.util.UUID

sealed class EnqueueResult {
    data class Enqueued(val count: Int) : EnqueueResult()
    data class AlreadyDownloaded(val existingUri: String) : EnqueueResult()
}

class DownloadRepository(private val context: Context) {

    private val database = AnyDlDatabase.getInstance(context)
    private val downloadDao = database.downloadDao()
    private val workManager = WorkManager.getInstance(context)
    private val notificationHelper = DownloadNotificationHelper(context)

    fun getAllDownloads(): Flow<List<DownloadEntity>> = downloadDao.getAllDownloads()

    fun getDownloadsByPlatform(platform: Platform): Flow<List<DownloadEntity>> {
        return if (platform == Platform.ALL) {
            downloadDao.getAllDownloads()
        } else {
            downloadDao.getDownloadsByPlatform(platform)
        }
    }

    /**
     * Checks if a media item is already downloaded and verified on disk.
     */
    suspend fun checkAlreadyDownloaded(mediaUrl: String): DownloadEntity? {
        val existing = downloadDao.findCompletedByMediaUrl(mediaUrl) ?: return null
        if (!existing.localUri.isNullOrBlank()) {
            try {
                val uri = Uri.parse(existing.localUri)
                context.contentResolver.openInputStream(uri)?.use {
                    return existing
                }
            } catch (_: Exception) {}
        }
        if (!existing.localFilePath.isNullOrBlank()) {
            val file = File(existing.localFilePath)
            if (file.exists()) return existing
        }
        return null
    }

    private fun formatDisplayTitle(post: PostMetadata, mediaItem: MediaItem): String {
        val typeLabel = when (mediaItem.type) {
            MediaType.VIDEO -> "Video"
            MediaType.AUDIO -> "Audio"
            MediaType.IMAGE, MediaType.CAROUSEL -> "Photo"
        }
        val cleanHandle = post.authorHandle.removePrefix("@").trim()
        val cleanName = post.authorName.trim()
        val author = when {
            cleanHandle.isNotBlank() -> cleanHandle
            cleanName.isNotBlank() -> cleanName
            else -> null
        }
        return if (author != null) {
            "$typeLabel by $author"
        } else {
            "$typeLabel from ${post.platform.displayName}"
        }
    }

    /**
     * Enqueues downloads with duplication protection. If all items already exist,
     * triggers 'Already downloaded' notifications and avoids duplicate writes.
     */
    suspend fun enqueueDownload(post: PostMetadata, selectedItems: List<MediaItem>): EnqueueResult {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        var enqueuedCount = 0
        var lastAlreadyDownloadedUri: String? = null

        selectedItems.forEachIndexed { index, mediaItem ->
            val title = formatDisplayTitle(post, mediaItem)

            // Check duplication first
            val existing = checkAlreadyDownloaded(mediaItem.downloadUrl)
            if (existing != null && !existing.localUri.isNullOrBlank()) {
                val notifId = (mediaItem.downloadUrl + "_alert").hashCode()
                notificationHelper.showAlreadyDownloadedNotification(
                    id = notifId,
                    title = title,
                    uriString = existing.localUri ?: "",
                    mediaType = mediaItem.type
                )
                lastAlreadyDownloadedUri = existing.localUri
                return@forEachIndexed
            }

            val downloadId = UUID.randomUUID().toString()
            val ext = when (mediaItem.type) {
                MediaType.VIDEO -> "mp4"
                MediaType.AUDIO -> if (mediaItem.filename?.endsWith(".mp3", true) == true) "mp3" else "m4a"
                MediaType.IMAGE, MediaType.CAROUSEL -> {
                    val url = mediaItem.downloadUrl.toHttpUrlOrNull()
                    val extensions = listOf(
                        url?.queryParameter("format"),
                        url?.pathSegments?.lastOrNull()?.substringAfterLast('.', ""),
                        mediaItem.filename?.substringAfterLast('.', "")
                    )
                    extensions.firstNotNullOfOrNull { extension ->
                        extension?.lowercase()?.takeIf { it in setOf("jpg", "jpeg", "png", "gif", "webp", "avif") }
                    } ?: "jpg"
                }
            }
            val safeHandle = post.authorHandle.replace(Regex("[^A-Za-z0-9_-]"), "_").take(48)
                .ifBlank { "media" }
            val filename = "AnyDL_${post.platform.name.lowercase()}_${safeHandle}_${System.currentTimeMillis()}_$index.$ext"

            val downloadEntity = DownloadEntity(
                id = downloadId,
                platform = post.platform,
                originalUrl = post.originalUrl,
                authorName = post.authorName,
                authorHandle = post.authorHandle,
                authorAvatarUrl = post.authorAvatarUrl,
                caption = post.caption,
                mediaUrl = mediaItem.downloadUrl,
                previewUrl = mediaItem.previewUrl ?: post.authorAvatarUrl,
                mediaType = mediaItem.type,
                status = DownloadStatus.DOWNLOADING
            )
            downloadDao.insertDownload(downloadEntity)

            val inputData = Data.Builder()
                .putString(DownloadWorker.KEY_DOWNLOAD_ID, downloadId)
                .putString(DownloadWorker.KEY_MEDIA_URL, mediaItem.downloadUrl)
                .putString(DownloadWorker.KEY_FILENAME, filename)
                .putString(DownloadWorker.KEY_MEDIA_TYPE, mediaItem.type.name)
                .putString(DownloadWorker.KEY_TITLE, title)
                .build()

            val workRequest = OneTimeWorkRequestBuilder<DownloadWorker>()
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .setConstraints(constraints)
                .setInputData(inputData)
                .addTag("anydl_download")
                .build()

            workManager.enqueue(workRequest)
            enqueuedCount++
        }

        return if (enqueuedCount == 0 && lastAlreadyDownloadedUri != null) {
            EnqueueResult.AlreadyDownloaded(lastAlreadyDownloadedUri!!)
        } else {
            EnqueueResult.Enqueued(enqueuedCount)
        }
    }

    suspend fun deleteDownload(id: String) {
        downloadDao.deleteDownloadById(id)
    }
}
