package com.anydl.app.core.model

import kotlinx.serialization.Serializable

@Serializable
data class MediaItem(
    val id: String,
    val downloadUrl: String,
    val previewUrl: String? = null,
    val type: MediaType = MediaType.VIDEO,
    val width: Int = 1080,
    val height: Int = 1920,
    val qualityLabel: String? = "HD",
    val audioUrl: String? = null,
    val filename: String? = null
)

@Serializable
data class PostMetadata(
    val id: String,
    val platform: Platform,
    val originalUrl: String,
    val authorName: String,
    val authorHandle: String,
    val authorAvatarUrl: String? = null,
    val caption: String = "",
    val mediaItems: List<MediaItem>,
    val timestamp: Long = System.currentTimeMillis()
)

