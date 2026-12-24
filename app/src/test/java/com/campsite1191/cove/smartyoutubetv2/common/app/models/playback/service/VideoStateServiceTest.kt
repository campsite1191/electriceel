package com.campsite1191.cove.playback.models.service

import com.campsite1191.cove.config.prefs.AppPrefs
import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.VideoStateServiceEntryPoint
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.models.service.VideoStateService.State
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class VideoStateServiceTest {
    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        getPrefs().onAccountChanged(null) // the anonymous account
        clearSaved()
    }

    @After
    fun tearDown() {
        Utils.mainHandler.removeCallbacksAndMessages(null)
        clearSaved()
    }

    @Test
    fun statesSurviveRestart() {
        val service = getService()
        service.save(createState("a", 1_000))
        service.save(createState("b", 2_000))
        service.save(createState("c", 3_000))

        restart()

        val restored = getService().getStates()

        assertEquals(listOf("a", "b", "c"), getVideoIds(restored))
        assertEquals(2_000L, restored[1].positionMs)
        assertEquals("Title b", restored[1].video!!.title)
    }

    @Test
    fun brokenHistorySurvivesRestart() {
        val service = getService()
        service.setHistoryBroken(true)
        service.save(createState("a", 1_000))

        restart()

        assertTrue(getService().isHistoryBroken())
        assertEquals(listOf("a"), getVideoIds(getService().getStates()))
    }

    /**
     * Written off the main thread, right after the change: no delay to lose it in
     */
    @Test
    fun changeWrittenRightAway() {
        getService().save(createState("instant", 1_000))

        assertFalse(isSaved("instant"))

        ShadowLooper.shadowMainLooper().idle()
        val deadlineMs = System.currentTimeMillis() + 5_000

        while (!isSaved("instant") && System.currentTimeMillis() < deadlineMs) {
            Thread.sleep(10)
        }

        assertTrue(isSaved("instant"))
    }

    @Test
    fun restoreKeepsLaterCopyOfEqualStates() {
        setSaved(listOf(createState("a", 1_000), createState("b", 2_000), createState("a", 5_000), createState("c", 3_000)))

        val restored = getService().getStates()

        assertEquals(listOf("b", "a", "c"), getVideoIds(restored))
        assertEquals(5_000L, restored[1].positionMs)
    }

    /**
     * Restored at once, not one by one, but the same states in the same order
     */
    @Test
    fun restoreKeepsWhatAddingOneByOneKeeps() {
        val maxSize = if (Utils.isEnoughRam()) 5_000 else 500
        val saved = ArrayList<State>()

        for (i in 0 until maxSize + 50) {
            saved.add(createState("video$i", i.toLong()))

            if (i > 0 && i % 100 == 0) {
                saved.add(createState("video" + (i - 50), i.toLong())) // watched again
            }
        }

        val oneByOne: MutableList<State> = Helpers.createSafeLRUList(maxSize)

        for (state in saved) {
            oneByOne.add(state)
        }

        setSaved(saved)

        val restored = getService().getStates()

        assertEquals(maxSize + 1, restored.size)
        assertEquals(getVideoIds(oneByOne), getVideoIds(restored))
        assertEquals(getPositions(oneByOne), getPositions(restored))
    }

    /**
     * Read from the bytes, but as the text was read: Helpers.splitData, Helpers.split and State.from
     */
    @Test
    fun restoreReadsTheBytesAsTheText() {
        val a = createState("a", 1_000).toString()
        val b = createState("b", 2_000).toString()
        val c = createState("c", 3_000).toString()
        val unicode = createState("ünï • 日本 😀", 4_000).toString()
        val cases = arrayOf(
            a + DELIM + b + DELIM + c,
            DELIM + a + DELIM + b,
            a + DELIM + DELIM + b,
            a + DELIM + b + DELIM + DELIM,
            a + DELIM + " " + DELIM + b,
            unicode + DELIM + a,
            a + DELIM + b + "%OB%true",
            a + DELIM + b + "%OB%false",
            a + "%OB%",
            a + "%OB%true%OB%false",
            a + "%OB%%OB%true",
            "%OB%true",
            "null%OB%true",
            "   ",
            "old_video_id&sf;1000",
            "x&sf;5&sf;&sf;",
            " &sf;7",
            "&sf;&sf;"
        )

        for (data in cases) {
            val split = Helpers.splitData(data)
            val states = Helpers.parseStr(split, 0)
            val expected = ArrayList<String>()

            if (states != null) {
                for (spec in Helpers.split(states, DELIM)!!) {
                    val state = State.from(spec)

                    if (state != null) {
                        expected.add(state.toString())
                    }
                }
            }

            getPrefs().setData(getPrefs().stateUpdaterKey, data)
            getPrefs().onAccountChanged(null) // reads the saved bytes again
            val restored = ArrayList<String>()

            for (state in getService().getStates()) {
                restored.add(state.toString())
            }

            assertEquals(data, expected, restored)
            assertEquals(data, Helpers.parseBoolean(split, 1), getService().isHistoryBroken())
        }
    }

    companion object {
        private const val DELIM = "&si;" // VideoStateService.DELIM
        private const val DURATION_MS = 60_000L

        private fun createState(videoId: String, positionMs: Long): State {
            val video = Video()
            video.videoId = videoId
            video.title = "Title $videoId"

            return State(video, positionMs, DURATION_MS)
        }

        private fun restart() {
            getService().persistNow()
            ShadowLooper.shadowMainLooper().idle()
            getPrefs().onAccountChanged(null) // reads the saved states again: what the next start does
        }

        private fun setSaved(states: List<State>) {
            getPrefs().setData(getPrefs().stateUpdaterKey, Helpers.merge(DELIM, *states.toTypedArray()))
            getPrefs().onAccountChanged(null) // reads the saved states again
        }

        private fun isSaved(videoId: String): Boolean {
            val data = getPrefs().getStateUpdaterData()
            return data != null && data.contains(videoId)
        }

        private fun getVideoIds(states: List<State>): List<String?> {
            val result = ArrayList<String?>()

            for (state in states) {
                result.add(state.video!!.videoId)
            }

            return result
        }

        private fun getPositions(states: List<State>): List<Long> {
            val result = ArrayList<Long>()

            for (state in states) {
                result.add(state.positionMs)
            }

            return result
        }

        /**
         * AppPrefs outlives the test, so do the saved states
         */
        private fun clearSaved() {
            // The write under way finishes first, so it can't land after the clear
            getService().persistNow()
            ShadowLooper.shadowMainLooper().idle()
            getPrefs().setData(getPrefs().stateUpdaterKey, "")
            getPrefs().onAccountChanged(null) // reads the cleared value again
        }

        private fun getPrefs(): AppPrefs = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

        private fun getService(): VideoStateService = VideoStateServiceEntryPoint.from(RuntimeEnvironment.getApplication())
    }
}
