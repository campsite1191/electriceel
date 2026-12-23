package com.campsite1191.cove.config.prefs

import android.content.Context
import android.content.SharedPreferences

import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.PlayerTweaksDataEntryPoint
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

/**
 * A format stored by an older version is ignored on restore: nothing persists across videos, the policy ranking
 * applies instead (see VideoTrack#compareByPolicy). The subtitles the error fixer turned off for a video stay off for
 * it (see PlayerData#setSubtitlesOffFor).
 *
 * Each test has a PlayerData and settings of its own, on its own application, and the shared ones are put back after it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class PlayerDataDefaultFormatTest {
    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(getContext())
        // Made with the shared settings, as it would be without this test
        PlayerTweaksDataEntryPoint.from(getContext())
        sData = PlayerData(getContext(), AppPrefsEntryPoint.from(getContext()))
    }

    @After
    fun tearDown() {
        val data = sData
        sData = null

        if (data != null) {
            AppPrefsEntryPoint.from(getContext()).removeListener(data)
        }

        Utils.sHandler.removeCallbacksAndMessages(null)
    }

    /**
     * Nothing persists across videos: a stored video format (a preset or a track picked in the player) is ignored on
     * restore, the policy ranking applies instead (see VideoTrack#compareByPolicy)
     */
    @Test
    fun storedVideoFormatIsIgnored() {
        saveVideoFormat(FormatItem.VIDEO_4K_VP9_60)

        getData().onProfileChanged()

        assertTrue(getData().getFormat(FormatItem.TYPE_VIDEO)!!.isDefault)
        assertFalse(getData().isVideoOff)
    }

    @Test
    fun storedPickedTrackIsIgnoredToo() {
        saveVideoFormat(VP9_2160P60)

        getData().onProfileChanged()

        assertTrue(getData().getFormat(FormatItem.TYPE_VIDEO)!!.isDefault)
        assertFalse(getData().isVideoOff)
    }

    @Test
    fun storedAudioFormatIsIgnored() {
        saveAudioFormat(FormatItem.AUDIO_51_EC3)

        getData().onProfileChanged()

        assertTrue(getData().getFormat(FormatItem.TYPE_AUDIO)!!.isDefault)
        assertFalse(getData().isSoundOff)
    }

    /**
     * 5BNBH1NN after EQ82C19S: a new process played eXUgFSMAd5U with the subtitles the error fixer had turned off for it (their
     * server's 429), and 108 more requests failed. The off of a video is saved, for SUBTITLES_OFF_KEEP_MS: a new process has it.
     */
    @Test
    fun subtitlesOffForAVideoOutliveTheProcess() {
        val beforeMs = System.currentTimeMillis()
        getData().setSubtitlesOffFor("eXUgFSMAd5U")
        val afterMs = System.currentTimeMillis()

        newProcess()

        assertTrue(getData().isSubtitlesOffFor("eXUgFSMAd5U"))
        assertFalse(getData().isSubtitlesOffFor("other"))
        val untilMs = getSubtitlesOffPrefs().getLong("eXUgFSMAd5U", 0)
        assertTrue(
            untilMs.toString(), untilMs >= beforeMs + PlayerData.SUBTITLES_OFF_KEEP_MS &&
                untilMs <= afterMs + PlayerData.SUBTITLES_OFF_KEEP_MS
        )
    }

    /**
     * Each video its own: another video's off, or a restore that asked for none (a card's preview among them), doesn't turn it back on
     */
    @Test
    fun subtitlesOffIsEachVideosOwn() {
        getData().setSubtitlesOffFor("first")
        getData().setSubtitlesOffFor(null)
        getData().setSubtitlesOffFor("second")

        assertTrue(getData().isSubtitlesOffFor("first"))
        assertTrue(getData().isSubtitlesOffFor("second"))
        assertFalse(getData().isSubtitlesOffFor("third"))
        assertFalse(getData().isSubtitlesOffFor(null))
    }

    /**
     * The user picked the video's subtitles in the player (on or off): the error fixer's off for it is over, in the next process too.
     * The other videos' stay.
     */
    @Test
    fun theUsersPickEndsTheVideosSubtitlesOff() {
        getData().setSubtitlesOffFor("first")
        getData().setSubtitlesOffFor("second")

        getData().clearSubtitlesOffFor("first")

        assertFalse(getData().isSubtitlesOffFor("first"))
        assertTrue(getData().isSubtitlesOffFor("second"))

        newProcess()

        assertFalse(getData().isSubtitlesOffFor("first"))
        assertTrue(getData().isSubtitlesOffFor("second"))
    }

    /**
     * Saved by a process before: one still on is kept; one past its time is on again, dropped from the file when it's read
     */
    @Test
    fun subtitlesOffSavedBeforeIsReadWithItsTime() {
        val nowMs = System.currentTimeMillis()
        getSubtitlesOffPrefs().edit()
            .putLong("ended", nowMs - 60_000)
            .putLong("going", nowMs + 3_600_000)
            .commit()

        assertTrue(getData().isSubtitlesOffFor("going"))
        assertFalse(getSubtitlesOffPrefs().contains("ended"))
        assertFalse(getData().isSubtitlesOffFor("ended"))
    }

    /**
     * Its time over while the process runs: on again, and dropped from the file
     */
    @Test
    fun subtitlesOffEndsWithItsTime() {
        getData().setSubtitlesOffFor("eXUgFSMAd5U")
        // Its time is up: no clock to move, the time it ends is set back
        subtitlesOffUntil()["eXUgFSMAd5U"] = System.currentTimeMillis() - 1

        assertFalse(getData().isSubtitlesOffFor("eXUgFSMAd5U"))
        assertFalse(getSubtitlesOffPrefs().contains("eXUgFSMAd5U"))
    }

    /**
     * MAX_SUBTITLES_OFF_VIDEOS kept: the one that ends first goes
     */
    @Test
    fun theSubtitlesOffThatEndsFirstGoesPastTheMost() {
        getSubtitlesOffPrefs().edit().putLong("ends first", System.currentTimeMillis() + 3_600_000).commit()

        for (i in 0 until PlayerData.MAX_SUBTITLES_OFF_VIDEOS) {
            getData().setSubtitlesOffFor("video$i")
        }

        assertFalse(getData().isSubtitlesOffFor("ends first"))
        assertFalse(getSubtitlesOffPrefs().contains("ends first"))

        for (i in 0 until PlayerData.MAX_SUBTITLES_OFF_VIDEOS) {
            assertTrue("video$i", getData().isSubtitlesOffFor("video$i"))
        }
    }

    private companion object {
        /**
         * A track picked in the player: VP9's ("vp9"), with its itag
         */
        private val VP9_2160P60: FormatItem = videoTrack("315", 3840, 2160)

        /**
         * See PlayerData#SUBTITLES_OFF_PREFS
         */
        private const val SUBTITLES_OFF_PREFS = "subtitles_off_videos"

        /**
         * The one of this test, on the app graph's preferences
         */
        private var sData: PlayerData? = null

        private fun videoTrack(itag: String, width: Int, height: Int): FormatItem =
            ExoFormatItem.from(
                FormatItem.TYPE_VIDEO, TrackSelectorManager.RENDERER_INDEX_VIDEO, itag, "vp9", width, height, 60f, null,
                false, -1, false, false
            )!!

        /**
         * The video format, saved with the other values as an older version did
         */
        private fun saveVideoFormat(format: FormatItem) {
            val data = arrayOfNulls<String>(10)
            data[9] = format.toString()
            AppPrefsEntryPoint.from(getContext()).setProfileData(PlayerData.VIDEO_PLAYER_DATA, Helpers.mergeData(*data))
        }

        private fun saveAudioFormat(format: FormatItem) {
            val data = arrayOfNulls<String>(11)
            data[10] = format.toString()
            AppPrefsEntryPoint.from(getContext()).setProfileData(PlayerData.VIDEO_PLAYER_DATA, Helpers.mergeData(*data))
        }

        /**
         * A new process: the PlayerData before is gone, what it saved stays
         */
        private fun newProcess() {
            val old = sData

            if (old != null) {
                AppPrefsEntryPoint.from(getContext()).removeListener(old)
            }

            sData = PlayerData(getContext(), AppPrefsEntryPoint.from(getContext()))
        }

        @Suppress("UNCHECKED_CAST")
        private fun subtitlesOffUntil(): MutableMap<String, Long> {
            val field = PlayerData::class.java.getDeclaredField("mSubtitlesOffUntil")
            field.isAccessible = true

            return field.get(getData()) as MutableMap<String, Long>
        }

        private fun getSubtitlesOffPrefs(): SharedPreferences =
            getContext().getSharedPreferences(SUBTITLES_OFF_PREFS, Context.MODE_PRIVATE)

        private fun getData(): PlayerData = sData!!

        private fun getContext(): Context = RuntimeEnvironment.getApplication()
    }
}
