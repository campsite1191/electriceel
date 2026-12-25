package com.campsite1191.cove.media.youtubeapi.app

import com.campsite1191.cove.media.googlecommon.common.helpers.ConnectionErrors
import com.campsite1191.cove.media.youtubeapi.app.potoken.PoTokenService
import com.campsite1191.cove.media.youtubeapi.app.potokenwebview.TvPoTokenProvider
import com.campsite1191.cove.media.youtubeapi.app.potokenwebview.WebPoTokenProvider
import com.campsite1191.cove.media.youtubeapi.app.potokenwebview.core.PoTokenResult
import com.campsite1191.cove.media.youtubeapi.app.potokenwebview.core.describePoTokenFailure
import com.campsite1191.cove.media.youtubeapi.app.potokenwebview.core.isNetworkFailure
import com.campsite1191.cove.media.youtubeapi.app.potokenwebview.misc.selectFactory
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.service.internal.FormatInfoWrapper
import com.campsite1191.cove.media.youtubeapi.service.internal.KeptTokens
import com.campsite1191.cove.media.youtubeapi.videoinfo.FetchStages
import java.util.concurrent.atomic.AtomicReference

/**
 * PoTokenType
 *
 * `CONTENT` A poToken generated from videoId.
 * Used in DASH/SABR requests (e.g. `pot` param).
 * Previously used in player requests.
 *
 * `SESSION` A poToken generated from visitorData.
 * Usage is unknown. Previously used in DASH/SABR requests (e.g. `pot` param).
 */
internal object PoTokenGate {
    /**
     * Why the TV poToken is made, in the detail of its stage (see getTvPotMakeReason)
     */
    const val MADE_NONE_YET = "none yet"
    const val MADE_EXPIRED = "expired"
    const val MADE_FAILED_BEFORE = "failed before"
    const val MADE_ACCOUNT_SWITCH = "account switch"
    const val MADE_VIDEO_FAILED = "video failed"
    const val MADE_RESET = "reset"

    /**
     * How a fetch's poToken was got, last in the detail of its stage (see getPoToken). The one in use isn't timed: a client's attempt
     * that needs one and has no stage of it sent the one in use.
     */
    const val TAKEN_MADE = "made"
    const val TAKEN_KEPT = "kept"
    const val TAKEN_REFRESHED = "refreshed"

    /**
     * Made by another call: e.g. the one started ahead of the fetch, or the warm-up's. Waited for, when its stage took time.
     */
    const val TAKEN_FROM_ANOTHER = "from another call"

    /**
     * The server rejected this run's TV token (see rejectPoToken): the request goes without one
     */
    const val TAKEN_REJECTED = "rejected"

    /**
     * None: "none: " and why (see describePoTokenFailure)
     */
    const val TAKEN_NONE = "none"

    /**
     * The video's fetch couldn't make one before: it isn't tried again for it
     */
    const val CAUSE_FAILED_FOR_VIDEO = "failed for this video"
    const val CAUSE_ANOTHER_FAILED = "another call's failed"

    /**
     * BotGuard couldn't reach its servers in the last attempts: the TV token isn't waited for (see TvPoTokenProvider#isCoolingDown)
     */
    const val CAUSE_CANT_CONNECT = "BotGuard can't connect"

    /**
     * A make failed on its network a while ago (see PoTokenBackoff): none is made till its backoff ends, the failure after it, e.g.
     * "backed off, TLS failed (www.google.com)"
     */
    const val CAUSE_BACKED_OFF = "backed off"
    private const val STAGE = "poToken"

    /**
     * Of each thread, the last poToken whose making failed on its connection (see timePoToken), till it's taken
     * (see takePoTokenConnectionFailure)
     */
    private val connectionFailure = ThreadLocal<Throwable>()
    private var webPoToken: PoTokenResult? = null

    /**
     * Set by the poToken made ahead of a fetch's request too, on its own thread (see isPoTokenToMake)
     */
    @Volatile
    private var tvPoToken: PoTokenResult? = null
    private var cacheResetTimeMs: Long = -1
    private var tvCacheResetTimeMs: Long = -1
    private const val CACHE_RESET_TIME_MS = 60_000

    /**
     * The server rejected the TV poToken (see rejectPoToken): the TV client goes on without one till the app restarts
     */
    @Volatile
    private var tvPotRejected = false

