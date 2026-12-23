package com.campsite1191.cove.playback.models.controllers

import com.campsite1191.cove.coroutines.TestSubject
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaSubtitle
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.exoplayer.selector.ExoFormatItem
import com.campsite1191.cove.playback.exoplayer.selector.FormatItem
import com.campsite1191.cove.playback.models.ui.BusyState
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import java.lang.reflect.Proxy
import kotlinx.coroutines.flow.Flow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val VIDEO_ID = "UyZ2OXwtpI0"

/**
 * TV's answer had no captions for UyZ2OXwtpI0, whose English and Japanese styled captions the other clients listed (#174): VISIONOS
 * is asked for them, "Subtitles disabled" tentative till it has answered, and the video loaded again with the ones found
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class SubtitlesLookupControllerTest {
    @Test
    fun lookedUpOnlyWhenTheAnswerHadNoCaptionsAndTheVideoShowsThem() {
        assertTrue("TV, SABR, no captions", SubtitlesLookupController.isLookupNeeded(FakeFormatInfo().info, "TV"))

        val ownCaptions = FakeFormatInfo()
        ownCaptions.ownSubtitles = listOf(subtitle())
        assertFalse("Its own captions", SubtitlesLookupController.isLookupNeeded(ownCaptions.info, "TV"))

        val noTracks = FakeFormatInfo()
        noTracks.ownSubtitles = ArrayList()
        assertFalse("A captions block without tracks is the client's answer", SubtitlesLookupController.isLookupNeeded(noTracks.info, "TV"))

        val live = FakeFormatInfo()
        live.isLive = true
        assertFalse("A live stream", SubtitlesLookupController.isLookupNeeded(live.info, "TV"))

        val unplayable = FakeFormatInfo()
        unplayable.isUnplayable = true
        assertFalse("Nothing plays", SubtitlesLookupController.isLookupNeeded(unplayable.info, "TV"))

        val urlList = FakeFormatInfo()
        urlList.isSabr = false
        assertFalse("The URL list shows no subtitles", SubtitlesLookupController.isLookupNeeded(urlList.info, "TV"))

        val dash = FakeFormatInfo()
        dash.isSabr = false
        dash.isDash = true
        assertTrue("DASH", SubtitlesLookupController.isLookupNeeded(dash.info, "TV_SAMSUNG"))

        assertFalse(
            "VISIONOS's own answer is the one there would be",
            SubtitlesLookupController.isLookupNeeded(FakeFormatInfo().info, "VISIONOS")
        )
    }

    @Test
    fun foundOnesServeTheVideoTillTheirUrlsAreNearExpiry() {
        assertTrue(SubtitlesLookupController.isFresh(1_000, 1_000 + SubtitlesLookupController.FOUND_MAX_AGE_MS - 1))
        assertFalse(SubtitlesLookupController.isFresh(1_000, 1_000 + SubtitlesLookupController.FOUND_MAX_AGE_MS))
    }

    /**
     * VISIONOS has none either: "Subtitles disabled" is final, and the video's next load doesn't ask again
     */
    @Test
    fun noneFound_tentativeTillTheAnswer_notAskedAgain() {
        val controller = TestController()
        val video = video(VIDEO_ID)

        controller.onFormatInfo(video, FakeFormatInfo().info, "TV")

        assertTrue("Tentative while VISIONOS is asked", controller.getBusyState().isBusy())
        assertEquals(1, controller.lookups.size)

        controller.lookups[0].onNext(emptyList())

        assertFalse(controller.getBusyState().isBusy())
        assertEquals("Nothing to load again with", 0, controller.reloads)

        controller.onFormatInfo(video, FakeFormatInfo().info, "TV")

        assertEquals("Known: not asked again", 1, controller.lookups.size)
        assertFalse(controller.getBusyState().isBusy())
    }

    /**
     * Found: the video is loaded again with them, "Subtitles disabled" tentative till the player has them
     */
    @Test
    fun found_reloadedWithThem_tentativeTillThePlayerHasThem() {
        val controller = TestController()
        val video = video(VIDEO_ID)
        val found = listOf(subtitle(), subtitle())

        controller.onFormatInfo(video, FakeFormatInfo().info, "TV")
        controller.lookups[0].onNext(found)

        assertEquals("Not before the load running has its position", 0, controller.reloads)

        controller.onVideoLoaded(video)

        assertEquals(1, controller.reloads)
        assertTrue("Till the player has them", controller.getBusyState().isBusy())

        // The reload: TV's answer fetched again, with no captions again
        controller.onNewVideo(video)
        val reloaded = FakeFormatInfo()
        controller.onFormatInfo(video, reloaded.info, "TV")

        assertSame("The player opens them", found, reloaded.getSubtitles())
        assertEquals("Not asked again", 1, controller.lookups.size)
        assertTrue(controller.getBusyState().isBusy())

        controller.onVideoLoaded(video)

        assertFalse(controller.getBusyState().isBusy())
        assertEquals("A list shown is shown again with them", 1, controller.foundNotices)

        // Another load (e.g. the error fixer's): no notice, no spinner
        controller.onVideoLoaded(video)

        assertEquals(1, controller.foundNotices)
    }

    /**
     * The format info cached is fetched again by the reload: it has them from the load before, and takes them again
     */
    @Test
    fun found_theCachedFormatInfoKeepsThem() {
        val controller = TestController()
        val video = video(VIDEO_ID)
        val found = listOf(subtitle())
        val formatInfo = FakeFormatInfo()

        controller.onFormatInfo(video, formatInfo.info, "TV")
        controller.lookups[0].onNext(found)
        controller.onFormatInfo(video, formatInfo.info, "TV")

        assertSame(found, formatInfo.getSubtitles())

        // Loaded once more (e.g. the error fixer's reload): the same format info, with them
        controller.onFormatInfo(video, formatInfo.info, "TV")

        assertSame(found, formatInfo.getSubtitles())
        assertTrue("Till the player has them", controller.getBusyState().isBusy())
        assertEquals(1, controller.lookups.size)
    }

    /**
     * Another video started before VISIONOS answered: its answer is dropped, the new video's lists aren't tentative
     */
    @Test
    fun anotherVideo_answerDropped() {
        val controller = TestController()

        controller.onFormatInfo(video(VIDEO_ID), FakeFormatInfo().info, "TV")
        controller.onNewVideo(video("dQw4w9WgXcQ"))

        assertFalse(controller.getBusyState().isBusy())

        controller.lookups[0].onNext(listOf(subtitle()))

        assertEquals(0, controller.reloads)
        assertFalse(controller.getBusyState().isBusy())
    }

    /**
     * The request failed: "Subtitles disabled" isn't left tentative, and the video's next load asks again
     */
    @Test
    fun failed_askedAgainNextLoad() {
        val controller = TestController()
        val video = video(VIDEO_ID)

        controller.onFormatInfo(video, FakeFormatInfo().info, "TV")
        controller.lookups[0].onError(RuntimeException("timed out (www.youtube.com)"))

        assertFalse(controller.getBusyState().isBusy())

        controller.onFormatInfo(video, FakeFormatInfo().info, "TV")

        assertEquals(2, controller.lookups.size)
    }

    /**
     * Loaded again from a client whose answer has captions while VISIONOS is asked: its answer isn't waited for
     */
    @Test
    fun ownCaptionsMeanwhile_lookupDropped() {
        val controller = TestController()
        val video = video(VIDEO_ID)
        val withCaptions = FakeFormatInfo()
        withCaptions.ownSubtitles = listOf(subtitle())

        controller.onFormatInfo(video, FakeFormatInfo().info, "TV")
        controller.onFormatInfo(video, withCaptions.info, "VISIONOS")

        assertFalse(controller.getBusyState().isBusy())
        assertFalse("Disposed", controller.lookups[0].hasObservers())
    }

    /**
     * Only "Subtitles disabled" shows the spinner, in every list: its room is kept while nothing is looked for
     */
    @Test
    fun onlySubtitlesDisabledIsTentative() {
        val lookup = BusyState()
        val formats = listOf<FormatItem>(ExoFormatItem.fromSubtitleParams(null), ExoFormatItem.fromSubtitleParams("en"))
        val options = UiOptionItem.from(formats, { }, "Subtitles disabled")

        PlayerUIController.markTentative(options, lookup)

        assertSame(lookup, options!![0].getBusyState())
        assertNull(options[1].getBusyState())

        // A list without formats (no player tracks yet)
        PlayerUIController.markTentative(null, lookup)
    }

    private fun video(videoId: String): Video = Video().apply { this.videoId = videoId }

    private fun subtitle(): MediaSubtitle = Proxy.newProxyInstance(
        MediaSubtitle::class.java.classLoader,
        arrayOf(MediaSubtitle::class.java)
    ) { proxy, method, args ->
        when (method.name) {
            "equals" -> proxy === args?.get(0)
            "hashCode" -> System.identityHashCode(proxy)
            else -> null
        }
    } as MediaSubtitle

    /**
     * VISIONOS's answers as the test gives them, and the reloads and notices asked for
     */
    private class TestController : SubtitlesLookupController() {
        val lookups: MutableList<TestSubject<List<MediaSubtitle>>> = ArrayList()
        var reloads = 0
        var foundNotices = 0

        override fun getSubtitlesObserve(videoId: String?): Flow<List<MediaSubtitle>> {
            val lookup = TestSubject<List<MediaSubtitle>>()
            lookups.add(lookup)
            return lookup
        }

        override fun reloadVideo(): Boolean {
            reloads++
            return true
        }

        override fun notifySubtitlesFound() {
            foundNotices++
        }
    }

    /**
     * A SABR answer of a TV client with no captions, unless set otherwise. The format info's other methods give nothing.
     */
    private class FakeFormatInfo {
        var ownSubtitles: List<MediaSubtitle>? = null
        var setSubtitles: List<MediaSubtitle>? = null
        var isLive = false
        var isUnplayable = false
        var isSabr = true
        var isDash = false

        val info: MediaItemFormatInfo = Proxy.newProxyInstance(
            MediaItemFormatInfo::class.java.classLoader,
            arrayOf(MediaItemFormatInfo::class.java)
        ) { proxy, method, args ->
            when (method.name) {
                "getSubtitles" -> getSubtitles()

                "setSubtitles" -> {
                    @Suppress("UNCHECKED_CAST")
                    val set = args?.get(0) as List<MediaSubtitle>?
                    setSubtitles = set
                    null
                }

                "isLive" -> isLive

                "isUnplayable" -> isUnplayable

                "containsSabrFormats" -> isSabr

                "containsDashFormats" -> isDash

                "equals" -> proxy === args?.get(0)

                "hashCode" -> System.identityHashCode(proxy)

                else -> defaultValueOf(method.returnType)
            }
        } as MediaItemFormatInfo

        fun getSubtitles(): List<MediaSubtitle>? = setSubtitles ?: ownSubtitles
    }
}

/**
 * The value a proxy gives for a method the test doesn't care about.
 */
private fun defaultValueOf(type: Class<*>): Any? = when (type) {
    Boolean::class.javaPrimitiveType -> false
    Int::class.javaPrimitiveType -> 0
    Long::class.javaPrimitiveType -> 0L
    Float::class.javaPrimitiveType -> 0f
    Double::class.javaPrimitiveType -> 0.0
    else -> null
}
