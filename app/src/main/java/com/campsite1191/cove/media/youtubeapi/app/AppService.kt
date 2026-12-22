package com.campsite1191.cove.media.youtubeapi.app

import com.campsite1191.cove.di.GlobalPreferencesEntryPoint

import android.content.Context
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.prefs.GlobalPreferences
import com.campsite1191.cove.media.youtubeapi.app.models.AppInfo
import com.campsite1191.cove.media.youtubeapi.app.models.TvConfig
import com.campsite1191.cove.media.youtubeapi.app.models.cached.AppInfoCached
import com.campsite1191.cove.media.youtubeapi.app.playerdata.PlayerDataExtractor
import com.campsite1191.cove.media.youtubeapi.auth.V1.AuthApi
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import java.util.ArrayList
import java.util.Collections

class AppService private constructor() {
    private val mAppServiceCore: AppServiceCore = AppServiceCoreCached()

    /**
     * Read without the lock: a call doesn't wait for another one's player load (see getClientPlaybackNonce)
     */
    @Volatile
    private var mClientPlaybackNonce: String? = null

    /**
     * Extracts signature used in music videos
     */
    fun extractSig(sParam: String?): String? {
        if (sParam == null) {
            return null
        }

        return extractSig(listOf(sParam))!![0]
    }

    /**
     * Extracts signature used in music videos
     */
    fun extractSig(sParams: List<String?>?): List<String?>? {
        val playerDataExtractor = mAppServiceCore.getPlayerDataExtractor() ?: return null

        return playerDataExtractor.extractSig(sParams ?: return null)
    }

    fun extractNSig(nParam: String?): String? {
        if (nParam == null) {
            return null
        }

        val playerDataExtractor = mAppServiceCore.getPlayerDataExtractor() ?: return null

        return playerDataExtractor.extractNSig(nParam)
    }

    /**
     * nParams - throttle params<br></br>
     * sParams - signature used in music videos
     */
    fun bulkSigExtract(
        nParams: List<String?>?,
        sParams: List<String?>?,
    ): Pair<List<String?>?, List<String?>?>? {
        return bulkSigExtract(null, nParams, sParams)
    }

    /**
     * nParams - throttle params<br></br>
     * sParams - signature used in music videos
     */
    fun bulkSigExtract(
        client: AppClient?,
        nParams: List<String?>?,
        sParams: List<String?>?,
    ): Pair<List<String?>?, List<String?>?>? {
        if (Helpers.allNulls(nParams, sParams)) {
            return null
        }

        val playerDataExtractor = mAppServiceCore.getPlayerDataExtractor(client) ?: return null

        return playerDataExtractor.bulkSigExtract(nParams, sParams)
    }

    fun extractNSig(nParams: List<String?>?): List<String?>? {
        if (Helpers.allNulls(nParams)) {
            return null
        }

        val result: MutableList<String?> = ArrayList()

        var previousNParam: String? = null
        var previousNSig: String? = null

        for (nParam in nParams!!) {
            if (Helpers.equals(nParam, previousNParam)) {
                result.add(previousNSig)
                continue
            }

            val nSig = extractNSig(nParam)

            result.add(nSig)

            previousNParam = nParam
            previousNSig = nSig
        }

        return result
    }

    /**
     * NOTE: Unique per video info instance<br></br>
     * A nonce is a unique value chosen by an entity in a protocol, and it is used to protect that entity against attacks which fall under the very large umbrella of "replay".
     */
    fun getClientPlaybackNonce(): String? {
        return getClientPlaybackNonce(null)
    }

    /**
     * NOTE: Unique per video info instance<br></br>
     * A nonce is a unique value chosen by an entity in a protocol, and it is used to protect that entity against attacks which fall under the very large umbrella of "replay".
     */
    fun getClientPlaybackNonce(client: AppClient?): String? {
        val nonce = mClientPlaybackNonce

        if (nonce != null) {
            return nonce
        }

        // Not under the lock: the TV request held it for the subtitles' web player load (3.5 s on a cold start with a new player). The
        // player's load waits on that player's lock only.
        val playerDataExtractor = mAppServiceCore.getPlayerDataExtractor(client) ?: return null

        synchronized(this) {
            // One per video: a call that got here first made it
            if (mClientPlaybackNonce == null) {
                mClientPlaybackNonce = playerDataExtractor.createClientPlaybackNonce()
            }

            return mClientPlaybackNonce
        }
    }

