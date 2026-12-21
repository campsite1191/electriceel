package com.campsite1191.cove.media.youtubeapi.app.potokennp2.core

/**
 * The result of a supported/successful `poToken` extraction request by a
 * [PoTokenProvider].
 */
class PoTokenResult(
    @JvmField val videoId: String,
    /**
     * The visitor data associated with a `poToken`.
     */
    @JvmField val visitorData: String,
    /**
     * The `poToken` of a player request, a Protobuf object encoded as a base 64 string.
     */
    @JvmField val playerRequestPoToken: String,
    /**
     * The `poToken` to be appended to streaming URLs, a Protobuf object encoded as a base
     * 64 string.
     *
     *
     * It may be required on some clients such as HTML5 ones and may also differ from the player
     * request `poToken`.
     */
    @JvmField val streamingDataPoToken: String?,
)
