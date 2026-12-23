package com.campsite1191.cove.manager

import android.content.Context
import com.campsite1191.cove.config.prefs.MusicAutoplayData
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.MusicAutoplayDataEntryPoint
import com.campsite1191.cove.di.MusicAutoplayManagerEntryPoint
import com.campsite1191.cove.di.PlayerDataEntryPoint
import com.campsite1191.cove.di.VideoCategoryEntryPoint
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.models.manager.PlayerConstants
import com.campsite1191.cove.util.Utils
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class MusicAutoplayManagerTest {
    private var playbackMode = 0
    private var isEnabled = false
    private var musicPlaybackMode = 0

    @Before
    fun setUp() {
        val context = getContext()
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(context)
        // AppPrefs outlives the test, so do the saved values
        playbackMode = PlayerDataEntryPoint.from(context).playbackMode
        isEnabled = getData().isEnabled
        musicPlaybackMode = getData().musicPlaybackMode

        MediaServiceData.instance().dataApiKey = "key"
        PlayerDataEntryPoint.from(context).setPlaybackMode(PlayerConstants.PLAYBACK_MODE_PAUSE)
        getData().isEnabled = true
        getData().musicPlaybackMode = PlayerConstants.PLAYBACK_MODE_ALL

        val manager = VideoCategoryEntryPoint.from(context)
        manager.setCategoryForTesting(MUSIC_ID, "Music")
        manager.setCategoryForTesting(MUSIC_MIX_ID, "People & Blogs", listOf("Electronic_music", "Music"))
        manager.setCategoryForTesting(VLOG_ID, "People & Blogs", listOf("Lifestyle_(sociology)"))
    }

    @After
    fun tearDown() {
        PlayerDataEntryPoint.from(getContext()).setPlaybackMode(playbackMode)
        getData().isEnabled = isEnabled
        getData().musicPlaybackMode = musicPlaybackMode
        MediaServiceData.instance().dataApiKey = null
        Utils.sHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun musicVideosHaveTheirOwnMode() {
        assertEquals(PlayerConstants.PLAYBACK_MODE_ALL, getMode(MUSIC_ID))
        assertEquals(PlayerConstants.PLAYBACK_MODE_ALL, getMode(MUSIC_MIX_ID))
        assertEquals(PlayerConstants.PLAYBACK_MODE_PAUSE, getMode(VLOG_ID))
        // Until its category is known
        assertEquals(PlayerConstants.PLAYBACK_MODE_PAUSE, getMode(UNKNOWN_ID))
        // E.g. the Playback mode card of the settings
        assertEquals(PlayerConstants.PLAYBACK_MODE_PAUSE, getManager().getPlaybackMode(null))
    }

    @Test
    fun oneModeForEveryVideoWhileOff() {
        getData().isEnabled = false

        assertFalse(getManager().isMusicVideo(createVideo(MUSIC_ID)))
        assertEquals(PlayerConstants.PLAYBACK_MODE_PAUSE, getMode(MUSIC_ID))

        setMode(MUSIC_ID, PlayerConstants.PLAYBACK_MODE_ONE)

        assertEquals(PlayerConstants.PLAYBACK_MODE_ONE, getMode(VLOG_ID))
        assertEquals(PlayerConstants.PLAYBACK_MODE_ALL, getData().musicPlaybackMode)
    }

    @Test
    fun oneModeForEveryVideoWithoutKey() {
        MediaServiceData.instance().dataApiKey = null

        assertEquals(PlayerConstants.PLAYBACK_MODE_PAUSE, getMode(MUSIC_ID))

        // The values are kept: entering a key brings them back
        MediaServiceData.instance().dataApiKey = "key"

        assertEquals(PlayerConstants.PLAYBACK_MODE_ALL, getMode(MUSIC_ID))
    }

    @Test
    fun buttonChangesTheModeOfItsVideoType() {
        setMode(MUSIC_ID, PlayerConstants.PLAYBACK_MODE_ONE)

        assertEquals(PlayerConstants.PLAYBACK_MODE_ONE, getMode(MUSIC_MIX_ID))
        assertEquals(PlayerConstants.PLAYBACK_MODE_PAUSE, getMode(VLOG_ID))

        setMode(VLOG_ID, PlayerConstants.PLAYBACK_MODE_CLOSE)

        assertEquals(PlayerConstants.PLAYBACK_MODE_ONE, getMode(MUSIC_ID))
        assertEquals(PlayerConstants.PLAYBACK_MODE_CLOSE, getMode(VLOG_ID))
        assertTrue(getManager().isMusicVideo(createVideo(MUSIC_ID)))
    }

    private companion object {
        private const val MUSIC_ID = "autoplayMusic"
        private const val MUSIC_MIX_ID = "autoplayMusicMix" // People & Blogs, YouTube's topics say music
        private const val VLOG_ID = "autoplayVlog"
        private const val UNKNOWN_ID = "autoplayUnknown"

        private fun getMode(videoId: String): Int {
            return getManager().getPlaybackMode(createVideo(videoId))
        }

        private fun setMode(videoId: String, mode: Int) {
            getManager().setPlaybackMode(createVideo(videoId), mode)
        }

        private fun getManager(): MusicAutoplayManager {
            return MusicAutoplayManagerEntryPoint.from(getContext())
        }

        private fun createVideo(videoId: String): Video {
            val video = Video()
            video.videoId = videoId
            return video
        }

        private fun getData(): MusicAutoplayData {
            return MusicAutoplayDataEntryPoint.from(getContext())
        }

        private fun getContext(): Context {
            return RuntimeEnvironment.getApplication()
        }
    }
}
