package com.campsite1191.cove.media.youtubeapi.videoinfo

import android.os.SystemClock
import android.text.TextUtils
import android.util.Log
import androidx.annotation.VisibleForTesting
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.googlecommon.common.helpers.ConnectionErrors
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.youtubeapi.app.AppService
import com.campsite1191.cove.media.youtubeapi.app.PoTokenGate
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeRequest
import com.campsite1191.cove.media.youtubeapi.innertube.initialresponse.InitialResponseService
import com.campsite1191.cove.media.youtubeapi.innertube.ytcfg.YtCfgService
import com.campsite1191.cove.media.youtubeapi.service.internal.FormatInfoWrapper
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.media.youtubeapi.videoinfo.ClientAttempts.Attempt
import com.campsite1191.cove.media.youtubeapi.videoinfo.VideoInfoServiceBase
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.CaptionTrack
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.EndScreenElement
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.TranslationLanguage
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoInfo
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoInfoHls
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoInfoReel
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.prefs.GlobalPreferences
import java.net.ConnectException
import java.util.concurrent.Callable
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import okhttp3.MediaType
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.Response
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

class VideoInfoService private constructor() : VideoInfoServiceBase() {
    private val videoInfoApi: VideoInfoApi

    init {
        videoInfoApi = RetrofitHelper.create(VideoInfoApi::class.java)
    }

    private var actualInfoType: AppClient? = null
    private var nextInfoType: AppClient? = null

    /**
     * Of one video, the client its formats are asked of first (see pickClient), null for none. Picked on the main thread, read by the
     * fetch.
     */
    @Volatile
    private var pickedClient: PickedClient? = null
    private var useAuth = false

    /**
     * Off (e.g. Child mode): the videos are fetched without the account, see ServiceManager#allowRestrictedVideos
     */
    @Volatile
    private var isRestrictedVideosAllowedValue = true

    /**
     * The languages that subtitles translate to: the ones kept by a run before, till this run's check gets them (see
     * checkTranslationLanguages)
     */
    @Volatile
    private var cachedTranslationLanguages: List<TranslationLanguage>? = null

    /**
     * This run's check of the languages got them
     */
    @Volatile
    private var areTranslationLanguagesChecked = false

    /**
     * The check running, one at a time
     */
    private var translationLanguagesCheck: FutureTask<Void>? = null
    private val translationLanguagesLock = ReentrantLock()
    private var isUnplayableValue = false

    /**
     * Of the resets of the client (see resetInfoTypeToDefault): a state taken before one isn't put back (see setFetchState). A reset
     * runs on any thread (e.g. the settings', an account switch), the state is put back on a fetch's: both under mFetchStateLock.
     */
    private var infoTypeResets = 0
    private val fetchStateLock = ReentrantLock()

    /**
     * Of the first client's refusals (see LOGIN_REFUSALS_TO_SKIP): the fetches of the next video run on other threads
     */
    private val loginSkipLock = ReentrantLock()
    private var loginRefusals = 0
    private var loginSkipClient: AppClient? = null
    private var loginSkipUntilMs = 0L

    /**
     * Of each client at the bot check (see noteBotChecks), till when it's asked after the others, elapsed realtime. The fetches of the
     * next video run on other threads: guarded by itself.
     */
    private val botChecks: MutableMap<AppClient, Long> = HashMap()
    private val botChecksLock = ReentrantLock()

    /**
     * Of each client at the attestation wall (see onAttestationWall), till when it's asked last, on the device's clock: read from the
     * data kept by the runs before once, null till then
     */
    private var wallsValue: MutableMap<AppClient, Long>? = null
    private val wallLock = ReentrantLock()

    /**
     * Of the last video info request on the thread, 0 when it got no response (see firstInfoWith). Per thread: the history's
     * auth info (see getAuthVideoInfo) is fetched while the next video's formats are.
     */
    private val lastResponseCode = ThreadLocal<Int>()

    /**
     * Of the last video info request on the thread that the server answered with an error: how (see #describeErrorAnswer), null for
     * none
     */
    private val lastErrorAnswer = ThreadLocal<String>()

    fun getVideoInfo(videoId: String?, clickTrackingParams: String?): VideoInfo? {
        if (videoId == null) {
            return null
        }

        AppService.instance.resetClientPlaybackNonce() // history fix: unique value per each video info

        useAuth = isRestrictedVideosAllowedValue

        val result = firstPlayable(videoId, clickTrackingParams)

        if (result == null) {
            Log.e(TAG, String.format("Can't get video info. videoId: %s", videoId))
            return null
        }

        // Its streams' server looked up now, while the fetch deciphers and fixes (see FormatInfoWrapper#resolveHostAhead). Its URL got
        // on this thread: the URL holders aren't for two at once.
        if (!result.isUnplayable()) {
            FormatInfoWrapper.resolveHostAhead(getStreamUrl(result))
        }

        applyFixesIfNeeded(result, videoId, clickTrackingParams)

        transformFormats(result)

        applyLiveStartFix(result, videoId, clickTrackingParams)

        persistRecentTypeIfNeeded(result)

        isUnplayableValue = result.isUnplayable()

        return result
    }

    fun getAuthVideoInfo(videoId: String?, clickTrackingParams: String?): VideoInfo? {
        if (videoId == null) {
            return null
        }

        // Only the TV client supports auth features. Not through mUseAuth: a fetch running meanwhile reads it (e.g. Child mode's, which
        // goes without the account, see allowRestrictedVideos)
        val videoInfoQuery = VideoInfoApiHelper.getVideoInfoQuery(TV_CLIENT, videoId, clickTrackingParams)
        val result = getVideoInfo(TV_CLIENT, videoInfoQuery, true)

        if (result != null) {
            result.updateClient(TV_CLIENT)
        }

        return result
    }

    private fun firstPlayable(videoId: String, clickTrackingParams: String?): VideoInfo? {
        // Of each client asked, its answer (null for none, e.g. its request failed)
        val answers = HashMap<AppClient, VideoInfo?>()
        // Of both rounds: the web poToken that couldn't connect isn't made again for the clients after it
        val webPoTokenFailure = WebPoTokenFailure()
        // A live stream with nothing to play it from is skipped for the next client's, which may have it
        val result = firstInfoWith(
            videoId,
            clickTrackingParams,
            { info -> !info.isUnplayable() && !info.hasNoLiveMedia() },
            answers,
            webPoTokenFailure
        )

        // A members' video the account can't watch, or one the TV clients said is gone or refused for the viewer's age: no other client
        // plays it (see isMembersOnlyAnswer, isGoneOnTvClients, isAgeGatedOnTvClients)
        if (result != null || hasMembersOnlyAnswer(answers) || isGoneOnTvClients(videoInfoTypes, answers) ||
            isAgeGatedOnTvClients(videoInfoTypes, answers)
        ) {
            return result
        }

        // No client has it: its answer still is one, the player tries again later (see VideoLoaderController#processFormatInfo). Of the
        // answers given already: a client is asked again only when it gave none. A video no client plays (e.g. members-only) was asked
        // of every client a second time, which took as long again.
        return firstInfoWith(
            videoId,
            clickTrackingParams,
            { info -> info.regularFormats != null || (!info.isUnplayable() && info.hasNoLiveMedia()) },
            answers,
            webPoTokenFailure
        )
    }

