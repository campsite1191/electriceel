package com.campsite1191.cove.smartyoutubetv2.sabr.parser.exceptions

import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.Error
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.SabrError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SabrProtocolErrorTest {
    /**
     * What the server said, on one line: e.g. the player's message and the diagnostics
     */
    @Test
    fun keepsWhatTheServerSaid() {
        val error = SabrProtocolError(
            SabrError.newBuilder()
                .setType("sabr.malformed_config")
                .setAction(2)
                .setError(Error.newBuilder().setStatusCode(400))
                .build()
        )

        assertEquals("sabr.malformed_config", error.type)
        assertEquals(2, error.action)
        assertEquals(400, error.statusCode)
        assertEquals("SABR Protocol Error: sabr.malformed_config, action 2, status 400", error.message)
    }

    /**
     * Left out by the server, it isn't made up: an action of 0 isn't one the server sent
     */
    @Test
    fun leavesOutWhatTheServerDidnt() {
        val error = SabrProtocolError(SabrError.getDefaultInstance())

        assertNull(error.type)
        assertEquals(SabrProtocolError.UNSET, error.action)
        assertEquals(SabrProtocolError.UNSET, error.statusCode)
        assertEquals("SABR Protocol Error: unknown", error.message)
    }

    /**
     * An error without its status: the action is still told
     */
    @Test
    fun tellsTheActionWithoutAStatus() {
        val error = SabrProtocolError(
            SabrError.newBuilder()
                .setType("sabr.no_available_formats")
                .setAction(2)
                .setError(Error.getDefaultInstance())
                .build()
        )

        assertEquals(SabrProtocolError.UNSET, error.statusCode)
        assertEquals("SABR Protocol Error: sabr.no_available_formats, action 2", error.message)
    }
}
