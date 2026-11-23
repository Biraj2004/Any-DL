# Reddit extraction

Maintained by Biraj • Any DL Studio. Implementation is in [RedditExtractor.kt](../app/src/main/java/com/anydl/app/data/extractor/RedditExtractor.kt).

The extractor accepts public comments, gallery, and supported Reddit short links. It resolves the post identifier and looks for playable media in this order.

1. Reddit embed pages, including packaged media exposed by the embedded player.
2. Public RSS responses.
3. Reddit JSON responses, including the Old Reddit fallback.
4. HTML and OpenGraph metadata.

A packaged progressive MP4 can include both audio and video in one file. Reddit can also return video-only sources. Any DL does not join separate tracks. Reddit image previews are converted to original image URLs when the source data supports it. Gallery availability depends on whether the response exposes its individual items.
