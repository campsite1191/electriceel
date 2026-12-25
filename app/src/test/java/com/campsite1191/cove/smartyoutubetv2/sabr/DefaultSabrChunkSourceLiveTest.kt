package com.campsite1191.cove.media.sabr

import android.net.Uri
import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackGroup
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.LoadingInfo
import androidx.media3.exoplayer.source.SampleQueue
import androidx.media3.exoplayer.source.chunk.BaseMediaChunkOutput
import androidx.media3.exoplayer.source.chunk.ChunkHolder
import androidx.media3.exoplayer.source.chunk.ContainerMediaChunk
import androidx.media3.exoplayer.source.chunk.MediaChunk
import androidx.media3.exoplayer.trackselection.FixedTrackSelection
import androidx.media3.exoplayer.upstream.DefaultAllocator
import androidx.media3.exoplayer.upstream.LoaderErrorThrower
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.campsite1191.cove.media.sabr.manifest.AdaptationSet
import com.campsite1191.cove.media.sabr.manifest.Period
import com.campsite1191.cove.media.sabr.manifest.Representation
import com.campsite1191.cove.media.sabr.manifest.SabrManifest
import com.campsite1191.cove.media.sabr.manifest.SegmentBase
import com.campsite1191.cove.media.sabr.manifest.SegmentBase.SegmentTemplate
import com.campsite1191.cove.media.sabr.manifest.UrlTemplate
import com.campsite1191.cove.media.sabr.protos.videostreaming.BufferedRange
import com.campsite1191.cove.media.sabr.protos.videostreaming.StreamerContext.ClientInfo
import com.campsite1191.cove.media.sabr.protos.videostreaming.VideoPlaybackAbrRequest
import java.io.IOException
import java.io.InterruptedIOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * A live stream over SABR: its timeline starts at its start segment's media time (as the DASH live manifest's), and at its head the
 * next request waits instead of looping
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [31])
class DefaultSabrChunkSourceLiveTest {
    @Test
    fun aLiveSeekAsksTheServerForTheMediaTime() {
        val manifest = liveManifest(5, audio())
        val out = ChunkHolder()

        source(manifest, 0, FailingDataSource()).getNextChunk(
            LoadingInfo.Builder().setPlaybackPositionUs(LIVE_POSITION_US).build(),
            LIVE_POSITION_US,
            emptyList(),
            out
        )

        assertTrue(out.chunk is ContainerMediaChunk)
        val request = VideoPlaybackAbrRequest.ADAPTER.decode(out.chunk!!.dataSpec.httpBody!!)
        assertEquals((LIVE_POSITION_US + START_SEGMENT_TIME_US) / 1_000, request.client_abr_state?.player_time_ms)
        // On the timeline, not the media's: the player's buffered duration is computed from it. Just before the position: one at it is
        // taken by ChunkSampleStream for a reset to a chunk boundary, and the samples before the position aren't decode-only
        // (SGR8A33E #4: a live start's video from its keyframe rendered late, 275 frames dropped)
        assertEquals(LIVE_POSITION_US - 1, (out.chunk as MediaChunk).startTimeUs)
    }

    /**
     * No segment of the format received yet (a live init chunk stops at its first sample, see SabrExtractorInput, before the media segment
     * that tells it): the first media chunk is a segment long. 5 s for 1-2 s segments read 3 s buffered that weren't, and the player
     * started on them.
     */
    @Test
    fun aLiveStreamsFirstChunkIsASegmentLong() {
        val out = ChunkHolder()

        source(liveManifest(2, audio()), 0, FailingDataSource()).getNextChunk(
            LoadingInfo.Builder().setPlaybackPositionUs(LIVE_POSITION_US).build(),
            LIVE_POSITION_US,
            emptyList(),
            out
        )

        assertTrue(out.chunk is ContainerMediaChunk)
        assertEquals(2_000_000L, (out.chunk as MediaChunk).durationUs)
    }

    @Test
    fun aVideoSeekAsksTheServerForTheTimelinesTime() {
        val manifest = manifest(SabrManifest.NOT_LIVE, 0, audio())
        val out = ChunkHolder()

        source(manifest, 0, FailingDataSource()).getNextChunk(
            LoadingInfo.Builder().setPlaybackPositionUs(30_000_000).build(),
            30_000_000,
            emptyList(),
            out
        )

        assertEquals(30_000L, VideoPlaybackAbrRequest.ADAPTER.decode(out.chunk!!.dataSpec.httpBody!!).client_abr_state?.player_time_ms)
    }

