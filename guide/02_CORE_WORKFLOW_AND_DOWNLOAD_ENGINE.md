# 02. Core Workflow & Download Engine Deconstruction

## 1. Overview of the Extraction Architecture

Commercial downloaders typically use a multi-tier fallback architecture to extract media from social platforms without requiring fragile or paid third-party APIs. If one method is rate-limited or blocked, it seamlessly cascades to the next method.

```mermaid
flowchart TD
    A["User Input: Shared or Pasted Instagram URL"] --> B{"URL Classifier"}
    B -->|"Post / Reel"| C["Tier 1: Direct Instagram Web GraphQL API"]
    B -->|"Story / Highlight"| D["Check Authenticated Session"]
    B -->|"Audio Track"| E["Direct Clips Music Endpoint"]

    C -->|"Success (Public Post)"| F["JSON Parser (InstagramFullPostMapper)"]
    C -->|"Requires Auth / Private"| G{"Cookies in CookieStore?"}
    
    G -->|"Yes"| H["Authenticated GraphQL Query"]
    G -->|"No"| I["Prompt Login WebView (Capture ds_user_id, sessionid)"]
    I --> H
    H --> F

    C -->|"Rate Limited / Blocked"| J["Tier 2: Headless HTML Scraping"]
    J -->|"Failed"| K["Tier 3: Fallback Mirrors (igram / sssgram / storiesig)"]
    K --> F

    F --> L["Normalized PostInfo & Media Entities"]
    L --> M["SQLite Database Insertion (Room)"]
    M --> N["WorkManager Queue: DownloadWorker"]
    N --> O["Stream Download via OkHttp to Storage"]
    O --> P["System MediaStore Broadcast & Notification"]
```

---

## 2. URL Classification & Normalization

The analysis reveals the following regular expression patterns used across commercial utilities:

| Media Type | Regex Pattern | Target Identifiers |
| :--- | :--- | :--- |
| **Post** | `^.+instagram\.com/p/([A-Za-z0-9_-]+)/?` | Shortcode (e.g. `DAxYZ123`) |
| **Reel** | `^.+instagram\.com/(?:reel\|reels)/([A-Za-z0-9_-]+)/?` | Shortcode |
| **Story** | `^.+instagram\.com/stories/([A-Za-z0-9._]+)/([0-9]+)/?` | Username + Media ID |
| **Highlight** | `^.+instagram\.com/stories/highlights/([0-9]+)/?` | Highlight Reel ID |
| **Profile** | `^.+instagram\.com/([A-Za-z0-9._]{1,30})/?(?:feed\|reels)?$` | Username |
| **Audio** | `^.+instagram\.com/reels/audio/([0-9]+)/?` | Audio Asset ID |

---

## 3. Tier 1: Direct GraphQL & REST Web APIs

The primary mechanism calls platform internal web API endpoints directly. These endpoints return rich JSON payloads without triggering aggressive bot challenges if formatted with standard browser headers.

### 3.1 Post and Reel Extraction (`InstagramFullPostMapper`)
- **Endpoint**: `https://www.instagram.com/api/graphql` or `https://www.instagram.com/graphql/query/`
- **Internal Operation**: `xdt_api__v1__media__shortcode__web_info`
- **Parameters**: `{"shortcode": "<shortcode>"}`
- **Request Headers Required**:
  ```http
  User-Agent: Mozilla/5.0 (Linux; Android 14; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36
  X-IG-App-ID: 936619743392459
  X-Requested-With: XMLHttpRequest
  Referer: https://www.instagram.com/p/<shortcode>/
  Accept: application/json, text/plain, */*
  ```

#### JSON Response Schema:
```json
{
  "data": {
    "xdt_api__v1__media__shortcode__web_info": {
      "id": "3145123456789",
      "shortcode": "DAxYZ123",
      "media_type": 2, // 1 = Image, 2 = Video, 8 = Carousel / Sidecar
      "caption": { "text": "Post description text..." },
      "owner": {
        "id": "12345678",
        "username": "creator_handle",
        "full_name": "Creator Name",
        "profile_pic_url": "https://..."
      },
      "display_url": "https://instagram.f.../thumbnail.jpg",
      "video_url": "https://instagram.f.../video.mp4",
      "carousel_media": [
        {
          "id": "3145123456790",
          "media_type": 1,
          "display_url": "https://instagram.f.../slide_1.jpg"
        },
        {
          "id": "3145123456791",
          "media_type": 2,
          "video_url": "https://instagram.f.../slide_2.mp4",
          "display_url": "https://instagram.f.../slide_2_thumb.jpg"
        }
      ]
    }
  }
}
```

