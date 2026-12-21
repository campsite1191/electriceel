package com.campsite1191.cove.media.sabr.parser.results

import com.campsite1191.cove.media.sabr.parser.parts.MediaSeekSabrPart
import java.util.ArrayList

open class ProcessLiveMetadataResult {
    @JvmField
    val seekSabrParts: MutableList<MediaSeekSabrPart> = ArrayList()
}
