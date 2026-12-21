package com.campsite1191.cove.media.youtubeapi.app

import android.util.Log
import androidx.annotation.VisibleForTesting
import com.campsite1191.cove.media.googlecommon.common.helpers.DefaultHeaders
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.media.youtubeapi.app.models.AppInfo
import com.campsite1191.cove.media.youtubeapi.app.models.ClientData
import com.campsite1191.cove.media.youtubeapi.app.models.cached.AppInfoCached
import com.campsite1191.cove.media.youtubeapi.app.models.cached.ClientDataCached
import com.campsite1191.cove.media.youtubeapi.app.playerdata.PlayerDataExtractor
import com.campsite1191.cove.media.youtubeapi.app.playerdata.TclPlayerDataExtractor
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppConstants
import com.campsite1191.cove.media.youtubeapi.service.internal.FormatInfoWrapper
import com.campsite1191.cove.media.youtubeapi.videoinfo.V2.FetchStages
import java.util.Locale

internal open class AppServiceCoreCached : AppServiceCore() {
    /**
     * Read without the lock too (see isPlayerDataWarm, isPlayerDataToRefresh)
     */
    @Volatile
    private var mAppInfo: AppInfoCached? = null
    private var mClientData: ClientDataCached? = null
    @Volatile
    private var mWebPlayerDataExtractor: PlayerDataExtractor? = null
    @Volatile
    private var mTclPlayerDataExtractor: PlayerDataExtractor? = null
    @Volatile
    private var mAppInfoUpdateTimeMs: Long = 0
    @Volatile
    private var mRefreshFailedMs: Long = -1

    /**
     * Got ahead of the refresh, which puts it in use (see preparePlayerDataRefresh). Null for none. Under mAppInfoSync.
     */
    private var mPendingAppInfo: AppInfoCached? = null

    /**
     * The url of the TV player stood in for (see getStandIn), null for none. Set under mTclPlayerSync, cleared by the swap.
     */
    @Volatile
    private var mStandInFor: String? = null

    /**
     * The client the stand-in was for: the swap loads its player (see refreshPlayerData)
     */
    @Volatile
    private var mStandInClient: AppClient? = null

    /**
     * The url stood in for last: its load isn't put off twice (see getStandIn)
     */
    @Volatile
    private var mStandInUsedFor: String? = null

    /**
     * The url whose preprocess ahead ended, for the stand-in (see getStandIn): its swap is due while it's the one stood in for
     */
    @Volatile
    private var mStandInReadyFor: String? = null

    private val mAppInfoSync = Any()

    /**
     * One lock per player: a load of the TV (TCL) one and of the web one don't wait for each other. On the emulator's cold start with a
     * new player, the subtitles' web player waited 8.5 s for the TV one's load.
     */
    private val mTclPlayerSync = Any()
    private val mWebPlayerSync = Any()

    /**
     * What the two players' loads share: the app info that worked, and the one that failed (see firstValidExtractor)
     */
    private val mFallbackSync = Any()
    private val mClientDataSync = Any()

    /**
     * The app info's player whose source couldn't be got (see PlayerDataExtractor#isPlayerMissing), one per player, under its lock: the
     * one loaded instead goes on, and it's loaded again once REFRESH_RETRY_MS have passed (see firstValidExtractor)
     */
    private val mTclMissing = MissingPlayer()
    private val mWebMissing = MissingPlayer()

    /**
     * The player of a call with no client is this one's (e.g. extractNSig)
     */
    @Volatile
    private var mRecentClient: AppClient? = null

    override fun getAppInfo(userAgent: String?): AppInfo? {
        synchronized(mAppInfoSync) {
            return getAppInfoSync(userAgent)
        }
    }

    private fun getAppInfoSync(userAgent: String?): AppInfo? {
        val appInfo = mAppInfo
        if (appInfo != null && !isAppInfoExpired()) {
            return appInfo
        }

        Log.d(TAG, "updateAppInfoData")

        val fetchedAppInfo = fetchAppInfo(userAgent)

        mAppInfo = AppInfoCached.from(fetchedAppInfo)
        mAppInfoUpdateTimeMs = System.currentTimeMillis()

        return mAppInfo
    }

    private fun isAppInfoExpired(): Boolean {
        return System.currentTimeMillis() - mAppInfoUpdateTimeMs >= CACHE_REFRESH_PERIOD_MS
    }

