package com.anydl.app.data.extractor

import com.anydl.app.core.model.Platform

object PlatformClassifier {

    private val INSTAGRAM_REGEX = Regex("""https?://(?:www\.)?(?:instagram\.com|instagr\.am)/(?:[a-zA-Z0-9_.-]+/)?(?:share/)?(?:p|reel|reels|stories|tv|r)/([A-Za-z0-9_-]+)""")
    private val INSTAGRAM_SHARE_DIRECT_REGEX = Regex("""https?://(?:www\.)?(?:instagram\.com|instagr\.am)/share/([A-Za-z0-9_-]+)""")
    private val TWITTER_X_REGEX = Regex("""https?://(?:www\.|mobile\.)?(?:twitter\.com|x\.com)/(?:#!/)?(?:\w+/status|i/status)/(\d+)""")
    private val FACEBOOK_REGEX = Regex("""https?://(?:www\.|m\.|web\.)?(?:facebook\.com|fb\.watch)/(?:reel/|watch/\?v=|.+?/videos/|share/v/|share/r/)?([A-Za-z0-9._-]+)""")
    private val THREADS_REGEX = Regex("""https?://(?:www\.)?threads\.net/(?:@[\w._-]+/post/|t/)([A-Za-z0-9_-]+)""")

    fun classify(url: String): Platform {
        val trimmed = url.trim()
        return when {
            TWITTER_X_REGEX.containsMatchIn(trimmed) -> Platform.TWITTER_X
            INSTAGRAM_REGEX.containsMatchIn(trimmed) || INSTAGRAM_SHARE_DIRECT_REGEX.containsMatchIn(trimmed) || trimmed.contains("instagram.com") || trimmed.contains("instagr.am") -> Platform.INSTAGRAM
            THREADS_REGEX.containsMatchIn(trimmed) || trimmed.contains("threads.net") -> Platform.THREADS
            FACEBOOK_REGEX.containsMatchIn(trimmed) || trimmed.contains("facebook.com") || trimmed.contains("fb.watch") -> Platform.FACEBOOK
            else -> Platform.fromUrl(trimmed)
        }
    }

    fun extractShortcodeOrId(url: String, platform: Platform): String? {
        val trimmed = url.trim()
        return when (platform) {
            Platform.INSTAGRAM -> {
                INSTAGRAM_REGEX.find(trimmed)?.groupValues?.get(1)
                    ?: INSTAGRAM_SHARE_DIRECT_REGEX.find(trimmed)?.groupValues?.get(1)
                    ?: run {
                        // Fallback manual isolation if query params or trailing fragments obscure regex
                        val clean = trimmed.substringBefore("?")
                        val parts = clean.split("/").filter { it.isNotBlank() }
                        for (i in 0 until parts.size - 1) {
                            val part = parts[i]
                            if (part in listOf("reel", "reels", "p", "stories", "tv", "r", "share")) {
                                val candidate = parts[i + 1]
                                if (candidate != "audio" && candidate != "r" && candidate.length >= 5) {
                                    return@run candidate
                                }
                            }
                        }
                        null
                    }
            }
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