    /**
     * The video whose fetch the TV poToken couldn't be made for: the fetch doesn't try again (e.g. for the decipher after the request),
     * the next video's does
     */
    @Volatile
    private var tvPotFailedVideoId: String? = null

    /**
     * Why there's no TV poToken, when it's for another reason than none being made yet
     */
    @Volatile
    private var tvPotMissingReason: String? = null
    private val tvBackoff = PoTokenBackoff()
    private val webBackoff = PoTokenBackoff()

    /**
     * A make that failed on its connection, not told to the app yet (see takeNetworkFailure)
     */
    private val networkFailureToTell = AtomicReference<String?>()

    init {
        WebPoTokenProvider.poTokenFactory = selectFactory()
    }

    private fun getWebContentPoToken(videoId: String): String? {
        if (webPoToken?.videoId == videoId && !WebPoTokenProvider.isPotExpired()) {
            return webPoToken?.playerRequestPoToken
        }

        webPoToken = makeWebPoToken(videoId)

        return webPoToken?.playerRequestPoToken
    }

    private val webSessionPoToken: String? get() = if (WebPoTokenProvider.isPotSupported()) {
        if (webPoToken == null) {
            webPoToken = makeWebPoToken("")
        }
        webPoToken?.streamingDataPoToken
    } else {
        null
    }

    /**
     * While a make that failed on its network backs off (see PoTokenBackoff), what it failed with is thrown again at once: the web
     * clients can't stream without theirs, so the client's attempt fails as the make did (another client is asked, see
     * VideoInfoService#isOwnConnectionFailure), without the make's wait.
     *
     * @param videoId empty for the session's
     */
    private fun makeWebPoToken(videoId: String): PoTokenResult? {
        if (!WebPoTokenProvider.isPotSupported()) {
            return null
        }

        webBackoff.errorIfOn()?.let { throw it }

        try {
            return WebPoTokenProvider.getPoToken(videoId)?.also { webBackoff.onMade() }
        } catch (e: RuntimeException) {
            onMakeFailed(webBackoff, e)
            throw e
        }
    }

    /**
     * One that failed on its network backs off (see PoTokenBackoff), and one that couldn't connect is told to the app (see
     * takeNetworkFailure)
     */
    internal fun onMakeFailed(backoff: PoTokenBackoff, error: Throwable) {
        if (!isNetworkFailure(error)) {
            return
        }

        val cause = describePoTokenFailure(error)
        backoff.onFailed(cause, error)

        if (ConnectionErrors.isConnectionError(error)) {
            networkFailureToTell.set(cause)
        }
    }

    private fun backedOff(backoff: PoTokenBackoff): String = none("$CAUSE_BACKED_OFF, ${backoff.cause}")

    /**
     * The one the client's last call took, valid: nothing is made (see isTvPotMissing, getWebContentPoToken)
     */
    private fun isPoTokenInUse(client: AppClient, videoId: String?): Boolean = when {
        client.isWebPotRequired -> if (videoId != null) {
            webPoToken?.videoId == videoId && !WebPoTokenProvider.isPotExpired()
        } else {
            WebPoTokenProvider.isPotSupported() && webPoToken != null
        }

        client.isTvPotRequired -> !isTvPotMissing()

        else -> false
    }

    /**
     * The living room (TV) client uses its own BotGuard config (request key and challenge from tv_config)
     *
     * @param videoId of the fetch that wants it, null for none (e.g. the warm-up)
     * @return the token, and how it was got (see the TAKEN_ constants)
     */
    private fun getTvPoToken(videoId: String?): Pair<String?, String> {
        // The TV poToken is a session one (not bound to the video id). Missing when the fetch asked, another call took one meanwhile.
        if (!isTvPotMissing()) {
            return tvPoToken?.playerRequestPoToken to TAKEN_FROM_ANOTHER
        }

        if (videoId != null && videoId == tvPotFailedVideoId) {
            return null to none(CAUSE_FAILED_FOR_VIDEO)
        }

        if (tvBackoff.isOn()) {
            return null to backedOff(tvBackoff)
        }

        val taken = TvPoTokenProvider.poToken
        val poToken = taken.result
        tvPoToken = poToken
        tvPotFailedVideoId = if (poToken == null) videoId else null
        tvPotMissingReason = if (poToken == null) MADE_FAILED_BEFORE else null

        if (poToken != null) {
            tvBackoff.onMade()
        } else {
            // Another call's that failed (WAITED) backed off already
            taken.error?.let { onMakeFailed(tvBackoff, it) }
        }

        return poToken?.playerRequestPoToken to describeTaken(taken)
    }

