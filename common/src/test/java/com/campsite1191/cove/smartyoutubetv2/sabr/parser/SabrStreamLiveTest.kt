package com.campsite1191.cove.smartyoutubetv2.sabr.parser

import androidx.media3.common.C
import androidx.media3.test.utils.FakeExtractorInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.misc.SabrExtractorInput
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.models.AudioSelector
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.ump.UMPPartId
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.misc.FormatId
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.FormatInitializationMetadata
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.LiveMetadata
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.MediaHeader
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.SabrSeek
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.StreamerContext.ClientInfo
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.TimeRange
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

/**
 * A live stream's response: its live metadata and seek parts, and media headers with a start but no duration (seen 2026-11-15)
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [31])
class SabrStreamLiveTest {
    /**
     * Its estimate, a tolerance short of the target (see SabrProcessor#processMediaHeader), is kept: the next request asks for the time
     * after the segment. Without it, it asked for the segment's start, and the server answered with the same segment's start again.
     */
    @Test
    fun aLiveSegmentWithoutDurationIsGivenTheTargets() {
        val sabrStream = newStream(2)
        sabrStream.setLive(true)

        assertArrayEquals(MEDIA_DATA, readAll(sabrStream, liveResponse(true)))

        assertEquals(1_900, sabrStream.getSegmentDurationMs(ITAG))
        assertEquals(START_MS + 1_900, sabrStream.getSegmentStartTimeMs(ITAG))
        assertEquals(SEQUENCE, sabrStream.getInitializedFormat(ITAG)!!.getSequenceNumber())
    }

    /**
     * Skipped as unknown before 2026-11-15: the segment had no duration (Cannot determine duration of segment), and the stream failed
     */
    @Test
    fun theLiveMetadataMakesTheStreamLive() {
        val sabrStream = newStream(5)

        assertArrayEquals(MEDIA_DATA, readAll(sabrStream, liveResponse(true)))

        assertTrue(sabrStream.isLive())
        assertEquals(4_900, sabrStream.getSegmentDurationMs(ITAG))
    }

    @Test
    fun aLiveStreamWithoutLiveMetadataYetIsLiveByItsFormatInfo() {
        val sabrStream = newStream(1)
        sabrStream.setLive(true)

        assertArrayEquals(MEDIA_DATA, readAll(sabrStream, liveResponse(false)))

        assertEquals(900, sabrStream.getSegmentDurationMs(ITAG))
    }

    private fun newStream(targetDurationSec: Int): SabrStream {
        val sabrStream = SabrStream(
            "https://rr1---sn-primary.googlevideo.com/videoplayback", "", ClientInfo.getDefaultInstance(),
            targetDurationSec, -1, -1, null, false, "test", C.TIME_UNSET
        )
        sabrStream.setFormatSelector(AudioSelector("audio", false, FormatId.newBuilder().setItag(ITAG).build()))
        return sabrStream
    }

    /**
     * As the server sends it for a live stream: the format's metadata, the live metadata, a seek to the head, then a segment whose
     * header has a start (in ms and in ticks) but no duration
     */
    private fun liveResponse(withLiveMetadata: Boolean): ByteArray {
        val formatId = FormatId.newBuilder().setItag(ITAG).build()
        val out = ByteArrayOutputStream()
        part(
            out, UMPPartId.FORMAT_INITIALIZATION_METADATA,
            FormatInitializationMetadata.newBuilder()
                .setFormatId(formatId)
                .setMimeType("audio/mp4; codecs=\"mp4a.40.2\"")
                .build().toByteArray()
        )

        if (withLiveMetadata) {
            part(
                out, UMPPartId.LIVE_METADATA, LiveMetadata.newBuilder()
                    .setHeadSequenceNumber(SEQUENCE + 2)
                    .setHeadSequenceTimeMs(START_MS + 10_000)
                    .setMaxSeekableTimeTicks(START_MS * 1_000)
                    .setMaxSeekableTimescale(1_000_000)
                    .build().toByteArray()
            )
            part(
                out, UMPPartId.SABR_SEEK, SabrSeek.newBuilder()
                    .setSeekMediaTime(START_MS * 44_100 / 1_000)
                    .setSeekMediaTimescale(44_100)
                    .build().toByteArray()
            )
        }

        part(
            out, UMPPartId.MEDIA_HEADER, MediaHeader.newBuilder()
                .setHeaderId(0)
                .setItag(ITAG)
                .setFormatId(formatId)
                .setSequenceNumber(SEQUENCE)
                .setStartMs(START_MS)
                .setTimeRange(TimeRange.newBuilder().setStartTicks(START_MS * 44_100 / 1_000).setTimescale(44_100).build())
                .build().toByteArray()
        )
        val media = ByteArray(1 + MEDIA_DATA.size)
        MEDIA_DATA.copyInto(media, 1)
        part(out, UMPPartId.MEDIA, media)
        part(out, UMPPartId.MEDIA_END, byteArrayOf(0))
        return out.toByteArray()
    }

    /**
     * Ids and sizes below 128: a one-byte varint each
     */
    private fun part(out: ByteArrayOutputStream, partId: Int, payload: ByteArray) {
        out.write(partId)
        out.write(payload.size)
        out.write(payload)
    }

    private fun readAll(sabrStream: SabrStream, response: ByteArray): ByteArray {
        val input = SabrExtractorInput(sabrStream)
        input.init(FakeExtractorInput.Builder().setData(response).build())
        val result = ByteArrayOutputStream()
        val buffer = ByteArray(16)
        var read: Int

        while (input.read(buffer, 0, buffer.size).also { read = it } != C.RESULT_END_OF_INPUT) {
            result.write(buffer, 0, read)
        }

        return result.toByteArray()
    }

    private companion object {
        private const val ITAG = 140
        private const val SEQUENCE = 3_621
        private const val START_MS = 18_089_994L
        private val MEDIA_DATA = byteArrayOf(5, 6, 7, 8, 9, 10)
    }
}
