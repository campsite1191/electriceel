package com.liskovsoft.smartyoutubetv2.sabr.parser.results

import com.liskovsoft.smartyoutubetv2.sabr.parser.parts.MediaSeekSabrPart
import java.util.ArrayList

open class ProcessLiveMetadataResult {
    @JvmField
    val seekSabrParts: MutableList<MediaSeekSabrPart> = ArrayList()
}
