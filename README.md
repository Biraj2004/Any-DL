<p align="center">
  <img src="assets/logo.svg" alt="Any DL Logo" width="96" height="96" />
</p>

<h1 align="center">Any DL</h1>

<p align="center">
  <b>Universal 5-in-1 Social Media Downloader for Android</b><br>
  <i>Ultra-lightweight, high-speed, and 100% ad-free media utility engineered for privacy.</i>
</p>

<p align="center">
  <a href="https://android.com"><img src="https://img.shields.io/badge/Platform-Android_8.0+_to_Latest_(API_26+)-3DDC84.svg?style=flat" alt="Platform" /></a>
  <a href="https://kotlinlang.org"><img src="https://img.shields.io/badge/Language-Kotlin_2.0.0-7F52FF.svg?style=flat" alt="Language" /></a>
  <a href="https://developer.android.com/jetpack/compose"><img src="https://img.shields.io/badge/UI-Jetpack_Compose_Material_3-4285F4.svg?style=flat" alt="UI" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-GNU_AGPLv3-blue.svg?style=flat" alt="License" /></a>
  <a href="https://github.com/Biraj2004/Any-DL/releases"><img src="https://img.shields.io/badge/Release-v1.0.4-10B981.svg?style=flat" alt="Release" /></a>
  <a href="#zero-ad-guarantee"><img src="https://img.shields.io/badge/Ads-0_(Pure_Ad--Free)-00D26A.svg?style=flat" alt="Zero Ads" /></a>
  <a href="#apk-comparison"><img src="https://img.shields.io/badge/Release_APK-1.76_MB-00E5FF.svg?style=flat" alt="Size" /></a>
  <a href="https://iambiraj.vercel.app"><img src="https://img.shields.io/badge/Developer-Biraj_%E2%80%A2_Any_DL_Studio-6366F1.svg?style=flat" alt="Developer" /></a>
</p>

---

## Overview

**Any DL** is an open, high-performance 5-in-1 media downloader for Android built from scratch with clean architectural principles. Commercial downloader applications on app stores are laden with dozens of tracking SDKs, intrusive full-screen video ads, and artificial paywalls. 

Any DL eliminates all monetization bloat, providing seamless, client-side media extraction across **Instagram**, **X (Twitter)**, **Facebook**, **Threads**, and **Reddit** directly to device storage without intermediary proxies or data collection.

---

## How to Use

Any DL offers two frictionless workflows tailored for seamless daily media archival.

### Method 1: System Share Sheet Integration (Recommended)
You do not need to switch apps, manually copy URLs, or leave your current feed:
1. While browsing **Instagram**, **X (Twitter)**, **Facebook**, **Threads**, or **Reddit**, tap the **Share** button on any post, reel, video, or photo gallery.
2. Select **Any DL** from your Android system share sheet.
3. A lightweight floating modal sheet appears over your active application, displaying media details, thumbnail previews, format options, and resolution selections.
4. Select your preferred format (e.g. Video MP4, Audio MP3, or specific photo slides) and tap **Download**.
5. The sheet immediately dismisses itself, returning you instantly to your social media app without interruption while the background worker processes the download silently.

### Method 2: In-App URL Fetch
1. Copy the public link to any supported post from your browser or social app.
2. Open **Any DL**. The application automatically detects the valid link from your clipboard.
3. Tap **Fetch Media** to load creator information, post captions, and format choices.
4. Customize your download options and tap **Download**.

---

## Core Capabilities

- **5-in-1 Unified Downloader**: Dedicated protocol engines for Instagram (Reels, Posts, Carousels, Audio tracks), X.com (Progressive MP4 streams up to 1080p HD, uncompressed original images), Facebook (HD and SD progressive MP4 streams), Threads (videos and multi-photo sets), and Reddit (v.redd.it progressive streams, multi-image galleries, and single photos).
- **Native Share Target Integration**: Floating modal sheet receiver allowing instant downloads from any supported social application without navigating away.
- **Zero Advertising (0 Ads)**: Complete removal of advertising SDKs, interstitials, banners, and third-party monetization libraries.
- **Micro Binary Footprint**: Shrunk from legacy 92+ MB commercial distributions down to a **1.76 MB** release APK (over 98% size reduction) on a single clean DEX architecture.
- **Android Scoped Storage Compliance**: All downloads are saved directly to `Phone Storage/Downloads/Any DL Downloads/` via Android MediaStore, immediately accessible by device gallery and file manager apps without dangerous filesystem permissions.
- **Card-Based Selective Carousel Picker**: Interactive thumbnail cards with slide badges, allowing users to individually check or uncheck slides before downloading.
- **Silent Foreground Notifications**: Non-vibrating progress alerts that remain persistent during active transfers and become swipe-dismissible upon completion with direct one-tap opening into the default device Gallery.
- **Audio Extraction**: Direct AAC/MP3 audio stream separation for video clips and Reels.
- **Modern Jetpack Compose UI**: Built with Material Design 3, dynamic theme adaptation, bottom navigation, and offline SQLite history via AndroidX Room.

