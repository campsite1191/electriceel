package com.campsite1191.cove.presenter.service

import android.content.Context
import android.util.Log
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ItemGroup
import com.campsite1191.cove.presenter.dialogs.menu.providers.channelgroup.ChannelGroupServiceWrapper
import com.campsite1191.cove.config.prefs.AppPrefs
import com.campsite1191.cove.config.prefs.AppPrefs.ProfileChangeListener
import com.campsite1191.cove.config.prefs.GeneralData
import com.campsite1191.cove.config.prefs.HiddenVideosData
import com.campsite1191.cove.config.prefs.HomeRowsData
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.media.youtubeapi.service.ServiceProfileData
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Collections
import java.util.function.Function
import javax.inject.Inject
import javax.inject.Singleton

/**
 * What refers to a subscription group or a playlist kept on the device by its id: the Home rows, the pinned items (with the boot
 * section, the remembered positions and the hidden videos of their sections), the last playlist and the playlists' sort
 * orders. A group's id comes from its title, so the same group made on two devices of an account has one id; one made before
 * that had a random id, and has it as an alias now (see ItemGroupImpl.normalized). These are brought to the ids the groups
 * have now, the same on every device, as they're synced: one device's Home rows find the groups on the other.<br></br>
 * The launcher's playlists keep their ids: its channel of a playlist is known by it (see ClipService.createUserPlaylist), and a
 * new channel would have to be enabled again. They find their playlists by the aliases.
 */
@Singleton
class GroupReferences @Inject constructor(
    @ApplicationContext private val context: Context,
    appPrefs: AppPrefs,
) : ProfileChangeListener {
    private val updateAction = Runnable { update() }

    init {
        appPrefs.addListener(this)
    }

    /**
     * Only the data already read: a new HomeRowsData or SidebarService would read its data now, and write its defaults over the
     * data an account's sign-in copies (see AppPrefs). Browse reads both when it starts, then calls this (see BrowsePresenter).
     * On the main thread.
     */
    fun update() {
        try {
            updateInt()
        } catch (e: RuntimeException) {
            // Upkeep, at the start of Browse too: the references still find their groups by the aliases (e.g. a group list
            // changed by another thread meanwhile), and they're brought up to date at the next start
            Log.e(TAG, "Updating the references to the groups: ${e.message}", e)
        }
    }

    private fun updateInt() {
        val channelGroupId = Function<String, String> { id ->
            val group: ItemGroup? = checkNotNull(ChannelGroupServiceWrapper.instance(context)).findChannelGroupById(id)
            group?.id
        }
        val playlistId = Function<String, String> { id -> ServiceProfileData.playlistGroupId(id) }

        val homeRows = HomeRowsData.peekInstance()

        if (homeRows != null) {
            homeRows.normalizeChannelGroupIds(channelGroupId)
        }

        val sidebar = SidebarService.peekInstance()
        val sectionIds = sidebar?.normalizeGroupIds(channelGroupId, playlistId)

        GeneralData.instance(context).normalizeGroupIds(
            channelGroupId,
            playlistId,
            sectionIds ?: Collections.emptyMap()
        )

        if (!sectionIds.isNullOrEmpty()) {
            HiddenVideosData.instance(context).moveSections(sectionIds)
        }
    }

    /**
     * After the other listeners: the data is the new account's then
     */
    override fun onProfileChanged() {
        post()
    }

    /**
     * Another device's groups: one made there before the ids came from the titles has another alias
     */
    override fun onProfileDataSynced(keys: Set<String>) {
        if (keys.contains(ServiceProfileData.SUBSCRIPTION_GROUPS) || keys.contains(ServiceProfileData.PLAYLIST_GROUPS)) {
            post()
        }
    }

    private fun post() {
        Utils.removeCallbacks(updateAction)
        Utils.post(updateAction)
    }

    companion object {
        private const val TAG = "GroupReferences"
    }
}
