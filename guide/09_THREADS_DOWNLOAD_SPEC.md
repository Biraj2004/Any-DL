# Threads extraction

Maintained by Biraj • Any DL Studio. Implementation is in [ThreadsExtractor.kt](../app/src/main/java/com/anydl/app/data/extractor/ThreadsExtractor.kt).

The extractor reads post links from `threads.com` and `threads.net`, including supported short and share URLs. It follows redirects, then derives the shortcode and numeric media ID for the target post.

The extractor tries crawler and desktop HTML responses. It looks for the target in hydration JSON and checks its identifier to avoid selecting media from recommendations. Matching responses can provide a video or multiple images. As with other platforms, results depend on the public response for that particular post.
