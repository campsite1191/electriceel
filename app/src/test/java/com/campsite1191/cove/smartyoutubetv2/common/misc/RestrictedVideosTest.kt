package com.campsite1191.cove.manager

import android.content.Context
import com.campsite1191.cove.config.prefs.GeneralData
import com.campsite1191.cove.di.GeneralDataEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.youtubeapi.videoinfo.VideoInfoService
import com.campsite1191.cove.util.Utils
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * In Child mode the formats of a video to play are fetched without the account, so a video only a signed in adult may watch (18+)
 * isn't played (see MediaServiceManager#getFormatInfoObserve). The fetch itself isn't run: the observable is only made.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class RestrictedVideosTest {
    private lateinit var generalData: GeneralData

    @Before
    fun setUp() {
        val context: Context = RuntimeEnvironment.getApplication()
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(context)
        generalData = GeneralDataEntryPoint.from(context)
    }

    @After
    fun tearDown() {
        generalData.isChildModeEnabled = false
        VideoInfoService.instance().setRestrictedVideosAllowed(true)
        Utils.mainHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun childModeFetchesWithoutTheAccount() {
        generalData.isChildModeEnabled = true

        MediaServiceManager.getFormatInfoObserve("video")

        assertFalse(VideoInfoService.instance().isRestrictedVideosAllowed())
    }

    /**
     * Child mode turned off: the next video is fetched with the account again
     */
    @Test
    fun withoutChildModeFetchesWithTheAccount() {
        generalData.isChildModeEnabled = true
        MediaServiceManager.getFormatInfoObserve("video")

        generalData.isChildModeEnabled = false
        MediaServiceManager.getFormatInfoObserve("video")

        assertTrue(VideoInfoService.instance().isRestrictedVideosAllowed())
    }
}