---

## APK Comparison: Commercial Benchmark vs. Any DL

| Metric | Commercial Benchmark (`base.apk`) | Any DL (`app-release.apk`) | Variance |
| :--- | :--- | :--- | :--- |
| **Download Size** | 92.27 MB | **1.76 MB** | **-98.1% (-90.51 MB)** |
| **DEX Count** | 12 DEX files | **1 DEX file** | **Single DEX (no split overhead)** |
| **Class Count** | 87,933 classes | **~3,200 classes** (application + core runtime) | **-96.3% classes removed** |
| **Ad / Tracker SDKs** | 28 Ad Networks & Trackers | **0 (Zero)** | **100% private & clean** |
| **Supported Platforms** | 1 (Single platform) | **5 (Instagram, X, Facebook, Threads, Reddit)** | **500% extended capability** |
| **Storage Architecture** | Legacy File APIs | **Android Scoped Storage (`MediaStore`)** | **Android 8.0+ to Latest Android compliant** |
| **Branding & Assets** | Commercial proprietary assets | **Original Any DL Vector Brand by Biraj** | **Clean original assets** |

---

## Device Storage Structure

All media is saved directly into the user's accessible phone storage within the `Downloads` directory:

```
Phone Storage (Internal Storage)
└── Downloads
    └── Any DL Downloads
        ├── Any DL Videos   (Reels, MP4 clips, Facebook, X & Reddit videos)
        ├── Any DL Images   (Carousel slides, Instagram, Threads & Reddit photos)
        └── Any DL Audio    (Extracted audio and MP3 tracks)
```

The storage destination is clearly indicated:
1. On the **Media Preview Card** prior to starting a download.
2. In the **Library Screen** header and on each downloaded media item.
3. In the **Settings Screen** under Device Storage Location.
4. Within system foreground progress notifications upon completion.

---

## Supported Link Formats by Platform

Any DL is engineered to accept and parse canonical URLs, mobile redirects, and share sheet tokens across all 5 supported platforms:

| Platform | Supported URL Patterns & Link Structures | Extracted Media Capabilities |
| :--- | :--- | :--- |
| **Instagram** | • `https://www.instagram.com/p/{shortcode}/`<br>• `https://www.instagram.com/reel/{shortcode}/`<br>• `https://www.instagram.com/reels/{shortcode}/`<br>• `https://www.instagram.com/share/p/{shortcode}/`<br>• `https://www.instagram.com/share/{token}`<br>• `https://instagram.com/reels/audio/{audioId}/` | • 1080p/720p Progressive MP4 Reels & Videos<br>• Collaborative Multi-Author Carousel Posts<br>• High-Resolution Single & Multi-Photo Sets<br>• Clean AAC/MP3 Audio Track Extraction |
| **X (Twitter)** | • `https://x.com/{user}/status/{tweet_id}`<br>• `https://twitter.com/{user}/status/{tweet_id}`<br>• `https://mobile.twitter.com/.../status/{tweet_id}`<br>• `https://t.co/{short_token}` | • Progressive MP4 Streams up to 1080p HD (Highest Bitrate Variant)<br>• Uncompressed Original Resolution Images (`?name=orig`)<br>• Multi-Photo Tweet Galleries |
| **Facebook** | • `https://www.facebook.com/reel/{reel_id}`<br>• `https://www.facebook.com/share/r/{share_id}/`<br>• `https://www.facebook.com/watch/?v={video_id}`<br>• `https://www.facebook.com/{user}/videos/{video_id}`<br>• `https://fb.watch/{short_token}/` | • High-Definition Progressive MP4 Streams (`browser_native_hd_url`)<br>• Standard-Definition Progressive MP4 Fallback<br>• Muxed Stereo AAC Audio Streams<br>• Standalone MP3/M4A Audio Extraction |
| **Threads** | • `https://www.threads.net/@{user}/post/{shortcode}`<br>• `https://www.threads.com/@{user}/post/{shortcode}`<br>• `https://www.threads.net/t/{shortcode}`<br>• `https://www.threads.com/share/{share_token}` | • High-Resolution Progressive MP4 Video Clips<br>• Multi-Image Carousel Slides<br>• Single Image Posts & High-Res Candidates<br>• Target Post Isolation (Zero Feed Leakage) |
| **Reddit** | • `https://www.reddit.com/r/{sub}/comments/{id}/{slug}/`<br>• `https://www.reddit.com/r/{sub}/s/{share_id}`<br>• `https://redd.it/{id}`<br>• `https://v.redd.it/{id}`<br>• `https://www.reddit.com/gallery/{id}` | • Native Hosted `v.redd.it` Progressive Videos<br>• Multi-Image Photo Galleries (`gallery_data` + `media_metadata`)<br>• Uncompressed Single Photos (`i.redd.it`)<br>• Direct MP4 Fallback Streams |