    /**
     * Answered with no media (the segment after the head's doesn't exist yet), the request asked again at once got the same answer, tens
     * a second, until the app reloaded the stream (seen 2026-11-15). It waits a quarter of a segment.
     */
    @Test
    fun aLiveRequestAnsweredWithNoSegmentIsRetriedLater() {
        val upstream = FailingDataSource()
        val source = source(liveManifest(1, audio()), 0, upstream)
        val out = ChunkHolder()
        source.getNextChunk(
            LoadingInfo.Builder().setPlaybackPositionUs(LIVE_POSITION_US).build(),
            LIVE_POSITION_US,
            emptyList(),
            out
        )
        val seek = out.chunk as MediaChunk

        source.onChunkLoadCompleted(seek) // no segment came
        out.clear()
        source.getNextChunk(
            LoadingInfo.Builder().setPlaybackPositionUs(LIVE_POSITION_US).build(),
            LIVE_POSITION_US,
            listOf(seek),
            out
        )

        val waitedMs = msUntilOpened(out.chunk, upstream)
        assertTrue("waited $waitedMs ms", waitedMs >= 200)
    }

    /**
     * The wait is told, with its track: a start at the head that waited for the stream had no row for it (AFQQ49Z4 RJFwMQBXPUQ)
     */
    @Test
    fun aLiveRequestAnsweredWithNoSegmentTellsItsWait() {
        val told = longArrayOf(-1, -1)
        DefaultSabrChunkSource.updateLiveHeadWaitListener(object : DefaultSabrChunkSource.LiveHeadWaitListener {
            override fun onLiveHeadWait(trackType: Int, waitMs: Long) {
                told[0] = trackType.toLong()
                told[1] = waitMs
            }
        })

        try {
            val source = source(liveManifest(4, audio()), 0, FailingDataSource())
            val out = ChunkHolder()
            source.getNextChunk(
                LoadingInfo.Builder().setPlaybackPositionUs(LIVE_POSITION_US).build(),
                LIVE_POSITION_US,
                emptyList(),
                out
            )

            source.onChunkLoadCompleted(out.chunk!!) // no segment came

            assertEquals(C.TRACK_TYPE_AUDIO.toLong(), told[0])
            assertEquals(1_000L, told[1]) // a quarter of the 4 s segments
        } finally {
            DefaultSabrChunkSource.updateLiveHeadWaitListener(null)
        }
    }

    @Test
    fun aSeekAfterAnAnswerWithNoSegmentAsksAtOnce() {
        val upstream = FailingDataSource()
        val source = source(liveManifest(1, audio()), 0, upstream)
        val out = ChunkHolder()
        source.getNextChunk(
            LoadingInfo.Builder().setPlaybackPositionUs(LIVE_POSITION_US).build(),
            LIVE_POSITION_US,
            emptyList(),
            out
        )
        source.onChunkLoadCompleted(out.chunk!!)
        out.clear()

        source.getNextChunk(
            LoadingInfo.Builder().setPlaybackPositionUs(LIVE_POSITION_US - 10_000_000).build(),
            LIVE_POSITION_US - 10_000_000,
            emptyList(),
            out
        )

        val waitedMs = msUntilOpened(out.chunk, upstream)
        assertTrue("waited $waitedMs ms", waitedMs < 150)
    }

    @Test
    fun aVideoRequestAnsweredWithNoSegmentIsntDelayed() {
        val upstream = FailingDataSource()
        val source = source(manifest(SabrManifest.NOT_LIVE, 0, audio()), 0, upstream)
        val out = ChunkHolder()
        source.getNextChunk(LoadingInfo.Builder().setPlaybackPositionUs(0).build(), 0, emptyList(), out)
        val first = out.chunk as MediaChunk
        source.onChunkLoadCompleted(first)
        out.clear()

        source.getNextChunk(LoadingInfo.Builder().setPlaybackPositionUs(0).build(), 0, listOf(first), out)

        val waitedMs = msUntilOpened(out.chunk, upstream)
        assertTrue("waited $waitedMs ms", waitedMs < 150)
    }

    @Test
    fun theWaitEndsWhenTheLoadIsCanceled() {
        val dataSource = DelayedOpenDataSource(
            FailingDataSource(),
            SystemClock.elapsedRealtime() + 60_000
        )
        Thread.currentThread().interrupt() // as the loader does when it cancels

        try {
            dataSource.open(DataSpec(Uri.parse(SABR_URL)))
            fail()
        } catch (expected: InterruptedIOException) {
            assertTrue(Thread.interrupted())
        }
    }

    /**
     * The other track's format, marked buffered for good so that the server sends none of it: a live stream's server goes by the segment
     * numbers, so from the first one; a video's server sent media headers with no format metadata for [0, MAX], so it keeps [MAX, MAX]
     */
    @Test
    fun theOtherTracksFormatIsBufferedFromTheFirstSegmentOfALiveStream() {
        assertEquals(0, otherTracksRange(liveManifest(5, video(), audio())).start_segment_index)
        assertEquals(Integer.MAX_VALUE, otherTracksRange(manifest(SabrManifest.NOT_LIVE, 0, video(), audio())).start_segment_index)
    }

    private fun otherTracksRange(manifest: SabrManifest): BufferedRange {
        source(manifest, 0, FailingDataSource())
        source(manifest, 1, FailingDataSource())

        val request = manifest.createVideoPlaybackAbrRequest(C.TRACK_TYPE_VIDEO, false)

        assertEquals(1, request.buffered_ranges.size)
        assertEquals(140, request.buffered_ranges[0].format_id?.itag)
        return request.buffered_ranges[0]
    }

