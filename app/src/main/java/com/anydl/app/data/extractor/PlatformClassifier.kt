package com.anydl.app.data.extractor

import com.anydl.app.core.model.Platform

object PlatformClassifier {

    private val INSTAGRAM_REGEX = Regex("""https?://(?:www\.)?(?:instagram\.com|instagr\.am)/(?:[a-zA-Z0-9_.-]+/)?(?:share/)?(?:p|reel|reels|stories|tv|r)/([A-Za-z0-9_-]+)""")
    private val INSTAGRAM_SHARE_DIRECT_REGEX = Regex("""https?://(?:www\.)?(?:instagram\.com|instagr\.am)/share/([A-Za-z0-9_-]+)""")

    private val TWITTER_X_REGEX = Regex("""https?://(?:(?:www\.|mobile\.)?(?:twitter\.com|x\.com|vxtwitter\.com|fxtwitter\.com)/(?:(?:#!/)?(?:[\w.-]+/status|status|i/status|i/web/status)/(\d+))|t\.co/([a-zA-Z0-9_-]+))""")

    private val FACEBOOK_REGEX = Regex("""https?://(?:www\.|m\.|web\.)?(?:facebook\.com|fb\.watch)/(?:reel/|watch/\?v=|watch\?v=|.+?/videos/|share/v/|share/r/|share/p/|.+?/posts/)?([A-Za-z0-9._-]+)""")

    private val THREADS_REGEX = Regex("""https?://(?:www\.)?threads\.net/(?:@[\w._-]+/post/|t/|share/post/|post/)([A-Za-z0-9_-]+)""")

    fun classify(url: String): Platform {
        val trimmed = url.trim()
        return when {
            TWITTER_X_REGEX.containsMatchIn(trimmed) || trimmed.contains("twitter.com") || trimmed.contains("x.com") || trimmed.contains("t.co/") -> Platform.TWITTER_X
            INSTAGRAM_REGEX.containsMatchIn(trimmed) || INSTAGRAM_SHARE_DIRECT_REGEX.containsMatchIn(trimmed) || trimmed.contains("instagram.com") || trimmed.contains("instagr.am") -> Platform.INSTAGRAM
            THREADS_REGEX.containsMatchIn(trimmed) || trimmed.contains("threads.net") -> Platform.THREADS
            FACEBOOK_REGEX.containsMatchIn(trimmed) || trimmed.contains("facebook.com") || trimmed.contains("fb.watch") || trimmed.contains("fb.gg") -> Platform.FACEBOOK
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
            Platform.TWITTER_X -> {
                val m = TWITTER_X_REGEX.find(trimmed)
                val idMatch = m?.groupValues?.get(1)?.ifBlank { null }
                    ?: m?.groupValues?.get(2)?.ifBlank { null }
                idMatch ?: run {
                    // Fallback numeric search after /status/
                    Regex("""/status/(\d+)""").find(trimmed)?.groupValues?.get(1)
                }
            }
            Platform.THREADS -> {
                THREADS_REGEX.find(trimmed)?.groupValues?.get(1) ?: run {
                    val clean = trimmed.substringBefore("?")
                    val parts = clean.split("/").filter { it.isNotBlank() }
                    for (i in 0 until parts.size - 1) {
                        val part = parts[i]
                        if (part in listOf("post", "t", "share")) {
                            val candidate = parts[i + 1]
                            if (candidate != "post" && candidate.length >= 5) {
                                return@run candidate
                            }
                        }
                    }
                    null
                }
            }
            Platform.FACEBOOK -> {
                // If it's a watch?v= or story_fbid= parameter
                val vParam = Regex("""[?&]v=(\d+)""").find(trimmed)?.groupValues?.get(1)
                val fbidParam = Regex("""story_fbid=(\d+)""").find(trimmed)?.groupValues?.get(1)
                vParam ?: fbidParam ?: run {
                    val m = FACEBOOK_REGEX.find(trimmed)
                    val candidate = m?.groupValues?.get(1)
                    if (candidate != null && candidate !in listOf("watch", "reel", "share", "videos", "posts", "story.php")) {
                        candidate
                    } else {
                        // Find last path segment
                        trimmed.substringBefore("?").split("/").filter { it.isNotBlank() }.lastOrNull()
                    }
                }
            }
            else -> null
        }
    }
}
