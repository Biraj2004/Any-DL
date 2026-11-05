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

    companion object {
        private const val CRAWLER_UA = "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)"
    }

    override suspend fun extract(url: String, cookieHeader: String?): Result<PostMetadata> = withContext(Dispatchers.IO) {
        val canonicalUrl = resolveCanonicalUrl(url)

        // Attempt 1: Facebook Crawler UA
        val crawlerResult = fetchAndParse(canonicalUrl, CRAWLER_UA, cookieHeader)
        if (crawlerResult.isSuccess) {
            return@withContext crawlerResult
        }

        // Attempt 2: Desktop User-Agent Fallback
        val desktopResult = fetchAndParse(canonicalUrl, NetworkClient.USER_AGENT_DESKTOP, cookieHeader)
        if (desktopResult.isSuccess) {
            return@withContext desktopResult
        }

        return@withContext Result.failure(Exception("Could not extract media from Facebook link. The post may be private or restricted."))
    }

    private fun fetchAndParse(url: String, userAgent: String, cookieHeader: String?): Result<PostMetadata> {
        try {
            val requestBuilder = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/webp,*/*;q=0.8")
                .header("Accept-Language", "en-US,en;q=0.9")
                .header("Sec-Fetch-Site", "none")
                .header("Sec-Fetch-Mode", "navigate")
                .header("Sec-Fetch-User", "?1")
                .header("Sec-Fetch-Dest", "document")

            if (!cookieHeader.isNullOrBlank()) {
                requestBuilder.header("Cookie", cookieHeader)
            }

            NetworkClient.client.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) return Result.failure(Exception("HTTP ${response.code}"))
                val html = response.body?.string() ?: return Result.failure(Exception("Empty HTML body"))

                // 1. Search HD progressive stream candidates
                val hdPatterns = listOf(
                    Regex(""""(?:playable_url_quality_hd|browser_native_hd_url)":\s*"([^"]+)""""),
                    Regex(""""(?:hd_src|hd_src_no_ratelimit)":\s*"([^"]+)"""")
                )
                var hdUrl: String? = null
                for (p in hdPatterns) {
                    val match = p.find(html)?.groupValues?.get(1)
                    if (!match.isNullOrBlank()) {
                        hdUrl = cleanEscapedUrl(match)
                        break
                    }
                }

                // 2. Search SD progressive stream candidates
                val sdPatterns = listOf(
                    Regex(""""(?:playable_url|browser_native_sd_url)":\s*"([^"]+)""""),
                    Regex(""""(?:sd_src|sd_src_no_ratelimit)":\s*"([^"]+)"""")
                )
                var sdUrl: String? = null
                for (p in sdPatterns) {
                    val match = p.find(html)?.groupValues?.get(1)
                    if (!match.isNullOrBlank()) {
                        sdUrl = cleanEscapedUrl(match)
                        break
                    }
                }

                // 3. OpenGraph video fallback
                val ogVideoRegex = Regex("""<meta\s+(?:property="og:video(?::secure_url)?"\s+content="([^"]+)"|content="([^"]+)"\s+property="og:video(?::secure_url)?")""")
                val ogVideoMatch = ogVideoRegex.find(html)
                val ogVideo = (ogVideoMatch?.groupValues?.getOrNull(1)?.ifBlank { null }
                    ?: ogVideoMatch?.groupValues?.getOrNull(2))?.let { cleanEscapedUrl(it) }

                // 4. Thumbnail image
                val thumbRegex = Regex(""""(?:preferred_thumbnail":\{"image":\{"uri"|video_thumbnail):\s*"([^"]+)"""")
                val ogImageRegex = Regex("""<meta\s+(?:property="og:image(?::secure_url)?"\s+content="([^"]+)"|content="([^"]+)"\s+property="og:image(?::secure_url)?")""")
                val thumbMatch = thumbRegex.find(html)?.groupValues?.get(1)
                val ogImageMatch = ogImageRegex.find(html)
                val ogImage = (thumbMatch ?: ogImageMatch?.groupValues?.getOrNull(1)?.ifBlank { null }
                    ?: ogImageMatch?.groupValues?.getOrNull(2))?.let { cleanEscapedUrl(it) }

                // 5. Title & Caption
                val ogTitleRegex = Regex("""<meta\s+(?:property="og:title"\s+content="([^"]+)"|content="([^"]+)"\s+property="og:title")""")
                val ogDescRegex = Regex("""<meta\s+(?:property="og:description"\s+content="([^"]+)"|content="([^"]+)"\s+property="og:description")""")
                val titleMatch = ogTitleRegex.find(html)
                val rawTitle = titleMatch?.groupValues?.getOrNull(1)?.ifBlank { null }
                    ?: titleMatch?.groupValues?.getOrNull(2) ?: "Facebook Video"
                val cleanTitle = rawTitle.replace(" | Facebook", "").replace(" - Facebook", "").trim()

                val descMatch = ogDescRegex.find(html)
                val caption = descMatch?.groupValues?.getOrNull(1)?.ifBlank { null }
                    ?: descMatch?.groupValues?.getOrNull(2) ?: cleanTitle

                val finalVideoUrl = hdUrl ?: sdUrl ?: ogVideo
                if (finalVideoUrl != null && !finalVideoUrl.contains("<BaseURL>")) {
                    val isHd = hdUrl != null
                    val mediaList = listOf(
                        MediaItem(
                            id = "fb_${System.currentTimeMillis()}",
                            downloadUrl = finalVideoUrl,
                            previewUrl = ogImage,
                            type = MediaType.VIDEO,
                            qualityLabel = if (isHd) "1080p HD" else "720p HD"
                        )
                    )

                    return Result.success(
                        PostMetadata(
                            id = "fb_${System.currentTimeMillis()}",
                            platform = Platform.FACEBOOK,
                            originalUrl = url,
                            authorName = cleanTitle.substringBefore("|").trim().ifBlank { "Facebook User" },
                            authorHandle = "facebook",
                            authorAvatarUrl = ogImage,
                            caption = caption,
                            mediaItems = mediaList
                        )
                    )
                }

                // If no video, check if it is a photo post
                if (ogImage != null && ogVideo == null) {
                    val photoList = listOf(
                        MediaItem(
                            id = "fb_img_${System.currentTimeMillis()}",
                            downloadUrl = ogImage,
                            previewUrl = ogImage,
                            type = MediaType.IMAGE,
                            qualityLabel = "Original"
                        )
                    )

                    return Result.success(
                        PostMetadata(
                            id = "fb_post_${System.currentTimeMillis()}",
                            platform = Platform.FACEBOOK,
                            originalUrl = url,
                            authorName = cleanTitle.substringBefore("|").trim().ifBlank { "Facebook User" },
                            authorHandle = "facebook",
                            authorAvatarUrl = ogImage,
                            caption = caption,
                            mediaItems = photoList
                        )
                    )
                }

                return Result.failure(Exception("No media found in Facebook response"))
            }
        } catch (e: Exception) {
            return Result.failure(e)
        }
    }

    private fun resolveCanonicalUrl(rawUrl: String): String {
        return try {
            val request = Request.Builder()
                .url(rawUrl)
                .header("User-Agent", CRAWLER_UA)
                .build()
            NetworkClient.client.newCall(request).execute().use { response ->
                val destination = response.request.url.toString()
                if (destination.isNotBlank()) destination else rawUrl
            }
        } catch (_: Exception) {
            rawUrl
        }
    }

    private fun cleanEscapedUrl(raw: String): String {
        var clean = raw.replace("\\/", "/")
            .replace("\\u0025", "%")
            .replace("\\u0026", "&")
            .replace("\\u003D", "=")
            .replace("&amp;", "&")

        // Cut off trailing XML or HTML tags
        if (clean.contains("\\u003C")) clean = clean.substringBefore("\\u003C")
        if (clean.contains("<")) clean = clean.substringBefore("<")
        if (clean.contains("&quot;")) clean = clean.substringBefore("&quot;")
        if (clean.contains("\"")) clean = clean.substringBefore("\"")
        return clean.trim()
    }
}
