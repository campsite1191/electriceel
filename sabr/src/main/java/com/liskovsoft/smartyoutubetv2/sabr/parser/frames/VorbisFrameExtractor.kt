package com.liskovsoft.smartyoutubetv2.sabr.parser.frames

import androidx.media3.extractor.TrackOutput

open class VorbisFrameExtractor(trackOutput: TrackOutput, startTimeUs: Long, frameDurationUs: Long) :
        BaseFrameExtractor(trackOutput, startTimeUs, frameDurationUs) {
    override fun findNextFrameStart(from: Int): Int {
        // Vorbis is stored in Ogg pages, each page starts with "OggS"
        for (i in from until buffer.limit() - 3) {
            if (buffer.getData()[i].toInt() == 'O'.code && buffer.getData()[i + 1].toInt() == 'g'.code &&
                    buffer.getData()[i + 2].toInt() == 'g'.code && buffer.getData()[i + 3].toInt() == 'S'.code) {
                return i
            }
        }
        return -1
    }
}
