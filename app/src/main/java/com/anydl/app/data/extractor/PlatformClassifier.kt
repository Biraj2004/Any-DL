package com.anydl.app.data.extractor

import com.anydl.app.core.model.Platform

object PlatformClassifier {

    private val INSTAGRAM_REGEX = Regex("""https?://(?:www\.)?(?:instagram\.com|instagr\.am)/(?:p|reel|reels|stories|tv|share)/([A-Za-z0-9_-]+)""")
    private val TWITTER_X_REGEX = Regex("""https?://(?:www\.|mobile\.)?(?:twitter\.com|x\.com)/(?:#!/)?(?:\w+/status|i/status)/(\d+)""")
    private val FACEBOOK_REGEX = Regex("""https?://(?:www\.|m\.|web\.)?(?:facebook\.com|fb\.watch)/(?:reel/|watch/\?v=|.+?/videos/|share/v/)?([A-Za-z0-9._-]+)""")
    private val THREADS_REGEX = Regex("""https?://(?:www\.)?threads\.net/(?:@[\w._-]+/post/|t/)([A-Za-z0-9_-]+)""")

    fun classify(url: String): Platform {
        val trimmed = url.trim()
        return when {
            TWITTER_X_REGEX.containsMatchIn(trimmed) -> Platform.TWITTER_X
            INSTAGRAM_REGEX.containsMatchIn(trimmed) || trimmed.contains("instagram.com") -> Platform.INSTAGRAM
            THREADS_REGEX.containsMatchIn(trimmed) || trimmed.contains("threads.net") -> Platform.THREADS
            FACEBOOK_REGEX.containsMatchIn(trimmed) || trimmed.contains("facebook.com") || trimmed.contains("fb.watch") -> Platform.FACEBOOK
            else -> Platform.fromUrl(trimmed)
        }
    }

    fun extractShortcodeOrId(url: String, platform: Platform): String? {
        val trimmed = url.trim()
        return when (platform) {
            Platform.INSTAGRAM -> INSTAGRAM_REGEX.find(trimmed)?.groupValues?.get(1)
            Platform.TWITTER_X -> TWITTER_X_REGEX.find(trimmed)?.groupValues?.get(1)
            Platform.THREADS -> THREADS_REGEX.find(trimmed)?.groupValues?.get(1)
            Platform.FACEBOOK -> {
                // If it's a short fb.watch link, shortcode is the slug; for watch?v= it's the number
                val vParam = Regex("""[?&]v=(\d+)""").find(trimmed)?.groupValues?.get(1)
                vParam ?: FACEBOOK_REGEX.find(trimmed)?.groupValues?.get(1)
            }
            else -> null
        }
    }
}

