# 05. Replication & Development Roadmap: Any DL

## 1. Project Implementation Phases

The complete development lifecycle for **Any DL** is divided into 6 systematic phases, ensuring high code quality, resilience, and testability.

```mermaid
flowchart LR
    P1["Phase 1: Project Scaffolding & Build System"] --> P2["Phase 2: Core Network & Extraction Engine"]
    P2 --> P3["Phase 3: Database & WorkManager Engine"]
    P3 --> P4["Phase 4: Modern Jetpack Compose UI"]
    P4 --> P5["Phase 5: Custom Branding & User Attribution"]
    P5 --> P6["Phase 6: Verification & APK Generation"]
```

---

## 2. Phase Breakdown

### Phase 1: Project Scaffolding & Build Configuration
- Set up a clean Android Gradle project structure with Gradle Version Catalogs (`libs.versions.toml`).
- Configure `app/build.gradle.kts`:
  - `applicationId = "com.anydl.app"`
  - `minSdk = 26`, `targetSdk = 35`, `compileSdk = 35`
  - Java 21 / Kotlin 2.0+ compatibility
  - ProGuard/R8 rules optimized for Kotlinx Serialization and Room.
- Setup core dependencies:
  - AndroidX Compose BOM + Material 3
  - AndroidX Room (with KSP)
  - AndroidX WorkManager
  - OkHttp 4.12
  - AndroidX Media3 (ExoPlayer)
  - Coil 3 for Compose

### Phase 2: Core Network & Extraction Engine
- Implement `InstagramUrlParser`:
  - Classifies URL into Post, Reel, Story, Highlight, or Audio.
  - Extracts shortcode / ID.
- Implement `InstagramExtractor`:
  - Direct GraphQL queries (`xdt_api__v1__media__shortcode__web_info`).
  - Stories and Highlights query resolver.
  - HTML fallback extractor (parsing SSR JSON hydration tags).
  - External mirror fallbacks (iGram / SSSGram / StoriesIG).
- Implement Unified Extraction Dispatcher:
  - Dispatches public requests across Instagram, X, Facebook, and Threads.
  - Pure client-side streaming directly from public CDN endpoints.

### Phase 3: Persistence & WorkManager Pipeline
- Implement `AppDatabase` (Room):
  - `DownloadEntity`, `MediaEntity`, `PostMetadataEntity`, `FavoriteProfileEntity`, `SearchHistoryEntity`.
  - DAOs with Kotlin Coroutines and reactive `Flow` emissions.
- Implement `DownloadWorker` (WorkManager):
  - Reads media stream with progress tracking.
  - Streams chunks directly to `MediaStore` (or scoped app storage).
  - Emits real-time notification updates with progress bar.

### Phase 4: UI Development (Jetpack Compose + Material 3)
- **Design System**:
  - `Color.kt`, `Theme.kt`, `Type.kt` matching Any DL electric indigo/teal palette.
- **Screens**:
  1. `HomeScreen`: URL input field, Paste button, Quick Download trigger, recent download previews.
  2. `MediaPickerBottomSheet`: Carousel slide selector, format/resolution selector, audio extraction toggle.
  3. `DownloadsHistoryScreen`: Filter tabs (All, Videos, Photos, Audio), search bar, thumbnail cards, in-app video player.
  4. `WebAuthScreen`: Sandboxed WebView for Instagram login with cookie capture banner.
  5. `SettingsScreen`: Download path picker, clipboard watcher toggle, theme selector.
  6. `AboutScreen`: Developer attribution card with user's name/handle, version details, and open-source acknowledgments.

### Phase 5: Custom Branding Assets & Attribution
- Generate vector assets:
  - `ic_launcher_foreground.xml` & `ic_launcher_background.xml` (Any DL geometric arrow mark).
  - `ic_anydl_logo.xml` (Vector logo for app header).
  - Media type badge icons (Video, Carousel, Audio, Stories).
- Ensure 100% absence of any proprietary third-party commercial assets.

### Phase 6: Testing, Optimization & APK Generation
- Unit test extraction logic against sample Instagram post, reel, carousel, and story payloads.
- Test download resilience across network dropouts and app restarts.
- Verify Scoped Storage compliance on Android 10, 11, 12, 13, 14, and 15.
- Generate signed release APK via Gradle (`./gradlew assembleRelease`).
- Perform final size audit (target: <= 12 MB).

---

## 3. Any DL Project Directory Structure

```
Any DL/
├── guide/                                  # Implementation & platform protocol specifications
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
├── app/
│   ├── build.gradle.kts
│   ├── src/
│   │   ├── main/
│   │   │   ├── AndroidManifest.xml
│   │   │   ├── java/com/anydl/app/
│   │   │   │   ├── AnyDlApplication.kt
│   │   │   │   ├── core/
│   │   │   │   │   ├── common/             # Utilities, extensions, dispatchers
│   │   │   │   │   ├── database/           # Room DB, entities, DAOs
│   │   │   │   │   └── network/            # OkHttp, auth interceptors, cookie manager
│   │   │   │   ├── data/
│   │   │   │   │   ├── extractor/          # Instagram GraphQL & scraper engines
│   │   │   │   │   ├── model/              # Domain and API models
│   │   │   │   │   └── repository/         # Download & Session repositories
│   │   │   │   ├── service/
│   │   │   │   │   └── DownloadWorker.kt   # Background WorkManager worker
│   │   │   │   └── ui/
│   │   │   │       ├── home/               # Downloader screen & carousel picker
│   │   │   │       ├── history/            # Downloads list & video player
│   │   │   │       ├── browser/            # Instagram login & session manager
│   │   │   │       ├── settings/           # Preferences & developer attribution
│   │   │   │       ├── theme/              # Material 3 colors, shapes, typography
│   │   │   │       └── MainActivity.kt
│   │   │   └── res/
│   │   │       ├── drawable/               # Custom Any DL vector icons
│   │   │       ├── mipmap-*/               # Custom launcher icons
│   │   │       └── values/                 # Strings, colors, themes
├── gradle/
│   └── libs.versions.toml
├── build.gradle.kts
└── settings.gradle.kts
```

