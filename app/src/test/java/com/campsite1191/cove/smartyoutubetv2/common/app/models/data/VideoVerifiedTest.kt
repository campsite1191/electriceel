package com.campsite1191.cove.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The verified badge is kept with a saved video, and absent from the ones saved before it existed.
 */
class VideoVerifiedTest {
    @Test
    fun newVideoIsNotVerified() {
        assertFalse(Video().isVerified)
    }

    @Test
    fun verifiedSurvivesSerialization() {
        val video = Video()
        video.title = "Title"
        video.videoId = "videoId"
        video.isVerified = true

        val restored = Video.fromString(video.toString())

        assertNotNull(restored)
        assertTrue(restored!!.isVerified)
    }

    @Test
    fun videoSavedBeforeTheBadgeIsNotVerified() {
        val video = Video()
        video.title = "Title"
        video.videoId = "videoId"
        val spec = video.toString()
        // The format before isVerified: its field (and delimiter) cut off the end
        val oldSpec = spec.substring(0, spec.lastIndexOf("&vi;"))

        val restored = Video.fromString(oldSpec)

        assertNotNull(restored)
        assertFalse(restored!!.isVerified)
    }
}
