package com.anydl.app.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.anydl.app.core.model.Platform

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey
    val url: String,
    val platform: Platform,
    val previewThumbnail: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

