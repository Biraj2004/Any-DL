# Privacy Policy for Any DL

**Effective Date:** November 5, 2026  
**Last Updated:** November 5, 2026  
**Developer:** Biraj • Any DL Studio  
**Contact:** privacy@anydl.app  

---

## 1. Overview and Core Philosophy

Any DL is built on a fundamental principle: **your privacy is not negotiable**. Any DL is designed as a client-side media utility that functions entirely offline-first on your Android device. 

- Any DL does not require user accounts or registration.
- Any DL does not collect, track, log, or sell personal information.
- Any DL contains zero third-party advertising SDKs and zero analytics platforms.
- Any DL connects solely to the direct media servers of public URLs provided by the user.

---

## 2. Information We Do NOT Collect

We do not collect any personal data, including but not limited to:
- **Personal Identifiers:** No names, email addresses, phone numbers, or account credentials.
- **Device Identifiers:** No Android ID, advertising ID (GAID), IMEI, MAC address, or hardware serials.
- **Location Data:** No GPS, cellular triangulation, or IP-based geolocation data.
- **Usage and Analytics Data:** No tracking of app sessions, features used, button clicks, or URLs entered.
- **Cookies and Session Tokens:** Any DL does not store or transmit third-party login cookies to any remote server.

---

## 3. Permissions and On-Device Data Handling

Any DL requests only the minimum Android runtime permissions required for its core functionality:

### 3.1 Network Access (`INTERNET`, `ACCESS_NETWORK_STATE`)
- **Purpose:** Used strictly to fetch public media metadata and stream content directly from public content delivery networks (CDNs) requested by the user.
- **Data Flow:** Requests are made directly from the user's device to the public CDN. No traffic is routed through Any DL proxy servers.

### 3.2 Storage Access and Scoped Storage
- **Android 10 and Above (API 29+):** Any DL uses Android MediaStore Scoped Storage. It does not require broad file system access.
- **Storage Destination:** All media is written directly to the standard public directory:
  `Phone Storage/Downloads/Any DL Downloads/`
    - Subfolder: `Any DL Videos` (for video files)
    - Subfolder: `Any DL Images` (for image files)
    - Subfolder: `Any DL Audio` (for extracted audio files)
- **Local Database:** Download history is stored exclusively in a private local SQLite database on the user's device (`AnyDlDatabase`). This data never leaves the device and can be cleared at any time from the app settings.

### 3.3 Foreground Services and Notifications (`POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`)
- **Purpose:** Used solely to display the active download progress bar in the system notification shade and alert the user when a file transfer completes.
- **Behavior:** Notifications are non-promotional and terminate immediately upon download completion.

---

## 4. Third-Party Services and Zero-Tracking Guarantee

Any DL operates without third-party data-collection SDKs:
- **Zero Advertising SDKs:** No Google AdMob, Unity Ads, AppLovin, StartApp, InMobi, or similar networks.
- **Zero Telemetry/Crash Reporting SDKs:** No Firebase Analytics, Crashlytics, Adjust, AppsFlyer, or Sentry.
- **Zero Cloud Intermediaries:** There are no Any DL backend servers receiving your URLs, downloads, or media files.

---

## 5. Security and Data Retention

Because Any DL collects no personal data and operates without a remote server infrastructure, there is no remote database susceptible to data breaches. All downloaded content remains strictly on your local device storage under your control.

To delete all app-related records:
1. Clear the download history in the Any DL Library tab, or
2. Use the Android system settings: **Settings > Apps > Any DL > Storage > Clear Data**.

---

## 6. Children's Privacy

Any DL does not knowingly collect any information from children under the age of 13 (or under 16 in the European Union). The app does not collect personal data from any user regardless of age.

---

## 7. Compliance with Google Play Developer Policies

Any DL complies with the Google Play Developer Program Policies:
- **User Data Policy:** Compliant with minimal permission requirements and zero third-party data sharing.
- **Target API Level:** Built targeting modern Android versions (Android 15 / API 35) using Scoped Storage.
- **YouTube Policy:** In strict adherence to Section 4.4 of the Developer Distribution Agreement, Any DL does not support downloading content from YouTube.

---

## 8. Changes to this Privacy Policy

If this Privacy Policy is updated, the revision date at the top of this document will be amended accordingly. Because the app collects no user contact details, updates will be reflected directly in the app settings and the repository documentation.

---

## 9. Contact Information

For questions or inquiries regarding this Privacy Policy:
- **Developer:** Biraj • Any DL Studio
- **Project Repository:** https://github.com/Biraj2004/Any-DL
- **Email:** privacy@anydl.app

