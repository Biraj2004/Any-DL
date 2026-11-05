package com.anydl.app.core.model

import androidx.annotation.DrawableRes
import com.anydl.app.R

enum class Platform(
    val displayName: String,
    @DrawableRes val iconRes: Int,
    val colorHex: Long
) {
    ALL("All", R.drawable.ic_anydl_logo, 0xFF4F46E5),
    INSTAGRAM("Instagram", R.drawable.ic_platform_instagram, 0xFFE1306C),
    TWITTER_X("X (Twitter)", R.drawable.ic_platform_x, 0xFFFFFFFF),
    FACEBOOK("Facebook", R.drawable.ic_platform_facebook, 0xFF1877F2),
    THREADS("Threads", R.drawable.ic_platform_threads, 0xFF10B981),
    REDDIT("Reddit", R.drawable.ic_platform_reddit, 0xFFFF4500),
    UNKNOWN("Unknown", R.drawable.ic_anydl_logo, 0xFF64748B);

    companion object {
        fun fromUrl(url: String): Platform {
            val lower = url.lowercase().trim()
            return when {
                lower.contains("instagram.com") || lower.contains("instagr.am") -> INSTAGRAM
                lower.contains("twitter.com") || lower.contains("x.com") -> TWITTER_X
                lower.contains("facebook.com") || lower.contains("fb.watch") || lower.contains("fb.com") -> FACEBOOK
                lower.contains("threads.net") || lower.contains("threads.com") -> THREADS
                lower.contains("reddit.com") || lower.contains("redd.it") -> REDDIT
                else -> UNKNOWN
            }
        }
    }
}

