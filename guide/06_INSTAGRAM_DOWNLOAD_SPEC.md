# 06. Instagram Media Download Protocol Specification

## 1. Overview
Instagram serves media through a combination of internal GraphQL queries, REST API endpoints, and server-side rendered (SSR) web hydration payloads. This document details the exact protocols, endpoints, headers, and parsing rules used by **Any DL** to download Posts, Reels, Carousels, Stories, Highlights, and Audio tracks without relying on third-party commercial APIs.

---

## 2. URL Classification & Shortcode Extraction

Instagram uses base64-like shortcodes to identify individual media posts and reels.

### 2.1 Supported URL Formats
- **Standard Post**: `https://www.instagram.com/p/{shortcode}/`
- **Reel**: `https://www.instagram.com/reel/{shortcode}/` or `/reels/{shortcode}/`
- **Story**: `https://www.instagram.com/stories/{username}/{media_id}/`
- **Highlight**: `https://www.instagram.com/stories/highlights/{highlight_id}/`
- **Audio / Music Track**: `https://www.instagram.com/reels/audio/{audio_cluster_id}/`

### 2.2 Shortcode to Media ID Conversion
Instagram shortcodes use a custom base64 alphabet:
`ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_`

The internal numeric media ID can be computed from the shortcode:
```kotlin
fun shortcodeToMediaId(shortcode: String): Long {
    val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
    var id = 0L
    for (char in shortcode) {
        id = (id shl 6) + alphabet.indexOf(char)
    }
    return id
}
```

---

## 3. Tier 1: Direct Instagram Web GraphQL API

The most reliable extraction method uses Instagram's web client GraphQL query `xdt_api__v1__media__shortcode__web_info`.

### 3.1 HTTP Request Specification
- **Method**: `POST` or `GET`
- **URL**: `https://www.instagram.com/api/graphql`
- **Query Hash / doc_id**: `10015384948178061` (Web Info GraphQL doc_id)
- **Variables**: `{"shortcode": "{shortcode}"}`

### 3.2 Required HTTP Headers
```http
User-Agent: Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36
X-IG-App-ID: 936619743392459
X-ASBD-ID: 129477
X-Requested-With: XMLHttpRequest
Referer: https://www.instagram.com/p/{shortcode}/
Accept: */*
Sec-Fetch-Site: same-origin
Sec-Fetch-Mode: cors
Sec-Fetch-Dest: empty
```
> **Note**: `X-IG-App-ID: 936619743392459` is Instagram's official public web app identifier. It tells Instagram's edge routers to treat the request as coming from the web browser interface.

### 3.3 Response Payload Parsing

#### Single Photo / Single Video:
```json
{
  "data": {
    "xdt_api__v1__media__shortcode__web_info": {
      "id": "3456789123456789012",
      "shortcode": "DAxYZ123",
      "media_type": 2, // 1 = Image, 2 = Video, 8 = Carousel
      "is_video": true,
      "video_url": "https://instagram.fblr1-1.fna.fbcdn.net/v/t50.2886-16/...",
      "display_url": "https://instagram.fblr1-1.fna.fbcdn.net/v/t51.2885-15/...",
      "dimensions": { "height": 1920, "width": 1080 },
      "caption": {
        "text": "Post caption text goes here #reels #viral"
      },
      "owner": {
        "id": "123456789",
        "username": "creator_name",
        "full_name": "Creator Full Name",
        "profile_pic_url": "https://..."
      }
    }
  }
}
```

#### Multi-Item Carousel (`media_type == 8`):
When `media_type == 8`, the response contains `carousel_media`:
```json
"carousel_media": [
  {
    "id": "3456789123456789013",
    "media_type": 1,
    "display_url": "https://.../photo_1.jpg",
    "dimensions": { "width": 1080, "height": 1350 }
  },
  {
    "id": "3456789123456789014",
    "media_type": 2,
    "video_url": "https://.../video_2.mp4",
    "display_url": "https://.../poster_2.jpg",
    "dimensions": { "width": 1080, "height": 1920 }
  }
]
```
Any DL parses each item into an individual selectable `MediaItem` within the carousel picker UI.

---

## 4. Stories & Highlights Extraction

### 4.1 Story Tray Query (`xdt_api__v1__feed__reels_media`)
- **Endpoint**: `https://www.instagram.com/api/graphql`
- **Doc ID**: `178956956630037`
- **Variables**: `{"user_ids": ["{user_id}"]}`
- **Authentication**: Requires session cookie (`sessionid`, `ds_user_id`).

