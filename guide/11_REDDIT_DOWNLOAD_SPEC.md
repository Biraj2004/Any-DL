# 11. Reddit Media Download Protocol Specification

Reddit hosts user-submitted media across various subreddits and formats, including native video posts (`v.redd.it`), multi-image photo galleries, and single-image posts.

This document specifies how **Any DL** extracts media from Reddit links.

---

## 1. Supported Reddit Link Structures

Any DL recognizes and resolves all major Reddit URL variations:
1. Standard web posts: `https://www.reddit.com/r/{subreddit}/comments/{id}/{slug}/`
2. Mobile short links: `https://www.reddit.com/r/{subreddit}/s/{shareId}`
3. Shortened permalinks: `https://redd.it/{id}`
4. Video shortlinks: `https://v.redd.it/{id}`
5. Gallery URLs: `https://www.reddit.com/gallery/{id}`

---

## 2. Extraction Pipeline Architecture

Reddit extraction in Any DL implements a resilient multi-tier fallback architecture:

```
Reddit URL Input
      │
      ▼
Canonical URL & Shortcode Isolation
      │
      ├─► Strategy 1: Direct JSON API (`.json?raw_json=1`)
      │     └─► Fast, unauthenticated, provides full structured payload
      │
      ├─► Strategy 2: Old Reddit Endpoint (`old.reddit.com/.../.json`)
      │     └─► Resilient JSON fallback if modern endpoints rate-limit
      │
      └─► Strategy 3: OpenGraph & Shreddit Player SSR
            └─► HTML scraping fallback for edge cases
```

---

## 3. Tier 1: Direct JSON API Protocol

### Request Construction
Reddit allows public programmatic inspection by appending `.json` to canonical permalinks:

```
GET https://www.reddit.com/by_id/t3_{id}.json?raw_json=1
User-Agent: Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36
Accept: application/json
```

### Video Extraction
Native Reddit videos (`v.redd.it`) provide progressive fallback streams within `secure_media` or `media`:

```json
"reddit_video": {
    "fallback_url": "https://v.redd.it/{id}/DASH_1080.mp4?source=fallback",
    "height": 1080,
    "width": 1920,
    "duration": 45,
    "is_gif": false
}
```

Any DL selects `fallback_url` directly for progressive MP4 download.

### Multi-Image Gallery Extraction
Reddit photo galleries contain an ordered `gallery_data.items` array and a `media_metadata` dictionary:

```json
"gallery_data": {
    "items": [
        { "media_id": "item1_id", "id": 1 },
        { "media_id": "item2_id", "id": 2 }
    ]
},
"media_metadata": {
    "item1_id": {
        "status": "valid",
        "e": "Image",
        "m": "image/jpg",
        "s": {
            "u": "https://preview.redd.it/item1_id.jpg?width=1080&...",
            "x": 1080,
            "y": 1350
        }
    }
}
```

Any DL iterates over each item in `gallery_data.items`, resolving the full-resolution image URL from `s.u` or `s.gif`, and builds card-based selectable items.

---

## 4. Tier 2: OpenGraph SSR HTML Fallback

When JSON endpoints are unavailable or require session context:
- Extract `og:video` and `og:video:secure_url` for video streams.
- Extract `<shreddit-player src="...">` attributes.
- Extract `og:image` for single photo submissions.

