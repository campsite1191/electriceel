package com.liskovsoft.smartyoutubetv2.sabr.manifest

import androidx.annotation.Nullable
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.StreamerContext.ClientInfo
import java.util.Collections
import java.util.HashSet

/**
 * What a player response gives a SABR stream to be streamed with: its URL, its ustreamer config and its poToken. The server asks for
 * another one when they expire, about 6 h in (see SabrManifest#requestSessionRefresh).
 */
class SabrSession(
    @JvmField val serverAbrStreamingUrl: String,
    @JvmField val videoPlaybackUstreamerConfig: String,
    @Nullable @JvmField val `poToken`: String?,
    /**
     * Of the client the player response was asked of: another client's session doesn't go with the stream's requests
     */
    @JvmField val clientInfo: ClientInfo,
    itags: Set<Int>
) {
    /**
     * Of the player response's formats: the stream's are to be among them
     */
    @JvmField
    val itags: Set<Int> = Collections.unmodifiableSet(HashSet(itags))
}
