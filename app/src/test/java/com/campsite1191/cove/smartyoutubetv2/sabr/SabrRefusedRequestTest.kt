package com.campsite1191.cove.smartyoutubetv2.sabr

import android.net.Uri
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
import androidx.media3.exoplayer.upstream.Loader.UnexpectedLoaderException
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * A 401 or 403 says what it refused, as a SabrProtocolError does (WVE7ZKDD #1, #2: a 403 on a rewind, with neither the request nor its
 * session's age)
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [31])
class SabrRefusedRequestTest {
    @After
    fun tearDown() {
        SabrRefusedRequest.resetForTesting()
    }

    @Test
    fun aRefusalIsFoundByTheErrorItCameAs() {
        val refusal = refusal(403)

        SabrRefusedRequest.onLoadError(refusal, "media, video 313, audio 251, selected 313, session 0 (first)", 87_000)
        val refused = SabrRefusedRequest.of(UnexpectedLoaderException(refusal))

        assertEquals("media, video 313, audio 251, selected 313, session 0 (first)", refused!!.request)
        assertEquals(87_000, refused.sessionAgeMs)
        assertSame(refused, SabrRefusedRequest.of(refusal))
    }

    /**
     * SGGRGQBK #3: the video and the audio init were refused within 3 ms, the player failed with the video's, and the audio's was the
     * one kept: the failure told nothing of its request. Each of the last ones is found.
     */
    @Test
    fun aRefusalBeforeTheLastIsFoundToo() {
        val video = refusal(403)
        val audio = refusal(403)

        SabrRefusedRequest.onLoadError(video, "init, video 313, audio 251, selected 313, session 0 (first)", -1)
        SabrRefusedRequest.onLoadError(audio, "init, video 313, audio 251, selected 251, session 0 (first)", -1)

        assertEquals(
            "init, video 313, audio 251, selected 313, session 0 (first)",
            SabrRefusedRequest.of(UnexpectedLoaderException(video))!!.request
        )
        assertEquals("init, video 313, audio 251, selected 251, session 0 (first)", SabrRefusedRequest.of(audio)!!.request)
    }

    /**
     * Another error, or another refusal than the ones kept: none
     */
    @Test
    fun anotherErrorHasNone() {
        SabrRefusedRequest.onLoadError(refusal(401), "init, video 136, audio 251, selected 251, session 1 (refetched)", 40)

        assertNull(SabrRefusedRequest.of(refusal(401)))
        assertNull(SabrRefusedRequest.of(IllegalStateException("offline")))
        assertNull(SabrRefusedRequest.of(null))
    }

    /**
     * Not a refusal (e.g. a 503 of the server): not kept
     */
    @Test
    fun anotherResponseCodeIsntKept() {
        val serverError = refusal(503)

        SabrRefusedRequest.onLoadError(serverError, "media, video 313, audio 251, selected 313, session 0 (first)", 1_000)

        assertNull(SabrRefusedRequest.of(serverError))
    }

    private fun refusal(code: Int): InvalidResponseCodeException {
        return InvalidResponseCodeException(
            code, null, null, emptyMap(),
            DataSpec(Uri.parse("https://rr1---sn-test.googlevideo.com/videoplayback")), ByteArray(0)
        )
    }
}
