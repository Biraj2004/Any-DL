package com.anydl.app.data.extractor

import com.anydl.app.core.model.MediaItem
import com.anydl.app.core.model.MediaType
import com.anydl.app.core.model.Platform
import com.anydl.app.core.model.PostMetadata
import com.anydl.app.core.network.NetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.util.regex.Pattern

class RedditExtractor : MediaExtractor {

    override val supportedPlatform: Platform = Platform.REDDIT

    companion object {
        private const val CRAWLER_UA = "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)"
    }

    override suspend fun extract(url: String, cookieHeader: String?): Result<PostMetadata> = withContext(Dispatchers.IO) {
        val canonicalUrl = resolveCanonicalUrl(url)
        val (subreddit, postId) = parseSubredditAndId(canonicalUrl)

        val finalId = postId
            ?: PlatformClassifier.extractShortcodeOrId(canonicalUrl, Platform.REDDIT)
            ?: PlatformClassifier.extractShortcodeOrId(url, Platform.REDDIT)
            ?: "reddit_${System.currentTimeMillis()}"

        // Strategy 1: Modern Embed & Shreddit Player Extraction (Highest reliability, unblocked)
        val embedResult = extractViaEmbed(canonicalUrl, subreddit, finalId)
        if (embedResult.isSuccess) {
            return@withContext embedResult
        }

        // Strategy 2: Reddit RSS Feed Protocol
        val rssResult = extractViaRss(canonicalUrl, subreddit, finalId)
        if (rssResult.isSuccess) {
            return@withContext rssResult
        }

        // Strategy 3: Direct JSON API.
        val jsonResult = fetchAndParseJson(canonicalUrl, finalId, cookieHeader)
        if (jsonResult.isSuccess) {
            return@withContext jsonResult
        }

        // Strategy 4: Old Reddit JSON API.
        val redditUrl = canonicalUrl.toHttpUrlOrNull()
        if (redditUrl != null && redditUrl.host != "old.reddit.com" &&
            (redditUrl.host == "reddit.com" || redditUrl.host.endsWith(".reddit.com"))
        ) {
            val oldRedditUrl = redditUrl.newBuilder().host("old.reddit.com").build().toString()
            val oldJsonResult = fetchAndParseJson(oldRedditUrl, finalId, cookieHeader)
            if (oldJsonResult.isSuccess) return@withContext oldJsonResult
        }

        // Strategy 5: HTML SSR & OpenGraph Fallback
        val htmlResult = fetchAndParseHtml(canonicalUrl, finalId, cookieHeader)
        if (htmlResult.isSuccess) {
            return@withContext htmlResult
        }

        return@withContext Result.failure(
            Exception("Could not extract media from Reddit link. Post may be private or restricted.")
        )
    }

