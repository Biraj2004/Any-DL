package com.anydl.app.data.extractor

import com.anydl.app.core.model.MediaItem
import com.anydl.app.core.model.MediaType
import com.anydl.app.core.model.Platform
import com.anydl.app.core.model.PostMetadata
import com.anydl.app.core.network.NetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.regex.Matcher
import java.util.regex.Pattern

class InstagramExtractor : MediaExtractor {

    override val supportedPlatform: Platform = Platform.INSTAGRAM

    companion object {
        private const val CRAWLER_UA = "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)"
        private const val GOOGLEBOT_UA = "Mozilla/5.0 (compatible; Googlebot/2.1; +http://www.google.com/bot.html)"
    }

    override suspend fun extract(url: String, cookieHeader: String?): Result<PostMetadata> = withContext(Dispatchers.IO) {
        val resolvedUrl = resolveCanonicalUrl(url)
        val shortcode = PlatformClassifier.extractShortcodeOrId(resolvedUrl, Platform.INSTAGRAM)
            ?: PlatformClassifier.extractShortcodeOrId(url, Platform.INSTAGRAM)

        val finalCode = (shortcode ?: run {
            val parts = resolvedUrl.split("/").filter { it.isNotBlank() }
            val pIdx = parts.indexOfFirst { it == "p" || it == "reel" || it == "reels" }
            if (pIdx != -1 && pIdx < parts.size - 1) parts[pIdx + 1].substringBefore("?") else null
        })?.substringBefore("?") ?: return@withContext Result.failure(
            IllegalArgumentException("Could not extract Instagram shortcode from URL: $url")
        )

        val targetEndpoints = mutableListOf<String>()
        if (resolvedUrl.isNotBlank() && resolvedUrl.startsWith("http")) {
            targetEndpoints.add(resolvedUrl)
        }
        if (resolvedUrl.contains("/p/")) {
            targetEndpoints.add("https://www.instagram.com/p/$finalCode/")
            targetEndpoints.add("https://www.instagram.com/reel/$finalCode/")
        } else {
            targetEndpoints.add("https://www.instagram.com/reel/$finalCode/")
            targetEndpoints.add("https://www.instagram.com/p/$finalCode/")
        }

        var singlePhotoFallback: PostMetadata? = null

        // Strategy 1: Meta Crawler SSR Extraction with User-Agent Fallback
        for (targetUrl in targetEndpoints) {
            val crawlerResult = extractViaCrawlerSsr(finalCode, targetUrl, CRAWLER_UA)
            if (crawlerResult.isSuccess) {
                val metadata = crawlerResult.getOrNull()
                if (metadata != null && (metadata.mediaItems.size > 1 || metadata.mediaItems.firstOrNull()?.type == MediaType.VIDEO)) {
                    return@withContext crawlerResult
                }
                if (singlePhotoFallback == null && metadata != null) {
                    singlePhotoFallback = metadata
                }
            }

            val botResult = extractViaCrawlerSsr(finalCode, targetUrl, GOOGLEBOT_UA)
            if (botResult.isSuccess) {
                val metadata = botResult.getOrNull()
                if (metadata != null && (metadata.mediaItems.size > 1 || metadata.mediaItems.firstOrNull()?.type == MediaType.VIDEO)) {
                    return@withContext botResult
                }
                if (singlePhotoFallback == null && metadata != null) {
                    singlePhotoFallback = metadata
                }
            }
        }

        // Strategy 2: Modern Polaris Logged-Out GraphQL Query (Handles collaborative & multi-slide carousels)
        val polarisResult = extractViaPolarisGraphQl(finalCode, targetEndpoints.first())
        if (polarisResult.isSuccess) {
            val metadata = polarisResult.getOrNull()
            if (metadata != null && (metadata.mediaItems.size > 1 || singlePhotoFallback == null)) {
                return@withContext polarisResult
            }
        }

        // Strategy 3: Instagram Private API Media Info Fallback
        val apiResult = extractViaMediaInfoApi(finalCode, targetEndpoints.first())
        if (apiResult.isSuccess) {
            val metadata = apiResult.getOrNull()
            if (metadata != null && (metadata.mediaItems.size > 1 || singlePhotoFallback == null)) {
                return@withContext apiResult
            }
        }

        // Strategy 4: Standard Web Info GraphQL (with cookies if available)
        val webInfoResult = extractViaWebInfoGraphQl(finalCode, targetEndpoints.first(), cookieHeader)
        if (webInfoResult.isSuccess) {
            val metadata = webInfoResult.getOrNull()
            if (metadata != null && (metadata.mediaItems.size > 1 || singlePhotoFallback == null)) {
                return@withContext webInfoResult
            }
        }

        // If a valid single photo was extracted during SSR fallback, return it gracefully
        if (singlePhotoFallback != null) {
            return@withContext Result.success(singlePhotoFallback)
        }

        return@withContext Result.failure(
            Exception(
                getPublicRestrictionMessage(finalCode)
                    ?: "Could not extract media. This Instagram post may be private, age-restricted, region-locked, or requires an active Instagram login session."
            )
        )
    }

