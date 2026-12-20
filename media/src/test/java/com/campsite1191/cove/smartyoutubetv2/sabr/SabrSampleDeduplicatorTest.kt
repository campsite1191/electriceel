package com.campsite1191.cove.smartyoutubetv2.sabr

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.decoder.DecoderInputBuffer
import androidx.media3.exoplayer.FormatHolder
import androidx.media3.exoplayer.source.SampleQueue
import androidx.media3.exoplayer.source.chunk.Chunk
import androidx.media3.exoplayer.source.chunk.ChunkExtractor.TrackOutputProvider
import androidx.media3.exoplayer.upstream.DefaultAllocator
import androidx.media3.extractor.TrackOutput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.SabrStream
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.StreamerContext.ClientInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.robolectric.annotation.Config
import java.util.ArrayList

@RunWith(AndroidJUnit4::class)
@Config(sdk = [31])
class SabrSampleDeduplicatorTest {
    private val deduplicator = SabrSampleDeduplicator(createStream())
    private val firstChunk = mock(Chunk::class.java)
    private val secondChunk = mock(Chunk::class.java)
    private val thirdChunk = mock(Chunk::class.java)

    @Test
    fun queuesEverySampleOfOneResponse() {
        assertTrue(queue(firstChunk, 7, 0))
        assertTrue(queue(firstChunk, 7, 100_000))
        assertTrue(queue(firstChunk, 7, 33_000))
    }

    @Test
    fun dropsTheSamplesOfAResentSegmentThatAreAlreadyQueued() {
        // Decode order with B-frames: the queued samples are not a prefix of the times
        queue(firstChunk, 7, 0)
        queue(firstChunk, 7, 100_000)
        queue(firstChunk, 7, 33_000)

        assertFalse(queue(secondChunk, 7, 0))
        assertFalse(queue(secondChunk, 7, 100_000))
        assertFalse(queue(secondChunk, 7, 33_000))
        assertTrue(queue(secondChunk, 7, 66_000))
        assertTrue(queue(secondChunk, 7, 200_000))
    }

    @Test
    fun dropsTheSamplesQueuedByEveryEarlierResponse() {
        queue(firstChunk, 7, 0)
        queue(secondChunk, 7, 0)
        queue(secondChunk, 7, 33_000)

        assertFalse(queue(thirdChunk, 7, 0))
        assertFalse(queue(thirdChunk, 7, 33_000))
        assertTrue(queue(thirdChunk, 7, 66_000))
    }

    @Test
    fun queuesTheNextSegment() {
        queue(firstChunk, 7, 0)

        assertTrue(queue(secondChunk, 8, 5_000_000))
    }

    @Test
    fun queuesTheSameSegmentOfAnotherFormat() {
        deduplicator.shouldQueue(TRACK_ID, firstChunk, ITAG, 7, 0)

        assertTrue(deduplicator.shouldQueue(TRACK_ID, secondChunk, 247, 7, 0))
    }

    @Test
    fun tracksAreIndependent() {
        deduplicator.shouldQueue(TRACK_ID, firstChunk, ITAG, 7, 0)

        assertTrue(deduplicator.shouldQueue(TRACK_ID + 1, secondChunk, ITAG, 7, 0))
    }

    @Test
    fun queuesASegmentAgainAfterAReset() {
        queue(firstChunk, 7, 0)
        deduplicator.reset()

        assertTrue(queue(secondChunk, 7, 0))
    }

    @Test
    fun droppedSampleDataIsSkippedInTheQueue() {
        // The stream has not read any segment, so every sample belongs to the same one
        val sampleQueue = SampleQueue.createWithoutDrm(DefaultAllocator(true, 16))
        val first = deduplicator.wrap(firstChunk, TrackOutputProvider { _, _ -> sampleQueue }).track(TRACK_ID, C.TRACK_TYPE_VIDEO)
        first.format(Format.Builder().setId(null).setSampleMimeType(MimeTypes.VIDEO_VP9).setSubsampleOffsetUs(0).build())
        writeSample(first, 0, 1, C.BUFFER_FLAG_KEY_FRAME)
        writeSample(first, 33_000, 2, 0)
        // A response that ended in the middle of the segment leaves part of a sample
        first.sampleData(ParsableByteArray(byteArrayOf(9, 9, 9)), 3)

        val second = deduplicator.wrap(secondChunk, TrackOutputProvider { _, _ -> sampleQueue }).track(TRACK_ID, C.TRACK_TYPE_VIDEO)
        writeSample(second, 0, 1, C.BUFFER_FLAG_KEY_FRAME)
        writeSample(second, 33_000, 2, 0)
        writeSample(second, 66_000, 3, 0)

        assertEquals(listOf("0:1", "33000:2", "66000:3"), readSamples(sampleQueue))
    }

    private fun queue(chunk: Chunk, sequenceNumber: Long, timeUs: Long): Boolean {
        return deduplicator.shouldQueue(TRACK_ID, chunk, ITAG, sequenceNumber, timeUs)
    }

    private fun writeSample(output: TrackOutput, timeUs: Long, value: Int, flags: Int) {
        val data = byteArrayOf(value.toByte(), value.toByte())
        output.sampleData(ParsableByteArray(data), data.size)
        output.sampleMetadata(timeUs, flags, data.size, 0, null)
    }

    private fun readSamples(sampleQueue: SampleQueue): List<String> {
        val samples = ArrayList<String>()
        val formatHolder = FormatHolder()
        val buffer = DecoderInputBuffer(DecoderInputBuffer.BUFFER_REPLACEMENT_MODE_NORMAL)

        while (true) {
            buffer.clear()
            val result = sampleQueue.read(formatHolder, buffer, 0, false)

            if (result == C.RESULT_NOTHING_READ) {
                return samples
            }

            if (result == C.RESULT_BUFFER_READ) {
                buffer.flip()
                val data = ByteArray(buffer.data!!.remaining())
                buffer.data!!.get(data)
                assertEquals(2, data.size)
                assertEquals(data[0], data[1])
                samples.add(buffer.timeUs.toString() + ":" + data[0])
            }
        }
    }

    private companion object {
        private const val TRACK_ID = 1
        private const val ITAG = 248

        private fun createStream(): SabrStream {
            return SabrStream(
                "https://rr1---sn-primary.googlevideo.com/videoplayback", "", ClientInfo.getDefaultInstance(),
                -1, -1, -1, null, false, "test", 60_000
            )
        }
    }
}
