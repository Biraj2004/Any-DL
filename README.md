<p align="center">
  <img src="assets/logo.svg" alt="Any DL logo" width="96" height="96">
</p>

# Any DL: Media Saver

Any DL saves media from supported public Instagram, X (Twitter), Facebook, Threads, and Reddit links. It runs on Android, requires no account, and contains no ads or analytics SDKs. Biraj • Any DL Studio maintains the app.

[Download the latest signed APK](https://github.com/Biraj2004/Any-DL/releases/latest)

## Download media

1. Paste a post link in the Downloader tab or choose Any DL from Android's share sheet.
2. Check the preview. For posts with multiple items, select the items to save.
3. Tap Download. Follow progress in Android notifications and open finished files from the Library or a compatible viewer.

Any DL requires Android 10 (API 29) or later. Files are placed under **Downloads > Any DL Downloads** in the **Any DL Videos**, **Any DL Images**, and **Any DL Audio** folders. Removing an entry from the Library removes its app record. Use the file manager to delete the saved file.

| Platform | Typical links | Media |
| --- | --- | --- |
| Instagram | Post, Reel, and share links | Photos, carousels, and video when available anonymously |
| X (Twitter) | Status links and supported short links | Photos and progressive MP4 variants |
| Facebook | Reel, Watch, video, and share links | Progressive video, plus separate audio when available |
| Threads | Post and share links | Photos and video from the target post |
| Reddit | Post, gallery, and Reddit short links | Images and progressive video when exposed by Reddit |

Availability varies with the source platform. Any DL uses public responses and has no Instagram sign-in or age-entry flow. YouTube is unsupported. The audio option appears when the source provides a separate track. Any DL saves that track in its original format without MP3 conversion.

Any DL has no developer-operated lookup or download server. Lookups go to the source platform, with third-party metadata fallbacks for X. See the [privacy policy](PRIVACY_POLICY.md) for what is sent and stored.

## Build from source

Use JDK 21 and install Android SDK Platform 36 and Build Tools 35.0.0. The checked-in Gradle wrapper configures the build tool version.

```sh
bash gradlew :app:testDebugUnitTest :app:lintRelease :app:assembleDebug
bash gradlew :app:assembleRelease :app:bundleRelease
```

On Windows, use `.\gradlew.bat` in place of `bash gradlew`. The debug APK is under `app/build/outputs/apk/debug/`. Successful release builds copy their versioned APK or AAB to `APK Release/`. The [Android Release workflow](.github/workflows/android-release.yml) bumps the patch version on `main`, generates notes from commits since the previous release, and publishes only the signed APK. See the [release and Play guide](guide/11_GOOGLE_PLAY_STORE_READINESS_GUIDE.md) for signing and distribution.

## Project documentation

- [Engineering and platform guides](guide/README.md)
- [Contributing](CONTRIBUTING.md) and [security reporting](SECURITY.md)
- [Privacy policy](PRIVACY_POLICY.md), [terms and conditions](TERMS_AND_CONDITIONS.md), and [legal notices](LEGAL.md)
- [GNU Affero General Public License v3.0](LICENSE)