    private fun getPublicRestrictionMessage(shortcode: String): String? {
        val url = "https://www.instagram.com/api/v1/oembed/".toHttpUrl().newBuilder()
            .addQueryParameter("url", "https://www.instagram.com/p/$shortcode/")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", NetworkClient.USER_AGENT_DESKTOP)
            .header("X-IG-App-ID", "936619743392459")
            .header("Accept", "application/json")
            .build()
        val call = NetworkClient.client.newCall(request)
        call.timeout().timeout(5, TimeUnit.SECONDS)

        return try {
            call.execute().use { response ->
                if (response.code != 400) return null
                val payload = Json.parseToJsonElement(response.peekBody(8_192).string()) as? JsonObject
                val reason = payload?.get("blocks_logging_data") as? JsonPrimitive
                if (reason?.content == "MIN_AGE_ACCOUNT") {
                    "Instagram reports a minimum-age restriction on this account and did not provide the media to Any DL."
                } else {
                    null
                }
            }
        } catch (_: java.io.IOException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    /**
     * Strategy 1: Server-Side Rendered (SSR) Extraction.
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

                // Author name extraction: e.g. "Author on Instagram: \"Caption\"" or "Author and 2 others on Instagram: ..."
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

                // 2. Priority A: Extract Carousel Multi-Items from embedded JSON scripts
                val scriptRegex = Regex("""<script[^>]*>(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
                for (m in scriptRegex.findAll(html)) {
                    val content = m.groupValues[1]
                    if (content.contains("carousel_media") || content.contains("edge_sidecar_to_children") || content.contains("xdt_shortcode_media")) {
                        try {
                            val json = JSONObject(content)
                            val container = findMediaContainer(json, shortcode)
                            if (container != null) {
                                val items = extractMediaListFromJson(container, shortcode, cleanImageUrl)
                                if (items.size > 1) {
                                    mediaItems.addAll(items)
                                    break
                                }
                            }
                        } catch (_: Exception) {}
                    }
                }

                // 3. Priority B: Balanced JSON array extraction for carousel_media or edge_sidecar_to_children
                if (mediaItems.isEmpty()) {
                    val carouselArray = extractJsonArray(html, "carousel_media")
                    if (carouselArray != null && carouselArray.length() > 0) {
                        for (i in 0 until carouselArray.length()) {
                            val itemObj = carouselArray.optJSONObject(i) ?: continue
                            val nodeObj = itemObj.optJSONObject("node") ?: itemObj
                            val slide = parseMediaSlide(nodeObj, shortcode, i + 1, cleanImageUrl)
                            if (slide != null) mediaItems.add(slide)
                        }
                    }
                }

                // Check edge_sidecar_to_children with edges
                if (mediaItems.isEmpty()) {
                    val edgesArray = extractEdgesArray(html)
                    if (edgesArray != null && edgesArray.length() > 0) {
                        for (i in 0 until edgesArray.length()) {
                            val edge = edgesArray.optJSONObject(i) ?: continue
                            val node = edge.optJSONObject("node") ?: edge
                            val slide = parseMediaSlide(node, shortcode, i + 1, cleanImageUrl)
                            if (slide != null) mediaItems.add(slide)
                        }
                    }
                }

                // 4. Priority C: Single Video/Reel from JSON "video_versions"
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

                // 5. Priority D: Regex search for Progressive MP4 CDN streams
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

                // 6. Priority E: Single Photo fallback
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

                return Result.failure(Exception("No downloadable media found in Instagram HTML"))
            }
        } catch (e: Exception) {
            return Result.failure(e)
        }
    }

    /**
     * Strategy 2: Modern Polaris Logged-Out GraphQL Query.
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

                val mediaItems = extractMediaListFromJson(info, shortcode, null)
                if (mediaItems.isNotEmpty()) {
                    val owner = info.optJSONObject("owner")
                    val authorName = owner?.optString("full_name")?.ifBlank { null }
                        ?: owner?.optString("username")
                        ?: "Instagram User"

                    return Result.success(
                        PostMetadata(
                            id = shortcode,
                            platform = Platform.INSTAGRAM,
                            originalUrl = canonicalUrl,
                            authorName = authorName,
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
                val mediaItems = extractMediaListFromJson(item, shortcode, null)

                if (mediaItems.isNotEmpty()) {
                    val user = item.optJSONObject("user")
                    val authorName = user?.optString("full_name")?.ifBlank { null }
                        ?: user?.optString("username")
                        ?: "Instagram User"

                    return Result.success(
                        PostMetadata(
                            id = shortcode,
                            platform = Platform.INSTAGRAM,
                            originalUrl = canonicalUrl,
                            authorName = authorName,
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

                val mediaItems = extractMediaListFromJson(media, shortcode, null)
                if (mediaItems.isNotEmpty()) {
                    val owner = media.optJSONObject("owner")
                    val authorName = owner?.optString("full_name")?.ifBlank { null }
                        ?: owner?.optString("username")
                        ?: "Instagram User"

                    return Result.success(
                        PostMetadata(
                            id = shortcode,
                            platform = Platform.INSTAGRAM,
                            originalUrl = canonicalUrl,
                            authorName = authorName,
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

    private fun extractMediaListFromJson(container: JSONObject, shortcode: String, fallbackPreview: String?): List<MediaItem> {
        val mediaItems = mutableListOf<MediaItem>()

        // 1. Check carousel_media array
        val carouselArray = container.optJSONArray("carousel_media")
        if (carouselArray != null && carouselArray.length() > 0) {
            for (i in 0 until carouselArray.length()) {
                val itemObj = carouselArray.optJSONObject(i) ?: continue
                val nodeObj = itemObj.optJSONObject("node") ?: itemObj
                val item = parseMediaSlide(nodeObj, shortcode, i + 1, fallbackPreview)
                if (item != null) mediaItems.add(item)
            }
            if (mediaItems.isNotEmpty()) return mediaItems
        }

        // 2. Check edge_sidecar_to_children edges
        val sidecar = container.optJSONObject("edge_sidecar_to_children")
        val edges = sidecar?.optJSONArray("edges")
        if (edges != null && edges.length() > 0) {
            for (i in 0 until edges.length()) {
                val edge = edges.optJSONObject(i) ?: continue
                val node = edge.optJSONObject("node") ?: edge
                val item = parseMediaSlide(node, shortcode, i + 1, fallbackPreview)
                if (item != null) mediaItems.add(item)
            }
            if (mediaItems.isNotEmpty()) return mediaItems
        }

        // 3. Single video post
        val videoVersions = container.optJSONArray("video_versions")
        if (videoVersions != null && videoVersions.length() > 0) {
            var bestVideoUrl: String? = null
            var maxRes = 0
            for (i in 0 until videoVersions.length()) {
                val vObj = videoVersions.getJSONObject(i)
                val w = vObj.optInt("width", 0)
                val h = vObj.optInt("height", 0)
                val u = vObj.optString("url")
                if (u.isNotBlank() && (w * h >= maxRes || bestVideoUrl == null)) {
                    maxRes = w * h
                    bestVideoUrl = u
                }
            }
            if (bestVideoUrl != null) {
                val preview = container.optJSONObject("image_versions2")
                    ?.optJSONArray("candidates")?.optJSONObject(0)?.optString("url")
                    ?: fallbackPreview

                mediaItems.add(
                    MediaItem(
                        id = "ig_video_${shortcode}",
                        downloadUrl = cleanEscapedUrl(bestVideoUrl),
                        previewUrl = preview?.let { cleanEscapedUrl(it) },
                        type = MediaType.VIDEO,
                        qualityLabel = "HD Video",
                        filename = "AnyDL_Instagram_${shortcode}.mp4"
                    )
                )
                return mediaItems
            }
        }

        // 4. Single photo post
        val candidates = container.optJSONObject("image_versions2")?.optJSONArray("candidates")
        val displayUrl = container.optString("display_url", "")
        val imgUrl = if (candidates != null && candidates.length() > 0) {
            candidates.getJSONObject(0).optString("url")
        } else if (displayUrl.isNotBlank()) {
            displayUrl
        } else {
            null
        }

        if (!imgUrl.isNullOrBlank()) {
            val cleanImg = cleanEscapedUrl(imgUrl)
            mediaItems.add(
                MediaItem(
                    id = "ig_img_${shortcode}",
                    downloadUrl = cleanImg,
                    previewUrl = cleanImg,
                    type = MediaType.IMAGE,
                    qualityLabel = "Original Quality",
                    filename = "AnyDL_Instagram_${shortcode}.jpg"
                )
            )
        }

        return mediaItems
    }

    private fun parseMediaSlide(node: JSONObject, shortcode: String, slideIndex: Int, fallbackPreview: String?): MediaItem? {
        val vVers = node.optJSONArray("video_versions")
        val isVid = (vVers != null && vVers.length() > 0) || node.optBoolean("is_video", false) || node.has("video_url")

        if (isVid) {
            val vUrl = if (vVers != null && vVers.length() > 0) {
                vVers.getJSONObject(0).optString("url")
            } else {
                node.optString("video_url")
            }

            val thumb = node.optJSONObject("image_versions2")
                ?.optJSONArray("candidates")?.optJSONObject(0)?.optString("url")
                ?: node.optString("display_url").ifBlank { null }
                ?: fallbackPreview

            if (vUrl.isNotBlank()) {
                return MediaItem(
                    id = "ig_c_${shortcode}_${slideIndex}",
                    downloadUrl = cleanEscapedUrl(vUrl),
                    previewUrl = thumb?.let { cleanEscapedUrl(it) },
                    type = MediaType.VIDEO,
                    qualityLabel = "Slide $slideIndex (Video)",
                    filename = "AnyDL_Instagram_${shortcode}_slide_${slideIndex}.mp4"
                )
            }
        } else {
            val candidates = node.optJSONObject("image_versions2")?.optJSONArray("candidates")
            val displayUrl = node.optString("display_url", "")
            val imgUrl = if (candidates != null && candidates.length() > 0) {
                candidates.getJSONObject(0).optString("url")
            } else if (displayUrl.isNotBlank()) {
                displayUrl
            } else {
                null
            }

            if (!imgUrl.isNullOrBlank()) {
                val cleanImg = cleanEscapedUrl(imgUrl)
                return MediaItem(
                    id = "ig_c_${shortcode}_${slideIndex}",
                    downloadUrl = cleanImg,
                    previewUrl = cleanImg,
                    type = MediaType.IMAGE,
                    qualityLabel = "Slide $slideIndex",
                    filename = "AnyDL_Instagram_${shortcode}_slide_${slideIndex}.jpg"
                )
            }
        }
        return null
    }

    private fun findMediaContainer(obj: Any?, shortcode: String): JSONObject? {
        if (obj is JSONObject) {
            if (obj.has("carousel_media") || obj.has("edge_sidecar_to_children") || (obj.has("shortcode") && obj.optString("shortcode") == shortcode)) {
                return obj
            }
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val child = obj.opt(key)
                val res = findMediaContainer(child, shortcode)
                if (res != null) return res
            }
        } else if (obj is JSONArray) {
            for (i in 0 until obj.length()) {
                val child = obj.opt(i)
                val res = findMediaContainer(child, shortcode)
                if (res != null) return res
            }
        }
        return null
    }

    private fun extractEdgesArray(source: String): JSONArray? {
        val pattern = Pattern.compile("[\\\\\"]*edge_sidecar_to_children[\\\\\"]*\\s*:\\s*\\{\\s*[\\\\\"]*edges[\\\\\"]*\\s*:\\s*\\[")
        val matcher = pattern.matcher(source)
        if (!matcher.find()) return null

        val arrayStart = matcher.end() - 1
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

    private fun extractJsonArray(source: String, key: String): JSONArray? {
        val pattern = Pattern.compile("[\\\\\"]*$key[\\\\\"]*\\s*:\\s*\\[")
        val matcher = pattern.matcher(source)
        if (!matcher.find()) return null

        val arrayStart = matcher.end() - 1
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
        return HtmlEntityDecoder.decode(input)
    }

    private fun resolveCanonicalUrl(rawUrl: String): String {
        if (!rawUrl.contains("/share/")) {
            return rawUrl
        }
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
}