    override fun isPlayerDataToRefresh(): Boolean {
        return isAppInfoToRefresh() || isStandInToSwap()
    }

    /**
     * The app info is due its refresh within the hour, or past it
     */
    private fun isAppInfoToRefresh(): Boolean {
        val nowMs = System.currentTimeMillis()

        return mAppInfo != null && nowMs - mAppInfoUpdateTimeMs >= CACHE_REFRESH_PERIOD_MS - REFRESH_AHEAD_MS
            && (mRefreshFailedMs < 0 || nowMs - mRefreshFailedMs >= REFRESH_RETRY_MS)
    }

    /**
     * The new TV player stood in for was preprocessed ahead (see getStandIn): it's swapped in by the refresh
     */
    private fun isStandInToSwap(): Boolean {
        val standInFor = mStandInFor

        return standInFor != null && standInFor == mStandInReadyFor
    }

    /**
     * The app info is got again before it expires, and the player of a new url is loaded now. The one in use is kept when it can't be
     * got. A new TV player stood in for (see getStandIn) is swapped in once it's preprocessed: as the refresh runs holding the fetches'
     * lock (see FormatInfoWrapper#refreshPlayerDataLater), between fetches.
     */
    override fun refreshPlayerData(client: AppClient?) {
        synchronized(mAppInfoSync) {
            val pending = mPendingAppInfo
            mPendingAppInfo = null

            // Done meanwhile (e.g. it expired, and a call got it again)
            if (!isPlayerDataToRefresh()) {
                return
            }

            if (isAppInfoToRefresh()) {
                Log.d(TAG, "refreshAppInfoData")

                // Got ahead, with its player made ready then (see preparePlayerDataRefresh)
                val appInfo = pending ?: AppInfoCached.from(fetchAppInfo(DefaultHeaders.APP_USER_AGENT))

                if (appInfo != null && appInfo.getPlayerUrl() != null) {
                    mAppInfo = appInfo
                    mAppInfoUpdateTimeMs = System.currentTimeMillis()
                } else {
                    mRefreshFailedMs = System.currentTimeMillis()

                    // The stand-in's swap is made all the same
                    if (!isStandInToSwap()) {
                        return
                    }
                }
            }
        }

        val standInClient = endStandIn()

        // The new TV player's: a client tried first that's a web one loads only the web player. Before it, so the client's is the
        // recent one after, as before (see mRecentClient).
        if (standInClient != null && !isTcl(client)) {
            warmUpPlayer(standInClient)
        }

        warmUpPlayer(client)
    }

    private fun warmUpPlayer(client: AppClient?) {
        val extractor = getPlayerDataExtractor(client)

        if (extractor != null) {
            extractor.warmUp()
        }
    }

    /**
     * Ahead of the refresh, which the fetches wait for (see refreshPlayerData): the app info got again, and a new TV player's
     * n-function preprocessed for the solver to load (see TclPlayerDataExtractor#preprocessAhead). That's seconds of work (BG2Y27G3: a
     * fetch waited 2.3 s for a refresh 8.4 s into the load of a new player; QJVVSYS7's TV took about 100 s to preprocess one). The
     * refresh then takes both: a fetch running meanwhile goes on with the player before.
     */
    override fun preparePlayerDataRefresh(client: AppClient?) {
        val appInfo: AppInfoCached = synchronized(mAppInfoSync) {
            if (!isAppInfoToRefresh() || mPendingAppInfo != null) {
                return
            }

            val fetched = AppInfoCached.from(fetchAppInfo(DefaultHeaders.APP_USER_AGENT))

            if (fetched == null || fetched.getPlayerUrl() == null) {
                mRefreshFailedMs = System.currentTimeMillis()
                return
            }

            mPendingAppInfo = fetched
            fetched
        }

        // As the refresh's load goes (see getPlayerDataExtractorSync)
        val actual = client ?: mRecentClient
        val loaded = restoreExtractor(actual)

        // The same player: nothing to make ready
        if (isTcl(actual) && (loaded == null || !Helpers.equals(loaded.playerUrl, appInfo.getPlayerUrl()))) {
            preprocessPlayerAhead(appInfo.getPlayerUrl()!!)
        }
    }

