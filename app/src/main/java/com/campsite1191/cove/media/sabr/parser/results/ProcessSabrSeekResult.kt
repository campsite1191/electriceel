package com.campsite1191.cove.media.sabr.parser.results

import com.campsite1191.cove.media.sabr.parser.parts.MediaSeekSabrPart
import java.util.ArrayList

open class ProcessSabrSeekResult {
    @JvmField
    val seekSabrParts: MutableList<MediaSeekSabrPart> = ArrayList()
}
