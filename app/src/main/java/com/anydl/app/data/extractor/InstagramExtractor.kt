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
import org.json.JSONArray
import org.json.JSONObject
import java.util.regex.Matcher
import java.util.regex.Pattern

class InstagramExtractor : MediaExtractor {

    override val supportedPlatform: Platform = Platform.INSTAGRAM

    companion object {
        private const val CRAWLER_UA = "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)"
        private const val GOOGLEBOT_UA = "Mozilla/5.0 (compatible; Googlebot/2.1; +http://www.google.com/bot.html)"
        private const val IPHONE_UA = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Mobile/15E148 Safari/604.1"
    }

    override suspend fun extract(url: String, cookieHeader: String?): Result<PostMetadata> = withContext(Dispatchers.IO) {
        var shortcode = PlatformClassifier.extractShortcodeOrId(url, Platform.INSTAGRAM)
        var resolvedUrl = url

        // Fast redirect resolution if URL is an obscured or share link
        if (shortcode == null && (url.contains("instagram.com") || url.contains("instagr.am"))) {
            try {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", NetworkClient.USER_AGENT_DESKTOP)
                    .build()
                NetworkClient.client.newCall(req).execute().use { resp ->
                    val finalUrl = resp.request.url.toString()
                    shortcode = PlatformClassifier.extractShortcodeOrId(finalUrl, Platform.INSTAGRAM)
                    if (shortcode != null) {
                        resolvedUrl = finalUrl
                    }
                }
            } catch (_: Exception) {}
        }

        val finalCode = shortcode
            ?: return@withContext Result.failure(IllegalArgumentException("Could not extract Instagram shortcode from: $url"))

        val targetEndpoints = if (resolvedUrl.contains("/p/")) {
            listOf(
                "https://www.instagram.com/p/$finalCode/",
                "https://www.instagram.com/reel/$finalCode/"
            )
        } else {
            listOf(
                "https://www.instagram.com/reel/$finalCode/",
                "https://www.instagram.com/p/$finalCode/"
            )
        }

        // Strategy 1: Meta Crawler SSR Extraction with User-Agent Fallback
        for (targetUrl in targetEndpoints) {
            val crawlerResult = extractViaCrawlerSsr(finalCode, targetUrl, CRAWLER_UA)
            if (crawlerResult.isSuccess) {
                return@withContext crawlerResult
            }

            val botResult = extractViaCrawlerSsr(finalCode, targetUrl, GOOGLEBOT_UA)
            if (botResult.isSuccess) {
                return@withContext botResult
            }
        }

        // Strategy 2: Modern Polaris Logged-Out GraphQL Query
        val polarisResult = extractViaPolarisGraphQl(finalCode, targetEndpoints.first())
        if (polarisResult.isSuccess) {
            return@withContext polarisResult
        }

        // Strategy 3: Instagram Private API Media Info Fallback
        val apiResult = extractViaMediaInfoApi(finalCode, targetEndpoints.first())
        if (apiResult.isSuccess) {
            return@withContext apiResult
        }

        // Strategy 4: Standard Web Info GraphQL (with cookies if available)
        val webInfoResult = extractViaWebInfoGraphQl(finalCode, targetEndpoints.first(), cookieHeader)
        if (webInfoResult.isSuccess) {
            return@withContext webInfoResult
        }

        return@withContext Result.failure(
            Exception("Failed to extract Instagram media. Post may be private or deleted.")
        )
    }

