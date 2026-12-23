package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AppPrefsEntryPoint

import com.campsite1191.cove.di.PlayerDataEntryPoint

import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.playback.exoplayer.selector.TrackSelectorUtil
import com.campsite1191.cove.util.Utils

import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

import org.junit.Assert.assertEquals

/**
 * The lowest quality the app lowers a video to by itself (see PlayerData#getMinVideoHeight)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class PlayerDataMinVideoHeightTest {
    @After
    fun tearDown() {
        getData().setMinVideoHeight(PlayerData.MIN_VIDEO_HEIGHT_DEFAULT)
        Utils.sHandler.removeCallbacksAndMessages(null)
    }

    /**
     * Saved by a version before the setting: 720p
     */
    @Test
    fun minVideoHeight_defaultsTo720p() {
        val data = getData()
        val older = arrayOfNulls<String>(66)
        older[12] = "1"
        AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication()).setProfileData(PlayerData.VIDEO_PLAYER_DATA, Helpers.mergeData(*older))

        data.onProfileChanged()

        assertEquals(720, data.minVideoHeight)
    }

    @Test
    fun minVideoHeight_isSaved() {
        val data = getData()
        data.setMinVideoHeight(1080)

        ShadowLooper.shadowMainLooper().idle() // saved
        data.onProfileChanged() // restored

        assertEquals(1080, data.minVideoHeight)
    }

    /**
     * The quality as YouTube names it, whatever the video's shape
     */
    @Test
    fun qualityHeight_isYouTubesName() {
        assertEquals(720, TrackSelectorUtil.getQualityHeight(1280, 720))
        assertEquals(720, TrackSelectorUtil.getQualityHeight(720, 1280))
        assertEquals(720, TrackSelectorUtil.getQualityHeight(960, 720))
        assertEquals(720, TrackSelectorUtil.getQualityHeight(1280, 536))
        assertEquals(1080, TrackSelectorUtil.getQualityHeight(1920, 800))
        assertEquals(1080, TrackSelectorUtil.getQualityHeight(1440, 1080))
        assertEquals(360, TrackSelectorUtil.getQualityHeight(640, 360))
        assertEquals(480, TrackSelectorUtil.getQualityHeight(854, 480))
        assertEquals(1440, TrackSelectorUtil.getQualityHeight(2560, 1440))
        assertEquals(2160, TrackSelectorUtil.getQualityHeight(3840, 2160))
        assertEquals(-1, TrackSelectorUtil.getQualityHeight(-1, -1))
    }

    private fun getData(): PlayerData =
        PlayerDataEntryPoint.from(RuntimeEnvironment.getApplication())
}
