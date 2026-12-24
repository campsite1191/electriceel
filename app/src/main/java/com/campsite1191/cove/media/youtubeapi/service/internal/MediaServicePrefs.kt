package com.campsite1191.cove.media.youtubeapi.service.internal

import android.annotation.SuppressLint
import com.campsite1191.cove.media.mediaserviceinterfaces.SignInService.OnAccountChange
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.media.youtubeapi.app.AppService
import com.campsite1191.cove.media.youtubeapi.channelgroups.ChannelGroupServiceImpl
import com.campsite1191.cove.media.youtubeapi.notifications.NotificationStorage
import com.campsite1191.cove.media.youtubeapi.playlistgroups.PlaylistGroupServiceImpl
import com.campsite1191.cove.media.youtubeapi.search.SearchTagStorage
import com.campsite1191.cove.media.youtubeapi.service.YouTubeSignInService
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.prefs.SharedPreferencesBase
import java.util.Collections
import java.util.WeakHashMap

internal const val PREF_NAME = "yt_service_prefs"

@SuppressLint("StaticFieldLeak")
internal object MediaServicePrefs : SharedPreferencesBase(AppService.instance().getContext(), PREF_NAME), OnAccountChange {
    private const val ANONYMOUS_PROFILE_NAME = "anonymous"

    /**
     * The profiles that got a copy of the one they shared (see copySharedProfiles)
     */
    private const val COPIED_PROFILE_NAMES = "copied_profile_names"

    /**
     * The data each profile has its own of
     */
    private val PROFILE_DATA_KEYS = arrayOf(
        ChannelGroupServiceImpl.CHANNEL_GROUP_DATA,
        NotificationStorage.NOTIFICATION_DATA,
        PlaylistGroupServiceImpl.PLAYLIST_GROUP_DATA,
        SearchTagStorage.SEARCH_TAG_DATA
    )
    private val listeners: MutableSet<ProfileChangeListener> = Collections.newSetFromMap(WeakHashMap())
    private lateinit var profileNameValue: String

    interface ProfileChangeListener {
        fun onProfileChanged()
    }

    init {
        val signInService = YouTubeSignInService.instance()
        copySharedProfiles(signInService.getAccounts())
        setProfileName(signInService.getSelectedAccount())
        signInService.addOnAccountChange(this)
    }

    override fun onAccountChanged(account: Account?) {
        copySharedProfiles(YouTubeSignInService.instance().getAccounts())
        setProfileName(account)
        notifyListeners()
    }

    /**
     * An account that shared the profile named after it with the others of its name gets a copy of it, once
     * (see Account.getSharedProfileName)
     */
    private fun copySharedProfiles(accounts: List<Account?>?) {
        val copied = Helpers.splitArray(getString(COPIED_PROFILE_NAMES, null))?.toMutableSet() ?: mutableSetOf()

        accounts?.forEach { account ->
            val from = account?.sharedProfileName ?: return@forEach
            val to = account.profileName

            if (to == null || to == from || copied.contains(to)) {
                return@forEach
            }

            for (key in PROFILE_DATA_KEYS) {
                getData("${from}_$key")?.let { setData("${to}_$key", it) }
            }

            copied.add(to)
            putString(COPIED_PROFILE_NAMES, Helpers.mergeList(copied))
        }
    }

    private fun notifyListeners() {
        val listeners = synchronized(listeners) { listeners.toList() }
        listeners.forEach { it.onProfileChanged() }
    }

    private fun setProfileName(account: Account?) {
        profileNameValue = account?.profileName ?: ANONYMOUS_PROFILE_NAME
    }

    fun addListener(listener: ProfileChangeListener) {
        synchronized(listeners) { listeners.add(listener) }
    }

    // fun getData(key: String): String? {
    //    return getString(getProfileDataKey(key), null)
    // }
    //
    // fun setData(key: String, data: String?) {
    //    putString(getProfileDataKey(key), data)
    // }

    fun getProfileData(key: String): String? = getData(getProfileDataKey(key))

    fun setProfileData(key: String, data: String?) {
        setData(getProfileDataKey(key), data)
    }

    private fun getProfileDataKey(dataKey: String) = "${profileNameValue}_$dataKey"

    override val prefsDir: String get() = PREF_NAME
}
