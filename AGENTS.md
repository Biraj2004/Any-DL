# Any DL engineering manual

Any DL is a client-side Android utility maintained by Biraj • Any DL Studio. Its listing name is Any DL: Media Saver. Release packages use `com.anydl.app` and require Android 10 (API 29) or later.

## Repository rules

- Keep Markdown, code comments, commit messages, and UI strings free of Unicode emojis. Keep maintainer attribution as Biraj • Any DL Studio.
- Use generic terms such as commercial utilities when discussing comparisons. Keep competitor product names out of public commits, documentation, and comments.
- Keep ads, trackers, telemetry, broad storage permissions, and account collection out of the app. Preserve explicit removal of `AD_ID` in the manifest.
- Reject YouTube URLs during classification. Keep extraction focused on public Instagram, X, Facebook, Threads, and Reddit links.
- Save new media through MediaStore to `Downloads/Any DL Downloads/`. Use pending rows during transfers and clean up failed writes. Preserve existing Library records and URI compatibility when updating storage code.
- Keep signing credentials in the Git-ignored `.signing.properties` and `.anydl-signing/` paths or approved GitHub Actions secrets. Keep credentials out of output and verify the established APK signing certificate before publishing.

## Source and build

The application uses Kotlin 2.0, Jetpack Compose, Material 3, Room, WorkManager, OkHttp, and Coil. The app module targets API 36 and uses JDK 21, AGP 8.10.1, and Gradle 8.11.1. The manifest and the version catalog are the sources of truth for supported Android APIs and dependencies.

- `app/src/main/java/com/anydl/app/data/extractor/` validates and extracts public post links.
- `data/repository/`, `core/database/`, and `service/` queue and persist downloads.
- `MainActivity.kt`, `ShareDialogActivity.kt`, and `ui/` implement the app and Android share flows.
- `guide/` documents the current architecture and platform behavior.

Run `bash gradlew :app:testDebugUnitTest :app:lintRelease :app:assembleDebug` or the corresponding Windows wrapper command. For packaging changes, verify release APK and AAB outputs. Successful release tasks export their own versioned artifact to `APK Release/`.

The Android Release workflow increments the patch tag, generates notes from commits since the last release, and publishes the verified APK. Keep generated release files out of Git. See [the release guide](guide/11_GOOGLE_PLAY_STORE_READINESS_GUIDE.md).
