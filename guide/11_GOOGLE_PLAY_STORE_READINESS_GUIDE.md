# Guide 11: Google Play Store Readiness & Publication Playbook

**Application Name:** AnyDL: Universal Media Saver  
**Package Identifier:** `com.anydl.app`  
**Developer & Maintainer:** Biraj • Any DL Studio  
**Target API:** Android 15 (API level 35)  
**Minimum API:** Android 8.0 (API level 26)  

---

## 1. Overview & Play Store Policy Strategy

Google Play enforces strict automated and manual review policies regarding utilities, intellectual property, user data, and background operations. This guide provides the complete blueprint for submitting Any DL to the Google Play Console to ensure 100% first-pass approval without policy violations, trademark strikes, or metadata rejections.

---

## 2. Store Listing Metadata & Safe Copywriting

### 2.1 The Golden Rule for Downloader Listing Titles
Never use third-party trademark names in the primary application title. Automated Google Play crawlers instantly reject titles containing names like "Instagram Downloader" or "Twitter Video Saver".

| Field | Character Limit | Recommended Value | Policy Rationale |
| :--- | :--- | :--- | :--- |
| **App Title** | 30 characters | `AnyDL: Universal Media Saver` | Descriptive, unique, zero trademark conflicts |
| **Alternative Title** | 30 characters | `Any DL: Clean Media Saver` | Concise, focuses on ad-free utility |
| **Short Description** | 80 characters | `Fast, clean, and ad-free media saver for personal offline viewing.` | Highlights core value proposition without buzzwords |

---

### 2.2 Google Play Full Description

Copy and paste the text below into the **Full description** field in the Google Play Console:

```
AnyDL is a modern, privacy-first media utility built to save and organize your favorite publicly accessible videos, photos, carousels, and audio on your personal device.

Built from the ground up with zero advertisements and zero tracking, AnyDL delivers a pure, distraction-free experience.

KEY CAPABILITIES:
- 5-in-1 Platform Support: Save content from Instagram, X (Twitter), Facebook, Threads, and Reddit through one simple interface.
- 100% Ad-Free Guarantee: No banner ads, no popups, no interstitial videos, and no premium paywalls.
- Format Preferences: Choose between high-definition progressive video (MP4) or isolated audio tracks (MP3) before saving.
- Multi-Item Carousel Selector: Easily preview and selectively save individual photos and clips from multi-slide posts.
- Direct Device Storage: All files are organized directly into your device Downloads directory (Phone Storage > Downloads > Any DL Downloads).
- Lightweight & Fast: Engineered with modern Jetpack Compose for fluid animations and instant loading.

HOW TO USE:
1. Copy a link from your favorite social platform, or tap "Share" and select Any DL from the system share sheet.
2. Preview media items and choose your preferred format (Video or Audio).
3. Tap Download to save the file directly to your device storage.

PERMISSIONS & TRANSPARENCY:
- Internet: Used solely to fetch media streams directly from public content delivery networks.
- Notifications: Displays download progress and alerts when your file transfer is complete.
- Storage: Uses Android MediaStore Scoped Storage to save files directly to your Downloads folder without broad file access.

IMPORTANT DISCLAIMER & NOTICE:
- AnyDL is an independent client-side utility designed strictly for personal, private, and non-commercial archival and offline viewing under Fair Use (17 U.S.C. Section 107).
- Users are solely responsible for ensuring they possess the legal right or copyright holder authorization to download any content.
- All product names, logos, and trademarks referenced are the property of their respective owners. Mention of these platforms is strictly for technical compatibility and source identification.
- In strict adherence to Section 4.4 of the Google Play Developer Distribution Agreement and YouTube Terms of Service, AnyDL does not support downloading content from YouTube.
```

---

## 3. Google Play Data Safety Declaration

In the Google Play Console **App content > Data safety** questionnaire, submit the following answers:

### Question 1: Does your app collect or share any of the required user data types?
- **Answer:** **No**
- Any DL does not collect, track, or share any personal data, device identifiers, or usage metrics.

