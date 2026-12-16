package com.liskovsoft.smartyoutubetv2.sabr.parser.frames

import androidx.media3.extractor.TrackOutput

open class OpusFrameExtractor(trackOutput: TrackOutput, startTimeUs: Long, frameDurationUs: Long) :
        BaseFrameExtractor(trackOutput, startTimeUs, frameDurationUs) {
    override fun findNextFrameStart(from: Int): Int {
        // Opus packets start with TOC byte (0x00..0xFF)
        // Simplified: treat each byte as possible start (or implement exact TOC parsing)
        if (from < buffer.limit()) return from
        return -1
    }
}
