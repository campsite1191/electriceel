package com.campsite1191.cove.media.sabr.parser.models

import com.campsite1191.cove.media.sabr.protos.misc.FormatId
import java.util.ArrayList

open class SelectedFormat(
    val formatId: FormatId?,
    val durationMs: Long,
    val endTimeMs: Long,
    val mimeType: String?,
    val videoId: String?,
    val formatSelector: FormatSelector,
    var totalSegments: Long,
    val discard: Boolean
) {
        var sequenceLmt: Long = -1

        var currentSegment: Segment? = null

        var initSegment: Segment? = null

        val consumedRanges: MutableList<ConsumedRange> = ArrayList()
}
