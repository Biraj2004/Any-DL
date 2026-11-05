package com.anydl.app.data.extractor

import com.anydl.app.core.model.MediaItem
import com.anydl.app.core.model.MediaType
import com.anydl.app.core.model.Platform
import com.anydl.app.core.model.PostMetadata
import com.anydl.app.core.network.NetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject

class ThreadsExtractor : MediaExtractor {

    override val supportedPlatform: Platform = Platform.THREADS

    companion object {
        private const val CRAWLER_UA = "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)"
    }

    override suspend fun extract(url: String, cookieHeader: String?): Result<PostMetadata> = withContext(Dispatchers.IO) {
        val canonicalUrl = resolveCanonicalUrl(url)
        val identifier = PlatformClassifier.extractShortcodeOrId(canonicalUrl, Platform.THREADS)
            ?: return@withContext Result.failure(IllegalArgumentException("Could not extract Threads post identifier from: $url"))

        val endpoint = if (canonicalUrl.contains("/t/")) canonicalUrl else "https://www.threads.net/t/$identifier"

        // Attempt 1: Threads Crawler UA
        val crawlerResult = fetchAndParse(endpoint, identifier, canonicalUrl, CRAWLER_UA, cookieHeader)
        if (crawlerResult.isSuccess) {
            return@withContext crawlerResult
        }

        // Attempt 2: Desktop User-Agent Fallback
        val desktopResult = fetchAndParse(endpoint, identifier, canonicalUrl, NetworkClient.USER_AGENT_DESKTOP, cookieHeader)
        if (desktopResult.isSuccess) {
            return@withContext desktopResult
        }

        return@withContext Result.failure(Exception("Failed to extract media from Threads post. Post may be private or deleted."))
    }

