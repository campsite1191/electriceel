package com.campsite1191.cove.media.sabr.parser.parts

open class RefreshPlayerResponseSabrPart(
    @JvmField val reason: Reason,
    @JvmField val reloadPlaybackToken: String?
) : SabrPart {
    enum class Reason {
        UNKNOWN,
        SABR_URL_EXPIRY,
        SABR_RELOAD_PLAYER_RESPONSE
    }
}
