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

    override suspend fun extract(url: String, cookieHeader: String?): Result<PostMetadata> = withContext(Dispatchers.IO) {
        val identifier = PlatformClassifier.extractShortcodeOrId(url, Platform.THREADS)
            ?: return@withContext Result.failure(IllegalArgumentException("Could not extract Threads post identifier from: $url"))

        try {
            val endpoint = if (url.contains("/t/")) url else "https://www.threads.net/t/$identifier"
            val requestBuilder = Request.Builder()
                .url(endpoint)
                .header("User-Agent", "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)")
                .header("X-IG-App-ID", "238260118697367")
                .header("X-ASBD-ID", "129477")
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Referer", "https://www.threads.net/")

            if (!cookieHeader.isNullOrBlank()) {
                requestBuilder.header("Cookie", cookieHeader)
            }

            NetworkClient.client.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) return@withContext Result.failure(Exception("HTTP ${response.code}"))
                val html = response.body?.string() ?: return@withContext Result.failure(Exception("Empty HTML body"))

                // Method A: Check embedded JSON in script tag
                val jsonRegex = Regex("""<script\s+type="application/json"\s+data-sjs>(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
                val matches = jsonRegex.findAll(html)

                for (match in matches) {
                    val content = match.groupValues[1]
                    if (content.contains("thread_items") || content.contains("video_versions")) {
                        try {
                            val parsed = parseThreadsJson(JSONObject(content), identifier, url)
                            if (parsed != null && parsed.mediaItems.isNotEmpty()) {
                                return@withContext Result.success(parsed)
                            }
                        } catch (ignored: Exception) {
                        }
                    }
                }

                // Method B: OpenGraph fallback
                val ogVideo = Regex("""<meta\s+property="og:video"\s+content="([^"]+)"""").find(html)?.groupValues?.get(1)
                val ogImage = Regex("""<meta\s+property="og:image"\s+content="([^"]+)"""").find(html)?.groupValues?.get(1)
                val ogTitle = Regex("""<meta\s+property="og:title"\s+content="([^"]+)"""").find(html)?.groupValues?.get(1) ?: "Threads Post"
                val ogDesc = Regex("""<meta\s+property="og:description"\s+content="([^"]+)"""").find(html)?.groupValues?.get(1) ?: ""

                if (ogVideo != null || ogImage != null) {
                    val items = mutableListOf<MediaItem>()
                    if (ogVideo != null) {
                        items.add(
                            MediaItem(
                                id = "threads_vid_$identifier",
                                downloadUrl = unescape(ogVideo),
                                previewUrl = ogImage?.let { unescape(it) },
                                type = MediaType.VIDEO,
                                qualityLabel = "HD Video"
                            )
                        )
                    } else if (ogImage != null) {
                        items.add(
                            MediaItem(
                                id = "threads_img_$identifier",
                                downloadUrl = unescape(ogImage),
                                previewUrl = unescape(ogImage),
                                type = MediaType.IMAGE,
                                qualityLabel = "HD Photo"
                            )
                        )
                    }

                    return@withContext Result.success(
                        PostMetadata(
                            id = identifier,
                            platform = Platform.THREADS,
                            originalUrl = url,
                            authorName = ogTitle,
                            authorHandle = ogTitle.removePrefix("@").trim(),
                            caption = ogDesc,
                            mediaItems = items
                        )
                    )
                }

                return@withContext Result.failure(Exception("Failed to extract media from Threads post."))
            }
        } catch (e: Exception) {
            return@withContext Result.failure(e)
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
                mediaList.add(
                    MediaItem(
                        id = "${identifier}_vid",
                        downloadUrl = bestVideoUrl,
                        type = MediaType.VIDEO,
                        qualityLabel = "HD"
                    )
                )
            }
        }

        // 2. Check carousel_media
        val carousel = post.optJSONArray("carousel_media")
        if (carousel != null && carousel.length() > 0) {
            for (i in 0 until carousel.length()) {
                val item = carousel.getJSONObject(i)
                val isVid = item.optJSONArray("video_versions")?.let { it.length() > 0 } ?: false
                if (isVid) {
                    val vUrl = item.getJSONArray("video_versions").getJSONObject(0).optString("url")
                    mediaList.add(
                        MediaItem(
                            id = "${identifier}_c_$i",
                            downloadUrl = vUrl,
                            type = MediaType.VIDEO,
                            qualityLabel = "HD Video"
                        )
                    )
                } else {
                    val candidates = item.optJSONObject("image_versions2")?.optJSONArray("candidates")
                    if (candidates != null && candidates.length() > 0) {
                        val imgUrl = candidates.getJSONObject(0).optString("url")
                        mediaList.add(
                            MediaItem(
                                id = "${identifier}_c_$i",
                                downloadUrl = imgUrl,
                                type = MediaType.IMAGE,
                                qualityLabel = "HD Photo"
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
                mediaList.add(
                    MediaItem(
                        id = "${identifier}_img",
                        downloadUrl = imgUrl,
                        type = MediaType.IMAGE,
                        qualityLabel = "Original"
                    )
                )
            }
        }

        return PostMetadata(
            id = identifier,
            platform = Platform.THREADS,
            originalUrl = url,
            authorName = username,
            authorHandle = username,
            authorAvatarUrl = avatar,
            caption = caption,
            mediaItems = mediaList
        )
    }

    private fun unescape(raw: String): String {
        return raw.replace("\\/", "/").replace("&amp;", "&")
    }
}