---

## Documentation Index

All architectural analyses, protocol specifications, and implementation guides are available in the [`guide/`](guide/) directory:

### Part I: Engineering Analysis & Architecture
1. [**01. Engineering Analysis Findings**](guide/01_APK_REVERSE_ENGINEERING_FINDINGS.md): Binary deconstruction of commercial downloader distribution packages, multi-DEX structures, recovered SQLite Room database schemas, and manifest components.
2. [**02. Core Workflow & Download Engine**](guide/02_CORE_WORKFLOW_AND_DOWNLOAD_ENGINE.md): Media extraction logic: GraphQL web endpoints, SSR HTML JSON hydration parsing, fallback mirror scrapers, and session management.
3. [**03. Ad Components & Telemetry Inventory**](guide/03_AD_COMPONENTS_AND_TELEMETRY_INVENTORY.md): Full catalog of all 28 third-party ad networks and trackers identified in commercial utilities, with the complete elimination and privacy architecture.
4. [**04. Any DL Architecture & Custom Branding**](guide/04_ANY_DL_ARCHITECTURE_AND_BRANDING.md): Technical design and architectural specification for Any DL: custom vector branding, developer attribution, Material 3 design system, and modern Kotlin + Jetpack Compose stack.
5. [**05. Development Roadmap**](guide/05_REPLICATION_AND_DEVELOPMENT_ROADMAP.md): Phased plan for implementing the application from scratch across 6 development phases, including directory tree and testing guidelines.

### Part II: 5-in-1 Download Protocol Specifications
6. [**06. Instagram Download Protocol Spec**](guide/06_INSTAGRAM_DOWNLOAD_SPEC.md): Direct GraphQL endpoints, shortcode conversion, carousels, stories, highlights, and audio stream extraction.
7. [**07. X (Twitter) Download Protocol Spec**](guide/07_X_TWITTER_DOWNLOAD_SPEC.md): Syndication CDN API protocol (`cdn.syndication.twimg.com/tweet-result`), real-time base-36 token calculation, adaptive bitrate MP4 variant selection, and original image URL parsing.
8. [**08. Facebook Download Protocol Spec**](guide/08_FACEBOOK_DOWNLOAD_SPEC.md): Short link redirection handling, SSR progressive MP4 stream extraction (`browser_native_hd_url`), escaped script quote matching, and HTML entity decoding.
9. [**09. Threads Download Protocol Spec**](guide/09_THREADS_DOWNLOAD_SPEC.md): Meta Threads GraphQL web queries, recursive Relay hydration parsing, multi-image carousel extraction, and progressive video matching.
10. [**10. Reddit Download Protocol Spec**](guide/10_REDDIT_DOWNLOAD_SPEC.md): Public Embed Player API, muxed progressive MP4 extraction (`packaged-media.redd.it`), uncompressed original images, and multi-image galleries.

### Part III: Google Play Store Publication
11. [**11. Google Play Store Readiness Guide**](guide/11_GOOGLE_PLAY_STORE_READINESS_GUIDE.md): Complete Play Console submission playbook: metadata copywriting, Data Safety questionnaire answers, Advertising ID removal, and signed App Bundle (`.aab`) generation.

---

## Architecture Overview

