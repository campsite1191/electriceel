package com.campsite1191.cove.media.youtubeapi.formatbuilders.mpdbuilder

import androidx.core.view.isNotEmpty
import androidx.test.platform.app.InstrumentationRegistry
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitOkHttpHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.tests.TestHelpers
import com.campsite1191.cove.media.mediaserviceinterfaces.ServiceManager
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import com.campsite1191.cove.util.helpers.Helpers
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class YouTubeMPDBuilderTest {
    private lateinit var mService: ServiceManager

    @Before
    fun setUp() {
        // Fix temp video url ban
        Thread.sleep(3_000)

        GlobalPreferencesEntryPoint.from(InstrumentationRegistry.getInstrumentation().context)
        mService = YouTubeServiceManager.instance()
        mService.invalidateCache()
    }

    @After
    fun tearDown() {
        RetrofitOkHttpHelper.authHeaders.remove("Authorization")
    }

    @Test
    fun testThatCipheredFormatValid() {
        testVideoFormatUrl(TestHelpers.VIDEO_ID_MUSIC_2)
    }

    @Test
    fun testThatSignedCipheredFormatValid() {
        RetrofitOkHttpHelper.authHeaders["Authorization"] = TestHelpers.getAuthorization()

        testVideoFormatUrl(TestHelpers.VIDEO_ID_MUSIC_2)
    }

    @Test
    fun testThatSimpleFormatValid() {
        testVideoFormatUrl(TestHelpers.VIDEO_ID_CAPTIONS)
    }

    @Test
    fun testThatMpdNotEmpty() {
        val mediaItemDetails = mService.getMediaItemService().getFormatInfo(TestHelpers.VIDEO_ID_CAPTIONS)!!

        assertTrue("Is dash/sabr", mediaItemDetails.containsDashFormats() || mediaItemDetails.containsSabrFormats())

        val mpdStream = mediaItemDetails.createMpdStream()

        assertNotNull("Mpd stream not null", mpdStream)
        val mpdContent = Helpers.toString(mpdStream)
        assertFalse("Mpd content not empty", mpdContent!!.isEmpty())
    }

    private fun getMediaItemDetails(): MediaItemFormatInfo {
        val homeGroups = mService.getContentService().getHome()!!

        val mediaItems = homeGroups[0].mediaItems

        assertTrue("Media item not empty", mediaItems != null && mediaItems.isNotEmpty())

        val mediaItem = mediaItems!![0]!!

        return mService.getMediaItemService().getFormatInfo(mediaItem)!!
    }

    private fun testVideoFormatUrl(videoId: String) {
        val mediaItemDetails = mService.getMediaItemService().getFormatInfo(videoId)!!

        assertNotNull("Format info not empty", mediaItemDetails)
        assertTrue("Format list not empty", mediaItemDetails.adaptiveFormats!!.isNotEmpty())

        var url = mediaItemDetails.adaptiveFormats!![0].url

        if (url == null) {
            url = mediaItemDetails.serverAbrStreamingUrl
        }

        assertTrue("Video url is not empty", url != null)
        assertTrue("Video url is working", TestHelpers.urlExists(url))
    }
}
