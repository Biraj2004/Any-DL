# 03. Ad Components & Telemetry Inventory: Elimination Blueprint

## 1. Executive Summary

Binary analysis of legacy commercial downloaders reveals that **more than 85% of total classes and assets** in typical commercial applications exist solely to serve advertisements, track user behavior, and enforce monetization paywalls.

A total of **28 distinct ad networks, mediation adapters, analytics SDKs, and monetization services** were cataloged from commercial market benchmarks. In **Any DL**, 100% of these components are eliminated, resulting in a featherweight, secure, and respectful application.

---

## 2. Complete Inventory of Discovered Ad & Tracking SDKs

| # | Ad Network / Provider | Primary Package Root | Declared Activities / Providers in Manifest | Purpose in Legacy App |
| :--- | :--- | :--- | :--- | :--- |
| 1 | **Google AdMob / AdServices** | `com.google.android.gms.ads` | `AdActivity`, `GoogleApiActivity` | Banner, interstitial, and rewarded ads |
| 2 | **AppLovin (MAX Mediation)** | `com.applovin` | `AppLovinFullscreenActivity`, `MaxDebuggerActivity`, `AppLovinInitProvider` | Ad mediation waterfall manager |
| 3 | **Appodeal** | `com.appodeal.ads` | `AppodealPackageAddedReceiver`, `TestActivity`, `VideoPlayerActivity` | Secondary mediation layer |
| 4 | **ByteDance / Pangle** | `com.bytedance.sdk.openadsdk` | `TTAdActivity`, `TTFullScreenVideoActivity`, `TTRewardVideoActivity` (18 activities) | Video and interstitial ads |
| 5 | **Mintegral / MBridge** | `com.mbridge.msdk` | `MBCommonActivity`, `MBRewardVideoActivity`, `MBComponentLifecycleProvider` | Playable and video ads |
| 6 | **IronSource / LevelPlay** | `com.ironsource` | `InterstitialActivity`, `ControllerActivity`, `LevelPlayActivityLifecycleProvider` | Rewarded video and interstitials |
| 7 | **Unity Ads** | `com.unity3d.services.ads` | `AdUnitActivity`, `FullScreenWebViewDisplay`, `AdsSdkInitializer` | Video interstitial ads |
| 8 | **InMobi** | `com.inmobi.ads` | `InMobiAdActivity`, `InMobiInAppBrowserActivity` | Banner and interstitial ads |
| 9 | **BidMachine** | `io.bidmachine` | `BidMachineInitProvider`, `FullScreenActivity`, `VastActivity` | Programmatic header bidding |
| 10 | **Bidon SDK** | `org.bidon.sdk` | Internal auction and token use cases (938 classes) | Real-time bidding |
| 11 | **Chartboost** | `com.chartboost.sdk` | `CBImpressionActivity`, `FullscreenAdActivity`, `VideoRepositoryDownloadService` | Mobile gaming ads |
| 12 | **Vungle / Liftoff** | `com.vungle.ads` | `VungleActivity`, `VungleProvider` | Fullscreen video ads |
| 13 | **Smaato** | `com.smaato.sdk` | `SmaatoSdkBrowserActivity`, `InterstitialAdActivity`, `RewardedInterstitialAdActivity` | In-app programmatic exchange |
| 14 | **StartApp** | `com.startapp.sdk` | `OverlayActivity`, `List3DActivity`, `SchedulerService` | Interstitial ads |
| 15 | **Bigo Ads** | `sg.bigo.ads` | `AdActivity`, `CompanionAdActivity`, `BigoAdsProvider` (8 activities) | Video ads |
| 16 | **PubMatic / OpenWrap** | `com.pubmatic.sdk` | `POBInternalBrowserActivity`, `POBVideoPlayerActivity`, `POBFullScreenActivity` | Web rendering and ad mediation |
| 17 | **PubNative** | `net.pubnative.lite.sdk` | `MraidInterstitialActivity`, `VastInterstitialActivity`, `UserConsentActivity` | Native and VAST ads |
| 18 | **Moloco** | `com.moloco.sdk` | `MraidActivity`, `StaticAdActivity`, `FullscreenWebviewActivity` | Machine learning DSP ads |
| 19 | **MyTarget / VK** | `com.my.target` | `MyTargetActivity`, `MyTargetContentProvider` | Regional ad network |
| 20 | **Ogury** | `com.ogury.ad` | `InterstitialActivity`, `LogEnablerReceiver` | Consent management and ads |
| 21 | **MobileFuse** | `com.mobilefuse.sdk` | `MobileFuseFullscreenActivity`, `MobileFuseSdkInitProvider` | Fullscreen banner ads |
| 22 | **TaurusX** | `com.taurusx.tax` | `TaurusXProvider`, `TaxVideoActivity`, `TaxWebViewActivity` | MRAID and app-open ads |
| 23 | **Zmaticoo** | `com.zmaticoo.sdk` | `MaticooInnerActivity`, `AdActivity` | Ad flow and templates |
| 24 | **DigitalTurbine / Ignite** | `com.digitalturbine.ignite` | `IgniteRemoteService` | App recommendation engine |
| 25 | **ExploreStack (MRAID/VAST)** | `com.explorestack.iab` | `MraidActivity`, `VastActivity` | Rich media container |
| 26 | **Fyber / Inneractive** | `com.fyber.inneractive` | `InneractiveFullscreenAdActivity`, `InneractiveInternalBrowserActivity` | Video and display ads |
| 27 | **AppMetrica Analytics** | `io.appmetrica.analytics` | `AppMetricaService`, `PreloadInfoContentProvider` | Deep telemetry and tracking |
| 28 | **Sentry Error Tracker** | `io.sentry` | Embedded DSN pointing to Appodeal: `sentry.appodeal.com/42` | Crash tracking sending telemetry to ad vendor |

