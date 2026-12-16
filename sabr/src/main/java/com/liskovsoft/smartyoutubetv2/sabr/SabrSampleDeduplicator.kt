package com.liskovsoft.smartyoutubetv2.sabr

import android.util.SparseArray
import androidx.annotation.Nullable
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.util.Log
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.exoplayer.source.chunk.Chunk
import androidx.media3.exoplayer.source.chunk.ChunkExtractor.TrackOutputProvider
import androidx.media3.extractor.TrackOutput
import com.liskovsoft.smartyoutubetv2.sabr.parser.SabrStream
import java.io.IOException
import java.util.HashMap

/**
 * Keeps the samples of a segment that the server sends again from being queued twice.
 *
 * A response can end in the middle of a segment, e.g. when a read times out and SabrMatroskaAdapter or
 * SabrFragmentedMp4Adapter ends the chunk. The stream time only advances when a segment ends, so the next
 * request asks for the same segment and the server sends all of it again. Without this, its first
 * samples would be queued a second time and the video would fall seconds behind the audio.
 */
internal class SabrSampleDeduplicator(private val sabrStream: SabrStream) {
    private val segments = SparseArray<Segment>()

    private class Segment {
        var itag: Int = -1
        var sequenceNumber: Long = -1
        /** The chunk that queued each sample of the segment, by sample time */
        val queuedSamples: MutableMap<Long, Chunk> = HashMap()
        @Nullable
        var resentBy: Chunk? = null
    }

    /**
     * Wraps the outputs of a media chunk so that the samples another chunk already queued are dropped.
     */
    fun wrap(chunk: Chunk, output: TrackOutputProvider): TrackOutputProvider {
        val trackOutputs = SparseArray<TrackOutput>()

        return TrackOutputProvider { id, type ->
            var trackOutput = trackOutputs.get(id)

            if (trackOutput == null) {
                trackOutput = DeduplicatingTrackOutput(output.track(id, type), id, chunk)
                trackOutputs.put(id, trackOutput)
            }

            trackOutput
        }
    }

    /**
     * Forgets the queued samples. Call it when the sample queue is reset or chunks are discarded from it,
     * so that a segment loaded again isn't mistaken for a repeat.
     */
    fun reset() {
        segments.clear()
    }

    /**
     * False if an earlier chunk already queued this sample of the segment.
     */
    fun shouldQueue(trackId: Int, chunk: Chunk, itag: Int, sequenceNumber: Long, timeUs: Long): Boolean {
        var segment = segments.get(trackId)

        if (segment == null) {
            segment = Segment()
            segments.put(trackId, segment)
        }

        if (segment.itag != itag || segment.sequenceNumber != sequenceNumber) {
            segment.itag = itag
            segment.sequenceNumber = sequenceNumber
            segment.queuedSamples.clear()
            segment.resentBy = null
        }

        val queuedBy = segment.queuedSamples.get(timeUs)

        if (queuedBy != null && queuedBy !== chunk) {
            if (segment.resentBy !== chunk) {
                segment.resentBy = chunk
                Log.w(TAG, "Segment " + sequenceNumber + " of itag " + itag +
                        " was sent again, dropping the samples already queued")
            }

            return false
        }

        segment.queuedSamples.put(timeUs, chunk)

        return true
    }

    private inner class DeduplicatingTrackOutput(
        private val output: TrackOutput,
        private val trackId: Int,
        private val chunk: Chunk
    ) : TrackOutput {
        override fun format(format: Format) {
            output.format(format)
        }

        @Throws(IOException::class)
        override fun sampleData(
            input: DataReader,
            length: Int,
            allowEndOfInput: Boolean,
            sampleDataPart: Int
        ): Int {
            return output.sampleData(input, length, allowEndOfInput, sampleDataPart)
        }

        override fun sampleData(data: ParsableByteArray, length: Int, sampleLength: Int) {
            output.sampleData(data, length, sampleLength)
        }

        override fun sampleData(data: ParsableByteArray, length: Int) {
            output.sampleData(data, length)
        }

        override fun sampleMetadata(
            timeUs: Long,
            flags: Int,
            size: Int,
            offset: Int,
            @Nullable cryptoData: TrackOutput.CryptoData?
        ) {
            // The data of a dropped sample stays in the queue unreferenced, and the offset of the next sample
            // skips it. SampleQueue does the same while it waits for a keyframe.
            if (shouldQueue(trackId, chunk, sabrStream.getSegmentItag(), sabrStream.getSegmentSequenceNumber(), timeUs)) {
                output.sampleMetadata(timeUs, flags, size, offset, cryptoData)
            }
        }
    }

    companion object {
        private val TAG = SabrSampleDeduplicator::class.java.simpleName
    }
}
