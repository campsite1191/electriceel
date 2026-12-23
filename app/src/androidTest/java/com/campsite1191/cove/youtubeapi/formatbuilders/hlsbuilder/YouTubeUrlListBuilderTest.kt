package com.campsite1191.cove.media.youtubeapi.formatbuilders.hlsbuilder

import androidx.test.platform.app.InstrumentationRegistry
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.googlecommon.common.helpers.tests.TestHelpers
import com.campsite1191.cove.media.mediaserviceinterfaces.ServiceManager
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class YouTubeUrlListBuilderTest {
    private lateinit var mService: ServiceManager

    @Before
    fun setUp() {
        // Fix temp video url ban
        Thread.sleep(3_000)

        GlobalPreferencesEntryPoint.from(InstrumentationRegistry.getInstrumentation().context)
        mService = YouTubeServiceManager.instance()
        mService.invalidateCache()
    }

    @Test
    fun testThatUrlListNotEmpty() {
        testUrlList(TestHelpers.VIDEO_ID_CAPTIONS)
    }

    @Test
    fun testThatCipheredUrlListNotEmpty() {
        testUrlList(TestHelpers.VIDEO_ID_MUSIC_2)
    }

    private fun testUrlList(videoId: String) {
        val mediaItemDetails = mService.getMediaItemService().getFormatInfo(videoId)!!

        val urlList = mediaItemDetails.createUrlList()

        assertNotNull("Url list not empty", urlList)

        for (url in urlList!!) {
            assertTrue("Video url is working", TestHelpers.urlExists(url))
        }
    }
}
