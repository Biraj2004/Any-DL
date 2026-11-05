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
import org.json.JSONObject

class TwitterXExtractor : MediaExtractor {

    override val supportedPlatform: Platform = Platform.TWITTER_X

    override suspend fun extract(url: String, cookieHeader: String?): Result<PostMetadata> = withContext(Dispatchers.IO) {
        var resolvedUrl = url.trim()
        var tweetId = PlatformClassifier.extractShortcodeOrId(resolvedUrl, Platform.TWITTER_X)

        if (tweetId == null || resolvedUrl.contains("t.co/")) {
            resolvedUrl = resolveRedirect(resolvedUrl)
            tweetId = PlatformClassifier.extractShortcodeOrId(resolvedUrl, Platform.TWITTER_X)
        }

        if (tweetId == null) {
            return@withContext Result.failure(IllegalArgumentException("Could not extract Tweet ID from: $url"))
        }

        // Strategy 1: High-Speed Syndication CDN API with calculated token
        val syndicationResult = extractViaSyndication(tweetId, resolvedUrl)
        if (syndicationResult.isSuccess) {
            return@withContext syndicationResult
        }

        // Strategy 2: Structured JSON Fallback API (FxTwitter)
        val fxResult = extractViaFxTwitter(tweetId, resolvedUrl)
        if (fxResult.isSuccess) {
            return@withContext fxResult
        }

        // Strategy 3: OpenGraph SSR Fallback
        val ogResult = extractViaOpenGraph(resolvedUrl, tweetId)
        if (ogResult.isSuccess) {
            return@withContext ogResult
        }

        return@withContext Result.failure(Exception("Failed to extract media from X/Twitter post. The post may be deleted or private."))
    }

    private fun resolveRedirect(rawUrl: String): String {
        return try {
            val req = Request.Builder()
                .url(rawUrl)
                .header("User-Agent", NetworkClient.USER_AGENT_DESKTOP)
                .build()
            NetworkClient.client.newCall(req).execute().use { response ->
                response.request.url.toString()
            }
        } catch (_: Exception) {
            rawUrl
        }
    }

    private fun calculateSyndicationToken(id: String): String {
        return try {
            val num = id.toDoubleOrNull() ?: return "x"
            val n = (num / 1e15) * Math.PI
            val chars = "0123456789abcdefghijklmnopqrstuvwxyz"
            val sb = StringBuilder()
            var intPart = n.toLong()
            var fracPart = n - intPart
            if (intPart > 0) {
                val intChars = mutableListOf<Char>()
                var temp = intPart
                while (temp > 0) {
                    intChars.add(chars[(temp % 36).toInt()])
                    temp /= 36
                }
                intChars.reverse()
                for (c in intChars) if (c != '0') sb.append(c)
            }
            for (i in 0 until 12) {
                fracPart *= 36
                val digit = fracPart.toInt()
                if (digit in chars.indices) {
                    val c = chars[digit]
                    if (c != '0') sb.append(c)
                }
                fracPart -= digit
            }
            val token = sb.toString()
            if (token.isNotBlank()) token else "x"
        } catch (_: Exception) {
            "x"
        }
    }

    private fun decodeHtml(text: String): String {
        return try {
            HtmlCompat.fromHtml(text, HtmlCompat.FROM_HTML_MODE_LEGACY).toString().trim()
        } catch (_: Exception) {
            text.trim()
        }
    }

