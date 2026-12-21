package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.providers.channelgroup

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import com.campsite1191.cove.media.mediaserviceinterfaces.ChannelGroupService
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ItemGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ItemGroup.Item
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.misc.SubscriptionsManager
import com.campsite1191.cove.smartyoutubetv2.common.prefs.AppPrefs
import com.campsite1191.cove.smartyoutubetv2.common.prefs.AppPrefs.ProfileChangeListener
import com.campsite1191.cove.smartyoutubetv2.common.prefs.HomeRowsData
import com.campsite1191.cove.media.youtubeapi.service.ServiceProfileData
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import io.reactivex.Observable
import java.util.ConcurrentModificationException

class ChannelGroupServiceWrapper private constructor(context: Context) : ProfileChangeListener {
    private val context: Context = context
    private val prefs: AppPrefs = AppPrefs.instance(context)
    private var service: ChannelGroupService? = null

    // The channels of every group, for the filter of the videos (see containsChannel), or null to read them again. Read off the
    // main thread too.
    private var groupChannels: GroupChannels? = null

    /**
     * The ids and the names of the channels of the groups, as the groups were when they were read
     */
    private class GroupChannels(val groups: List<ItemGroup>) {
        val ids = HashSet<String>()
        val names = HashSet<String>()

        init {
            for (group in groups) {
                for (item in ArrayList(group.items)) {
                    item.channelId?.let { ids.add(it) }
                    item.title?.let { names.add(it) }
                }
            }
        }

        /**
         * The same groups: the groups of another account, or restored ones, are other objects
         */
        fun isOf(groups: List<ItemGroup>): Boolean {
            if (groups.size != this.groups.size) {
                return false
            }

            for (i in groups.indices) {
                if (groups[i] !== this.groups[i]) {
                    return false
                }
            }

            return true
        }
    }

    init {
        prefs.addListener(this)
        restoreState()
    }

    fun getChannelGroups(): List<ItemGroup> = getService().getChannelGroups()

    /**
     * Also after its channels are changed: they're read again (see containsChannel)
     */
    fun addChannelGroup(group: ItemGroup) {
        getService().addChannelGroup(group)
        onGroupsChanged()
    }

    /**
     * Its row of Home goes with it
     */
    fun removeChannelGroup(group: ItemGroup?) {
        getService().removeChannelGroup(group)
        onGroupsChanged()

        if (group != null) {
            HomeRowsData.instance(context).removeChannelGroup(group.id)
        }
    }

    /**
     * The channel is in one of the groups: by the id when the card has one, otherwise by the name it had when it was added to the
     * group (most TV cards have only the name), or by the id of the subscribed channel of the name (see SubscriptionsManager): the
     * group may have it under another name, e.g. the "X and Y" of the collaboration it was added from, or the one it had before it
     * was renamed. Called for each video of the rows, maybe off the main thread.
     */
    @Synchronized
    fun containsChannel(channelId: String?, channelName: String?): Boolean {
        if (Helpers.allNulls(channelId, channelName)) {
            return false
        }

        try {
            val groups = getChannelGroups()

            // Read again after a change here, or when they're other objects: the groups of another account, or restored
            val channels = groupChannels?.takeIf { it.isOf(groups) } ?: GroupChannels(groups).also { groupChannels = it }

            if (channelId != null) {
                return channels.ids.contains(channelId)
            }

            if (channelName != null && channels.names.contains(channelName)) {
                return true
            }

            if (channelName != null) {
                for (subscribedId in SubscriptionsManager.instance(context).getChannelIds(channelName)) {
                    if (channels.ids.contains(subscribedId)) {
                        return true
                    }
                }
            }

            return false
        } catch (_: ConcurrentModificationException) {
            // Changed on the main thread meanwhile. Read again next time.
            groupChannels = null
            return false
        }
    }

    /**
     * The channels are read again
     */
    @Synchronized
    private fun onGroupsChanged() {
        groupChannels = null
    }

    fun findChannelIdsForGroup(channelGroupId: String?): Array<String>? = getService().findChannelIdsForGroup(channelGroupId)

    fun findChannelGroupById(channelGroupId: String?): ItemGroup? = getService().findChannelGroupById(channelGroupId)

    fun findChannelGroupByTitle(title: String): ItemGroup? = getService().findChannelGroupByTitle(title)

    fun createChannelGroup(title: String, iconUrl: String?, channels: List<Item>): ItemGroup =
        getService().createChannelGroup(title, iconUrl, channels)

    fun createChannel(title: String?, iconUrl: String?, channelId: String): Item =
        getService().createChannel(channelId, title, iconUrl)

    fun renameChannelGroup(channelGroup: ItemGroup, title: String) {
        getService().renameChannelGroup(channelGroup, title)
        onGroupsChanged()
    }

    fun importGroupsObserve(uri: Uri): Observable<List<ItemGroup>> =
        getService().importGroupsObserve(uri).doOnNext { onGroupsChanged() }

    fun isEmpty(): Boolean = getService().isEmpty()

    private fun restoreState() {
        val data = prefs.channelGroupData
        if (data != null) {
            prefs.setChannelGroupData(null)
            getService().exportData(data)
        }

        onGroupsChanged()
    }

    override fun onProfileChanged() {
        restoreState()
    }

    /**
     * The storage sync gave the service other groups (see ServiceProfileData.onDataSynced): the channels of the groups are read again
     */
    override fun onProfileDataSynced(keys: Set<String>) {
        if (keys.contains(ServiceProfileData.SUBSCRIPTION_GROUPS)) {
            onGroupsChanged()
        }
    }

    private fun getService(): ChannelGroupService =
        service ?: YouTubeServiceManager.instance().getChannelGroupService().also { service = it }

    companion object {
        @SuppressLint("StaticFieldLeak")
        private var instance: ChannelGroupServiceWrapper? = null

        @JvmStatic
        fun instance(context: Context?): ChannelGroupServiceWrapper? {
            if (instance == null && context != null) {
                instance = ChannelGroupServiceWrapper(context.applicationContext)
            }

            return instance
        }
    }
}
