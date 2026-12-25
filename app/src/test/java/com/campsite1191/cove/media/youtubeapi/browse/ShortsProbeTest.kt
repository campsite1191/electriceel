package com.campsite1191.cove.media.youtubeapi.browse

import androidx.test.platform.app.InstrumentationRegistry
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.googlecommon.common.converters.json.APP_JSON
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.youtubeapi.browse.gen.Shelf
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup.FeedPart
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup.MediaGroupOptions
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup.ShelfSectionMediaGroup
import com.campsite1191.cove.util.TestHelpers
import com.campsite1191.cove.util.prefs.GlobalPreferences
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Watch later's grids tell a short its tile doesn't mark by asking YouTube (see ShortsProbe): a short of 0:25 showed among its videos,
 * and its grid of shorts lacked it (2026-12-13, onn).
 */
@RunWith(RobolectricTestRunner::class)
class ShortsProbeTest {
    private val asked = mutableListOf<List<String>>()
    private val originalProber = ShortsProbe.prober

    @Before
    fun setUp() {
        GlobalPreferencesEntryPoint.from(InstrumentationRegistry.getInstrumentation().context)
        ShortsProbe.clear()
    }

    @After
    fun tearDown() {
        ShortsProbe.prober = originalProber
        ShortsProbe.clear()
    }

    @Test
    fun unmarkedShortGoesToTheShorts() {
        answer(VIDEO_ID to true)

        val shorts = watchLater(FeedPart.SHORTS, SHORT_LENGTH)

        assertEquals(listOf(VIDEO_ID, LANDSCAPE_SHORT_ID, PORTRAIT_SHORT_ID), shorts.mediaItems!!.map { it?.videoId })
        // Shown as a short, as the marked ones are
        assertEquals(listOf(true, true, true), shorts.mediaItems!!.map { it?.isShorts })
        assertEquals(emptyList<String>(), watchLater(FeedPart.VIDEOS, SHORT_LENGTH).mediaItems!!.map { it?.videoId })
    }

    @Test
    fun videoStaysWithTheVideos() {
        answer(VIDEO_ID to false)

        assertEquals(listOf(VIDEO_ID), watchLater(FeedPart.VIDEOS, SHORT_LENGTH).mediaItems!!.map { it?.videoId })
        assertEquals(listOf(LANDSCAPE_SHORT_ID, PORTRAIT_SHORT_ID), watchLater(FeedPart.SHORTS, SHORT_LENGTH).mediaItems!!.map { it?.videoId })
    }

    /**
     * Only the video a short could be is asked about: not the shorts its tiles mark, and not a video longer than a short can be
     */
    @Test
    fun onlyUnmarkedVideosOfAShortsLengthAreAsked() {
        answer(VIDEO_ID to true)

        watchLater(FeedPart.VIDEOS, LONG_LENGTH)
        assertEquals(emptyList<List<String>>(), asked)

        watchLater(FeedPart.VIDEOS, SHORT_LENGTH)
        assertEquals(listOf(listOf(VIDEO_ID)), asked)
    }

    @Test
    fun answerIsKept() {
        answer(VIDEO_ID to true)

        watchLater(FeedPart.VIDEOS, SHORT_LENGTH)
        val shorts = watchLater(FeedPart.SHORTS, SHORT_LENGTH)

        assertEquals(1, asked.size)
        assertEquals(VIDEO_ID, shorts.mediaItems!!.first()?.videoId)
    }

    /**
     * No answer (e.g. a failure): the video stays as its tile has it, and it's asked about again the next time
     */
    @Test
    fun noAnswerLeavesItAsItsTileHasIt() {
        answer()

        assertEquals(listOf(VIDEO_ID), watchLater(FeedPart.VIDEOS, SHORT_LENGTH).mediaItems!!.map { it?.videoId })
        watchLater(FeedPart.VIDEOS, SHORT_LENGTH)
        assertEquals(2, asked.size)
    }

    /**
     * A feed that isn't split by kind isn't asked about: it shows both
     */
    @Test
    fun wholeFeedIsNotAsked() {
        answer(VIDEO_ID to true)

        watchLater(FeedPart.ALL, SHORT_LENGTH)

        assertEquals(emptyList<List<String>>(), asked)
    }

    @Test
    fun shortsPageIsAShort() {
        assertTrue(ShortsProbe.readAnswer(response(200))!!)
    }

    @Test
    fun videoSentToItsWatchPageIsNoShort() {
        assertFalse(ShortsProbe.readAnswer(response(303, "https://www.youtube.com/watch?v=$VIDEO_ID"))!!)
        assertFalse(ShortsProbe.readAnswer(response(303, "/watch?v=$VIDEO_ID"))!!)
    }

    /**
     * Sent elsewhere (e.g. a consent page, the mobile site) or an error: it doesn't say
     */
    @Test
    fun otherAnswerDoesntSay() {
        assertNull(ShortsProbe.readAnswer(response(302, "https://consent.youtube.com/m?continue=https%3A%2F%2Fwww.youtube.com%2Fwatch")))
        assertNull(ShortsProbe.readAnswer(response(302, "https://m.youtube.com/shorts/$VIDEO_ID")))
        assertNull(ShortsProbe.readAnswer(response(404)))
        assertNull(ShortsProbe.readAnswer(response(429)))
    }

    private fun answer(vararg answers: Pair<String, Boolean>) {
        ShortsProbe.prober = { ids ->
            asked.add(ids)
            answers.toMap().filterKeys { it in ids }
        }
    }

    private fun response(code: Int, location: String? = null): Response = Response.Builder()
        .request(Request.Builder().url("https://www.youtube.com/shorts/$VIDEO_ID").head().build())
        .protocol(Protocol.HTTP_2)
        .code(code)
        .message("")
        .apply { if (location != null) header("Location", location) }
        .build()

    /**
     * A page of Watch later, as BrowseService makes it: a video of the length given, a short as a landscape lockup and one as a
     * portrait lockup, both marked as shorts
     */
    private fun watchLater(part: FeedPart, videoLength: String): ShelfSectionMediaGroup {
        val lockups = APP_JSON.parseToJsonElement(TestHelpers.readResource(LOCKUPS).replace(LONG_LENGTH, videoLength)).jsonArray
        val items = JsonArray(listOf(lockups[VIDEO], lockups[LANDSCAPE_SHORT], lockups[PORTRAIT_SHORT]))
        val shelf = JsonObject(
            mapOf(
                "shelfRenderer" to JsonObject(
                    mapOf(
                        "content" to JsonObject(
                            mapOf(
                                "horizontalListRenderer" to JsonObject(mapOf("items" to items))
                            )
                        )
                    )
                )
            )
        )

        return ShelfSectionMediaGroup(APP_JSON.decodeFromJsonElement<Shelf>(shelf), MediaGroupOptions.create(MediaGroup.TYPE_WATCH_LATER, part))
            .apply { probeShorts() }
    }

    private companion object {
        const val LOCKUPS = "browse/tv/2026.11.05_shorts_lockups.json"
        const val LANDSCAPE_SHORT = 0
        const val PORTRAIT_SHORT = 1
        const val VIDEO = 2
        const val LANDSCAPE_SHORT_ID = "wE3LAFh5KVE"
        const val PORTRAIT_SHORT_ID = "L0wa-yh2iSk"
        const val VIDEO_ID = "rAaeBgOmDY8"

        // The video's length in the file, and the one of the short that showed among the videos
        const val LONG_LENGTH = "32:12"
        const val SHORT_LENGTH = "0:25"
    }
}
