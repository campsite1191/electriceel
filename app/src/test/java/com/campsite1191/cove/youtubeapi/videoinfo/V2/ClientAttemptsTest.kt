package com.campsite1191.cove.media.youtubeapi.videoinfo.V2

import com.campsite1191.cove.media.youtubeapi.videoinfo.V2.ClientAttempts.Attempt
import java.net.SocketTimeoutException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class ClientAttemptsTest {
    @Before
    fun setUp() {
        ClientAttempts.resetForTesting()
    }

    @After
    fun tearDown() {
        ClientAttempts.resetForTesting()
    }

    /**
     * Why a client couldn't play it is said with its result, not how the user is told
     */
    @Test
    fun anUnplayableOneIsDescribedWithItsStatusAndReason() {
        assertEquals(
            "unplayable LOGIN_REQUIRED: Sign in to confirm you're not a bot",
            Attempt.unplayable("TV", "LOGIN_REQUIRED", "Sign in to confirm you're not a bot").describe()
        )
        assertEquals("unplayable LOGIN_REQUIRED", Attempt.unplayable("TV", "LOGIN_REQUIRED", null).describe())
        assertEquals("unplayable", Attempt.unplayable("TV", null, null).describe())
        assertEquals("ok", Attempt.ok("TV").describe())
        assertEquals("http_403", Attempt.http("TV", 403).describe())
        assertEquals("no_live_manifest", Attempt.noLiveManifest("TV").describe())
    }

    /**
     * The status says nothing (OK): the check that judged it unplayable does. AWHPECZK read "unplayable OK".
     */
    @Test
    fun anUnplayableOneWithStatusOkSaysWhy() {
        assertEquals(
            "unplayable OK post_live_sabr_only",
            Attempt.unplayable("TV", "OK", null, false, "post_live_sabr_only").describe()
        )
        assertEquals("unplayable OK", Attempt.unplayable("TV", "OK", null).describe())
    }

    /**
     * A members' video: found by the offer, not by the reason, which is translated
     */
    @Test
    fun aMembersOneSaysSo() {
        val attempt = Attempt.unplayable("TV", "UNPLAYABLE", "Join this channel to get access to members-only content", true)

        assertTrue(attempt.members)
        assertEquals(
            "unplayable UNPLAYABLE members: Join this channel to get access to members-only content",
            attempt.describe()
        )
        assertFalse(Attempt.unplayable("TV", "UNPLAYABLE", "Video unavailable").members)
    }

    /**
     * An age check: found by a field that isn't translated, as a bot check has the same status
     */
    @Test
    fun anAgeGatedOneSaysSo() {
        val attempt = Attempt.unplayable("WEB", "LOGIN_REQUIRED", "Sign in to confirm your age", false, null, true)

        assertTrue(attempt.ageGated)
        assertEquals("unplayable LOGIN_REQUIRED age_gated: Sign in to confirm your age", attempt.describe())
        assertFalse(Attempt.unplayable("TV", "LOGIN_REQUIRED", "Sign in to confirm you're not a bot").ageGated)
    }

    /**
     * The status alone doesn't tell a bot check from an age check: the reason does, in the language YouTube was asked for. Its first
     * part only, without the marks that keep its direction.
     */
    @Test
    fun theReasonIsItsFirstPartWithoutDirectionMarks() {
        val reason = "\u2068Melde dich an, um zu best\u00E4tigen, dass du kein Bot bist\u2069 \u2022 \u2068Das hilft, unsere Community zu sch\u00FCtzen.\u2069"

        assertEquals(
            "unplayable LOGIN_REQUIRED: Melde dich an, um zu best\u00E4tigen, dass du kein Bot bist",
            Attempt.unplayable("TV", "LOGIN_REQUIRED", reason).describe()
        )
        assertNull(ClientAttempts.shortReason("\u2068 \u2069"))
    }

    @Test
    fun aLongReasonIsCutShort() {
        val reason = StringBuilder()

        for (i in 0 until ClientAttempts.MAX_REASON_CHARS) {
            reason.append('a')
        }

        reason.append("bcd")
        val cut = ClientAttempts.shortReason(reason.toString())!!

        assertEquals(ClientAttempts.MAX_REASON_CHARS, cut.length)
        assertTrue(cut, cut.endsWith("a\u2026"))
        // Not between the halves of a character
        val emoji = reason.substring(0, ClientAttempts.MAX_REASON_CHARS - 2) + "\uD83D\uDE00xyz"
        assertTrue(ClientAttempts.shortReason(emoji)!!.endsWith("a\u2026"))
    }

    @Test
    fun keepsTheAttemptsInOrder() {
        ClientAttempts.record("video", Attempt.http("TV", 403))
        ClientAttempts.record("video", Attempt.unplayable("WEB", "LOGIN_REQUIRED", "Sign in to confirm your age"))
        ClientAttempts.record("video", Attempt.ok("IOS"))

        val attempts = ClientAttempts.get("video")

        assertEquals(3, attempts.size)
        assertEquals("TV", attempts[0].client)
        assertEquals("http_403", attempts[0].result)
        assertEquals("unplayable", attempts[1].result)
        assertEquals("LOGIN_REQUIRED", attempts[1].status)
        assertEquals("Sign in to confirm your age", attempts[1].reason)
        assertEquals("ok", attempts[2].result)
        assertTrue(ClientAttempts.get("another").isEmpty())
    }

    @Test
    fun aNewFetchClearsTheVideosAttempts() {
        ClientAttempts.record("video", Attempt.nullResponse("TV"))
        ClientAttempts.record("other", Attempt.nullResponse("TV"))

        ClientAttempts.clear("video")
        ClientAttempts.record("video", Attempt.ok("WEB"))

        assertEquals(1, ClientAttempts.get("video").size)
        assertEquals("WEB", ClientAttempts.get("video")[0].client)
        // The other video's stay
        assertEquals(1, ClientAttempts.get("other").size)
    }

    @Test
    fun keepsTheLastVideosOnly() {
        for (i in 0..ClientAttempts.MAX_VIDEOS) {
            ClientAttempts.record("video$i", Attempt.ok("TV"))
        }

        assertTrue(ClientAttempts.get("video0").isEmpty())
        assertEquals(1, ClientAttempts.get("video1").size)
        assertEquals(1, ClientAttempts.get("video" + ClientAttempts.MAX_VIDEOS).size)
    }

    @Test
    fun keepsTheFirstAttemptsOfAVideoOnly() {
        for (i in 0..ClientAttempts.MAX_ATTEMPTS) {
            ClientAttempts.record("video", Attempt.nullResponse("client$i"))
        }

        val attempts = ClientAttempts.get("video")

        assertEquals(ClientAttempts.MAX_ATTEMPTS, attempts.size)
        assertEquals("client0", attempts[0].client)
    }

    /**
     * A client that couldn't connect says so: it tells nothing of the client (FARAJV5R #47–#99, the network was down)
     */
    @Test
    fun anExceptionThatCouldntConnectSaysHow() {
        val attempt = Attempt.exception("VISIONOS", IllegalStateException(SocketTimeoutException("failed to connect")))

        assertEquals("timed out", attempt.connectionError)
        assertEquals("exception: timed out", attempt.describe())
    }

    /**
     * An answer that didn't parse was an answer: not the connection's
     */
    @Test
    fun anExceptionOfAnAnswerIsntTheConnections() {
        val attempt = Attempt.exception("WEB", IllegalStateException("Unexpected token"))

        assertNull(attempt.connectionError)
        assertEquals("exception", attempt.describe())
    }

    @Test
    fun anExceptionIsRecordedAndThrownOn() {
        val thrown = IllegalStateException("java.net.SocketTimeoutException: timeout")

        try {
            ClientAttempts.recordException("video", "IOS") { throw thrown }
            fail("the exception wasn't thrown on")
        } catch (e: IllegalStateException) {
            assertSame(thrown, e)
        }

        val attempts = ClientAttempts.get("video")

        assertEquals(1, attempts.size)
        assertEquals("IOS", attempts[0].client)
        assertEquals("exception", attempts[0].result)
        assertEquals("IllegalStateException: java.net.SocketTimeoutException: timeout", attempts[0].error)
    }

    @Test
    fun aFetchThatReturnsRecordsNothingItself() {
        assertEquals("info", ClientAttempts.recordException("video", "TV") { "info" })
        assertNull(ClientAttempts.recordException<String?>("video", "TV") { null })

        assertTrue(ClientAttempts.get("video").isEmpty())
    }

    @Test
    fun theListReturnedDoesntChangeWithLaterAttempts() {
        ClientAttempts.record("video", Attempt.ok("TV"))
        val attempts = ClientAttempts.get("video")

        ClientAttempts.record("video", Attempt.ok("WEB"))

        assertEquals(1, attempts.size)
    }
}
