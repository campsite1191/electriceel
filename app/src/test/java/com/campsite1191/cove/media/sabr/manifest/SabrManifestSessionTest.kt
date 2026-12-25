package com.campsite1191.cove.media.sabr.manifest

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.media.sabr.protos.videostreaming.VideoPlaybackAbrRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.robolectric.annotation.Config

/**
 * A refused request says how its session came (see SabrManifest#describeRequest): a refusal 38-95 ms into a new session (0CW972QK,
 * H8ZP1GPV) didn't come again with sessions the app asked for, and the server's asks, with their reload token, were the difference left
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [31])
class SabrManifestSessionTest {
    @Test
    fun eachSessionSaysHowItCame() {
        val manifest = SabrManifestBuilder().build(formatInfo())
        manifest.updateSessionRefresher(
            SabrManifest.SessionRefresher { _, callback ->
                callback.onSession(
                    SabrSession(
                        "https://media.example/videoplayback?n=2",
                        "Cg==",
                        null,
                        manifest.clientInfo,
                        emptySet()
                    )
                )
            }
        )

        assertEquals(SabrManifest.SESSION_FIRST, manifest.sessionOriginValue)

        manifest.requestSessionRefresh(manifest.sessionIdValue, "reload-token")

        assertEquals(1, manifest.sessionIdValue)
        assertEquals(SabrManifest.SESSION_ASKED_WITH_TOKEN, manifest.sessionOriginValue)

        // Fetched again before they expire (see SabrManifestBuilder#refresh)
        manifest.refreshSession("https://media.example/videoplayback?n=3", "Cg==", null)

        assertEquals(SabrManifest.SESSION_REFETCHED, manifest.sessionOriginValue)
    }

    /**
     * KQTV8EAX #2: the requests crawled on host after host (see the app's CrawlCutDataSource). A new session is asked for and swapped in,
     * the requests not held for it as for a server's ask; not again soon after, a line that slowed for good crawling with every session.
     */
    @Test
    fun aRenewalForCrawlingRequestsSwapsInANewSession() {
        val manifest = SabrManifestBuilder().build(formatInfo())
        manifest.updateSessionRefresher(
            SabrManifest.SessionRefresher { _, callback ->
                callback.onSession(
                    SabrSession(
                        "https://media.example/videoplayback?n=2",
                        "Cg==",
                        null,
                        manifest.clientInfo,
                        emptySet()
                    )
                )
            }
        )

        assertTrue(manifest.requestSessionRenewal(0))
        assertEquals(1, manifest.sessionIdValue)
        assertEquals(SabrManifest.SESSION_RENEWED, manifest.sessionOriginValue)
        assertFalse(manifest.isSessionRefreshPending())

        // A request of the session before: the next one has the new one
        assertFalse(manifest.requestSessionRenewal(0))
        // Crawling again soon after
        assertFalse(manifest.requestSessionRenewal(1))

        SystemClock.sleep(SabrManifest.MIN_RENEWAL_INTERVAL_MS)
        assertTrue(manifest.requestSessionRenewal(1))
        assertEquals(2, manifest.sessionIdValue)
    }

    /**
     * The renewal's session was fetched without the server's reload token: its ask soon after isn't taken for a session that didn't help,
     * which fails the stream
     */
    @Test
    fun aServersAskSoonAfterARenewalGetsANewSession() {
        val manifest = SabrManifestBuilder().build(formatInfo())
        manifest.updateSessionRefresher(
            SabrManifest.SessionRefresher { _, callback ->
                callback.onSession(
                    SabrSession(
                        "https://media.example/videoplayback?n=2",
                        "Cg==",
                        null,
                        manifest.clientInfo,
                        emptySet()
                    )
                )
            }
        )
        manifest.requestSessionRenewal(0)

        assertTrue(manifest.requestSessionRefresh(1, "reload-token"))
        assertEquals(2, manifest.sessionIdValue)
        assertEquals(SabrManifest.SESSION_ASKED_WITH_TOKEN, manifest.sessionOriginValue)
    }

    /**
     * No session came (e.g. the fetch failed): the one in use goes on, and the stream isn't failed for it
     */
    @Test
    fun aRenewalWithNoSessionKeepsTheOneInUse() {
        val manifest = SabrManifestBuilder().build(formatInfo())
        manifest.updateSessionRefresher(
            SabrManifest.SessionRefresher { token, callback ->
                callback.onSession(
                    if (token != null) {
                        SabrSession(
                            "https://media.example/videoplayback?n=2",
                            "Cg==",
                            null,
                            manifest.clientInfo,
                            emptySet()
                        )
                    } else {
                        null
                    }
                )
            }
        )

        assertTrue(manifest.requestSessionRenewal(0))
        assertEquals(0, manifest.sessionIdValue)
        assertEquals(SabrManifest.SESSION_FIRST, manifest.sessionOriginValue)

        assertTrue(manifest.requestSessionRefresh(0, "reload-token"))
        assertEquals(1, manifest.sessionIdValue)
    }

    @Test
    fun theRequestSaysHowItsSessionCame() {
        assertEquals(
            "init, video none, audio none, selected none, session 2 (server-asked)",
            SabrManifest.describeRequest(VideoPlaybackAbrRequest(), true, 2, SabrManifest.SESSION_ASKED)
        )
    }

    private fun formatInfo(): MediaItemFormatInfo {
        val formatInfo = mock(MediaItemFormatInfo::class.java)
        val clientInfo = mock(MediaItemFormatInfo.ClientInfo::class.java)
        `when`(clientInfo.clientName).thenReturn("TVHTML5")
        `when`(clientInfo.clientVersion).thenReturn("test")
        `when`(clientInfo.osName).thenReturn("")
        `when`(clientInfo.osVersion).thenReturn("")
        `when`(formatInfo.clientInfo).thenReturn(clientInfo)
        `when`(formatInfo.lengthSeconds).thenReturn("60")
        `when`(formatInfo.videoId).thenReturn("Hf-CqpBeDs0")
        `when`(formatInfo.serverAbrStreamingUrl).thenReturn("https://media.example/videoplayback?n=1")
        `when`(formatInfo.videoPlaybackUstreamerConfig).thenReturn("Cg==")
        `when`(formatInfo.adaptiveFormats).thenReturn(emptyList())
        `when`(formatInfo.subtitles).thenReturn(emptyList())

        return formatInfo
    }
}
