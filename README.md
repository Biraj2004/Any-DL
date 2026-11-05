# Any DL (Universal 5-in-1 Social Media Downloader)

<p align="center">
  <img src="assets/banner.png" alt="Any DL Banner" width="100%" />
</p>

<p align="center">
  <a href="https://android.com"><img src="https://img.shields.io/badge/Platform-Android_8.0+_to_Latest_(API_26+)-3DDC84.svg?style=flat" alt="Platform" /></a>
  <a href="https://kotlinlang.org"><img src="https://img.shields.io/badge/Language-Kotlin_2.0.0-7F52FF.svg?style=flat" alt="Language" /></a>
  <a href="https://developer.android.com/jetpack/compose"><img src="https://img.shields.io/badge/UI-Jetpack_Compose_Material_3-4285F4.svg?style=flat" alt="UI" /></a>
  <a href="#zero-ad-guarantee"><img src="https://img.shields.io/badge/Ads-0_(Pure_Ad--Free)-00D26A.svg?style=flat" alt="Zero Ads" /></a>
  <a href="#apk-comparison"><img src="https://img.shields.io/badge/Release_APK-1.65_MB-00E5FF.svg?style=flat" alt="Size" /></a>
  <a href="#attribution"><img src="https://img.shields.io/badge/Author-Biraj_%E2%80%A2_Any_DL_Studio-6366F1.svg?style=flat" alt="Author" /></a>
</p>

> **Any DL** is a high-performance, privacy-first 5-in-1 media downloader for Android built from the ground up. Engineered through thorough analysis of traditional commercial downloaders, Any DL eliminates all third-party advertising SDKs, tracking overhead, and artificial paywalls while providing unified media extraction across **Instagram**, **X (Twitter)**, **Facebook**, **Threads**, and **Reddit**.

---

## Core Capabilities

- **5-in-1 Unified Downloader**: Dedicated protocol engines for Instagram (Reels, Posts, Carousels, Audio), X.com (Progressive MP4 variants up to 1080p, original images), Facebook (HD/SD progressive streams), Threads (video and multi-image posts), and Reddit (v.redd.it videos, photo galleries, single images).
- **Zero Advertising (0 Ads)**: Complete eradication of third-party advertising SDKs, trackers, and telemetry services found in commercial alternatives.
- **Micro Binary Footprint**: Shrunk from legacy 92+ MB commercial distributions down to a **1.65 MB** release APK (over 98.2% size reduction) on a single clean DEX architecture.
- **Android Scoped Storage Compliance**: Direct persistence to public device storage under `Downloads/Any DL Downloads/` with immediate system MediaStore indexing for gallery integration.
- **Card-Based Selective Carousel Picker**: Interactive thumbnail cards with slide badges, allowing users to individually check or uncheck slides before downloading.
- **Media-Specific Silent Notifications**: Low-importance non-vibrating progress notifications, non-swipeable during download and swipe-dismissible upon completion with direct one-tap opening in the device default Gallery.
- **Audio Extraction**: Direct audio stream separation for video posts and Reels.
- **Modern Jetpack Compose UI**: Built with Material 3, dynamic theme adaptation, bottom navigation, and in-app Media3 ExoPlayer playback.

---

## APK Comparison: Commercial Benchmark vs. Any DL

| Metric | Commercial Benchmark (`base.apk`) | Any DL (`app-release.apk`) | Variance |
| :--- | :--- | :--- | :--- |
| **Download Size** | 92.27 MB | **1.65 MB** | **-98.2% (-90.62 MB)** |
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
        ├── Any DL Videos   (Reels, MP4 clips, Facebook & X videos)
        ├── Any DL Images   (Carousel slides, Instagram & Threads photos)
        └── Any DL Audio    (Extracted audio / music tracks)
