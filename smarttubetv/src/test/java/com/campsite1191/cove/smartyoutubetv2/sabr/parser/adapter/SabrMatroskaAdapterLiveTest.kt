package com.campsite1191.cove.smartyoutubetv2.sabr.parser.adapter

import androidx.media3.extractor.Extractor
import androidx.media3.extractor.PositionHolder
import androidx.media3.test.utils.FakeExtractorInput
import androidx.media3.test.utils.FakeExtractorOutput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.SabrStream
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.models.VideoSelector
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.ump.UMPPartId
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.misc.FormatId
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.FormatInitializationMetadata
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.MediaHeader
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.StreamerContext.ClientInfo
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.TimeRange
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

/**
 * A live WebM segment is a whole WebM file: its own EBML header and Segment. After a start or a seek the server answers with several:
 * read on from the first's end, the second Segment was refused (Multiple Segment elements not supported), the chunk ended with the first
 * segment, and the rest of the response was thrown away, then asked for again (~3 MB per response for a 4K stream, 2026-11-15).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [31])
class SabrMatroskaAdapterLiveTest {
    @Test
    fun readsEachLiveSegmentOfAResponse() {
        val sabrStream = newStream()
        sabrStream.setLive(true)
        val output = FakeExtractorOutput()
        val adapter = SabrMatroskaAdapter(sabrStream)
        adapter.init(output)

        readAll(adapter, response(webm(1_000, byteArrayOf(1, 2, 3, 4)), webm(2_000, byteArrayOf(5, 6, 7, 8))))

        val track = output.trackOutputs.get(TRACK_NUMBER)
        assertEquals(2, track.getSampleCount())
        assertEquals(1_000_000, track.getSampleTimeUs(0))
        assertEquals(2_000_000, track.getSampleTimeUs(1))
    }

    private fun newStream(): SabrStream {
        val sabrStream = SabrStream(
            "https://rr1---sn-primary.googlevideo.com/videoplayback", "", ClientInfo.getDefaultInstance(),
            1, -1, -1, null, false, "test", 60_000
        )
        sabrStream.setFormatSelector(VideoSelector("video", false, FormatId.newBuilder().setItag(ITAG).build()))
        return sabrStream
    }

    private fun readAll(adapter: SabrMatroskaAdapter, response: ByteArray) {
        val input = FakeExtractorInput.Builder().setData(response).build()
        val positionHolder = PositionHolder()
        var result: Int

        do {
            result = adapter.read(input, positionHolder)
        } while (result == Extractor.RESULT_CONTINUE)

        assertEquals(Extractor.RESULT_END_OF_INPUT, result)
    }

    /**
     * As the server sends two live segments: the format's metadata, then a header, the data and the end of each
     */
    private fun response(first: ByteArray, second: ByteArray): ByteArray {
        val formatId = FormatId.newBuilder().setItag(ITAG).build()
        val out = ByteArrayOutputStream()
        part(
            out, UMPPartId.FORMAT_INITIALIZATION_METADATA,
            FormatInitializationMetadata.newBuilder()
                .setFormatId(formatId)
                .setMimeType("video/webm; codecs=\"vp9\"")
                .build().toByteArray()
        )
        segment(out, formatId, 0, SEQUENCE, START_MS, first)
        segment(out, formatId, 1, SEQUENCE + 1, START_MS + 1_000, second)
        return out.toByteArray()
    }

    private fun segment(out: ByteArrayOutputStream, formatId: FormatId, headerId: Int, sequence: Int, startMs: Long, data: ByteArray) {
        part(
            out, UMPPartId.MEDIA_HEADER, MediaHeader.newBuilder()
                .setHeaderId(headerId)
                .setItag(ITAG)
                .setFormatId(formatId)
                .setSequenceNumber(sequence)
                .setStartMs(startMs)
                .setTimeRange(TimeRange.newBuilder().setStartTicks(startMs).setTimescale(1_000).build())
                .build().toByteArray()
        )
        val media = ByteArray(1 + data.size)
        media[0] = headerId.toByte()
        data.copyInto(media, 1)
        part(out, UMPPartId.MEDIA, media)
        part(out, UMPPartId.MEDIA_END, byteArrayOf(headerId.toByte()))
    }

    /**
     * A whole WebM file, as a live segment is: EBML header, then a Segment with its info, a VP9 track and a cluster of one keyframe
     */
    private fun webm(clusterTimecodeMs: Int, frame: ByteArray): ByteArray {
        val ebml = element(0x1A45DFA3, element(0x4282, "webm".toByteArray(Charsets.US_ASCII)))
        val info = element(0x1549A966, element(0x2AD7B1, byteArrayOf(0x0F, 0x42, 0x40))) // timecode scale: 1 ms
        val video = element(0xE0, concat(element(0xB0, byteArrayOf(0x05, 0x00)), element(0xBA, byteArrayOf(0x02, 0xD0.toByte()))))
        val trackEntry = element(
            0xAE,
            concat(
                element(0xD7, byteArrayOf(TRACK_NUMBER.toByte())),
                element(0x83, byteArrayOf(1)), // video
                element(0x86, "V_VP9".toByteArray(Charsets.US_ASCII)),
                video
            )
        )
        val tracks = element(0x1654AE6B, trackEntry)
        val simpleBlock = concat(
            byteArrayOf((0x80 or TRACK_NUMBER).toByte(), 0, 0, 0x80.toByte()), frame
        ) // track, timecode 0, keyframe
        val cluster = element(
            0x1F43B675,
            concat(
                element(0xE7, byteArrayOf((clusterTimecodeMs shr 8).toByte(), clusterTimecodeMs.toByte())),
                element(0xA3, simpleBlock)
            )
        )
        return concat(ebml, element(0x18538067, concat(info, tracks, cluster)))
    }

    /**
     * Its id's bytes as written (the id keeps its length marker), and a one-byte size
     */
    private fun element(id: Int, content: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        val idLength = if (id > 0xFFFFFF) 4 else if (id > 0xFFFF) 3 else if (id > 0xFF) 2 else 1

        for (i in idLength - 1 downTo 0) {
            out.write(id shr (8 * i))
        }

        if (content.size >= 0x7F) {
            throw IllegalArgumentException("One-byte sizes only: " + content.size)
        }

        out.write(0x80 or content.size)
        out.write(content, 0, content.size)
        return out.toByteArray()
    }

    private fun concat(vararg parts: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()

        for (part in parts) {
            out.write(part, 0, part.size)
        }

        return out.toByteArray()
    }

    /**
     * Ids and sizes below 128: a one-byte varint each
     */
    private fun part(out: ByteArrayOutputStream, partId: Int, payload: ByteArray) {
        if (payload.size >= 128) {
            throw IllegalArgumentException("One-byte sizes only: " + payload.size)
        }

        out.write(partId)
        out.write(payload.size)
        out.write(payload, 0, payload.size)
    }

    private companion object {
        private const val ITAG = 248
        private const val SEQUENCE = 466_988
        private const val START_MS = 18_089_000L
        private const val TRACK_NUMBER = 1
    }
}
