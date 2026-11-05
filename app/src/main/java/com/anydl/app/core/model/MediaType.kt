package com.anydl.app.core.model

enum class MediaType {
    VIDEO,
    IMAGE,
    CAROUSEL,
    AUDIO
}

enum class DownloadStatus {
    PENDING,
    DOWNLOADING,
    COMPLETED,
    FAILED,
    CANCELLED
}

