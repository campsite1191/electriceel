package com.campsite1191.cove.util

import android.net.Uri
import androidx.media3.common.PlaybackException
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlaybackException
import com.campsite1191.cove.media.googlecommon.common.helpers.NoAnswerException
import com.campsite1191.cove.media.sabr.parser.exceptions.SabrBackoffError
import com.campsite1191.cove.util.coroutines.Coroutines
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * What the user is told of an error names the host of the server it came from: messages that said "fromNullable result is null",
 * "Response code: 403" or "Couldn't submit the data: HTTP 503" said nothing of which server, and a proxy refusing one host (electriceel#157:
 * YouTube's /next; N888ND4C: www.google.com) looked like the app's fault
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class ErrorMessagesTest {
    /**
     * A source whose request YouTube refused says it after Coroutines#NULL_RESULT (see RetrofitHelper#takeFailureReason): shown alone,
     * and not an empty result
     */
    @Test
    fun aSourceWhoseRequestWasRefusedSaysWhyAndFromWhere() {
        val error = IllegalStateException(Coroutines.NULL_RESULT + ": HTTP 429 (www.youtube.com)")

        assertEquals("HTTP 429 (www.youtube.com)", ErrorMessages.describe(error))
        assertTrue(ErrorMessages.isNullResult(error))
        assertFalse("its request failed", ErrorMessages.isEmptyResult(error))
    }

    /**
     * Nothing failed: the result was empty (e.g. a section with nothing in it), as before
     */
    @Test
    fun anEmptyResultIsStillOne() {
        val empty = IllegalStateException(Coroutines.NULL_RESULT)

        assertTrue(ErrorMessages.isEmptyResult(empty))
        assertTrue(ErrorMessages.isNullResult(empty))
        assertFalse(ErrorMessages.isNullResult(IllegalStateException("offline")))
    }

    /**
     * The network's failures, as RetrofitHelper and OkHttpManager throw them (with their request's URL): ConnectionErrors' words and
     * the host
     */
    @Test
    fun aNetworkFailureIsItsConnectionsWordsAndTheHost() {
        assertEquals(
            "timed out (www.youtube.com)",
            ErrorMessages.describe(
                IllegalStateException(
                    "java.net.SocketTimeoutException: timeout, request to https://www.youtube.com/youtubei/v1/browse",
                    SocketTimeoutException("timeout")
                )
            )
        )
        assertEquals("TLS failed (www.google.com)", ErrorMessages.describe(IllegalStateException("Interrupted OkHttp request to https://www.google.com/js/th/botguard.js", SSLHandshakeException("trust anchor"))))
        assertEquals("refused (www.youtube.com)", ErrorMessages.describe(NoAnswerException("refused (www.youtube.com)")))
    }

    /**
     * The player's request: "Response code: 403" named no server, "Unable to connect to" the whole URL, signatures and all
     */
    @Test
    fun thePlayersRequestIsTheCodeOrTheConnectionAndTheMediaServer() {
        val dataSpec = DataSpec(Uri.parse("https://$GOOGLEVIDEO/videoplayback?sig=secret&expire=1"))
        val refused = HttpDataSource.InvalidResponseCodeException(403, "Forbidden", null, emptyMap(), dataSpec, ByteArray(0))
        val timedOut = HttpDataSource.HttpDataSourceException(
            "Unable to connect to " + dataSpec.uri,
            SocketTimeoutException("timeout"),
            dataSpec,
            HttpDataSource.HttpDataSourceException.TYPE_OPEN
        )

        assertEquals("HTTP 403 ($GOOGLEVIDEO)", ErrorMessages.describe(ExoPlaybackException.createForSource(refused, PlaybackException.ERROR_CODE_IO_UNSPECIFIED)))
        assertEquals("timed out ($GOOGLEVIDEO)", ErrorMessages.describe(timedOut))
    }

    /**
     * SABR's server asked for it: the message, and which media server
     */
    @Test
    fun aSabrServersAskNamesTheServer() {
        val backoff = SabrBackoffError(20_000)

        assertEquals("Server asked to back off for 20000 ms", ErrorMessages.describe(backoff))

        backoff.updateHost(GOOGLEVIDEO)

        assertEquals(
            "Server asked to back off for 20000 ms ($GOOGLEVIDEO)",
            ErrorMessages.describe(ExoPlaybackException.createForSource(IOException(backoff), PlaybackException.ERROR_CODE_IO_UNSPECIFIED))
        )
    }

    /**
     * A try of a URL (the update's manifest or apk): the server's code or the connection's failure, and its host
     */
    @Test
    fun aTryOfAUrlIsItsCodeOrFailureAndItsHost() {
        assertEquals(
            "HTTP 404 (raw.githubusercontent.com)",
            ErrorMessages.describe(null, "https://raw.githubusercontent.com/a/manifest.json", 404)
        )
        assertEquals(
            "name not resolved (github.com)",
            ErrorMessages.describe(UnknownHostException("github.com"), "https://github.com/a/app.apk", -1)
        )
    }

    /**
     * A request's network failure carries its URL without the query (see ErrorMessages#withRequest)
     */
    @Test
    fun aRequestsFailureCarriesItsUrlWithoutTheQuery() {
        val error = ErrorMessages.withRequest(
            SocketTimeoutException("timeout"),
            "https://electriceel-data.cygnusx-1.org/v1/submissions?key=secret".toHttpUrl()
        )

        assertFalse(error.message, error.message!!.contains("secret"))
        assertEquals("timed out (electriceel-data.cygnusx-1.org)", ErrorMessages.describe(error))
    }

    /**
     * An error of the app's own is its message, as before
     */
    @Test
    fun anAppsOwnErrorIsItsMessage() {
        assertNull(ErrorMessages.describe(null))
        assertEquals(
            "ErrorResponse: Maximum playlist size exceeded (www.youtube.com)",
            ErrorMessages.describe(IllegalStateException("ErrorResponse: Maximum playlist size exceeded (www.youtube.com)"))
        )
        assertEquals("NullPointerException", ErrorMessages.describe(NullPointerException()))
    }

    private companion object {
        private const val GOOGLEVIDEO = "rr3---sn-4g5e6nzl.googlevideo.com"
    }
}