    /**
     * Its n-function preprocessed for the solver to load, the player itself not loaded (see preparePlayerDataRefresh, getStandIn)
     */
    @VisibleForTesting
    protected open fun preprocessPlayerAhead(playerUrl: String) {
        TclPlayerDataExtractor.preprocessAhead(playerUrl)
    }

    override fun getPlayerDataExtractor(playerUrl: String?): PlayerDataExtractor? {
        return getPlayerDataExtractorSync(null, playerUrl)
    }

    override fun getPlayerDataExtractor(client: AppClient?): PlayerDataExtractor {
        return FetchStages.time("player JS", null) {
            val playerUrl = FetchStages.time("app info", null) { getPlayerUrl() }

            getPlayerDataExtractorSync(client, playerUrl)
        }
    }

    override fun getPlayerDataExtractor(client: AppClient?, playerUrl: String?): PlayerDataExtractor {
        return getPlayerDataExtractorSync(client, playerUrl)
    }

    private fun getPlayerDataExtractorSync(client: AppClient?, playerUrl: String?): PlayerDataExtractor {
        // Before the lock: it's the player's
        var actual = client
        if (actual == null) {
            actual = mRecentClient
        } else {
            mRecentClient = actual
        }

        val lockWait = FetchStages.begin("lock wait")
        // The warm-up's player data being got
        val holder = FormatInfoWrapper.warmUpDetail(FormatInfoWrapper.WARM_UP_PLAYER_DATA, null)
        // Before it may wait: a fetch given up in the wait says what it waited for (C4JB8CZX: 13.5 s with no holder named)
        lockWait.describe(holder)

        synchronized(if (isTcl(actual)) mTclPlayerSync else mWebPlayerSync) {
            lockWait.end(holder)

            val appInfo = getData().getAppInfo()
            return firstValidExtractor(
                actual,
                playerUrl,
                if (check(appInfo)) appInfo!!.getPlayerUrl() else null,
                AppConstants.playerUrls[0]
            )        }
    }

    override fun getClientData(clientUrl: String?): ClientData? {
        synchronized(mClientDataSync) {
            return getClientDataSync(clientUrl)
        }
    }

    private fun getClientDataSync(clientUrl: String?): ClientData? {
        val clientData = mClientData
        if (clientData != null && Helpers.equals(clientUrl, clientData.getClientUrl())) {
            return clientData
        }

        val clientDataCached = getData().getClientData()

        if (clientDataCached != null && Helpers.equals(clientUrl, clientDataCached.getClientUrl())) {
            mClientData = clientDataCached
            return mClientData
        }

        Log.d(TAG, "updateClientData")

        val fetchedClientData = super.getClientData(clientUrl)

        mClientData = ClientDataCached.from(clientUrl, fetchedClientData)

        if (check(mClientData)) {
            getData().setClientData(mClientData)
        }

        return mClientData
    }

    override fun invalidateCache() {
        mAppInfo = null
        // Don't reset Player's cache. It's too heavy to recreate often.
        // Better do it inside MediaServiceData after the update
    }

    override fun isPlayerDataWarm(client: AppClient?): Boolean {
        // Without the lock: a fetch doesn't wait for the one that makes the player data
        val extractor = restoreExtractor(client)

        // Past its refresh, the app info is got again by the next fetch, and the player of a new url loaded then
        return extractor != null && extractor.isWarm() && !(mAppInfo != null && isAppInfoExpired())
    }

    override fun isPlayerCacheActual(): Boolean {
        // Without the locks: a load of either player isn't waited for
        return mWebPlayerDataExtractor != null || mTclPlayerDataExtractor != null
    }

    private fun check(appInfo: AppInfoCached?): Boolean {
        return appInfo != null && appInfo.validate()
    }

    private fun check(clientData: ClientDataCached?): Boolean {
        return clientData != null && clientData.validate()
    }

    private fun getFailedPlayerUrl(): String? {
        return getData().getFailedAppInfo()?.getPlayerUrl()
    }

