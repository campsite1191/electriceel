package com.campsite1191.cove.util.prefs

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The settings shared by every account: the media service data, the OAuth2 data and the content block server.
 * Inject it where Hilt makes the caller; the legacy static helpers reach it through
 * [com.campsite1191.cove.di.GlobalPreferencesEntryPoint].
 */
@Singleton
class GlobalPreferences @Inject constructor(@ApplicationContext context: Context) :
    SharedPreferencesBase(context, SHARED_PREFERENCES_NAME) {
    var recommendedPlaylistType: String?
        get() = getString(RECOMMENDED_PLAYLIST_TYPE, PLAYLIST_TYPE_RECOMMENDATIONS)
        set(type) {
            putString(RECOMMENDED_PLAYLIST_TYPE, type)
        }

    fun getMediaServiceAccountData(): String? {
        return getData(MEDIA_SERVICE_ACCOUNT_DATA)
    }

    fun setMediaServiceAccountData(data: String?) {
        setData(MEDIA_SERVICE_ACCOUNT_DATA, data)
    }

    fun getOAuth2AccountData(): String? {
        return getData(OAUTH2_ACCOUNT_DATA)
    }

    fun setOAuth2AccountData(data: String?) {
        setData(OAUTH2_ACCOUNT_DATA, data)
    }

    fun getMediaServiceData(): String? {
        return getData(MEDIA_SERVICE_DATA)
    }

    fun setMediaServiceData(data: String?) {
        setData(MEDIA_SERVICE_DATA, data)
    }

    fun isContentBlockAltServerEnabled(): Boolean {
        return getBoolean(CONTENT_BLOCK_ALT_SERVER, false)
    }

    fun setContentBlockAltServerEnabled(enable: Boolean) {
        putBoolean(CONTENT_BLOCK_ALT_SERVER, enable)
    }

    override fun getPrefsDir(): String {
        return PREFS_DIR
    }

    companion object {
        private const val PREFS_DIR = "global_prefs"
        const val PLAYLIST_TYPE_RECOMMENDATIONS = "playlist_type_recommendations"
        const val PLAYLIST_TYPE_SUBSCRIPTIONS = "playlist_type_subscriptions"
        const val PLAYLIST_TYPE_HISTORY = "playlist_type_history"
        private val SHARED_PREFERENCES_NAME = GlobalPreferences::class.java.name
        private const val MEDIA_SERVICE_ACCOUNT_DATA = "media_service_account_data"
        private const val OAUTH2_ACCOUNT_DATA = "oauth2_account_data"
        private const val MEDIA_SERVICE_DATA = "media_service_data"
        private const val RECOMMENDED_PLAYLIST_TYPE = "recommended_playlist_type"
        private const val CONTENT_BLOCK_ALT_SERVER = "content_block_alt_server"
    }
}
