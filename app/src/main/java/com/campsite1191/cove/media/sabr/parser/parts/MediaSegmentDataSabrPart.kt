package com.campsite1191.cove.media.sabr.parser.parts

import androidx.media3.extractor.ExtractorInput
import com.campsite1191.cove.media.sabr.parser.models.FormatSelector
import com.campsite1191.cove.media.sabr.protos.misc.FormatId

open class MediaSegmentDataSabrPart(
    val formatSelector: FormatSelector,
    val formatId: FormatId,
    val sequenceNumber: Long,
    val isInitSegment: Boolean,
    val totalSegments: Long,
    val startTimeMs: Long,
    val data: ExtractorInput,
    val contentLength: Int,
    val segmentStartBytes: Int
) : SabrPart
