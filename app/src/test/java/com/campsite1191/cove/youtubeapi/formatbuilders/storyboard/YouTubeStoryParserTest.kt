package com.campsite1191.cove.media.youtubeapi.formatbuilders.storyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
class YouTubeStoryParserTest {
    @Before
    fun setUp() {
        // fix issue: No password supplied for PKCS#12 KeyStore
        // https://github.com/robolectric/robolectric/issues/5115
        System.setProperty("javax.net.ssl.trustStoreType", "JKS")

        ShadowLog.stream = System.out // catch Log class output
    }

    @Test
    fun testRegularVideoSB() {
        val storyboard = YouTubeStoryParser.from(REGULAR_VIDEO_SB).extractStory()!!

        assertNotNull("Has group size", storyboard.getGroupSize())
        assertTrue("Has group duration", storyboard.getGroupDurationMS() > 0)
    }

    @Test
    fun testSharperLevelIsChosen() {
        // The 320x180 level comes on 3x3 sheets: chosen over the wider-counted 160x90 one for its larger cells
        val spec = REGULAR_VIDEO_SB + "|320#180#9#3#3#2000#M\$M#ys1sharper"
        val storyboard = YouTubeStoryParser.from(spec).extractStory()!!

        assertEquals(320, storyboard.getGroupSize().getWidth())
        assertTrue(storyboard.getGroupUrl(0).contains("storyboard3_L3"))
    }

    @Test
    fun testLiveVideoSB() {
        val storyParser = YouTubeStoryParser.from(LIVE_VIDEO_SB)
        storyParser.setSegmentDurationUs(1_000_000)
        val storyboard = storyParser.extractStory()!!

        assertNotNull("Has group size", storyboard.getGroupSize())
        assertTrue("Has group duration", storyboard.getGroupDurationMS() > 0)
    }

    private companion object {
        private const val REGULAR_VIDEO_SB = "https://i.ytimg.com/sb/Pk2oW4SDDxY/storyboard3_L\$L/\$N.jpg|48#27#100#10#10#0#default#vpw4l5h3xmm2AkCT6nMZbvFIyJw|80#45#90#10#10#2000#M\$M#hCWDvBSbgeV52mPYmOHjgdLFI1o|160#90#90#5#5#2000#M\$M#ys1MKEnwYXA1QAcFiugAA_cZ81Q"
        private const val LIVE_VIDEO_SB = "https://i.ytimg.com/sb/CFsd4UxzpLo/storyboard_live_90_3x3_b1/M\$M.jpg?rs=AOn4CLAa9egpicnNt15TtgKW270vNRy5Bw#159#90#3#3"
    }
}
