package com.anydl.app.data.extractor

import com.anydl.app.core.model.Platform
import com.anydl.app.core.model.PostMetadata
import com.anydl.app.core.network.NetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

class UnifiedExtractorEngine {
    private val instagramExtractor = InstagramExtractor()
    private val twitterXExtractor = TwitterXExtractor()
    private val facebookExtractor = FacebookExtractor()
    private val threadsExtractor = ThreadsExtractor()
    private val redditExtractor = RedditExtractor()

    suspend fun extract(rawUrl: String): Result<PostMetadata> = withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim()
        val canonicalUrl = resolveRedirectIfNeeded(trimmed)
        val platform = PlatformClassifier.classify(canonicalUrl)

        return@withContext when (platform) {
            Platform.INSTAGRAM -> instagramExtractor.extract(canonicalUrl)
            Platform.TWITTER_X -> twitterXExtractor.extract(canonicalUrl)
            Platform.FACEBOOK -> facebookExtractor.extract(canonicalUrl)
            Platform.THREADS -> threadsExtractor.extract(canonicalUrl)
            Platform.REDDIT -> redditExtractor.extract(canonicalUrl)
            Platform.UNKNOWN, Platform.ALL -> {
                Result.failure(IllegalArgumentException("Unsupported platform link. Please provide a public link from Instagram, X (Twitter), Facebook, Threads, or Reddit."))
            }
        }
    }

    private fun resolveRedirectIfNeeded(url: String): String {
        val isShortLink = url.contains("t.co/") ||
                url.contains("fb.watch/") ||
                url.contains("/share/") ||
                url.contains("redd.it/") ||
                url.contains("/s/") ||
                url.contains("bit.ly/") ||
                url.contains("tinyurl.com/")

        if (!isShortLink) return url

        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)")
                .build()
            NetworkClient.client.newCall(req).execute().use { response ->
                val resolved = response.request.url.toString()
                if (resolved.isNotBlank()) resolved else url
            }
        } catch (_: Exception) {
            url
        }
    }
}
