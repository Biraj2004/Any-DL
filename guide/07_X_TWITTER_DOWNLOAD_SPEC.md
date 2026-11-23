# X (Twitter) extraction

Maintained by Biraj • Any DL Studio. Implementation is in [TwitterXExtractor.kt](../app/src/main/java/com/anydl/app/data/extractor/TwitterXExtractor.kt).

Status URLs on `x.com` and `twitter.com` use a numeric post ID. Supported short links are resolved before lookup.

## Extraction order

1. Request the X syndication response and parse the post's media. When multiple progressive MP4 variants are available, prefer the highest advertised bitrate. Photo URLs request the original size when the image host exposes that choice.
2. Try the FxTwitter JSON service if syndication does not yield media.
3. Try server-rendered OpenGraph metadata from the VxTwitter service.

The two fallback services are third parties and can receive the public post identifier or link. The app does not provide X login. Private posts, unavailable posts, and responses without a playable format may fail.
