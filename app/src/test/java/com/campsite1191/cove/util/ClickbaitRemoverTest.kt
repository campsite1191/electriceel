package com.campsite1191.cove.util

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class ClickbaitRemoverTest {
    @Test
    fun framesReplaceTheThumbnail() {
        assertEquals(
            "https://i.ytimg.com/vi/fHY0sjAejcA/hq1.jpg$QUERY",
            ClickbaitRemover.updateThumbnail("https://i.ytimg.com/vi/fHY0sjAejcA/sddefault.jpg$QUERY", ClickbaitRemover.THUMB_QUALITY_START)
        )
        assertEquals(
            "https://i.ytimg.com/vi/fHY0sjAejcA/hq3.jpg",
            ClickbaitRemover.updateThumbnail("https://i.ytimg.com/vi/fHY0sjAejcA/hqdefault.jpg", ClickbaitRemover.THUMB_QUALITY_END)
        )
        assertEquals(
            "https://i.ytimg.com/vi/fHY0sjAejcA/hq1.jpg",
            ClickbaitRemover.updateThumbnail("https://i.ytimg.com/vi/fHY0sjAejcA/maxresdefault.jpg", ClickbaitRemover.THUMB_QUALITY_START)
        )
    }

    /**
     * The variant of a thumbnail test (gone when the test ends) is replaced too
     */
    @Test
    fun framesReplaceTheVariantOfAThumbnailTest() {
        assertEquals(
            "https://i.ytimg.com/vi/fHY0sjAejcA/hq2.jpg$QUERY",
            ClickbaitRemover.updateThumbnail("https://i.ytimg.com/vi/fHY0sjAejcA/sddefault_custom_2.jpg$QUERY", ClickbaitRemover.THUMB_QUALITY_MIDDLE)
        )
    }

    @Test
    fun theDefaultQualityKeepsTheUrl() {
        val url = "https://i.ytimg.com/vi/fHY0sjAejcA/sddefault_custom_2.jpg$QUERY"

        assertEquals(url, ClickbaitRemover.updateThumbnail(url, ClickbaitRemover.THUMB_QUALITY_DEFAULT))
    }

    companion object {
        private const val QUERY = "?sqp=CKCM79YG&rs=AOn4CLBRCdnyZy9_n0VFUz7cfleOu3J-BQ"
    }
}
