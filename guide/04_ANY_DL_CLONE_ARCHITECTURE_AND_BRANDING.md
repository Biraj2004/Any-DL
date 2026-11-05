# 04. Any DL: Architecture & Custom Branding Specification

## 1. Brand Identity & Visual Language

### 1.1 Brand Positioning
**Any DL** is designed as a sleek, lightning-fast, and distraction-free media downloader. Unlike commercial clones riddled with intrusive full-screen video ads and subscriptions, Any DL provides an elegant, minimalist, and utility-first experience.

- **Application Name**: `Any DL`
- **Application ID / Package**: `com.anydl.app`
- **Developer Attribution**: Dedicated "About Any DL" dialog and settings card attributing creation to the user, with custom versioning and open-source acknowledgments.
- **Trademark Compliance**: 100% free of proprietary third-party assets, commercial marks, and copyrighted color schemes.

### 1.2 Color Palette (Modern Material 3)
Any DL adopts an energetic, modern electric-indigo and mint-accented color palette:

| Token | Light Theme | Dark Theme | Purpose |
| :--- | :--- | :--- | :--- |
| **Primary** | `#4F46E5` (Electric Indigo) | `#818CF8` (Soft Indigo) | Main CTA buttons, active tabs, progress |
| **Secondary** | `#06B6D4` (Cyan Teal) | `#22D3EE` (Vibrant Cyan) | Media type badges (Video, Carousel, Audio) |
| **Tertiary** | `#10B981` (Emerald Mint) | `#34D399` (Soft Mint) | Download complete indicators, success states |
| **Background** | `#F8FAFC` (Slate 50) | `#0B0F19` (Deep Space Dark) | Main background |
| **Surface** | `#FFFFFF` (Pure White) | `#151C2C` (Surface Card) | Elevated cards, bottom sheets, input fields |
| **Error** | `#EF4444` (Coral Red) | `#F87171` (Light Coral) | Failed downloads, invalid URL warnings |

### 1.3 Custom Vector Icon Concept
The launcher and brand icon will be created as an SVG and Android Vector Drawable (`ic_anydl_logo.xml`):
- **Concept**: A modern, aerodynamic isometric download arrow enclosed in a soft-rounded polygon with subtle gradient accents representing media streams (video frame and musical wave).
- Includes:
  - `res/mipmap-anydpi-v26/ic_launcher.xml` (Adaptive Icon with foreground & background).
  - Round launcher variant for compatible OEM launchers.
  - In-app vector logo for the top app bar.

---

## 2. Technical Stack & Clean Architecture

Any DL will be built strictly adhering to modern Android development standards:

```
┌─────────────────────────────────────────────────────────────┐
│                    Presentation Layer                       │
│    Jetpack Compose UI • Material 3 • Compose Navigation    │
│            ViewModels • UI State (Kotlin StateFlow)         │
└──────────────────────────────┬──────────────────────────────┘
                               │
┌──────────────────────────────▼──────────────────────────────┐
│                       Domain Layer                          │
│   UseCases (ExtractMediaUseCase, EnqueueDownloadUseCase)    │
│           Domain Models (MediaItem, PostMetadata)           │
└──────────────────────────────┬──────────────────────────────┘
                               │
┌──────────────────────────────▼──────────────────────────────┐
│                        Data Layer                           │
│  Repositories (DownloadRepository, CookieSessionRepository) │
│   Room Database (Local Cache) • WorkManager (Background)    │
│   OkHttp Engine (Streaming I/O) • Instagram Web Engine      │
└─────────────────────────────────────────────────────────────┘
```

### 2.1 Dependencies Specification
- **Language**: Kotlin 2.0+
- **Min SDK**: API 26 (Android 8.0 Oreo) - covers 96%+ of active Android devices.
- **Target SDK**: API 35 (Android 15)
- **UI Framework**: Jetpack Compose + Material 3
- **Local Database**: AndroidX Room 2.6+ with KSP code generation
- **Background Tasks**: AndroidX WorkManager 2.9+ with CoroutineWorker
- **Networking**: OkHttp 4.12+ (Streaming response bodies, connection pooling)
- **Media Preview**: AndroidX Media3 ExoPlayer 1.3+ (Hardware-accelerated video playback)
- **Image Loading**: Coil 3.0 (Compose-first, lightweight image loader)
- **Serialization**: Kotlinx Serialization (Zero reflection overhead)

---

## 3. Core Feature Architecture

### 3.1 Smart Clipboard & Share Intent Interceptor
- **Share Activity (`ShareReceiverActivity`)**:
  - Registered for `android.intent.action.SEND` with MIME type `text/plain`.
  - When the user taps "Share" inside Instagram, choosing **Any DL** immediately captures the link, presents a small bottom sheet preview, and starts the download without opening the full UI.
- **Auto-Paste on App Resume**:
  - When the app is opened, `ClipboardManager` inspects the clipboard.
  - If a valid `instagram.com` link is detected, the URL is automatically inserted into the download bar with an instant "Fetch" button.

### 3.2 Granular Carousel & Multi-Media Picker
When downloading multi-slide posts (carousels containing both photos and videos):
- Any DL displays a carousel preview sheet.
- Users can choose:
  - "Download All" (Entire slide deck).
  - Select individual slides (e.g. only slide 2 and 4).
  - Select quality (Original HD vs Compressed).

### 3.3 Audio Extraction Feature
- For Reels and Clips with audio tracks, Any DL provides a dedicated "Extract Audio" toggle.
- Allows users to save background music directly as an `.m4a` / `.mp3` audio file into the `Music/AnyDL` directory.

### 3.4 In-App Private Session Manager
- A sandboxed WebView for Instagram login with:
  - Clear visual indicator: "Instagram Session: Connected / Disconnected".
  - One-tap "Log Out / Clear Cookies" button.
  - Zero storage of user credentials (only the session cookie tokens are stored locally in EncryptedSharedPreferences).

### 3.5 Storage & Android MediaStore Integration
- Fully compliant with Android Scoped Storage:
  - Videos saved to `MediaStore.Video.Media` in `Movies/Any DL/`.
  - Images saved to `MediaStore.Images.Media` in `Pictures/Any DL/`.
  - Audio saved to `MediaStore.Audio.Media` in `Music/Any DL/`.
- Custom download folder selector allowing users to redirect files to external SD cards or custom subdirectories.

