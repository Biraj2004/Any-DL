package com.anydl.app.data.extractor

import com.anydl.app.core.model.MediaItem
import com.anydl.app.core.model.MediaType
import com.anydl.app.core.model.Platform
import com.anydl.app.core.model.PostMetadata
import com.anydl.app.core.network.NetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.Request
import org.json.JSONObject
import java.util.regex.Matcher
import java.util.regex.Pattern

class InstagramExtractor : MediaExtractor {

    override val supportedPlatform: Platform = Platform.INSTAGRAM

    override suspend fun extract(url: String, cookieHeader: String?): Result<PostMetadata> = withContext(Dispatchers.IO) {
        val shortcode = PlatformClassifier.extractShortcodeOrId(url, Platform.INSTAGRAM)
            ?: return@withContext Result.failure(IllegalArgumentException("Could not extract Instagram shortcode from: $url"))

        val canonicalUrl = "https://www.instagram.com/reel/$shortcode/"

        // Strategy 1: Meta Crawler SSR Extraction (Bypasses login gates, direct progressive CDN MP4s)
        val crawlerResult = extractViaCrawlerSsr(shortcode, canonicalUrl)
        if (crawlerResult.isSuccess) {
            return@withContext crawlerResult
        }

        // Strategy 2: Modern Polaris Logged-Out GraphQL Query
        val polarisResult = extractViaPolarisGraphQl(shortcode, canonicalUrl)
        if (polarisResult.isSuccess) {
            return@withContext polarisResult
        }

        // Strategy 3: Instagram Private API Media Info Fallback
        val apiResult = extractViaMediaInfoApi(shortcode, canonicalUrl)
        if (apiResult.isSuccess) {
            return@withContext apiResult
        }

        // Strategy 4: Standard Web Info GraphQL (with cookies if available)
        val webInfoResult = extractViaWebInfoGraphQl(shortcode, canonicalUrl, cookieHeader)
        if (webInfoResult.isSuccess) {
            return@withContext webInfoResult
        }

        return@withContext Result.failure(
            Exception("Failed to extract Instagram media. Post may be private or deleted.")
        )
    }

