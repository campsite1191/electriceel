package com.campsite1191.cove.smartyoutubetv2.sabr.parser.parts

import com.campsite1191.cove.smartyoutubetv2.sabr.parser.models.FormatSelector
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.misc.FormatId

open class MediaSegmentEndSabrPart(
    @JvmField val formatSelector: FormatSelector,
    @JvmField val formatId: FormatId,
    @JvmField val sequenceNumber: Long,
    @JvmField val isInitSegment: Boolean,
    @JvmField val totalSegments: Long,
    @JvmField val startTimeMs: Long,
    @JvmField val durationMs: Long
) : SabrPart
