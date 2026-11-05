# 01. Reverse Engineering Findings: Commercial Benchmark Deep-Dive

## 1. Executive Summary

A comprehensive static analysis and binary deconstruction of the commercial benchmark application was conducted on the legacy distribution package located in the analysis workspace.

Using binary inspection, Dalvik Executable (DEX) string pool and class definition extraction, Android binary XML (AXML) decoding, and Resource ARSC decompilation, we mapped out the complete internal architecture, database schema, network protocols, media extraction logic, and third-party dependencies of the application.

### Key Metrics
| Metric | Value |
| :--- | :--- |
| **Legacy Architecture Type** | Traditional Commercial Android Media Downloader |
| **Application Version** | `8.1.0.3` (Build `3.14.4` / Target SDK 34) |
| **Total Base APK Size** | 92.27 MB (96,750,585 bytes) |
| **Total Split APKs** | 3.78 MB (arm64-v8a: 3.53 MB, xxhdpi: 174 KB, en: 82 KB) |
| **Total Declared Classes** | **87,933 classes** across 12 DEX files |
| **Ad / Tracking Overhead** | **~50,000+ classes (~85% of total bytecode)** |
| **Core Downloader Classes** | **~81 direct un-obfuscated entities/views + ~300 core logic classes** |
| **Target "Any DL" Clean Size** | **~2.98 MB (96.7% reduction)** |

---

## 2. APK Structure & Manifest Analysis

### 2.1 Manifest Declarations
The decoded Android manifest reveals the following architectural components:

- **Application Architecture**: Multi-DEX legacy application structure
- **Background Worker**: Foreground download worker managed via AndroidX WorkManager.
- **Broadcast Receivers**: Handlers for notification click actions (pause, resume, cancel, open) and notification dismissal/cleanup.
- **Cache Service**: Scheduled background service for clearing thumbnail and video cache.

### 2.2 Permissions Analysis

#### Legitimate Required Permissions (Retained in Any DL)
- `android.permission.INTERNET`: Required to communicate with Instagram web APIs and download media streams.
- `android.permission.ACCESS_NETWORK_STATE`: Checks Wi-Fi vs cellular connectivity.
- `android.permission.POST_NOTIFICATIONS`: Android 13+ (API 33+) requirement for foreground download progress notifications.
- `android.permission.FOREGROUND_SERVICE`: Runs download tasks in the background without being killed by OS.
- `android.permission.FOREGROUND_SERVICE_DATA_SYNC`: Android 14 requirement for background file transfers.
- `android.permission.READ_EXTERNAL_STORAGE` / `android.permission.WRITE_EXTERNAL_STORAGE`: Needed for legacy Android versions (API <= 28) to save files to the public `Download/` or `Pictures/` directories.

#### Ad, Tracking & Invasive Permissions (To Be Eliminated in Any DL)
- `android.permission.ACCESS_ADSERVICES_AD_ID` *(Ad tracking)*
- `android.permission.ACCESS_ADSERVICES_ATTRIBUTION` *(Ad measurement)*
- `android.permission.ACCESS_ADSERVICES_TOPICS` *(Behavioral ad profiling)*
- `com.google.android.gms.permission.AD_ID` *(Google Advertising ID tracking)*
- `com.android.vending.BILLING` *(Google Play In-App Purchase paywall)*
- `com.android.vending.CHECK_LICENSE` *(Play Store license check)*
- `android.permission.ACCESS_WIFI_STATE` *(Used by ad SDKs for device fingerprinting)*
- Sensors (`sensor.barometer`, `compass`, `gyroscope`, `light`, `proximity`) *(Declared by ad networks like Mintegral and AppLovin for interactive/playable 3D ads)*

---

## 3. Local SQLite Database Architecture (Room ORM)

Through extraction of SQL execution strings inside `classes10.dex` and `AppDatabase_Impl`, we recovered the complete schema of the local database used by the app to persist download states, post metadata, user favorites, and search histories.

### Recovered Table Schemas

