package com.anydl.app.data.extractor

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
import java.math.BigInteger

class ThreadsExtractor : MediaExtractor {

    override val supportedPlatform: Platform = Platform.THREADS

    companion object {
        private const val CRAWLER_UA = "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)"
    }

    override suspend fun extract(url: String, cookieHeader: String?): Result<PostMetadata> = withContext(Dispatchers.IO) {
        // Attempt 1: Fetch with Meta Crawler UA (Follows redirects from /share/... and yields full SSR HTML with media)
        val crawlerResult = fetchAndParse(url, CRAWLER_UA, cookieHeader)
        if (crawlerResult.isSuccess) {
            return@withContext crawlerResult
        }

        // Attempt 2: Desktop User-Agent with X-IG-App-ID header fallback
        val desktopResult = fetchAndParse(url, NetworkClient.USER_AGENT_DESKTOP, cookieHeader)
        if (desktopResult.isSuccess) {
            return@withContext desktopResult
        }

        return@withContext Result.failure(
            crawlerResult.exceptionOrNull()
                ?: desktopResult.exceptionOrNull()
                ?: Exception("Failed to extract media from Threads post. Link may be private or restricted.")
        )
    }

    private fun fetchAndParse(
        inputUrl: String,
        userAgent: String,
        cookieHeader: String?
    ): Result<PostMetadata> {
        try {
            val requestBuilder = Request.Builder()
                .url(inputUrl)
                .header("User-Agent", userAgent)
                .header("X-IG-App-ID", "238260118697367")
                .header("X-ASBD-ID", "129477")
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "en-US,en;q=0.9")
                .header("Sec-Fetch-Site", "none")
                .header("Sec-Fetch-Mode", "navigate")

            if (!cookieHeader.isNullOrBlank()) {
                requestBuilder.header("Cookie", cookieHeader)
            }

            NetworkClient.client.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) return Result.failure(Exception("HTTP ${response.code}"))
                val finalUrl = response.request.url.toString()
                val html = response.body?.string() ?: return Result.failure(Exception("Empty HTML body"))

                // Extract shortcode identifier from resolved canonical URL or input URL
                val identifier = extractShortcode(finalUrl)
                    ?: extractShortcode(inputUrl)
                    ?: PlatformClassifier.extractShortcodeOrId(finalUrl, Platform.THREADS)
                    ?: PlatformClassifier.extractShortcodeOrId(inputUrl, Platform.THREADS)
                    ?: return Result.failure(IllegalArgumentException("Could not isolate Threads post shortcode from: $finalUrl"))

                val numericId = shortcodeToMediaId(identifier)

