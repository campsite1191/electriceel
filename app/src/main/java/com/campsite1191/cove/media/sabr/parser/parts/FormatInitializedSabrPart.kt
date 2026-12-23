package com.campsite1191.cove.media.sabr.parser.parts

import com.campsite1191.cove.media.sabr.parser.models.FormatSelector
import com.campsite1191.cove.media.sabr.protos.misc.FormatId

open class FormatInitializedSabrPart(
    val formatId: FormatId,
    val formatSelector: FormatSelector,
    val endTimeMs: Long
) : SabrPart
