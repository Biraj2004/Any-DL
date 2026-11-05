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

class TwitterXExtractor : MediaExtractor {

    override val supportedPlatform: Platform = Platform.TWITTER_X

    override suspend fun extract(url: String, cookieHeader: String?): Result<PostMetadata> = withContext(Dispatchers.IO) {
        val tweetId = PlatformClassifier.extractShortcodeOrId(url, Platform.TWITTER_X)
            ?: return@withContext Result.failure(IllegalArgumentException("Could not extract Tweet ID from: $url"))

        // Strategy 1: High-Speed Syndication CDN API
        val syndicationResult = extractViaSyndication(tweetId, url)
        if (syndicationResult.isSuccess) {
            return@withContext syndicationResult
        }

        // Strategy 2: OpenGraph fallback
        val ogResult = extractViaOpenGraph(url)
        if (ogResult.isSuccess) {
            return@withContext ogResult
        }

        return@withContext Result.failure(Exception("Failed to extract media from X/Twitter post."))
    }

    private fun extractViaSyndication(tweetId: String, originalUrl: String): Result<PostMetadata> {
        try {
            val endpoint = "https://cdn.syndication.twimg.com/tweet-result?id=$tweetId&lang=en"
            val request = Request.Builder()
                .url(endpoint)
                .header("User-Agent", NetworkClient.USER_AGENT_DESKTOP)
                .header("Accept", "application/json")
                .header("Referer", "https://platform.twitter.com/")
                .build()

            NetworkClient.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return Result.failure(Exception("HTTP ${response.code}"))
                val body = response.body?.string() ?: return Result.failure(Exception("Empty body"))

                val json = JSONObject(body)
                val text = json.optString("text", "")
                val user = json.optJSONObject("user")
                val authorName = user?.optString("name", "X User") ?: "X User"
                val authorHandle = user?.optString("screen_name", "") ?: ""
                val authorAvatar = user?.optString("profile_image_url_https")

                val mediaDetails = json.optJSONArray("mediaDetails")
                val mediaList = mutableListOf<MediaItem>()

                if (mediaDetails != null && mediaDetails.length() > 0) {
                    for (i in 0 until mediaDetails.length()) {
                        val item = mediaDetails.getJSONObject(i)
                        val typeStr = item.optString("type")
                        val previewUrl = item.optString("media_url_https")

                        if (typeStr == "video" || typeStr == "animated_gif") {
                            val videoInfo = item.optJSONObject("video_info")
                            val variants = videoInfo?.optJSONArray("variants")
                            var bestUrl: String? = null
                            var highestBitrate = -1

                            if (variants != null) {
                                for (v in 0 until variants.length()) {
                                    val variant = variants.getJSONObject(v)
                                    val contentType = variant.optString("content_type")
                                    val bitrate = variant.optInt("bitrate", 0)
                                    val vUrl = variant.optString("url")

                                    if (contentType == "video/mp4" && bitrate > highestBitrate) {
                                        highestBitrate = bitrate
                                        bestUrl = vUrl
                                    }
                                }
                            }

                            if (bestUrl != null) {
                                mediaList.add(
                                    MediaItem(
                                        id = "${tweetId}_video_$i",
                                        downloadUrl = bestUrl,
                                        previewUrl = previewUrl,
                                        type = MediaType.VIDEO,
                                        qualityLabel = if (highestBitrate > 1_000_000) "1080p HD" else "720p HD"
                                    )
                                )
                            }
                        } else if (typeStr == "photo") {
                            // Extract highest resolution original image
                            val origUrl = "${previewUrl.substringBefore("?")}?format=jpg&name=orig"
                            mediaList.add(
                                MediaItem(
                                    id = "${tweetId}_photo_$i",
                                    downloadUrl = origUrl,
                                    previewUrl = previewUrl,
                                    type = MediaType.IMAGE,
                                    qualityLabel = "Original"
                                )
                            )
                        }
                    }
                }

                if (mediaList.isNotEmpty()) {
                    return Result.success(
                        PostMetadata(
                            id = tweetId,
                            platform = Platform.TWITTER_X,
                            originalUrl = originalUrl,
                            authorName = authorName,
                            authorHandle = authorHandle,
                            authorAvatarUrl = authorAvatar,
                            caption = text,
                            mediaItems = mediaList
                        )
                    )
                }

                return Result.failure(Exception("No downloadable media in Tweet"))
            }
        } catch (e: Exception) {
            return Result.failure(e)
        }
    }

    private fun extractViaOpenGraph(originalUrl: String): Result<PostMetadata> {
        try {
            // Use vx/fixup twitter embed redirect for clean metadata
            val fixupUrl = originalUrl
                .replace("twitter.com", "vxtwitter.com")
                .replace("x.com", "vxtwitter.com")

            val request = Request.Builder()
                .url(fixupUrl)
                .header("User-Agent", "facebookexternalhit/1.1")
                .build()

            NetworkClient.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return Result.failure(Exception("HTTP ${response.code}"))
                val html = response.body?.string() ?: return Result.failure(Exception("Empty body"))

                val videoRegex = Regex("""<meta\s+property="og:video"\s+content="([^"]+)"""")
                val imageRegex = Regex("""<meta\s+property="og:image"\s+content="([^"]+)"""")
                val descRegex = Regex("""<meta\s+property="og:description"\s+content="([^"]+)"""")

                val videoUrl = videoRegex.find(html)?.groupValues?.get(1)
                val imageUrl = imageRegex.find(html)?.groupValues?.get(1)
                val description = descRegex.find(html)?.groupValues?.get(1) ?: ""

                if (videoUrl != null || imageUrl != null) {
                    val items = mutableListOf<MediaItem>()
                    if (videoUrl != null) {
                        items.add(
                            MediaItem(
                                id = "x_vid_${System.currentTimeMillis()}",
                                downloadUrl = videoUrl,
                                previewUrl = imageUrl,
                                type = MediaType.VIDEO,
                                qualityLabel = "HD"
                            )
                        )
                    } else if (imageUrl != null) {
                        items.add(
                            MediaItem(
                                id = "x_img_${System.currentTimeMillis()}",
                                downloadUrl = imageUrl,
                                previewUrl = imageUrl,
                                type = MediaType.IMAGE,
                                qualityLabel = "Original"
                            )
                        )
                    }

                    return Result.success(
                        PostMetadata(
                            id = "x_${System.currentTimeMillis()}",
                            platform = Platform.TWITTER_X,
                            originalUrl = originalUrl,
                            authorName = "X Post",
                            authorHandle = "x",
                            caption = description,
                            mediaItems = items
                        )
                    )
                }

                return Result.failure(Exception("No media in OpenGraph tags"))
            }
        } catch (e: Exception) {
            return Result.failure(e)
        }
    }
}