    /**
     * Of a fetch (see firstPlayable): the web poToken whose making failed on its connection, null for none. WEB's poToken couldn't reach
     * BotGuard's script at www.google.com from a CN network that reached youtube.com, and that ended the fetch at WEB, after four clients
     * had answered the video was blocked in the user's country: the app showed a stack trace for 6 opens of it instead of that reason,
     * and IOS and ANDROID_VR were never asked (N888ND4C #25-#36). The clients after it that need one make it with the same BotGuard, and
     * would wait as long for the same failure (WEB's took 0.76-2.07 s): they aren't asked.
     */
    private class WebPoTokenFailure {
        var error: RuntimeException? = null

        /**
         * The clients told it in this fetch's attempts already: the second round doesn't add another attempt for them
         */
        val clients = HashSet<AppClient>()
    }

    // The answer of a client that sent the account (see AppClient#isAuthSupported), or would have, says only the channel's members
    // watch the video: the account isn't one, or there's none. The other clients don't send it, so none plays it. Asking all of them
    // took ten requests, twenty with the second pass.

    // The TV clients of the order (TV, TV_SAMSUNG, VISIONOS, TV_DOWNGRADED) were all asked, and each said the video is gone (status
    // ERROR, e.g. removed, or an ID of no video): no other client plays it. In the 1,432 starts of the submissions analyzed to
    // 2026-11-23, no client played a video after one of them had said so. Not WEB_EMBED's ERROR: it says that of a video that can't be
    // embedded, which WEB_SAFARI and IOS played (97MSK8B6, H8ZP1GPV). Asking the others too took 7-9 s, WEB's poToken 4.9-5.7 s of it
    // (4Z0TV6X2 #1, #2). None of them in the order: the others are asked as before.<br></br>
    // One that doesn't send the account (VISIONOS, see AppClient#isAuthSupported) asking for a sign-in, not for the viewer's age,
    // doesn't say otherwise: a private video is refused so to a client with no account. YYPVQBK7 #1: TV, TV_SAMSUNG and TV_DOWNGRADED
    // said "This video is private", VISIONOS "Please sign in", and the fetch asked all 11 clients for 4.7 s, 3.4 s of it WEB's poToken.
    // At least one of them said it's gone.
    //
    // @param answers of the clients asked, null for one whose request got none

    // The TV clients of the order (see isGoneOnTvClients) were all asked, and each refused the video for the viewer's age (see
    // VideoInfo#isAgeGated): the account isn't old enough to watch it, or isn't verified, and the clients after them refuse it the same
    // way, those that send it (WEB) and those that don't (they ask for a sign-in). 38SJBX4C #2: TV, TV_SAMSUNG and TV_DOWNGRADED said
    // "Sign in to your primary account to confirm your age", and the fetch asked all 11 clients, each refusing it for the age, in 4.0 s,
    // WEB's poToken 2.8 s of it. None of them in the order: the others are asked as before.
    //
    // @param answers of the clients asked, null for one whose request got none

    /**
     * Its request takes the web poToken (see VideoInfoApiHelper, PoTokenGate#getPoToken): INITIAL's doesn't (see getVideoInfo)
     */

    private fun interface InfoTester {
        fun test(info: VideoInfo): Boolean
    }

    // The nonce its request went with is kept with a client's answer: each client asked has its own (see firstInfoWith), and the
    // playback's is the one of the answer played (see usePlaybackNonceOf).
    //
    // @param answer null for none

    // An answer got before the last request is the one played (see firstPlayable's second round): the playback's nonce is its
    // request's again. The history goes with the nonce of the player request (see TrackingService#updateWatchTime): with another
    // client's, the video's wouldn't.

    /**
     * @param answers of the clients asked before (see firstPlayable): one given is tested, not asked for again. Those asked now are
     *                added.
     * @param webPoTokenFailure of the fetch's rounds (see WebPoTokenFailure)
     */
    private fun firstInfoWith(
        videoId: String,
        clickTrackingParams: String?,
        infoTester: InfoTester,
        answers: MutableMap<AppClient, VideoInfo?>,
        webPoTokenFailure: WebPoTokenFailure
    ): VideoInfo? {
        val types = videoInfoTypes
        // val beginType = getDefaultClient()
        val beginType = getFirstClient(videoId, types)

        for (type in getAskOrder(videoId, types, beginType)) {
            val answer = answers[type]

            if (answer != null) {
                if (infoTester.test(answer)) {
                    // Which one is played, as when it was asked again
                    ClientAttempts.record(videoId, toAttempt(type, answer, true))
                    // The clients asked after it had nonces of their own
                    usePlaybackNonceOf(answer)
                    return answer
                }

                continue
            }

            if (webPoTokenFailure.error != null && isWebPoTokenClient(type)) {
                // Its attempt is the same failure, without the wait (see WebPoTokenFailure)
                if (webPoTokenFailure.clients.add(type)) {
                    val attempt = Attempt.exception(type.name, requireNotNull(webPoTokenFailure.error))
                    ClientAttempts.record(videoId, attempt)
                    FetchStages.mark(type.name + " attempt", attempt.describe() + ", " + WEB_POTOKEN_FAILED_BEFORE)
                }

                continue
            }

            lastResponseCode.set(0)
            lastErrorAnswer.remove()
            // Of a request before (e.g. another client's): this attempt's is its own
            RetrofitHelper.takeConnectException()
            PoTokenGate.takePoTokenConnectionFailure()
            val span = FetchStages.begin(type.name + " attempt")
            val result: VideoInfo?

            // Its own playback nonce, as each client has for a playback: the one before's was sent with this one's request too, two
            // clients naming one playback
            AppService.instance.resetClientPlaybackNonce()

            try {
                result = ClientAttempts.recordException(videoId, type.name) {
                    getVideoInfoWithRentFix(type, videoId, clickTrackingParams)
                }
            } catch (e: RuntimeException) {
                // One that couldn't connect says so, e.g. "exception: refused", as its attempt does (see Attempt#describe): its class
                // alone (IllegalStateException) said nothing of why
                val connectionError = ConnectionErrors.describe(e)
                span.end(if (connectionError != null) ClientAttempts.RESULT_EXCEPTION + ": " + connectionError else e.javaClass.simpleName)

                // Only the client's own poToken couldn't connect, not its request: the client's failure, not the network's. The order
                // goes on, its attempt recorded as an exception as before, and a fetch that no client gives formats for ends with the
                // others' answers, e.g. why the video is blocked (see WebPoTokenFailure).
                if (connectionError != null && PoTokenGate.takePoTokenConnectionFailure() === e && isWebPoTokenClient(type)) {
                    Log.e(TAG, String.format("%s's poToken couldn't connect (%s): the next client is asked", type, connectionError))
                    webPoTokenFailure.error = e
                    webPoTokenFailure.clients.add(type)
                    continue
                }

                if (!isOwnConnectionFailure(e, answers)) {
                    throw e
                }

                // It's asked again by the second pass, as one that got no answer
                Log.e(TAG, String.format("%s couldn't connect (%s): asking the next client", type, connectionError))
                continue
            }

            keepPlaybackNonce(result)
            answers[type] = result
            val accepted = result != null && infoTester.test(result)
            val attempt = toAttempt(type, result, accepted)

            ClientAttempts.record(videoId, attempt)
            span.end(attempt.describe())

            if (accepted) {
                noteAnswers(videoId, type, types[0], isRefusal(answers[types[0]]))

                if (result != null && !result.isUnplayable()) {
                    noteBotChecks(answers, type)
                }

                return result
            }

            if (isMembersOnlyAnswer(result) || isGoneOnTvClients(types, answers) || isAgeGatedOnTvClients(types, answers)) {
                return null
            }
        }

        return null
    }

