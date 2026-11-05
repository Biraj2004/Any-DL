# 07. X.com (Twitter) Media Download Protocol Specification

## 1. Overview
X.com (formerly Twitter) hosts videos, animated GIFs, and high-resolution images. Unlike many platforms that fragment video and audio streams, X provides pre-muxed progressive MP4 video streams at multiple fixed bitrates (240p, 360p, 720p, 1080p).

This document specifies how **Any DL** extracts media from X.com using both the high-speed Syndication CDN API and the fallback GraphQL Guest Token API.

---

## 2. URL Classification & Tweet ID Extraction

### 2.1 Supported URL Patterns
```
https://x.com/{username}/status/{tweet_id}
https://twitter.com/{username}/status/{tweet_id}
https://mobile.twitter.com/{username}/status/{tweet_id}
https://x.com/i/status/{tweet_id}
```

### 2.2 Extraction Regex
```kotlin
val TWEET_URL_REGEX = Regex("""https?://(?:www\.|mobile\.)?(?:twitter|x)\.com/(?:#!/)?(?:\w+/status|i/status)/(\d+)""")
val tweetId = TWEET_URL_REGEX.find(url)?.groupValues?.get(1)
```

---

## 3. Tier 1: High-Speed Syndication CDN API

The fastest, zero-authentication extraction method leverages X's public syndication CDN endpoint (the same API powering embedded tweet cards across the web).

### 3.1 HTTP Request Specification
- **Method**: `GET`
- **URL**: `https://cdn.syndication.twimg.com/tweet-result?id={tweet_id}&lang=en`
- **Headers**:
  ```http
  User-Agent: Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36
  Accept: application/json
  Referer: https://platform.twitter.com/
  Origin: https://platform.twitter.com
  ```

### 3.2 Response Structure & Video Variant Selection
The JSON response provides a `mediaDetails` array:

```json
{
  "__typename": "Tweet",
  "id_str": "1840000000000000000",
  "text": "Check out this incredible video! #AnyDL",
  "user": {
    "name": "Creator",
    "screen_name": "creator_handle",
    "profile_image_url_https": "https://pbs.twimg.com/profile_images/..."
  },
  "mediaDetails": [
    {
      "type": "video", // "photo", "video", or "animated_gif"
      "media_url_https": "https://pbs.twimg.com/media/poster.jpg",
      "video_info": {
        "aspect_ratio": [16, 9],
        "duration_millis": 45000,
        "variants": [
          {
            "content_type": "application/x-mpegURL",
            "url": "https://video.twimg.com/ext_tw_video/.../pl.m3u8"
          },
          {
            "bitrate": 256000,
            "content_type": "video/mp4",
            "url": "https://video.twimg.com/ext_tw_video/.../vid/480x270/sample.mp4"
          },
          {
            "bitrate": 832000,
            "content_type": "video/mp4",
            "url": "https://video.twimg.com/ext_tw_video/.../vid/640x360/sample.mp4"
          },
          {
            "bitrate": 2176000,
            "content_type": "video/mp4",
            "url": "https://video.twimg.com/ext_tw_video/.../vid/1280x720/sample.mp4"
          }
        ]
      }
    }
  ]
}
```

### 3.3 Best Quality Algorithm
Any DL selects the progressive MP4 stream with the highest bitrate:
```kotlin
fun selectBestVideoVariant(variants: List<Variant>): String? {
    return variants
        .filter { it.contentType == "video/mp4" && it.bitrate != null }
        .maxByOrNull { it.bitrate ?: 0 }
        ?.url
}
```

---

## 4. Multi-Image Tweets & Highest Quality Images

When `type == "photo"`, X provides images at multiple resolutions:
- Format: `https://pbs.twimg.com/media/{image_name}.jpg`
- To download the uncompressed original resolution uploaded by the creator, Any DL strips format parameters and appends `?format=jpg&name=orig`:
```kotlin
fun getOriginalImageUrl(rawUrl: String): String {
    val baseUrl = rawUrl.substringBefore("?")
    val extension = if (baseUrl.endsWith(".png")) "png" else "jpg"
    return "$baseUrl?format=$extension&name=orig"
}
```

---

## 5. Tier 2: Guest Token & GraphQL TweetDetail API (Fallback)

If the syndication CDN is throttled or a tweet is flagged with age restrictions:

### 5.1 Step 1: Guest Token Activation
- **URL**: `POST https://api.twitter.com/1.1/guest/activate.json`
- **Headers**:
  ```http
  Authorization: Bearer AAAAAAAAAAAAAAAAAAAAANRILgAAAAAAnNwIzUejRCOuH5E6I8xnZz4puTs%3D1Zv7ttfk8LF81IUq16cHjhLTvJu4FA33AGWWjCpTnA
  ```
- **Response**: `{"guest_token": "1840123456789012345"}`

### 5.2 Step 2: Query GraphQL TweetDetail
- **URL**: `https://x.com/i/api/graphql/sSQbeEU5JM0vdq-TspSbgA/TweetDetail`
- **Headers**:
  ```http
  Authorization: Bearer AAAAAAAAAAAAAAAAAAAAANRILgAAAAAAnNwIzUejRCOuH5E6I8xnZz4puTs%3D1Zv7ttfk8LF81IUq16cHjhLTvJu4FA33AGWWjCpTnA
  x-guest-token: 1840123456789012345
  ```
- **Variables**: `{"focalTweetId": "{tweet_id}", "with_rux_injections": false, "includePromotedContent": false}`
- Returns full tweet instruction graph with `extended_entities.media`.

---

## 6. Production Challenges & Resolutions

### 6.1 Algorithmic Syndication Token Calculation
Twitter's syndication endpoint (`cdn.syndication.twimg.com/tweet-result`) rejects unauthenticated queries unless accompanied by a calculated token. Any DL computes this client-side using mathematical projection:
```kotlin
fun calculateSyndicationToken(id: String): String {
    val num = id.toDoubleOrNull() ?: return "x"
    val n = (num / 1e15) * Math.PI
    // Project and convert fractional precision into base-36 string
}
```

### 6.2 Canonical X / Twitter Link Formats
- **Standard Tweet**: `https://x.com/{username}/status/{tweet_id}`
- **Legacy Domain**: `https://twitter.com/{username}/status/{tweet_id}`
- **Mobile URLs**: `https://mobile.twitter.com/{username}/status/{tweet_id}`
- **Shortlinks**: `https://t.co/{token}` (Follows 302 redirects)


