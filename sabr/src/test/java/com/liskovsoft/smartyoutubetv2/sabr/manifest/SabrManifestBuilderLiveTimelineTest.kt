package com.liskovsoft.smartyoutubetv2.sabr.manifest

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.liskovsoft.mediaserviceinterfaces.data.MediaFormat
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.liskovsoft.smartyoutubetv2.sabr.manifest.SegmentBase.MultiSegmentBase
import com.liskovsoft.smartyoutubetv2.sabr.manifest.SegmentBase.SegmentTimelineElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import org.robolectric.annotation.Config
import java.util.ArrayList
import java.util.RandomAccess

/**
 * A live stream's segments over its 48 h window: one element built per segment was ~86k per format at 2 s segments, built in the open
 * stage on the main thread ("media source" 76-461 ms on live joins: 4A6ZHHRE iWrLeJy02tk, X1VT1GQG/MN33MSW2). Made when asked for now,
 * they're the same elements, in the same order, as the list built before (see SabrManifestBuilder#parseSegmentTimeline).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [31])
class SabrManifestBuilderLiveTimelineTest {
    @Test
    fun aLiveTimelineIsMadeWhenAskedWithTheSameElements() {
        val timeline = timeline(SabrManifestBuilder().build(liveFormatInfo("0")))
        val built = builtTimeline(START_SEGMENT_TIME_US, SEGMENT_DURATION_US.toLong(), segmentCount())

        // Not one element per segment held in a list: made when asked for, by index
        assertFalse(timeline is ArrayList<*>)
        assertTrue(timeline is RandomAccess)

        assertEquals(built.size, timeline.size)
        assertEquals(1 + segmentCount(), timeline.size)

        for (i in built.indices) {
            assertEquals("start time of " + i, built[i].startTime, timeline[i].startTime)
            assertEquals("duration of " + i, built[i].duration, timeline[i].duration)
        }

        val last = timeline.size - 1
        assertEquals(START_SEGMENT_TIME_US, timeline[0].startTime)
        assertEquals(SEGMENT_DURATION_US.toLong(), timeline[0].duration)
        assertEquals(START_SEGMENT_TIME_US + last.toLong() * SEGMENT_DURATION_US, timeline[last].startTime)
        assertEquals(SEGMENT_DURATION_US.toLong(), timeline[last].duration)
        assertOutOfBounds(timeline, timeline.size)
        assertOutOfBounds(timeline, -1)
    }

    /**
     * A live answer without a length (none given): as a live stream's 0, not a NumberFormatException that failed the open
     */
    @Test
    fun aLiveStreamWithoutALengthSpansTheWindow() {
        val manifest = SabrManifestBuilder().build(liveFormatInfo(null))

        assertEquals(LIVE_WINDOW_MS, manifest.durationMs)
        assertEquals(1 + segmentCount(), timeline(manifest).size)
    }

    @Test
    fun aLiveStreamWithALengthThatIsntANumberSpansTheWindow() {
        val manifest = SabrManifestBuilder().build(liveFormatInfo(""))

        assertEquals(LIVE_WINDOW_MS, manifest.durationMs)
        assertEquals(1 + segmentCount(), timeline(manifest).size)
    }

    /**
     * Of the 48 h window, as SabrManifestBuilder#parseSegmentTemplate counts them
     */
    private fun segmentCount(): Int {
        return Math.ceil(LIVE_WINDOW_MS / 1_000 * 1_000_000.0 / SEGMENT_DURATION_US).toInt()
    }

    /**
     * As the parser built them before: one after another, each starting at the last one's end (writeLiveMediaSegmentList)
     */
    private fun builtTimeline(elapsedTime: Long, duration: Long, segmentCount: Int): List<SegmentTimelineElement> {
        val timeline = ArrayList<SegmentTimelineElement>()
        val count = 1 + segmentCount
        var elapsed = elapsedTime

        for (i in 0 until count) {
            timeline.add(SegmentTimelineElement(elapsed, duration))
            elapsed += duration
        }

        return timeline
    }

    private fun assertOutOfBounds(timeline: List<SegmentTimelineElement>, index: Int) {
        try {
            timeline[index]
            fail("Element " + index + " of " + timeline.size)
        } catch (expected: IndexOutOfBoundsException) {
            // as a list's
        }
    }

    /**
     * Of the live audio's representation: its segment template's
     */
    private fun timeline(manifest: SabrManifest): List<SegmentTimelineElement> {
        val representation = manifest.getPeriod(0).adaptationSets[0].representations[0]
        val segmentBase = Representation.MultiSegmentRepresentation::class.java.getDeclaredField("segmentBase")
        segmentBase.isAccessible = true

        return (segmentBase.get(representation) as MultiSegmentBase).segmentTimeline!!
    }

    /**
     * A live stream whose head the dash info told, its audio format as TV answers it (no URL, no index range): see
     * SabrManifestBuilderTest#aLiveStreamsTimelineStartsAtItsStartSegment
     */
    private fun liveFormatInfo(lengthSeconds: String?): MediaItemFormatInfo {
        val format = mock(MediaFormat::class.java)
        `when`(format.getITag()).thenReturn("140")
        `when`(format.getMimeType()).thenReturn("audio/mp4; codecs=\"mp4a.40.2\"")
        `when`(format.getTargetDurationSec()).thenReturn(5)
        `when`(format.getGlobalSegmentList()).thenReturn(null) // a mock's empty list is an OTF format's
        `when`(format.getSegmentUrlList()).thenReturn(null)

        val formatInfo = mock(MediaItemFormatInfo::class.java)
        val clientInfo = mock(MediaItemFormatInfo.ClientInfo::class.java)
        `when`(clientInfo.getClientName()).thenReturn("WEB")
        `when`(clientInfo.getClientVersion()).thenReturn("test")
        `when`(clientInfo.getOsName()).thenReturn("")
        `when`(clientInfo.getOsVersion()).thenReturn("")
        `when`(formatInfo.getClientInfo()).thenReturn(clientInfo)
        `when`(formatInfo.getLengthSeconds()).thenReturn(lengthSeconds)
        `when`(formatInfo.isLive()).thenReturn(true)
        `when`(formatInfo.getVideoId()).thenReturn("test")
        `when`(formatInfo.getServerAbrStreamingUrl()).thenReturn("https://media.example/videoplayback")
        `when`(formatInfo.getAdaptiveFormats()).thenReturn(listOf(format))
        `when`(formatInfo.getStartSegmentTimeUs()).thenReturn(START_SEGMENT_TIME_US)
        `when`(formatInfo.getStartSegmentNum()).thenReturn(391_522)
        `when`(formatInfo.getSegmentDurationUs()).thenReturn(SEGMENT_DURATION_US)

        return formatInfo
    }

    private companion object {
        private const val LIVE_WINDOW_MS = 48L * 60 * 60 * 1_000L

        /**
         * Of a 23-day stream (ROboUHfPUrU, 2026-11-15): its start segment's media time, and the average segment duration of its head
         */
        private const val START_SEGMENT_TIME_US = 1_957_547_035_080L
        private const val SEGMENT_DURATION_US = 4_999_839
    }
}
