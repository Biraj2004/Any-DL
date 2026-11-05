# Any DL -- Technical Analysis & 5-in-1 Architecture Guide

This directory contains the engineering documentation, protocol specifications, and architectural blueprints for developing **Any DL**, an ad-free 5-in-1 media downloader (Instagram, X/Twitter, Facebook, Threads, Reddit) attributed to Biraj.

## Master Documentation Index

### Part I: Engineering Analysis & Architecture
| Document | Description |
| :--- | :--- |
| **[01. Engineering Analysis Findings](01_APK_REVERSE_ENGINEERING_FINDINGS.md)** | Binary deconstruction of commercial downloader distribution packages, package declarations, multi-DEX structures, recovered SQLite Room database schemas, and manifest components. |
| **[02. Core Workflow & Download Engine](02_CORE_WORKFLOW_AND_DOWNLOAD_ENGINE.md)** | Media extraction logic: GraphQL web endpoints, SSR HTML JSON hydration parsing, fallback mirror scrapers, and authenticated cookie session management. |
| **[03. Ad Components & Telemetry Inventory](03_AD_COMPONENTS_AND_TELEMETRY_INVENTORY.md)** | Exhaustive catalog of all 28 third-party ad networks and trackers identified in commercial utilities, with the complete elimination and privacy architecture. |
| **[04. Any DL Architecture & Custom Branding](04_ANY_DL_CLONE_ARCHITECTURE_AND_BRANDING.md)** | Technical design and architectural specification for Any DL: custom vector branding, developer attribution, Material 3 design system, and modern Kotlin + Jetpack Compose stack. |
| **[05. Development Roadmap](05_REPLICATION_AND_DEVELOPMENT_ROADMAP.md)** | Phased plan for implementing the application from scratch across 6 development phases, including directory tree and testing guidelines. |

### Part II: 5-in-1 Download Protocol Specifications
| Document | Description |
| :--- | :--- |
| **[06. Instagram Download Protocol Spec](06_INSTAGRAM_DOWNLOAD_SPEC.md)** | Protocol specification for Instagram: GraphQL web queries, shortcode conversion, carousels, stories, highlights, and audio stream extraction. |
| **[07. X.com (Twitter) Download Protocol Spec](07_X_TWITTER_DOWNLOAD_SPEC.md)** | Protocol specification for X.com: Syndication CDN API (`cdn.syndication.twimg.com`), best-bitrate MP4 selection algorithm, original image downloads, and Guest Token fallback. |
| **[08. Facebook Download Protocol Spec](08_FACEBOOK_DOWNLOAD_SPEC.md)** | Protocol specification for Facebook: Short link redirection handling, SSR progressive MP4 stream extraction (`browser_native_hd_url`, `playable_url_quality_hd`), and mobile fallback. |
| **[09. Threads Download Protocol Spec](09_THREADS_DOWNLOAD_SPEC.md)** | Protocol specification for Threads: Threads GraphQL queries, SSR hydration JSON parsing, multi-image carousel extraction, and progressive video matching. |
| **[11. Reddit Download Protocol Spec](11_REDDIT_DOWNLOAD_SPEC.md)** | Protocol specification for Reddit: Direct JSON API parsing, progressive v.redd.it MP4 extraction, multi-image galleries, and OpenGraph SSR fallback. |

### Part III: Google Play Store Publication
| Document | Description |
| :--- | :--- |
| **[10. Google Play Store Readiness Guide](10_GOOGLE_PLAY_STORE_READINESS_GUIDE.md)** | Complete Google Play Console publication guide: safe title/metadata copywriting, Data Safety answers, target audience, foreground service declaration, and signed App Bundle (`.aab`) generation. |