### Question 2: Is all of the user data collected by your app encrypted in transit?
- **Answer:** **Yes** (All network requests use TLS 1.3 / HTTPS).

### Question 3: Do you provide a way for users to request that their data be deleted?
- **Answer:** **Not applicable** (No user accounts or cloud storage exist). Users delete their data directly by clearing download history in the Library tab or clearing app cache.

---

## 4. Google Play Policy Declarations

### 4.1 Advertising ID Declaration
- Under **App content > Advertising ID**, select:
  - **No**, this app does not use the Android advertising ID.
- Any DL explicitly removes the advertising ID permission in `AndroidManifest.xml`:
  ```xml
  <uses-permission
      android:name="com.google.android.gms.permission.AD_ID"
      tools:node="remove" />
  ```

### 4.2 Foreground Service Declaration (Android 14+)
- **Service Type:** `DATA_SYNC`
- **Use Case:** File Transfer and Download Management.
- **Justification for Reviewers:**
  > "AnyDL uses a Foreground Service of type DATA_SYNC via Android WorkManager to download user-requested media files to the public Downloads folder. The service displays an ongoing notification showing transfer percentage, ensuring downloads complete reliably if the user switches apps."

### 4.3 Content Rating Questionnaire
- **Category:** Utility / Tools.
- Does the app contain violence? **No**.
- Does the app contain sexually explicit material? **No**.
- Does the app share user location? **No**.
- Does the app allow users to interact or exchange text? **No**.
- **Expected Rating:** Everyone (ESRB) / PEGI 3 / USK 0.

### 4.4 Target Audience
- Select: **13 and older** (to avoid additional Designed for Families requirements).

---

## 5. Visual Asset Specifications

All required store listing graphics are pre-rendered and available in the `assets/` directory:

| Asset Type | Dimensions | Format | File Location |
| :--- | :--- | :--- | :--- |
| **App Icon** | 512 x 512 px | 32-bit PNG, max 1024 KB | [`assets/icon_512.png`](../assets/icon_512.png) |
| **Feature Graphic** | 1024 x 500 px | 24-bit PNG, max 15 MB | [`assets/banner.png`](../assets/banner.png) |
| **Phone Screenshots** | Min 2, max 8 | 1080 x 2400 px PNG/JPG | Capture from running app on device |

---

## 6. Release Build & Signing Procedure

### 6.1 Generated Release Artifacts
Google Play requires new applications to be submitted as an **Android App Bundle (.aab)**:

- **App Bundle Path:** `app/build/outputs/bundle/release/app-release.aab`
- **Release APK Path:** `app/build/outputs/apk/release/app-release.apk` (for direct distribution)

### 6.2 Generating an Upload Keystore (One-Time Setup)
To sign your production App Bundle for the Play Store, generate a release keystore using Java `keytool`:

```bash
keytool -genkey -v -keystore anydl-release-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias anydl -storepass YourSecretPassword -keypass YourSecretPassword
```

### 6.3 Building the Signed Release Bundle
Run the Gradle bundle command:

```bash
.\gradlew.bat bundleRelease
```

The resulting `app-release.aab` is ready for direct upload to the Google Play Console under **Release > Production > Create new release**.

---

## 7. Submission Checklist

- [x] App bundle built and verified (`app-release.aab` generated).
- [x] Target SDK set to 35 (Android 15 compliant).
- [x] Advertising ID explicitly removed via manifest.
- [x] Scoped storage implemented (zero broad storage permissions).
- [x] 0 ad networks, 0 analytics trackers, 0 third-party SDKs.
- [x] Strict YouTube non-support declared in code and documentation.
- [x] Public Privacy Policy document available (`PRIVACY_POLICY.md`).
- [x] Public Terms and Conditions document available (`TERMS_AND_CONDITIONS.md`).
- [x] In-app legal, terms, and privacy viewer dialogs integrated.
- [x] Full developer attribution to Biraj • Any DL Studio.

