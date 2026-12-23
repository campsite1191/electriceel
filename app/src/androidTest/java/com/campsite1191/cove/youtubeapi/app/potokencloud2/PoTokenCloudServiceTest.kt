package com.campsite1191.cove.media.youtubeapi.app.potokencloud2

import com.campsite1191.cove.di.GlobalPreferencesEntryPoint

import androidx.test.platform.app.InstrumentationRegistry
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.tests.TestHelpers
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.prefs.GlobalPreferences
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Ignore
import org.junit.Test

private const val VIDEO_ID = "K04WmBtVsOs"

@Ignore("Not actual")
internal class PoTokenCloudServiceTest {
    private lateinit var api: PoTokenCloudApi

    @Before
    fun setUp() {
        GlobalPreferencesEntryPoint.from(InstrumentationRegistry.getInstrumentation().context)
        api = RetrofitHelper.create(PoTokenCloudApi::class.java)
    }

    @Test
    fun testThatPoTokenNotEmpty() {
        getPoToken()
    }

    @Test
    fun testPoTokenOnVideoUrl() {
        testPoTokenResponse(getPoToken())
    }

    @Ignore("not used")
    @Test
    fun testHealth() = runBlocking {
        val tickle = api.healthCheck("${PO_TOKEN_CLOUD_BASE_URLS.random()}/health-check")

        val response = RetrofitHelper.getResponse(tickle)

        assertTrue("Health OK", response?.isSuccessful == true)
    }

    private fun getPoToken(): PoTokenResponse? = runBlocking {
        var poToken: PoTokenResponse? = null

        var baseUrl: String = PO_TOKEN_CLOUD_BASE_URLS.random()
        val retryTimes = PO_TOKEN_CLOUD_BASE_URLS.size
        for (i in 0 until retryTimes) {
            poToken = RetrofitHelper.get(api.getPoToken(baseUrl, VIDEO_ID))
            if (poToken?.poToken != null)
                break

            baseUrl = Helpers.getNextValue(PO_TOKEN_CLOUD_BASE_URLS, PO_TOKEN_CLOUD_BASE_URLS[i]) ?: baseUrl

            if (i < (retryTimes - 1))
                delay(50_000)
        }

        assertNotNull("PoToken is not empty", poToken?.poToken)

        return@runBlocking poToken
    }

    private fun testPoTokenResponse(poToken: PoTokenResponse?) {
        val mediaItemDetails: MediaItemFormatInfo = requireNotNull(
            YouTubeServiceManager.instance().getMediaItemService().getFormatInfo(VIDEO_ID))

        val url = requireNotNull(mediaItemDetails.adaptiveFormats)[0].url

        assertTrue("Video url is working", TestHelpers.urlExists("$url&pot=${poToken?.poToken}"))
    }
}