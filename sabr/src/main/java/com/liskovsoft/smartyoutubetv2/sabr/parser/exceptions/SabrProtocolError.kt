package com.liskovsoft.smartyoutubetv2.sabr.parser.exceptions

import androidx.annotation.Nullable
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.SabrError

/**
 * The server answered the request with a SabrError part instead of media, e.g. sabr.malformed_config (the ustreamer config of the
 * player response no longer applies, and every request after it is refused) or sabr.no_available_formats. The same request gets
 * the same answer: the player response is fetched again, or another client's.
 */
open class SabrProtocolError : SabrStreamError {
    /**
     * E.g. sabr.malformed_config, null when the server sent none
     */
    @Nullable
    @JvmField
    val type: String?
    /**
     * The action the server asks for (2 in every report so far, of sabr.malformed_config and sabr.no_available_formats). No client
     * documents its values. UNSET when the server sent none.
     */
    @JvmField
    val action: Int
    /**
     * The HTTP status the server gives the error, UNSET when it gave none
     */
    @JvmField
    val statusCode: Int
    /**
     * What the refused request asked for (see SabrManifest#describeRequest), null when not known
     */
    @Nullable
    private var request: String? = null
    /**
     * How long before the refusal the session it was made with was swapped in (see SabrManifest#requestSessionRefresh), UNSET for the
     * stream's first one
     */
    private var sessionAgeMs: Long = UNSET.toLong()

    constructor(sabrError: SabrError) : this(
        if (sabrError.hasType()) sabrError.getType() else null,
        if (sabrError.hasAction()) sabrError.getAction() else UNSET,
        if (sabrError.hasError() && sabrError.getError().hasStatusCode()) sabrError.getError().getStatusCode() else UNSET
    )

    constructor(@Nullable type: String?, action: Int, statusCode: Int) : super(getMessage(type, action, statusCode)) {
        this.type = type
        this.action = action
        this.statusCode = statusCode
    }

    /**
     * Told by the chunk source that made the request (see DefaultSabrChunkSource#onChunkLoadError): the error is parsed from the
     * response alone
     *
     * @param sessionAgeMs see {@link #getSessionAgeMs()}
     */
    fun setRequest(@Nullable request: String?, sessionAgeMs: Long) {
        this.request = request
        this.sessionAgeMs = sessionAgeMs
    }

    /**
     * E.g. "init, video 248:xtags, audio 251, selected none, session 2", null when not known
     */
    @Nullable
    fun getRequest(): String? {
        return request
    }

    /**
     * How long before it the stream's session was refreshed (the player response fetched again, see SabrManifest#refreshSession),
     * UNSET for the session the stream started with. A refused fresh one says the client is refused, not a stale player response.
     */
    fun getSessionAgeMs(): Long {
        return sessionAgeMs
    }

    companion object {
        const val UNSET = -1

        /**
         * One line, for the player's message and the diagnostics, e.g. "SABR Protocol Error: sabr.malformed_config, action 2"
         */
        private fun getMessage(@Nullable type: String?, action: Int, statusCode: Int): String {
            val message = StringBuilder("SABR Protocol Error: ").append(if (type != null) type else "unknown")

            if (action != UNSET) {
                message.append(", action ").append(action)
            }

            if (statusCode != UNSET) {
                message.append(", status ").append(statusCode)
            }

            return message.toString()
        }
    }
}
