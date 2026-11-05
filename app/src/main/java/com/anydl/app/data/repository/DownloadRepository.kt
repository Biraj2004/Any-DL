package com.anydl.app.data.repository

import android.content.Context
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.anydl.app.core.database.AnyDlDatabase
import com.anydl.app.core.database.entity.DownloadEntity
import com.anydl.app.core.database.entity.SearchHistoryEntity
import com.anydl.app.core.model.DownloadStatus
import com.anydl.app.core.model.MediaItem
import com.anydl.app.core.model.MediaType
import com.anydl.app.core.model.Platform
import com.anydl.app.core.model.PostMetadata
import com.anydl.app.service.DownloadWorker
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class DownloadRepository(private val context: Context) {

    private val database = AnyDlDatabase.getInstance(context)
    private val downloadDao = database.downloadDao()
    private val historyDao = database.searchHistoryDao()
    private val workManager = WorkManager.getInstance(context)

    fun getAllDownloads(): Flow<List<DownloadEntity>> = downloadDao.getAllDownloads()

    fun getDownloadsByPlatform(platform: Platform): Flow<List<DownloadEntity>> {
        return if (platform == Platform.ALL) {
            downloadDao.getAllDownloads()
        } else {
            downloadDao.getDownloadsByPlatform(platform)
        }
    }

    suspend fun recordHistory(url: String, platform: Platform, previewUrl: String? = null) {
        historyDao.insertHistory(
            SearchHistoryEntity(
                url = url,
                platform = platform,
                previewThumbnail = previewUrl
            )
        )
    }

    suspend fun enqueueDownload(post: PostMetadata, selectedItems: List<MediaItem>) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        selectedItems.forEachIndexed { index, mediaItem ->
            val downloadId = UUID.randomUUID().toString()
            val ext = when (mediaItem.type) {
                MediaType.VIDEO -> "mp4"
                MediaType.AUDIO -> "m4a"
                MediaType.IMAGE, MediaType.CAROUSEL -> "jpg"
            }
            val filename = "AnyDL_${post.platform.name.lowercase()}_${post.authorHandle}_${System.currentTimeMillis()}_$index.$ext"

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
                .putString(DownloadWorker.KEY_TITLE, "${post.platform.displayName} - ${post.authorHandle}")
                .build()

            val workRequest = OneTimeWorkRequestBuilder<DownloadWorker>()
                .setConstraints(constraints)
                .setInputData(inputData)
                .addTag("anydl_download")
                .build()

            workManager.enqueue(workRequest)
        }
    }

    suspend fun deleteDownload(id: String) {
        downloadDao.deleteDownloadById(id)
    }
}