    /**
     * @param client the one whose player it is, its lock held (see getPlayerDataExtractorSync)
     */
    private fun firstValidExtractor(client: AppClient?, vararg playerUrls: String?): PlayerDataExtractor {
        var idx = -1
        var actualTimestamp: String? = null
        var playerDataExtractor = restoreExtractor(client)

        if (playerDataExtractor != null && Helpers.equalsAny(
                playerUrls[MAIN], playerDataExtractor.playerUrl, getFailedPlayerUrl()
            )
        ) {
            return playerDataExtractor
        }

        val missing = if (isTcl(client)) mTclMissing else mWebMissing

        // Its source couldn't be got a while ago (e.g. its download failed): the one loaded instead goes on till it's tried again
        if (playerDataExtractor != null && missing.isOnHold(playerUrls[MAIN], REFRESH_RETRY_MS)) {
            return playerDataExtractor
        }

        // A new TV player that would be preprocessed now: one that's ready goes on meanwhile
        val standIn = if (isTcl(client)) getStandIn(client, playerUrls[MAIN], playerDataExtractor) else null

        if (standIn != null) {
            return standIn
        }

        // Why it's loaded: none was yet, YouTube's player changed, or the one before failed
        val loadReason = if (playerDataExtractor == null) LOAD_FIRST else LOAD_NEW_PLAYER
        // The app info's player isn't valid for want of its source, not for what it is (see PlayerDataExtractor#isPlayerMissing)
        var isMainMissing = false

        for (url in playerUrls) {
            idx++
            if (url == null) {
                continue
            }

            val reason = if (idx == MAIN) loadReason else if (idx == DATA) LOAD_LAST_WORKING else LOAD_BUILT_IN
            val load = FetchStages.begin("player JS load")
            // Told before it's loaded too: a start left inside the load says why it ran (WVE7ZKDD 22:18:13, 7ESEXE3B: a "player JS
            // load, still going" didn't say whether it was the run's first player or a new one)
            load.describe(reason)

            try {
                playerDataExtractor = newPlayerDataExtractor(client, url)
                persistExtractor(client, playerDataExtractor)
            } finally {
                load.end(reason)
            }

            if (FetchStages.time("player JS check", null) { playerDataExtractor!!.validate() }) {
                // Both at once: the other player's load may write them meanwhile
                synchronized(mFallbackSync) {
                    when (idx) {
                        MAIN -> {
                            getData().setAppInfo(mAppInfo)
                            getData().setFailedAppInfo(null)
                            missing.url = null
                        }
                        DATA, APP_CONST -> {
                            if (isMainMissing) {
                                // Not told as one that failed, which is never loaded again while it's the app info's: one interrupted
                                // download kept the player before it in use till the app was restarted. This one goes on in its
                                // place, and it's loaded again later, standing in for it again (see getStandIn).
                                missing.url = playerUrls[MAIN]
                                missing.sinceMs = System.currentTimeMillis()

                                // Under the TV player's lock, as it's set
                                if (isTcl(client) && Helpers.equals(playerUrls[MAIN], mStandInUsedFor)) {
                                    mStandInUsedFor = null
                                }
                            } else {
                                getData().setFailedAppInfo(mAppInfo)
                                getData().setAppInfo(null)
                            }
                        }
                    }
                }

                if (actualTimestamp != null) {
                    playerDataExtractor!!.setSignatureTimestamp(actualTimestamp)
                }

                break
            }

            // Try to fetch the actual timestamp for old players. Needed for history (tracking) and possibly more.
            // NOTE: the older player may not work on newer timestamp
            if (idx == MAIN) {
                actualTimestamp = playerDataExtractor!!.getSignatureTimestamp()
                isMainMissing = playerDataExtractor!!.isPlayerMissing()
            }
        }

        // The app's own url is a constant, never null: the loop loads a player
        return playerDataExtractor!!
    }

