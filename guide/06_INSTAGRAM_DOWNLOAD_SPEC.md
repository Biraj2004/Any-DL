# Instagram extraction

Maintained by Biraj • Any DL Studio. Implementation is in [InstagramExtractor.kt](../app/src/main/java/com/anydl/app/data/extractor/InstagramExtractor.kt).

Public `/p/`, `/reel/`, and resolvable share links are the supported entry points. Share URLs are resolved before extracting the shortcode. The original query is tried on the page request, followed by canonical post and Reel paths.

## Extraction order

1. Try server-rendered pages with alternate crawler user agents. Parse embedded carousel data and video candidates. Keep a single image as fallback while checking for richer media.
2. Try the logged-out Polaris GraphQL response.
3. Try Instagram's media-info endpoint and the alternate web GraphQL query.
4. Return any retained image or report a failure. If oEmbed reports `MIN_AGE_ACCOUNT`, show the specific restriction.

Instagram can return an HTTP success with no playable media. The app uses an anonymous connection, and eligibility is decided by Instagram. An account or age prompt in Any DL would not change that response. Stories, Highlights, and standalone audio pages are outside the supported download flow. A Reel preview image can be available even when a playable video is absent.
