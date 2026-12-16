package com.liskovsoft.smartyoutubetv2.sabr.parser.frames

import androidx.media3.extractor.TrackOutput

open class AACFrameExtractor(trackOutput: TrackOutput, startTimeUs: Long, frameDurationUs: Long) :
        BaseFrameExtractor(trackOutput, startTimeUs, frameDurationUs) {
    override fun findNextFrameStart(from: Int): Int {
        // Look for ADTS syncword: 0xFFF (first 12 bits)
        for (i in from until buffer.limit() - 1) {
            val header = ((buffer.getData()[i].toInt() and 0xFF) shl 4) or
                    ((buffer.getData()[i + 1].toInt() and 0xF0) shr 4)
            if (header == 0xFFF) return i
        }
        return -1
    }
}
