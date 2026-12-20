package com.campsite1191.cove.smartyoutubetv2.sabr.parser.models

import com.campsite1191.cove.smartyoutubetv2.sabr.protos.misc.FormatId
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.MediaHeader

open class Segment(
    @JvmField val mediaHeader: MediaHeader,
    @JvmField val formatId: FormatId,
    @JvmField val isInitSegment: Boolean,
    @JvmField val durationMs: Long,
    @JvmField val startRange: Long,
    @JvmField val sequenceNumber: Int,
    @JvmField val contentLength: Long,
    @JvmField val contentLengthEstimated: Boolean,
    @JvmField val startMs: Long,
    @JvmField val initializedFormat: SelectedFormat,
    @JvmField val durationEstimated: Boolean,
    @JvmField val discard: Boolean,
    @JvmField val sequenceLmt: Long
) {
    @JvmField
    var receivedDataLength: Int = 0
}