    /**
     * Strategy 1: Reddit Embed Player extraction (embed.reddit.com).
     * Reads public progressive MP4s from the embed response.
     */
    private fun extractViaEmbed(canonicalUrl: String, subreddit: String?, postId: String): Result<PostMetadata> {
        try {
            val embedUrl = if (!subreddit.isNullOrBlank()) {
                "https://embed.reddit.com/r/$subreddit/comments/$postId/"
            } else {
                "https://embed.reddit.com/comments/$postId/"
            }

            val request = Request.Builder()
                .url(embedUrl)
                .header("User-Agent", NetworkClient.USER_AGENT_DESKTOP)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "en-US,en;q=0.9")
                .build()

            NetworkClient.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return Result.failure(Exception("HTTP ${response.code}"))
                val html = response.body?.string() ?: return Result.failure(Exception("Empty embed HTML"))

                // 1. Parse shreddit-screenview-data JSON
                val screenviewPattern = Pattern.compile("<shreddit-screenview-data[^>]*data=\"([^\"]+)\"")
                val svMatcher = screenviewPattern.matcher(html)
                var postType: String? = null
                var postUrl: String? = null
                var extractedSubreddit: String? = subreddit

                if (svMatcher.find()) {
                    try {
                        val rawData = svMatcher.group(1)?.let { decodeHtml(it) } ?: ""
                        val svJson = JSONObject(rawData)
                        val postObj = svJson.optJSONObject("post")
                        val subObj = svJson.optJSONObject("subreddit")

                        postType = postObj?.optString("type")
                        postUrl = postObj?.optString("url")?.let { cleanUrl(it) }
                        if (extractedSubreddit.isNullOrBlank()) {
                            extractedSubreddit = subObj?.optString("name")
                        }
                    } catch (_: Exception) {}
                }

                // 2. Extract Title from <h1> or post-title
                val titlePattern = Pattern.compile("<h1[^>]*>(.*?)</h1>", Pattern.DOTALL)
                val titleMatcher = titlePattern.matcher(html)
                val rawTitle = if (titleMatcher.find()) {
                    titleMatcher.group(1)?.replace(Regex("<[^>]+>"), "")?.trim() ?: "Reddit Post"
                } else {
                    "Reddit Post"
                }
                val cleanTitle = decodeHtml(rawTitle)

                // 3. Extract Author from user link
                val authorPattern = Pattern.compile("<a[^>]+href=\"[^\"]*(?:/u/|/user/)([^/\"]+)[^\"]*\"")
                val authorMatcher = authorPattern.matcher(html)
                val author = if (authorMatcher.find()) authorMatcher.group(1) ?: "reddit_user" else "reddit_user"

                val mediaItems = mutableListOf<MediaItem>()

                // 4. Video: Search packaged-media-json for progressive muxed MP4 streams
                val pkgPattern = Pattern.compile("packaged-media-json=\"([^\"]+)\"")
                val pkgMatcher = pkgPattern.matcher(html)
                if (pkgMatcher.find()) {
                    try {
                        val rawPkg = pkgMatcher.group(1)?.let { decodeHtml(it) } ?: ""
                        val pkgJson = JSONObject(rawPkg)
                        val permutations = pkgJson.optJSONObject("playbackMp4s")?.optJSONArray("permutations")

                        if (permutations != null && permutations.length() > 0) {
                            var bestBitrate = -1
                            var bestUrl: String? = null
                            var bestHeight = 720

                            for (i in 0 until permutations.length()) {
                                val perm = permutations.getJSONObject(i)
                                val source = perm.optJSONObject("source") ?: continue
                                val bitrate = source.optInt("bitrateBps", 0)
                                val vUrl = source.optString("url")
                                val height = source.optJSONObject("dimensions")?.optInt("height", 720) ?: 720

                                if (vUrl.isNotBlank() && bitrate > bestBitrate) {
                                    bestBitrate = bitrate
                                    bestUrl = cleanUrl(vUrl)
                                    bestHeight = height
                                }
                            }

                            if (bestUrl != null) {
                                val qualityLabel = if (bestHeight >= 720) "${bestHeight}p HD" else "${bestHeight}p"
                                mediaItems.add(
                                    MediaItem(
                                        id = "reddit_vid_$postId",
                                        downloadUrl = bestUrl,
                                        previewUrl = null,
                                        type = MediaType.VIDEO,
                                        qualityLabel = qualityLabel,
                                        filename = "AnyDL_Reddit_${postId}.mp4"
                                    )
                                )
                            }
                        }
                    } catch (_: Exception) {}
                }

                // Video Fallback: shreddit-player src HLS playlist
                if (mediaItems.isEmpty() && (postType == "video" || html.contains("shreddit-player"))) {
                    val playerPattern = Pattern.compile("<shreddit-player[^>]*src=\"([^\"]+)\"")
                    val playerMatcher = playerPattern.matcher(html)
                    if (playerMatcher.find()) {
                        val playerUrl = playerMatcher.group(1)?.let { cleanUrl(it) }
                        if (!playerUrl.isNullOrBlank()) {
                            mediaItems.add(
                                MediaItem(
                                    id = "reddit_vid_$postId",
                                    downloadUrl = playerUrl,
                                    previewUrl = null,
                                    type = MediaType.VIDEO,
                                    qualityLabel = "HD Video",
                                    filename = "AnyDL_Reddit_${postId}.mp4"
                                )
                            )
                        }
                    }
                }

                // 5. Images & Photo Galleries
                if (mediaItems.isEmpty()) {
                    // Check direct image post url
                    if (!postUrl.isNullOrBlank() && isImageExtension(postUrl)) {
                        mediaItems.add(
                            MediaItem(
                                id = "reddit_img_$postId",
                                downloadUrl = postUrl,
                                previewUrl = postUrl,
                                type = MediaType.IMAGE,
                                qualityLabel = "Original",
                                filename = "AnyDL_Reddit_${postId}.jpg"
                            )
                        )
                    }

                    // Extract all preview.redd.it -> i.redd.it converted original images
                    val previewImgPattern = Pattern.compile("https?://preview\\.redd\\.it/[^\\s\"'<>]*?-v0-([a-zA-Z0-9_-]+)\\.(jpg|jpeg|png|webp)")
                    val previewMatcher = previewImgPattern.matcher(html)
                    val collectedImageUrls = mutableListOf<String>()

                    while (previewMatcher.find()) {
                        val imgId = previewMatcher.group(1)
                        val ext = previewMatcher.group(2)
                        val fullResUrl = "https://i.redd.it/$imgId.$ext"
                        if (!collectedImageUrls.contains(fullResUrl)) {
                            collectedImageUrls.add(fullResUrl)
                        }
                    }

                    // Also match direct i.redd.it image URLs
                    val directImgPattern = Pattern.compile("https?://i\\.redd\\.it/([a-zA-Z0-9_-]+\\.(?:jpg|jpeg|png|webp|gif))")
                    val directMatcher = directImgPattern.matcher(html)
                    while (directMatcher.find()) {
                        val rawMatch = directMatcher.group()
                        if (!collectedImageUrls.contains(rawMatch)) {
                            collectedImageUrls.add(rawMatch)
                        }
                    }

                    for (idx in collectedImageUrls.indices) {
                        val imgUrl = collectedImageUrls[idx]
                        val extension = imgUrl.substringAfterLast(".", "jpg").substringBefore("?")
                        mediaItems.add(
                            MediaItem(
                                id = "reddit_img_${postId}_$idx",
                                downloadUrl = imgUrl,
                                previewUrl = imgUrl,
                                type = MediaType.IMAGE,
                                qualityLabel = "Original",
                                filename = "AnyDL_Reddit_${postId}_${idx + 1}.$extension"
                            )
                        )
                    }
                }

                if (mediaItems.isNotEmpty()) {
                    val finalSubreddit = extractedSubreddit?.let { if (it.startsWith("r/")) it else "r/$it" } ?: "r/reddit"
                    return Result.success(
                        PostMetadata(
                            id = postId,
                            platform = Platform.REDDIT,
                            originalUrl = canonicalUrl,
                            authorName = author,
                            authorHandle = if (author != "reddit_user") "u/$author" else finalSubreddit,
                            authorAvatarUrl = null,
                            caption = cleanTitle,
                            mediaItems = mediaItems
                        )
                    )
                }

                return Result.failure(Exception("Embed did not expose downloadable media items"))
            }
        } catch (e: Exception) {
            return Result.failure(e)
        }
    }

    /**
     * Strategy 2: Reddit RSS Protocol.
     */
    private fun extractViaRss(canonicalUrl: String, subreddit: String?, postId: String): Result<PostMetadata> {
        try {
            val rssUrl = if (!subreddit.isNullOrBlank()) {
                "https://www.reddit.com/r/$subreddit/comments/$postId/.rss"
            } else {
                "https://www.reddit.com/comments/$postId/.rss"
            }

            val request = Request.Builder()
                .url(rssUrl)
                .header("User-Agent", CRAWLER_UA)
                .header("Accept", "application/atom+xml,application/xml,text/xml")
                .build()

            NetworkClient.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return Result.failure(Exception("HTTP ${response.code}"))
                val xml = response.body?.string() ?: return Result.failure(Exception("Empty RSS body"))

                val titlePattern = Pattern.compile("<title>(.*?)</title>")
                val tMatcher = titlePattern.matcher(xml)
                // Skip feed title, get entry title
                var entryTitle: String? = null
                var count = 0
                while (tMatcher.find()) {
                    count++
                    if (count == 2) {
                        entryTitle = tMatcher.group(1)
                        break
                    }
                }
                val cleanTitle = entryTitle?.let { decodeHtml(it) } ?: "Reddit Post"

                val authorPattern = Pattern.compile("<author>\\s*<name>([^<]+)</name>")
                val aMatcher = authorPattern.matcher(xml)
                val author = if (aMatcher.find()) aMatcher.group(1)?.removePrefix("/u/") ?: "reddit_user" else "reddit_user"

                val mediaItems = mutableListOf<MediaItem>()

                // Look for direct media links in RSS content
                val mediaPattern = Pattern.compile("https?://(?:i\\.redd\\.it|v\\.redd\\.it|packaged-media\\.redd\\.it)/[^\\s\"'<>&]+")
                val mMatcher = mediaPattern.matcher(xml)
                val candidates = mutableListOf<String>()

                while (mMatcher.find()) {
                    val raw = cleanUrl(mMatcher.group())
                    if (!candidates.contains(raw)) {
                        candidates.add(raw)
                    }
                }

                for (idx in candidates.indices) {
                    val itemUrl = candidates[idx]
                    if (itemUrl.contains("v.redd.it") || itemUrl.contains(".mp4")) {
                        mediaItems.add(
                            MediaItem(
                                id = "reddit_vid_${postId}_$idx",
                                downloadUrl = itemUrl,
                                previewUrl = null,
                                type = MediaType.VIDEO,
                                qualityLabel = "HD Video",
                                filename = "AnyDL_Reddit_${postId}.mp4"
                            )
                        )
                    } else if (isImageExtension(itemUrl)) {
                        val ext = itemUrl.substringAfterLast(".", "jpg").substringBefore("?")
                        mediaItems.add(
                            MediaItem(
                                id = "reddit_img_${postId}_$idx",
                                downloadUrl = itemUrl,
                                previewUrl = itemUrl,
                                type = MediaType.IMAGE,
                                qualityLabel = "Original",
                                filename = "AnyDL_Reddit_${postId}_${idx + 1}.$ext"
                            )
                        )
                    }
                }

                if (mediaItems.isNotEmpty()) {
                    val finalSubreddit = subreddit?.let { "r/$it" } ?: "r/reddit"
                    return Result.success(
                        PostMetadata(
                            id = postId,
                            platform = Platform.REDDIT,
                            originalUrl = canonicalUrl,
                            authorName = author,
                            authorHandle = "u/$author",
                            authorAvatarUrl = null,
                            caption = cleanTitle,
                            mediaItems = mediaItems
                        )
                    )
                }

                return Result.failure(Exception("RSS contained no direct media"))
            }
        } catch (e: Exception) {
            return Result.failure(e)
        }
    }

    /**
     * Strategy 3: JSON API fallback.
     */
    private fun fetchAndParseJson(postUrl: String, identifier: String, cookieHeader: String?): Result<PostMetadata> {
        try {
            val cleanUrl = postUrl.substringBefore("?").trimEnd('/')
            val endpoint = "$cleanUrl/.json?raw_json=1"

            val requestBuilder = Request.Builder()
                .url(endpoint)
                .header("User-Agent", NetworkClient.USER_AGENT_DESKTOP)
                .header("Accept", "application/json")
                .apply { if (!cookieHeader.isNullOrBlank()) header("Cookie", cookieHeader) }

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

                val mediaItems = mutableListOf<MediaItem>()

                // Hosted Reddit Video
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
                                qualityLabel = quality,
                                filename = "AnyDL_Reddit_${identifier}.mp4"
                            )
                        )
                    } else if (hlsUrl.isNotBlank()) {
                        mediaItems.add(
                            MediaItem(
                                id = "reddit_vid_$identifier",
                                downloadUrl = hlsUrl,
                                previewUrl = if (thumbnail.isNotBlank() && thumbnail.startsWith("http")) thumbnail else null,
                                type = MediaType.VIDEO,
                                qualityLabel = quality,
                                filename = "AnyDL_Reddit_${identifier}.mp4"
                            )
                        )
                    }
                }

                // Reddit Image Gallery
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
                                        qualityLabel = "Original",
                                        filename = "AnyDL_Reddit_${identifier}_${i + 1}.jpg"
                                    )
                                )
                            }
                        }
                    }
                }

                // Single Image
                if (mediaItems.isEmpty()) {
                    val postUrlDest = cleanUrl(postData.optString("url"))
                    if (isImageExtension(postUrlDest)) {
                        mediaItems.add(
                            MediaItem(
                                id = "reddit_img_$identifier",
                                downloadUrl = postUrlDest,
                                previewUrl = postUrlDest,
                                type = MediaType.IMAGE,
                                qualityLabel = "Original",
                                filename = "AnyDL_Reddit_${identifier}.jpg"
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
                            authorName = author,
                            authorHandle = authorHandle,
                            authorAvatarUrl = if (thumbnail.isNotBlank() && thumbnail.startsWith("http")) thumbnail else null,
                            caption = title,
                            mediaItems = mediaItems
                        )
                    )
                }

                return Result.failure(Exception("No media found in Reddit JSON payload"))
            }
        } catch (e: Exception) {
            return Result.failure(e)
        }
    }

    /**
     * Strategy 5: HTML SSR & OpenGraph Fallback.
     */
    private fun fetchAndParseHtml(postUrl: String, identifier: String, cookieHeader: String?): Result<PostMetadata> {
        try {
            val requestBuilder = Request.Builder()
                .url(postUrl)
                .header("User-Agent", NetworkClient.USER_AGENT_DESKTOP)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .apply { if (!cookieHeader.isNullOrBlank()) header("Cookie", cookieHeader) }

            NetworkClient.client.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) return Result.failure(Exception("HTTP ${response.code}"))
                val html = response.body?.string() ?: return Result.failure(Exception("Empty body"))

                val ogVideoRegex = Regex("""<meta\s+(?:property="og:video(?::secure_url)?"\s+content="([^"]+)"|content="([^"]+)"\s+property="og:video(?::secure_url)?")""")
                val ogImageRegex = Regex("""<meta\s+(?:property="og:image(?::secure_url)?"\s+content="([^"]+)"|content="([^"]+)"\s+property="og:image(?::secure_url)?")""")
                val ogTitleRegex = Regex("""<meta\s+(?:property="og:title"\s+content="([^"]+)"|content="([^"]+)"\s+property="og:title")""")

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
                                qualityLabel = "HD Video",
                                filename = "AnyDL_Reddit_${identifier}.mp4"
                            )
                        )
                    } else if (ogImage != null) {
                        mediaList.add(
                            MediaItem(
                                id = "reddit_img_$identifier",
                                downloadUrl = ogImage,
                                previewUrl = ogImage,
                                type = MediaType.IMAGE,
                                qualityLabel = "Original",
                                filename = "AnyDL_Reddit_${identifier}.jpg"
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
                            caption = title,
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

    private fun parseSubredditAndId(url: String): Pair<String?, String?> {
        val pattern = Pattern.compile("reddit\\.com/(?:r/([a-zA-Z0-9_]+)/)?(?:comments|gallery)/([a-zA-Z0-9]+)")
        val matcher = pattern.matcher(url)
        if (matcher.find()) {
            val sub = matcher.group(1)
            val id = matcher.group(2)
            return Pair(sub, id)
        }

        val shortPattern = Pattern.compile("redd\\.it/([a-zA-Z0-9]+)")
        val shortMatcher = shortPattern.matcher(url)
        if (shortMatcher.find()) {
            return Pair(null, shortMatcher.group(1))
        }

        return Pair(null, null)
    }

    private fun isImageExtension(url: String): Boolean {
        val clean = url.substringBefore("?").lowercase()
        return clean.endsWith(".jpg") ||
                clean.endsWith(".jpeg") ||
                clean.endsWith(".png") ||
                clean.endsWith(".webp") ||
                clean.endsWith(".gif")
    }

    private fun cleanUrl(raw: String): String {
        return raw.replace("\\/", "/")
            .replace("&amp;", "&")
            .replace("\\u0026", "&")
            .replace("\\u0025", "%")
            .replace("&quot;", "")
            .replace("\"", "")
            .replace("'", "")
            .trim()
            .trimEnd('\\')
    }

    private fun decodeHtml(text: String): String {
        return HtmlEntityDecoder.decode(text)
    }
}
