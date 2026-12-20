package com.campsite1191.cove.smartyoutubetv2.sabr.parser.parts

import com.campsite1191.cove.smartyoutubetv2.sabr.parser.models.FormatSelector
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.misc.FormatId

open class MediaSeekSabrPart(
    @JvmField var reason: Reason,
    @JvmField var formatId: FormatId,
    @JvmField var formatSelector: FormatSelector
) : SabrPart {
    // Lets the consumer know the media sequence for a format may change
    enum class Reason {
        UNKNOWN,
        SERVER_SEEK,         // SABR_SEEK from server
        CONSUMED_SEEK        // Seeking as next fragment is already buffered
    }
}