    // A client's attempt failed on its connection after another client answered this fetch: YouTube is reached, the failure is the
    // client's own (e.g. its poToken's request to another host), and the next client is asked. N888ND4C #25-#36: TV, TV_SAMSUNG,
    // VISIONOS and TV_DOWNGRADED said the video is blocked in the country, WEB's poToken failed TLS to www.google.com, and the clients
    // after it (GEO among them) were never asked: the app waited for a network that was there, and reloaded every 2-30 s. With no answer
    // yet, the network may be down: the fetch fails with it, as before, not asking every client in turn.
    //
    // @param answers of the clients asked, null for one whose request got none

    /**
     * The order's clients from the one asked first round to the one before it, those at the attestation wall (see onAttestationWall)
     * or the bot check (see noteBotChecks) last. Not the one picked for the video: it's asked first as it was picked.
     */
    @VisibleForTesting
    fun getAskOrder(videoId: String?, types: Array<AppClient>, beginType: AppClient): List<AppClient> {
        val result = ArrayList<AppClient>()
        val walled = ArrayList<AppClient>()
        val picked = getPickedClient(videoId)
        var type = beginType

        // Bounded: a first one not of the order (e.g. the order changed since) is never come round to again, the order's all follow it
        for (i in 0..types.size) {
            (if (type != picked && (isAtAttestationWall(type) || isAtBotCheck(type))) walled else result).add(type)
            type = requireNotNull(Helpers.getNextValue(types, type))

            if (type == beginType) {
                break
            }
        }

        result.addAll(walled)

        return result
    }

    /**
     * The client's SABR stream held back the media pending its poToken's attestation, past its grace period (the app switched the client,
     * see ErrorFixerController#applyAttestationWallSwitch in the app): it's asked after the order's others for WALL_SKIP_MS, in this run
     * and the ones after it. The DuneHD (WebView 83: 0VE934JH #1, EZTWPPQ3 #1, 5VDGKNSN #1) never got WEB's attestation, and each open
     * began at the user's WEB_EMBED and WEB again: a 13.6 s start of WEB_EMBED's poToken (3.3-3.6 s, for "Видео недоступно"), two server
     * backoffs of WEB's (4.8 s each), its wall a minute in, then TV.
     */
    fun onAttestationWall(client: AppClient) {
        (wallLock).withLock {
            val walls = wallsProp
            walls[client] = System.currentTimeMillis() + WALL_SKIP_MS

            if (GlobalPreferencesEntryPoint.isInitialized()) {
                VideoInfoServiceBase.dataProp.updateAttestationWalls(writeWalls(walls))
            }
        }
    }

    /**
     * A video played on a client after others had asked for a sign-in, not for the viewer's age (see isBotCheck): those refuse the
     * session, not the video ("Sign in to confirm you're not a bot"), and are asked after the order's others for BOT_CHECK_SKIP_MS (see
     * getAskOrder). The one that played isn't at the bot check any more. N888ND4C #9-#15: TV_SAMSUNG's streams answered 403, the app
     * moved each video to VISIONOS, the next client, which asked for a sign-in every time, 140-270 ms, and TV_DOWNGRADED played.
     *
     * @param answers of the clients asked for the video, null for one whose request got none
     */
    @VisibleForTesting
    fun noteBotChecks(answers: Map<AppClient, VideoInfo?>, played: AppClient) {
        val untilMs = SystemClock.elapsedRealtime() + BOT_CHECK_SKIP_MS

        (botChecksLock).withLock {
            botChecks.remove(played)

            for ((client, answer) in answers) {
                if (client != played && isBotCheck(answer)) {
                    Log.d(TAG, String.format("%s is at the bot check: asked after the others for %s min", client, BOT_CHECK_SKIP_MS / 60_000))
                    botChecks[client] = untilMs
                }
            }
        }
    }

    // A sign-in asked for, not for the viewer's age (see VideoInfo#isAgeGated): a bot check when another client plays the video, a
    // private video when none does

    /**
     * Asked for a sign-in of a video another client played, lately (see noteBotChecks)
     */
    fun isAtBotCheck(client: AppClient): Boolean {
        (botChecksLock).withLock {
            val untilMs = botChecks[client]

            return untilMs != null && SystemClock.elapsedRealtime() < untilMs
        }
    }

    /**
     * The clients at the bot check now, in the order's order of AppClient, and how long ago the last of them was noted there, e.g. "TV,
     * TV_SAMSUNG at the bot check 3 min ago": a start fetched with the run's client says why it isn't the order's first (PQ34S8DM:
     * VISIONOS and WEB read "the run's client" for 3 h with TV, TV_SAMSUNG and TV_DOWNGRADED at the bot check, signed out). Null for none.
     */
    fun describeBotChecks(): String? {
        val nowMs = SystemClock.elapsedRealtime()
        val clients = ArrayList<String>()
        var lastNotedMs = -1L

        (botChecksLock).withLock {
            for (client in AppClient.values()) {
                val untilMs = botChecks[client]

                if (untilMs != null && nowMs < untilMs) {
                    clients.add(client.name)
                    lastNotedMs = Math.max(lastNotedMs, untilMs - BOT_CHECK_SKIP_MS)
                }
            }
        }

        if (clients.isEmpty()) {
            return null
        }

        val agoS = Math.max(0, nowMs - lastNotedMs) / 1_000

        return TextUtils.join(", ", clients) + " at the bot check " + (if (agoS < 60) "$agoS s" else "${agoS / 60} min") + " ago"
    }

    @VisibleForTesting
    fun clearBotChecks() {
        (botChecksLock).withLock {
            botChecks.clear()
        }
    }

    @VisibleForTesting
    fun isAtAttestationWall(client: AppClient): Boolean {
        (wallLock).withLock {
            val untilMs = wallsProp[client]

            return untilMs != null && System.currentTimeMillis() < untilMs
        }
    }

    @VisibleForTesting
    fun clearAttestationWalls() {
        (wallLock).withLock {
            wallsProp.clear()

            if (GlobalPreferencesEntryPoint.isInitialized()) {
                VideoInfoServiceBase.dataProp.updateAttestationWalls(null)
            }
        }
    }

    private val wallsProp: MutableMap<AppClient, Long> get() {
        if (wallsValue == null) {
            wallsValue = readWalls(if (GlobalPreferencesEntryPoint.isInitialized()) VideoInfoServiceBase.dataProp.attestationWalls else null)
        }

        return requireNotNull(wallsValue)
    }

    /**
     * "WEB:1796264039279,…" (see MediaServiceData#getAttestationWalls): the ones whose time has passed, or of no client, left out
     */

    private fun toAttempt(client: AppClient, result: VideoInfo?, accepted: Boolean): Attempt {
        if (accepted) {
            return Attempt.ok(client.name)
        }

        if (result == null) {
            val code: Int? = lastResponseCode.get()
            // No response: it couldn't connect, which RetrofitHelper doesn't throw. Not the server answering with nothing.
            val connectException: ConnectException? = if (code == null || code == 0) RetrofitHelper.takeConnectException() else null

            if (connectException != null) {
                return Attempt.exception(client.name, connectException)
            }

            return if (code != null && code != 0 && code != 200) {
                Attempt.http(client.name, code, lastErrorAnswer.get())
            } else {
                Attempt.nullResponse(client.name)
            }
        }

        if (result.isUnplayable()) {
            return Attempt.unplayable(
                client.name,
                result.playabilityStatusName,
                result.playabilityStatusProp,
                result.isMembersOnly(),
                result.unplayableCause,
                result.isAgeGated()
            )
        }

        if (result.hasNoLiveMedia()) {
            return Attempt.noLiveManifest(client.name)
        }

        return Attempt.noRegularFormats(client.name)
    }

