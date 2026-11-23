# Facebook extraction

Maintained by Biraj • Any DL Studio. Implementation is in [FacebookExtractor.kt](../app/src/main/java/com/anydl/app/data/extractor/FacebookExtractor.kt).

The extractor handles public Reel, Watch, video, and resolvable share links. It resolves the canonical page and looks for playable streams in the returned HTML using desktop and crawler request variants.

The parser looks for progressive video before selecting a fallback candidate. Where the page exposes a separate audio representation, the preview offers the original audio track. The app does not convert video to MP3 or merge separate DASH tracks. Source restrictions or missing media can make a public URL unavailable to the app.