```

The target storage location is displayed throughout the application:
1. On the **Media Preview Card** prior to starting a download.
2. In the **Library Screen** header and on each completed media card.
3. In the **Settings Screen** under Device Storage Location.
4. Within system foreground progress notifications upon completion.

---

## Documentation Index

All architectural analyses, protocol specifications, and implementation guides are available in the [`guide/`](guide/) directory:

1. [**01. Engineering Analysis Findings**](guide/01_APK_REVERSE_ENGINEERING_FINDINGS.md): Binary deconstruction of commercial downloader distribution packages, multi-DEX structures, recovered SQLite Room database schemas, and manifest components.
2. [**02. Core Workflow & Download Engine**](guide/02_CORE_WORKFLOW_AND_DOWNLOAD_ENGINE.md): Media extraction logic: GraphQL web endpoints, SSR HTML JSON hydration parsing, fallback mirror scrapers, and session management.
3. [**03. Ad Components & Telemetry Inventory**](guide/03_AD_COMPONENTS_AND_TELEMETRY_INVENTORY.md): Full catalog of all 28 third-party ad networks and trackers identified in commercial utilities, with the complete elimination and privacy architecture.
4. [**04. Any DL Architecture & Custom Branding**](guide/04_ANY_DL_ARCHITECTURE_AND_BRANDING.md): Technical design and architectural specification for Any DL: custom vector branding, developer attribution, Material 3 design system, and modern Kotlin + Jetpack Compose stack.
5. [**05. Development Roadmap**](guide/05_REPLICATION_AND_DEVELOPMENT_ROADMAP.md): Phased plan for implementing the application from scratch across 6 development phases, including directory tree and testing guidelines.
6. [**06. Instagram Download Protocol Spec**](guide/06_INSTAGRAM_DOWNLOAD_SPEC.md): Direct GraphQL endpoints, shortcode conversion, carousels, stories, highlights, and audio stream extraction.
7. [**07. X (Twitter) Download Protocol Spec**](guide/07_X_TWITTER_DOWNLOAD_SPEC.md): Syndication CDN API protocol (`cdn.syndication.twimg.com/tweet-result`), adaptive bitrate MP4 variant selection, and original image URL parsing.
8. [**08. Facebook Download Protocol Spec**](guide/08_FACEBOOK_DOWNLOAD_SPEC.md): Short link redirection handling, SSR progressive MP4 stream extraction (`browser_native_hd_url`), and mobile fallback.
9. [**09. Threads Download Protocol Spec**](guide/09_THREADS_DOWNLOAD_SPEC.md): Meta Threads GraphQL web queries, SSR hydration parsing, and multi-image carousel extraction.
10. [**10. Reddit Download Protocol Spec**](guide/10_REDDIT_DOWNLOAD_SPEC.md): Direct JSON API parsing, progressive v.redd.it MP4 extraction, multi-image galleries, and OpenGraph SSR fallback.
11. [**11. Google Play Store Readiness Guide**](guide/11_GOOGLE_PLAY_STORE_READINESS_GUIDE.md): Complete Play Console submission playbook: metadata copywriting, Data Safety questionnaire answers, Advertising ID removal, and signed App Bundle (`.aab`) generation.

---

## Architecture Overview

```
app/src/main/
├── AndroidManifest.xml                  # Scoped storage, FileProvider & Share Targets
├── java/com/anydl/app/
│   ├── AnyDlApplication.kt             # Application class initializing WorkManager
│   ├── MainActivity.kt                 # Single-activity Compose host
│   ├── ShareDialogActivity.kt          # Seal-style floating modal bottom sheet for share intents
│   ├── core/
│   │   ├── database/                   # Room SQLite database (AnyDlDatabase, DownloadEntity)
│   │   ├── model/                      # Domain models (Platform, MediaType, MediaItem, PostMetadata)
│   │   └── network/                    # OkHttp client singleton & network configuration
│   ├── data/
│   │   ├── extractor/                  # 4-in-1 Platform Extractors
│   │   │   ├── PlatformClassifier.kt   # URL classifier & shortcode parser
│   │   │   ├── MediaExtractor.kt       # Extractor contract interface
│   │   │   ├── InstagramExtractor.kt   # Meta crawler SSR & GraphQL extractor
│   │   │   ├── TwitterXExtractor.kt    # X (Twitter) Syndication API parser
│   │   │   ├── FacebookExtractor.kt    # Facebook progressive video scraper
│   │   │   ├── ThreadsExtractor.kt     # Meta Threads JSON scraper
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

## Attribution & Legal Compliance

- **Project**: Any DL (Universal 4-in-1 Downloader)
- **Author & Creator**: **Biraj • Any DL Studio**
- **Brand Assets**: Custom vector geometry designed from scratch.
- **Legal Terms**: Complete [Terms & Conditions](TERMS_AND_CONDITIONS.md) governing personal archival and fair use.
- **Privacy Policy**: 100% zero-data collection guarantee detailed in [Privacy Policy](PRIVACY_POLICY.md).
- **DMCA & Safe Harbor**: Copyright procedures and nominative fair use details in [Legal Notice](LEGAL.md).
