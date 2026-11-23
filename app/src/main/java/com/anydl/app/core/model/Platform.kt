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
    THREADS("Threads", R.drawable.ic_platform_threads, 0xFFFFFFFF),
    REDDIT("Reddit", R.drawable.ic_platform_reddit, 0xFFFF4500),
    UNKNOWN("Unknown", R.drawable.ic_anydl_logo, 0xFF64748B)
}