    fun switchNextFormat(force: Boolean): Boolean {
        // Try to reset pot cache for the last video
        if (!force && !isUnplayableValue && actualInfoType != null && PoTokenGate.resetCache(requireNotNull(actualInfoType))) {
            return false
        }

        // And last, try to switch the client. Past the one picked for the video too: it failed, the ones after it are tried.
        pickedClient = null
        nextVideoInfoType()
        return nextInfoType == videoInfoTypes[0]
    }

    /**
     * The client tried first by the next video info request (see firstInfoWith)
     */
    val nextClient: AppClient get() = getFirstClient(null, videoInfoTypes)

    /**
     * The client tried first by the video's info request: the one picked for it (see pickClient), else the next one
     */
    fun getNextClient(videoId: String?): AppClient = getFirstClient(videoId, videoInfoTypes)

    /**
     * The video's formats are asked of the client first, then of the order's others after it, as usual (see firstInfoWith). For that
     * video only, till another one is picked, it's cleared (see clearPickedClient), or the client is switched past it (see
     * switchNextFormat). One that isn't of the order is left out (see getFirstClient).
     */
    fun pickClient(videoId: String?, client: AppClient?) {
        pickedClient = if (videoId != null && client != null) PickedClient(videoId, client) else null
    }

    /**
     * The videos are asked of the order's clients again, from the next one (see pickClient)
     */
    fun clearPickedClient() {
        pickedClient = null
    }

    /**
     * For a video, any (see pickClient)
     */
    fun hasPickedClient(): Boolean = pickedClient != null

    /**
     * The client picked for the video (see pickClient), null for none
     */
    fun getPickedClient(videoId: String?): AppClient? {
        val picked = pickedClient

        return if (picked != null && picked.videoId == videoId) picked.client else null
    }

    /**
     * Of the video, the client its formats are asked of first: the one picked for it, else the one switched to, else the first of the
     * order
     */
    private fun getFirstClient(videoId: String?, types: Array<AppClient>): AppClient {
        val picked = getPickedClient(videoId)

        // Not one of the order's (e.g. the order changed since): the others would be asked round and round, never back to it
        if (picked != null && types.contains(picked)) {
            return picked
        }

        if (nextInfoType != null) {
            return requireNotNull(nextInfoType)
        }

        val loginSkip = getLoginSkipClient(types)

        return loginSkip ?: types[0]
    }

    // The answer of the order's first client refused a video that a client after it played (see noteAnswers): LOGIN_REQUIRED, or ERROR
    // ("Video unavailable"). An ERROR may be the video's own (e.g. removed), and then no client plays it: it's never counted. DuneHD's
    // WEB_EMBED, first in the user's own order, answered "Видео недоступно" ("Video unavailable") 8 times of 8, each video played by WEB
    // after it, about 19 s in all, one request 8.0 s (R71TW3F4, 65FDWR9C, KK7V463C).
    //
    // @param answer of the order's first client, null when it wasn't asked or gave none

    /**
     * A video's formats were accepted from a client (see firstInfoWith): whether the order's first one refused it (see
     * LOGIN_REFUSALS_TO_SKIP). Each open counts, the same video's again too: the DuneHD's WEB_EMBED refused one video opened again and
     * again (0VE934JH, EZTWPPQ3, 5VDGKNSN), and counted once, the skip never came.
     *
     * @param isFirstRefused the order's first client was asked for this video and refused it (see isRefusal)
     */
    @VisibleForTesting
    fun noteAnswers(videoId: String, accepted: AppClient, first: AppClient, isFirstRefused: Boolean) {
        (loginSkipLock).withLock {
            if (accepted == first) {
                // It plays again: the refusal is over
                loginRefusals = 0
                loginSkipClient = null
                return
            }

            if (!isFirstRefused) {
                return
            }

            if (++loginRefusals >= LOGIN_REFUSALS_TO_SKIP) {
                Log.d(
                    TAG,
                    String.format(
                        "%s refused %s videos running (LOGIN_REQUIRED or ERROR): %s is asked first for %s min",
                        first,
                        loginRefusals,
                        accepted,
                        LOGIN_SKIP_MS / 60_000
                    )
                )
                loginSkipClient = accepted
                loginSkipUntilMs = SystemClock.elapsedRealtime() + LOGIN_SKIP_MS
            }
        }
    }

    /**
     * The client the fetches begin at while the order's first one refuses the session (see noteAnswers), null for none
     */
    private fun getLoginSkipClient(types: Array<AppClient>): AppClient? {
        (loginSkipLock).withLock {
            val skip = loginSkipClient

            if (skip == null || SystemClock.elapsedRealtime() >= loginSkipUntilMs || !types.contains(skip)) {
                return null
            }

            return skip
        }
    }

    private fun clearLoginSkip() {
        (loginSkipLock).withLock {
            loginRefusals = 0
            loginSkipClient = null
        }
    }

    private class PickedClient(val videoId: String, val client: AppClient)

    /**
     * The full list of the languages that subtitles translate to (see applyFixesIfNeeded), checked ahead of the first video, on the
     * warm-up's thread. Nothing when the video has no subtitles.
     */
    fun warmUpTranslationLanguages(videoId: String) {
        awaitCheck(checkTranslationLanguages(videoId, null))
    }

    /**
     * Once a run, on its own thread, the languages that subtitles translate to are fetched again: YouTube may have added one since the
     * run that kept them, which are used meanwhile (see applyFixesIfNeeded). Only the request of a video with subtitles gets them: the
     * next video checks again when this one has none.
     *
     * @param fork of the fetch that starts it ahead (see FetchStages#fork), null for none
     * @return the check running, null when this run has checked them
     */
    fun checkTranslationLanguages(videoId: String?, fork: FetchStages.Fork?): FutureTask<Void>? {
        if (videoId == null || areTranslationLanguagesChecked) {
            return null
        }

        val check: FutureTask<Void>

        (translationLanguagesLock).withLock {
            if (translationLanguagesCheck != null && !requireNotNull(translationLanguagesCheck).isDone) {
                return translationLanguagesCheck
            }

            check = FutureTask<Void>(
                Callable {
                    if (fork != null) {
                        fork.run { FetchStages.time("subtitles", AppClient.WEB_DUMMY.name) { fetchTranslationLanguages(videoId) } }
                    } else {
                        fetchTranslationLanguages(videoId)
                    }

                    null
                }
            )
            translationLanguagesCheck = check
        }

        Coroutines.runAsync(check)

        return check
    }

    /**
     * The end screen of a video whose formats came from a client that doesn't send it (see VideoInfo#getEndScreen), asked of the web
     * client without the account. Empty when the video has none or the response is unplayable.
     */
    fun getEndScreen(videoId: String): List<EndScreenElement> {
        val webInfo = getVideoInfo(AppClient.WEB_DUMMY, videoId, null)
        val endScreen = webInfo?.endScreen

        return endScreen ?: ArrayList()
    }

