package com.campsite1191.cove.media.googlecommon.common.models.auth

/**
 * An authorization header and when the access token in it expires: it lasts as long as the token's response says (expires_in)
 */
class AuthHeader(
    @JvmField val header: String?,
    @JvmField val createdMs: Long,
    @JvmField val expiresMs: Long,
) {
    companion object {
        /**
         * Of a token whose response doesn't say: an hour, the lifetime of the tokens so far
         */
        private const val DEFAULT_LIFETIME_MS = 60 * 60 * 1_000L

        /**
         * It's made again before it expires: the requests made with it can take a while (e.g. those of a call)
         */
        private const val MAX_MARGIN_MS = 10 * 60 * 1_000L

        /**
         * A 401 makes a new one at most this often: a request refused whatever the header (e.g. one its token's scope doesn't cover)
         * doesn't make one each time
         */
        const val MIN_UNAUTHORIZED_INTERVAL_MS = 60 * 1_000L

        /**
         * @param createdMs when the token was asked for: its lifetime counts from then
         * @return null with no token
         */
        @JvmStatic
        fun from(token: AccessToken?, createdMs: Long): AuthHeader? {
            if (token == null || token.getAccessToken() == null) {
                return null
            }

            return of(String.format("%s %s", token.getTokenType(), token.getAccessToken()), createdMs, token.getExpiresIn().toLong())
        }

        /**
         * @param expiresInSec the token's lifetime, 0 or less when it's not known
         */
        @JvmStatic
        fun of(header: String?, createdMs: Long, expiresInSec: Long): AuthHeader {
            val lifetimeMs = if (expiresInSec > 0) expiresInSec * 1_000 else DEFAULT_LIFETIME_MS

            return AuthHeader(header, createdMs, createdMs + lifetimeMs)
        }
    }

    fun isFresh(): Boolean = isFresh(System.currentTimeMillis())

    /**
     * Valid now, with time to spare: it's made again a sixth of its lifetime (10 minutes at most) before it expires. Not when the clock
     * is before the time it was made (e.g. the clock was set back): then its age is unknown.
     */
    fun isFresh(nowMs: Long): Boolean {
        if (expiresMs <= createdMs) {
            return false
        }

        val marginMs = minOf(MAX_MARGIN_MS, (expiresMs - createdMs) / 6)

        return nowMs >= createdMs && nowMs < expiresMs - marginMs
    }
}
