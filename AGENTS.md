# AGENTS.md: Developer & Agent Engineering Manual for Any DL

**Application Name:** Any DL (Universal 5-in-1 Media Downloader)  
**Package Identifier:** `com.anydl.app`  
**Developer & Maintainer:** Biraj • Any DL Studio  
**Target Environment:** Android 8.0+ to Latest Android (API 26+)  
**Primary Language & UI:** Kotlin 2.0.0, Jetpack Compose, Material Design 3  

---

## 1. Project Mission & Foundational Philosophy

### 1.1 What Any DL Is
Any DL is an open, high-performance, ad-free 5-in-1 client-side media downloader for Android. It enables users to fetch and store public media from:
1. **Instagram** (Reels, Videos, Photos, Carousels, Audio tracks)
2. **X.com / Twitter** (Progressive MP4 variants up to 1080p, original images)
3. **Facebook** (High-Definition progressive MP4 streams)
4. **Threads** (Video clips, multi-image posts)
5. **Reddit** (v.redd.it progressive MP4 streams, multi-image galleries, direct images)

### 1.2 Why Any DL Exists
Commercial downloader utilities distributed on app stores are heavily compromised by monetization bloat:
- They embed up to 28 distinct third-party advertising SDKs and tracking frameworks.
- Their distribution packages swell to over 92 MB across 12 DEX files.
- They employ aggressive full-screen interstitials, subscription paywalls, and telemetry.

Any DL proves that an enterprise-grade utility can be engineered from scratch with:
- **0 Advertisements**: Zero ad networks, zero popups, zero banners.
- **Zero Telemetry**: No third-party trackers, no crash analytics beacons, no user profiling.
- **Micro Footprint**: ~1.65 MB release APK (over 98.2% size reduction) on a single clean DEX.
- **Complete Privacy**: Direct on-device streaming from public CDNs to Android Scoped Storage without cloud intermediaries.

---

## 2. Inviolable Agent Rules & Constraints

Any AI coding agent or engineer working in this repository must strictly obey these mandatory rules without exception:

1. **Strictly Zero Unicode Emojis**:
   - Never insert emojis into any Markdown file (`.md`), code comments, commit messages, or UI string resources.
   - Use plain ASCII characters, bullet points (`•`, `-`), or alphanumeric headers instead.

2. **No Competitor Name Mentions**:
   - Never write or mention the commercial competitor app name in any public commit, documentation, or code comment.
   - Refer only to "commercial utilities", "traditional benchmarks", or "legacy alternatives".

3. **Project Attribution**:
   - Always preserve and enforce developer attribution to **Biraj • Any DL Studio** in all UI screens, legal documents, manifests, and guides.

4. **Zero Ads & Zero Trackers Guarantee**:
   - Never introduce any advertising SDK, mediation adapter, or analytics tracker.
   - Maintain the explicit removal of the Google Advertising ID (`AD_ID`) in `AndroidManifest.xml`.

5. **Android Scoped Storage Compliance**:
   - Never request `MANAGE_EXTERNAL_STORAGE` or broad filesystem permissions.
   - All media files must be written strictly to `Phone Storage/Downloads/Any DL Downloads/` via the standard Android `MediaStore` API.

6. **Strict YouTube Non-Support**:
   - In strict compliance with Section 4.4 of the Google Play Developer Distribution Agreement, never implement YouTube downloading logic.
   - Reject YouTube URLs at the input classifier level.

7. **Root Release Directory Automation**:
   - Always place or copy freshly built release artifacts into the root `APK Release/` folder.
   - The Gradle build configuration automatically copies `AnyDL-v${versionName}-release.apk` (e.g., `AnyDL-v1.0.1-release.apk`) and `AnyDL-v${versionName}-release.aab` upon completing `assembleRelease` or `bundleRelease`.

---

## 3. Technology Stack & Architectural Patterns

