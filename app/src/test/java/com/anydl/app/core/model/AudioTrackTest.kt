package com.anydl.app.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AudioTrackTest {
    private val video = MediaItem("video", "https://example.invalid/video.mp4")
    private val post = PostMetadata("post", Platform.FACEBOOK, "https://example.invalid/post", "", "", mediaItems = listOf(video))

    @Test
    fun omitsAudioWhenOnlyVideoIsAvailable() {
        assertNull(post.audioTrack())
        assertNull(post.copy(mediaItems = listOf(video.copy(audioUrl = video.downloadUrl))).audioTrack())
    }

    @Test
    fun usesTheSeparateAudioSource() {
        val source = "https://example.invalid/audio.m4a"
        val item = post.copy(mediaItems = listOf(video.copy(audioUrl = source))).audioTrack()
        assertEquals(source, item?.downloadUrl)
        assertEquals(MediaType.AUDIO, item?.type)
        assertEquals("AnyDL_post_audio.m4a", item?.filename)
    }
}
