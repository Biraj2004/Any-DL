package com.anydl.app.data.extractor

import com.anydl.app.core.model.MediaItem
import com.anydl.app.core.model.MediaType
import com.anydl.app.core.model.Platform
import com.anydl.app.core.model.PostMetadata
import com.anydl.app.core.network.NetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

class FacebookExtractor : MediaExtractor {

    override val supportedPlatform: Platform = Platform.FACEBOOK

    override suspend fun extract(url: String, cookieHeader: String?): Result<PostMetadata> = withContext(Dispatchers.IO) {
        val canonicalUrl = resolveCanonicalUrl(url)

        val requestBuilder = Request.Builder()
            .url(canonicalUrl)
            .header("User-Agent", "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)")
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/webp,*/*;q=0.8")
            .header("Accept-Language", "en-US,en;q=0.9")

        if (!cookieHeader.isNullOrBlank()) {
            requestBuilder.header("Cookie", cookieHeader)
        }

        try {
            NetworkClient.client.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) return@withContext Result.failure(Exception("HTTP ${response.code}"))
                val html = response.body?.string() ?: return@withContext Result.failure(Exception("Empty HTML body"))

                // Search for HD and SD streaming URLs
                val hdRegex = Regex(""""(?:playable_url_quality_hd|browser_native_hd_url)":\s*"([^"]+)"""")
                val sdRegex = Regex(""""(?:playable_url|browser_native_sd_url)":\s*"([^"]+)"""")
                val thumbRegex = Regex(""""preferred_thumbnail":\{"image":\{"uri":\s*"([^"]+)"""")
                val ogVideoRegex = Regex("""<meta\s+property="og:video"\s+content="([^"]+)"""")
                val ogImageRegex = Regex("""<meta\s+property="og:image"\s+content="([^"]+)"""")
                val ogTitleRegex = Regex("""<meta\s+property="og:title"\s+content="([^"]+)"""")

                val hdUrl = hdRegex.find(html)?.groupValues?.get(1)?.let { unescape(it) }
                val sdUrl = sdRegex.find(html)?.groupValues?.get(1)?.let { unescape(it) }
                val ogVideo = ogVideoRegex.find(html)?.groupValues?.get(1)?.let { unescape(it) }
                val thumbUrl = (thumbRegex.find(html)?.groupValues?.get(1) ?: ogImageRegex.find(html)?.groupValues?.get(1))?.let { unescape(it) }
                val title = ogTitleRegex.find(html)?.groupValues?.get(1)?.let { unescape(it) } ?: "Facebook Video"

                val finalVideoUrl = hdUrl ?: sdUrl ?: ogVideo
                if (finalVideoUrl != null) {
                    val isHd = hdUrl != null
                    val mediaList = listOf(
                        MediaItem(
                            id = "fb_${System.currentTimeMillis()}",
                            downloadUrl = finalVideoUrl,
                            previewUrl = thumbUrl,
                            type = MediaType.VIDEO,
                            qualityLabel = if (isHd) "HD Video" else "SD Video"
                        )
                    )

                    return@withContext Result.success(
                        PostMetadata(
                            id = "fb_post_${System.currentTimeMillis()}",
                            platform = Platform.FACEBOOK,
                            originalUrl = canonicalUrl,
                            authorName = title.substringBefore("|").trim(),
                            authorHandle = "facebook",
                            authorAvatarUrl = thumbUrl,
                            caption = title,
                            mediaItems = mediaList
                        )
                    )
                }

                return@withContext Result.failure(Exception("Could not find playable video streams in Facebook post. The post may be private."))
            }
        } catch (e: Exception) {
            return@withContext Result.failure(e)
        }
    }

    private fun resolveCanonicalUrl(rawUrl: String): String {
        return try {
            val request = Request.Builder().url(rawUrl).head().build()
            NetworkClient.client.newCall(request).execute().use { it.request.url.toString() }
        } catch (e: Exception) {
            rawUrl
        }
    }

    private fun unescape(raw: String): String {
        return raw.replace("\\/", "/")
            .replace("\\u0025", "%")
            .replace("\\u0026", "&")
            .replace("\\u003D", "=")
            .replace("&amp;", "&")
    }
}