    /**
     * The subtitles of a video whose client's answer had no captions at all, asked of VISIONOS without the account. TV leaves them
     * out for some videos: UyZ2OXwtpI0's English and Japanese styled captions (#174), which WEB, MWEB, ANDROID, iOS and VISIONOS
     * listed, were in neither TV's answer, signed in, nor TVHTML5_SIMPLY's or ANDROID_VR's, while each of them listed dQw4w9WgXcQ's
     * (2026-12-09). VISIONOS needs no poToken and no player script, which WEB's answer did. Its caption URLs are signed apart from
     * the streams: TV's streams play with them.
     *
     * @return with the translations to the full list of languages (see applyTranslationLanguagesFix), empty when VISIONOS has none
     * either
     * @throws IllegalStateException when VISIONOS didn't answer, e.g. "fromNullable result is null: HTTP 429 (www.youtube.com)", or
     * its answer was unplayable (e.g. its bot check): whether the video has any isn't known, it's asked again on its next load
     */
    fun getCaptionTracks(videoId: String): List<CaptionTrack> {
        val info = getVideoInfo(SUBTITLES_CLIENT, videoId, null)
            ?: throw IllegalStateException(Coroutines.NULL_RESULT + ": " + RetrofitHelper.takeNoAnswerReason())

        if (info.isUnplayable()) {
            throw IllegalStateException(
                Coroutines.NULL_RESULT + ": " + SUBTITLES_CLIENT + " " + info.playabilityStatusName + " " +
                    info.playabilityStatusProp
            )
        }

        if (!info.hasSubtitles()) {
            return ArrayList()
        }

        applyTranslationLanguagesFix(info, videoId)

        return info.captionTracksProp ?: emptyList()
    }

    /**
     * @return whether the video's request got them
     */
    private fun fetchTranslationLanguages(videoId: String): Boolean {
        var webInfo: VideoInfo? = null

        try {
            webInfo = getVideoInfo(AppClient.WEB_DUMMY, videoId, null)
        } catch (e: Exception) {
            Log.e(TAG, String.format("Can't check the translation languages: %s", e.message))
        }

        val languages = webInfo?.translationLanguagesProp

        if (languages.isNullOrEmpty()) {
            return false
        }

        (translationLanguagesLock).withLock {
            cachedTranslationLanguages = languages
            areTranslationLanguagesChecked = true
        }

        TranslationLanguagesCache.store(requireNotNull(languages))

        return true
    }

    private fun awaitCheck(check: FutureTask<Void>?) {
        if (check == null) {
            return
        }

        try {
            check.get()
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
        } catch (e: Exception) {
            Log.e(TAG, String.format("Can't check the translation languages: %s", e.message))
        }
    }

    // Waits no longer than that: the check goes on without the caller, and keeps the languages for the next fetch
    //
    // @return false when it hadn't ended by then

    /**
     * The client switched to (tried first next), else the one the last formats came from, else the first of the order
     */
    val clientName: String get() {
        val client = nextInfoType ?: actualInfoType

        return client?.name ?: videoInfoTypes[0].name
    }

    fun switchNextSubtitle() {
        CaptionTrack.formatValue = requireNotNull(Helpers.getNextValue(CaptionTrack.CaptionFormat.values(), CaptionTrack.formatValue))
    }

    /**
     * @param poTokenResetReason why the poToken is made after this (see PoTokenGate#getTvPotMakeReason)
     */
    fun resetInfoType(poTokenResetReason: String) {
        resetInfoTypeToDefault()
        PoTokenGate.resetCache(poTokenResetReason)
    }

    /**
     * The first one of the new order is tried next (see MediaServiceData#setClientOrder)
     */
    fun resetClient() {
        resetInfoTypeToDefault()
        // The new order's first one is asked again, refused or not before
        clearLoginSkip()
    }

    fun isRestrictedVideosAllowed(): Boolean = isRestrictedVideosAllowedValue

    fun updateRestrictedVideosAllowed(allow: Boolean) {
        isRestrictedVideosAllowedValue = allow
    }

    // The names of the clients in their default order

    /**
     * The clients in the order they're tried, see MediaServiceData#getClientOrder
     */

    private fun nextVideoInfoType() {
        nextInfoType = Helpers.getNextValue(videoInfoTypes, actualInfoType)
    }

    private fun getVideoInfoWithRentFix(client: AppClient, videoId: String, clickTrackingParams: String?): VideoInfo? {
        var result = getVideoInfo(client, videoId, clickTrackingParams)

        if (result != null && result.isRent()) {
            Log.e(TAG, "Found rent content. Show trailer instead...")
            result = getVideoInfo(client, requireNotNull(result.trailerVideoIdProp), clickTrackingParams)
        }

        return result
    }

    private fun getVideoInfo(client: AppClient, videoId: String, clickTrackingParams: String?): VideoInfo? {
        val result: VideoInfo?

        if (client == AppClient.INITIAL) {
            result = InitialResponseService.getVideoInfo(videoId, client.isAuthSupported && useAuth)
        } else {
            val videoInfoQuery = VideoInfoApiHelper.getVideoInfoQuery(client, videoId, clickTrackingParams)
            result = getVideoInfo(client, videoInfoQuery)
        }

        if (result != null) {
            result.updateClient(client)
        }

        return result
    }

    private fun getVideoInfo(client: AppClient, videoInfoQuery: InnertubeRequest): VideoInfo? = getVideoInfo(client, videoInfoQuery, client.isAuthSupported && useAuth)

    private fun getVideoInfo(client: AppClient, videoInfoQuery: InnertubeRequest, auth: Boolean): VideoInfo? {
        val visitorData = getVisitorData(client)

        if (client.isReelClient) {
            val wrapper = videoInfoApi.getVideoInfoReel(
                videoInfoQuery,
                visitorData,
                client.userAgent,
                client.innerTubeName,
                client.clientVersion
            )
            return FetchStages.time("request", null) { getVideoInfoReel(wrapper, auth) }
        }

        val wrapper = videoInfoApi.getVideoInfo(
            videoInfoQuery,
            visitorData,
            client.userAgent,
            client.innerTubeName,
            client.clientVersion
        )
        return FetchStages.time("request", null) { getVideoInfo(wrapper, auth) }
    }

    /**
     * Timed: it waits for the app info's lock, which its refresh holds through a request of its own (see
     * AppServiceCoreCached#preparePlayerDataRefresh), and gets it when it expired. Untimed, an attempt's time before its request had no
     * name: QC5736E5 0.5-0.65 s in 3 of 8 starts, 35T6R91C 6.6 s.
     */
    private fun getVisitorData(client: AppClient): String? {
        // An embedded client's is its embed page's own: the encryptedHostFlags in its query, got with the query, are valid only with it
        // (see YtCfgService#getCachedEmbedVisitorData)
        val embedVisitorData = if (client.isEmbedded) YtCfgService.cachedEmbedVisitorDataValue else null

        return embedVisitorData ?: FetchStages.time("visitor data", null) { appService.visitorDataProp }
    }

    private fun getVideoInfo(wrapper: Call<VideoInfo>, auth: Boolean): VideoInfo? {
        val videoInfo = getBody(RetrofitHelper.getAuthResponse(wrapper, auth))

        if (videoInfo == null) {
            return null
        }

        videoInfo.updateAuth(auth)

        return videoInfo
    }

