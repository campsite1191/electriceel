package com.campsite1191.cove.smartyoutubetv2.sabr.parser.models

import com.campsite1191.cove.smartyoutubetv2.sabr.protos.misc.FormatId
import java.util.ArrayList

open class SelectedFormat(
    @JvmField val formatId: FormatId?,
    @JvmField val durationMs: Long,
    @JvmField val endTimeMs: Long,
    @JvmField val mimeType: String?,
    @JvmField val videoId: String?,
    @JvmField val formatSelector: FormatSelector,
    @JvmField var totalSegments: Long,
    @JvmField val discard: Boolean
) {
    @JvmField
    var sequenceLmt: Long = -1
    @JvmField
    var currentSegment: Segment? = null
    @JvmField
    var initSegment: Segment? = null
    @JvmField
    val consumedRanges: MutableList<ConsumedRange> = ArrayList()
}
