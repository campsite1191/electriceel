package com.campsite1191.cove.smartyoutubetv2.sabr.parser.parts

import com.campsite1191.cove.smartyoutubetv2.sabr.parser.models.FormatSelector
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.misc.FormatId

open class FormatInitializedSabrPart(
    @JvmField val formatId: FormatId,
    @JvmField val formatSelector: FormatSelector,
    @JvmField val endTimeMs: Long
) : SabrPart
