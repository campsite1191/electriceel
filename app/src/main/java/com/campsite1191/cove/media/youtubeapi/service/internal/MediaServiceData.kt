package com.campsite1191.cove.media.youtubeapi.service.internal

import android.content.Context
import android.util.Log
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.youtubeapi.app.PoTokenGate
import com.campsite1191.cove.media.youtubeapi.app.models.cached.AppInfoCached
import com.campsite1191.cove.media.youtubeapi.app.models.cached.ClientDataCached
import com.campsite1191.cove.media.youtubeapi.app.playerdata.PlayerExtractorCache
import com.campsite1191.cove.media.youtubeapi.app.potokencloud.PoTokenResponse
import com.campsite1191.cove.media.youtubeapi.videoinfo.V2.VideoInfoService
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.helpers.AppInfoHelpers
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.prefs.GlobalPreferences
import com.campsite1191.cove.util.prefs.SharedPreferencesBase
import java.util.UUID
import kotlinx.coroutines.Job

class MediaServiceData private constructor() {
    companion object {
        private val TAG = MediaServiceData::class.java.simpleName
        private const val FORMATS_NONE = 0
        const val FORMATS_ALL = Int.MAX_VALUE
        const val FORMATS_ADAPTIVE = 1
        const val FORMATS_URL = 1 shl 1
        const val FORMATS_EXTENDED_HLS = 1 shl 2
        const val CONTENT_NONE = 0
        const val CONTENT_MIXES = 1
        const val CONTENT_WATCHED_HOME = 1 shl 1
        const val CONTENT_WATCHED_SUBSCRIPTIONS = 1 shl 2
        const val CONTENT_SHORTS_HOME = 1 shl 3
        const val CONTENT_SHORTS_SEARCH = 1 shl 4

        // 1 << 5 was Watched in Watch later, which the Remove watched videos of the Watch later section replaced. Not reused: settings saved before keep it.
        const val CONTENT_SHORTS_SUBSCRIPTIONS = 1 shl 6

        /**
         * Shorts hidden from History, which has them on a row of their own since. Not read anymore, and not part of
         * [CONTENT_SHORTS_ALL]; the bit isn't reused: settings saved before keep it.
         */
        const val CONTENT_SHORTS_HISTORY = 1 shl 7
        const val CONTENT_UPCOMING_CHANNEL = 1 shl 8
        const val CONTENT_UPCOMING_HOME = 1 shl 9

        /**
         * Shorts hidden from Trending, which YouTube removed. Only part of [CONTENT_SHORTS_ALL_OLD]; the bit isn't reused.
         */
        internal const val CONTENT_SHORTS_TRENDING_OLD = 1 shl 10
        const val CONTENT_UPCOMING_SUBSCRIPTIONS = 1 shl 11
        const val CONTENT_STREAMS_SUBSCRIPTIONS = 1 shl 12
        const val CONTENT_SHORTS_CHANNEL = 1 shl 13
        const val CONTENT_SHORTS_NEWS = 1 shl 14
        const val CONTENT_MUSIC_HOME = 1 shl 15
        const val CONTENT_GAMING_HOME = 1 shl 16
        const val CONTENT_SPORTS_HOME = 1 shl 17
        const val CONTENT_NEWS_HOME = 1 shl 18
        const val CONTENT_TECH_HOME = 1 shl 19
        const val CONTENT_SHORTS_GAMING = 1 shl 20
        const val CONTENT_SHORTS_MUSIC = 1 shl 21
        const val CONTENT_SHORTS_SPORTS = 1 shl 22
        const val CONTENT_SHORTS_LIVE = 1 shl 23
        const val CONTENT_SHORTS_MY_VIDEOS = 1 shl 24
        const val CONTENT_NON_GAMING_GAMING = 1 shl 25

        /**
         * The row of Shorts History hidden: History is the grid of its videos (see ContentService.getHistoryVideos) rather than its rows.
         * Read by the app. Off by default, and not part of [CONTENT_SHORTS_ALL], like History's shorts before it.
         */
        const val CONTENT_SHORTS_HISTORY_ROW = 1 shl 26

        /**
         * The stations of every section: the live streams YouTube marks "STATION" (see TileItem.isStation). Off by default.
         */
        const val CONTENT_STATIONS = 1 shl 27

        /**
         * Hide shorts everywhere, before Gaming, Music, Sports, Live and My videos had their own options
         */
        private const val CONTENT_SHORTS_ALL_OLD = CONTENT_SHORTS_HOME or CONTENT_SHORTS_SEARCH or
                CONTENT_SHORTS_SUBSCRIPTIONS or CONTENT_SHORTS_HISTORY or CONTENT_SHORTS_TRENDING_OLD or
                CONTENT_SHORTS_CHANNEL or CONTENT_SHORTS_NEWS
        const val CONTENT_SHORTS_ALL =
            (CONTENT_SHORTS_ALL_OLD and (CONTENT_SHORTS_TRENDING_OLD or CONTENT_SHORTS_HISTORY).inv()) or CONTENT_SHORTS_GAMING or
                    CONTENT_SHORTS_MUSIC or CONTENT_SHORTS_SPORTS or CONTENT_SHORTS_LIVE or CONTENT_SHORTS_MY_VIDEOS

        /**
         * The watched videos of Home and Subscriptions, which the watched quick toggle turns off and on
         */
        const val CONTENT_WATCHED_ALL = CONTENT_WATCHED_HOME or CONTENT_WATCHED_SUBSCRIPTIONS
        const val CONTENT_HIDDEN_DEFAULT = CONTENT_MIXES or CONTENT_STATIONS
        private var sInstance: MediaServiceData? = null

        @JvmStatic
        fun instance(): MediaServiceData {
            if (sInstance == null) {
                if (!GlobalPreferencesEntryPoint.isInitialized() && !Helpers.isJUnitTest()) {
                    throw IllegalStateException("Can't init MediaServiceData. GlobalPreferences isn't initialized yet.")
                }
                sInstance = MediaServiceData()
            }

            return sInstance!!
        }

        /**
         * @param isShortsShown the Shorts quick toggle is enabled and off
         * @param isWatchedShown the watched quick toggle is enabled and off
         */
        @JvmStatic
        fun getHiddenContent(hiddenContent: Int, isShortsShown: Boolean, isWatchedShown: Boolean): Int {
            var result = hiddenContent

            if (isShortsShown) {
                result = result and CONTENT_SHORTS_ALL.inv()
            }

            if (isWatchedShown) {
                result = result and CONTENT_WATCHED_ALL.inv()
            }

            return result
        }

        /**
         * Shorts hidden everywhere stay hidden everywhere, in the sections that got their own option too
         */
        @JvmStatic
        fun migrateShortsSections(hiddenContent: Int): Int {
            return if ((hiddenContent and CONTENT_SHORTS_ALL_OLD) == CONTENT_SHORTS_ALL_OLD) {
                hiddenContent or CONTENT_SHORTS_ALL
            } else {
                hiddenContent
            }
        }

        /**
         * The ordered ones that are clients, once, then the other clients in their default order
         */
        @JvmStatic
        fun orderClients(ordered: List<String>?, defaultOrder: List<String>): List<String> {
            val result: MutableList<String> = ArrayList()

            if (ordered != null) {
                for (client in ordered) {
                    if (defaultOrder.contains(client) && !result.contains(client)) {
                        result.add(client)
                    }
                }
            }

            for (client in defaultOrder) {
                if (!result.contains(client)) {
                    result.add(client)
                }
            }

            return result
        }
    }

