package com.campsite1191.cove.media.googlecommon.common.models.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * How long an authorization header is used: as long as its token's response says it lasts (expires_in), less a margin
 */
class AuthHeaderTest {
    companion object {
        private const val T0 = 1_000_000_000L
    }

    @Test
    fun itLastsAsLongAsItsTokenSays() {
        val authHeader = AuthHeader.of("Bearer abc", T0, 3599)

        assertEquals(T0 + 3_599_000, authHeader.expiresMs)
    }

    /**
     * Made again a sixth of its lifetime before it expires, 10 minutes at most: the requests made with it can take a while
     */
    @Test
    fun itsMadeAgainBeforeItExpires() {
        val hour = AuthHeader.of("Bearer abc", T0, 3600)

        assertTrue(hour.isFresh(T0))
        assertTrue(hour.isFresh(T0 + 50 * 60_000 - 1))
        assertFalse(hour.isFresh(T0 + 50 * 60_000))

        val day = AuthHeader.of("Bearer abc", T0, 24 * 3600L)

        assertTrue(day.isFresh(T0 + 24 * 3_600_000 - 10 * 60_000 - 1))
        assertFalse(day.isFresh(T0 + 24 * 3_600_000 - 10 * 60_000))

        // A short one isn't made again at every request
        val minute = AuthHeader.of("Bearer abc", T0, 60)

        assertTrue(minute.isFresh(T0 + 49_999))
        assertFalse(minute.isFresh(T0 + 50_000))
    }

    @Test
    fun withNoLifetimeItLastsAnHour() {
        assertEquals(T0 + 3_600_000, AuthHeader.of("Bearer abc", T0, 0).expiresMs)
        assertEquals(T0 + 3_600_000, AuthHeader.of("Bearer abc", T0, -1).expiresMs)
    }

    /**
     * E.g. the clock was set back: its age is unknown
     */
    @Test
    fun itsNotFreshBeforeItWasMade() {
        assertFalse(AuthHeader.of("Bearer abc", T0, 3600).isFresh(T0 - 1))
    }

    @Test
    fun oneWithNoLifetimeIsNotFresh() {
        assertFalse(AuthHeader("Bearer abc", T0, 0).isFresh(T0))
        assertFalse(AuthHeader("Bearer abc", T0, T0).isFresh(T0))
    }

    @Test
    fun noTokenNoHeader() {
        assertNull(AuthHeader.from(null, T0))
        assertNull(AuthHeader.from(AccessToken(), T0))
    }
}
