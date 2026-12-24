package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.PlayerDataEntryPoint
import com.campsite1191.cove.playback.exoplayer.selector.ExoFormatItem
import com.campsite1191.cove.playback.exoplayer.selector.FormatItem
import com.campsite1191.cove.playback.exoplayer.selector.TrackSelectorManager
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.helpers.Helpers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/**
 * Sound off is saved on its own: the audio format chosen in the settings stays
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class PlayerDataSoundOffTest {
    @Before
    fun setUp() {
        reset()
    }

    @After
    fun tearDown() {
        reset()
        Utils.mainHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun soundOff_keepsTheSavedFormat() {
        val data = getData()
        data.setFormat(OPUS_DRC)

        data.setSoundOff(true)

        assertTrue(data.getFormat(FormatItem.TYPE_AUDIO)!!.isDefault)
        assertEquals(OPUS_DRC, data.getSavedAudioFormat())

        data.setSoundOff(false)

        assertEquals(OPUS_DRC, data.getFormat(FormatItem.TYPE_AUDIO))
    }

    @Test
    fun soundOff_isSaved() {
        val data = getData()
        data.setFormat(OPUS_DRC)
        data.setSoundOff(true)

        ShadowLooper.shadowMainLooper().idle() // saved
        data.onProfileChanged() // restored

        assertTrue(data.isSoundOff)
        // The format itself isn't restored (nothing persists across videos): no format at all
        assertTrue(data.getSavedAudioFormat()!!.isDefault)
    }

    /**
     * An older version saved sound off as the audio format
     */
    @Test
    fun legacySoundOff_isMigrated() {
        val data = getData()
        val legacy = arrayOfNulls<String>(11)
        legacy[10] = FormatItem.NO_AUDIO.toString()
        AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication()).setProfileData(PlayerData.VIDEO_PLAYER_DATA, Helpers.mergeData(*legacy))

        data.onProfileChanged()

        assertTrue(data.isSoundOff)
        assertTrue(data.getFormat(FormatItem.TYPE_AUDIO)!!.isDefault)
        // The stored format is ignored (nothing persists across videos): the saved one is no format at all
        assertTrue(data.getSavedAudioFormat()!!.isDefault)
    }

    @Test
    fun legacyFormat_isIgnored() {
        val data = getData()
        val legacy = arrayOfNulls<String>(11)
        legacy[10] = OPUS_DRC.toString()
        AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication()).setProfileData(PlayerData.VIDEO_PLAYER_DATA, Helpers.mergeData(*legacy))

        data.onProfileChanged()

        // Stored or not, the format itself is ignored on restore (see PlayerData#restoreState)
        assertFalse(data.isSoundOff)
        assertTrue(data.getFormat(FormatItem.TYPE_AUDIO)!!.isDefault)
    }

    private fun reset() {
        val data = getData()
        data.setSoundOff(false)
        data.setFormat(FormatItem.AUDIO_51_EC3)
        data.setTempAudioFormat(null)
    }

    private fun getData(): PlayerData = PlayerDataEntryPoint.from(RuntimeEnvironment.getApplication())

    private companion object {
        val OPUS_DRC: FormatItem = ExoFormatItem.from(
            FormatItem.TYPE_AUDIO, TrackSelectorManager.RENDERER_INDEX_AUDIO,
            "251", "opus", -1, -1, -1f, null, false, 160_000, true, false
        )!!
    }
}
