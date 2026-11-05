# Contributing to Any DL

Thank you for your interest in contributing to **Any DL** (Universal 5-in-1 Social Media Downloader). Any DL is an open-source, high-performance Android utility engineered from the ground up for speed, user privacy, and zero advertisements.

To maintain code quality, security standards, and brand integrity, all contributors must adhere to the guidelines set forth in this document.

---

## 1. Code of Conduct & Foundational Principles

Any DL was built to prove that an enterprise-grade utility can exist without advertising bloat, invasive telemetry, or artificial paywalls. All contributions must respect these foundational principles.

### Inviolable Rules for All Contributions:

1. **Strictly Zero Unicode Emojis**:
   - Never insert emojis into any source file (`.kt`, `.java`), layout or resource file (`.xml`), Markdown documentation (`.md`), commit message, or pull request description.
   - Use plain ASCII characters, bullet points (`•`, `-`), or alphanumeric headers instead.

2. **No Competitor Mentions**:
   - Never name or reference commercial competitor applications in code comments, documentation, commit messages, or pull requests.
   - Refer only to "commercial utilities", "traditional benchmarks", or "legacy alternatives".

3. **Zero Ads & Zero Telemetry**:
   - Never introduce advertising SDKs, mediation adapters, analytics beacons, or user tracking libraries.
   - The explicit removal of the Google Advertising ID (`AD_ID`) in `AndroidManifest.xml` must always remain intact.

4. **Android Scoped Storage Compliance**:
   - Never request `MANAGE_EXTERNAL_STORAGE` or broad filesystem permissions.
   - All media files must be written strictly to `Phone Storage/Downloads/Any DL Downloads/` via the standard Android `MediaStore` API.

5. **Strict YouTube Non-Support**:
   - In strict compliance with Section 4.4 of the Google Play Developer Distribution Agreement, never implement YouTube downloading logic.
   - YouTube URLs must be rejected at the input classifier level.

6. **Developer Attribution**:
   - Preserve and enforce developer attribution to **Biraj • Any DL Studio** in UI screens, manifests, documentation, and legal notices.

---

## 2. Development Environment Setup

### Prerequisites:
- **JDK**: Java Development Kit 21 (Eclipse Adoptium Temurin 21 recommended)
- **Android SDK**: Platform 35 (Android 15 / Vanilla Ice Cream)
- **Build Tools**: 35.0.0
- **Android Studio**: Android Studio Koala Feature Drop or newer
- **Gradle**: Gradle 8.9 (managed via the included `gradlew` wrapper)

### Getting the Code:
```bash
git clone https://github.com/Biraj2004/Any-DL.git
cd "Any DL"
```

### Verifying the Build:
```bash
# Verify Gradle wrapper
./gradlew help

# Compile release Kotlin sources
./gradlew compileReleaseKotlin

# Build debug APK
./gradlew assembleDebug

# Build optimized release APK and Play Console AAB
./gradlew assembleRelease bundleRelease
```

---

## 3. Architecture & Code Style Guidelines

Any DL follows modern Android Single-Activity Clean Architecture with Unidirectional Data Flow (UDF):

- **Language**: Kotlin 2.0.0 with strict typing, coroutines, and structured concurrency.
- **UI Framework**: Jetpack Compose with Material Design 3. Avoid legacy XML views in application screens.
- **Local Persistence**: AndroidX Room 2.6 (SQLite) with KSP code generation.
- **Background Tasks**: AndroidX WorkManager 2.9 leveraging `DATA_SYNC` Foreground Services for Android 14+ compatibility.
- **Networking**: OkHttp 4.12 with TLS 1.3 / HTTP/2 support. All network requests must occur on `Dispatchers.IO`.
- **Media Loading**: Coil 3 for Compose image pipelines.
- **Minification**: R8 rules in `app/proguard-rules.pro` targeting single-DEX output and maximum code shrinking.

---

## 4. Submitting a Pull Request (PR)

### Step 1: Branch Creation
Create a descriptive feature or bugfix branch off `main`:
```bash
git checkout -b feature/reddit-gallery-enhancement
# or
git checkout -b fix/facebook-stream-redirect
```

### Step 2: Coding & Formatting
- Ensure all new public methods, classes, and extractors have clear documentation.
- Maintain existing architecture patterns in `app/src/main/java/com/anydl/app/`.
- Ensure new platform features implement the `MediaExtractor` interface.

### Step 3: Pre-Commit Verification
Before submitting your changes, run this checklist:
1. `./gradlew compileReleaseKotlin` passes with 0 errors.
2. `./gradlew assembleRelease bundleRelease` succeeds and generates release artifacts.
3. No Unicode emojis exist in any modified file or commit message.
4. No competitor names are mentioned.

### Step 4: Commit Message Convention
Use conventional commits formatted in plain ASCII:
- `feat: add support for platform audio extraction`
- `fix: resolve redirect handling for short links`
- `docs: update protocol specifications for v1.0.3`
- `refactor: clean up viewmodel state handling`

### Step 5: Open a Pull Request
- Target the `main` branch.
- Provide a clear, detailed summary of what was changed and why.
- Confirm compliance with the inviolable principles outlined in Section 1.

---

## 5. License

By contributing to Any DL, you agree that your contributions will be licensed under the project's **GNU Affero General Public License v3.0 (GNU AGPLv3)**.
