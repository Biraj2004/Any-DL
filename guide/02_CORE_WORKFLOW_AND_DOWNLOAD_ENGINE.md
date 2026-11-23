# Download workflow

Any DL is maintained by Biraj • Any DL Studio.

## Link and preview

The Downloader accepts a pasted URL. `ShareDialogActivity` reads a URL from an Android share intent. Both paths call `UnifiedExtractorEngine`. It parses the URL, classifies the host, resolves recognized short links with a bounded redirect chain, and calls the platform extractor. The app preserves query parameters on platform requests where the source needs them.

An extractor returns `PostMetadata` with a list of `MediaItem` entries. The preview supports selection for posts with multiple media items. Audio is available when the source provides a separate track. The app saves the returned track directly.

## Transfer and storage

`DownloadRepository` checks whether a completed copy of the exact media URL still exists. It records new downloads in Room and queues a network-constrained WorkManager request. `DownloadWorker` streams the response using OkHttp and posts progress through a data-sync foreground notification. The Library reads the local records and opens downloaded files in external viewers.

`MediaStoreSaver` writes into the appropriate subfolder of `Downloads/Any DL Downloads`. It keeps the MediaStore row pending during the transfer, makes the row visible after success, and attempts to delete the row on errors or cancellation. Android 10 is the minimum supported version because it provides permission-free `MediaStore.Downloads` storage.

The Library delete control removes the Room entry. The saved file remains in Downloads. Android app data clearing removes the local app records and cache.

## Failures

Extraction can fail before a download is queued. A successful extraction can still be followed by an expired media URL or interrupted connection. Retry an expired link by extracting the original post again. Platform-specific behavior is documented in the [guide index](README.md).
