package com.campsite1191.cove.media.youtubeapi.block

import com.campsite1191.cove.media.mediaserviceinterfaces.data.SponsorSegment
import com.campsite1191.cove.media.youtubeapi.block.data.Segment
import com.campsite1191.cove.media.youtubeapi.block.data.SegmentList
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog

@org.junit.experimental.categories.Category(com.campsite1191.cove.testing.LiveNetworkTest::class)
@RunWith(RobolectricTestRunner::class)
class SponsorBlockApiTest {
    @Before
    fun setUp() {
        // fix issue: No password supplied for PKCS#12 KeyStore
        // https://github.com/robolectric/robolectric/issues/5115
        System.setProperty("javax.net.ssl.trustStoreType", "JKS")

        ShadowLog.stream = System.out // catch Log class output
    }

    @Test
    fun testThatSegmentResultNotEmpty() {
        checkSegments(SponsorBlockService.instance.getSegmentList(VIDEO_ID))
    }

    @Test
    fun testThatSegmentByCategoryResultNotEmpty() {
        checkSegments(
            SponsorBlockService.instance.getSegmentList(
                VIDEO_ID,
                hashSetOf(
                    SponsorSegment.CATEGORY_SPONSOR,
                    SponsorSegment.CATEGORY_INTRO,
                    SponsorSegment.CATEGORY_OUTRO,
                    SponsorSegment.CATEGORY_INTERACTION,
                    SponsorSegment.CATEGORY_SELF_PROMO,
                    SponsorSegment.CATEGORY_MUSIC_OFF_TOPIC
                )
            )
        )
    }

    private fun checkSegments(segmentList: SegmentList?) {
        assertNotNull("Segment list not empty", segmentList)

        val segments = segmentList!!.segmentsProp

        assertNotNull("Segments not empty", segments)

        val firstSegment: Segment = segments!![0]

        assertNotNull("Category not empty", firstSegment.categoryProp)
        assertTrue("Start not empty", firstSegment.startValue > 0)
        assertTrue("End not empty", firstSegment.endValue > 0)
        assertNotNull("UUID not empty", firstSegment.uuidValue)
    }

    companion object {
        private const val VIDEO_ID = "0e3GPea1Tyg" // Mr. Beast
    }
}
