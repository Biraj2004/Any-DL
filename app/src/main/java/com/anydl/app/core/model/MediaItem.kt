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

fun PostMetadata.audioTrack(): MediaItem? {
    mediaItems.firstOrNull { it.type == MediaType.AUDIO }?.let { return it }
    val video = mediaItems.firstOrNull {
        it.type == MediaType.VIDEO && !it.audioUrl.isNullOrBlank() && it.audioUrl != it.downloadUrl
    }
        ?: return null
    val audioUrl = video.audioUrl ?: return null
    val baseName = video.filename?.substringBeforeLast('.') ?: "AnyDL_${id}_audio"
    return video.copy(
        downloadUrl = audioUrl,
        type = MediaType.AUDIO,
        qualityLabel = "Audio Track",
        filename = "$baseName.m4a"
    )
}

