package com.campsite1191.cove.config.prefs

import android.content.Context
import android.text.TextUtils
import androidx.annotation.Nullable
import androidx.annotation.VisibleForTesting
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.MediaServiceEntryPoint
import com.campsite1191.cove.manager.MediaServiceManager
import com.campsite1191.cove.manager.MediaServiceManager.AccountChangeListener
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.presenter.service.SidebarService
import com.campsite1191.cove.util.helpers.FileHelpers
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.prefs.GlobalPreferences
import com.campsite1191.cove.util.prefs.SharedPreferencesBase
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.Collections
import java.util.WeakHashMap
import javax.inject.Inject
import javax.inject.Singleton
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

@Singleton
class AppPrefs @Inject constructor(@ApplicationContext context: Context) :
    SharedPreferencesBase(context, null, -1, false),
    AccountChangeListener {
    var bootResolution: String? = null
        private set

    /**
     * The selected profile had no settings of its own when it was selected (see isNewProfile)
     */
    private var isNewProfile = false
    private val listeners: MutableSet<ProfileChangeListener> = Collections.newSetFromMap(WeakHashMap())
    private val listenersLock = ReentrantLock()
    private val mediaServiceManager: MediaServiceManager = MediaServiceEntryPoint.from(context)

    interface ProfileChangeListener {
        fun onProfileChanged()

        /**
         * The settings of another account were copied to the current one (see copyProfileData)
         */
        fun onProfileDataCopied() {
            onProfileChanged()
        }

        /**
         * Saves the values still waiting to be saved: the storage sync is about to change the files (see StorageSync)
         */
        fun persistPendingData() {
        }

        /**
         * The storage sync changed these data keys of the selected profile (see StorageSync): a listener that keeps one of
         * them reads it again
         */
        fun onProfileDataSynced(keys: Set<String>) {
        }
    }

    init {
        initProfiles()
    }

    private fun initProfiles() {
        migrateSharedSettings()
        migrateToProfileData(AiSListFilterData::class.java.simpleName)
        migrateToProfileData(SponsorBlockData.SPONSOR_BLOCK_DATA)
        migrateToProfileData(DeArrowData::class.java.simpleName)
        migrateToProfileData(SearchData.SEARCH_DATA)
        initSharedSettingsProfile()
        mediaServiceManager.addAccountListener(this)
        initAccountProfile()
        // Before the owners of the settings read them: one that saves its defaults at once would make the profile look used
        isNewProfile = !hasProfileData()
        migrateHiddenStreams()
    }

    /**
     * Hide streams from Subscriptions of Hide content is part of Streamed or Live now (Hide or mark content).
     * The current account had it checked: Streamed or Live hides streams in Subscriptions, unless its mode was picked already,
     * then it stays as it was set. Run on the account's settings before their owners read them.
     *
     * @return the keys of the settings it changed
     */
    fun migrateHiddenStreams(): Set<String> {
        val hideContent = HideContentData.removeHiddenStreams(getProfileData(HideContentData.HIDE_CONTENT_DATA))

        if (hideContent == null) {
            return emptySet()
        }

        val keys = LinkedHashSet<String>()
        val streamedKey = StreamedData::class.java.simpleName
        val streamed = StreamedData.hideInSubscriptions(getProfileData(streamedKey))

        if (streamed != null) {
            setProfileData(streamedKey, streamed)
            keys.add(streamedKey)
        }

        setProfileData(HideContentData.HIDE_CONTENT_DATA, hideContent)
        keys.add(HideContentData.HIDE_CONTENT_DATA)

        return keys
    }

    /**
     * The accounts with the same name shared the profile named after them: each has its own now (see Account.getProfileName),
     * the selected account's from the start
     */
    private fun initAccountProfile() {
        // The accounts are kept in it
        GlobalPreferencesEntryPoint.from(context)

        copySharedProfiles(mediaServiceManager.accountsProp)

        val account = mediaServiceManager.selectedAccountValue

        takeRestoredSettings(account)

        if (account != null) {
            selectProfile(account)
        }
    }

    /**
     * A backup made without an account was restored while this account was selected, and the account stayed (see
     * setRestoredSettingsProfile): the backup's settings, the ones of no account, become the account's own, in place of the ones
     * it had. Once, before its profile is selected: the profile in use is still the backup's. Not its Home screen channels: the
     * launcher would show each channel twice.
     *
     * @param account the selected one
     */
    @VisibleForTesting
    fun takeRestoredSettings(account: Account?) {
        val marker = getDataFile(RESTORED_SETTINGS_PROFILE_NAME)
        val to = FileHelpers.getFileContents(marker)

        if (to == null) {
            return
        }

        FileHelpers.delete(marker)

        val from = profileName

        if (account == null || to != getProfileName(account) || to == from) {
            return
        }

        for (key in profileKeys) {
            // As the backup's profile read it (see getProfileData)
            val fromKey = getProfileKey(key)
            var data = getData(fromKey)

            if (TextUtils.isEmpty(data) && fromKey != key && isProfileDataKey(key) && isSharedSettingsProfile()) {
                data = getData(key)
            }

            // Empty: the defaults
            setData(to + "_" + key, data ?: "")
        }
    }

    /**
     * A backup made without an account is restored while the account of the profile is selected, and the account stays: its
     * settings become the account's when the app starts again (see takeRestoredSettings). Written as the restored files are, not
     * to the preferences: the ones in memory are the ones the restore replaced.
     */
    fun applyRestoredSettingsProfile(profileName: String?) {
        FileHelpers.stringToFileAtomic(profileName, getDataFile(RESTORED_SETTINGS_PROFILE_NAME))
    }

    /**
     * An account that shared the profile named after it with the others of its name gets a copy of it, once
     * (see Account.getSharedProfileName). Not its home screen channels: the launcher would show each channel twice.
     */
    fun copySharedProfiles(accounts: List<Account>?) {
        if (accounts == null) {
            return
        }

        val copied = LinkedHashSet<String>()
        val copiedNames = Helpers.splitArray(getString(COPIED_PROFILE_NAMES, null))

        if (copiedNames != null) {
            copied.addAll(copiedNames.toList())
        }

        for (account in accounts) {
            val from = account?.sharedProfileName
            val to = account?.profileName

            if (from == null || to == null || from == to || copied.contains(to)) {
                continue
            }

            val isFromSharedSettingsProfile = from == getString(SHARED_SETTINGS_PROFILE_NAME, null)

            for (key in profileKeys) {
                var data = getData(from + "_" + key)

                // The shared settings are its own too (see getProfileData)
                if (TextUtils.isEmpty(data) && isFromSharedSettingsProfile && isProfileDataKey(key)) {
                    data = getData(key)
                }

                if (data != null) {
                    setData(to + "_" + key, data)
                }
            }

            copied.add(to)
            putString(COPIED_PROFILE_NAMES, Helpers.mergeList(copied))
        }
    }

    /**
     * Each account has its own settings now: with "Use separate settings per each account" off, every account used the shared ones,
     * so each account that has been used gets them as its own
     */
    fun migrateSharedSettings() {
        if (getBoolean(MULTI_PROFILES, true)) {
            return
        }

        for (profileName in usedProfileNames) {
            for (key in PROFILE_DATA_KEYS) {
                val data = getData(key)
                // Empty: the defaults
                setData(profileName + "_" + key, data ?: "")
            }
        }

        // All of them have their own now
        putString(SHARED_SETTINGS_PROFILE_NAME, "")
        putString(MULTI_PROFILES, null)
    }

    /**
     * The settings were for all the accounts before: each account that has been used keeps them as its own, an account added
     * after this starts from the defaults. Until an account is selected, the shared key is the one in use (see getProfileKey).
     */
    fun migrateToProfileData(key: String?) {
        val data = getData(key)

        if (TextUtils.isEmpty(data) || TextUtils.isEmpty(profileName)) {
            return
        }

        for (profileName in usedProfileNames) {
            val profileKey = profileName + "_" + key

            if (TextUtils.isEmpty(getData(profileKey))) {
                setData(profileKey, data)
            }
        }

        // Once
        setData(key, "")
    }

    /**
     * Found by the data each account has its own of: the history and the sidebar are kept per account even with the shared settings
     */
    private val usedProfileNames: MutableSet<String>
        get() {
            val result = LinkedHashSet<String>()
            val profileName = this.profileName

            if (!profileName.isNullOrEmpty()) {
                result.add(profileName)
            }

            val names = File(FileHelpers.getFilesDir(context), PREFS_DIR).list()

            if (names == null) {
                return result
            }

            for (name in names) {
                for (key in profileKeys) {
                    val suffix = "_$key"

                    if (name.length > suffix.length && name.endsWith(suffix)) {
                        result.add(name.substring(0, name.length - suffix.length))
                    }
                }
            }

            return result
        }

    /**
     * Settings without the name are from SmartTube's backup or from a version before this one: all of them are shared,
     * and they're the current account's. Kept for that account only (see getProfileData). Empty: no account had any yet.
     */
    fun initSharedSettingsProfile() {
        if (getString(SHARED_SETTINGS_PROFILE_NAME, null) == null) {
            val profileName = this.profileName
            putString(SHARED_SETTINGS_PROFILE_NAME, profileName ?: "")
        }
    }

    override fun onAccountChanged(account: Account?) {
        copySharedProfiles(mediaServiceManager.accountsProp)
        val isFromNone = account != null && isNoneProfile()

        if (isFromNone || isUnnamedProfile()) {
            // Before None's settings are copied: the ones still waiting to be saved are copied too
            persistPendingData()
        }

        // Before the account's profile is selected: the ones left
        val noneSidebar = if (isFromNone) sidebarData else null
        val noneSettings = if (isFromNone) settings else null
        val isNoneNew = isNewProfile
        val profileName = this.profileName
        keepUnnamedProfile()
        selectProfile(account)

        // Before anything is taken into it. The same profile again stays what it was: it may have saved its defaults since.
        if (profileName != this.profileName) {
            isNewProfile = !hasProfileData()
        }

        takeNoneSidebar(noneSidebar)
        takeNoneSettings(noneSettings, isNoneNew)
        migrateHiddenStreams()
        onProfileChanged()
    }

    /**
     * The selected profile had no settings of its own when it was selected: a new account, or the first start. Its look is the
     * one of new users (see MainUIData.restoreState). An account signed in from None that took None's settings has None's.
     */
    fun isNewProfile(): Boolean = isNewProfile

    /**
     * The selected profile has settings of its own, or the shared ones it keeps (see getProfileData). Read from the files, not
     * decoded: the history can be big.
     */
    private fun hasProfileData(): Boolean {
        val isSharedSettingsProfile = isSharedSettingsProfile()

        for (key in profileKeys) {
            val profileKey = getProfileKey(key)

            if (hasData(profileKey) ||
                (isSharedSettingsProfile && isProfileDataKey(key) && profileKey != key && hasData(key))
            ) {
                return true
            }
        }

        return false
    }

    /**
     * Saved in its file, or still being written to it (see PendingSave), or still in the preferences it's moved from when first read
     * (see getData)
     */
    private fun hasData(key: String?): Boolean = getDataFile(requireNotNull(key)).length() > 0 || hasPendingData(key) || !TextUtils.isEmpty(getString(key, null))

    /**
     * No account (or None) was picked yet: the profile in use is the settings without a profile name
     */
    private fun isUnnamedProfile(): Boolean = TextUtils.isEmpty(profileName)

    /**
     * The settings of the selected profile, as it reads them (see getProfileData). Empty: the defaults.
     */
    private val settings: MutableMap<String, String?>
        get() {
            val result = LinkedHashMap<String, String?>()

            for (key in PROFILE_DATA_KEYS) {
                result[key] = getProfileData(key)
            }

            return result
        }

    /**
     * The settings without a profile name, the ones set up before an account (or None) was first picked, are None's: once a
     * profile is picked, None's are the ones of its own profile, so they're kept there. Picking None later shows them again,
     * not the defaults. Only the ones None has none of: an account picked from None takes its settings too (see
     * takeNoneSettings), and a profile is never unnamed again, so this happens once.
     */
    private fun keepUnnamedProfile() {
        if (!isUnnamedProfile()) {
            return
        }

        for (key in profileKeys) {
            val noneKey = ANONYMOUS_PROFILE_NAME + "_" + key

            if (hasData(noneKey)) {
                continue
            }

            val data = getData(key)

            if (!TextUtils.isEmpty(data)) {
                setData(noneKey, data)
            }
        }
    }

    /**
     * A new account picked while None was in use (e.g. the first one signed in) starts from None's settings, the ones set up
     * before signing in, rather than the defaults: the app looks the same after signing in. Not the history, the channel groups
     * or the hidden videos (and the sidebar is taken by takeNoneSidebar). An account that has settings of its own keeps them,
     * and an account picked from another account starts from the defaults (see getProfileData).
     *
     * @param noneSettings the ones None has in use, null when the account isn't picked from None
     * @param isNoneNew None had no settings of its own when it was picked: the ones it never saved are the defaults of new users
     */
    private fun takeNoneSettings(noneSettings: Map<String, String?>?, isNoneNew: Boolean) {
        if (noneSettings == null || !isNewProfile) {
            return
        }

        for ((key, value) in noneSettings) {
            if (!TextUtils.isEmpty(value)) {
                setData(requireNotNull(getProfileKey(key)), value)
            }
        }

        // The ones None never saved are None's defaults too, e.g. its skin (see MainUIData.restoreState)
        isNewProfile = isNoneNew
    }

    /**
     * None is in use: it was picked, or no account was ever picked (the settings without a profile name)
     */
    private fun isNoneProfile(): Boolean {
        val profileName = this.profileName

        return TextUtils.isEmpty(profileName) || ANONYMOUS_PROFILE_NAME == profileName
    }

    /**
     * An account picked while None was in use (e.g. the first one signed in) that has no sidebar of its own yet starts from None's,
     * the one set up before signing in, rather than the default one. Once: saved, it's the account's own from then on. An account
     * picked from another account starts from the default sidebar, as from the default settings (see getProfileData).
     *
     * @param noneSidebar the one None has saved, null when it has none or the account isn't picked from None
     */
    private fun takeNoneSidebar(noneSidebar: String?) {
        if (!TextUtils.isEmpty(noneSidebar) && TextUtils.isEmpty(sidebarData)) {
            storeSidebarData(noneSidebar)
        }
    }

    fun applyBootResolution(resolution: String?) {
        bootResolution = resolution
    }

    val stateUpdaterData: String? get() = getData(stateUpdaterKey)

    /**
     * Not decoded: thousands of states are decoded in parts, at once
     */
    val stateUpdaterBytes: ByteArray? get() = getDataBytes(stateUpdaterKey)

    /**
     * The key of the history of the current profile. Taken before a write off the main thread, so the history goes to its own
     * profile even if the profile changes before the write.
     */
    val stateUpdaterKey: String get() = requireNotNull(getProfileKey(STATE_UPDATER_DATA))

    val channelGroupData: String? get() = getData(getProfileKey(CHANNEL_GROUP_DATA))

    fun storeChannelGroupData(data: String?) {
        setData(getProfileKey(CHANNEL_GROUP_DATA), data)
    }

    val sidebarData: String? get() = getData(getProfileKey(SIDEBAR_DATA))

    fun storeSidebarData(data: String?) {
        setData(getProfileKey(SIDEBAR_DATA), data)
    }

    /**
     * An account without its own settings starts from the defaults, not from the shared ones: they're the first account's, so
     * every account added after it got that account's theme and the rest.<br></br>
     * The account the shared settings were made with keeps them (see initSharedSettingsProfile): copied to its own when first read.
     */
    fun getProfileData(key: String?): String? {
        val profileKey = getProfileKey(key)
        var data = getData(profileKey)

        if (TextUtils.isEmpty(data) && profileKey != key && isSharedSettingsProfile()) {
            data = getData(key)

            if (!TextUtils.isEmpty(data)) {
                setData(profileKey, data)
            }
        }

        return data
    }

    fun setProfileData(key: String?, data: String?) {
        setData(getProfileKey(key), data)
    }

    /**
     * Replaces the settings of the current account with the ones the given account has in use (see getProfileData).
     * The history, channel groups, hidden videos, sidebar, Home rows and home screen channels stay the current account's.
     */
    fun copyProfileData(from: Account) {
        val fromName = getProfileName(from)
        val toName = profileName

        if (TextUtils.isEmpty(toName) || fromName == toName) {
            return
        }

        val isFromSharedSettingsProfile = fromName == getString(SHARED_SETTINGS_PROFILE_NAME, null)

        for (key in PROFILE_DATA_KEYS) {
            var data = getData(fromName + "_" + key)

            if (TextUtils.isEmpty(data) && isFromSharedSettingsProfile) {
                data = getData(key)
            }

            // Empty: the defaults
            setData(getProfileKey(key), data ?: "")
        }

        // All its settings are its own now: the shared ones aren't kept for it anymore
        if (isSharedSettingsProfile()) {
            putString(SHARED_SETTINGS_PROFILE_NAME, "")
        }

        // The other account's settings: the ones it never saved are the defaults of an existing account, e.g. its skin
        isNewProfile = false
        migrateHiddenStreams()
        listenerSnapshot().forEach { it.onProfileDataCopied() }
    }

    private val profileName: String? get() = getString(LAST_PROFILE_NAME, null)

    private fun storeProfileName(profileName: String?) {
        putString(LAST_PROFILE_NAME, profileName)
    }

    private fun isSharedSettingsProfile(): Boolean {
        val profileName = getString(SHARED_SETTINGS_PROFILE_NAME, null)

        return !TextUtils.isEmpty(profileName) && profileName == this.profileName
    }

    /**
     * None is selected (signed out)
     */
    fun isAnonymousProfile(): Boolean = ANONYMOUS_PROFILE_NAME == profileName

    /**
     * The settings are from SmartTube's backup or from a version before this one again (see initSharedSettingsProfile)
     */
    fun resetSharedSettingsProfileForTesting() {
        putString(SHARED_SETTINGS_PROFILE_NAME, null)
    }

    /**
     * The selected profile is new (or not), as when it was picked without (or with) settings of its own (see isNewProfile)
     */
    fun markNewProfileForTesting(isNew: Boolean) {
        isNewProfile = isNew
    }

    private fun selectProfile(account: Account?) {
        storeProfileName(getProfileName(account))
    }

    private fun onProfileChanged() {
        listenerSnapshot().forEach { it.onProfileChanged() }
    }

    private fun listenerSnapshot(): List<ProfileChangeListener> = (listenersLock).withLock {
        listeners.sortedBy { listener ->
            when (listener) {
                is GeneralData -> 0
                is SidebarService -> 1
                else -> 2
            }
        }
    }

    fun addListener(listener: ProfileChangeListener) {
        (listenersLock).withLock {
            listeners.add(listener)
        }
    }

    fun removeListener(listener: ProfileChangeListener) {
        (listenersLock).withLock {
            listeners.remove(listener)
        }
    }

    /**
     * Drops every listener of a kind: the tests of one class make their own instances, and the ones left would write into the
     * profiles of the tests run after them.
     */
    @VisibleForTesting
    fun removeListenersOfType(type: Class<*>) {
        for (listener in listenerSnapshot()) {
            if (type.isInstance(listener)) {
                (listenersLock).withLock { listeners.remove(listener) }
            }
        }
    }

    /**
     * Before the storage sync changes the files of the selected profile: the values waiting to be saved are saved first, so
     * the sync neither misses them nor overwrites them. On the main thread.
     */
    fun persistPendingData() {
        listenerSnapshot().forEach { it.persistPendingData() }
    }

    /**
     * After the storage sync changed data keys of the selected profile: their owners read them again. On the main thread.
     */
    fun onProfileDataSynced(keys: Set<String>) {
        // E.g. from a device with a version before Hide streams from Subscriptions moved
        val migrated = if (keys.contains(HideContentData.HIDE_CONTENT_DATA)) migrateHiddenStreams() else emptySet()
        var changed = keys

        if (migrated.isNotEmpty()) {
            changed = LinkedHashSet(keys)
            changed.addAll(migrated)
        }

        val synced = changed
        listenerSnapshot().forEach { it.onProfileDataSynced(synced) }
    }

    /**
     * The key the given account's data is kept under, whichever account is selected (see getProfileKey)
     * @param account null: signed out
     */
    fun getAccountDataKey(account: Account?, key: String): String = getProfileKey(account, key)

    /**
     * The account's profile is the selected one
     * @param account null: signed out
     */
    fun isSelectedProfile(account: Account?): Boolean {
        val selected = profileName
        return getProfileName(account) == selected || (account == null && TextUtils.isEmpty(selected))
    }

    /**
     * The file a data key is kept in (see getData), read directly: no migration from the old preferences, which is done
     * on the main thread by the data's owner
     */
    fun getDataFile(key: String): File = File(FileHelpers.getFilesDir(context), PREFS_DIR + "/" + key)

    /**
     * The shared key until the first account (or none) is selected
     */
    private fun getProfileKey(key: String?): String? {
        val profileName = this.profileName
        return if (!TextUtils.isEmpty(profileName)) profileName + "_" + key else key
    }

    /**
     * The selected one's is the key above: signed out, it's the shared one until an account is selected
     */
    private fun getProfileKey(account: Account?, key: String): String {
        val profileName = getProfileName(account)
        val selectedProfileName = this.profileName

        if (profileName == selectedProfileName || (account == null && TextUtils.isEmpty(selectedProfileName))) {
            return requireNotNull(getProfileKey(key))
        }

        return profileName + "_" + key
    }

    public override val prefsDir: String get() = PREFS_DIR

    companion object {
        private const val PREFS_DIR = "app_prefs"

        private const val ANONYMOUS_PROFILE_NAME = "anonymous"

        /**
         * The removed "Use separate settings per each account": off, every account used the shared settings
         */
        private const val MULTI_PROFILES = "multi_profiles"
        private const val STATE_UPDATER_DATA = "state_updater_data"
        private const val CHANNEL_GROUP_DATA = "channel_group_data"
        const val SIDEBAR_DATA = "sidebar_data"
        private const val VIEW_MANAGER_DATA = "view_manager_data"
        private const val LAST_PROFILE_NAME = "last_profile_name"
        private const val SHARED_SETTINGS_PROFILE_NAME = "shared_settings_profile_name"

        /**
         * The profiles that got a copy of the one they shared (see copySharedProfiles)
         */
        private const val COPIED_PROFILE_NAMES = "copied_profile_names"

        /**
         * The profile that takes the settings of a backup restored without an account, at the next start (see takeRestoredSettings).
         * A data file of its own: it's written while the preferences in memory are the ones the restore replaced.
         */
        private const val RESTORED_SETTINGS_PROFILE_NAME = "restored_settings_profile_name"

        /**
         * The settings each account has its own of (see getProfileData): a new kind of them goes here too, to be copied
         */
        private val PROFILE_DATA_KEYS = arrayOf(
            MainUIData.MAIN_UI_DATA, GeneralData.GENERAL_DATA, PlayerData.VIDEO_PLAYER_DATA, PlayerData.AFR_KEEP_MODE_DATA,
            PlayerData.AFR_SKIP_RATES_DATA, PlayerTweaksData.VIDEO_PLAYER_TWEAKS_DATA,
            PlayerTweaksData.PLAYER_BUTTONS_ADDED_DATA, PlayerTweaksData.PLAYER_BUTTONS2_DATA, PlayerTweaksData.PLAYER_BUTTONS2_ADDED_DATA,
            PlayerTweaksData.PLAYER_BUTTONS_ORDER_DATA,
            PlayerClockData::class.java.simpleName,
            BlockedChannelData.BLOCKED_CHANNEL_DATA, KeywordFilterData.KEYWORD_FILTER_DATA, FilterExclusionData.FILTER_EXCLUSION_DATA,
            CollaborationsData::class.java.simpleName, TopChannelsData::class.java.simpleName, ExploreTopicsData::class.java.simpleName,
            ShowsData::class.java.simpleName, StreamedData::class.java.simpleName, WatchLaterData::class.java.simpleName,
            MusicAutoplayData::class.java.simpleName,
            MembersData::class.java.simpleName,
            OldVideosData::class.java.simpleName, AiSListFilterData::class.java.simpleName, SponsorBlockData.SPONSOR_BLOCK_DATA,
            HideContentData.HIDE_CONTENT_DATA, DeArrowData::class.java.simpleName, SearchData.SEARCH_DATA,
            DuplicatesData::class.java.simpleName, CensoredWordsData::class.java.simpleName, SentenceSubtitlesData::class.java.simpleName,
            SecondSubtitlesData::class.java.simpleName,
            CaptionStylesData::class.java.simpleName, ChannelGroupFilterData::class.java.simpleName,
            OpenedVideosData::class.java.simpleName, CategoryFilterData.MUSIC_KEY, CategoryFilterData.GAMING_KEY,
            CategoryFilterData.SPORTS_KEY, CategoryFilterData.NEWS_KEY, CategoryFilterData.TECH_KEY
        )

        @VisibleForTesting
        val profileKeys: MutableSet<String>
            get() {
                val result = LinkedHashSet<String>()

                result.add(STATE_UPDATER_DATA)
                result.add(SIDEBAR_DATA)
                result.add(CHANNEL_GROUP_DATA)
                result.add(HiddenVideosData.HIDDEN_VIDEOS_DATA)
                result.addAll(PROFILE_DATA_KEYS.toList())

                return result
            }

        private fun isProfileDataKey(key: String?): Boolean = PROFILE_DATA_KEYS.any { it == key }

        private fun getProfileName(account: Account?): String {
            val profileName = account?.profileName

            return profileName ?: ANONYMOUS_PROFILE_NAME
        }
    }
}
