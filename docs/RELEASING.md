# Android releases

Any DL is maintained by Biraj • Any DL Studio.

The [Android Release workflow](../.github/workflows/android-release.yml) runs on pushes to `main` and can also be started manually from Actions. It plans a patch version after the highest existing version tag, with `v1.0.4` and version code `6` as the baseline. The first new version is `v1.0.5` with version code `7`.

The workflow runs unit tests and release lint, then builds and verifies `APK Release/AnyDL-v<version>-release.apk`. It publishes the APK and release notes with its SHA-256 under GitHub Releases. The release tag points to the build commit. If `main` advances during a run, a stale build is skipped before publication.

## Signing setup

In **Settings > Secrets and variables > Actions**, set these repository secrets using the key that signed the published Any DL v1.0.4 APK. The workflow checks the signing certificate against that APK so existing installations can update. It runs tests and lint and skips publication until all four secrets are configured.

| Secret | Value |
| --- | --- |
| `ANYDL_KEYSTORE_BASE64` | Base64 of the existing signing keystore |
| `ANYDL_STORE_PASSWORD` | Keystore password |
| `ANYDL_KEY_ALIAS` | Signing key alias |
| `ANYDL_KEY_PASSWORD` | Signing key password |

After configuring the secrets, run **Android Release** manually from Actions on `main`.

## Local signing

Store the release key in `.anydl-signing/release.p12` and configure it in the Git-ignored `.signing.properties` file at the repository root.

```properties
ANYDL_KEYSTORE=.anydl-signing/release.p12
ANYDL_KEY_ALIAS=anydl-release
ANYDL_STORE_PASSWORD=<keystore password>
ANYDL_KEY_PASSWORD=<key password>
```

Environment variables with the same names take precedence. Local builds without a configured keystore use the Android debug key.