| Layer | Technology | Rationale |
| :--- | :--- | :--- |
| **Language** | Kotlin 2.0.0 | Type safety, coroutines, structured concurrency, modern language features. |
| **UI Framework** | Jetpack Compose + Material 3 | Declarative UI, reactive state binding, hardware-accelerated rendering. |
| **Architecture** | Single-Activity Clean Architecture | MVVM with Coroutines, unidirectional data flow, separation of concerns. |
| **Local Database** | AndroidX Room 2.6 (SQLite) | Offline-first persistence for download history and query cache. |
| **Async Operations** | AndroidX WorkManager 2.9 | Battery-optimized background tasks using `DATA_SYNC` Foreground Services. |
| **Networking** | OkHttp 4.12 + Kotlinx Serialization | Resilient HTTP/2 & TLS 1.3 client with configurable timeouts and connection pooling. |
| **Image Pipeline** | Coil 3 (Compose) | Coroutine-first asynchronous image loading and memory caching. |
| **Media Playback** | AndroidX Media3 ExoPlayer 1.3 | Hardware-accelerated in-app progressive MP4 and audio playback. |
| **Minification** | R8 + ProGuard | Bytecode shrinking, dead-code stripping, resource optimization, single DEX output. |

---

## 4. Repository Structure & Codebase Map

```
Any DL/
├── .gitignore                          # Clean Android, Gradle, IDE, and binary ignore rules
├── AGENTS.md                           # Master context and rules for AI agents (this document)
├── build.gradle.kts                    # Root build configuration
├── settings.gradle.kts                 # Module definitions and repository settings
├── gradle.properties                   # JVM optimization and AndroidX configuration
├── gradlew & gradlew.bat               # Gradle 8.9 wrapper binaries
├── README.md                           # Master public documentation
├── LICENSE                             # GNU Affero General Public License v3.0 (GNU AGPLv3)
├── SECURITY.md                         # Defensive security policy and vulnerability disclosure protocol
├── CONTRIBUTING.md                     # Contribution guidelines, zero-ad rules, and PR standards
├── LEGAL.md                            # DMCA takedown procedure, Fair Use, nominative fair use
├── PRIVACY_POLICY.md                   # Google Play-compliant zero-data collection policy
├── TERMS_AND_CONDITIONS.md             # Terms of service and personal archival regulations
├── APK Release/                        # Root destination folder for production binaries
│   ├── AnyDL-v1.0.4-release.apk        # Release standalone APK
│   └── AnyDL-v1.0.4-release.aab        # Google Play App Bundle
├── assets/                             # Brand assets and marketing collateral
│   ├── app_icon.svg                    # Vector app brand mark
│   ├── icon_512.png                    # 512x512 Google Play launcher icon
│   ├── banner.svg                      # Vector banner artwork
│   ├── banner.png                      # 1024x500 Google Play feature graphic
│   └── logo.svg                        # Transparent brand symbol
├── guide/                              # Comprehensive engineering documentation suite
│   ├── 01_APK_REVERSE_ENGINEERING_FINDINGS.md
│   ├── 02_CORE_WORKFLOW_AND_DOWNLOAD_ENGINE.md
│   ├── 03_AD_COMPONENTS_AND_TELEMETRY_INVENTORY.md
│   ├── 04_ANY_DL_ARCHITECTURE_AND_BRANDING.md
│   ├── 05_REPLICATION_AND_DEVELOPMENT_ROADMAP.md
│   ├── 06_INSTAGRAM_DOWNLOAD_SPEC.md
│   ├── 07_X_TWITTER_DOWNLOAD_SPEC.md
│   ├── 08_FACEBOOK_DOWNLOAD_SPEC.md
│   ├── 09_THREADS_DOWNLOAD_SPEC.md
│   ├── 10_REDDIT_DOWNLOAD_SPEC.md
│   ├── 11_GOOGLE_PLAY_STORE_READINESS_GUIDE.md
│   └── README.md
└── app/                                # Android Application Module
    ├── build.gradle.kts                # Application dependencies, R8 rules, and copy task
    ├── proguard-rules.pro              # R8 minification and keep rules
    └── src/main/
        ├── AndroidManifest.xml         # Manifest, permissions, share intent receiver
        ├── java/com/anydl/app/
        │   ├── AnyDlApplication.kt     # Application class initializing WorkManager
        │   ├── MainActivity.kt         # Single-activity host and primary UI container
        │   ├── ShareDialogActivity.kt  # Floating modal bottom sheet for share intents
        │   ├── core/
        │   │   ├── database/           # Room Database, DAOs, and entities
        │   │   ├── model/              # Domain models (Platform, MediaType, MediaItem)
        │   │   └── network/            # OkHttp singleton and network client
        │   ├── data/
        │   │   ├── extractor/          # 5-in-1 Media Extractors
        │   │   │   ├── PlatformClassifier.kt   # Regex platform router & shortcode extractor
        │   │   │   ├── MediaExtractor.kt       # Common extractor interface
        │   │   │   ├── InstagramExtractor.kt   # Meta crawler SSR & JSON stream extractor
        │   │   │   ├── TwitterXExtractor.kt    # X Syndication API parser
        │   │   │   ├── FacebookExtractor.kt    # Facebook SSR stream parser
        │   │   │   ├── ThreadsExtractor.kt     # Threads hydration parser
        │   │   │   ├── RedditExtractor.kt      # Reddit JSON API & gallery parser
        │   │   │   └── UnifiedExtractorEngine.kt# Engine delegating to platform extractors
        │   │   └── repository/         # DownloadRepository managing WorkManager & Room
        │   ├── service/
        │   │   ├── DownloadNotificationHelper.kt # Grouped notifications & Gallery tap-to-open
        │   │   ├── DownloadWorker.kt   # WorkManager CoroutineWorker for file transfers
        │   │   └── MediaStoreSaver.kt  # Android Scoped Storage MediaStore persistence
        │   └── ui/
        │       ├── components/         # Reusable Compose components (MediaPreviewCard, TopBar)
        │       ├── downloads/          # DownloadsScreen (Library tab launching default Gallery/Player)
        │       ├── home/               # HomeScreen (URL paste, format chips, preview)
        │       ├── navigation/         # AppNavigation (3-tab bottom bar: Downloader, Library, Settings)
        │       ├── settings/           # SettingsScreen (preferences, legal dialogs, storage path)
        │       └── theme/              # Color, Theme, Type (Obsidian, Cyan, Indigo M3 palette)
        └── res/                        # Vector drawables, adaptive icons, themes, strings
```