    private fun getVideoInfoReel(wrapper: Call<VideoInfoReel>, auth: Boolean): VideoInfo? {
        val videoInfo = getBody(RetrofitHelper.getAuthResponse(wrapper, auth))
        val reelInfo = videoInfo?.videoInfo ?: return null

        reelInfo.updateAuth(auth)

        return reelInfo
    }

    /**
     * The code is kept for the client's attempt (see firstInfoWith)
     */
    private fun <T> getBody(response: Response<T>?): T? {
        lastResponseCode.set(response?.code() ?: 0)
        lastErrorAnswer.set(if (response != null && !response.isSuccessful) describeErrorAnswer(response) else null)

        return response?.body()
    }

    // How the server answered with an error: how long it took from the request sent, its media type and the start of its text (an HTML
    // page's without markup). EFKG1JZ4: TV's /player answered 403 after 9.5 s, and whether it was Google's "Sorry... automated queries"
    // page, as the /next ones held as long were (PEXG2QKG), couldn't be told.

    /**
     * An answer's text, its markup and its spaces taken out, its first MAX_ERROR_TEXT_CHARS: null for none
     */

    private fun getVideoInfoIOSHls(videoId: String, clickTrackingParams: String?): VideoInfoHls? {
        val videoInfoQuery = VideoInfoApiHelper.getVideoInfoQuery(IOS_CLIENT, videoId, clickTrackingParams)
        return getVideoInfoHls(IOS_CLIENT, videoInfoQuery)
    }

    private fun getVideoInfoHls(client: AppClient, videoInfoQuery: InnertubeRequest): VideoInfoHls? {
        val wrapper = videoInfoApi.getVideoInfoHls(
            videoInfoQuery,
            appService.visitorDataProp,
            client.userAgent,
            client.innerTubeName,
            client.clientVersion
        )

        return RetrofitHelper.get(wrapper, client.isAuthSupported && useAuth)
    }

    private fun applyFixesIfNeeded(result: VideoInfo?, videoId: String?, clickTrackingParams: String?) {
        if (result == null || result.isUnplayable()) {
            return
        }

        val oldUseAuth = useAuth

        // The high bitrate formats come in the iOS client's HLS manifest, which the player plays only merged with DASH formats (see the
        // app's VideoLoaderController#processFormatInfo): with SABR formats, which a SABR start plays without it, its request was waited
        // for and unused, 83-606 ms on many starts and 12.2 s once, a web player load in it (RFH1606Q jZ5fuS2R0eE, 4A6ZHHRE, AX3FKJJ1,
        // X1VT1GQG). The seek previews a response lacks are still got from it.
        val isFormatsFix = shouldObtainExtendedFormats(result) && !result.isSabrFormats()
        val isStoryboardFix = result.isStoryboardBroken()

        if (isFormatsFix || isStoryboardFix) {
            Log.d(TAG, "Enable high bitrate formats...")
            useAuth = false
            // What it's for: the high bitrate formats, the seek previews the response lacks, or both
            val reason = if (isFormatsFix && isStoryboardFix) {
                "formats, storyboard"
            } else if (isFormatsFix) {
                "formats"
            } else {
                "storyboard"
            }
            val videoInfoHls = FetchStages.time("HLS fix", reason) { getVideoInfoIOSHls(requireNotNull(videoId), clickTrackingParams) }
            if (videoInfoHls != null && isFormatsFix) {
                result.updateHlsManifestUrl(videoInfoHls.hlsManifestUrlProp)
            }
            if (videoInfoHls != null && result.isStoryboardBroken()) {
                result.updateStoryboardSpec(videoInfoHls.storyboardSpec)
            }
        }

        applyTranslationLanguagesFix(result, videoId)

        useAuth = oldUseAuth
    }

    /**
     * TV and others have a limited number of languages to translate the subtitles to: the full list (see checkTranslationLanguages)
     */
    private fun applyTranslationLanguagesFix(result: VideoInfo, videoId: String?) {
        if (!needMoreSubtitles(result)) {
            return
        }

        Log.d(TAG, "Enable full list of auto generated subtitles...")

        if (!hasTranslationLanguages()) {
            // None kept (e.g. the first run): this run's check is waited for, started now when the fetch didn't start it ahead, for
            // TRANSLATION_LANGUAGES_WAIT_MS at most. Whether the user has subtitles on isn't known here.
            val check = checkTranslationLanguages(videoId, null)
            // "warm-up" while the warm-up runs the check: the stage waits for it, its stages are shown under it (see FetchStages)
            val warmUp = FormatInfoWrapper.warmUpDetail(FormatInfoWrapper.WARM_UP_LANGUAGES, null)
            val span = FetchStages.begin("subtitles")
            var isDone = true

            try {
                isDone = awaitCheck(check, TRANSLATION_LANGUAGES_WAIT_MS)
            } finally {
                val detail = if (isDone) {
                    AppClient.WEB_DUMMY.name
                } else {
                    AppClient.WEB_DUMMY.name + ", " + NOT_WAITED_FOR + " past " + TRANSLATION_LANGUAGES_WAIT_MS + " ms"
                }
                span.end(if (warmUp != null) "$detail, $warmUp" else detail)
            }
        }

        val languages = cachedTranslationLanguages

        if (languages != null) {
            result.updateTranslationLanguages(languages)
        }
    }

    /**
     * A live stream whose head the dash info didn't tell (no start time, see VideoInfoServiceBase#getDashInfo): the app plays neither its
     * SABR nor its DASH formats without one (see VideoLoaderController#acceptAdaptiveFormats), and switched the client for each, the
     * next one's formats refused the same way before an iOS client's HLS played (F9X2KJM4 #1-#3: TV, then TV_SAMSUNG, then VISIONOS,
     * starts of 9.4 and 12 s; XPE94F8T #1, #2, #5, #21). The iOS client's HLS manifest for it now, as the formats fix's (see
     * applyFixesIfNeeded): one request, with no client switched.
     */
    private fun applyLiveStartFix(result: VideoInfo, videoId: String, clickTrackingParams: String?) {
        if (!isLiveStartFixNeeded(
                result.isLive(),
                result.isUnplayable(),
                result.startTimeMsValue,
                result.hlsManifestUrlProp != null,
                result.dashManifestUrlProp != null,
                !result.adaptiveFormatsProp.isNullOrEmpty()
            )
        ) {
            return
        }

        val oldUseAuth = useAuth
        useAuth = false

        try {
            val videoInfoHls = FetchStages.time("HLS fix", "live start") { getVideoInfoIOSHls(videoId, clickTrackingParams) }

            if (videoInfoHls != null && videoInfoHls.hlsManifestUrlProp != null) {
                Log.d(TAG, "Live stream with no start time: its HLS manifest")
                result.updateHlsManifestUrl(videoInfoHls.hlsManifestUrlProp)
            }
        } finally {
            useAuth = oldUseAuth
        }
    }

    /**
     * A live stream that plays, whose adaptive formats can't be played for want of a start time, and that has no manifest to play instead
     */

    private fun hasTranslationLanguages(): Boolean {
        if (cachedTranslationLanguages == null) {
            // The ones kept by a run before, till this run's check gets them
            val kept = TranslationLanguagesCache.load()

            (translationLanguagesLock).withLock {
                // Not over the ones the check got meanwhile
                if (cachedTranslationLanguages == null) {
                    cachedTranslationLanguages = kept
                }
            }
        }

        return !cachedTranslationLanguages.isNullOrEmpty()
    }