    private var mScreenId: String? = null
    private var mDeviceId: String? = null
    private var mOldAppVersion: String? = null
    private var mVideoInfoType: Int = 0

    /**
     * The clients at the attestation wall, asked last till then (see VideoInfoService#onAttestationWall): "WEB:1796264039279,…", the
     * device's clock. Null for none.
     */
    private var mAttestationWalls: String? = null
    private var mVisitorCookie: String? = null
    private var mEnabledFormats: Int = 0
    private var mHiddenContent: Int = 0
    private var mPersistAction: Job? = null
    private val mPersistLock: Any = Any()
    private var mCachedPrefs: MediaServiceCache? = null
    private var mGlobalPrefs: GlobalPreferences? = null
    private var mPoToken: PoTokenResponse? = null
    private var mAppInfo: AppInfoCached? = null
    private var mFailedAppInfo: AppInfoCached? = null
    private var mPlayerExtractorCache: PlayerExtractorCache? = null
    private var mTclPlayerExtractorCache: PlayerExtractorCache? = null
    private var mClientData: ClientDataCached? = null
    private var mIsMoreSubtitlesUnlocked: Boolean = false
    private var mIsLegacyUIEnabled: Boolean = false
    private var mDataApiKey: String? = null
    private var mIsShortsQuickToggleEnabled: Boolean = false
    private var mIsShortsQuickToggleHiding: Boolean = false
    private var mIsWatchedQuickToggleEnabled: Boolean = false
    private var mIsWatchedQuickToggleHiding: Boolean = false
    private var mClientOrder: MutableList<String> = ArrayList()
    private var mKeptAuthHeader: String? = null
    private var mKeptTvPoToken: String? = null

