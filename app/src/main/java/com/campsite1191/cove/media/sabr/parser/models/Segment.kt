package com.campsite1191.cove.media.sabr.parser.models

import com.campsite1191.cove.media.sabr.protos.misc.FormatId
import com.campsite1191.cove.media.sabr.protos.videostreaming.MediaHeader

open class Segment(
    val mediaHeader: MediaHeader,
    val formatId: FormatId,
    val isInitSegment: Boolean,
    val durationMs: Long,
    val startRange: Long,
    val sequenceNumber: Int,
    val contentLength: Long,
    val contentLengthEstimated: Boolean,
    val startMs: Long,
    val initializedFormat: SelectedFormat,
    val durationEstimated: Boolean,
    val discard: Boolean,
    val sequenceLmt: Long
) {
        var receivedDataLength: Int = 0
}
