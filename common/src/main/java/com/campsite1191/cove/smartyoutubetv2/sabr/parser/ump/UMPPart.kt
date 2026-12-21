package com.campsite1191.cove.smartyoutubetv2.sabr.parser.ump

import androidx.media3.extractor.ExtractorInput
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.exceptions.BrokenPartError

open class UMPPart(
    @JvmField val partId: Int,
    @JvmField val size: Int,
    @JvmField val data: ExtractorInput
) {
    fun toStream(): UMPInputStream {
        return UMPInputStream(this)
    }

    fun skip() {
        // A header read out of step: its size is past what an int holds (FVNAAYZD #15: -1721324469). Not a read that failed, which is
        // the connection's (below).
        if (size < 0) {
            throw BrokenPartError("Cannot skip part with the id: " + partId + ", and size: " + size)
        }

        try {
            data.skipFully(size)
        } catch (e: Exception) {
            throw IllegalStateException("Cannot skip part with the id: " + partId + ", and size: " + size, e)
        }
    }
}