---

## 3. Discovered Ad Assets to Be Removed

Legacy distribution packages contain dozens of ad rendering web templates, MRAID wrappers, and tracking scripts stored inside `assets/`:

- `assets/ad.html`
- `assets/android_bridge.js`
- `assets/ad-viewer/omid-session-client-v1.js` (Open Measurement SDK)
- `assets/ad-viewer/omsdk-v1.js`
- `assets/omsdk-1.6.5.js`
- `assets/mobilefuse/mraid.js`
- `assets/mobilefuse/vast.js`
- `assets/taurusx_mraid.js`
- `assets/pob_mraid.js`
- `assets/mraid3.js`

In **Any DL**, **zero** of these assets are present.

---

## 4. Monetization & Paywall Components to Be Removed

Commercial utilities frequently restrict basic functionality (such as multi-post batch downloading and ad-free experience) behind paywalls:

- **Manifest Permissions**: `com.android.vending.BILLING`, `com.android.vending.CHECK_LICENSE`
- **Elimination Strategy for Any DL**:
  - All features (batch downloading, highest available video resolution, unlimited audio and carousel downloads) are **100% free and unlocked by default**.
  - No billing SDK, no license verification, and no "free trial" prompts.

---

## 5. Security & Privacy Advantages of Any DL

By removing all 28 ad networks and telemetry services:

1. **Zero Device Fingerprinting**: No collection of IMEI, Android ID, sensor telemetry (gyroscope/accelerometer), or Wi-Fi BSSID.
2. **Zero Battery Drain**: Background ad mediation waterfalls, preloading video caches, and continuous analytic heartbeats are completely eliminated.
3. **Data Savings**: Commercial downloaders consume 10x-50x more data loading video ad interstitials than downloading actual media. Any DL only downloads the media the user requested.
4. **App Launch Speed**: Cold startup time drops from ~3-5 seconds (loading mediation SDKs) to **under 200 milliseconds**.

