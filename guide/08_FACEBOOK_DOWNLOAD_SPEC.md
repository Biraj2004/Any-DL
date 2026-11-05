# 08. Facebook Video & Reel Download Protocol Specification

## 1. Overview
Facebook delivers public video content (Watch, Reels, and Page posts) through Facebook's edge CDN network (`*.fbcdn.net`). Facebook embeds pre-muxed progressive MP4 URLs in both HD (High Definition) and SD (Standard Definition) directly within the server-rendered response for web and mobile clients.

This document details how **Any DL** extracts high-resolution videos and reels from Facebook.

---

## 2. URL Classification & Canonicalization

### 2.1 Supported URL Patterns
```
https://www.facebook.com/reel/{reel_id}
https://www.facebook.com/watch/?v={video_id}
https://www.facebook.com/{username}/videos/{video_id}
https://www.facebook.com/share/v/{share_id}/
https://fb.watch/{short_hash}/
```

### 2.2 Short URL Expansion
Short links matching `fb.watch/{id}` or `facebook.com/share/...` issue a `301 / 302` HTTP redirect. Any DL follows redirects to resolve the canonical video URL before initiating extraction:
```kotlin
fun resolveCanonicalUrl(shortUrl: String): String {
    val client = OkHttpClient.Builder().followRedirects(true).build()
    val request = Request.Builder().url(shortUrl).head().build()
    return client.newCall(request).execute().use { response ->
        response.request.url.toString()
    }
}
```

---

## 3. Tier 1: SSR Metadata Extraction (HD & SD Progressive Streams)

When requesting a public Facebook video with mobile desktop headers, Facebook embeds the streaming URLs directly within inline JavaScript JSON blocks.

### 3.1 HTTP Request Specification
- **Method**: `GET`
- **URL**: `{canonical_facebook_url}`
- **Headers**:
  ```http
  User-Agent: Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36
  Accept: text/html,application/xhtml+xml,application/xml;q=0.9,image/webp,*/*;q=0.8
  Accept-Language: en-US,en;q=0.9
  Sec-Fetch-Site: none
  Sec-Fetch-Mode: navigate
  Sec-Fetch-User: ?1
  Sec-Fetch-Dest: document
  ```

### 3.2 Target JSON Keys in HTML Payload
Facebook embeds stream URLs under multiple property identifiers:

| Quality | Embedded Property Names in Document |
| :--- | :--- |
| **HD Stream** | `playable_url_quality_hd`, `browser_native_hd_url` |
| **SD Stream** | `playable_url`, `browser_native_sd_url` |
| **Thumbnail** | `preferred_thumbnail`, `video_thumbnail` |
| **Title / Description** | `message`, `name`, `meta property="og:title"` |

### 3.3 Extraction Algorithm & Unicode Unescaping
```kotlin
fun extractFacebookStreams(html: String): FacebookMediaResult {
    // 1. HD Stream regex
    val hdRegex = Regex(""""(?:playable_url_quality_hd|browser_native_hd_url)":\s*"([^"]+)"""")
    val rawHdUrl = hdRegex.find(html)?.groupValues?.get(1)

    // 2. SD Stream regex (fallback if HD is not rendered)
    val sdRegex = Regex(""""(?:playable_url|browser_native_sd_url)":\s*"([^"]+)"""")
    val rawSdUrl = sdRegex.find(html)?.groupValues?.get(1)

    // 3. Thumbnail regex
    val thumbRegex = Regex(""""preferred_thumbnail":\{"image":\{"uri":\s*"([^"]+)"""")
    val rawThumbUrl = thumbRegex.find(html)?.groupValues?.get(1)

    val cleanHdUrl = rawHdUrl?.let { unescapeJsonUrl(it) }
    val cleanSdUrl = rawSdUrl?.let { unescapeJsonUrl(it) }
    val cleanThumbUrl = rawThumbUrl?.let { unescapeJsonUrl(it) }

    return FacebookMediaResult(
        hdVideoUrl = cleanHdUrl,
        sdVideoUrl = cleanSdUrl,
        thumbnailUrl = cleanThumbUrl
    )
}

fun unescapeJsonUrl(url: String): String {
    return url
        .replace("\\/", "/")
        .replace("\\u0025", "%")
        .replace("\\u0026", "&")
        .replace("\\u003D", "=")
}
```

---

## 4. Tier 2: Mobile Web & Authentication (Private / Group Content)

For videos restricted to private Facebook Groups or friends-only:
1. The user logs into Facebook via Any DL's sandboxed `WebView`.
2. `CookieManager` captures:
   - `c_user`: Facebook User ID.
   - `xs`: Session authentication token.
   - `fr`: Encrypted device validation token.
   - `datr`: Browser identification cookie.
3. Once authenticated, Any DL requests the mobile web endpoint (`https://m.facebook.com/watch/?v={video_id}`):
   - Returns clean HTML with video tags: `<video src="https://video.xx.fbcdn.net/..." />`.
   - Any DL extracts the direct video source and streams it to storage.

---

## 5. Production Challenges & Resolutions

### 5.1 Share Link HTTP 400 Bad Request
Facebook share links (`facebook.com/share/r/{id}/`) return HTTP 400 when fetched using default desktop browser headers. Any DL resolves this by issuing pre-flight requests using Meta's crawler User-Agent (`facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)`), extracting the redirected canonical URL (`https://www.facebook.com/reel/{reel_id}/`).

### 5.2 Muted Videos (DASH vs. Progressive Streams)
Facebook uses DASH streaming where video and audio are split into separate CDN endpoints. Downloading a raw `.mp4` CDN link without checking progressive markers produces a muted video with zero audio.

Any DL strictly targets progressive streams:
1. Prioritizes `browser_native_hd_url` and `playable_url_quality_hd` containing muxed H.264 video with AAC stereo audio.
2. Falls back to `browser_native_sd_url` or progressive MP4 tags containing `xpv_progressive` or `tag=progressive`.
3. For standalone audio extraction, parses the DASH manifest directly:
   ```kotlin
   val audioPattern = Regex("""<Representation[^>]+mimeType="audio/mp4"[^>]*>[\s\S]*?<BaseURL>(https?:[^\s"'<>]+?)</BaseURL>""")
   ```

### 5.3 Canonical Facebook Link Structures
- **Reels**: `https://www.facebook.com/reel/{reel_id}`
- **Share Links**: `https://www.facebook.com/share/r/{share_id}/` or `/share/v/{share_id}/`
- **Watch & Videos**: `https://www.facebook.com/watch/?v={video_id}` or `https://www.facebook.com/{user}/videos/{video_id}`
- **Shortlinks**: `https://fb.watch/{short_code}/`


