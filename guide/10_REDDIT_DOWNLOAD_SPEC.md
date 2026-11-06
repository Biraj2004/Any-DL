# 10. Reddit Media Download Protocol Specification

Reddit hosts user-submitted media across various subreddits and formats, including native video posts (`v.redd.it`), multi-image photo galleries, and single-image posts.

This document specifies how **Any DL** extracts media from Reddit links without third-party APIs or server proxies.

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
Canonical URL & Shortcode Isolation (Follows /s/ redirects)
      │
      ├─► Strategy 1: Public Embed Player API (`embed.reddit.com`)
      │     └─► Highest reliability, unblocked, provides muxed progressive MP4s
      │
      ├─► Strategy 2: RSS Feed Protocol (`.rss` crawler endpoint)
      │     └─► Light XML payload with CDATA media references
      │
      ├─► Strategy 3: Direct JSON API (`.json?raw_json=1` + over18 cookie)
      │     └─► Structured JSON with media_metadata and reddit_video
      │
      ├─► Strategy 4: Old Reddit JSON (`old.reddit.com/.../.json` + over18 cookie)
      │     └─► Legacy JSON format bypassing modern rate limits
      │
      └─► Strategy 5: OpenGraph & Shreddit Player SSR
            └─► HTML scraping fallback for edge cases
```

---

## 3. Tier 1: Public Embed Player API Protocol

### 3.1 Background & Unblocked Access
In recent platform updates, Reddit restricted direct unauthenticated `.json` requests on `www.reddit.com` with `HTTP 403: Blocked`. However, Reddit's official embedded widget (`https://embed.reddit.com/r/{sub}/comments/{id}/`) remains publicly accessible without authentication.

### 3.2 Endpoint Construction
```http
GET https://embed.reddit.com/r/{subreddit}/comments/{postId}/
User-Agent: Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36
Accept: text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8
```

### 3.3 Video Stream Extraction (`packaged-media-json`)
Native Reddit video embeds render a `<shreddit-player>` tag with an HTML-escaped `packaged-media-json` attribute containing progressive muxed MP4 streams:

```json
{
  "playbackMp4Url": "https://packaged-media.redd.it/{hash}/pb/m2-res_1280p.mp4?m=DASHPlaylist.mpd&...",
  "resolution": "1280p",
  "hasAudio": true
}
```

Any DL selects the highest available progressive stream (e.g. 1080p or 1280p HD). Because these streams are served from `packaged-media.redd.it`, audio and video are pre-muxed in a standard progressive MP4 container with stereo AAC audio, eliminating the need for client-side DASH assembly or FFmpeg.

### 3.4 Image Extraction & Full-Resolution Enhancement
Reddit embed pages provide image previews hosted on `preview.redd.it` (e.g. `https://preview.redd.it/{token}-v0-{id}.jpeg?width=640&...`).

Any DL parses the original image token and transforms it to the lossless, uncompressed full-resolution CDN source:
```
https://preview.redd.it/...-v0-{id}.jpeg -> https://i.redd.it/{id}.jpeg
```
This guarantees the user receives the original full-fidelity image as uploaded by the author.

---

## 4. Tier 2: RSS Feed Protocol

Reddit generates public RSS feeds by appending `.rss` to any post or subreddit URL:
```
https://www.reddit.com/r/{subreddit}/comments/{id}/.rss
```
Crawler User-Agents receive XML containing the post title, author name, and CDATA description with embedded media links, providing an immediate unblocked fallback.

---

## 5. Tier 3 & 4: Direct & Old Reddit JSON with Age Verification

For standard and legacy endpoints:
```http
GET https://www.reddit.com/comments/{id}.json?raw_json=1
Cookie: over18=1
```
Injecting `Cookie: over18=1` bypasses the Reddit NSFW gate that redirects unauthenticated users to `/login/?reason=lor2`.

---

## 6. Production Challenges & Resolutions

### 6.1 Mobile Share Links & Shortlink Redirection
Mobile Reddit applications export URLs with a shortened share token: `https://www.reddit.com/r/{sub}/s/{shareId}`.
- *Problem*: Naive scrapers treating `/s/` as a post ID fail because `/s/{shareId}` is a temporary redirect route.
- *Resolution*: `UnifiedExtractorEngine.kt` recognizes `/s/` links and resolves them via HTTP 302 redirection before extractor routing.

### 6.2 The Unauthenticated 403 Block
- *Problem*: Direct requests to `www.reddit.com/.../.json` return `HTTP 403: Blocked` to all non-logged-in clients.
- *Resolution*: Shifted primary extraction tier to `embed.reddit.com`, which serves `packaged-media-json` with zero authentication barriers.

### 6.3 Split DASH Streams vs. Progressive MP4
- *Problem*: Reddit DASH streams split video and audio tracks, resulting in silent video downloads.
- *Resolution*: Extraction targets `packaged-media.redd.it` and `fallback_url`, which provide fully muxed progressive MP4 containers with stereo AAC audio.

### 6.4 Canonical Link Formats
- **Post Permalinks**: `https://www.reddit.com/r/{subreddit}/comments/{id}/{title}/`
- **Short Share Links**: `https://www.reddit.com/r/{subreddit}/s/{shareId}`
- **Direct Shortlinks**: `https://redd.it/{id}`
- **Video Shortlinks**: `https://v.redd.it/{id}`
- **Gallery Links**: `https://www.reddit.com/gallery/{id}`