    internal fun describeTaken(taken: TvPoTokenProvider.Taken): String = when (taken.source) {
        TvPoTokenProvider.Source.MADE -> TAKEN_MADE
        TvPoTokenProvider.Source.KEPT -> TAKEN_KEPT
        TvPoTokenProvider.Source.REFRESHED -> TAKEN_REFRESHED
        TvPoTokenProvider.Source.VALID -> TAKEN_FROM_ANOTHER
        TvPoTokenProvider.Source.WAITED -> if (taken.result != null) TAKEN_FROM_ANOTHER else none(CAUSE_ANOTHER_FAILED)
        TvPoTokenProvider.Source.NONE -> none(taken.cause)
    }

    private fun none(cause: String?): String = if (cause != null) "$TAKEN_NONE: $cause" else TAKEN_NONE

    /**
     * A stage of the fetch open on this thread, its detail ended with how the token was got
     *
     * @param isBackedOff a failure is the one a make failed with a while ago, thrown again (see makeWebPoToken)
     */
    private fun timePoToken(detail: String?, isBackedOff: Boolean = false, take: () -> Pair<String?, String>): String? {
        val span = FetchStages.begin(STAGE)
        var endDetail: String? = null

        try {
            val (poToken, how) = take()
            endDetail = if (detail != null) "$detail, $how" else how
            return poToken
        } catch (e: RuntimeException) {
            // A BotGuard request that couldn't connect says so, e.g. "refused" (see PoTokenWebView#keepInitError), with its host when
            // the exception names it: "TLS failed (www.google.com)"
            val failure = ConnectionErrors.describeWithHost(e) ?: e.javaClass.simpleName
            endDetail = if (isBackedOff) "$CAUSE_BACKED_OFF, $failure" else failure

            // Kept for the fetch: only a web client's own poToken couldn't connect (see VideoInfoService#WebPoTokenFailure)
            if (ConnectionErrors.describe(e) != null) {
                connectionFailure.set(e)
            }

            throw e
        } finally {
            span.end(endDetail)
        }
    }

    /**
     * The last poToken whose making failed on its connection on this thread (see timePoToken), taken once, null for none: a client's
     * attempt that threw it tells its own poToken's failure from its request's (see VideoInfoService#firstInfoWith)
     */
    fun takePoTokenConnectionFailure(): Throwable? {
        val failure = connectionFailure.get()
        connectionFailure.remove()

        return failure
    }

    /**
     * Should be passed to the player request: tvAppInfo.livingRoomPoTokenId
     */
    fun getLivingRoomPoTokenId(client: AppClient): String? = if (client.isTvPotRequired && !tvPotRejected) TvPoTokenProvider.livingRoomPoTokenId else null

    /**
     * Timed as a stage of the fetch open on this thread (see FetchStages), its detail the client, why the TV one is made, and how it
     * was got (see the TAKEN_ constants). The one in use isn't timed.
     */
    fun getPoToken(client: AppClient, videoId: String? = null): String? {
        releaseOtherProviders(client)
        return when {
            client.isWebPotRequired -> {
                val take = { if (videoId != null) getWebContentPoToken(videoId) else webSessionPoToken }

                if (isPoTokenInUse(client, videoId)) {
                    take()
                } else {
                    timePoToken(client.name, webBackoff.isOn()) {
                        take().let { it to if (it != null) TAKEN_MADE else none(WebPoTokenProvider.unsupportedCause) }
                    }
                }
            }

            client.isTvPotRequired -> when {
                tvPotRejected -> {
                    FetchStages.mark(STAGE, "${client.name}, $TAKEN_REJECTED")
                    null
                }

                isPoTokenInUse(client, videoId) -> tvPoToken?.playerRequestPoToken

                // The request goes without one at once, as it would after waiting for an attempt that fails (EV8S1ENN: 52 of 52 fetches
                // waited 0.61-20 s for one, and requested without it)
                TvPoTokenProvider.isCoolingDown() -> {
                    FetchStages.mark(STAGE, "${client.name}, ${none(describeCooldown())}")
                    null
                }

                else -> timePoToken(FormatInfoWrapper.warmUpDetail(FormatInfoWrapper.WARM_UP_POTOKEN, getTvPotDetail(client))) {
                    getTvPoToken(videoId)
                }
            }

            else -> null
        }
    }

