package com.campsite1191.cove.smartyoutubetv2.sabr.parser.models

import androidx.media3.common.Format
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.misc.FormatId

open class AudioSelector : FormatSelector {
    constructor(displayName: String, discardMedia: Boolean) : super(displayName, discardMedia)

    constructor(displayName: String, discardMedia: Boolean, vararg formatIds: FormatId?) :
            super(displayName, discardMedia, *formatIds)

    constructor(displayName: String, discardMedia: Boolean, vararg selectedFormats: Format?) :
            super(displayName, discardMedia, *selectedFormats)

    override fun getMimePrefix(): String {
        return "audio"
    }
}