    private class MediaServiceCache(context: Context?) : SharedPreferencesBase(context, PREF_NAME, true) {
        companion object {
            private const val PREF_NAME = "MediaServiceCache"
            private const val MEDIA_SERVICE_CACHE = "media_service_cache"
        }

        fun getMediaServiceCache(): String? {
            return getString(MEDIA_SERVICE_CACHE, null)
        }

        fun setMediaServiceCache(cache: String?) {
            putString(MEDIA_SERVICE_CACHE, cache)
        }
    }

    init {
        if (Helpers.isJUnitTest()) {
            Log.d(TAG, "JUnit test is running. Skipping data restore...")
            mEnabledFormats = FORMATS_ALL // Debug
            mVideoInfoType = -1 // Required for testing
        } else {
            mGlobalPrefs = GlobalPreferencesEntryPoint.from(GlobalPreferencesEntryPoint.context())
            mCachedPrefs = MediaServiceCache(mGlobalPrefs!!.context)

            restoreData()
            restoreCachedData()
        }
    }

    fun getScreenId(): String? = mScreenId

    fun setScreenId(screenId: String?) {
        mScreenId = screenId
        persistData()
    }

    /**
     * Unique per app instance
     */
    fun getDeviceId(): String {
        if (mDeviceId == null) {
            mDeviceId = UUID.randomUUID().toString()
            persistData()
        }

        return mDeviceId!!
    }

    fun setDeviceId(deviceId: String?) {
        mDeviceId = deviceId
        persistData()
    }

    var videoInfoType: Int
        get() = mVideoInfoType
        set(value) {
            mVideoInfoType = value
            persistData()
        }

    fun getAttestationWalls(): String? = mAttestationWalls

    fun setAttestationWalls(attestationWalls: String?) {
        mAttestationWalls = attestationWalls
        persistData()
    }

    internal var playerExtractorCache: PlayerExtractorCache?
        get() = mPlayerExtractorCache
        set(playerCache) {
            mPlayerExtractorCache = playerCache
            persistData()
        }

    internal var tclPlayerExtractorCache: PlayerExtractorCache?
        get() = mTclPlayerExtractorCache
        set(playerCache) {
            mTclPlayerExtractorCache = playerCache
            persistData()
        }

    fun getVisitorCookie(): String? = mVisitorCookie

    fun setVisitorCookie(visitorCookie: String?) {
        mVisitorCookie = visitorCookie
        persistData()
    }