---

## 5. Media Extraction Protocols & Engine Deep Dive

### 5.1 Instagram Extraction (`InstagramExtractor.kt`)
1. **Supported Link Structures**:
   - Standard Posts: `https://www.instagram.com/p/{shortcode}/`
   - Reels: `https://www.instagram.com/reel/{shortcode}/` or `/reels/{shortcode}/`
   - Share Links: `https://www.instagram.com/share/p/{shortcode}/` or `/share/{shortcode}/`
   - Stories & Audio Tracks: `https://www.instagram.com/reels/audio/{audioId}/`
2. **Key Challenge - Collaborative Carousels**:
   - Posts co-authored by multiple creators (`author and X others`) hide child items inside `edge_sidecar_to_children.edges` or omit them entirely from unauthenticated crawler SSR HTML (only rendering a single cover photo in `og:image`).
   - *Resolution*: Multi-tier crawler orchestration. If Strategy 1 produces only a single photo, it is preserved as `singlePhotoFallback` while querying Strategy 2 (Polaris Logged-Out GraphQL with `doc_id: 27130156389949648`) and Strategy 3 (Instagram Private Media Info API). When any downstream strategy extracts multi-slide arrays (`size > 1`), the full carousel is returned.
3. **Key Challenge - Gated, Age-Restricted & Session-Restricted Posts**:
   - Posts containing licensed/copyrighted audio tracks, age-restricted content, or restricted collaborator audiences return `{"error":1357031,"errorSummary":"This content is no longer available"}` or an empty `httpErrorPage` to unauthenticated web crawlers while remaining visible inside a signed-in Instagram mobile app.
   - *Resolution*: Canonical endpoint resolution preserves URL query tokens (e.g. `img_index`, `obrf`) and provides descriptive user error handling detailing that Meta is enforcing a session/restriction block on that item.
4. **Regex & Entity Parsing**:
   - Embedded JSON scripts escape slashes as `\/` and query characters as `\u0025`, `\u0026`. All URLs are normalized via `cleanEscapedUrl()` and titles unescaped with `HtmlEntityDecoder`.
5. **Progressive Stream Priority**:
   - Progressive streams with muxed H.264 video and stereo AAC audio are prioritized by matching `xpv_progressive` or base64 `vencode_tag=xpv_progressive`.

### 5.2 X (Twitter) Extraction (`TwitterXExtractor.kt`)
1. **Supported Link Structures**:
   - Web Status: `https://x.com/{username}/status/{tweet_id}` or `https://twitter.com/{username}/status/{tweet_id}`
   - Mobile & Short URLs: `https://mobile.twitter.com/...`, `https://t.co/{token}`
2. **Key Challenge - Algorithmic Syndication Token**:
   - Syndication CDN endpoints (`cdn.syndication.twimg.com/tweet-result`) reject unauthenticated requests without an active token.
   - *Resolution*: Calculated mathematical token: `(id / 1e15) * Math.PI` converted to base-36 string.
