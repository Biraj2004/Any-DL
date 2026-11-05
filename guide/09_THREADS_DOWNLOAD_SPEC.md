# 09. Threads Media Download Protocol Specification

## 1. Overview
Threads (by Meta / Instagram) shares much of its underlying backend architecture with Instagram. Threads posts can contain text, multiple high-resolution images, full-length videos, and multi-item carousels.

This document specifies how **Any DL** extracts media from Threads links.

---

## 2. URL Classification & Identifier Extraction

### 2.1 Supported URL Patterns
```
https://www.threads.net/@{username}/post/{post_id}
https://threads.net/@{username}/post/{post_id}
https://www.threads.net/t/{shortcode}
https://threads.net/t/{shortcode}
```

### 2.2 Extraction Regex
```kotlin
val THREADS_URL_REGEX = Regex("""https?://(?:www\.)?threads\.net/(?:@[\w._]+/post/|t/)([A-Za-z0-9_-]+)""")
val postIdentifier = THREADS_URL_REGEX.find(url)?.groupValues?.get(1)
```

---

## 3. Tier 1: Threads GraphQL & Web Info API

Threads utilizes Meta's GraphQL infrastructure. Requests made with Threads' dedicated public web app ID are answered directly by Meta's edge servers.

### 3.1 HTTP Request Specification
- **Method**: `GET`
- **URL**: `https://www.threads.net/t/{post_identifier}`
- **Headers**:
  ```http
  User-Agent: Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36
  X-IG-App-ID: 238260118697367
  X-ASBD-ID: 129477
  Accept: text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8
  Referer: https://www.threads.net/
  Sec-Fetch-Dest: document
  Sec-Fetch-Mode: navigate
  Sec-Fetch-Site: same-origin
  ```
> **Note**: `X-IG-App-ID: 238260118697367` is the official client ID for Threads Web.

### 3.2 Parsing Hydration Payload
The server response contains embedded hydration JSON in `<script type="application/json" data-sjs>` tags:

```json
{
  "data": {
    "data": {
      "containing_thread": {
        "thread_items": [
          {
            "post": {
              "id": "3456789123456789012",
              "caption": { "text": "Exciting updates on Threads! " },
              "user": {
                "username": "developer",
                "profile_pic_url": "https://..."
              },
              "video_versions": [
                {
                  "type": 101,
                  "url": "https://video.threads.net/v/t50.2886-16/sample.mp4",
                  "width": 1080,
                  "height": 1920
                }
              ],
              "image_versions2": {
                "candidates": [
                  {
                    "url": "https://scontent.cdninstagram.com/v/t51.2885-15/...",
                    "width": 1080,
                    "height": 1350
                  }
                ]
              },
              "carousel_media": null
            }
          }
        ]
      }
    }
  }
}
```

### 3.3 Media Extraction Logic
1. **Video Post**: If `video_versions` is not empty, Any DL picks the entry with the highest `width * height` resolution.
2. **Carousel Post**: If `carousel_media` is present, Any DL iterates each item:
   - For image slides: extracts the highest resolution candidate from `image_versions2.candidates`.
   - For video slides: extracts the primary `video_versions` URL.
3. **Single Image Post**: Extracts the highest-resolution candidate from `image_versions2.candidates`.

---

## 4. WorkManager & Storage Execution

Once extracted, Threads media follows the same resilient download pipeline:
- Videos -> saved to `Movies/AnyDL/` with caption and author tag.
- Images -> saved to `Pictures/AnyDL/`.
- MediaStore indexing triggers instant gallery appearance.

