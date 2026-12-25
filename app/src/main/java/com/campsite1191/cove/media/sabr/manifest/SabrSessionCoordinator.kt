package com.campsite1191.cove.media.sabr.manifest

import android.os.SystemClock
import android.util.Log
import com.campsite1191.cove.media.sabr.parser.SabrStream
import com.campsite1191.cove.media.sabr.protos.videostreaming.StreamerContext.ClientInfo
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * The session in use and how a new one comes: asked for by the server or for crawling requests (see SabrManifest's session
 * methods, which delegate here). Its state is guarded by the manifest's lock, as it was before this was split out.
 */
internal class SabrSessionCoordinator(
    private val lock: Any,
    private val videoId: String,
    private val clientInfo: ClientInfo,
    private val streams: () -> Collection<SabrStream>,
    private val isLive: () -> Boolean,
    private val swapIn: (SabrSession) -> Unit
) {
    private val lockLock = ReentrantLock()
    private var sessionRefresher: SabrManifest.SessionRefresher? = null

    /**
     * Of the session in use: the next one's is one more (see getSessionId)
     */
    private var sessionId = 0

    /**
     * When the session in use was swapped in (SystemClock#elapsedRealtime), -1 for the first one
     */
    private var sessionStartMs = -1L

    /**
     * How the session in use came, one of the SESSION_ constants (see describeRequest). A refusal 38-95 ms into a new session
     * (0CW972QK, H8ZP1GPV) didn't come again with sessions the app asked for in a burst of seeks on the emulator (2026-11-23): the
     * server's asks, with their reload token, were the difference left.
     */
    @Volatile
    private var sessionOrigin = SabrManifest.SESSION_FIRST

    /**
     * Of the session being asked for (see requestSessionRefresh)
     */
    private var pendingSessionOrigin: String? = null

    /**
     * When the new session being asked for was (SystemClock#elapsedRealtime), -1 for none
     */
    private var sessionRefreshStartMs = -1L

    /**
     * When the renewal under way for crawling requests was asked for (see requestSessionRenewal), -1 for none; when the last one was, -1
     * for none yet
     */
    private var sessionRenewalStartMs = -1L
    private var lastRenewalAskMs = -1L

    /**
     * A new session was asked for and not had, or didn't help: the next ask for one fails the stream, which the app reloads with the
     * video. Not after another one was swapped in (see refreshSession).
     */
    private var isSessionRefreshFailed = false

    fun updateRefresher(refresher: SabrManifest.SessionRefresher?) {
        sessionRefresher = refresher
    }

    /**
     * Of the session the requests are made with now: a request answered with an ask for a new one tells which it was made with (see
     * requestSessionRefresh)
     */
    val sessionIdValue: Int get() = sessionId

    /**
     * The server asked for the player response again (see ReloadPlayerResponse): it sends no media with this session. A new one is
     * asked for (see SabrManifest.SessionRefresher), and swapped in while the player plays what it buffered. Before, the player was failed and
     * the app reloaded the video with it: the playback stopped for about 3 s, and the audio output was closed and opened again
     * (SmartTube #6478, about 6 h into a long video).
     *
     * @param requestSessionId of the session the request was made with (see getSessionId)
     * @return whether the requests wait for the new session, or are made with one already in: false when there's no new one to
     * have here (no refresher, or one failed or didn't help), and the stream fails as before
     */
    fun requestSessionRefresh(requestSessionId: Int, reloadPlaybackToken: String?): Boolean {
        val refresher: SabrManifest.SessionRefresher
        val refreshedSessionId: Int

        (lockLock).withLock {
            if (requestSessionId != sessionId) {
                // Made with the session before: the next request has the new one
                return true
            }

            if (isSessionRefreshPending()) {
                return true // the other track asked for it
            }

            if (sessionRefresher == null || isSessionRefreshFailed) {
                return false
            }

            val nowMs = SystemClock.elapsedRealtime()

            // Not one renewed for crawling requests (see requestSessionRenewal): it was fetched with no reload token, which the server may
            // ask for in its own words, and its ask then isn't a sign a session it asked for didn't help
            if (sessionStartMs != -1L && SabrManifest.SESSION_RENEWED != sessionOrigin && nowMs - sessionStartMs < SabrManifest.MIN_SESSION_LIFETIME_MS) {
                Log.e(TAG, String.format("Asked for a new session %s ms after the last one: it didn't help", nowMs - sessionStartMs))
                isSessionRefreshFailed = true
                return false
            }

            Log.d(TAG, String.format("Asking for a new session of %s", videoId))
            sessionRefreshStartMs = nowMs
            pendingSessionOrigin = if (reloadPlaybackToken != null && !reloadPlaybackToken.isEmpty()) SabrManifest.SESSION_ASKED_WITH_TOKEN else SabrManifest.SESSION_ASKED
            refresher = requireNotNull(sessionRefresher)
            refreshedSessionId = sessionId
        }

        // Not holding the lock: the callback may come at once
        try {
            refresher.refresh(reloadPlaybackToken) { session -> onSessionRefreshed(refreshedSessionId, session) }
        } catch (e: RuntimeException) {
            Log.e(TAG, String.format("Session refresh failed to start: %s", e.message))
            onSessionRefreshed(refreshedSessionId, null)
        }

        (lockLock).withLock {
            return !isSessionRefreshFailed
        }
    }

    /**
     * A new session is asked for and not given yet (see requestSessionRefresh): the requests wait for it. One not given in
     * SabrManifest.SESSION_REFRESH_TIMEOUT_MS failed.
     */
    fun isSessionRefreshPending(): Boolean {
        if (sessionRefreshStartMs == -1L) {
            return false
        }

        if (SystemClock.elapsedRealtime() - sessionRefreshStartMs >= SabrManifest.SESSION_REFRESH_TIMEOUT_MS) {
            Log.e(TAG, String.format("No new session in %s ms", SabrManifest.SESSION_REFRESH_TIMEOUT_MS))
            sessionRefreshStartMs = -1
            isSessionRefreshFailed = true
            return false
        }

        return true
    }

    /**
     * @param refreshedSessionId of the session in use when the new one was asked for
     * @return whether the session was swapped in
     */
    private fun onSessionRefreshed(refreshedSessionId: Int, session: SabrSession?): Boolean = (lockLock).withLock {
        if (refreshedSessionId != sessionId || sessionRefreshStartMs == -1L) {
            Log.w(TAG, "A new session came after the ask for it timed out, or after another one was swapped in")
            return false
        }

        sessionRefreshStartMs = -1
        val rejection = if (session != null) getRejection(session) else "none came"

        if (rejection != null) {
            Log.e(TAG, String.format("No new session: %s", rejection))
            isSessionRefreshFailed = true
            return false
        }

        swapIn(requireNotNull(session))
        sessionOrigin = pendingSessionOrigin ?: SabrManifest.SESSION_ASKED

        return true
    }

    /**
     * The stream's requests crawl on host after host (see the app's CrawlCutDataSource): a new session is asked for before the buffer
     * runs out, and swapped in when it comes while the player plays what it buffered, as a server's ask's is (see requestSessionRefresh).
     * Unlike that one, the requests aren't held for it: this session still answers, slowly. KQTV8EAX #2: 4K60 at 48 Mbps for 3m32s, then
     * a video response crawled at 5.5 Mbps on server 1, the next host's at 1.85 Mbps, and the next one at 280 kbps for 29 s; the buffer
     * ran out, and the reload 26 s into the stall, on other servers, played at once. Once a session, not while a new one is asked for,
     * and not within SabrManifest.MIN_RENEWAL_INTERVAL_MS of the last ask.
     *
     * @param requestSessionId of the session the crawling request was made with (see getSessionId)
     * @return whether one was asked for
     */
    fun requestSessionRenewal(requestSessionId: Int): Boolean {
        val refresher: SabrManifest.SessionRefresher
        val renewedSessionId: Int

        (lockLock).withLock {
            val nowMs = SystemClock.elapsedRealtime()

            // Made with the session before (one came meanwhile), no refresher, or one asked for already
            if (requestSessionId != sessionId || sessionRefresher == null || isLive() || isSessionRefreshPending() ||
                (sessionRenewalStartMs != -1L && nowMs - sessionRenewalStartMs < SabrManifest.SESSION_REFRESH_TIMEOUT_MS)
            ) {
                return false
            }

            if (lastRenewalAskMs != -1L && nowMs - lastRenewalAskMs < SabrManifest.MIN_RENEWAL_INTERVAL_MS) {
                Log.d(TAG, String.format("Crawling again %s ms after the last renewal: not asked again", nowMs - lastRenewalAskMs))
                return false
            }

            Log.d(TAG, String.format("The requests of %s crawl on its hosts: asking for a new session", videoId))
            sessionRenewalStartMs = nowMs
            lastRenewalAskMs = nowMs
            refresher = requireNotNull(sessionRefresher)
            renewedSessionId = sessionId
        }

        // Not holding the lock: the callback may come at once
        try {
            refresher.refresh(null) { session -> onSessionRenewed(renewedSessionId, session) }
        } catch (e: RuntimeException) {
            Log.e(TAG, String.format("Session renewal failed to start: %s", e.message))
            onSessionRenewed(renewedSessionId, null)
            return false
        }

        return true
    }

    /**
     * @param renewedSessionId of the session in use when the renewal was asked for
     * @return whether the session was swapped in
     */
    private fun onSessionRenewed(renewedSessionId: Int, session: SabrSession?): Boolean = (lockLock).withLock {
        sessionRenewalStartMs = -1

        if (renewedSessionId != sessionId) {
            Log.w(TAG, "A renewed session came after another one was swapped in")
            return false
        }

        val rejection = if (session != null) getRejection(session) else "none came"

        if (rejection != null) {
            Log.e(TAG, String.format("No renewed session: %s", rejection))
            return false
        }

        swapIn(requireNotNull(session))
        sessionOrigin = SabrManifest.SESSION_RENEWED

        return true
    }

    /**
     * @return why the streams can't go on with the session, null when they can
     */
    private fun getRejection(session: SabrSession): String? {
        if (session.clientInfo.client_name != clientInfo.client_name) {
            return String.format("of the client %s, not %s", session.clientInfo.client_name, clientInfo.client_name)
        }

        for (sabrStream in streams()) {
            if (!sabrStream.acceptsUrl(session.serverAbrStreamingUrl)) {
                return "of another broadcast"
            }

            for (formatId in sabrStream.formatSelectorValue.formatIds) {
                if (!session.itags.contains(formatId.itag)) {
                    return String.format("without the format %s", formatId.itag)
                }
            }
        }

        return null
    }

    /**
     * How long ago the session in use was swapped in (see refreshSession), -1 for the stream's first one
     */
    val sessionAgeMsValue: Long get() = if (sessionStartMs == -1L) -1 else SystemClock.elapsedRealtime() - sessionStartMs

    /**
     * How the session in use came: first, server-asked (with a token or not), or refetched (see describeRequest)
     */
    val sessionOriginValue: String get() = sessionOrigin

    /**
     * A session was swapped in by refreshSession, which applied its fields to the streams.
     */
    fun onSessionSwappedIn() {
        (lockLock).withLock {
            sessionId++
            sessionStartMs = SystemClock.elapsedRealtime()
            // Asked for by the server, it's set after this (see onSessionRefreshed)
            sessionOrigin = SabrManifest.SESSION_REFETCHED
            // The requests waiting for a new session (see requestSessionRefresh) go on with this one: the one asked for is dropped when it
            // comes (see onSessionRefreshed)
            sessionRefreshStartMs = -1
            isSessionRefreshFailed = false
        }
    }

    private companion object {
        val TAG: String = SabrManifest::class.java.simpleName
    }
}
