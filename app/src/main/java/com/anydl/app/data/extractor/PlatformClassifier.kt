package com.anydl.app.data.extractor

import com.anydl.app.core.model.Platform

object PlatformClassifier {

    private val INSTAGRAM_REGEX = Regex("""https?://(?:www\.)?(?:instagram\.com|instagr\.am)/(?:[a-zA-Z0-9_.-]+/)?(?:share/)?(?:p|reel|reels|stories|tv|r)/([A-Za-z0-9_-]+)""")
    private val INSTAGRAM_SHARE_DIRECT_REGEX = Regex("""https?://(?:www\.)?(?:instagram\.com|instagr\.am)/share/([A-Za-z0-9_-]+)""")

    private val TWITTER_X_REGEX = Regex("""https?://(?:(?:www\.|mobile\.)?(?:twitter\.com|x\.com|vxtwitter\.com|fxtwitter\.com)/(?:(?:#!/)?(?:[\w.-]+/status|status|i/status|i/web/status)/(\d+))|t\.co/([a-zA-Z0-9_-]+))""")

    private val FACEBOOK_REGEX = Regex("""https?://(?:www\.|m\.|web\.)?(?:facebook\.com|fb\.watch)/(?:reel/|watch/\?v=|watch\?v=|.+?/videos/|share/v/|share/r/|share/p/|.+?/posts/)?([A-Za-z0-9._-]+)""")

    private val THREADS_REGEX = Regex("""https?://(?:www\.)?(?:threads\.net|threads\.com)/(?:@[\w._-]+/post/|t/|share/post/|post/|share/)?([A-Za-z0-9_-]+)""")

    private val REDDIT_REGEX = Regex("""https?://(?:(?:www\.|old\.|sh\.|new\.)?reddit\.com/(?:r/[a-zA-Z0-9_]+/comments|comments|gallery)/([A-Za-z0-9]+)|(?:www\.)?redd\.it/([A-Za-z0-9]+)|(?:www\.)?v\.redd\.it/([A-Za-z0-9]+)|reddit\.com/r/[a-zA-Z0-9_]+/s/([A-Za-z0-9]+))""")

    fun classify(url: String): Platform {
        val trimmed = url.trim()
        return when {
            TWITTER_X_REGEX.containsMatchIn(trimmed) || trimmed.contains("twitter.com") || trimmed.contains("x.com") || trimmed.contains("t.co/") -> Platform.TWITTER_X
            INSTAGRAM_REGEX.containsMatchIn(trimmed) || INSTAGRAM_SHARE_DIRECT_REGEX.containsMatchIn(trimmed) || trimmed.contains("instagram.com") || trimmed.contains("instagr.am") -> Platform.INSTAGRAM
            THREADS_REGEX.containsMatchIn(trimmed) || trimmed.contains("threads.net") || trimmed.contains("threads.com") -> Platform.THREADS
            FACEBOOK_REGEX.containsMatchIn(trimmed) || trimmed.contains("facebook.com") || trimmed.contains("fb.watch") || trimmed.contains("fb.gg") || trimmed.contains("fb.com") -> Platform.FACEBOOK
            REDDIT_REGEX.containsMatchIn(trimmed) || trimmed.contains("reddit.com") || trimmed.contains("redd.it") || trimmed.contains("v.redd.it") -> Platform.REDDIT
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
                    Regex("""/status/(\d+)""").find(trimmed)?.groupValues?.get(1)
                }
            }
            Platform.THREADS -> {
                val clean = trimmed.substringBefore("?")
                val match = THREADS_REGEX.find(clean)?.groupValues?.getOrNull(1)
                if (!match.isNullOrBlank() && match !in listOf("share", "post", "t")) {
                    match
                } else {
                    val parts = clean.split("/").filter { it.isNotBlank() }
                    var foundCandidate: String? = null
                    for (i in 0 until parts.size - 1) {
                        val part = parts[i]
                        if (part in listOf("post", "t", "share")) {
                            val candidate = parts[i + 1]
                            if (candidate != "post" && candidate != "share" && candidate.length >= 5) {
                                foundCandidate = candidate
                                break
                            }
                        }
                    }
                    foundCandidate ?: parts.lastOrNull()?.takeIf { it.length >= 5 }
                }
            }
            Platform.FACEBOOK -> {
                val vParam = Regex("""[?&]v=(\d+)""").find(trimmed)?.groupValues?.get(1)
                val fbidParam = Regex("""story_fbid=(\d+)""").find(trimmed)?.groupValues?.get(1)
                vParam ?: fbidParam ?: run {
                    val m = FACEBOOK_REGEX.find(trimmed)
                    val candidate = m?.groupValues?.get(1)
                    if (candidate != null && candidate !in listOf("watch", "reel", "share", "videos", "posts", "story.php")) {
                        candidate
                    } else {
                        trimmed.substringBefore("?").split("/").filter { it.isNotBlank() }.lastOrNull()
                    }
                }
            }
            Platform.REDDIT -> {
                val m = REDDIT_REGEX.find(trimmed)
                val matchedId = m?.groupValues?.drop(1)?.firstOrNull { it.isNotBlank() }
                matchedId ?: run {
                    val clean = trimmed.substringBefore("?")
                    val parts = clean.split("/").filter { it.isNotBlank() }
                    for (i in 0 until parts.size - 1) {
                        val part = parts[i]
                        if (part in listOf("comments", "gallery", "s")) {
                            val candidate = parts[i + 1]
                            if (candidate.isNotBlank()) return@run candidate
                        }
                    }
                    if (clean.contains("redd.it/") || clean.contains("v.redd.it/")) {
                        parts.lastOrNull()
                    } else {
                        null
                    }
                }
            }
            else -> null
        }
    }
}
