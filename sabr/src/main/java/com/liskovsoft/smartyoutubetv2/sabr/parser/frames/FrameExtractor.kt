package com.liskovsoft.smartyoutubetv2.sabr.parser.frames

import androidx.media3.extractor.ExtractorInput
import java.io.IOException

interface FrameExtractor {
    /**
     * Read data from ExtractorInput into the buffer.
     * Emit complete frames to TrackOutput immediately if possible.
     *
     * @param input     ExtractorInput to read from
     * @param maxLength maximum number of bytes to read
     */
    @Throws(IOException::class)
    fun readFromInput(input: ExtractorInput, maxLength: Int)

    /**
     * Reset state for a new segment (e.g., first frame is keyframe)
     */
    fun resetForNewSegment()
}