```sql
-- 1. Main Download Reference
CREATE TABLE IF NOT EXISTS `Download` (
    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
    `url` TEXT NOT NULL,
    `downloadId` TEXT NOT NULL,
    `dateCreated` INTEGER NOT NULL,
    `downloadInfoId` INTEGER,
    `postInfoId` INTEGER,
    `postId` INTEGER,
    FOREIGN KEY(`downloadInfoId`) REFERENCES `DownloadInfo`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL,
    FOREIGN KEY(`postInfoId`) REFERENCES `PostInfo`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL,
    FOREIGN KEY(`postId`) REFERENCES `Post`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
);

-- 2. Overall Download Task Status
CREATE TABLE IF NOT EXISTS `DownloadInfo` (
    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
    `workerId` TEXT NOT NULL,
    `downloadId` TEXT NOT NULL,
    `error` TEXT,
    `throwable` TEXT,
    `isDownloading` INTEGER NOT NULL,
    `isErrorShowed` INTEGER NOT NULL,
    `isErrorViewed` INTEGER NOT NULL,
    `isNeedAskOrChooseMedia` INTEGER NOT NULL,
    `isAlreadyDownloadMedia` INTEGER NOT NULL
);

-- 3. Granular Download Progress Tracker
CREATE TABLE IF NOT EXISTS `DownloadPostInfo` (
    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
    `downloadId` TEXT NOT NULL,
    `workerId` TEXT NOT NULL,
    `countMedia` INTEGER NOT NULL,
    `countDownloadedMedia` INTEGER NOT NULL,
    `progress` INTEGER NOT NULL DEFAULT 0,
    `isDownloading` INTEGER NOT NULL,
    `isErrorShowed` INTEGER NOT NULL,
    `isErrorViewed` INTEGER NOT NULL,
    `error` TEXT,
    `throwable` TEXT
);

-- 4. Post Association
CREATE TABLE IF NOT EXISTS `Post` (
    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
    `postInfoId` INTEGER NOT NULL,
    `downloadPostInfoId` INTEGER NOT NULL
);

-- 5. Instagram Post Metadata (Author, Caption, Type)
CREATE TABLE IF NOT EXISTS `PostInfo` (
    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
    `url` TEXT NOT NULL,
    `username` TEXT NOT NULL,
    `caption` TEXT NOT NULL,
    `thumbnailPath` TEXT,
    `type` TEXT NOT NULL
);

-- 6. Individual Media Item (Photo, Video Stream, Audio)
CREATE TABLE IF NOT EXISTS `Media` (
    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
    `postId` INTEGER NOT NULL,
    `instagramId` TEXT NOT NULL,
    `url` TEXT NOT NULL,
    `uri` TEXT,
    `path` TEXT,
    `type` TEXT NOT NULL,
    `width` INTEGER NOT NULL,
    `height` INTEGER NOT NULL,
    `downloadError` TEXT,
    `throwable` TEXT,
    `position` INTEGER NOT NULL,
    `previewUri` TEXT
);
CREATE INDEX IF NOT EXISTS `index_Media_postId_instagramId` ON `Media` (`postId`, `instagramId`);

-- 7. User Favorite Profiles
CREATE TABLE IF NOT EXISTS `FavoriteProfile` (
    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
    `profileId` TEXT NOT NULL,
    `username` TEXT NOT NULL,
    `fullUsername` TEXT NOT NULL,
    `profilePicUrl` TEXT NOT NULL
);

-- 8. Recent Profile Queries
CREATE TABLE IF NOT EXISTS `LastDownloadProfile` (
    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
    `profileId` TEXT NOT NULL,
    `username` TEXT NOT NULL,
    `fullUsername` TEXT NOT NULL,
    `profilePicUrl` TEXT NOT NULL
);

-- 9. Search & Clipboard History
CREATE TABLE IF NOT EXISTS `SearchHistory` (
    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
    `url` TEXT NOT NULL,
    `time` INTEGER NOT NULL
);
```

---

## 4. UI Structure & Screen Inventory

The commercial benchmark UI is structured around a central activity hosting several tabs and fragments:

1. **Dashboard / Download Fragment**:
   - URL input card with clipboard auto-detect and "Paste" button.
   - Quick Download button that triggers background queueing.
   - Batch selection mode toggle.
   - Recent download thumbnails slider.

2. **Downloads List / History Fragment**:
   - Filterable list of completed, active, and failed downloads.
   - Progress bars showing bytes transferred and percentage.
   - Overflow actions: Share media, Copy caption, View in gallery, Delete.

3. **Web Download / In-App Browser**:
   - WebView interface allowing user authentication directly into social platforms.
   - Intercepts authenticated session cookies.

4. **Stories & Highlights Browser**:
   - User profile search.
   - Profile overview displaying stories tray and highlight reels.

5. **Settings Fragment**:
   - Download folder selector.
   - Theme switch.
   - Auto-download toggle: Automatically begins download whenever a social link is copied to clipboard.

6. **Paywall / Ads (To Be Stripped)**:
   - In-app purchase paywall charging users to remove ads or unlock batch downloading.

---

## 5. Architectural Findings Summary

The analysis confirms that:
1. The genuine downloading logic of the legacy downloader is straightforward: an MVVM app utilizing WorkManager, Room, OkHttp, and Scoped Storage.
2. The massive 92 MB footprint is almost purely due to ad network SDKs, third-party mediation libraries, ad tracking webviews, and monetization overhead.
3. Replicating the core downloader cleanly in a native Kotlin/Jetpack Compose app called Any DL results in a faster, completely ad-free, lightweight application (~2.98 MB) with superior 4-in-1 multi-platform capabilities.

