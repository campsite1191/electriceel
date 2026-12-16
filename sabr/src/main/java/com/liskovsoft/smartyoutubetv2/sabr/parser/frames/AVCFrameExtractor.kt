package com.liskovsoft.smartyoutubetv2.sabr.parser.frames

import androidx.media3.extractor.TrackOutput

open class AVCFrameExtractor(trackOutput: TrackOutput, startTimeUs: Long, frameDurationUs: Long) :
        BaseFrameExtractor(trackOutput, startTimeUs, frameDurationUs) {
    override fun findNextFrameStart(from: Int): Int {
        // Look for NAL unit start code: 0x000001 or 0x00000001
        for (i in from until buffer.limit() - 3) {
            if (buffer.getData()[i].toInt() == 0x00 && buffer.getData()[i + 1].toInt() == 0x00) {
                if (buffer.getData()[i + 2].toInt() == 0x01) return i
                if (i + 3 < buffer.limit() && buffer.getData()[i + 2].toInt() == 0x00 && buffer.getData()[i + 3].toInt() == 0x01) return i
            }
        }
        return -1
    }
}
