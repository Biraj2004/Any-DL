package com.anydl.app.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.anydl.app.core.model.DownloadStatus
import com.anydl.app.core.model.MediaType
import com.anydl.app.core.model.Platform

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey
    val id: String,
    val platform: Platform,
    val originalUrl: String,
    val authorName: String,
    val authorHandle: String,
    val authorAvatarUrl: String?,
    val caption: String,
    val mediaUrl: String,
    val previewUrl: String?,
    val localFilePath: String? = null,
    val localUri: String? = null,
    val mediaType: MediaType,
    val totalBytes: Long = 0L,
    val downloadedBytes: Long = 0L,
    val progress: Int = 0,
    val status: DownloadStatus = DownloadStatus.PENDING,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

