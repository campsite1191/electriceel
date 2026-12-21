package com.campsite1191.cove.smartyoutubetv2.sabr.parser

import androidx.media3.common.C
import androidx.media3.test.utils.FakeExtractorInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.misc.SabrExtractorInput
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.models.AudioSelector
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.ump.UMPPartId
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.misc.FormatId
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.FormatInitializationMetadata
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.MediaHeader
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.StreamerContext.ClientInfo
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

/**
 * Where a response's first segment began (see SabrStream#getFirstSegmentStartMs), for the app's "first chunk … from" (SabrSegmentTimes).
 * 0FGP15AC, PR28S9PF (32.80.7): a resume at 0:38 had its video "from 0:42.5" and a start from 0:00 "from 0:03.8", the last segment's
 * start of a response that brought several.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [31])
class SabrStreamSegmentStartTest {
    @Test
    fun aResponseOfSeveralSegmentsBeganAtItsFirst() {
        val sabrStream = newStream()

        read(sabrStream, response(longArrayOf(40_000, 42_500), 1))

        assertEquals(40_000, sabrStream.getFirstSegmentStartMs(ITAG))
        assertEquals(42_500, sabrStream.getInitializedFormat(ITAG)!!.getStartMs())
    }

    @Test
    fun eachResponseHasItsOwnFirstSegment() {
        val sabrStream = newStream()

        read(sabrStream, response(longArrayOf(0, 2_500), 1))
        read(sabrStream, response(longArrayOf(5_000, 7_500), 3))

        assertEquals(5_000, sabrStream.getFirstSegmentStartMs(ITAG))
    }

    @Test
    fun aResponseWithoutMediaHasNoFirstSegment() {
        val sabrStream = newStream()

        read(sabrStream, response(longArrayOf(0), 1))
        read(sabrStream, response(longArrayOf(), 2))

        assertEquals(-1, sabrStream.getFirstSegmentStartMs(ITAG))
    }

    @Test
    fun aResetForgetsTheFirstSegment() {
        val sabrStream = newStream()

        read(sabrStream, response(longArrayOf(10_000), 1))
        sabrStream.reset(ITAG)

        assertEquals(-1, sabrStream.getFirstSegmentStartMs(ITAG))
    }

    private fun newStream(): SabrStream {
        val sabrStream = SabrStream(
            "https://rr1---sn-primary.googlevideo.com/videoplayback", "", ClientInfo.getDefaultInstance(),
            5, -1, -1, null, false, "test", C.TIME_UNSET
        )
        sabrStream.setFormatSelector(AudioSelector("audio", false, FormatId.newBuilder().setItag(ITAG).build()))
        return sabrStream
    }

    /**
     * The format's metadata, then a segment of 2.5 s for each start, numbered from the first sequence number
     */
    private fun response(startsMs: LongArray, firstSequence: Int): ByteArray {
        val formatId = FormatId.newBuilder().setItag(ITAG).build()
        val out = ByteArrayOutputStream()
        part(
            out, UMPPartId.FORMAT_INITIALIZATION_METADATA,
            FormatInitializationMetadata.newBuilder()
                .setFormatId(formatId)
                .setMimeType("audio/mp4; codecs=\"mp4a.40.2\"")
                .setEndSegmentNumber(100)
                .build().toByteArray()
        )

        for (i in startsMs.indices) {
            part(
                out, UMPPartId.MEDIA_HEADER, MediaHeader.newBuilder()
                    .setHeaderId(i)
                    .setItag(ITAG)
                    .setFormatId(formatId)
                    .setSequenceNumber(firstSequence + i)
                    .setStartMs(startsMs[i])
                    .setDurationMs(2_500)
                    .build().toByteArray()
            )
            val media = ByteArray(1 + MEDIA_DATA.size)
            media[0] = i.toByte()
            MEDIA_DATA.copyInto(media, 1)
            part(out, UMPPartId.MEDIA, media)
            part(out, UMPPartId.MEDIA_END, byteArrayOf(i.toByte()))
        }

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

    private fun read(sabrStream: SabrStream, response: ByteArray) {
        val input = SabrExtractorInput(sabrStream)
        input.init(FakeExtractorInput.Builder().setData(response).build())
        val buffer = ByteArray(16)

        while (input.read(buffer, 0, buffer.size) != C.RESULT_END_OF_INPUT) {
            // the media isn't looked at
        }

        input.dispose()
    }

    private companion object {
        private const val ITAG = 140
        private val MEDIA_DATA = byteArrayOf(5, 6, 7, 8)
    }
}
