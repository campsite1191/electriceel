package com.liskovsoft.smartyoutubetv2.sabr.parser.frames

import androidx.media3.common.C
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.TrackOutput
import java.io.IOException

/**
 * Base class for frame extractors of various media formats.
 * Subclasses implement findNextFrameStart() for their format.
 */
abstract class BaseFrameExtractor(
    private val trackOutput: TrackOutput,
    startTimeUs: Long,
    private val frameDurationUs: Long
) {
    @JvmField
    protected val buffer = ParsableByteArray(32 * 1024)
    private var timeUs: Long = startTimeUs
    private var firstFrameInSegment = true

    /**
     * Read data from ExtractorInput and emit complete frames zero-copy.
     */
    @Throws(IOException::class, InterruptedException::class)
    open fun readFromInput(input: ExtractorInput, maxLength: Int) {
        val bytesRead = input.read(buffer.getData(), buffer.limit(), maxLength)
        if (bytesRead <= 0) return

        buffer.setLimit(buffer.limit() + bytesRead)

        var frameStart = findNextFrameStart(0)
        while (frameStart >= 0) {
            var frameEnd = findNextFrameStart(frameStart + 1)

            // If no next frame start is found, send the remaining buffer as the last frame
            if (frameEnd < 0) frameEnd = buffer.limit()

            val frameSize = frameEnd - frameStart
            if (frameSize <= 0) break

            val flags = if (firstFrameInSegment) C.BUFFER_FLAG_KEY_FRAME else 0
            firstFrameInSegment = false

            // Zero-copy: use buffer directly
            buffer.setPosition(frameStart)
            buffer.setLimit(frameEnd)
            trackOutput.sampleData(buffer, frameSize)
            trackOutput.sampleMetadata(timeUs, flags, frameSize, 0, null)

            timeUs += frameDurationUs

            // Shift remaining data to the beginning of the buffer
            val remaining = buffer.limit() - frameEnd
            if (remaining > 0) {
                System.arraycopy(buffer.getData(), frameEnd, buffer.getData(), 0, remaining)
            }
            buffer.setPosition(0)
            buffer.setLimit(remaining)
        }
    }

    /**
     * Reset state for a new segment. The first frame will be flagged as keyframe.
     */
    open fun resetForNewSegment() {
        firstFrameInSegment = true
    }

    /**
     * Subclasses implement this to find the next frame start in the buffer.
     *
     * @param from index to start searching
     * @return index of the next frame start or -1 if not found
     */
    protected abstract fun findNextFrameStart(from: Int): Int
}
