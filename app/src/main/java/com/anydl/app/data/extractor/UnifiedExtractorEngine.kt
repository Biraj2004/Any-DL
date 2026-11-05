package com.anydl.app.data.extractor

import com.anydl.app.core.model.Platform
import com.anydl.app.core.model.PostMetadata

class UnifiedExtractorEngine {
    private val instagramExtractor = InstagramExtractor()
    private val twitterXExtractor = TwitterXExtractor()
    private val facebookExtractor = FacebookExtractor()
    private val threadsExtractor = ThreadsExtractor()

    suspend fun extract(rawUrl: String): Result<PostMetadata> {
        val platform = PlatformClassifier.classify(rawUrl)

        return when (platform) {
            Platform.INSTAGRAM -> instagramExtractor.extract(rawUrl)
            Platform.TWITTER_X -> twitterXExtractor.extract(rawUrl)
            Platform.FACEBOOK -> facebookExtractor.extract(rawUrl)
            Platform.THREADS -> threadsExtractor.extract(rawUrl)
            Platform.UNKNOWN, Platform.ALL -> {
                Result.failure(IllegalArgumentException("Unsupported platform link. Please provide a link from Instagram, X (Twitter), Facebook, or Threads."))
            }
        }
    }
}
