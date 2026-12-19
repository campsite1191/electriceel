package com.liskovsoft.smartyoutubetv2.sabr.parser.results

import com.liskovsoft.smartyoutubetv2.sabr.parser.parts.MediaSegmentEndSabrPart

open class ProcessMediaEndResult {
    @JvmField
    var sabrPart: MediaSegmentEndSabrPart? = null
    @JvmField
    var isNewSegment: Boolean = false // TODO: better name
}
