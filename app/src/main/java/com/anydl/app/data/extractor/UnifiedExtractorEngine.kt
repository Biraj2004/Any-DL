package com.anydl.app.data.extractor

import com.anydl.app.core.model.Platform
import com.anydl.app.core.model.PostMetadata
import com.anydl.app.core.network.NetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

class UnifiedExtractorEngine {
    private val instagramExtractor = InstagramExtractor()
    private val twitterXExtractor = TwitterXExtractor()
    private val facebookExtractor = FacebookExtractor()
    private val threadsExtractor = ThreadsExtractor()
    private val redditExtractor = RedditExtractor()
    private val redirectClient by lazy {
        NetworkClient.client.newBuilder().followRedirects(false).build()
    }

    suspend fun extract(rawUrl: String): Result<PostMetadata> = withContext(Dispatchers.IO) {
        val input = rawUrl.toHttpUrlOrNull() ?: return@withContext invalidLink()
        if (!isSupported(input)) return@withContext invalidLink()
        val canonicalUrl = resolveRedirectIfNeeded(input)?.toString() ?: return@withContext invalidLink()
        val platform = PlatformClassifier.classify(canonicalUrl)

        return@withContext when (platform) {
            Platform.INSTAGRAM -> instagramExtractor.extract(canonicalUrl)
            Platform.TWITTER_X -> twitterXExtractor.extract(canonicalUrl)
            Platform.FACEBOOK -> facebookExtractor.extract(canonicalUrl)
            Platform.THREADS -> threadsExtractor.extract(canonicalUrl)
            Platform.REDDIT -> redditExtractor.extract(canonicalUrl)
            Platform.UNKNOWN, Platform.ALL -> invalidLink()
        }
    }

    private fun invalidLink(): Result<PostMetadata> = Result.failure(
        IllegalArgumentException("Unsupported platform link. Please provide a public link from Instagram, X (Twitter), Facebook, Threads, or Reddit.")
    )

    private fun isSupported(url: HttpUrl): Boolean =
        url.username.isEmpty() && url.password.isEmpty() &&
            (PlatformClassifier.classify(url.toString()) != Platform.UNKNOWN || url.host in shortenerHosts)

    private fun resolveRedirectIfNeeded(url: HttpUrl): HttpUrl? {
        val isShortLink = url.host in shortenerHosts || url.host in setOf("t.co", "fb.watch", "redd.it", "v.redd.it") ||
            url.encodedPath.contains("/share/") || url.encodedPath.contains("/s/")
        if (!isShortLink) return url
        return try {
            var current = url
            repeat(5) {
                val request = Request.Builder()
                    .url(current)
                    .header("User-Agent", "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)")
                    .build()
                val next = redirectClient.newCall(request).execute().use { response ->
                    if (!response.isRedirect) return current
                    response.header("Location")?.let(current::resolve)
                }
                if (next == null || !isSupported(next) || (current.isHttps && !next.isHttps)) return null
                current = next
            }
            null
        } catch (_: Exception) {
            url
        }
    }

    private companion object {
        val shortenerHosts = setOf("bit.ly", "tinyurl.com")
    }
}
