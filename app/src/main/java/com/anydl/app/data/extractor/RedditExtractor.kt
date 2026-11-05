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

class RedditExtractor : MediaExtractor {

    override val supportedPlatform: Platform = Platform.REDDIT

    companion object {
        private const val REDDIT_UA = "android:com.anydl.app:v1.0.3 (by /u/Biraj2004)"
    }

    override suspend fun extract(url: String, cookieHeader: String?): Result<PostMetadata> = withContext(Dispatchers.IO) {
        val canonicalUrl = resolveCanonicalUrl(url)
        val identifier = PlatformClassifier.extractShortcodeOrId(canonicalUrl, Platform.REDDIT)
            ?: PlatformClassifier.extractShortcodeOrId(url, Platform.REDDIT)
            ?: "reddit_${System.currentTimeMillis()}"

        // Strategy 1: Reddit JSON API
        val jsonResult = fetchAndParseJson(canonicalUrl, identifier, cookieHeader)
        if (jsonResult.isSuccess) {
            return@withContext jsonResult
        }

        // Strategy 2: Old Reddit JSON API Fallback
        val oldRedditUrl = canonicalUrl.replace("www.reddit.com", "old.reddit.com")
            .replace("reddit.com", "old.reddit.com")
        val oldJsonResult = fetchAndParseJson(oldRedditUrl, identifier, cookieHeader)
        if (oldJsonResult.isSuccess) {
            return@withContext oldJsonResult
        }

        // Strategy 3: HTML SSR & OpenGraph Fallback
        val htmlResult = fetchAndParseHtml(canonicalUrl, identifier, cookieHeader)
        if (htmlResult.isSuccess) {
            return@withContext htmlResult
        }

        return@withContext Result.failure(Exception("Could not extract media from Reddit link. Post may be private or restricted."))
    }

