package com.campsite1191.cove.smartyoutubetv2.sabr.parser.misc

import androidx.media3.common.C
import androidx.media3.test.utils.FakeExtractorInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.SabrStream
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.models.AudioSelector
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.ump.UMPPartId
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.misc.FormatId
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.FormatInitializationMetadata
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.MediaHeader
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.NextRequestPolicy
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.StreamerContext.ClientInfo
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.TimeRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

/**
 * A live stream's init request answered with no init segment to cut at (see SabrExtractorInput#fetchData): its response carried 256 KB
 * to 15 MB of media, read to its end and thrown away, as an init chunk keeps no samples (4A6ZHHRE iWrLeJy02tk, 6BX0H5B1 vmODopn6HyE).
 * Once the extractor read a sample, the formats came, which is all the init chunk is for: the rest isn't read (see
 * SabrExtractorInput#endInitResponseAtSample, called by the adapters after a read).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [31])
class SabrExtractorInputLiveInitTest {
    @Test
    fun aLiveInitResponseEndsAtItsFirstSample() {
        val sabrStream = newStream(true)
        sabrStream.setInitRequest(true)
        val response = FakeExtractorInput.Builder().setData(liveResponse(true)).build()
        val input = SabrExtractorInput(sabrStream)
        input.init(response)

        assertEquals(2, input.read(ByteArray(2), 0, 2)) // a sample of the first segment

        assertTrue(input.endInitResponseAtSample())
        assertEquals(C.RESULT_END_OF_INPUT, input.read(ByteArray(16), 0, 16))
        // The rest of the first segment and the second one weren't downloaded
        assertTrue(response.position < response.length)
        // Once
        assertFalse(input.endInitResponseAtSample())
    }

    /**
     * Its NextRequestPolicy not come yet: the next request needs its cookie, and its wait is honoured. Read on to it.
     */
    @Test
    fun aLiveInitResponseBeforeItsPolicyIsReadOn() {
        val sabrStream = newStream(true)
        sabrStream.setInitRequest(true)
        val input = SabrExtractorInput(sabrStream)
        input.init(FakeExtractorInput.Builder().setData(liveResponse(false)).build())

        assertEquals(2, input.read(ByteArray(2), 0, 2))

        assertFalse(input.endInitResponseAtSample())
    }

    /**
     * A media chunk's response is its samples
     */
    @Test
    fun aLiveMediaResponseIsReadOn() {
        val sabrStream = newStream(true)
        sabrStream.setInitRequest(false)
        val input = SabrExtractorInput(sabrStream)
        input.init(FakeExtractorInput.Builder().setData(liveResponse(true)).build())

        assertEquals(2, input.read(ByteArray(2), 0, 2))

        assertFalse(input.endInitResponseAtSample())
    }

    /**
     * A video's init response is cut at its init segment (see SabrExtractorInputTest#theInitChunkReadsUpToItsInitSegment)
     */
    @Test
    fun aVideosInitResponseIsReadOn() {
        val sabrStream = newStream(false)
        sabrStream.setInitRequest(true)
        val input = SabrExtractorInput(sabrStream)
        input.init(FakeExtractorInput.Builder().setData(videoResponse()).build())

        assertEquals(2, input.read(ByteArray(2), 0, 2))

        assertFalse(input.endInitResponseAtSample())
    }

    /**
     * A live stream's as SabrStreamLiveTest makes it (2 s segments, no duration), a video's as SabrExtractorInputTest does
     */
    private fun newStream(isLive: Boolean): SabrStream {
        val sabrStream = SabrStream(
            "https://rr1---sn-primary.googlevideo.com/videoplayback", "", ClientInfo.getDefaultInstance(),
            if (isLive) 2 else -1, -1, -1, null, false, "test", if (isLive) C.TIME_UNSET else 60_000
        )
        sabrStream.setFormatSelector(AudioSelector("audio", false, FormatId.newBuilder().setItag(ITAG).build()))
        sabrStream.setLive(isLive)
        return sabrStream
    }

    /**
     * As the server answers a live stream's init request: its policy (unless not yet), the format's metadata, then media segments
     * whose headers have a start but no duration (see SabrStreamLiveTest), no init segment
     */
    private fun liveResponse(withPolicy: Boolean): ByteArray {
        val formatId = FormatId.newBuilder().setItag(ITAG).build()
        val out = ByteArrayOutputStream()

        if (withPolicy) {
            part(
                out, UMPPartId.NEXT_REQUEST_POLICY,
                NextRequestPolicy.newBuilder()
                    .setTargetAudioReadaheadMs(15_000)
                    .build().toByteArray()
            )
        }

        part(
            out, UMPPartId.FORMAT_INITIALIZATION_METADATA,
            FormatInitializationMetadata.newBuilder()
                .setFormatId(formatId)
                .setMimeType("audio/mp4; codecs=\"mp4a.40.2\"")
                .build().toByteArray()
        )
        segment(
            out, MediaHeader.newBuilder()
                .setHeaderId(0)
                .setItag(ITAG)
                .setFormatId(formatId)
                .setSequenceNumber(SEQUENCE)
                .setStartMs(START_MS)
                .setTimeRange(TimeRange.newBuilder().setStartTicks(START_MS * 44_100 / 1_000).setTimescale(44_100).build())
                .build(), 0, MEDIA_DATA
        )
        segment(
            out, MediaHeader.newBuilder()
                .setHeaderId(1)
                .setItag(ITAG)
                .setFormatId(formatId)
                .setSequenceNumber(SEQUENCE + 1)
                .setStartMs(START_MS + 2_000)
                .setTimeRange(TimeRange.newBuilder().setStartTicks((START_MS + 2_000) * 44_100 / 1_000).setTimescale(44_100).build())
                .build(), 1, NEXT_MEDIA_DATA
        )
        return out.toByteArray()
    }

    /**
     * A video's, with its policy and media segments of a duration (see SabrExtractorInputTest#formatResponse), no init segment
     */
    private fun videoResponse(): ByteArray {
        val formatId = FormatId.newBuilder().setItag(ITAG).build()
        val out = ByteArrayOutputStream()
        part(
            out, UMPPartId.NEXT_REQUEST_POLICY,
            NextRequestPolicy.newBuilder()
                .setTargetAudioReadaheadMs(15_000)
                .build().toByteArray()
        )
        part(
            out, UMPPartId.FORMAT_INITIALIZATION_METADATA,
            FormatInitializationMetadata.newBuilder()
                .setFormatId(formatId)
                .setMimeType("audio/mp4; codecs=\"mp4a.40.2\"")
                .setEndSegmentNumber(10)
                .setDurationUnits(50_000)
                .setDurationTimescale(1_000)
                .build().toByteArray()
        )
        segment(
            out, MediaHeader.newBuilder().setHeaderId(0).setFormatId(formatId).setSequenceNumber(1).setStartMs(0)
                .setDurationMs(5_000).setContentLength(MEDIA_DATA.size.toLong()).build(), 0, MEDIA_DATA
        )
        segment(
            out, MediaHeader.newBuilder().setHeaderId(1).setFormatId(formatId).setSequenceNumber(2).setStartMs(5_000)
                .setDurationMs(5_000).setContentLength(NEXT_MEDIA_DATA.size.toLong()).build(), 1, NEXT_MEDIA_DATA
        )
        return out.toByteArray()
    }

    private fun segment(out: ByteArrayOutputStream, header: MediaHeader, headerId: Int, data: ByteArray) {
        part(out, UMPPartId.MEDIA_HEADER, header.toByteArray())
        val media = ByteArray(1 + data.size)
        media[0] = headerId.toByte()
        data.copyInto(media, 1)
        part(out, UMPPartId.MEDIA, media)
        part(out, UMPPartId.MEDIA_END, byteArrayOf(headerId.toByte()))
    }

    /**
     * Ids and sizes below 128: a one-byte varint each
     */
    private fun part(out: ByteArrayOutputStream, partId: Int, payload: ByteArray) {
        out.write(partId)
        out.write(payload.size)
        out.write(payload)
    }

    private companion object {
        private const val ITAG = 140
        private const val SEQUENCE = 3_621
        private const val START_MS = 18_089_994L
        private val MEDIA_DATA = byteArrayOf(5, 6, 7, 8, 9, 10)
        private val NEXT_MEDIA_DATA = byteArrayOf(11, 12, 13, 14, 15, 16)
    }
}
