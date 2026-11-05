package com.anydl.app.data.extractor

import androidx.core.text.HtmlCompat
import com.anydl.app.core.model.MediaItem
import com.anydl.app.core.model.MediaType
import com.anydl.app.core.model.Platform
import com.anydl.app.core.model.PostMetadata
import com.anydl.app.core.network.NetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

class ThreadsExtractor : MediaExtractor {

    override val supportedPlatform: Platform = Platform.THREADS

    companion object {
        private const val CRAWLER_UA = "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)"
    }

    override suspend fun extract(url: String, cookieHeader: String?): Result<PostMetadata> = withContext(Dispatchers.IO) {
        val canonicalUrl = resolveCanonicalUrl(url)
        val identifier = PlatformClassifier.extractShortcodeOrId(canonicalUrl, Platform.THREADS)
            ?: PlatformClassifier.extractShortcodeOrId(url, Platform.THREADS)
            ?: return@withContext Result.failure(IllegalArgumentException("Could not extract Threads post identifier from: $url"))

        val endpoint = if (canonicalUrl.contains("/post/") || canonicalUrl.contains("/t/")) {
            canonicalUrl
        } else {
            "https://www.threads.net/t/$identifier"
        }

        // Attempt 1: Desktop User-Agent (Meta yields complete hydration scripts with video_versions)
        val desktopResult = fetchAndParse(endpoint, identifier, canonicalUrl, NetworkClient.USER_AGENT_DESKTOP, cookieHeader)
        if (desktopResult.isSuccess) {
            return@withContext desktopResult
        }

        // Attempt 2: Threads Crawler UA
        val crawlerResult = fetchAndParse(endpoint, identifier, canonicalUrl, CRAWLER_UA, cookieHeader)
        if (crawlerResult.isSuccess) {
            return@withContext crawlerResult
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

                // Method A: Check embedded JSON in script tags (supports modern Relay __bbox and legacy data-sjs)
                val scriptRegex = Regex("""<script[^>]*>(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
                val matches = scriptRegex.findAll(html)

                for (match in matches) {
                    val content = match.groupValues[1]
                    if (content.contains("video_versions") || content.contains("carousel_media") || content.contains("image_versions2")) {
                        try {
                            val parsed = parseThreadsJson(JSONObject(content), identifier, originalUrl)
                            if (parsed != null && parsed.mediaItems.isNotEmpty()) {
                                return Result.success(parsed)
                            }
                        } catch (_: Exception) {}
                    }
                }

                // Method B: Regex progressive stream scanning for MP4 candidates in HTML
                val mp4Pattern = Regex("""https?:\\/\\/[^\s"\'<>]+\.mp4[^\s"\'<>]*""")
                val rawMp4s = mp4Pattern.findAll(html).map { cleanEscapedUrl(it.value) }.distinct().toList()
                val progressiveMp4s = rawMp4s.filter {
                    (it.contains("xpv_progressive") || it.contains("vencode_tag=xpv_progressive") || !it.contains("bytestart")) &&
                            it.contains(".mp4")
                }

                // Method C: OpenGraph metadata extraction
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
                val rawTitle = ogTitleMatch?.groupValues?.getOrNull(1)?.ifBlank { null }
                    ?: ogTitleMatch?.groupValues?.getOrNull(2) ?: "Threads Post"
                val cleanTitle = decodeHtml(rawTitle.substringBefore(" on Threads").removePrefix("@").trim())

                val ogDescMatch = ogDescRegex.find(html)
                val rawDesc = ogDescMatch?.groupValues?.getOrNull(1)?.ifBlank { null }
                    ?: ogDescMatch?.groupValues?.getOrNull(2) ?: ""
                val cleanDesc = decodeHtml(rawDesc)

                val bestVideo = progressiveMp4s.firstOrNull() ?: ogVideo
                if (bestVideo != null || ogImage != null) {
                    val items = mutableListOf<MediaItem>()
                    if (bestVideo != null) {
                        items.add(
                            MediaItem(
                                id = "threads_vid_$identifier",
                                downloadUrl = bestVideo,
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
                            authorName = cleanTitle.ifBlank { "threads_user" },
                            authorHandle = cleanTitle.ifBlank { "threads_user" },
                            caption = cleanDesc,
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
        val post = findPostObject(root) ?: return null

        val rawCaption = post.optJSONObject("caption")?.optString("text")
            ?: post.optString("caption", "")
        val caption = decodeHtml(rawCaption)

        val user = post.optJSONObject("user")
        val rawUsername = user?.optString("username") ?: "threads_user"
        val username = decodeHtml(rawUsername)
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
                val vUrl = v.optString("url")
                if (vUrl.isNotBlank() && (w * h >= maxRes || bestVideoUrl == null)) {
                    maxRes = w * h
                    bestVideoUrl = vUrl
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

    private fun findPostObject(obj: Any?): JSONObject? {
        if (obj is JSONObject) {
            if (obj.has("video_versions") || obj.has("carousel_media") || (obj.has("image_versions2") && obj.has("user"))) {
                return obj
            }
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val child = obj.opt(key)
                val res = findPostObject(child)
                if (res != null) return res
            }
        } else if (obj is JSONArray) {
            for (i in 0 until obj.length()) {
                val child = obj.opt(i)
                val res = findPostObject(child)
                if (res != null) return res
            }
        }
        return null
    }

    private fun resolveCanonicalUrl(rawUrl: String): String {
        return try {
            val request = Request.Builder()
                .url(rawUrl)
                .header("User-Agent", NetworkClient.USER_AGENT_DESKTOP)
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
        return clean.trim().trimEnd('\\')
    }

    private fun decodeHtml(text: String): String {
        return try {
            HtmlCompat.fromHtml(text, HtmlCompat.FROM_HTML_MODE_LEGACY).toString().trim()
        } catch (_: Exception) {
            text.replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .trim()
        }
    }
}
