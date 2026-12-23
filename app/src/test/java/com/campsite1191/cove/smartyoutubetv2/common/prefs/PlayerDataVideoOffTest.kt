package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.PlayerDataEntryPoint
import com.campsite1191.cove.playback.exoplayer.selector.ExoFormatItem
import com.campsite1191.cove.playback.exoplayer.selector.FormatItem
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.helpers.Helpers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/**
 * Audio only (the video off) is saved on its own: the video format chosen in the settings stays
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class PlayerDataVideoOffTest {
    @Before
    fun setUp() {
        reset()
    }

    @After
    fun tearDown() {
        reset()
        Utils.sHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun videoOff_keepsTheSavedFormat() {
        val data = getData()
        data.setFormat(AV1_FHD)

        data.setVideoOff(true)

        assertTrue(data.getFormat(FormatItem.TYPE_VIDEO)!!.isDefault)
        assertEquals(AV1_FHD, data.getSavedVideoFormat())

        data.setVideoOff(false)

        assertEquals(AV1_FHD, data.getFormat(FormatItem.TYPE_VIDEO))
    }

    @Test
    fun videoOff_isSaved() {
        val data = getData()
        data.setFormat(AV1_FHD)
        data.setVideoOff(true)

        ShadowLooper.shadowMainLooper().idle() // saved
        data.onProfileChanged() // restored

        assertTrue(data.isVideoOff)
        // The format itself isn't restored (nothing persists across videos): no format at all
        assertTrue(data.getSavedVideoFormat()!!.isDefault)
    }

    /**
     * Disabled in the video formats of the player: audio only, the format chosen stays
     */
    @Test
    fun noVideoFormat_turnsTheVideoOff() {
        val data = getData()
        data.setFormat(AV1_FHD)
        data.setTempVideoFormat(FormatItem.VIDEO_SD_AVC_30)

        data.setFormat(FormatItem.NO_VIDEO)

        assertTrue(data.isVideoOff)
        assertEquals(AV1_FHD, data.getSavedVideoFormat())
        assertNull(data.tempVideoFormat)
    }

    @Test
    fun aFormatPicked_turnsTheVideoOn() {
        val data = getData()
        data.setVideoOff(true)

        data.setFormat(AV1_FHD)

        assertFalse(data.isVideoOff)
        assertEquals(AV1_FHD, data.getFormat(FormatItem.TYPE_VIDEO))
    }

    /**
     * An older version saved Disabled of the video formats as the video format
     */
    @Test
    fun legacyVideoOff_isMigrated() {
        val data = getData()
        val legacy = arrayOfNulls<String>(10)
        legacy[9] = FormatItem.NO_VIDEO.toString()
        AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication()).setProfileData(PlayerData.VIDEO_PLAYER_DATA, Helpers.mergeData(*legacy))

        data.onProfileChanged()

        assertTrue(data.isVideoOff)
        assertTrue(data.getFormat(FormatItem.TYPE_VIDEO)!!.isDefault)
        // The stored format is ignored (nothing persists across videos): the saved one is no format at all
        assertTrue(data.getSavedVideoFormat()!!.isDefault)
    }

    @Test
    fun legacyFormat_isIgnored() {
        val data = getData()
        val legacy = arrayOfNulls<String>(10)
        legacy[9] = AV1_FHD.toString()
        AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication()).setProfileData(PlayerData.VIDEO_PLAYER_DATA, Helpers.mergeData(*legacy))

        data.onProfileChanged()

        // Stored or not, the format itself is ignored on restore (see PlayerData#restoreState)
        assertFalse(data.isVideoOff)
        assertTrue(data.getFormat(FormatItem.TYPE_VIDEO)!!.isDefault)
    }

    private companion object {
        private val AV1_FHD: FormatItem = checkNotNull(ExoFormatItem.fromVideoSpec("1920,1080,60,av01", false))

        private fun reset() {
            val data = getData()
            data.setVideoOff(false)
            data.setFormat(FormatItem.VIDEO_HD_AVC_30)
            data.setTempVideoFormat(null)
        }

        private fun getData(): PlayerData {
            return PlayerDataEntryPoint.from(RuntimeEnvironment.getApplication())
        }
    }
}