    /**
     * E.g. "BotGuard can't connect (TLS failed, interpreter www.google.com)"
     */
    private fun describeCooldown(): String = TvPoTokenProvider.cooldownCause?.let { "$CAUSE_CANT_CONNECT ($it)" } ?: CAUSE_CANT_CONNECT

    private fun getTvPotDetail(client: AppClient): String {
        val reason = if (WebPoTokenProvider.isWebViewSupported()) tvPotMakeReason else null

        return if (reason != null) "${client.name}, $reason" else client.name
    }

    /**
     * Why the TV poToken is to be made: a start waits for that. Null when there's one to take.
     */
    internal val tvPotMakeReason: String? get() {
        if (TvPoTokenProvider.currentResult() != null) {
            return null
        }

        return if (tvPoToken != null) MADE_EXPIRED else tvPotMissingReason ?: MADE_NONE_YET
    }

    /**
     * The client's poToken would be made for the video (see getPoToken), and isn't bound to it: it can be made ahead of the request. Not
     * while a make that failed on its network backs off (see PoTokenBackoff), nor while BotGuard can't connect (see
     * TvPoTokenProvider#isCoolingDown): none is made then.
     */
    fun isPoTokenToMake(client: AppClient, videoId: String?): Boolean = client.isTvPotRequired && !tvPotRejected && !TvPoTokenProvider.isCoolingDown() && WebPoTokenProvider.isWebViewSupported() &&
        isTvPotMissing() && (videoId == null || videoId != tvPotFailedVideoId) && !tvBackoff.isOn()

    /**
     * A fetch would wait for it being made: not when one kept by a run before is taken, nor while a make that failed on its network
     * backs off (see PoTokenBackoff) or BotGuard can't connect (see TvPoTokenProvider#isCoolingDown), when the app's fetch at the
     * click and its prefetch of the next video wait for nothing (EV8S1ENN: the fetch began only once the player screen was up,
     * +181-530 ms on every start). Asked on the main thread: whether the WebView is supported is asked last, the first time loads it.
     */
    fun isPoTokenToWaitFor(client: AppClient): Boolean = client.isTvPotRequired && !tvPotRejected && !TvPoTokenProvider.isCoolingDown() && isTvPotMissing() &&
        TvPoTokenProvider.currentResult() == null && !TvPoTokenProvider.hasKeptToTake() && !tvBackoff.isOn() &&
        WebPoTokenProvider.isWebViewSupported()

    /**
     * The TV poToken's make can't connect: BotGuard's cooldown (see TvPoTokenProvider#isCoolingDown), or a backoff for a failure of its
     * connection that isn't a timeout (refused, unreachable, TLS failed, a name not resolved, see PoTokenBackoff). Made again at once, it
     * fails the same way: 7R8WXK5J #1, the warm-up's BotGuard request to www.google.com refused 4-5 s before the fix made it again. A
     * timeout may be the box's, busy after its start, and a make again went through (JP3QJBR5 #1: "backed off, timeout").
     */
    fun isTvMakeUnreachable(): Boolean {
        if (TvPoTokenProvider.isCoolingDown()) {
            return true
        }

        val description = ConnectionErrors.describe(tvBackoff.errorIfOn() ?: return false)

        return description != null && description != ConnectionErrors.TIMED_OUT
    }

    /**
     * A poToken make that couldn't connect since this was last asked, e.g. "TLS failed (www.google.com)": it isn't made again for a
     * while (see PoTokenBackoff). Null for none.
     */
    fun takeNetworkFailure(): String? = networkFailureToTell.getAndSet(null)

    /**
     * Or made again in the background (see refreshPoToken): the new one is taken
     */
    internal fun isTvPotMissing() = tvPoToken == null || TvPoTokenProvider.isPotExpired() || tvPoToken !== TvPoTokenProvider.currentResult()

    /**
     * The TV poToken in use expires soon: it's made again in the background while it's still used (see refreshPoToken)
     */
    fun isPoTokenToRefresh(client: AppClient): Boolean = client.isTvPotRequired && !tvPotRejected && WebPoTokenProvider.isWebViewSupported() && tvPoToken != null &&
        TvPoTokenProvider.isPotExpiring()

