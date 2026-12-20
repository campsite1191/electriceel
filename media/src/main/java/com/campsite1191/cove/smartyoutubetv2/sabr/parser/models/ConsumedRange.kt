package com.campsite1191.cove.smartyoutubetv2.sabr.parser.models

open class ConsumedRange(
    @JvmField var startTimeMs: Long,
    @JvmField var durationMs: Long,
    @JvmField var startSequenceNumber: Int,
    @JvmField var endSequenceNumber: Int
)