    private fun extractViaSyndication(tweetId: String, originalUrl: String): Result<PostMetadata> {
        try {
            val token = calculateSyndicationToken(tweetId)
            val endpoint = "https://cdn.syndication.twimg.com/tweet-result?id=$tweetId&lang=en&token=$token"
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
                val rawText = json.optString("text", "")
                val text = decodeHtml(rawText)
                val user = json.optJSONObject("user")
                val authorName = decodeHtml(user?.optString("name", "X User") ?: "X User")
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
                                        previewUrl = previewUrl.ifBlank { null },
                                        type = MediaType.VIDEO,
                                        qualityLabel = if (highestBitrate > 1_000_000) "1080p HD" else "720p HD"
                                    )
                                )
                            }
                        } else if (typeStr == "photo") {
                            val base = previewUrl.substringBefore("?")
                            val ext = if (base.endsWith(".png", ignoreCase = true)) "png" else "jpg"
                            val origUrl = "$base?format=$ext&name=orig"
                            mediaList.add(
                                MediaItem(
                                    id = "${tweetId}_photo_$i",
                                    downloadUrl = origUrl,
                                    previewUrl = previewUrl.ifBlank { null },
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

    private fun extractViaFxTwitter(tweetId: String, originalUrl: String): Result<PostMetadata> {
        try {
            val endpoint = "https://api.fxtwitter.com/i/status/$tweetId"
            val request = Request.Builder()
                .url(endpoint)
                .header("User-Agent", NetworkClient.USER_AGENT_DESKTOP)
                .header("Accept", "application/json")
                .build()

            NetworkClient.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return Result.failure(Exception("HTTP ${response.code}"))
                val body = response.body?.string() ?: return Result.failure(Exception("Empty body"))

                val json = JSONObject(body)
                val tweet = json.optJSONObject("tweet") ?: return Result.failure(Exception("No tweet in response"))
                val text = decodeHtml(tweet.optString("text", ""))
                val author = tweet.optJSONObject("author")
                val authorName = decodeHtml(author?.optString("name", "X User") ?: "X User")
                val authorHandle = author?.optString("screen_name", "") ?: ""
                val authorAvatar = author?.optString("avatar_url")

                val media = tweet.optJSONObject("media")
                val mediaList = mutableListOf<MediaItem>()

                val videos = media?.optJSONArray("videos")
                if (videos != null && videos.length() > 0) {
                    for (i in 0 until videos.length()) {
                        val vidObj = videos.getJSONObject(i)
                        val vUrl = vidObj.optString("url")
                        val thumb = vidObj.optString("thumbnail_url")
                        if (vUrl.isNotBlank()) {
                            mediaList.add(
                                MediaItem(
                                    id = "${tweetId}_video_$i",
                                    downloadUrl = vUrl,
                                    previewUrl = thumb.ifBlank { null },
                                    type = MediaType.VIDEO,
                                    qualityLabel = "HD Video"
                                )
                            )
                        }
                    }
                }

                val photos = media?.optJSONArray("photos")
                if (photos != null && photos.length() > 0) {
                    for (i in 0 until photos.length()) {
                        val photoObj = photos.getJSONObject(i)
                        val pUrl = photoObj.optString("url")
                        if (pUrl.isNotBlank()) {
                            val base = pUrl.substringBefore("?")
                            val ext = if (base.endsWith(".png", ignoreCase = true)) "png" else "jpg"
                            val origUrl = "$base?format=$ext&name=orig"
                            mediaList.add(
                                MediaItem(
                                    id = "${tweetId}_photo_$i",
                                    downloadUrl = origUrl,
                                    previewUrl = pUrl,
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

                return Result.failure(Exception("No media in Tweet via fallback"))
            }
        } catch (e: Exception) {
            return Result.failure(e)
        }
    }

    private fun extractViaOpenGraph(originalUrl: String, tweetId: String): Result<PostMetadata> {
        try {
            val fixupUrl = originalUrl
                .replace("twitter.com", "vxtwitter.com")
                .replace("x.com", "vxtwitter.com")

            val request = Request.Builder()
                .url(fixupUrl)
                .header("User-Agent", "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)")
                .build()

            NetworkClient.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return Result.failure(Exception("HTTP ${response.code}"))
                val html = response.body?.string() ?: return Result.failure(Exception("Empty body"))

                val videoRegex = Regex("""<meta\s+(?:property="og:video(?::secure_url)?"\s+content="([^"]+)"|content="([^"]+)"\s+property="og:video(?::secure_url)?")""")
                val imageRegex = Regex("""<meta\s+(?:property="og:image(?::secure_url)?"\s+content="([^"]+)"|content="([^"]+)"\s+property="og:image(?::secure_url)?")""")
                val descRegex = Regex("""<meta\s+(?:property="og:description"\s+content="([^"]+)"|content="([^"]+)"\s+property="og:description")""")

                val videoMatch = videoRegex.find(html)
                val videoUrl = videoMatch?.groupValues?.getOrNull(1)?.ifBlank { null } ?: videoMatch?.groupValues?.getOrNull(2)

                val imageMatch = imageRegex.find(html)
                val imageUrl = imageMatch?.groupValues?.getOrNull(1)?.ifBlank { null } ?: imageMatch?.groupValues?.getOrNull(2)

                val descMatch = descRegex.find(html)
                val description = descMatch?.groupValues?.getOrNull(1)?.ifBlank { null } ?: descMatch?.groupValues?.getOrNull(2) ?: ""

                if (videoUrl != null || imageUrl != null) {
                    val items = mutableListOf<MediaItem>()
                    if (videoUrl != null) {
                        items.add(
                            MediaItem(
                                id = "${tweetId}_video_0",
                                downloadUrl = videoUrl,
                                previewUrl = imageUrl,
                                type = MediaType.VIDEO,
                                qualityLabel = "HD Video"
                            )
                        )
                    } else if (imageUrl != null) {
                        items.add(
                            MediaItem(
                                id = "${tweetId}_photo_0",
                                downloadUrl = imageUrl,
                                previewUrl = imageUrl,
                                type = MediaType.IMAGE,
                                qualityLabel = "Original"
                            )
                        )
                    }

                    return Result.success(
                        PostMetadata(
                            id = tweetId,
                            platform = Platform.TWITTER_X,
                            originalUrl = originalUrl,
                            authorName = "X User",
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