### 3.2 Stories and Highlights (`InstagramFullStoriesMapper` / `InstagramFullStoriesV2Mapper`)
- **Operations**:
  - `xdt_api__v1__feed__reels_media`: Fetches active 24-hour stories for user.
  - `xdt_api__v1__feed__reels_media__connection`: Paginates highlight collections.
- **Parameters**: `{"user_ids": ["<user_id>"]}` or `{"reel_ids": ["highlight:<highlight_id>"]}`

### 3.3 Audio Extraction (`InstagramAudioMapper`)
- **Endpoint**: `https://www.instagram.com/api/v1/clips/music/`
- **Parameters**: `{"audio_cluster_id": "<audio_id>"}`
- **Result**: Direct CDN URL for `.m4a` / `.mp3` audio track.

---

## 4. Tier 2: Headless HTML & Script Tag Extraction

When direct API requests receive an authentication block or return HTML instead of JSON:
1. The app requests the URL with standard browser headers (`GET https://www.instagram.com/p/<shortcode>/`).
2. It parses the returned HTML document for embedded hydration payloads:
   - `<script type="application/json" data-sjs>...</script>`
   - `window.__additionalDataLoaded('extra', {...})`
   - OpenGraph meta tags: `<meta property="og:video" content="..." />`, `<meta property="og:image" content="..." />`.
3. Regex extraction recovers `video_url`, `display_url`, `caption`, and user details directly from the SSR JSON tree.

---

## 5. Tier 3: Third-Party Scraper Fallbacks

When platform endpoints introduce CAPTCHA challenges or temporary rate limits, secondary fallback scrapers are utilized:

1. **iGram World (`https://igram.world/`)**:
   - Headers: `Origin: https://igram.world`, `Referer: https://igram.world/`, `Cookie: vidclear_session=...; XSRF-TOKEN=...`
   - POST request with target URL returns sanitized direct CDN video and image URLs.
2. **SSSGram API (`https://api.sssgram.com/st-tik/token/`)**:
   - Generates retrieval tokens for reels and carousel items.
3. **StoriesIG (`https://storiesig.info/api/ig/highlights/`)**:
   - Secondary resolver for public highlights without needing an account.

---

## 6. Authentication & Cookie Capture Engine

For private profiles or stories requiring login:
1. The app displays an Android `WebView` pointing to the login page.
2. A `CookieManager` listener inspects every cookie change for key authorization tokens:
   - `ds_user_id`: Numeric User ID.
   - `sessionid`: Active authenticated session token.
   - `csrftoken`: Cross-Site Request Forgery security token.
   - `shbid` / `shbts`: Session validation hashes.
3. Once all tokens are present:
   - The cookies are persisted into the local database / encrypted preferences.
   - An `Interceptor` attaches the `Cookie` string to all future requests.
   - The user is notified of successful authentication and the WebView automatically closes.

---

## 7. Media Download & WorkManager Pipeline

Once `PostInfo` and `List<Media>` are extracted:
1. Tasks are scheduled through AndroidX `WorkManager`:
   - Unique work name: `download_<instagram_media_id>`.
   - Constraints: `NetworkType.CONNECTED` (with optional Wi-Fi only setting).
2. `DownloadWorker` executes:
   - Opens an OkHttp streaming connection (`body().byteStream()`).
   - Writes directly to disk using buffered I/O (8 KB chunks).
   - Updates progress in Room DB (`DownloadPostInfo.progress`).
   - Updates foreground notification with interactive progress bar.
3. Media is saved to public storage using Android `MediaStore`:
   - Videos -> `MediaStore.Video.Media` (`Movies/AnyDL` or `Download/AnyDL`).
   - Photos -> `MediaStore.Images.Media` (`Pictures/AnyDL` or `Download/AnyDL`).
   - Tags MIME type, title, and timestamp so gallery apps index it immediately.