    /**
     * Strategy 1: Server-Side Rendered (SSR) Extraction.
     * Serves OpenGraph metadata and progressive CDN MP4 streams without authentication.
     */
    private fun extractViaCrawlerSsr(shortcode: String, canonicalUrl: String, userAgent: String): Result<PostMetadata> {
        try {
            val request = Request.Builder()
                .url(canonicalUrl)
                .header("User-Agent", userAgent)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "en-US,en;q=0.9")
                .build()

            NetworkClient.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return Result.failure(Exception("HTTP ${response.code}"))
                val html = response.body?.string() ?: return Result.failure(Exception("Empty HTML"))

                // 1. Extract og:title and og:image
                val titlePattern = Pattern.compile("<meta[^>]+property=\"og:title\"[^>]+content=\"([^\"]+)\"")
                val titleMatcher = titlePattern.matcher(html)
                val rawTitle = if (titleMatcher.find()) titleMatcher.group(1) else "Instagram Media"
                val cleanTitle = unescapeHtml(rawTitle)

                val imagePattern = Pattern.compile("<meta[^>]+property=\"og:image\"[^>]+content=\"([^\"]+)\"")
                val imageMatcher = imagePattern.matcher(html)
                val rawImageUrl = if (imageMatcher.find()) imageMatcher.group(1) else null
                val cleanImageUrl = rawImageUrl?.let { cleanEscapedUrl(it) }

                // Author name extraction: e.g. "Author on Instagram: \"Caption\""
                val author = if (cleanTitle.contains(" on Instagram:")) {
                    cleanTitle.substringBefore(" on Instagram:").trim()
                } else if (cleanTitle.contains(":")) {
                    cleanTitle.substringBefore(":").trim()
                } else {
                    "Instagram Creator"
                }

                val caption = if (cleanTitle.contains(": \"")) {
                    cleanTitle.substringAfter(": \"").substringBeforeLast("\"")
                } else {
                    cleanTitle
                }

                val mediaItems = mutableListOf<MediaItem>()

                // 2. Priority A: Extract Carousel Multi-Items if present
                val carouselArray = extractJsonArray(html, "carousel_media")
                    ?: extractJsonArray(html, "edge_sidecar_to_children")

                if (carouselArray != null && carouselArray.length() > 0) {
                    for (i in 0 until carouselArray.length()) {
                        val itemObj = carouselArray.optJSONObject(i) ?: continue
                        val nodeObj = itemObj.optJSONObject("node") ?: itemObj

                        val vVers = nodeObj.optJSONArray("video_versions")
                        if (vVers != null && vVers.length() > 0) {
                            val vUrl = cleanEscapedUrl(vVers.getJSONObject(0).optString("url", ""))
                            val pUrl = nodeObj.optJSONObject("image_versions2")
                                ?.optJSONArray("candidates")
                                ?.optJSONObject(0)
                                ?.optString("url")
                                ?.let { cleanEscapedUrl(it) }

                            if (vUrl.isNotBlank()) {
                                mediaItems.add(
                                    MediaItem(
                                        id = "ig_c_${shortcode}_${i + 1}",
                                        downloadUrl = vUrl,
                                        previewUrl = pUrl ?: cleanImageUrl,
                                        type = MediaType.VIDEO,
                                        qualityLabel = "Slide ${i + 1} (Video)",
                                        filename = "AnyDL_Instagram_${shortcode}_slide_${i + 1}.mp4"
                                    )
                                )
                            }
                        } else {
                            val candidates = nodeObj.optJSONObject("image_versions2")?.optJSONArray("candidates")
                            val displayUrl = nodeObj.optString("display_url", "")
                            val imgUrl = if (candidates != null && candidates.length() > 0) {
                                cleanEscapedUrl(candidates.getJSONObject(0).optString("url", ""))
                            } else if (displayUrl.isNotBlank()) {
                                cleanEscapedUrl(displayUrl)
                            } else {
                                ""
                            }

                            if (imgUrl.isNotBlank()) {
                                mediaItems.add(
                                    MediaItem(
                                        id = "ig_c_${shortcode}_${i + 1}",
                                        downloadUrl = imgUrl,
                                        previewUrl = imgUrl,
                                        type = MediaType.IMAGE,
                                        qualityLabel = "Slide ${i + 1}",
                                        filename = "AnyDL_Instagram_${shortcode}_slide_${i + 1}.jpg"
                                    )
                                )
                            }
                        }
                    }
                }

                // 3. Priority B: Single Video/Reel from JSON "video_versions"
                if (mediaItems.isEmpty()) {
                    val videoArray = extractJsonArray(html, "video_versions")
                    if (videoArray != null && videoArray.length() > 0) {
                        val bestVideo = videoArray.getJSONObject(0)
                        val videoUrl = cleanEscapedUrl(bestVideo.optString("url", ""))
                        if (videoUrl.isNotBlank()) {
                            mediaItems.add(
                                MediaItem(
                                    id = "ig_video_${shortcode}",
                                    downloadUrl = videoUrl,
                                    previewUrl = cleanImageUrl,
                                    type = MediaType.VIDEO,
                                    qualityLabel = "HD Video",
                                    filename = "AnyDL_Instagram_${shortcode}.mp4"
                                )
                            )
                        }
                    }
                }

                // 4. Priority C: Regex search for Progressive MP4 CDN streams
                if (mediaItems.isEmpty()) {
                    val mp4Pattern = Pattern.compile("https?:(?:/|\\\\/)+[^\"'\\s<>]+\\.mp4(?:\\?[^\"'\\s<>]*)?")
                    val mp4Matcher = mp4Pattern.matcher(html)
                    val candidateMp4s = mutableListOf<String>()

                    while (mp4Matcher.find()) {
                        val rawMatch = mp4Matcher.group()
                        val cleaned = cleanEscapedUrl(rawMatch)
                        if ((cleaned.contains("fbcdn.net") || cleaned.contains("cdninstagram.com")) && !candidateMp4s.contains(cleaned)) {
                            candidateMp4s.add(cleaned)
                        }
                    }

                    if (candidateMp4s.isNotEmpty()) {
                        // Prioritize progressive streams with efg and vencode_tag (guarantees combined H.264 + AAC without auth)
                        val bestVideoUrl = candidateMp4s.firstOrNull {
                            it.contains("efg=") && (it.contains("xpv_progressive") || it.contains("eyJ2ZW5jb2RlX3RhZyI") || it.contains("Inhwdl9wcm9ncmVzc2l2ZS"))
                        } ?: candidateMp4s.firstOrNull {
                            it.contains("xpv_progressive") || it.contains("vencode_tag")
                        } ?: candidateMp4s.firstOrNull {
                            it.contains("efg=")
                        } ?: candidateMp4s.firstOrNull {
                            !it.contains("dash_baseline") && (it.contains("720") || it.contains("1080"))
                        } ?: candidateMp4s.first()

                        mediaItems.add(
                            MediaItem(
                                id = "ig_video_${shortcode}",
                                downloadUrl = bestVideoUrl,
                                previewUrl = cleanImageUrl,
                                type = MediaType.VIDEO,
                                qualityLabel = "HD Video",
                                filename = "AnyDL_Instagram_${shortcode}.mp4"
                            )
                        )
                    }
                }

                // 5. Priority D: Single Photo fallback
                if (mediaItems.isEmpty() && cleanImageUrl != null) {
                    mediaItems.add(
                        MediaItem(
                            id = "ig_img_${shortcode}",
                            downloadUrl = cleanImageUrl,
                            previewUrl = cleanImageUrl,
                            type = MediaType.IMAGE,
                            qualityLabel = "Original Quality",
                            filename = "AnyDL_Instagram_${shortcode}.jpg"
                        )
                    )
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
     * Extracts balanced JSON array string for a given key from raw HTML.
     */
    private fun extractJsonArray(source: String, key: String): JSONArray? {
        val searchPatterns = listOf("\"$key\":[", "\\\"$key\\\":[")
        var startIdx = -1
        var searchKeyLen = 0

        for (pattern in searchPatterns) {
            val idx = source.indexOf(pattern)
            if (idx != -1) {
                startIdx = idx
                searchKeyLen = pattern.length
                break
            }
        }

        if (startIdx == -1) return null
        val arrayStart = startIdx + searchKeyLen - 1
        var depth = 0
        var endIdx = -1

        for (i in arrayStart until source.length) {
            val c = source[i]
            if (c == '[') depth++
            else if (c == ']') {
                depth--
                if (depth == 0) {
                    endIdx = i + 1
                    break
                }
            }
            if (i - arrayStart > 500000) break
        }

        if (endIdx != -1) {
            return try {
                val raw = source.substring(arrayStart, endIdx).replace("\\/", "/")
                JSONArray(raw)
            } catch (_: Exception) {
                null
            }
        }
        return null
    }

    /**
     * Strategy 2: Modern Polaris Logged-Out GraphQL Query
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

    private fun cleanEscapedUrl(raw: String): String {
        var u = raw
        val cutoffPatterns = listOf("\\u003C", "\\u003c", "<", "&quot;", "\"", "'", "\\\"", "\\n", "\\r", " ")
        for (pattern in cutoffPatterns) {
            val idx = u.indexOf(pattern)
            if (idx != -1) {
                u = u.substring(0, idx)
            }
        }

        return u.replace("\\/", "/")
            .replace("\\u0026", "&")
            .replace("&amp;", "&")
            .replace("\\u0025", "%")
            .trimEnd('\\', '"', '\'')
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
