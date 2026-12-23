package com.campsite1191.cove.media.sabr.parser.parts

import com.campsite1191.cove.media.sabr.parser.models.FormatSelector
import com.campsite1191.cove.media.sabr.protos.misc.FormatId

open class MediaSegmentInitSabrPart(
    val formatSelector: FormatSelector,
    val formatId: FormatId,
    val playerTimeMs: Long,
    val sequenceNumber: Long,
    val totalSegments: Long,
    val durationMs: Long,
    val durationEstimated: Boolean,
    val startBytes: Long,
    val startTimeMs: Long,
    val isInitSegment: Boolean,
    val contentLength: Long,
    val contentLengthEstimate: Boolean
) : SabrPart
