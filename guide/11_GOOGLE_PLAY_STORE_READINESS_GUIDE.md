# Android release and Google Play readiness

Any DL is maintained by Biraj • Any DL Studio.

## GitHub APK distribution

The [Android Release workflow](../.github/workflows/android-release.yml) runs on pushes to `main` and supports manual runs. It derives the next patch from existing version tags and passes the version name and code to Gradle. After tests and lint, it verifies the signed APK's application ID, version, and certificate against the established release signing identity. It attaches `AnyDL-v<version>-release.apk` with a SHA-256 checksum and notes generated from commits since the previous release. Runs that are overtaken by a newer commit skip publication.

GitHub Actions uses the repository's `ANYDL_KEYSTORE_BASE64`, `ANYDL_STORE_PASSWORD`, `ANYDL_KEY_ALIAS`, and `ANYDL_KEY_PASSWORD` secrets. Keep the keystore and credentials out of Git. Local signing can read `.signing.properties` and a keystore under `.anydl-signing/`, both ignored by Git.

## Build a local bundle

```sh
bash gradlew :app:testDebugUnitTest :app:lintRelease :app:bundleRelease
```

On Windows, use `.\gradlew.bat`. The build exports the AAB to `APK Release/AnyDL-v<version>-release.aab`. For a distribution candidate, pass `-PanydlVersionName=<version>` and `-PanydlVersionCode=<code>`, and configure the correct signing identity before building. Verify the artifact using the intended distribution channel's signing requirements. GitHub automatically uploads the APK only.

## Play Console checks

The app supports Android 10 and later (API 29+) and targets Android 16 (API 36). Google Play requires API 36 for new and updated phone apps under its [current target API policy](https://support.google.com/googleplay/android-developer/answer/11926878). Store review and device validation are separate.

- Configure Play App Signing and register the intended upload key in the Console. The upload certificate authenticates your uploads. The app signing certificate determines whether installations can update across channels.
- Review the [privacy policy](../PRIVACY_POLICY.md) when completing Data safety. Consider the metadata requests made to source platforms and X fallback services.
- Review the data-sync foreground service declaration, permitted uses, and current Console questions.
- Use the listing icon, feature graphic, and numbered phone screenshots in [assets/playstore](../assets/playstore/). Refresh the screenshots when the release UI changes.
- Check the listing and demo media against [Google Play's intellectual property policy](https://support.google.com/googleplay/android-developer/answer/9888072). Use media you own or have permission to use.
- Exercise a real-device install or update, share flow, transfer, and Library opening before submitting. Verify the public storage folder on Android 10 and a current Android version.
