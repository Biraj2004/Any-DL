package com.anydl.app.data.extractor

import com.anydl.app.core.model.Platform
import com.anydl.app.core.model.PostMetadata
import com.anydl.app.core.network.CookieSessionManager

class UnifiedExtractorEngine(
    private val cookieSessionManager: CookieSessionManager
) {
    private val instagramExtractor = InstagramExtractor()
    private val twitterXExtractor = TwitterXExtractor()
    private val facebookExtractor = FacebookExtractor()
    private val threadsExtractor = ThreadsExtractor()

    suspend fun extract(rawUrl: String): Result<PostMetadata> {
        val platform = PlatformClassifier.classify(rawUrl)

        val cookieHeader = when (platform) {
            Platform.INSTAGRAM -> cookieSessionManager.getInstagramCookies()
            Platform.FACEBOOK -> cookieSessionManager.getFacebookCookies()
            else -> null
        }

        return when (platform) {
            Platform.INSTAGRAM -> instagramExtractor.extract(rawUrl, cookieHeader)
            Platform.TWITTER_X -> twitterXExtractor.extract(rawUrl, null)
            Platform.FACEBOOK -> facebookExtractor.extract(rawUrl, cookieHeader)
            Platform.THREADS -> threadsExtractor.extract(rawUrl, cookieSessionManager.getInstagramCookies())
            Platform.UNKNOWN, Platform.ALL -> {
                Result.failure(IllegalArgumentException("Unsupported platform link. Please provide a link from Instagram, X (Twitter), Facebook, or Threads."))
            }
        }
    }
}