    private fun fetchAndParseJson(postUrl: String, identifier: String, cookieHeader: String?): Result<PostMetadata> {
        try {
            val cleanUrl = postUrl.substringBefore("?")
                .trimEnd('/')
            val endpoint = "$cleanUrl/.json?raw_json=1"

            val requestBuilder = Request.Builder()
                .url(endpoint)
                .header("User-Agent", REDDIT_UA)
                .header("Accept", "application/json")

            if (!cookieHeader.isNullOrBlank()) {
                requestBuilder.header("Cookie", cookieHeader)
            }

            NetworkClient.client.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) return Result.failure(Exception("HTTP ${response.code}"))
                val body = response.body?.string() ?: return Result.failure(Exception("Empty body"))

                val jsonArray = try {
                    JSONArray(body)
                } catch (_: Exception) {
                    val singleObj = JSONObject(body)
                    JSONArray().put(singleObj)
                }

                if (jsonArray.length() == 0) return Result.failure(Exception("Empty JSON array"))
                val firstListing = jsonArray.optJSONObject(0) ?: return Result.failure(Exception("Missing listing"))
                val children = firstListing.optJSONObject("data")?.optJSONArray("children")
                    ?: return Result.failure(Exception("Missing children"))
                if (children.length() == 0) return Result.failure(Exception("No children found"))

                val postData = children.getJSONObject(0).optJSONObject("data")
                    ?: return Result.failure(Exception("Missing post data"))

                val title = decodeHtml(postData.optString("title", "Reddit Post"))
                val author = postData.optString("author", "reddit_user")
                val subreddit = postData.optString("subreddit_name_prefixed", "r/reddit")
                val authorHandle = if (author.isNotBlank() && author != "[deleted]") "u/$author" else subreddit
                val thumbnail = cleanUrl(postData.optString("thumbnail"))
                val selftext = decodeHtml(postData.optString("selftext", ""))

                val mediaItems = mutableListOf<MediaItem>()

                // Case 1: Hosted Reddit Video (v.redd.it)
                val redditVideo = postData.optJSONObject("secure_media")?.optJSONObject("reddit_video")
                    ?: postData.optJSONObject("media")?.optJSONObject("reddit_video")
                    ?: postData.optJSONObject("preview")?.optJSONObject("reddit_video_preview")

                if (redditVideo != null) {
                    val fallbackUrl = cleanUrl(redditVideo.optString("fallback_url"))
                    val hlsUrl = cleanUrl(redditVideo.optString("hls_url"))
                    val height = redditVideo.optInt("height", 720)
                    val quality = if (height >= 1080) "1080p HD" else if (height >= 720) "720p HD" else "${height}p"

                    if (fallbackUrl.isNotBlank()) {
                        mediaItems.add(
                            MediaItem(
                                id = "reddit_vid_$identifier",
                                downloadUrl = fallbackUrl,
                                previewUrl = if (thumbnail.isNotBlank() && thumbnail.startsWith("http")) thumbnail else null,
                                type = MediaType.VIDEO,
                                qualityLabel = quality
                            )
                        )
                    } else if (hlsUrl.isNotBlank()) {
                        mediaItems.add(
                            MediaItem(
                                id = "reddit_vid_$identifier",
                                downloadUrl = hlsUrl,
                                previewUrl = if (thumbnail.isNotBlank() && thumbnail.startsWith("http")) thumbnail else null,
                                type = MediaType.VIDEO,
                                qualityLabel = quality
                            )
                        )
                    }
                }

                // Case 2: Reddit Image Gallery (Multi-photo carousel)
                val isGallery = postData.optBoolean("is_gallery", false)
                val galleryData = postData.optJSONObject("gallery_data")
                val mediaMetadata = postData.optJSONObject("media_metadata")

                if (isGallery && galleryData != null && mediaMetadata != null) {
                    val items = galleryData.optJSONArray("items")
                    if (items != null) {
                        for (i in 0 until items.length()) {
                            val itemObj = items.getJSONObject(i)
                            val mediaId = itemObj.optString("media_id")
                            val meta = mediaMetadata.optJSONObject(mediaId)
                            val sourceImg = meta?.optJSONObject("s")?.optString("u")
                                ?: meta?.optJSONObject("s")?.optString("gif")
                            val thumbImg = meta?.optJSONArray("p")?.optJSONObject(0)?.optString("u")

                            if (!sourceImg.isNullOrBlank()) {
                                val cleanSource = cleanUrl(sourceImg)
                                mediaItems.add(
                                    MediaItem(
                                        id = "reddit_g_${identifier}_$i",
                                        downloadUrl = cleanSource,
                                        previewUrl = thumbImg?.let { cleanUrl(it) } ?: cleanSource,
                                        type = MediaType.IMAGE,
                                        qualityLabel = "Original"
                                    )
                                )
                            }
                        }
                    }
                }

                // Case 3: Single Image or Direct Media Link
                if (mediaItems.isEmpty()) {
                    val postUrlDest = cleanUrl(postData.optString("url"))
                    val postHint = postData.optString("post_hint")
                    val isImageHint = postHint == "image" ||
                            postUrlDest.endsWith(".jpg", true) ||
                            postUrlDest.endsWith(".jpeg", true) ||
                            postUrlDest.endsWith(".png", true) ||
                            postUrlDest.endsWith(".webp", true)

                    if (isImageHint && postUrlDest.isNotBlank()) {
                        mediaItems.add(
                            MediaItem(
                                id = "reddit_img_$identifier",
                                downloadUrl = postUrlDest,
                                previewUrl = postUrlDest,
                                type = MediaType.IMAGE,
                                qualityLabel = "Original"
                            )
                        )
                    } else if (postUrlDest.endsWith(".mp4", true)) {
                        mediaItems.add(
                            MediaItem(
                                id = "reddit_vid_$identifier",
                                downloadUrl = postUrlDest,
                                previewUrl = if (thumbnail.isNotBlank() && thumbnail.startsWith("http")) thumbnail else null,
                                type = MediaType.VIDEO,
                                qualityLabel = "HD Video"
                            )
                        )
                    }
                }

                if (mediaItems.isNotEmpty()) {
                    return Result.success(
                        PostMetadata(
                            id = identifier,
                            platform = Platform.REDDIT,
                            originalUrl = postUrl,
                            authorName = authorHandle,
                            authorHandle = authorHandle,
                            authorAvatarUrl = if (thumbnail.isNotBlank() && thumbnail.startsWith("http")) thumbnail else null,
                            caption = if (selftext.isNotBlank()) "$title\n\n$selftext" else title,
                            mediaItems = mediaItems
                        )
                    )
                }

                return Result.failure(Exception("No media found in Reddit JSON."))
            }
        } catch (e: Exception) {
            return Result.failure(e)
        }
    }

    private fun fetchAndParseHtml(postUrl: String, identifier: String, cookieHeader: String?): Result<PostMetadata> {
        try {
            val requestBuilder = Request.Builder()
                .url(postUrl)
                .header("User-Agent", NetworkClient.USER_AGENT_DESKTOP)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")

            if (!cookieHeader.isNullOrBlank()) {
                requestBuilder.header("Cookie", cookieHeader)
            }

            NetworkClient.client.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) return Result.failure(Exception("HTTP ${response.code}"))
                val html = response.body?.string() ?: return Result.failure(Exception("Empty body"))

                val ogVideoRegex = Regex("""<meta\s+(?:property="og:video(?::secure_url)?"\s+content="([^"]+)"|content="([^"]+)"\s+property="og:video(?::secure_url)?")""")
                val ogImageRegex = Regex("""<meta\s+(?:property="og:image(?::secure_url)?"\s+content="([^"]+)"|content="([^"]+)"\s+property="og:image(?::secure_url)?")""")
                val ogTitleRegex = Regex("""<meta\s+(?:property="og:title"\s+content="([^"]+)"|content="([^"]+)"\s+property="og:title")""")
                val ogDescRegex = Regex("""<meta\s+(?:property="og:description"\s+content="([^"]+)"|content="([^"]+)"\s+property="og:description")""")

                val ogVideo = ogVideoRegex.find(html)?.let { m ->
                    (m.groupValues.getOrNull(1)?.ifBlank { null } ?: m.groupValues.getOrNull(2))?.let { cleanUrl(it) }
                }

                val ogImage = ogImageRegex.find(html)?.let { m ->
                    (m.groupValues.getOrNull(1)?.ifBlank { null } ?: m.groupValues.getOrNull(2))?.let { cleanUrl(it) }
                }

                val title = ogTitleRegex.find(html)?.let { m ->
                    val raw = m.groupValues.getOrNull(1)?.ifBlank { null } ?: m.groupValues.getOrNull(2) ?: "Reddit Post"
                    decodeHtml(raw.substringBefore(" : ").substringBefore(" - Reddit"))
                } ?: "Reddit Post"

                val desc = ogDescRegex.find(html)?.let { m ->
                    val raw = m.groupValues.getOrNull(1)?.ifBlank { null } ?: m.groupValues.getOrNull(2) ?: ""
                    decodeHtml(raw)
                } ?: ""

                // Check shreddit-player or source tags
                val shredditRegex = Regex("""<shreddit-player[^>]*src="([^"]+)"""")
                val shredditVideo = shredditRegex.find(html)?.groupValues?.get(1)?.let { cleanUrl(it) }

                val finalVideo = shredditVideo ?: ogVideo
                if (finalVideo != null || ogImage != null) {
                    val mediaList = mutableListOf<MediaItem>()
                    if (finalVideo != null) {
                        mediaList.add(
                            MediaItem(
                                id = "reddit_vid_$identifier",
                                downloadUrl = finalVideo,
                                previewUrl = ogImage,
                                type = MediaType.VIDEO,
                                qualityLabel = "HD Video"
                            )
                        )
                    } else if (ogImage != null) {
                        mediaList.add(
                            MediaItem(
                                id = "reddit_img_$identifier",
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
                            platform = Platform.REDDIT,
                            originalUrl = postUrl,
                            authorName = "reddit_user",
                            authorHandle = "r/reddit",
                            authorAvatarUrl = ogImage,
                            caption = if (desc.isNotBlank()) "$title\n\n$desc" else title,
                            mediaItems = mediaList
                        )
                    )
                }

                return Result.failure(Exception("Could not find media in Reddit HTML."))
            }
        } catch (e: Exception) {
            return Result.failure(e)
        }
    }

    private fun resolveCanonicalUrl(rawUrl: String): String {
        return try {
            val req = Request.Builder()
                .url(rawUrl)
                .header("User-Agent", NetworkClient.USER_AGENT_DESKTOP)
                .build()
            NetworkClient.client.newCall(req).execute().use { response ->
                val destination = response.request.url.toString()
                if (destination.isNotBlank()) destination else rawUrl
            }
        } catch (_: Exception) {
            rawUrl
        }
    }

    private fun cleanUrl(raw: String): String {
        return raw.replace("\\/", "/")
            .replace("&amp;", "&")
            .replace("\\u0026", "&")
            .replace("\\u0025", "%")
            .trim()
            .trimEnd('\\')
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

