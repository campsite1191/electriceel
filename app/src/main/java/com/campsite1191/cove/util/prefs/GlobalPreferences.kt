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
class GlobalPreferences @Inject constructor(@ApplicationContext context: Context) : SharedPreferencesBase(context, SHARED_PREFERENCES_NAME) {
    var recommendedPlaylistType: String?
        get() = getString(RECOMMENDED_PLAYLIST_TYPE, PLAYLIST_TYPE_RECOMMENDATIONS)
        set(type) {
            putString(RECOMMENDED_PLAYLIST_TYPE, type)
        }

    var mediaServiceAccountData: String?
        get() = getData(MEDIA_SERVICE_ACCOUNT_DATA)
        set(data) {
            setData(MEDIA_SERVICE_ACCOUNT_DATA, data)
        }

    var oauth2AccountData: String?
        get() = getData(OAUTH2_ACCOUNT_DATA)
        set(data) {
            setData(OAUTH2_ACCOUNT_DATA, data)
        }

    var mediaServiceData: String?
        get() = getData(MEDIA_SERVICE_DATA)
        set(data) {
            setData(MEDIA_SERVICE_DATA, data)
        }

    var contentBlockAltServerEnabled: Boolean
        get() = getBoolean(CONTENT_BLOCK_ALT_SERVER, false)
        set(enable) {
            putBoolean(CONTENT_BLOCK_ALT_SERVER, enable)
        }

    override val prefsDir: String get() = PREFS_DIR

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
