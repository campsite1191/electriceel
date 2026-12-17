package com.liskovsoft.leanbackassistant.media

import androidx.annotation.Nullable
import com.liskovsoft.mediaserviceinterfaces.oauth.Account

/**
 * The channels an account shows in the launcher (see ClipService.ChannelsSource)
 */
class AccountChannels(
    @Nullable val account: Account?,
    val id: String,
    @Nullable val name: String?,
    val playlists: Map<String, String>,
    private val enabledChannels: Set<String>
) {
    fun isChannelEnabled(providerId: String?): Boolean {
        return providerId != null && enabledChannels.contains(providerId)
    }
}