```
app/src/main/
├── AndroidManifest.xml                  # Scoped storage, FileProvider & Share Targets
├── java/com/anydl/app/
│   ├── AnyDlApplication.kt             # Application class initializing WorkManager
│   ├── MainActivity.kt                 # Single-activity Compose host
│   ├── ShareDialogActivity.kt          # Floating modal bottom sheet for share intents
│   ├── core/
│   │   ├── database/                   # Room SQLite database (AnyDlDatabase, DownloadEntity)
│   │   ├── model/                      # Domain models (Platform, MediaType, MediaItem, PostMetadata)
│   │   └── network/                    # OkHttp client singleton & network configuration
│   ├── data/
│   │   ├── extractor/                  # 5-in-1 Platform Extractors
│   │   │   ├── PlatformClassifier.kt   # URL classifier & shortcode parser
│   │   │   ├── MediaExtractor.kt       # Extractor contract interface
│   │   │   ├── InstagramExtractor.kt   # Meta crawler SSR & GraphQL extractor
│   │   │   ├── TwitterXExtractor.kt    # X (Twitter) Syndication API parser
│   │   │   ├── FacebookExtractor.kt    # Facebook progressive video scraper
│   │   │   ├── ThreadsExtractor.kt     # Meta Threads JSON scraper
│   │   │   ├── RedditExtractor.kt      # Reddit post, video, and gallery extractor
│   │   │   └── UnifiedExtractorEngine.kt# Dynamic multi-platform dispatcher
│   │   └── repository/                 # DownloadRepository with WorkManager orchestration
│   ├── service/
│   │   ├── DownloadWorker.kt           # CoroutineWorker chunked background downloader
│   │   ├── DownloadNotificationHelper.kt# Progress & completion status notifications
│   │   └── MediaStoreSaver.kt          # Android Scoped Storage media pipeline
│   └── ui/
│       ├── components/                 # TopBar, MediaPreviewCard, PlatformSelectorTabs
│       ├── downloads/                  # Downloads library with Gallery/Music player launch & sharing
│       ├── home/                       # Clipboard auto-detect, URL fetch, instant preview
│       ├── navigation/                 # Navigation graph & bottom navigation bar
│       ├── settings/                   # Storage info, auto-download toggles, attribution
│       └── theme/                      # Material 3 colors, shapes, and typography
└── res/
    ├── drawable/                       # Vector assets (App icon, Platform badges, UI icons)
    ├── values/                         # strings.xml, colors.xml, themes.xml
    └── xml/                            # file_paths.xml (FileProvider configuration)
```

---

## Building from Source

### Prerequisites
- JDK 17 or JDK 21
- Android SDK Platform 35 and Build-Tools 35.0.0

### Build Commands
```bash
# Verify Gradle environment
./gradlew help

# Build Debug APK
./gradlew assembleDebug
# Artifact: app/build/outputs/apk/debug/app-debug.apk

# Build Optimized Release APK (R8 minified & resource shrunk)
./gradlew assembleRelease
# Artifact: app/build/outputs/apk/release/app-release.apk

# Build Google Play Store App Bundle (AAB for Play Console upload)
./gradlew bundleRelease
# Artifact: app/build/outputs/bundle/release/app-release.aab
```

---

## Contributing

We welcome community contributions. Please review our [Contribution Guidelines](CONTRIBUTING.md) for details on development environment setup, code style, commit conventions, PR workflows, and mandatory zero-ad/zero-emoji policies before submitting a pull request.

---

## Security Policy

Any DL takes user privacy and security seriously. For details on our defensive threat model, supported versions, and instructions on how to report a security vulnerability responsibly, please review our [Security Policy](SECURITY.md).

---

## License & Legal Compliance

- **Open-Source License**: Any DL is free software licensed under the **[GNU Affero General Public License v3.0 (GNU AGPLv3)](LICENSE)**.
- **Author & Maintainer**: **Biraj • Any DL Studio** ([iambiraj.vercel.app](https://iambiraj.vercel.app))
- **Brand Assets**: Custom vector geometry designed from scratch.
- **Legal Terms**: Complete [Terms & Conditions](TERMS_AND_CONDITIONS.md) governing personal archival and fair use.
- **Privacy Policy**: 100% zero-data collection guarantee detailed in [Privacy Policy](PRIVACY_POLICY.md).
- **DMCA & Safe Harbor**: Copyright procedures and nominative fair use details in [Legal Notice](LEGAL.md).
- **Security Policy**: Vulnerability disclosure procedure in [Security Policy](SECURITY.md).
- **Contributing**: Development standards in [Contributing Guidelines](CONTRIBUTING.md).
