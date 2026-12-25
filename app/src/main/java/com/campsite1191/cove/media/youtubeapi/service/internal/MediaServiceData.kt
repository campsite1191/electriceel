package com.campsite1191.cove.media.youtubeapi.service.internal

import android.content.Context
import android.util.Log
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.youtubeapi.app.PoTokenGate
import com.campsite1191.cove.media.youtubeapi.app.models.cached.AppInfoCached
import com.campsite1191.cove.media.youtubeapi.app.models.cached.ClientDataCached
import com.campsite1191.cove.media.youtubeapi.app.playerdata.PlayerExtractorCache
import com.campsite1191.cove.media.youtubeapi.app.potokencloud.PoTokenResponse
import com.campsite1191.cove.media.youtubeapi.videoinfo.VideoInfoService
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.helpers.AppInfoHelpers
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.prefs.GlobalPreferences
import com.campsite1191.cove.util.prefs.SharedPreferencesBase
import java.util.UUID
import kotlinx.coroutines.Job
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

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
        private var singleton: MediaServiceData? = null

        val instance: MediaServiceData
            get() {

                if (singleton == null) {
                    if (!GlobalPreferencesEntryPoint.isInitialized() && !Helpers.isJUnitTest()) {
                        throw IllegalStateException("Can't init MediaServiceData. GlobalPreferences isn't initialized yet.")
                    }
                    singleton = MediaServiceData()
                }

                return requireNotNull(singleton)
                    }

        /**
         * @param isShortsShown the Shorts quick toggle is enabled and off
         * @param isWatchedShown the watched quick toggle is enabled and off
         */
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
        fun migrateShortsSections(hiddenContent: Int): Int = if ((hiddenContent and CONTENT_SHORTS_ALL_OLD) == CONTENT_SHORTS_ALL_OLD) {
            hiddenContent or CONTENT_SHORTS_ALL
        } else {
            hiddenContent
        }

        /**
         * The ordered ones that are clients, once, then the other clients in their default order
         */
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

    private var screenIdValue: String? = null
    private var deviceIdValue: String? = null
    private var oldAppVersion: String? = null
    private var videoInfoTypeValue: Int = 0

    /**
     * The clients at the attestation wall, asked last till then (see VideoInfoService#onAttestationWall): "WEB:1796264039279,…", the
     * device's clock. Null for none.
     */
    private var attestationWallsValue: String? = null
    private var visitorCookieValue: String? = null
    private var enabledFormats: Int = 0
    private var hiddenContentValue: Int = 0
    private var persistAction: Job? = null
    private val persistLock: ReentrantLock = ReentrantLock()
    private var cachedPrefs: MediaServiceCache? = null
    private var globalPrefs: GlobalPreferences? = null
    private var poTokenValue: PoTokenResponse? = null
    private var appInfoValue: AppInfoCached? = null
    private var failedAppInfoValue: AppInfoCached? = null
    private var playerExtractorCacheValue: PlayerExtractorCache? = null
    private var tclPlayerExtractorCacheValue: PlayerExtractorCache? = null
    private var clientDataValue: ClientDataCached? = null
    private var isMoreSubtitlesUnlockedValue: Boolean = false
    private var isLegacyUIEnabledValue: Boolean = false
    private var dataApiKeyValue: String? = null
    private var isShortsQuickToggleEnabledValue: Boolean = false
    private var isShortsQuickToggleHidingValue: Boolean = false
    private var isWatchedQuickToggleEnabledValue: Boolean = false
    private var isWatchedQuickToggleHidingValue: Boolean = false
    private var clientOrderValue: MutableList<String> = ArrayList()
    private var keptAuthHeaderValue: String? = null
    private var keptTvPoTokenValue: String? = null

    private class MediaServiceCache(context: Context?) : SharedPreferencesBase(context, PREF_NAME, true) {
        companion object {
            private const val PREF_NAME = "MediaServiceCache"
            private const val MEDIA_SERVICE_CACHE = "media_service_cache"
        }

        val mediaServiceCache: String? get() = getString(MEDIA_SERVICE_CACHE, null)

        fun updateMediaServiceCache(cache: String?) {
            putString(MEDIA_SERVICE_CACHE, cache)
        }
    }

    init {
        if (Helpers.isJUnitTest()) {
            Log.d(TAG, "JUnit test is running. Skipping data restore...")
            enabledFormats = FORMATS_ALL // Debug
            videoInfoTypeValue = -1 // Required for testing
        } else {
            globalPrefs = GlobalPreferencesEntryPoint.from(GlobalPreferencesEntryPoint.context())
            cachedPrefs = MediaServiceCache(requireNotNull(globalPrefs).context)

            restoreData()
            restoreCachedData()
        }
    }

    val screenId: String? get() = screenIdValue

    fun updateScreenId(screenId: String?) {
        screenIdValue = screenId
        persistData()
    }

    /**
     * Unique per app instance
     */
    val deviceId: String get() {
        if (deviceIdValue == null) {
            deviceIdValue = UUID.randomUUID().toString()
            persistData()
        }

        return requireNotNull(deviceIdValue)
    }

    fun updateDeviceId(deviceId: String?) {
        deviceIdValue = deviceId
        persistData()
    }

    var videoInfoType: Int
        get() = videoInfoTypeValue
        set(value) {
            videoInfoTypeValue = value
            persistData()
        }

    val attestationWalls: String? get() = attestationWallsValue

    fun updateAttestationWalls(attestationWalls: String?) {
        attestationWallsValue = attestationWalls
        persistData()
    }

    internal var playerExtractorCache: PlayerExtractorCache?
        get() = playerExtractorCacheValue
        set(playerCache) {
            playerExtractorCacheValue = playerCache
            persistData()
        }

    internal var tclPlayerExtractorCache: PlayerExtractorCache?
        get() = tclPlayerExtractorCacheValue
        set(playerCache) {
            tclPlayerExtractorCacheValue = playerCache
            persistData()
        }

    val visitorCookie: String? get() = visitorCookieValue

    fun updateVisitorCookie(visitorCookie: String?) {
        visitorCookieValue = visitorCookie
        persistData()
    }

    fun isFormatEnabled(formats: Int): Boolean {
        if (enabledFormats == FORMATS_NONE) {
            setFormatEnabled(FORMATS_ADAPTIVE, true)
        }

        return (enabledFormats and formats) == formats
    }

    fun setFormatEnabled(formats: Int, enable: Boolean) {
        if (enable) {
            enabledFormats = enabledFormats or formats
        } else {
            enabledFormats = enabledFormats and formats.inv()
        }

        persistData()

        FormatInfoWrapper.invalidateCache()
    }

    /**
     * Hidden now. While the Shorts quick toggle is enabled and off, none of the Shorts options apply. The same goes for the
     * watched quick toggle and the watched options.
     */
    fun isContentHidden(content: Int): Boolean = (hiddenContent and content) == content

    /**
     * Chosen in the settings, whether the Shorts and watched quick toggles are on or off
     */
    fun isContentHiddenInSettings(content: Int): Boolean = (hiddenContentValue and content) == content

    /**
     * All the CONTENT_* chosen in the settings, whether the Shorts and watched quick toggles are on or off
     */
    val hiddenContentInSettings: Int get() = hiddenContentValue

    fun updateHiddenContentInSettings(content: Int) {
        hiddenContentValue = content

        persistData()
    }

    private val hiddenContent: Int get() = getHiddenContent(hiddenContentValue, isShortsQuickToggleEnabledValue && !isShortsQuickToggleHidingValue, isWatchedQuickToggleShowing())

    /**
     * A button on the main screen turns the Shorts options off and on, as they're set
     */
    fun isShortsQuickToggleEnabled(): Boolean = isShortsQuickToggleEnabledValue

    fun updateShortsQuickToggleEnabled(enable: Boolean) {
        isShortsQuickToggleEnabledValue = enable

        persistData()
    }

    /**
     * The quick toggle is on: the Shorts options apply (while it's enabled)
     */
    fun isShortsQuickToggleHiding(): Boolean = isShortsQuickToggleHidingValue

    fun updateShortsQuickToggleHiding(hide: Boolean) {
        isShortsQuickToggleHidingValue = hide

        persistData()
    }

    /**
     * A button on the main screen turns the watched options off and on, as they're set. The app's own watched options
     * (e.g. the subscription groups) go by it too (see isWatchedQuickToggleShowing).
     */
    fun isWatchedQuickToggleEnabled(): Boolean = isWatchedQuickToggleEnabledValue

    fun updateWatchedQuickToggleEnabled(enable: Boolean) {
        isWatchedQuickToggleEnabledValue = enable

        persistData()
    }

    /**
     * The watched quick toggle is on: the watched options apply (while it's enabled)
     */
    fun isWatchedQuickToggleHiding(): Boolean = isWatchedQuickToggleHidingValue

    fun updateWatchedQuickToggleHiding(hide: Boolean) {
        isWatchedQuickToggleHidingValue = hide

        persistData()
    }

    /**
     * The watched quick toggle is enabled and off: none of the watched options apply
     */
    fun isWatchedQuickToggleShowing(): Boolean = isWatchedQuickToggleEnabledValue && !isWatchedQuickToggleHidingValue

    fun updateContentHidden(content: Int, hide: Boolean) {
        if (hide) {
            hiddenContentValue = hiddenContentValue or content
        } else {
            hiddenContentValue = hiddenContentValue and content.inv()
        }

        persistData()
    }

    internal var poToken: PoTokenResponse?
        get() = poTokenValue
        set(poToken) {
            poTokenValue = poToken

            persistData()
        }

    val appInfo: AppInfoCached? get() = appInfoValue

    fun updateAppInfo(appInfo: AppInfoCached?) {
        if (Helpers.equals(appInfoValue, appInfo)) {
            return
        }

        appInfoValue = appInfo

        persistData()
    }

    val failedAppInfo: AppInfoCached? get() = failedAppInfoValue

    fun updateFailedAppInfo(appInfo: AppInfoCached?) {
        if (Helpers.equals(failedAppInfoValue, appInfo)) {
            return
        }

        failedAppInfoValue = appInfo

        persistData()
    }

    val clientDataProp: ClientDataCached? get() = clientDataValue

    fun updateClientData(clientData: ClientDataCached?) {
        clientDataValue = clientData

        persistData()
    }

    fun isMoreSubtitlesUnlocked(): Boolean = isMoreSubtitlesUnlockedValue

    fun updateMoreSubtitlesUnlocked(unlock: Boolean) {
        isMoreSubtitlesUnlockedValue = unlock
        persistData()

        FormatInfoWrapper.invalidateCache()
    }

    fun isPotSupported(): Boolean = PoTokenGate.isPotSupported()

    var isLegacyUIEnabled: Boolean
        get() = isLegacyUIEnabledValue
        set(enable) {
            isLegacyUIEnabledValue = enable

            persistData()
        }

    /**
     * The user's own YouTube Data API key, null when not set
     */
    var dataApiKey: String?
        get() = dataApiKeyValue
        set(key) {
            dataApiKeyValue = if (key != null && key.trim().isNotEmpty()) key.trim() else null

            persistData()
        }

    /**
     * The authorization header a run made, for the next one (see KeptTokens)
     */
    var keptAuthHeader: String?
        get() = keptAuthHeaderValue
        set(keptAuthHeader) {
            keptAuthHeaderValue = keptAuthHeader

            persistData()
        }

    /**
     * The TV client's poToken a run made, for the next one (see KeptTokens)
     */
    var keptTvPoToken: String?
        get() = keptTvPoTokenValue
        set(keptTvPoToken) {
            keptTvPoTokenValue = keptTvPoToken

            persistData()
        }

    /**
     * The names of the clients in the order they're tried to get the formats of a video: the order chosen in the settings, then the
     * ones not in it (e.g. new ones), in their default order
     */
    val clientOrder: List<String> get() = orderClients(clientOrderValue, VideoInfoService.defaultClientOrder)

    /**
     * Not kept when it's the default order: a change of the default one applies then. The first one is tried next.
     */
    fun updateClientOrder(clients: List<String>?) {
        val defaultOrder = VideoInfoService.defaultClientOrder
        val order = orderClients(clients, defaultOrder)

        clientOrderValue = if (order == defaultOrder) ArrayList() else ArrayList(order)

        persistData()

        VideoInfoService.instance.resetClient()
        FormatInfoWrapper.invalidateCache()
    }

    private fun restoreData() {
        val data = requireNotNull(globalPrefs).mediaServiceData

        val split = Helpers.splitData(data)

        val appVersion = AppInfoHelpers.getAppVersionName(requireNotNull(requireNotNull(globalPrefs).context))

        // null for ScreenItem
        screenIdValue = Helpers.parseStr(split, 1)
        deviceIdValue = Helpers.parseStr(split, 2)
        // String lastPlayerUrl = AppConstants.playerUrls.get(0); // fallback url for nfunc extractor
        oldAppVersion = Helpers.parseStr(split, 3)
        videoInfoTypeValue = Helpers.parseInt(split, 4, -1)
        // mSkipAuth = Helpers.parseBoolean(split, 5);
        // entries here moved to the cache
        enabledFormats = Helpers.parseInt(split, 11, FORMATS_ADAPTIVE)
        // null
        poTokenValue = Helpers.parseItem(split, 14) { PoTokenResponse.fromString(requireNotNull(it)) }
        appInfoValue = Helpers.parseItem(split, 15) { AppInfoCached.fromString(it) }
        // mPlayerData = Helpers.parseItem(split, 16, PlayerDataCached::fromString);
        clientDataValue = Helpers.parseItem(split, 17) { ClientDataCached.fromString(it) }
        hiddenContentValue = Helpers.parseInt(split, 18, CONTENT_HIDDEN_DEFAULT)
        isMoreSubtitlesUnlockedValue = Helpers.parseBoolean(split, 19)
        // mIsPremiumFixEnabled = Helpers.parseBoolean(split, 20);
        visitorCookieValue = Helpers.parseStr(split, 21)
        // mIsLegacyUIEnabled = Helpers.parseBoolean(split, 23);
        failedAppInfoValue = Helpers.parseItem(split, 24) { AppInfoCached.fromString(it) }
        isLegacyUIEnabledValue = Helpers.parseBoolean(split, 25)
        dataApiKeyValue = Helpers.parseStr(split, 26)
        isShortsQuickToggleEnabledValue = Helpers.parseBoolean(split, 27)
        isShortsQuickToggleHidingValue = Helpers.parseBoolean(split, 28)
        val isShortsSectionsMigrated = Helpers.parseBoolean(split, 29)
        clientOrderValue = Helpers.parseStrList(split, 30)
        keptAuthHeaderValue = Helpers.parseStr(split, 31)
        keptTvPoTokenValue = Helpers.parseStr(split, 32)
        isWatchedQuickToggleEnabledValue = Helpers.parseBoolean(split, 33)
        isWatchedQuickToggleHidingValue = Helpers.parseBoolean(split, 34)
        attestationWallsValue = Helpers.parseStr(split, 35)

        if (!isShortsSectionsMigrated) {
            hiddenContentValue = migrateShortsSections(hiddenContentValue)
        }

        val isAppUpdated = oldAppVersion != null && !Helpers.equals(oldAppVersion, appVersion)

        if (isAppUpdated) {
            resetSensitiveData()
        }

        oldAppVersion = appVersion
    }

    private fun restoreCachedData() {
        val cache = requireNotNull(cachedPrefs).mediaServiceCache

        val split = Helpers.splitData(cache)

        playerExtractorCacheValue = Helpers.parseItem(split, 11) { PlayerExtractorCache.fromString(requireNotNull(it)) }
        tclPlayerExtractorCacheValue = Helpers.parseItem(split, 12) { PlayerExtractorCache.fromString(requireNotNull(it)) }
    }

    private fun persistDataInt() {
        if (globalPrefs == null) {
            return
        }

        requireNotNull(globalPrefs).mediaServiceData = Helpers.mergeData(
            null, screenIdValue, deviceIdValue, oldAppVersion,
            videoInfoTypeValue, null, null, null, null, null,
            null, enabledFormats, null, null, poTokenValue, appInfoValue,
            null, clientDataValue, hiddenContentValue, isMoreSubtitlesUnlockedValue,
            null, visitorCookieValue, null, null, failedAppInfoValue, isLegacyUIEnabledValue, dataApiKeyValue,
            isShortsQuickToggleEnabledValue, isShortsQuickToggleHidingValue, true,
            if (clientOrderValue.isEmpty()) null else clientOrderValue, keptAuthHeaderValue, keptTvPoTokenValue,
            isWatchedQuickToggleEnabledValue, isWatchedQuickToggleHidingValue, attestationWallsValue
        )
    }

    private fun persistCachedDataInt() {
        if (cachedPrefs == null) {
            return
        }

        requireNotNull(cachedPrefs).updateMediaServiceCache(
            Helpers.mergeData(
                null, null, null, null, null, null,
                null, null, null, null, null, playerExtractorCacheValue, tclPlayerExtractorCacheValue
            )
        )
    }

    fun persistNow() {
        persistData()
    }

    private fun persistData() {
        Coroutines.disposeActions(persistAction)

        persistAction = Coroutines.runAsync(this::persistAllInt)
    }

    /**
     * One write at a time, each taking the data as it is when it starts: the one that runs last writes the newest
     */
    private fun persistAllInt() {
        (persistLock).withLock {
            persistDataInt()
            persistCachedDataInt()
        }
    }

    private fun resetSensitiveData() {
        videoInfoTypeValue = -1
        failedAppInfoValue = null
    }
}
