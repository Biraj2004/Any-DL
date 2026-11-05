package com.anydl.app.data.extractor

import com.anydl.app.core.model.Platform
import com.anydl.app.core.model.PostMetadata

interface MediaExtractor {
    val supportedPlatform: Platform
    suspend fun extract(url: String, cookieHeader: String? = null): Result<PostMetadata>
}