    fun resetClientPlaybackNonce() {
        mClientPlaybackNonce = null
    }

    /**
     * The nonce of the last player request, null when none is made yet: not made here
     */
    fun peekClientPlaybackNonce(): String? {
        return mClientPlaybackNonce
    }

    /**
     * The nonce of the video playing again, after a player request for another one (see FormatInfoWrapper#prefetchFormatInfo): its
     * history goes with the nonce of its own request (see TrackingService#updateWatchTime)
     */
    fun setClientPlaybackNonce(nonce: String?) {
        mClientPlaybackNonce = nonce
    }

    /**
     * Constant used in [AuthApi]
     */
    fun getClientId(): String? {
        return mAppServiceCore.getClientId()
    }

    /**
     * Constant used in [AuthApi]
     */
    fun getClientSecret(): String? {
        return mAppServiceCore.getClientSecret()
    }

    /**
     * Used in get_video_info
     */
    fun getSignatureTimestamp(): String? {
        return getSignatureTimestamp(null)
    }

    /**
     * Used in get_video_info
     */
    fun getSignatureTimestamp(client: AppClient?): String? {
        return mAppServiceCore.getPlayerDataExtractor(client).getSignatureTimestamp()
    }

    /**
     * Used with get_video_info, anonymous search and suggestions
     */
    fun getVisitorData(): String? {
        return mAppServiceCore.getVisitorData()
    }

    fun invalidateCache() {
        mAppServiceCore.invalidateCache()
    }

    fun refreshCacheIfNeeded() {
        mAppServiceCore.refreshCacheIfNeeded()
    }

    /**
     * Gets the player's data ready for the client's formats, ahead of the first video (e.g. while the user browses)
     */
    fun warmUpPlayerData(client: AppClient?) {
        mAppServiceCore.getPlayerDataExtractor(client).warmUp()
    }

    /**
     * Visitor data is bound to specific js files versions.<br></br>
     * After reset user will get the latest js file versions.
     */
    fun invalidateVisitorData() {
        mAppServiceCore.invalidateVisitorData()
    }

    fun isPlayerCacheActual(): Boolean {
        return mAppServiceCore.isPlayerCacheActual()
    }

    /**
     * The client's player data is ready for its first extraction (see warmUpPlayerData)
     */
    fun isPlayerDataWarm(client: AppClient?): Boolean {
        return mAppServiceCore.isPlayerDataWarm(client)
    }

    /**
     * The app info is due its refresh within the hour, or past it, or a new TV player another one stood in for is preprocessed, due its
     * swap (see refreshPlayerData)
     */
    fun isPlayerDataToRefresh(): Boolean {
        return mAppServiceCore.isPlayerDataToRefresh()
    }

    /**
     * Gets the app info again before it's due, and loads the player of its url if YouTube changed it, in the background: otherwise the
     * next fetch does, and a new player's load took 10 s of a start on a Shield. Not while a fetch runs: its request and its decipher
     * would go by different players.
     */
    fun refreshPlayerData(client: AppClient?) {
        mAppServiceCore.refreshPlayerData(client)
    }

    /**
     * Before the refresh, while fetches run (see refreshPlayerData): the app info got again, and the player of a new url made ready, a
     * load of seconds. The refresh puts them in use.
     */
    fun preparePlayerDataRefresh(client: AppClient?) {
        mAppServiceCore.preparePlayerDataRefresh(client)
    }

    fun getContext(): Context {
        val context = GlobalPreferencesEntryPoint.context()

        if (context == null) {
            throw IllegalStateException("The Context isn't initialized yet")
        }

        return context
    }

    fun getTvConfig(): TvConfig? {
        return mAppServiceCore.getTvConfig()
    }

    fun getAppInfo(userAgent: String?): AppInfo? {
        return mAppServiceCore.getAppInfo(userAgent)
    }

    companion object {
        private var sInstance: AppService? = null

        @JvmStatic
        fun instance(): AppService {
            if (sInstance == null) {
                sInstance = AppService()
            }

            return sInstance!!
        }
    }
}

/**
 * The player url as a property, as the cached app infos are read (see MediaServiceData#getAppInfo): the getters of AppInfo stay
 * functions, as its subclasses override them.
 */
val AppInfoCached.playerUrl: String?
    get() = getPlayerUrl()
