package com.campsite1191.cove.media.sabr.parser.parts

import com.campsite1191.cove.media.sabr.parser.models.FormatSelector
import com.campsite1191.cove.media.sabr.protos.misc.FormatId

open class MediaSegmentEndSabrPart(
    val formatSelector: FormatSelector,
    val formatId: FormatId,
    val sequenceNumber: Long,
    val isInitSegment: Boolean,
    val totalSegments: Long,
    val startTimeMs: Long,
    val durationMs: Long
) : SabrPart