    fun isFormatEnabled(formats: Int): Boolean {
        if (mEnabledFormats == FORMATS_NONE) {
            setFormatEnabled(FORMATS_ADAPTIVE, true)
        }

        return (mEnabledFormats and formats) == formats
    }

    fun setFormatEnabled(formats: Int, enable: Boolean) {
        if (enable) {
            mEnabledFormats = mEnabledFormats or formats
        } else {
            mEnabledFormats = mEnabledFormats and formats.inv()
        }

        persistData()

        FormatInfoWrapper.invalidateCache()
    }

    /**
     * Hidden now. While the Shorts quick toggle is enabled and off, none of the Shorts options apply. The same goes for the
     * watched quick toggle and the watched options.
     */
    fun isContentHidden(content: Int): Boolean {
        return (getHiddenContent() and content) == content
    }

    /**
     * Chosen in the settings, whether the Shorts and watched quick toggles are on or off
     */
    fun isContentHiddenInSettings(content: Int): Boolean {
        return (mHiddenContent and content) == content
    }

    /**
     * All the CONTENT_* chosen in the settings, whether the Shorts and watched quick toggles are on or off
     */
    fun getHiddenContentInSettings(): Int = mHiddenContent

    fun setHiddenContentInSettings(content: Int) {
        mHiddenContent = content

        persistData()
    }

    private fun getHiddenContent(): Int {
        return getHiddenContent(mHiddenContent, mIsShortsQuickToggleEnabled && !mIsShortsQuickToggleHiding, isWatchedQuickToggleShowing())
    }

    /**
     * A button on the main screen turns the Shorts options off and on, as they're set
     */
    fun isShortsQuickToggleEnabled(): Boolean = mIsShortsQuickToggleEnabled

    fun setShortsQuickToggleEnabled(enable: Boolean) {
        mIsShortsQuickToggleEnabled = enable

        persistData()
    }

    /**
     * The quick toggle is on: the Shorts options apply (while it's enabled)
     */
    fun isShortsQuickToggleHiding(): Boolean = mIsShortsQuickToggleHiding

    fun setShortsQuickToggleHiding(hide: Boolean) {
        mIsShortsQuickToggleHiding = hide

        persistData()
    }

    /**
     * A button on the main screen turns the watched options off and on, as they're set. The app's own watched options
     * (e.g. the subscription groups) go by it too (see isWatchedQuickToggleShowing).
     */
    fun isWatchedQuickToggleEnabled(): Boolean = mIsWatchedQuickToggleEnabled

    fun setWatchedQuickToggleEnabled(enable: Boolean) {
        mIsWatchedQuickToggleEnabled = enable

        persistData()
    }

    /**
     * The watched quick toggle is on: the watched options apply (while it's enabled)
     */
    fun isWatchedQuickToggleHiding(): Boolean = mIsWatchedQuickToggleHiding

    fun setWatchedQuickToggleHiding(hide: Boolean) {
        mIsWatchedQuickToggleHiding = hide

        persistData()
    }

    /**
     * The watched quick toggle is enabled and off: none of the watched options apply
     */
    fun isWatchedQuickToggleShowing(): Boolean {
        return mIsWatchedQuickToggleEnabled && !mIsWatchedQuickToggleHiding
    }

    fun setContentHidden(content: Int, hide: Boolean) {
        if (hide) {
            mHiddenContent = mHiddenContent or content
        } else {
            mHiddenContent = mHiddenContent and content.inv()
        }

        persistData()
    }

    internal var poToken: PoTokenResponse?
        get() = mPoToken
        set(poToken) {
            mPoToken = poToken

            persistData()
        }

    fun getAppInfo(): AppInfoCached? = mAppInfo

    fun setAppInfo(appInfo: AppInfoCached?) {
        if (Helpers.equals(mAppInfo, appInfo)) {
            return
        }

        mAppInfo = appInfo

        persistData()
    }

    fun getFailedAppInfo(): AppInfoCached? = mFailedAppInfo

