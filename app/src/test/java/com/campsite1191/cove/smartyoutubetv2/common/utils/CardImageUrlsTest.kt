package com.campsite1191.cove.util

import org.junit.Assert.assertEquals
import org.junit.Test

class CardImageUrlsTest {
    private companion object {
        // The url of the feed of a video in a thumbnail test that ended: gone
        const val VARIANT_URL = "https://i.ytimg.com/vi/fHY0sjAejcA/sddefault_custom_2.jpg?sqp=CKCM79YG&rs=AOn4CLBRCdnyZy9_n0VFUz7cfleOu3J-BQ"
        const val MAXRES_URL = "https://i.ytimg.com/vi/fHY0sjAejcA/maxresdefault.jpg"
        const val HQ720_URL = "https://i.ytimg.com/vi/fHY0sjAejcA/hq720.jpg"
        const val SD_URL = "https://i.ytimg.com/vi/fHY0sjAejcA/sddefault.jpg"
        const val MAIN_THUMB_URL = "https://i.ytimg.com/vi/fHY0sjAejcA/hqdefault.jpg"
        const val DEARROW_URL = "https://dearrow-thumb.ajay.app/api/v1/getThumbnail?videoID=fHY0sjAejcA&time=12.5"
    }

    @Test
    fun dearrowThenHighResolutionThenTheFeed() {
        val urls = CardImageUrls()

        assertEquals(
            listOf(MAXRES_URL, HQ720_URL, SD_URL, MAIN_THUMB_URL, VARIANT_URL),
            urls.get(null, VARIANT_URL, VARIANT_URL, "fHY0sjAejcA")
        )
        assertEquals(
            listOf(DEARROW_URL, MAXRES_URL, HQ720_URL, SD_URL, MAIN_THUMB_URL, VARIANT_URL),
            urls.get(DEARROW_URL, VARIANT_URL, VARIANT_URL, "fHY0sjAejcA")
        )
    }

    /**
     * The url of the feed is the main thumbnail already (e.g. "hqdefault.jpg" of the WEB client): it isn't asked for twice
     */
    @Test
    fun eachUrlIsTriedOnce() {
        val urls = CardImageUrls()

        assertEquals(
            listOf(MAXRES_URL, HQ720_URL, SD_URL, MAIN_THUMB_URL),
            urls.get(null, MAIN_THUMB_URL, MAIN_THUMB_URL, "fHY0sjAejcA")
        )
    }

    /**
     * A channel, a chapter, a group has no video: no main thumbnail
     */
    @Test
    fun noVideoNoMainThumbnail() {
        val urls = CardImageUrls()
        val iconUrl = "https://yt3.ggpht.com/ytc/channel-icon=s176-c-k-c0x00ffffff-no-rj"

        assertEquals(listOf(iconUrl), urls.get(null, iconUrl, iconUrl, null))
    }

    @Test
    fun theMissingOnesAreLeftOut() {
        val urls = CardImageUrls()

        urls.markMissing(MAXRES_URL)
        urls.markMissing(HQ720_URL)

        assertEquals(
            listOf(SD_URL, MAIN_THUMB_URL, VARIANT_URL),
            urls.get(null, null, VARIANT_URL, "fHY0sjAejcA")
        )
        assertEquals(
            listOf(DEARROW_URL, SD_URL, MAIN_THUMB_URL, VARIANT_URL),
            urls.get(DEARROW_URL, null, VARIANT_URL, "fHY0sjAejcA")
        )
    }

    /**
     * Even when it's missing too (e.g. a video taken down), the card ends with the last one: there's always a url to load
     */
    @Test
    fun theLastIsTriedAnyway() {
        val urls = CardImageUrls()

        urls.markMissing(MAXRES_URL)
        urls.markMissing(HQ720_URL)
        urls.markMissing(SD_URL)
        urls.markMissing(MAIN_THUMB_URL)
        urls.markMissing(VARIANT_URL)

        assertEquals(listOf(VARIANT_URL), urls.get(null, null, VARIANT_URL, "fHY0sjAejcA"))
    }

    /**
     * Nothing to load: a null, so Coil shows the placeholder
     */
    @Test
    fun noUrlAtAll() {
        assertEquals(listOf<String?>(null), CardImageUrls().get(null, null, null, null))
    }
}
