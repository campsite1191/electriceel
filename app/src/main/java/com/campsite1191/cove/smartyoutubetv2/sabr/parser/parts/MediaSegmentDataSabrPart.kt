package com.campsite1191.cove.smartyoutubetv2.sabr.parser.parts

import androidx.media3.extractor.ExtractorInput
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.models.FormatSelector
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.misc.FormatId

open class MediaSegmentDataSabrPart(
    @JvmField val formatSelector: FormatSelector,
    @JvmField val formatId: FormatId,
    @JvmField val sequenceNumber: Long,
    @JvmField val isInitSegment: Boolean,
    @JvmField val totalSegments: Long,
    @JvmField val startTimeMs: Long,
    @JvmField val data: ExtractorInput,
    @JvmField val contentLength: Int,
    @JvmField val segmentStartBytes: Int
) : SabrPart