    fun setFailedAppInfo(appInfo: AppInfoCached?) {
        if (Helpers.equals(mFailedAppInfo, appInfo)) {
            return
        }

        mFailedAppInfo = appInfo

        persistData()
    }

    fun getClientData(): ClientDataCached? = mClientData

    fun setClientData(clientData: ClientDataCached?) {
        mClientData = clientData

        persistData()
    }

    fun isMoreSubtitlesUnlocked(): Boolean = mIsMoreSubtitlesUnlocked

    fun setMoreSubtitlesUnlocked(unlock: Boolean) {
        mIsMoreSubtitlesUnlocked = unlock
        persistData()

        FormatInfoWrapper.invalidateCache()
    }

    fun isPotSupported(): Boolean {
        return PoTokenGate.isPotSupported()
    }

    var isLegacyUIEnabled: Boolean
        get() = mIsLegacyUIEnabled
        set(enable) {
            mIsLegacyUIEnabled = enable

            persistData()
        }

    /**
     * The user's own YouTube Data API key, null when not set
     */
    var dataApiKey: String?
        get() = mDataApiKey
        set(key) {
            mDataApiKey = if (key != null && key.trim().isNotEmpty()) key.trim() else null

            persistData()
        }

    /**
     * The authorization header a run made, for the next one (see KeptTokens)
     */
    var keptAuthHeader: String?
        get() = mKeptAuthHeader
        set(keptAuthHeader) {
            mKeptAuthHeader = keptAuthHeader

            persistData()
        }

    /**
     * The TV client's poToken a run made, for the next one (see KeptTokens)
     */
    var keptTvPoToken: String?
        get() = mKeptTvPoToken
        set(keptTvPoToken) {
            mKeptTvPoToken = keptTvPoToken

            persistData()
        }

    /**
     * The names of the clients in the order they're tried to get the formats of a video: the order chosen in the settings, then the
     * ones not in it (e.g. new ones), in their default order
     */
    fun getClientOrder(): List<String> {
        return orderClients(mClientOrder, VideoInfoService.getDefaultClientOrder())
    }

    /**
     * Not kept when it's the default order: a change of the default one applies then. The first one is tried next.
     */
    fun setClientOrder(clients: List<String>?) {
        val defaultOrder = VideoInfoService.getDefaultClientOrder()
        val order = orderClients(clients, defaultOrder)

        mClientOrder = if (order == defaultOrder) ArrayList() else ArrayList(order)

        persistData()

        VideoInfoService.instance().resetClient()
        FormatInfoWrapper.invalidateCache()
    }