    private fun fetchAndParse(
        endpoint: String,
        identifier: String,
        originalUrl: String,
        userAgent: String,
        cookieHeader: String?
    ): Result<PostMetadata> {
        try {
            val requestBuilder = Request.Builder()
                .url(endpoint)
                .header("User-Agent", userAgent)
                .header("X-IG-App-ID", "238260118697367")
                .header("X-ASBD-ID", "129477")
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Referer", "https://www.threads.net/")

            if (!cookieHeader.isNullOrBlank()) {
                requestBuilder.header("Cookie", cookieHeader)
            }

            NetworkClient.client.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) return Result.failure(Exception("HTTP ${response.code}"))
                val html = response.body?.string() ?: return Result.failure(Exception("Empty HTML body"))

                // Method A: Check embedded JSON in script tag
                val jsonRegex = Regex("""<script\s+type="application/json"\s+data-sjs>(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
                val matches = jsonRegex.findAll(html)

                for (match in matches) {
                    val content = match.groupValues[1]
                    if (content.contains("thread_items") || content.contains("video_versions") || content.contains("carousel_media")) {
                        try {
                            val parsed = parseThreadsJson(JSONObject(content), identifier, originalUrl)
                            if (parsed != null && parsed.mediaItems.isNotEmpty()) {
                                return Result.success(parsed)
                            }
                        } catch (_: Exception) {}
                    }
                }

                // Method B: OpenGraph fallback with bidirectional attribute matching
                val ogVideoRegex = Regex("""<meta\s+(?:property="og:video(?::secure_url)?"\s+content="([^"]+)"|content="([^"]+)"\s+property="og:video(?::secure_url)?")""")
                val ogImageRegex = Regex("""<meta\s+(?:property="og:image(?::secure_url)?"\s+content="([^"]+)"|content="([^"]+)"\s+property="og:image(?::secure_url)?")""")
                val ogTitleRegex = Regex("""<meta\s+(?:property="og:title"\s+content="([^"]+)"|content="([^"]+)"\s+property="og:title")""")
                val ogDescRegex = Regex("""<meta\s+(?:property="og:description"\s+content="([^"]+)"|content="([^"]+)"\s+property="og:description")""")

                val ogVideoMatch = ogVideoRegex.find(html)
                val ogVideo = (ogVideoMatch?.groupValues?.getOrNull(1)?.ifBlank { null }
                    ?: ogVideoMatch?.groupValues?.getOrNull(2))?.let { cleanEscapedUrl(it) }

                val ogImageMatch = ogImageRegex.find(html)
                val ogImage = (ogImageMatch?.groupValues?.getOrNull(1)?.ifBlank { null }
                    ?: ogImageMatch?.groupValues?.getOrNull(2))?.let { cleanEscapedUrl(it) }

                val ogTitleMatch = ogTitleRegex.find(html)
                val ogTitle = ogTitleMatch?.groupValues?.getOrNull(1)?.ifBlank { null }
                    ?: ogTitleMatch?.groupValues?.getOrNull(2) ?: "Threads Post"

                val ogDescMatch = ogDescRegex.find(html)
                val ogDesc = ogDescMatch?.groupValues?.getOrNull(1)?.ifBlank { null }
                    ?: ogDescMatch?.groupValues?.getOrNull(2) ?: ""

                if (ogVideo != null || ogImage != null) {
                    val items = mutableListOf<MediaItem>()
                    if (ogVideo != null) {
                        items.add(
                            MediaItem(
                                id = "threads_vid_$identifier",
                                downloadUrl = ogVideo,
                                previewUrl = ogImage,
                                type = MediaType.VIDEO,
                                qualityLabel = "HD Video"
                            )
                        )
                    } else if (ogImage != null) {
                        items.add(
                            MediaItem(
                                id = "threads_img_$identifier",
                                downloadUrl = ogImage,
                                previewUrl = ogImage,
                                type = MediaType.IMAGE,
                                qualityLabel = "Original"
                            )
                        )
                    }

                    return Result.success(
                        PostMetadata(
                            id = identifier,
                            platform = Platform.THREADS,
                            originalUrl = originalUrl,
                            authorName = ogTitle.removePrefix("@").trim(),
                            authorHandle = ogTitle.removePrefix("@").trim(),
                            caption = ogDesc,
                            mediaItems = items
                        )
                    )
                }

                return Result.failure(Exception("Failed to extract media from Threads response."))
            }
        } catch (e: Exception) {
            return Result.failure(e)
        }
    }

    private fun parseThreadsJson(root: JSONObject, identifier: String, url: String): PostMetadata? {
        val data = root.optJSONObject("data") ?: return null
        val threadItems = data.optJSONObject("data")
            ?.optJSONObject("containing_thread")
            ?.optJSONArray("thread_items") ?: return null

        if (threadItems.length() == 0) return null
        val firstItem = threadItems.getJSONObject(0)
        val post = firstItem.optJSONObject("post") ?: return null

        val caption = post.optJSONObject("caption")?.optString("text") ?: ""
        val user = post.optJSONObject("user")
        val username = user?.optString("username") ?: "threads_user"
        val avatar = user?.optString("profile_pic_url")

        val mediaList = mutableListOf<MediaItem>()

        // 1. Check video_versions
        val videoVersions = post.optJSONArray("video_versions")
        if (videoVersions != null && videoVersions.length() > 0) {
            var bestVideoUrl: String? = null
            var maxRes = 0
            for (i in 0 until videoVersions.length()) {
                val v = videoVersions.getJSONObject(i)
                val w = v.optInt("width", 0)
                val h = v.optInt("height", 0)
                if (w * h > maxRes) {
                    maxRes = w * h
                    bestVideoUrl = v.optString("url")
                }
            }
            if (bestVideoUrl != null) {
                val thumbUrl = post.optJSONObject("image_versions2")
                    ?.optJSONArray("candidates")?.optJSONObject(0)?.optString("url")

                mediaList.add(
                    MediaItem(
                        id = "${identifier}_vid",
                        downloadUrl = cleanEscapedUrl(bestVideoUrl),
                        previewUrl = thumbUrl?.let { cleanEscapedUrl(it) },
                        type = MediaType.VIDEO,
                        qualityLabel = "HD Video"
                    )
                )
            }
        }

        // 2. Check carousel_media
        val carousel = post.optJSONArray("carousel_media")
        if (carousel != null && carousel.length() > 0) {
            for (i in 0 until carousel.length()) {
                val item = carousel.getJSONObject(i)
                val vVersions = item.optJSONArray("video_versions")
                val isVid = vVersions != null && vVersions.length() > 0
                if (isVid) {
                    val vUrl = vVersions.getJSONObject(0).optString("url")
                    val thumbUrl = item.optJSONObject("image_versions2")
                        ?.optJSONArray("candidates")?.optJSONObject(0)?.optString("url")

                    mediaList.add(
                        MediaItem(
                            id = "${identifier}_c_$i",
                            downloadUrl = cleanEscapedUrl(vUrl),
                            previewUrl = thumbUrl?.let { cleanEscapedUrl(it) },
                            type = MediaType.VIDEO,
                            qualityLabel = "HD Video"
                        )
                    )
                } else {
                    val candidates = item.optJSONObject("image_versions2")?.optJSONArray("candidates")
                    if (candidates != null && candidates.length() > 0) {
                        val imgUrl = candidates.getJSONObject(0).optString("url")
                        val cleanImgUrl = cleanEscapedUrl(imgUrl)
                        mediaList.add(
                            MediaItem(
                                id = "${identifier}_c_$i",
                                downloadUrl = cleanImgUrl,
                                previewUrl = cleanImgUrl,
                                type = MediaType.IMAGE,
                                qualityLabel = "Original"
                            )
                        )
                    }
                }
            }
        } else if (mediaList.isEmpty()) {
            // 3. Single photo
            val candidates = post.optJSONObject("image_versions2")?.optJSONArray("candidates")
            if (candidates != null && candidates.length() > 0) {
                val imgUrl = candidates.getJSONObject(0).optString("url")
                val cleanImgUrl = cleanEscapedUrl(imgUrl)
                mediaList.add(
                    MediaItem(
                        id = "${identifier}_img",
                        downloadUrl = cleanImgUrl,
                        previewUrl = cleanImgUrl,
                        type = MediaType.IMAGE,
                        qualityLabel = "Original"
                    )
                )
            }
        }

        if (mediaList.isEmpty()) return null

        return PostMetadata(
            id = identifier,
            platform = Platform.THREADS,
            originalUrl = url,
            authorName = username,
            authorHandle = username,
            authorAvatarUrl = avatar?.let { cleanEscapedUrl(it) },
            caption = caption,
            mediaItems = mediaList
        )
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

        if (clean.contains("\\u003C")) clean = clean.substringBefore("\\u003C")
        if (clean.contains("<")) clean = clean.substringBefore("<")
        if (clean.contains("&quot;")) clean = clean.substringBefore("&quot;")
        if (clean.contains("\"")) clean = clean.substringBefore("\"")
        return clean.trim()
    }
}
