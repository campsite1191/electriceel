package com.campsite1191.cove.media.sabr.parser.exceptions

/**
 * The server sent ReloadPlayerResponse. No media will be sent until the player response is re-fetched
 * with the token (playbackContext.reloadPlaybackContext.reloadPlaybackParams.token).
 */
open class SabrReloadPlayerError(
    val reloadPlaybackToken: String?
) : SabrStreamError("SABR server requested a player response reload")