    private fun resetInfoTypeToDefault() {
        (fetchStateLock).withLock {
            infoTypeResets++
            nextInfoType = null
            actualInfoType = videoInfoTypes[0]
        }

        persistVideoInfoType()
    }

    /**
     * What the last video info request left for the error fixer of its video: the client its formats came from, and whether it was
     * unplayable (see switchNextFormat, getClientName)
     */
    class FetchState(
        @get:JvmName("getMActualInfoType")
        val actualInfoType: AppClient?,
        @get:JvmName("getMIsUnplayable")
        val isUnplayableValue: Boolean,
        @get:JvmName("getMResets")
        val resets: Int
    )

    val fetchState: FetchState get() {
        (fetchStateLock).withLock {
            return FetchState(actualInfoType, isUnplayableValue, infoTypeResets)
        }
    }

    /**
     * The state of another request again: the one of the video playing after a request for the next video, or that one's when that
     * video takes its formats (see FormatInfoWrapper#prefetchFormatInfo). Not over a reset of the client made since.
     */
    fun updateFetchState(state: FetchState) {
        var isClientChanged = false

        (fetchStateLock).withLock {
            if (state.resets != infoTypeResets) {
                return
            }

            isUnplayableValue = state.isUnplayableValue
            isClientChanged = actualInfoType != state.actualInfoType
            actualInfoType = state.actualInfoType
        }

        if (isClientChanged) {
            persistVideoInfoType()
        }
    }

    private fun persistVideoInfoType() {
        if (!GlobalPreferencesEntryPoint.isInitialized()) {
            return
        }

        VideoInfoServiceBase.dataProp.videoInfoType = actualInfoType?.ordinal ?: -1
    }

    private fun persistRecentTypeIfNeeded(videoInfo: VideoInfo?) {
        if (videoInfo == null || videoInfo.isUnplayable() || videoInfo.client == actualInfoType) {
            return
        }

        actualInfoType = videoInfo.client
        persistVideoInfoType()
    }

    /**
     * The URL its formats stream from, the SABR one first, as for the formats fetched ahead (see FormatInfoWrapper#resolvePrefetchedHost),
     * null for none
     */
    private fun getStreamUrl(info: VideoInfo): String? {
        val sabrUrl = info.serverAbrStreamingUrlProp

        if (sabrUrl != null || info.adaptiveFormatsProp == null) {
            return sabrUrl
        }

        for (format in requireNotNull(info.adaptiveFormatsProp)) {
            val url = format.urlProp

            if (url != null) {
                return url
            }
        }

        return null
    }

    private fun shouldObtainExtendedFormats(result: VideoInfo): Boolean = VideoInfoServiceBase.dataProp.isFormatEnabled(MediaServiceData.FORMATS_EXTENDED_HLS) && result.isExtendedHlsFormatsBroken()

    private fun shouldUnlockMoreSubtitles(videoInfo: VideoInfo?): Boolean = videoInfo != null && videoInfo.hasSubtitles() && VideoInfoServiceBase.dataProp.isMoreSubtitlesUnlocked()

    private fun needMoreSubtitles(videoInfo: VideoInfo?): Boolean = videoInfo != null && videoInfo.hasSubtitles() && (videoInfo.translationLanguagesProp == null || requireNotNull(videoInfo.translationLanguagesProp).size < 100)

    private fun isAuthSupported(client: AppClient?): Boolean = client != null && client.isAuthSupported