3. **Quality Maximization**:
   - For photos, extracts image CDN URLs and appends `?format={ext}&name=orig` to bypass JPEG compression.
   - For videos, parses the `variants` array and selects the highest bitrate progressive MP4 stream (up to 1080p HD).

### 5.3 Facebook Extraction (`FacebookExtractor.kt`)
1. **Supported Link Structures**:
   - Reels: `https://www.facebook.com/reel/{reel_id}` or `https://www.facebook.com/share/r/{share_id}/`
   - Watch & Videos: `https://www.facebook.com/watch/?v={video_id}` or `https://www.facebook.com/{user}/videos/{id}`
   - Short Links: `https://fb.watch/{hash}/`
2. **Key Challenge - HTTP 400 on Redirects & Muted DASH Streams**:
   - Share links (`/share/r/...`) return HTTP 400 when requested with desktop User-Agents. In addition, raw video streams often split video and audio into separate DASH tracks.
   - *Resolution*: Resolved canonical URLs using crawler User-Agent (`facebookexternalhit/1.1`) to obtain standard `/reel/{id}/` endpoints. Prioritized progressive streams from `browser_native_hd_url` and `playable_url_quality_hd` containing muxed stereo AAC audio. Extracted dedicated audio-only streams from DASH `<Representation mimeType="audio/mp4">`.

### 5.4 Threads Extraction (`ThreadsExtractor.kt`)
1. **Supported Link Structures**:
   - Post URLs: `https://www.threads.net/@{username}/post/{shortcode}` or `https://www.threads.com/@{username}/post/{shortcode}`
   - Shortlinks: `https://www.threads.net/t/{shortcode}`
   - Share Links: `https://www.threads.com/share/{share_token}`
2. **Key Challenge - Feed Post Leaks**:
   - Threads HTML pages bundle multiple recommended posts from unrelated feeds in hydration JSON scripts, causing naive parsers to extract an unintended video.
   - *Resolution*: Resolves 302 share redirects to the canonical user post path, isolates the shortcode, converts it to numeric media ID (`shortcodeToMediaId`), and enforces strict `findTargetPost` filtering so only the target post's items are returned.

### 5.5 Reddit Extraction (`RedditExtractor.kt`)
1. **Supported Link Structures**:
   - Subreddit Posts: `https://www.reddit.com/r/{sub}/comments/{id}/{slug}/`
   - Mobile Share Links: `https://www.reddit.com/r/{sub}/s/{shareId}`
   - Shortlinks: `https://redd.it/{id}` or `https://v.redd.it/{id}`
   - Galleries: `https://www.reddit.com/gallery/{id}`
2. **Key Challenge - Unauthenticated API Blocks & Split Video Streams**:
   - Reddit completely blocked unauthenticated `.json` requests on `www.reddit.com` with `HTTP 403: Blocked`, and redirects NSFW subreddits to login pages. Furthermore, native Reddit video streams (`v.redd.it`) traditionally separate video and audio tracks.
   - *Resolution*: Multi-tier modern embed engine:
     - Strategy 1: Public Embed Player API (`https://embed.reddit.com/r/{sub}/comments/{id}/`). Parses `<shreddit-player>` with `packaged-media-json`, yielding direct progressive MP4 streams from `packaged-media.redd.it` with muxed stereo AAC audio at multiple resolutions (1080p, 720p, 480p).
     - Strategy 2: High-resolution image transformation: converts compressed `preview.redd.it` URLs directly to lossless `i.redd.it/{id}.{ext}` original files.
     - Strategy 3: Mobile share redirection: resolves `/s/{shareId}` links directly to canonical comment endpoints in `UnifiedExtractorEngine.kt`.
     - Strategy 4: Fallback strategies including unblocked RSS feeds, age-gate cookie injection (`Cookie: over18=1`), and OpenGraph SSR parsing.

---

## 6. Storage Pipeline & MediaStore Architecture

Media files must always be saved into standard public directories without requiring dangerous runtime permissions:

```
Phone Storage (Internal Storage)
└── Downloads
    └── Any DL Downloads
        ├── Any DL Videos   (Reels, MP4 clips, Facebook & X videos)
        ├── Any DL Images   (Carousel slides, Instagram & Threads photos)
        └── Any DL Audio    (Extracted MP3 audio tracks)
```

