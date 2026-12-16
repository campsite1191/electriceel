package com.liskovsoft.smartyoutubetv2.sabr.parser.frames

import androidx.media3.extractor.TrackOutput

open class VP9FrameExtractor(trackOutput: TrackOutput, startTimeUs: Long, frameDurationUs: Long) :
        BaseFrameExtractor(trackOutput, startTimeUs, frameDurationUs) {
    override fun findNextFrameStart(from: Int): Int {
        for (i in from until buffer.limit()) {
            val b = buffer.getData()[i].toInt() and 0xFF
            if ((b and 0xC0) == 0x80) return i // VP9 frame_marker
        }
        return -1
    }
}
