# Security Policy

## 1. Project Commitment

Any DL is an open-source Android utility maintained by Biraj • Any DL Studio. The app contains no advertising or telemetry SDKs.

---

## 2. Supported Versions

Security fixes are delivered in the [latest GitHub release](https://github.com/Biraj2004/Any-DL/releases/latest).

---

## 3. Security Architecture & Threat Model

Any DL adheres to defensive Android security best practices:

1. **Android Scoped Storage Enforcement**:
   - Media files are written strictly to standard public directories (`Downloads/Any DL Downloads/`) using the modern Android `MediaStore` API.
   - The application never requests `MANAGE_EXTERNAL_STORAGE`, broad filesystem access, or root privileges.

2. **Network and storage**
   - Any DL runs without a developer-operated backend. X metadata requests can use third-party fallbacks described in the [privacy policy](PRIVACY_POLICY.md).
   - Download history and previews are kept in local app storage. Saved media is written to public Downloads on Android 10 and later.

3. **Strict Ad & Telemetry Exclusion**:
   - The Google Advertising ID (`AD_ID`) permission is explicitly stripped in `AndroidManifest.xml`.
   - The application embeds zero analytics beacons, zero crash report telemetry SDKs, and zero behavioral tracking libraries.
   - Any unintentional inclusion of tracking or advertising components is treated as a critical security defect.

4. **Transport Layer Security (TLS)**:
   - The Android manifest disables cleartext traffic. HTTPS requests use the platform's TLS configuration through OkHttp.

---

## 4. Reporting a Vulnerability

If you discover a potential security vulnerability, security regression, or privacy issue within Any DL:

1. **Do Not File a Public Issue**:
   Please do not disclose potential vulnerabilities in public GitHub issues, discussions, or social media until they have been reviewed and addressed.

2. **Preferred Disclosure Method**:
   - Submit a report via [GitHub Private Vulnerability Reporting](https://github.com/Biraj2004/Any-DL/security/advisories/new).
   - Alternatively, contact the maintainer directly through the developer portal at [iambiraj.vercel.app](https://iambiraj.vercel.app).

3. **Report Information Checklist**:
   Please include the following details in your report:
   - Detailed description of the potential vulnerability or security concern.
   - Steps to reproduce or proof-of-concept payload/demonstration.
   - Affected platform, Android version, and device environment.
   - Suggested mitigation or fix, if identified.

---

## 5. Vulnerability Response Timeline

- **Initial Acknowledgment**: Within 48 hours of receipt.
- **Triage & Assessment**: Within 5 business days.
- **Fix & Disclosure**: Critical security issues will receive high-priority remediation, and a signed patch release will be published alongside an advisory.

---

## 6. Developer Attribution

Maintained by **Biraj • Any DL Studio**.
Website: [iambiraj.vercel.app](https://iambiraj.vercel.app)