    /**
     * BotGuard couldn't connect, and the cooldown's time is up: the TV poToken is made in the background, as a refresh is (see
     * TvPoTokenProvider#retryAfterCooldown)
     */
    fun isPoTokenToRetry(client: AppClient): Boolean = client.isTvPotRequired && !tvPotRejected && TvPoTokenProvider.isCooldownRetryDue() && WebPoTokenProvider.isWebViewSupported()

    /**
     * The TV poToken that expires soon is made again, while it's still used: the fetch that would wait for it after it expired then
     * doesn't. Or the one BotGuard couldn't connect for is made after the cooldown (see isPoTokenToRetry). Takes the time of making
     * one: not on the main thread.
     *
     * @param whenIdle runs the swap to the new one when no fetch runs
     */
    fun refreshPoToken(client: AppClient, whenIdle: (() -> Unit) -> Unit) {
        if (isPoTokenToRefresh(client)) {
            TvPoTokenProvider.refreshPoToken(whenIdle)
        } else if (isPoTokenToRetry(client)) {
            TvPoTokenProvider.retryAfterCooldown(whenIdle)
        }
    }

    /**
     * The SABR server rejected the client's poToken (attestation required): e.g. the WebView's BotGuard makes tokens it won't take.
     * Till the app restarts, the TV client goes on without one and without the living room token id, like before it had any.
     *
     * @return false when the client has no poToken to go on without (a web one is required, the TV one was rejected before)
     */
    fun rejectPoToken(client: AppClient): Boolean {
        if (!client.isTvPotRequired || tvPotRejected) {
            return false
        }

        tvPotRejected = true
        tvPoToken = null
        KeptTokens.clearTvPoToken()
        TvPoTokenProvider.reset()

        return true
    }

    fun getColdStartPoToken(client: AppClient, videoId: String): String? = if (client.isWebPotRequired) PoTokenService.generateColdStartToken(videoId) else null

    fun getVisitorData(client: AppClient): String? = when {
        client.isWebPotRequired -> webPoToken?.visitorData
        client.isTvPotRequired -> if (tvPotRejected) null else tvPoToken?.visitorData
        else -> null
    }

    fun isPotSupported() = WebPoTokenProvider.isPotSupported()

    fun isPotExpired(client: AppClient): Boolean = when {
        client.isWebPotRequired -> WebPoTokenProvider.isPotExpired()
        client.isTvPotRequired -> !tvPotRejected && TvPoTokenProvider.isPotExpired()
        else -> false
    }

    /**
     * After the client's video failed: its poToken may be why, so the next run doesn't take it either
     */
    fun resetCache(client: AppClient): Boolean = when {
        client.isWebPotRequired -> resetWebCache()
        client.isTvPotRequired -> !tvPotRejected && resetTvCache(MADE_VIDEO_FAILED).also { if (it) KeptTokens.clearTvPoToken() }
        else -> false
    }

    /**
     * @param reason why the TV poToken is made after this, see getTvPotMakeReason
     */
    fun resetCache(reason: String) {
        resetWebCache()
        resetTvCache(reason)
    }

    private fun resetWebCache(): Boolean {
        val currentTimeMs = System.currentTimeMillis()
        if (currentTimeMs < cacheResetTimeMs) {
            return false
        }

        if (WebPoTokenProvider.isPotSupported()) {
            webPoToken = null
            WebPoTokenProvider.reset()
        }

        cacheResetTimeMs = currentTimeMs + CACHE_RESET_TIME_MS

        return true
    }

    private fun resetTvCache(reason: String): Boolean {
        val currentTimeMs = System.currentTimeMillis()
        if (currentTimeMs < tvCacheResetTimeMs) {
            return false
        }

        tvPoToken = null
        tvPotFailedVideoId = null
        tvPotMissingReason = reason
        TvPoTokenProvider.reset()

        tvCacheResetTimeMs = currentTimeMs + CACHE_RESET_TIME_MS

        return true
    }

    /**
     * The WEB poToken's generator, a WebView kept for the token of each video, isn't used by the TV client. The TV one has none to
     * release: it's closed once its token is made (see TvPoTokenProvider#closeMinted). In the background: the TV fetch isn't held up by
     * the web token's lock or the main thread (see WebPoTokenProvider#releaseInBackground).
     */
    private fun releaseOtherProviders(client: AppClient) {
        if (client.isTvPotRequired) {
            WebPoTokenProvider.releaseInBackground()
        }
    }
}