### MediaStore Insertion Protocol (`MediaStoreSaver.kt`)
1. On Android 10+ (API 29+), insert a record into `MediaStore.Downloads` or `MediaStore.Video.Media` with:
   - `RELATIVE_PATH`: `"Downloads/Any DL Downloads/Any DL Videos"`
   - `IS_PENDING = 1`: Prevents other apps from reading partial transfers.
2. Stream incoming bytes from OkHttp `ResponseBody.byteStream()` directly to `ContentResolver.openOutputStream(uri)`.
3. Update `IS_PENDING = 0` upon transfer completion.
4. Trigger `MediaScannerConnection.scanFile()` to notify the system MediaStore so files immediately appear in the user's gallery and file manager.

---

## 7. Build & Release Automation

### 7.1 Automated Artifact Copy Task
The application `build.gradle.kts` defines an automated lifecycle hook:

```kotlin
val copyReleaseArtifactsTask = tasks.register("copyReleaseArtifacts") {
    doLast {
        val rootDir = project.rootDir
        val targetDir = File(rootDir, "APK Release")
        if (!targetDir.exists()) targetDir.mkdirs()

        val apkFile = File(layout.buildDirectory.asFile.get(), "outputs/apk/release/app-release.apk")
        if (apkFile.exists()) {
            apkFile.copyTo(File(targetDir, "AnyDL-v${android.defaultConfig.versionName}-release.apk"), overwrite = true)
        }

        val aabFile = File(layout.buildDirectory.asFile.get(), "outputs/bundle/release/app-release.aab")
        if (aabFile.exists()) {
            aabFile.copyTo(File(targetDir, "AnyDL-v${android.defaultConfig.versionName}-release.aab"), overwrite = true)
        }
    }
}

afterEvaluate {
    tasks.findByName("assembleRelease")?.finalizedBy(copyReleaseArtifactsTask)
    tasks.findByName("bundleRelease")?.finalizedBy(copyReleaseArtifactsTask)
}
```

Whenever you run:
- `./gradlew assembleRelease`: Generates release APK and automatically copies it to `APK Release/AnyDL-v${versionName}-release.apk` (e.g., `AnyDL-v1.0.1-release.apk`).
- `./gradlew bundleRelease`: Generates release AAB and automatically copies it to `APK Release/AnyDL-v${versionName}-release.aab` (e.g., `AnyDL-v1.0.1-release.aab`).

---

## 8. Common Pitfalls & Agent Debugging Checklist

1. **Regex Failures on Escaped HTML**:
   - Problem: In Instagram SSR responses, URLs appear as `https:\/\/instagram.f...`.
   - Bug: Using character class `[^"'\s<>\\]` immediately stops matching on the first backslash.
   - Fix: Allow backslashes in the URL pattern and pass the raw match through `cleanEscapedUrl()` to replace `\/` with `/` and decode unicode entities.

2. **DASH vs. Progressive Video**:
   - Problem: DASH manifests contain separate video-only and audio-only representations.
   - Fix: Always inspect the URL for progressive flags (`xpv_progressive` or base64 `vencode_tag=xpv_progressive`). Progressive streams have video and audio muxed into a single playable MP4.

3. **Android 14+ Foreground Service Crashes**:
   - Problem: Foreground services without a type crash on Android 14 (API 34+).
   - Fix: Always specify `FOREGROUND_SERVICE_TYPE_DATA_SYNC` in both `AndroidManifest.xml` and when calling `setForeground(ForegroundInfo(..., ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC))`.

4. **Selection Checkmark Badge Visual Polish**:
   - Problem: Using `Icons.Default.CheckCircle` has a transparent cutout checkmark, which allows underlying thumbnail image colors to bleed through ("bg-less" tick).
   - Fix: Use a circular badge surface with `Icons.Default.Check` tinted solid `Color.White` on a solid primary background with an explicit border.

5. **Button Typography Truncation**:
   - Problem: Verbose labels like "Original Quality" and "Download (N Selected)" truncate on compact widths ("Original ...", "Download (N Sel...").
   - Fix: Use concise typography ("Original", "Download (N)", "Select Items", "Download Video", "Download Audio").

6. **Clean Codebase Verification**:
   - Run compliance checks before committing to ensure:
     - 0 emojis in any `.md` or `.kt` file.
     - 0 occurrences of the competitor name.
     - All build outputs are ignored by `.gitignore`.
