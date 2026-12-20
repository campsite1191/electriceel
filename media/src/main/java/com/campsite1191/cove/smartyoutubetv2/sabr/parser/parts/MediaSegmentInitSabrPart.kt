package com.campsite1191.cove.smartyoutubetv2.sabr.parser.parts

import com.campsite1191.cove.smartyoutubetv2.sabr.parser.models.FormatSelector
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.misc.FormatId

open class MediaSegmentInitSabrPart(
    @JvmField val formatSelector: FormatSelector,
    @JvmField val formatId: FormatId,
    @JvmField val playerTimeMs: Long,
    @JvmField val sequenceNumber: Long,
    @JvmField val totalSegments: Long,
    @JvmField val durationMs: Long,
    @JvmField val durationEstimated: Boolean,
    @JvmField val startBytes: Long,
    @JvmField val startTimeMs: Long,
    @JvmField val isInitSegment: Boolean,
    @JvmField val contentLength: Long,
    @JvmField val contentLengthEstimate: Boolean
) : SabrPart