    /**
     * ... (doc)
     */
    private fun getStandIn(client: AppClient?, playerUrl: String?, loaded: PlayerDataExtractor?): PlayerDataExtractor? {
        if (playerUrl == null) {
            return null
        }

        // Standing in already: till the swap
        if (loaded != null && playerUrl == mStandInFor) {
            return loaded
        }

        if (playerUrl == mStandInUsedFor || getFailedPlayerUrl() != null) {
            return null
        }

        // The new one's n-function is there to load (e.g. preprocessed ahead of the refresh, see preparePlayerDataRefresh): no wait
        if (isPlayerPreprocessed(playerUrl)) {
            return null
        }

        val standInUrl = if (loaded != null) loaded.playerUrl else getLastTclPlayerUrl()

        // Nothing ready to stand in, or the same player: it's preprocessed now, and the stage says why
        if (standInUrl == null || standInUrl == playerUrl || !isPlayerPreprocessed(standInUrl)) {
            FetchStages.mark(
                STAGE_STAND_IN,
                if (standInUrl == null) STAND_IN_NONE_KEPT
                else if (standInUrl == playerUrl) STAND_IN_NONE_SAME
                else STAND_IN_NONE_NOT_PREPROCESSED
            )
            return null
        }

        // From disk, the last one that worked: its timestamp and nonce kept, its n-function loaded from the cache
        val standIn = loaded ?: newPlayerDataExtractor(client, standInUrl)
        val ageDays = getPlayerAgeDays(standIn.getSignatureTimestamp(), System.currentTimeMillis())
        val isValid = standIn.validate() && ageDays >= 0

        if (!isValid || ageDays > STAND_IN_MAX_AGE_DAYS) {
            FetchStages.mark(
                STAGE_STAND_IN,
                if (isValid) String.format(Locale.US, STAND_IN_NONE_OLD, ageDays) else STAND_IN_NONE_INVALID
            )
            return null
        }

        mStandInFor = playerUrl
        mStandInUsedFor = playerUrl
        mStandInClient = client
        mStandInReadyFor = null

        if (loaded == null) {
            persistExtractor(client, standIn)
        }

        val source = if (loaded != null) STAND_IN_LOADED else STAND_IN_LAST_WORKING
        FetchStages.mark(STAGE_STAND_IN, String.format(Locale.US, "%s, %d days old", source, ageDays))
        Log.d(TAG, String.format("The TV player %s (%s) stands in for %s while it's preprocessed", standInUrl, source, playerUrl))

        runInBackground {
            try {
                preprocessPlayerAhead(playerUrl)
            } finally {
                // Not one stood in for since (e.g. YouTube changed the player again meanwhile)
                if (playerUrl == mStandInFor) {
                    mStandInReadyFor = playerUrl
                    requestPlayerDataRefresh()
                }
            }
        }

        return standIn
    }

    /**
     * The stand-in's time is up, its player preprocessed (see getStandIn): the next call loads the player it stood in for
     *
     * @return the client it was for, null for no stand-in due its swap
     */
    private fun endStandIn(): AppClient? {
        // Mostly none: the refresh doesn't wait for a TV player's load (e.g. of a web client's refresh)
        if (!isStandInToSwap()) {
            return null
        }

        // As getStandIn sets them: a stand-in begun meanwhile for the app info's next player isn't cleared with this one
        synchronized(mTclPlayerSync) {
            if (!isStandInToSwap()) {
                return null
            }

            val client = mStandInClient
            mStandInFor = null
            mStandInReadyFor = null
            mStandInClient = null

            return client
        }
    }

    /**
     * How many days ago YouTube built the player, by its signature timestamp: the day's number since 1970 (20522 for 2026-03-10), a TV
     * player's with 3 more digits (20522001). -1 for none, or one of another form.
     */
    @VisibleForTesting
    protected open fun isPlayerPreprocessed(playerUrl: String): Boolean {
        return TclPlayerDataExtractor.isPreprocessed(playerUrl)
    }

    /**
     * Of the last TV player that worked, its timestamp and nonce kept on disk (see getStandIn). Null for none.
     */
    @VisibleForTesting
    protected open fun getLastTclPlayerUrl(): String? {
        return TclPlayerDataExtractor.getLastWorkingPlayerUrl()
    }

    @VisibleForTesting
    protected open fun runInBackground(task: Runnable) {
        RxHelper.runAsync(task)
    }

    /**
     * The refresh, which swaps the stand-in's player between fetches (see refreshPlayerData)
     */
    @VisibleForTesting
    protected open fun requestPlayerDataRefresh() {
        FormatInfoWrapper.refreshPlayerDataLater()
    }

    /**
     * From YouTube
     */
    @VisibleForTesting
    protected open fun fetchAppInfo(userAgent: String?): AppInfo? {
        return super.getAppInfo(userAgent)
    }

    /**
     * Its player loaded (downloaded and made ready, unless it's cached)
     */
    @VisibleForTesting
    protected open fun newPlayerDataExtractor(client: AppClient?, playerUrl: String): PlayerDataExtractor {
        return super.getPlayerDataExtractor(client, playerUrl)!!
    }