    private fun restoreData() {
        val data = mGlobalPrefs!!.getMediaServiceData()

        val split = Helpers.splitData(data)

        val appVersion = AppInfoHelpers.getAppVersionName(mGlobalPrefs!!.context!!)

        // null for ScreenItem
        mScreenId = Helpers.parseStr(split, 1)
        mDeviceId = Helpers.parseStr(split, 2)
        // String lastPlayerUrl = AppConstants.playerUrls.get(0); // fallback url for nfunc extractor
        mOldAppVersion = Helpers.parseStr(split, 3)
        mVideoInfoType = Helpers.parseInt(split, 4, -1)
        // mSkipAuth = Helpers.parseBoolean(split, 5);
        // entries here moved to the cache
        mEnabledFormats = Helpers.parseInt(split, 11, FORMATS_ADAPTIVE)
        // null
        mPoToken = Helpers.parseItem(split, 14) { PoTokenResponse.fromString(it!!) }
        mAppInfo = Helpers.parseItem(split, 15) { AppInfoCached.fromString(it) }
        // mPlayerData = Helpers.parseItem(split, 16, PlayerDataCached::fromString);
        mClientData = Helpers.parseItem(split, 17) { ClientDataCached.fromString(it) }
        mHiddenContent = Helpers.parseInt(split, 18, CONTENT_HIDDEN_DEFAULT)
        mIsMoreSubtitlesUnlocked = Helpers.parseBoolean(split, 19)
        // mIsPremiumFixEnabled = Helpers.parseBoolean(split, 20);
        mVisitorCookie = Helpers.parseStr(split, 21)
        // mIsLegacyUIEnabled = Helpers.parseBoolean(split, 23);
        mFailedAppInfo = Helpers.parseItem(split, 24) { AppInfoCached.fromString(it) }
        mIsLegacyUIEnabled = Helpers.parseBoolean(split, 25)
        mDataApiKey = Helpers.parseStr(split, 26)
        mIsShortsQuickToggleEnabled = Helpers.parseBoolean(split, 27)
        mIsShortsQuickToggleHiding = Helpers.parseBoolean(split, 28)
        val isShortsSectionsMigrated = Helpers.parseBoolean(split, 29)
        mClientOrder = Helpers.parseStrList(split, 30)
        mKeptAuthHeader = Helpers.parseStr(split, 31)
        mKeptTvPoToken = Helpers.parseStr(split, 32)
        mIsWatchedQuickToggleEnabled = Helpers.parseBoolean(split, 33)
        mIsWatchedQuickToggleHiding = Helpers.parseBoolean(split, 34)
        mAttestationWalls = Helpers.parseStr(split, 35)

        if (!isShortsSectionsMigrated) {
            mHiddenContent = migrateShortsSections(mHiddenContent)
        }

        val isAppUpdated = mOldAppVersion != null && !Helpers.equals(mOldAppVersion, appVersion)

        if (isAppUpdated) {
            resetSensitiveData()
        }

        mOldAppVersion = appVersion
    }

    private fun restoreCachedData() {
        val cache = mCachedPrefs!!.getMediaServiceCache()

        val split = Helpers.splitData(cache)

        mPlayerExtractorCache = Helpers.parseItem(split, 11) { PlayerExtractorCache.fromString(it!!) }
        mTclPlayerExtractorCache = Helpers.parseItem(split, 12) { PlayerExtractorCache.fromString(it!!) }
    }

    private fun persistDataInt() {
        if (mGlobalPrefs == null) {
            return
        }

        mGlobalPrefs!!.setMediaServiceData(
            Helpers.mergeData(
                null, mScreenId, mDeviceId, mOldAppVersion,
                mVideoInfoType, null, null, null, null, null,
                null, mEnabledFormats, null, null, mPoToken, mAppInfo,
                null, mClientData, mHiddenContent, mIsMoreSubtitlesUnlocked,
                null, mVisitorCookie, null, null, mFailedAppInfo, mIsLegacyUIEnabled, mDataApiKey,
                mIsShortsQuickToggleEnabled, mIsShortsQuickToggleHiding, true,
                if (mClientOrder.isEmpty()) null else mClientOrder, mKeptAuthHeader, mKeptTvPoToken,
                mIsWatchedQuickToggleEnabled, mIsWatchedQuickToggleHiding, mAttestationWalls
            )
        )
    }

    private fun persistCachedDataInt() {
        if (mCachedPrefs == null) {
            return
        }

        mCachedPrefs!!.setMediaServiceCache(
            Helpers.mergeData(
                null, null, null, null, null, null,
                null, null, null, null, null, mPlayerExtractorCache, mTclPlayerExtractorCache
            )
        )
    }

    fun persistNow() {
        persistData()
    }

    private fun persistData() {
        Coroutines.disposeActions(mPersistAction)

        mPersistAction = Coroutines.runAsync(this::persistAllInt)
    }

    /**
     * One write at a time, each taking the data as it is when it starts: the one that runs last writes the newest
     */
    private fun persistAllInt() {
        synchronized(mPersistLock) {
            persistDataInt()
            persistCachedDataInt()
        }
    }

    private fun resetSensitiveData() {
        mVideoInfoType = -1
        mFailedAppInfo = null
    }
}