### 4.2 Highlights Query (`PolarisStoriesV3HighlightsPageQuery`)
- **Variables**: `{"reel_ids": ["highlight:{highlight_id}"]}`
- Returns the complete reel containing all media items in that highlight category.

---

## 5. Audio & Background Music Extraction

For Reels with embedded audio tracks:
- **Endpoint**: `https://www.instagram.com/api/v1/clips/music/`
- **Method**: `POST`
- **Payload**: `audio_cluster_id={audio_cluster_id}`
- **Response**: Returns `audio_asset` with `progressive_download_url`, artist name, track title, and duration.
- Any DL downloads the direct audio file and tags it with ID3 metadata.

---

## 6. Authentication & Cookie Capture

For private accounts:
1. User logs into Instagram via Any DL's sandboxed `WebView`.
2. `CookieManager` intercepts:
   - `sessionid`: Encrypted user authentication session token.
   - `ds_user_id`: Numeric account ID.
   - `csrftoken`: Token for state-changing requests.
3. Cookies are encrypted with Android `MasterKey` and stored in `EncryptedSharedPreferences`.
4. Attached automatically to OkHttp requests via `AuthCookieInterceptor`.

---

## 7. Collaborative Carousels & Production Challenges Resolved

### 7.1 The Collaborative Multi-Author Problem
When an Instagram post is created collaboratively by multiple accounts (e.g. `creator1 and 2 others`), Instagram modifies its server-side response behavior:
1. Unauthenticated crawler SSR HTML often omits the standard top-level `"carousel_media": [...]` array.
2. The payload nests child items inside GraphQL edge collections: `edge_sidecar_to_children: {"edges": [{"node": {...}}]}`.
3. The `<meta property="og:image">` tag only provides the first cover photo of the carousel.

### 7.2 The Multi-Tier Orchestration Fix
If a crawler SSR parser accepts the single `<meta property="og:image">` as a successful result, the multi-slide carousel interface is never reached.

Any DL resolves this by treating a 1-item photo result from Strategy 1 strictly as a temporary fallback (`singlePhotoFallback`):
```kotlin
// If Strategy 1 only extracted a single photo, preserve it and continue downstream
if (crawlerResult.isSuccess) {
    val metadata = crawlerResult.getOrNull()
    if (metadata != null && (metadata.mediaItems.size > 1 || metadata.mediaItems.firstOrNull()?.type == MediaType.VIDEO)) {
        return@withContext crawlerResult
    }
    if (singlePhotoFallback == null && metadata != null) {
        singlePhotoFallback = metadata
    }
}

// Proceed to Strategy 2 (Polaris Logged-Out GraphQL with doc_id: 27130156389949648)
// Proceed to Strategy 3 (Private Media Info API with numeric media_id)
```
If any downstream strategy resolves the multi-slide carousel (`size > 1`), that full carousel is returned to the user, displaying interactive thumbnail cards with solid white checkmarks.

### 7.3 Canonical Link Formats for Flawless Operation
- **Post Permalinks**: `https://www.instagram.com/p/{shortcode}/`
- **Reel Permalinks**: `https://www.instagram.com/reel/{shortcode}/` or `/reels/{shortcode}/`
- **Share Links**: `https://www.instagram.com/share/p/{shortcode}/` or `/share/{token}/` (Follows 302 redirects)
- **Audio Tracks**: `https://www.instagram.com/reels/audio/{audioId}/`

### 7.4 Gated, Age-Restricted, or Session-Restricted Posts (Meta Error 1357031)
- **The Challenge**: Certain Instagram posts appear fully accessible inside the official Instagram mobile app when the user is logged in, but fail when fetched by Any DL or external tools.
- **Root Cause**: When a post includes copyrighted audio tracks with regional restrictions, contains age-gated media (18+), or involves collaborators with restricted audience settings, Meta blocks all unauthenticated web crawlers and API queries, returning `{"error":1357031,"errorSummary":"This content is no longer available"}` or an empty `httpErrorPage`.
- **Any DL Handling**: 
  1. Preserves URL query parameters (`img_index`, `obrf`, etc.) during canonical resolution to respect incoming routing tokens.
  2. Provides clear, informative error messages informing the user that Meta is enforcing access restrictions on that specific post, rather than displaying an ambiguous generic failure.