    companion object {
        private val TAG = VideoInfoService::class.java.simpleName
        private val IOS_CLIENT = AppClient.VISIONOS

        /**
         * Asked for the subtitles of a video whose client's answer had none (see getCaptionTracks)
         */
        val SUBTITLES_CLIENT = AppClient.VISIONOS
        private val TV_CLIENT = AppClient.TV_DOWNGRADED
        private val WEB_CLIENT = AppClient.WEB_EMBED
        private var singleton: VideoInfoService? = null

        // TODO: TV clients are broken because of recently introduced '-tcl' player variant (different nParam and nSignature)
        // The default order. The one chosen in the settings is the one used (see getVideoInfoTypes)
        private val VIDEO_INFO_TYPE_LIST = arrayOf(
            AppClient.TV, // Supports auth. Fixes "please sign in" bug! (the best for Premium users)
            // DASH formats. No account and no poToken, so it isn't refused for TV's reasons. In the 425 submissions analyzed to
            // 2026-12-08, 95.6% of its formats played while it was second (114 tries), 81.2% of TV_SAMSUNG's while that was (144).
            // Signed out, its formats were taken in all 33 fetches TV got the bot check in; TV_SAMSUNG, asked in 5 of them, got it too.
            AppClient.VISIONOS,
            // Supports auth. Still contains DASH formats. Signed in, it's asked where VISIONOS gets the bot check: VISIONOS goes after
            // the others then (see BOT_CHECK_SKIP_MS)
            AppClient.TV_SAMSUNG,
            AppClient.TV_DOWNGRADED, // works with old UAs like old Cobalt and old Xbox (non-tcl players)
            AppClient.WEB, // Fix video clip blocked in current location
            AppClient.WEB_EMBED, // Restricted (18+) videos (not working)
            // AppClient.ANDROID_REEL, // doesn't require pot and cipher (hangs on all engines)
            AppClient.WEB_SAFARI,
            AppClient.IOS,
            AppClient.GEO, // Fix video clip blocked in current location
            AppClient.MWEB, // single audio language
            // AppClient.TV_LEGACY,
            // AppClient.TV_EMBED, // single audio language
            AppClient.ANDROID_VR // doesn't require pot and cipher (often hangs?)
            // AppClient.TV_SIMPLY, // hangs?
            // AppClient.ANDROID_SDK_LESS // doesn't require pot (hangs on Cronet!)
        )

        /**
         * The order's first client answered LOGIN_REQUIRED or ERROR (see isRefusal) for this many videos running, each played by a client
         * after it: the session is refused (e.g. "Sign in to confirm you're not a bot" signed out), or the client doesn't work for the user,
         * and the fetches begin at the one that played (see noteAnswers). Counted per open, the same video's again too: one refusal moves
         * nothing.
         */
        @VisibleForTesting
        const val LOGIN_REFUSALS_TO_SKIP = 2

        /**
         * How long the fetches begin past the refusing client (see LOGIN_REFUSALS_TO_SKIP). Then it's asked again: refused once more, the
         * skip is back at once.
         */
        @VisibleForTesting
        const val LOGIN_SKIP_MS = 10 * 60 * 1_000L

        /**
         * How long a client at the attestation wall is asked after the others (see onAttestationWall), across runs
         */
        @VisibleForTesting
        const val WALL_SKIP_MS = 60 * 60 * 1_000L

        /**
         * After the attempt of a client not asked for the web poToken that couldn't connect for one before it (see WebPoTokenFailure)
         */
        private const val WEB_POTOKEN_FAILED_BEFORE = "web poToken failed before"

        /**
         * The fetch waits this long at most for this run's check of the languages that subtitles translate to, when none were kept (see
         * applyFixesIfNeeded): they're only for the subtitle menu, and the check goes on for the next video. EV8S1ENN zqT0j13dZx4 waited
         * 4.3 s for it with subtitles off (the warm-up's check took 18.0 s).
         */
        private const val TRANSLATION_LANGUAGES_WAIT_MS = 1_000L

        /**
         * Waits no longer than the bound: the check goes on without the caller, and keeps the languages for the next fetch
         *
         * @return false when it hadn't ended by then
         */
        private fun awaitCheck(check: FutureTask<Void>?, timeoutMs: Long): Boolean {
            if (check == null) {
                return true
            }

            try {
                check.get(timeoutMs, TimeUnit.MILLISECONDS)
            } catch (e: TimeoutException) {
                Log.d(TAG, String.format("The translation languages' check goes on after %s ms without the fetch", timeoutMs))
                return false
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
            } catch (e: Exception) {
                Log.e(TAG, String.format("Can't check the translation languages: %s", e.message))
            }

            return true
        }

        /**
         * After the subtitles stage's detail when the check wasn't waited for to its end (see TRANSLATION_LANGUAGES_WAIT_MS)
         */
        private const val NOT_WAITED_FOR = "not waited for"

        /**
         * How long a client at the bot check is asked after the others (see noteBotChecks). Then it's asked in its place again: at the bot
         * check still, it's back after the others at once.
         */
        @VisibleForTesting
        const val BOT_CHECK_SKIP_MS = 10 * 60 * 1_000L

        /**
         * Of an error answer's text, at most: Google's "Sorry... automated queries" page says what it is in its first 200 characters
         */
        private const val MAX_ERROR_TEXT_CHARS = 200
        private val HTML_SCRIPTS = Regex("(?is)<(script|style)\\b.*?</\\1\\s*>")
        private val HTML_TAGS = Regex("(?s)<[^>]*>")
        private val SPACES = Regex("\\s+")

        private fun isMembersOnlyAnswer(info: VideoInfo?): Boolean = info != null && info.isUnplayable() && info.isMembersOnly() && info.isAuth()

        fun isGoneOnTvClients(types: Array<AppClient>, answers: Map<AppClient, VideoInfo?>): Boolean {
            var gone = 0

            for (type in types) {
                if (!isTvClient(type)) {
                    continue
                }

                val answer = answers[type] ?: return false

                if (answer.isVisibilityRestricted()) {
                    gone++
                } else if (type.isAuthSupported || !answer.isLoginRequired() || answer.isAgeGated()) {
                    return false
                }
            }

            return gone > 0
        }

        fun isAgeGatedOnTvClients(types: Array<AppClient>, answers: Map<AppClient, VideoInfo?>): Boolean {
            var isAsked = false

            for (type in types) {
                if (!isTvClient(type)) {
                    continue
                }

                val answer = answers[type]

                if (answer == null || !answer.isAgeGated()) {
                    return false
                }

                isAsked = true
            }

            return isAsked
        }

        private fun isTvClient(client: AppClient): Boolean = client == AppClient.TV || client == AppClient.TV_SAMSUNG || client == AppClient.VISIONOS ||
            client == AppClient.TV_DOWNGRADED

        private fun isWebPoTokenClient(client: AppClient): Boolean = client.isWebPotRequired && client != AppClient.INITIAL

        private fun hasMembersOnlyAnswer(answers: Map<AppClient, VideoInfo?>): Boolean {
            for (answer in answers.values) {
                if (isMembersOnlyAnswer(answer)) {
                    return true
                }
            }

            return false
        }

        @VisibleForTesting
        fun keepPlaybackNonce(answer: VideoInfo?) {
            if (answer != null) {
                answer.updatePlaybackNonce(AppService.instance.peekClientPlaybackNonce())
            }
        }

        @VisibleForTesting
        fun usePlaybackNonceOf(answer: VideoInfo) {
            AppService.instance.updateClientPlaybackNonce(answer.playbackNonce)
        }

        @VisibleForTesting
        fun isOwnConnectionFailure(error: RuntimeException, answers: Map<AppClient, VideoInfo?>): Boolean {
            if (!ConnectionErrors.isConnectionError(error)) {
                return false
            }

            for (answer in answers.values) {
                if (answer != null) {
                    return true
                }
            }

            return false
        }

        private fun isBotCheck(answer: VideoInfo?): Boolean = answer != null && answer.isLoginRequired() && !answer.isAgeGated()

        @VisibleForTesting
        fun readWalls(value: String?): MutableMap<AppClient, Long> {
            val result = HashMap<AppClient, Long>()

            if (value == null || value.isEmpty()) {
                return result
            }

            val now = System.currentTimeMillis()

            for (item in value.split(",")) {
                val colon = item.indexOf(':')

                if (colon <= 0) {
                    continue
                }

                val untilMs = Helpers.parseLong(item.substring(colon + 1))

                for (client in AppClient.values()) {
                    if (client.name == item.substring(0, colon) && untilMs > now) {
                        result[client] = untilMs
                    }
                }
            }

            return result
        }

        @VisibleForTesting
        fun writeWalls(walls: Map<AppClient, Long>): String {
            val result = StringBuilder()
            val now = System.currentTimeMillis()

            for ((client, untilMs) in walls) {
                if (untilMs <= now) {
                    continue
                }

                if (result.isNotEmpty()) {
                    result.append(',')
                }

                result.append(client.name).append(':').append(untilMs)
            }

            return result.toString()
        }

        @VisibleForTesting
        fun isRefusal(answer: VideoInfo?): Boolean = answer != null && (answer.isLoginRequired() || answer.isVisibilityRestricted())

        val defaultClientOrder: List<String> get() {
            val result = ArrayList<String>()

            for (client in VIDEO_INFO_TYPE_LIST) {
                result.add(client.name)
            }

            return result
        }

        private val videoInfoTypes: Array<AppClient> get() {
            val result = ArrayList<AppClient>()

            for (name in VideoInfoServiceBase.dataProp.clientOrder) {
                result.add(AppClient.valueOf(name))
            }

            return result.toTypedArray()
        }

        private fun describeErrorAnswer(response: Response<*>): String? {
            try {
                val raw: okhttp3.Response = response.raw()
                val result = StringBuilder("server ").append(raw.receivedResponseAtMillis - raw.sentRequestAtMillis).append(" ms")
                val body: ResponseBody? = response.errorBody()
                val type: MediaType? = body?.contentType()

                if (type != null) {
                    result.append(", ").append(type.type).append('/').append(type.subtype)
                }

                val text = if (body != null) toText(body.source().peek().readUtf8(Math.min(body.source().buffer.size, 16_384L))) else null

                if (text != null) {
                    result.append(": ").append(text)
                }

                return result.toString()
            } catch (e: Exception) {
                return null
            }
        }

        private fun toText(body: String): String? {
            val text = SPACES.replace(HTML_TAGS.replace(HTML_SCRIPTS.replace(body, " "), " "), " ").trim()

            if (text.isEmpty()) {
                return null
            }

            return if (text.length > MAX_ERROR_TEXT_CHARS) text.substring(0, MAX_ERROR_TEXT_CHARS) + "…" else text
        }

        fun isLiveStartFixNeeded(
            isLive: Boolean,
            isUnplayable: Boolean,
            startTimeMs: Long,
            hasHls: Boolean,
            hasDash: Boolean,
            hasAdaptiveFormats: Boolean
        ): Boolean = isLive && !isUnplayable && startTimeMs <= 0 && !hasHls && !hasDash && hasAdaptiveFormats

        val instance: VideoInfoService
            get() {

                if (singleton == null) {
                    singleton = VideoInfoService()
                }

                return requireNotNull(singleton)
                    }
    }
}
