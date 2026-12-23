package com.campsite1191.cove.media.googlecommon.common.helpers

import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ThumbnailResTest {
    @Test
    fun optimalPicksTheLargestAvailable() {
        assertEquals(
            "https://i.ytimg.com/vi/x/maxresdefault.jpg",
            YouTubeHelper.findOptimalResThumbnailUrl(
                listOf(
                    thumbnail("https://i.ytimg.com/vi/x/default.jpg"),
                    thumbnail("https://i.ytimg.com/vi/x/mqdefault.jpg"),
                    thumbnail("https://i.ytimg.com/vi/x/hqdefault.jpg"),
                    thumbnail("https://i.ytimg.com/vi/x/sddefault.jpg"),
                    thumbnail("https://i.ytimg.com/vi/x/maxresdefault.jpg")
                )
            )
        )
    }

    @Test
    fun optimalFallsBackToTheBestTheServerLists() {
        assertEquals(
            "https://i.ytimg.com/vi/x/sddefault.jpg",
            YouTubeHelper.findOptimalResThumbnailUrl(
                listOf(
                    thumbnail("https://i.ytimg.com/vi/x/default.jpg"),
                    thumbnail("https://i.ytimg.com/vi/x/hqdefault.jpg"),
                    thumbnail("https://i.ytimg.com/vi/x/sddefault.jpg")
                )
            )
        )
    }

    @Test
    fun optimalOfNothingIsNull() {
        assertNull(YouTubeHelper.findOptimalResThumbnailUrl(null))
        assertNull(YouTubeHelper.findOptimalResThumbnailUrl(emptyList()))
    }

    private fun thumbnail(url: String): Thumbnail {
        val thumbnail = Thumbnail()

        try {
            val field = Thumbnail::class.java.getDeclaredField("url")
            field.isAccessible = true
            field.set(thumbnail, url)
        } catch (e: ReflectiveOperationException) {
            throw AssertionError(e)
        }

        return thumbnail
    }
}
