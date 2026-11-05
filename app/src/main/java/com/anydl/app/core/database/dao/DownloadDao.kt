package com.anydl.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.anydl.app.core.database.entity.DownloadEntity
import com.anydl.app.core.model.DownloadStatus
import com.anydl.app.core.model.MediaType
import com.anydl.app.core.model.Platform
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun getAllDownloads(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE platform = :platform ORDER BY createdAt DESC")
    fun getDownloadsByPlatform(platform: Platform): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE id = :id")
    suspend fun getDownloadById(id: String): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE mediaUrl = :mediaUrl AND status = 'COMPLETED' LIMIT 1")
    suspend fun findCompletedByMediaUrl(mediaUrl: String): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE originalUrl = :originalUrl AND mediaType = :mediaType AND status = 'COMPLETED' LIMIT 1")
    suspend fun findCompletedByOriginalUrl(originalUrl: String, mediaType: MediaType): DownloadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDownload(download: DownloadEntity)

    @Update
    suspend fun updateDownload(download: DownloadEntity)

    @Query("UPDATE downloads SET progress = :progress, downloadedBytes = :downloadedBytes, status = :status WHERE id = :id")
    suspend fun updateProgress(id: String, progress: Int, downloadedBytes: Long, status: DownloadStatus)

    @Query("UPDATE downloads SET status = :status, localFilePath = :filePath, localUri = :uri, progress = 100 WHERE id = :id")
    suspend fun markCompleted(id: String, filePath: String, uri: String, status: DownloadStatus = DownloadStatus.COMPLETED)

    @Query("UPDATE downloads SET status = :status, errorMessage = :error WHERE id = :id")
    suspend fun markFailed(id: String, error: String, status: DownloadStatus = DownloadStatus.FAILED)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteDownloadById(id: String)

    @Query("DELETE FROM downloads")
    suspend fun clearAll()
}