    private fun restoreExtractor(client: AppClient?): PlayerDataExtractor? {
        return if (isTcl(client)) mTclPlayerDataExtractor else mWebPlayerDataExtractor
    }

    private fun persistExtractor(client: AppClient?, extractor: PlayerDataExtractor?) {
        if (isTcl(client)) {
            mTclPlayerDataExtractor = extractor
        } else {
            mWebPlayerDataExtractor = extractor
        }
    }

    private class MissingPlayer {
        var url: String? = null
        var sinceMs: Long = 0

        /**
         * Not loaded again yet: the one loaded instead goes on
         */
        fun isOnHold(playerUrl: String?, retryMs: Long): Boolean {
            val heldMs = System.currentTimeMillis() - sinceMs

            // Not when the clock was set back since: it would wait for as long as the clock went back
            return playerUrl != null && playerUrl == url && heldMs >= 0 && heldMs < retryMs
        }
    }

    companion object {
        private val TAG = AppServiceCoreCached::class.java.simpleName
        private const val CACHE_REFRESH_PERIOD_MS = 10 * 60 * 60 * 1_000L // check updated core files every 10 hours

        /**
         * The app info this close to its refresh is got again in the background, with the player of its url (see refreshPlayerData): a
         * fetch doesn't load a new player then. On a Shield, one took 10.1 s of a video's start.
         */
        private const val REFRESH_AHEAD_MS = 60 * 60 * 1_000L

        /**
         * A refresh that failed isn't tried again sooner (e.g. no network)
         */
        private const val REFRESH_RETRY_MS = 10 * 60 * 1_000L

        /**
         * Why a player is loaded, the detail of its "player JS load" stage: the first of the run, YouTube's player changed (the app info's
         * url isn't the one loaded), or a fallback after the player of the app info's url failed (the last one that worked, the app's own)
         */
        internal const val LOAD_FIRST = "first of run"
        internal const val LOAD_NEW_PLAYER = "new player"
        internal const val LOAD_LAST_WORKING = "fallback: last working"
        internal const val LOAD_BUILT_IN = "fallback: built-in"

        /**
         * A moment of the fetch, in its player JS: a TV player stood in for the app info's new one (see getStandIn). Its detail says which
         * and how old it is, e.g. "loaded, 3 days old", "last working, 9 days old".
         */
        internal const val STAGE_STAND_IN = "player stand-in"
        internal const val STAND_IN_LOADED = "loaded"
        internal const val STAND_IN_LAST_WORKING = "last working"

        /**
         * None stood in, and the player is preprocessed now (see getStandIn): why, as the stage's detail, e.g. "none, no player kept". A
         * run's first player preprocessed 14 s again an hour and a half after the run before had (7B13891M), with nothing to tell whether
         * a player was kept, too old or not preprocessed.
         */
        internal const val STAND_IN_NONE_KEPT = "none, no player kept"
        internal const val STAND_IN_NONE_SAME = "none, the same player, not preprocessed"
        internal const val STAND_IN_NONE_NOT_PREPROCESSED = "none, the last one not preprocessed"
        internal const val STAND_IN_NONE_INVALID = "none, the last one invalid"
        internal const val STAND_IN_NONE_OLD = "none, %d days old"

        /**
         * The oldest a stand-in may be, by its signature timestamp: the day YouTube built it (see getStandIn)
         */
        @VisibleForTesting
        internal const val STAND_IN_MAX_AGE_DAYS = 14

        private const val DAY_MS = 24 * 60 * 60 * 1_000L

        /**
         * The index of the app info's player url in firstValidExtractor's urls
         */
        private const val MAIN = 0
        private const val DATA = 1
        private const val APP_CONST = 2

        @JvmStatic
        @VisibleForTesting
        fun getPlayerAgeDays(signatureTimestamp: String?, nowMs: Long): Int {
            if (signatureTimestamp == null || signatureTimestamp.length < 5) {
                return -1
            }

            val day = Helpers.parseInt(signatureTimestamp.substring(0, 5))
            val ageDays = nowMs / DAY_MS - day

            // A day ahead: the device's clock, or YouTube's time zone
            return if (day > 0 && ageDays >= -1) Math.max(0L, ageDays).toInt() else -1
        }
    }
}