    /**
     * Strategy 1: Meta crawler SSR extraction.
     * Meta serves server-side rendered HTML containing progressive MP4 CDN URLs and OpenGraph tags
     * without requiring cookies or authentication.
     */
    private fun extractViaCrawlerSsr(shortcode: String, canonicalUrl: String): Result<PostMetadata> {
        try {
            val request = Request.Builder()
                .url(canonicalUrl)
                .header("User-Agent", "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)")
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "en-US,en;q=0.9")
                .build()

            NetworkClient.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return Result.failure(Exception("HTTP ${response.code}"))
                val html = response.body?.string() ?: return Result.failure(Exception("Empty HTML"))

                // 1. Extract og:title and og:image
                val titlePattern = Pattern.compile("<meta[^>]+property=\"og:title\"[^>]+content=\"([^\"]+)\"")
                val titleMatcher = titlePattern.matcher(html)
                val rawTitle = if (titleMatcher.find()) titleMatcher.group(1) else "Instagram Reel"
                val cleanTitle = unescapeHtml(rawTitle)

                val imagePattern = Pattern.compile("<meta[^>]+property=\"og:image\"[^>]+content=\"([^\"]+)\"")
                val imageMatcher = imagePattern.matcher(html)
                val rawImageUrl = if (imageMatcher.find()) imageMatcher.group(1) else null
                val cleanImageUrl = rawImageUrl?.let { unescapeHtml(it) }

                // Author name extraction: e.g. "Author on Instagram: \"Caption\""
                val author = if (cleanTitle.contains(" on Instagram:")) {
                    cleanTitle.substringBefore(" on Instagram:").trim()
                } else {
                    cleanTitle.substringBefore(":").trim()
                }

                val caption = if (cleanTitle.contains(": \"")) {
                    cleanTitle.substringAfter(": \"").substringBeforeLast("\"")
                } else {
                    cleanTitle
                }

                // 2. Extract Progressive MP4 CDN streams
                // Permissive regex matching JSON-escaped slashes and query strings
                val mp4Pattern = Pattern.compile("""https?:(?:\\/|/){2}[^"'\\s<>]+?\.mp4(?:\?[^"'\\s<>]*)?""")
                val mp4Matcher = mp4Pattern.matcher(html)
                val candidateMp4s = mutableListOf<String>()

                while (mp4Matcher.find()) {
                    val rawMatch = mp4Matcher.group()
                    val cleaned = cleanEscapedUrl(rawMatch)
                    if ((cleaned.contains("fbcdn.net") || cleaned.contains("cdninstagram.com")) && !candidateMp4s.contains(cleaned)) {
                        candidateMp4s.add(cleaned)
                    }
                }

                val mediaItems = mutableListOf<MediaItem>()

                if (candidateMp4s.isNotEmpty()) {
                    // Prioritize progressive streams (audio + video combined)
                    // Progressive stream contains 'xpv_progressive' or the base64 vencode_tag
                    val bestVideoUrl = candidateMp4s.firstOrNull {
                        it.contains("xpv_progressive") || it.contains("eyJ2ZW5jb2RlX3RhZyI6Inhwdl9wcm9ncmVzc2l2ZS")
                    } ?: candidateMp4s.firstOrNull {
                        it.contains("720")
                    } ?: candidateMp4s.firstOrNull {
                        it.contains("dash_baseline_1")
                    } ?: candidateMp4s.first()

                    mediaItems.add(
                        MediaItem(
                            id = "ig_video_${shortcode}",
                            downloadUrl = bestVideoUrl,
                            previewUrl = cleanImageUrl,
                            type = MediaType.VIDEO,
                            qualityLabel = "720p HD",
                            filename = "AnyDL_Instagram_${shortcode}.mp4"
                        )
                    )
                } else if (cleanImageUrl != null) {
                    // Photo post
                    mediaItems.add(
                        MediaItem(
                            id = "ig_img_${shortcode}",
                            downloadUrl = cleanImageUrl,
                            previewUrl = cleanImageUrl,
                            type = MediaType.IMAGE,
                            qualityLabel = "High Resolution",
                            filename = "AnyDL_Instagram_${shortcode}.jpg"
                        )
                    )
                }

                // Check for Carousel Multi-Items embedded in JSON
                val carouselItems = extractCarouselItemsFromHtml(html, shortcode)
                if (carouselItems.size > 1) {
                    mediaItems.clear()
                    mediaItems.addAll(carouselItems)
                }

                if (mediaItems.isNotEmpty()) {
                    return Result.success(
                        PostMetadata(
                            id = shortcode,
                            platform = Platform.INSTAGRAM,
                            originalUrl = canonicalUrl,
                            authorName = author,
                            authorHandle = author,
                            authorAvatarUrl = cleanImageUrl,
                            caption = caption,
                            mediaItems = mediaItems
                        )
                    )
                }

                return Result.failure(Exception("No media streams located in SSR response"))
            }
        } catch (e: Exception) {
            return Result.failure(e)
        }
    }

    /**
     * Strategy 2: Modern Polaris Logged-Out GraphQL Query
     * doc_id: 27130156389949648 with media_id decoded from base64url shortcode
     */
    private fun extractViaPolarisGraphQl(shortcode: String, canonicalUrl: String): Result<PostMetadata> {
        try {
            val mediaId = shortcodeToMediaId(shortcode)
            if (mediaId <= 0) return Result.failure(Exception("Invalid media id"))

            val endpoint = "https://www.instagram.com/api/graphql"
            val formBody = FormBody.Builder()
                .add("doc_id", "27130156389949648")
                .add("variables", JSONObject().put("media_id", mediaId.toString()).toString())
                .add("fb_api_caller_class", "RelayModern")
                .add("fb_api_req_friendly_name", "PolarisLoggedOutDesktopWWWPostRootContentQuery")
                .add("server_timestamps", "true")
                .build()

            val request = Request.Builder()
                .url(endpoint)
                .post(formBody)
                .header("User-Agent", NetworkClient.USER_AGENT_DESKTOP)
                .header("X-IG-App-ID", "936619743392459")
                .header("X-ASBD-ID", "359341")
                .header("X-FB-Friendly-Name", "PolarisLoggedOutDesktopWWWPostRootContentQuery")
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Referer", canonicalUrl)
                .build()

            NetworkClient.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return Result.failure(Exception("HTTP ${response.code}"))
                val responseBody = response.body?.string() ?: return Result.failure(Exception("Empty body"))

                if (responseBody.startsWith("<!DOCTYPE")) {
                    return Result.failure(Exception("Redirected to login page"))
                }

                val json = JSONObject(responseBody)
                val data = json.optJSONObject("data") ?: return Result.failure(Exception("Missing data"))
                val polarisMedia = data.optJSONObject("xig_polaris_media") ?: return Result.failure(Exception("Missing polaris_media"))
                val info = polarisMedia.optJSONObject("if_not_gated_logged_out") ?: return Result.failure(Exception("Content gated"))

                val mediaItems = mutableListOf<MediaItem>()
                val videoVersions = info.optJSONArray("video_versions")
                if (videoVersions != null && videoVersions.length() > 0) {
                    val bestVideo = videoVersions.getJSONObject(0)
                    mediaItems.add(
                        MediaItem(
                            id = "ig_video_${shortcode}",
                            downloadUrl = bestVideo.getString("url"),
                            previewUrl = info.optJSONObject("image_versions2")?.optJSONArray("candidates")?.optJSONObject(0)?.optString("url"),
                            type = MediaType.VIDEO,
                            qualityLabel = "${bestVideo.optInt("width", 720)}p",
                            filename = "AnyDL_Instagram_${shortcode}.mp4"
                        )
                    )
                }

                if (mediaItems.isNotEmpty()) {
                    val owner = info.optJSONObject("owner")
                    return Result.success(
                        PostMetadata(
                            id = shortcode,
                            platform = Platform.INSTAGRAM,
                            originalUrl = canonicalUrl,
                            authorName = owner?.optString("full_name") ?: owner?.optString("username") ?: "Instagram User",
                            authorHandle = owner?.optString("username") ?: "",
                            authorAvatarUrl = owner?.optString("profile_pic_url"),
                            caption = info.optJSONObject("caption")?.optString("text") ?: "",
                            mediaItems = mediaItems
                        )
                    )
                }

                return Result.failure(Exception("Polaris response contained no items"))
            }
        } catch (e: Exception) {
            return Result.failure(e)
        }
    }

    /**
     * Strategy 3: Instagram Private API Media Info
     */
    private fun extractViaMediaInfoApi(shortcode: String, canonicalUrl: String): Result<PostMetadata> {
        try {
            val mediaId = shortcodeToMediaId(shortcode)
            if (mediaId <= 0) return Result.failure(Exception("Invalid media id"))

            val url = "https://i.instagram.com/api/v1/media/$mediaId/info/"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Instagram 319.0.0.38.107 Android (33/13; 420dpi; 1080x2400; Xiaomi; M2101K6G; sweet; qcom; en_US; 571408101)")
                .header("Accept-Language", "en-US")
                .header("X-IG-App-ID", "936619743392459")
                .build()

            NetworkClient.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return Result.failure(Exception("HTTP ${response.code}"))
                val body = response.body?.string() ?: return Result.failure(Exception("Empty body"))
                val json = JSONObject(body)
                val items = json.optJSONArray("items") ?: return Result.failure(Exception("No items"))
                if (items.length() == 0) return Result.failure(Exception("Items empty"))

                val item = items.getJSONObject(0)
                val mediaItems = mutableListOf<MediaItem>()

                val videoVersions = item.optJSONArray("video_versions")
                if (videoVersions != null && videoVersions.length() > 0) {
                    val bestVideo = videoVersions.getJSONObject(0)
                    val previewUrl = item.optJSONObject("image_versions2")?.optJSONArray("candidates")?.optJSONObject(0)?.optString("url")
                    mediaItems.add(
                        MediaItem(
                            id = "ig_video_${shortcode}",
                            downloadUrl = bestVideo.getString("url"),
                            previewUrl = previewUrl,
                            type = MediaType.VIDEO,
                            qualityLabel = "${bestVideo.optInt("width", 720)}p",
                            filename = "AnyDL_Instagram_${shortcode}.mp4"
                        )
                    )
                }

                if (mediaItems.isNotEmpty()) {
                    val user = item.optJSONObject("user")
                    return Result.success(
                        PostMetadata(
                            id = shortcode,
                            platform = Platform.INSTAGRAM,
                            originalUrl = canonicalUrl,
                            authorName = user?.optString("full_name") ?: user?.optString("username") ?: "Instagram User",
                            authorHandle = user?.optString("username") ?: "",
                            authorAvatarUrl = user?.optString("profile_pic_url"),
                            caption = item.optJSONObject("caption")?.optString("text") ?: "",
                            mediaItems = mediaItems
                        )
                    )
                }
                return Result.failure(Exception("No media extracted from API"))
            }
        } catch (e: Exception) {
            return Result.failure(e)
        }
    }

    /**
     * Strategy 4: Legacy web_info endpoint
     */
    private fun extractViaWebInfoGraphQl(shortcode: String, canonicalUrl: String, cookieHeader: String?): Result<PostMetadata> {
        try {
            val endpoint = "https://www.instagram.com/api/graphql"
            val formBody = FormBody.Builder()
                .add("doc_id", "10015384948178061")
                .add("variables", JSONObject().put("shortcode", shortcode).toString())
                .build()

            val requestBuilder = Request.Builder()
                .url(endpoint)
                .post(formBody)
                .header("User-Agent", NetworkClient.USER_AGENT_DESKTOP)
                .header("X-IG-App-ID", "936619743392459")
                .header("X-ASBD-ID", "129477")
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Referer", canonicalUrl)

            if (!cookieHeader.isNullOrBlank()) {
                requestBuilder.header("Cookie", cookieHeader)
            }

            NetworkClient.client.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) return Result.failure(Exception("HTTP ${response.code}"))
                val responseBody = response.body?.string() ?: return Result.failure(Exception("Empty body"))
                if (responseBody.startsWith("<!DOCTYPE")) return Result.failure(Exception("Login redirect"))

                val rootJson = JSONObject(responseBody)
                val data = rootJson.optJSONObject("data") ?: return Result.failure(Exception("No data"))
                val media = data.optJSONObject("xdt_api__v1__media__shortcode__web_info") ?: return Result.failure(Exception("Media not found"))

                val mediaItems = mutableListOf<MediaItem>()
                val videoVersions = media.optJSONArray("video_versions")
                if (videoVersions != null && videoVersions.length() > 0) {
                    val best = videoVersions.getJSONObject(0)
                    mediaItems.add(
                        MediaItem(
                            id = "ig_video_${shortcode}",
                            downloadUrl = best.getString("url"),
                            previewUrl = media.optJSONObject("image_versions2")?.optJSONArray("candidates")?.optJSONObject(0)?.optString("url"),
                            type = MediaType.VIDEO,
                            qualityLabel = "${best.optInt("width", 720)}p",
                            filename = "AnyDL_Instagram_${shortcode}.mp4"
                        )
                    )
                }

                if (mediaItems.isNotEmpty()) {
                    val owner = media.optJSONObject("owner")
                    return Result.success(
                        PostMetadata(
                            id = shortcode,
                            platform = Platform.INSTAGRAM,
                            originalUrl = canonicalUrl,
                            authorName = owner?.optString("full_name") ?: owner?.optString("username") ?: "Instagram User",
                            authorHandle = owner?.optString("username") ?: "",
                            caption = media.optJSONObject("caption")?.optString("text") ?: "",
                            mediaItems = mediaItems
                        )
                    )
                }
                return Result.failure(Exception("Empty web_info"))
            }
        } catch (e: Exception) {
            return Result.failure(e)
        }
    }

    private fun extractCarouselItemsFromHtml(html: String, shortcode: String): List<MediaItem> {
        val items = mutableListOf<MediaItem>()
        try {
            // Find display_url and video_url occurrences in embedded JSON
            val displayPattern = Pattern.compile(""""display_url":"([^"]+)"""")
            val displayMatcher = displayPattern.matcher(html)
            var index = 1
            val seenUrls = mutableSetOf<String>()

            while (displayMatcher.find() && items.size < 10) {
                val rawUrl = displayMatcher.group(1) ?: continue
                val url = cleanEscapedUrl(rawUrl)
                if (seenUrls.add(url)) {
                    items.add(
                        MediaItem(
                            id = "ig_carousel_${shortcode}_${index}",
                            downloadUrl = url,
                            previewUrl = url,
                            type = MediaType.IMAGE,
                            qualityLabel = "Slide $index",
                            filename = "AnyDL_Instagram_${shortcode}_${index}.jpg"
                        )
                    )
                    index++
                }
            }
        } catch (_: Exception) {}
        return items
    }

    private fun cleanEscapedUrl(raw: String): String {
        var u = raw.replace("\\/", "/")
            .replace("\\u0026", "&")
            .replace("&amp;", "&")
            .replace("\\u0025", "%")

        for (tag in listOf("<", "\\u003C", "\\u003c", "&lt;")) {
            val idx = u.indexOf(tag)
            if (idx != -1) {
                u = u.substring(0, idx)
            }
        }
        return u.trimEnd('\\', '"', '\'')
    }

    private fun shortcodeToMediaId(shortcode: String): Long {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
        var id = 0L
        for (ch in shortcode) {
            val idx = alphabet.indexOf(ch)
            if (idx < 0) return -1L
            id = id * 64 + idx
        }
        return id
    }

    private fun unescapeHtml(input: String): String {
        var out = input
            .replace("&quot;", "\"")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&#x27;", "'")
            .replace("&#39;", "'")

        try {
            val hexPattern = Pattern.compile("&#x([0-9a-fA-F]+);")
            val matcher = hexPattern.matcher(out)
            val sb = StringBuffer()
            while (matcher.find()) {
                val hex = matcher.group(1) ?: continue
                val code = hex.toInt(16)
                matcher.appendReplacement(sb, Matcher.quoteReplacement(String(Character.toChars(code))))
            }
            matcher.appendTail(sb)
            out = sb.toString()
        } catch (_: Exception) {}

        return out
    }
}