    /**
     * Loads the chunk until its data source opens (the upstream fails there)
     */
    private fun msUntilOpened(chunk: Any?, upstream: FailingDataSource): Long {
        assertTrue(chunk is ContainerMediaChunk)
        // Media3's chunk load asks for its output before opening anything: a dummy one is enough, the upstream fails at open
        val mediaChunk = chunk as ContainerMediaChunk
        val trackType = MimeTypes.getTrackType(mediaChunk.trackFormat.sampleMimeType)
        mediaChunk.init(
            BaseMediaChunkOutput(
                intArrayOf(trackType),
                arrayOf<SampleQueue>(SampleQueue.createWithoutDrm(DefaultAllocator(true, 1024)))
            )
        )
        val startNs = System.nanoTime()

        try {
            mediaChunk.load()
            fail()
        } catch (expected: IOException) {
            // the upstream's
        }

        return (upstream.openedNs - startNs) / 1_000_000
    }

    private fun audio(): Format = Format.Builder().setId("140").setLabel(null).setContainerMimeType(MimeTypes.AUDIO_MP4)
        .setSampleMimeType(MimeTypes.AUDIO_AAC).setCodecs(null).setAverageBitrate(144_000).setChannelCount(2)
        .setSampleRate(44_100).setSelectionFlags(0).setRoleFlags(0).setLanguage("en").build()

    private fun video(): Format = Format.Builder().setId("248").setLabel(null).setContainerMimeType(MimeTypes.VIDEO_WEBM)
        .setSampleMimeType(MimeTypes.VIDEO_VP9).setCodecs(null).setAverageBitrate(2_900_000).setWidth(1920)
        .setHeight(1080).setFrameRate(30f).setSelectionFlags(0).setRoleFlags(0).build()

    private fun liveManifest(targetDurationSec: Int, vararg formats: Format): SabrManifest = manifest(targetDurationSec, START_SEGMENT_TIME_US, *formats)

    private fun manifest(liveTargetDurationSec: Int, presentationTimeOffsetUs: Long, vararg formats: Format): SabrManifest {
        val isLive = liveTargetDurationSec != SabrManifest.NOT_LIVE
        val adaptationSets = Array(formats.size) { i ->
            val segmentBase = if (isLive) {
                SegmentTemplate(
                    null, 1_000_000L, presentationTimeOffsetUs, 0L, C.INDEX_UNSET.toLong(),
                    liveTargetDurationSec * 1_000_000L, null, null, UrlTemplate.compile("")
                )
            } else {
                SegmentBase.SingleSegmentBase()
            }
            val type = if (MimeTypes.isVideo(formats[i].sampleMimeType)) C.TRACK_TYPE_VIDEO else C.TRACK_TYPE_AUDIO
            AdaptationSet(
                i,
                type,
                listOf(Representation.newInstance(formats[i], SABR_URL, segmentBase))
            )
        }

        val period = Period("test", 0, listOf(*adaptationSets))
        return SabrManifest(
            C.TIME_UNSET, if (isLive) WINDOW_MS else 60_000L, 1_500L, false,
            C.TIME_UNSET, C.TIME_UNSET, C.TIME_UNSET, C.TIME_UNSET,
            listOf(period), SABR_URL, "", null, "test",
            ClientInfo(), null, liveTargetDurationSec
        )
    }

    private fun source(manifest: SabrManifest, adaptationSetIndex: Int, dataSource: DataSource): DefaultSabrChunkSource {
        val adaptationSet = manifest.getPeriod(0).adaptationSets[adaptationSetIndex]
        val format = adaptationSet.representations[0].format
        return DefaultSabrChunkSource(
            object : LoaderErrorThrower {
                override fun maybeThrowError() {}
                override fun maybeThrowError(errorCode: Int) {}
            },
            manifest,
            0,
            intArrayOf(adaptationSetIndex),
            FixedTrackSelection(TrackGroup(format), 0),
            adaptationSet.type,
            dataSource,
            1
        )
    }

    /**
     * Fails when opened, and tells when
     */
    private class FailingDataSource : DataSource {
        @Volatile var openedNs: Long = 0
            private set

        override fun addTransferListener(transferListener: TransferListener) {
        }

        override fun open(dataSpec: DataSpec): Long {
            openedNs = System.nanoTime()
            throw IOException("test")
        }

        override fun read(buffer: ByteArray, offset: Int, readLength: Int): Int = C.RESULT_END_OF_INPUT

        override fun getUri(): Uri? = null

        override fun close() {
        }
    }

    private companion object {
        private const val SABR_URL = "https://rr1---sn-primary.googlevideo.com/videoplayback?source=yt_live_broadcast"

        /**
         * The start segment's media time of a 23-day stream (ROboUHfPUrU, 2026-11-15): 24 h before its head
         */
        private const val START_SEGMENT_TIME_US = 1_957_547_035_080L
        private const val LIVE_POSITION_US = 86_400_000_000L
        private const val WINDOW_MS = 48 * 60 * 60 * 1_000L
    }
}
