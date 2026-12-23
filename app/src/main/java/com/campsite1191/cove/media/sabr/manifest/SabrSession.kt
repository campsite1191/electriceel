package com.campsite1191.cove.media.sabr.manifest

import com.campsite1191.cove.media.sabr.protos.videostreaming.StreamerContext.ClientInfo

/**
 * What a player response gives a SABR stream to be streamed with: its URL, its ustreamer config and its poToken. The server asks for
 * another one when they expire, about 6 h in (see SabrManifest#requestSessionRefresh).
 */
class SabrSession(
    val serverAbrStreamingUrl: String,
    val videoPlaybackUstreamerConfig: String,
    val `poToken`: String?,
    /**
     * Of the client the player response was asked of: another client's session doesn't go with the stream's requests
     */
    val clientInfo: ClientInfo,
    itags: Set<Int>
) {
    /**
     * Of the player response's formats: the stream's are to be among them
     */
        val itags: Set<Int> = itags.toSet()
}