                // Strategy A: Embedded JSON scripts scanning for target post matching identifier
                val scriptRegex = Regex("""<script[^>]*>(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
                val matches = scriptRegex.findAll(html)

                for (match in matches) {
                    val content = match.groupValues[1]
                    if ((identifier in content || numericId in content) &&
                        (content.contains("video_versions") || content.contains("carousel_media") || content.contains("image_versions2"))
                    ) {
                        try {
                            val parsed = parseThreadsJson(JSONObject(content), identifier, numericId, finalUrl)
                            if (parsed != null && parsed.mediaItems.isNotEmpty()) {
                                return Result.success(parsed)
                            }
                        } catch (_: Exception) {}
                    }
                }

                // Strategy B: OpenGraph metadata extraction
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
                val decodedTitle = HtmlEntityDecoder.decode(rawTitle)

                // Extract handle from format: 'Name (@handle) on Threads'
                val handleRegex = Regex("""\(@([a-zA-Z0-9_.-]+)\)""")
                val extractedHandle = handleRegex.find(decodedTitle)?.groupValues?.get(1)
                    ?: decodedTitle.substringBefore(" on Threads").removePrefix("@").trim()

                val ogDescMatch = ogDescRegex.find(html)
                val rawDesc = ogDescMatch?.groupValues?.getOrNull(1)?.ifBlank { null }
                    ?: ogDescMatch?.groupValues?.getOrNull(2) ?: ""
                val cleanDesc = HtmlEntityDecoder.decode(rawDesc)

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
                            originalUrl = finalUrl,
                            authorName = extractedHandle.ifBlank { "threads_user" },
                            authorHandle = extractedHandle.ifBlank { "threads_user" },
                            authorAvatarUrl = ogImage,
                            caption = cleanDesc,
                            mediaItems = items
                        )
                    )
                }

                return Result.failure(Exception("Failed to find media items in Threads response for post: $identifier"))
            }
        } catch (e: Exception) {
            return Result.failure(e)
        }
    }

    private fun parseThreadsJson(root: JSONObject, identifier: String, numericId: String, url: String): PostMetadata? {
        val post = findTargetPost(root, identifier, numericId) ?: return null

        val rawCaption = post.optJSONObject("caption")?.optString("text")
            ?: post.optString("caption", "")
        val caption = HtmlEntityDecoder.decode(rawCaption)

        val user = post.optJSONObject("user")
        val rawUsername = user?.optString("username") ?: "threads_user"
        val username = HtmlEntityDecoder.decode(rawUsername)
        val avatar = user?.optString("profile_pic_url")

        val mediaList = mutableListOf<MediaItem>()

        // 1. Check carousel_media (multi-post with photos and/or videos)
        val carousel = post.optJSONArray("carousel_media")
        if (carousel != null && carousel.length() > 0) {
            for (i in 0 until carousel.length()) {
                val item = carousel.getJSONObject(i)
                val vVersions = item.optJSONArray("video_versions")
                val isVid = vVersions != null && vVersions.length() > 0
                if (isVid) {
                    var bestVUrl: String? = null
                    var maxRes = 0
                    for (vIdx in 0 until vVersions.length()) {
                        val vObj = vVersions.getJSONObject(vIdx)
                        val w = vObj.optInt("width", 0)
                        val h = vObj.optInt("height", 0)
                        val u = vObj.optString("url")
                        if (u.isNotBlank() && (w * h >= maxRes || bestVUrl == null)) {
                            maxRes = w * h
                            bestVUrl = u
                        }
                    }

                    val thumbUrl = item.optJSONObject("image_versions2")
                        ?.optJSONArray("candidates")?.optJSONObject(0)?.optString("url")

                    if (bestVUrl != null) {
                        mediaList.add(
                            MediaItem(
                                id = "${identifier}_c_$i",
                                downloadUrl = cleanEscapedUrl(bestVUrl),
                                previewUrl = thumbUrl?.let { cleanEscapedUrl(it) },
                                type = MediaType.VIDEO,
                                qualityLabel = "HD Video"
                            )
                        )
                    }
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
        }

        // 2. Check video_versions (single video post)
        if (mediaList.isEmpty()) {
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
        }

        // 3. Check image_versions2 (single photo post)
        if (mediaList.isEmpty()) {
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

    private fun findTargetPost(obj: Any?, identifier: String, numericId: String): JSONObject? {
        if (obj is JSONObject) {
            val code = obj.optString("code")
            val shortcode = obj.optString("shortcode")
            val pk = obj.optString("pk")
            val id = obj.optString("id")

            val isMatch = (code.isNotBlank() && code == identifier) ||
                    (shortcode.isNotBlank() && shortcode == identifier) ||
                    (numericId.isNotBlank() && (pk == numericId || id.startsWith(numericId)))

            if (isMatch && (obj.has("video_versions") || obj.has("carousel_media") || obj.has("image_versions2"))) {
                return obj
            }

            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val child = obj.opt(key)
                val res = findTargetPost(child, identifier, numericId)
                if (res != null) return res
            }
        } else if (obj is JSONArray) {
            for (i in 0 until obj.length()) {
                val child = obj.opt(i)
                val res = findTargetPost(child, identifier, numericId)
                if (res != null) return res
            }
        }
        return null
    }

    private fun extractShortcode(url: String): String? {
        val clean = url.substringBefore("?")
        // Pattern 1: /post/([A-Za-z0-9_-]+)
        val postMatch = Regex("""/post/([A-Za-z0-9_-]+)""").find(clean)?.groupValues?.get(1)
        if (!postMatch.isNullOrBlank()) return postMatch

        // Pattern 2: /t/([A-Za-z0-9_-]+)
        val tMatch = Regex("""/t/([A-Za-z0-9_-]+)""").find(clean)?.groupValues?.get(1)
        if (!tMatch.isNullOrBlank()) return tMatch

        // Pattern 3: /share/([A-Za-z0-9_-]+)
        val shareMatch = Regex("""/share/([A-Za-z0-9_-]+)""").find(clean)?.groupValues?.get(1)
        if (!shareMatch.isNullOrBlank() && shareMatch != "post") return shareMatch

        return null
    }

    private fun shortcodeToMediaId(code: String): String {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
        var id = BigInteger.ZERO
        val base = BigInteger.valueOf(64)
        for (char in code) {
            val idx = alphabet.indexOf(char)
            if (idx < 0) return ""
            id = id.multiply(base).add(BigInteger.valueOf(idx.toLong()))
        }
        return id.toString()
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
