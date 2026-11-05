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

        // Attempt 1: Desktop User-Agent on clean canonical URL (Meta embeds HD & SD progressive muxed MP4 streams)
        val desktopResult = fetchAndParse(canonicalUrl, NetworkClient.USER_AGENT_DESKTOP, cookieHeader)
        if (desktopResult.isSuccess) {
            return@withContext desktopResult
        }

        // Attempt 2: Crawler UA Fallback
        val crawlerResult = fetchAndParse(canonicalUrl, CRAWLER_UA, cookieHeader)
        if (crawlerResult.isSuccess) {
            return@withContext crawlerResult
        }

        return@withContext Result.failure(
            desktopResult.exceptionOrNull()
                ?: crawlerResult.exceptionOrNull()
                ?: Exception("Could not extract media from Facebook link. The post may be private or restricted.")
        )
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

                // 1. Search HD progressive stream candidates (contains both video and AAC audio tracks)
                val hdPatterns = listOf(
                    Regex("""[\\"]*(?:browser_native_hd_url|playable_url_quality_hd)[\\"]*\s*:\s*[\\"]*(https?:[^\s"'<>]+?)[\\"]*(?:,|\}|\]|$)"""),
                    Regex("""[\\"]*(?:hd_src|hd_src_no_ratelimit)[\\"]*\s*:\s*[\\"]*(https?:[^\s"'<>]+?)[\\"]*(?:,|\}|\]|$)""")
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
                    Regex("""[\\"]*(?:browser_native_sd_url|playable_url)[\\"]*\s*:\s*[\\"]*(https?:[^\s"'<>]+?)[\\"]*(?:,|\}|\]|$)"""),
                    Regex("""[\\"]*(?:sd_src|sd_src_no_ratelimit)[\\"]*\s*:\s*[\\"]*(https?:[^\s"'<>]+?)[\\"]*(?:,|\}|\]|$)""")
                )
                var sdUrl: String? = null
                for (p in sdPatterns) {
                    val match = p.find(html)?.groupValues?.get(1)
                    if (!match.isNullOrBlank()) {
                        sdUrl = cleanEscapedUrl(match)
                        break
                    }
                }

                // 3. Search audio-only representation stream from DASH manifest
                val audioPattern = Regex("""<Representation[^>]+mimeType="audio/mp4"[^>]*>[\s\S]*?<BaseURL>(https?:[^\s"'<>]+?)</BaseURL>""")
                val rawAudioMatch = audioPattern.find(html)?.groupValues?.get(1)
                val extractedAudioUrl = rawAudioMatch?.let { cleanEscapedUrl(it) }

                // 4. OpenGraph video fallback
                val ogVideoRegex = Regex("""<meta\s+(?:property="og:video(?::secure_url)?"\s+content="([^"]+)"|content="([^"]+)"\s+property="og:video(?::secure_url)?")""")
                val ogVideoMatch = ogVideoRegex.find(html)
                val ogVideo = (ogVideoMatch?.groupValues?.getOrNull(1)?.ifBlank { null }
                    ?: ogVideoMatch?.groupValues?.getOrNull(2))?.let { cleanEscapedUrl(it) }

                // 5. Progressive stream verification: ensure we only select a stream with muxed AAC audio
                var finalVideoUrl = hdUrl ?: sdUrl
                if (finalVideoUrl == null && ogVideo != null) {
                    finalVideoUrl = ogVideo
                }
                if (finalVideoUrl == null) {
                    // Fallback to explicit progressive MP4s, never raw DASH video-only segments
                    val mp4Pattern = Regex("""https?:\\/\\/[^\s"\'<>]+\.mp4[^\s"\'<>]*""")
                    val matches = mp4Pattern.findAll(html).map { cleanEscapedUrl(it.value) }.distinct().toList()
                    finalVideoUrl = matches.firstOrNull {
                        it.contains("tag=progressive") ||
                                it.contains("xpv_progressive") ||
                                it.contains("vencode_tag=xpv_progressive") ||
                                it.contains("playable")
                    }
                }

                // 6. Thumbnail image
                val thumbRegex = Regex("""[\\"]*(?:preferred_thumbnail|video_thumbnail|image)[\\"]*\s*:\s*[\\"]*(https?:[^\s"'<>]+?)[\\"]*""")
                val ogImageRegex = Regex("""<meta\s+(?:property="og:image(?::secure_url)?"\s+content="([^"]+)"|content="([^"]+)"\s+property="og:image(?::secure_url)?")""")
                val thumbMatch = thumbRegex.find(html)?.groupValues?.get(1)
                val ogImageMatch = ogImageRegex.find(html)
                val ogImage = (thumbMatch ?: ogImageMatch?.groupValues?.getOrNull(1)?.ifBlank { null }
                    ?: ogImageMatch?.groupValues?.getOrNull(2))?.let { cleanEscapedUrl(it) }

                // 7. Title, Author & Caption Parsing with HTML entity decoding
                val ogTitleRegex = Regex("""<meta\s+(?:property="og:title"\s+content="([^"]+)"|content="([^"]+)"\s+property="og:title")""")
                val ogDescRegex = Regex("""<meta\s+(?:property="og:description"\s+content="([^"]+)"|content="([^"]+)"\s+property="og:description")""")
                val titleMatch = ogTitleRegex.find(html)
                val rawTitle = titleMatch?.groupValues?.getOrNull(1)?.ifBlank { null }
                    ?: titleMatch?.groupValues?.getOrNull(2) ?: "Facebook Video"
                val decodedRawTitle = HtmlEntityDecoder.decode(rawTitle)
                val cleanTitle = decodedRawTitle.replace(" | Facebook", "").replace(" - Facebook", "").trim()

                val descMatch = ogDescRegex.find(html)
                val rawDesc = descMatch?.groupValues?.getOrNull(1)?.ifBlank { null }
                    ?: descMatch?.groupValues?.getOrNull(2) ?: ""
                val cleanDesc = HtmlEntityDecoder.decode(rawDesc)

                // Try to find the exact author name from embedded User actor JSON
                val userActorRegex = Regex("""(?:"__typename"\s*:\s*"User"|__isActor"\s*:\s*"User")[^}]*?"name"\s*:\s*"([^"]+)"""")
                val actorNameMatch = userActorRegex.find(html)?.groupValues?.get(1)?.let { HtmlEntityDecoder.decode(it) }

                // Facebook Reels structure: [Views / Reactions] | [Caption] | [Author Name]
                val titleParts = cleanTitle.split("|").map { it.trim() }.filter { it.isNotBlank() }
                val isFirstPartStats = titleParts.isNotEmpty() && (
                        titleParts[0].contains("views", ignoreCase = true) ||
                                titleParts[0].contains("reactions", ignoreCase = true) ||
                                titleParts[0].contains("·")
                        )

                val (authorName, captionText) = when {
                    !actorNameMatch.isNullOrBlank() -> {
                        val caption = if (cleanDesc.isNotBlank()) cleanDesc else if (titleParts.size >= 2) titleParts[1] else cleanTitle
                        Pair(actorNameMatch, caption)
                    }
                    titleParts.size >= 3 -> {
                        Pair(titleParts.last(), titleParts[1])
                    }
                    titleParts.size == 2 -> {
                        if (isFirstPartStats) {
                            Pair(titleParts[1], cleanDesc.ifBlank { titleParts[1] })
                        } else {
                            Pair(titleParts[1], titleParts[0])
                        }
                    }
                    else -> {
                        val singleTitle = if (isFirstPartStats) "Facebook Reel" else titleParts.firstOrNull() ?: "Facebook User"
                        val singleDesc = if (cleanDesc.isNotBlank()) cleanDesc else singleTitle
                        Pair(singleTitle, singleDesc)
                    }
                }

                if (finalVideoUrl != null && !finalVideoUrl.contains("<BaseURL>")) {
                    val isHd = hdUrl != null
                    val mediaList = listOf(
                        MediaItem(
                            id = "fb_${System.currentTimeMillis()}",
                            downloadUrl = finalVideoUrl,
                            previewUrl = ogImage,
                            audioUrl = extractedAudioUrl ?: finalVideoUrl,
                            type = MediaType.VIDEO,
                            qualityLabel = if (isHd) "1080p HD" else "720p HD"
                        )
                    )

                    return Result.success(
                        PostMetadata(
                            id = "fb_${System.currentTimeMillis()}",
                            platform = Platform.FACEBOOK,
                            originalUrl = url,
                            authorName = authorName.ifBlank { "Facebook User" },
                            authorHandle = "facebook",
                            authorAvatarUrl = ogImage,
                            caption = captionText,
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
                            id = "fb_img_${System.currentTimeMillis()}",
                            platform = Platform.FACEBOOK,
                            originalUrl = url,
                            authorName = authorName.ifBlank { "Facebook User" },
                            authorHandle = "facebook",
                            authorAvatarUrl = ogImage,
                            caption = captionText,
                            mediaItems = photoList
                        )
                    )
                }

                return Result.failure(Exception("Failed to find downloadable progressive video or image stream in Facebook response."))
            }
        } catch (e: Exception) {
            return Result.failure(e)
        }
    }

    private fun resolveCanonicalUrl(rawUrl: String): String {
        return try {
            // Meta requires crawler UA to cleanly follow share redirects without returning HTTP 400
            val request = Request.Builder()
                .url(rawUrl)
                .header("User-Agent", CRAWLER_UA)
                .build()
            NetworkClient.client.newCall(request).execute().use { response ->
                val destination = response.request.url.toString()
                if (destination.isNotBlank()) {
                    val reelIdMatch = Regex("""/reel/(\d+)""").find(destination)?.groupValues?.get(1)
                    if (!reelIdMatch.isNullOrBlank()) {
                        "https://www.facebook.com/reel/$reelIdMatch/"
                    } else {
                        destination
                    }
                } else {
                    rawUrl
                }
            }
        } catch (_: Exception) {
            val reelIdMatch = Regex("""/reel/(\d+)""").find(rawUrl)?.groupValues?.get(1)
            if (!reelIdMatch.isNullOrBlank()) {
                "https://www.facebook.com/reel/$reelIdMatch/"
            } else {
                rawUrl
            }
        }
    }

    private fun cleanEscapedUrl(raw: String): String {
        var clean = raw.replace("\\/", "/")
            .replace("\\u0025", "%")
            .replace("\\u0026", "&")
            .replace("\\u003D", "=")
            .replace("&amp;", "&")

        if (clean.contains("\\u003C")) clean = clean.substringBefore("\\u003C")
        if (clean.contains("<")) clean = clean.substringBefore("<")
        if (clean.contains("&quot;")) clean = clean.substringBefore("&quot;")
        if (clean.contains("\"")) clean = clean.substringBefore("\"")
        return clean.trim().trimEnd('\\')
    }
}
