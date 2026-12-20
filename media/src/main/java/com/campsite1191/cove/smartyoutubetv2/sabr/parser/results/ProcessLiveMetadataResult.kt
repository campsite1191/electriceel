package com.campsite1191.cove.smartyoutubetv2.sabr.parser.results

import com.campsite1191.cove.smartyoutubetv2.sabr.parser.parts.MediaSeekSabrPart
import java.util.ArrayList

open class ProcessLiveMetadataResult {
    @JvmField
    val seekSabrParts: MutableList<MediaSeekSabrPart> = ArrayList()
}
