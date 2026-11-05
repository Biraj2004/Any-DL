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
│   ├── AnyDL-v1.0.3-release.apk        # Release standalone APK
│   └── AnyDL-v1.0.3-release.aab        # Google Play App Bundle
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
        │   ├── ShareDialogActivity.kt  # Seal-style floating modal bottom sheet for share intents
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
1. **Shortcode Isolation**: Extracts shortcode from URLs (`/p/{code}/`, `/reel/{code}/`, `/reels/{code}/`).
2. **Strategy 1: Meta Crawler SSR**:
   - Request canonical URL with crawler User-Agent: `facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)`.
   - Meta returns unauthenticated SSR HTML containing OpenGraph metadata and JSON manifests.
   - **Critical Parsing Nuance**: URLs inside embedded JSON are escaped with backslashes (`\/`) and unicode query parameters (`\u0025`, `\u0026`). Regexes must permit backslashes in character classes.
   - Progressive streams with combined H.264 video and AAC audio are prioritized by matching `xpv_progressive` or base64 `eyJ2ZW5jb2RlX3RhZyI6Inhwdl9wcm9ncmVzc2l2ZS`.
3. **Strategy 2: Polaris Logged-Out GraphQL**:
   - Posts to `https://www.instagram.com/api/graphql` using `doc_id: 27130156389949648` with numeric `media_id` decoded from base64url shortcode.
4. **Strategy 3: Mobile Media Info API**:
   - Queries `https://i.instagram.com/api/v1/media/{mediaId}/info/` with standard Android Instagram app headers.
5. **Strategy 4: Web Info GraphQL**:
   - Authenticated fallback with session cookies if the user has connected credentials.

### 5.2 X (Twitter) Extraction (`TwitterXExtractor.kt`)
1. **Status ID Isolation**: Extracts tweet snowflake ID from URLs (`/status/{id}`).
2. **Syndication API**:
   - Queries `https://cdn.syndication.twimg.com/tweet-result?id={id}&token={token}`.
   - Parses the `video.variants` array, sorting by bitrate descending to select the highest quality MP4 stream (up to 1080p).
   - For photos, extracts image URLs and appends `?name=orig` to bypass JPEG compression.

### 5.3 Facebook Extraction (`FacebookExtractor.kt`)
1. **Redirection Handling**: Follows 302 redirects for `fb.watch` short-links to resolve canonical video permalinks.
2. **SSR Progressive Stream Extraction**:
   - Requests desktop and mobile HTML representations.
   - Extracts progressive MP4 streams from `browser_native_hd_url`, `playable_url_quality_hd`, or `browser_native_sd_url`.

### 5.4 Threads Extraction (`ThreadsExtractor.kt`)
1. **Hydration JSON Extraction**:
   - Fetches public post URL with crawler headers.
   - Locates embedded SSR JSON hydration scripts containing `xdt_shortcode_media`.
   - Matches progressive video streams and carousel image candidates.

### 5.5 Reddit Extraction (`RedditExtractor.kt`)
1. **Shortcode & Post ID Isolation**: Extracts submission ID from permalinks (`/comments/{id}/...`, `/gallery/{id}`, `/s/{shareId}`).
2. **Strategy 1: Direct JSON API**:
   - Requests `https://www.reddit.com/by_id/t3_{id}.json?raw_json=1` with custom User-Agent.
   - Extracts progressive videos from `media.reddit_video.fallback_url`.
   - Extracts multi-image galleries from `gallery_data.items` matched with `media_metadata`.
   - Extracts single images from `preview.images` or `url_overridden_by_dest`.
3. **Strategy 2: Old Reddit JSON API**:
   - Requests `https://old.reddit.com/r/{subreddit}/comments/{id}.json?raw_json=1` as unauthenticated fallback.
4. **Strategy 3: OpenGraph & Shreddit Player SSR**:
   - Parses OpenGraph video/image tags and `<shreddit-player>` elements from SSR HTML.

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

4. **Clean Codebase Verification**:
   - Run compliance checks before committing to ensure:
     - 0 emojis in any `.md` or `.kt` file.
     - 0 occurrences of the competitor name.
     - All build outputs are ignored by `.gitignore`.
