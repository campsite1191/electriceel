package com.liskovsoft.smartyoutubetv2.sabr.parser.exceptions

import com.liskovsoft.smartyoutubetv2.sabr.protos.misc.FormatId

open class MediaSegmentMismatchError(
    formatId: FormatId,
    @JvmField val expectedSequenceNumber: Long,
    @JvmField val receivedSequenceNumber: Long
) : SabrStreamError(
    String.format(
        "Segment sequence number mismatch for format %s: expected %s, received %s",
        formatId,
        expectedSequenceNumber,
        receivedSequenceNumber
    )
)
