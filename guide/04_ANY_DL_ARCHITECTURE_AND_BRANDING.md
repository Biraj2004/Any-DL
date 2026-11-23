# Architecture and branding

- **Installed app name** Any DL
- **Android share action** Media Saver
- **Google Play listing title** Any DL: Media Saver
- **Maintainer** Biraj • Any DL Studio
- **Application ID** `com.anydl.app`
- **Debug application ID** `com.anydl.app.debug`

## Source layout

| Path | Responsibility |
| --- | --- |
| `app/src/main/java/com/anydl/app` | Compose host and separate share activity |
| `core/model`, `core/database`, `core/network` | Media models, Room, and the shared OkHttp client |
| `data/extractor` | Platform routing and public response parsers |
| `data/repository` | Download records and WorkManager enqueue |
| `service` | Transfers, notifications, and MediaStore writes |
| `ui` | Downloader, Library, Settings, and shared Compose components |

The app uses Kotlin 2.0, Jetpack Compose, Material 3, Room, WorkManager, OkHttp, and Coil 2. Compose builds the previews. Android handles playback through an external viewer. API 29 is the install minimum. SDK and dependency versions are defined in [the app build](../app/build.gradle.kts) and [the version catalog](../gradle/libs.versions.toml).

Preserve existing download records when the Room schema changes by providing a migration.

## Assets

The two adaptive launcher icons share 108 dp background, foreground, and monochrome layers. The cyan and indigo mark fits within the centered 66 dp safe zone. Android supplies the themed tint and launcher mask. The notification status icon uses a separate monochrome silhouette.

The [512 px Play icon](../assets/playstore/store-icon-512.png) has square, full-bleed artwork so Play can apply its own mask. The [1024 × 500 feature graphic](../assets/playstore/feature-graphic-1024x500.png) uses the same navy, indigo, and cyan palette. Distribution assets should preserve the Any DL name and Biraj • Any DL Studio attribution.
