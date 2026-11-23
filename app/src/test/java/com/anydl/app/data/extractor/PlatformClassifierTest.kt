package com.anydl.app.data.extractor

import com.anydl.app.core.model.Platform
import org.junit.Assert.assertEquals
import org.junit.Test

class PlatformClassifierTest {
    @Test
    fun classifiesTheActualHost() {
        assertEquals(Platform.INSTAGRAM, PlatformClassifier.classify("https://WWW.Instagram.com/reel/Example/?name=x.com"))
        assertEquals(Platform.REDDIT, PlatformClassifier.classify("https://v.redd.it/example"))
        assertEquals(Platform.TWITTER_X, PlatformClassifier.classify("https://t.co/example"))
    }

    @Test
    fun rejectsUnsupportedHosts() {
        assertEquals(Platform.UNKNOWN, PlatformClassifier.classify("https://example.invalid/?source=instagram.com"))
        assertEquals(Platform.UNKNOWN, PlatformClassifier.classify("https://youtu.be/example?source=x.com"))
    }

    @Test
    fun extractsIdentifiersFromPlatformLinks() {
        assertEquals("Example", PlatformClassifier.extractShortcodeOrId(
            "https://www.instagram.com/reel/Example/?name=x.com", Platform.INSTAGRAM
        ))
        assertEquals("123", PlatformClassifier.extractShortcodeOrId(
            "https://www.facebook.com/watch/?v=123", Platform.FACEBOOK
        ))
    }
}
