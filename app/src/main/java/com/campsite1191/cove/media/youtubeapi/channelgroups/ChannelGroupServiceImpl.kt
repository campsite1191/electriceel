package com.campsite1191.cove.media.youtubeapi.channelgroups

import android.net.Uri
import com.campsite1191.cove.media.googleapi.youtubedata3.YouTubeDataServiceInt
import com.campsite1191.cove.media.mediaserviceinterfaces.ChannelGroupService
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ItemGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ItemGroup.Item
import com.campsite1191.cove.media.youtubeapi.channelgroups.importing.grayjay.GrayJayService
import com.campsite1191.cove.media.youtubeapi.channelgroups.importing.newpipe.NewPipeService
import com.campsite1191.cove.media.youtubeapi.channelgroups.importing.pockettube.PocketTubeService
import com.campsite1191.cove.media.youtubeapi.channelgroups.models.ItemGroupImpl
import com.campsite1191.cove.media.youtubeapi.channelgroups.models.ItemImpl
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServicePrefs
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.helpers.Helpers
import java.io.File
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.properties.Delegates

internal object ChannelGroupServiceImpl :
    MediaServicePrefs.ProfileChangeListener,
    ChannelGroupService {
    private val stateLock = ReentrantLock()
    private const val SUBSCRIPTIONS_GROUP_ID: String = "1000"
    private const val SUBSCRIPTIONS_GROUP_NAME: String = "Subscriptions"
    private const val NOTIFICATIONS_GROUP_ID: String = "1001"
    private const val NOTIFICATIONS_GROUP_NAME: String = "Notifications"
    const val CHANNEL_GROUP_DATA = "channel_group_data"
    private val importServices = listOf(PocketTubeService, GrayJayService, NewPipeService)
    private var allChannelGroups: MutableList<ItemGroup> by Delegates.notNull()
    private var persistAction: Job? = null

    /**
     * One write of the groups at a time (see persistDataReal), apart from the lock of the groups
     */
    private val writeLock = ReentrantLock()
    var cachedChannel: Item? = null

    init {
        MediaServicePrefs.addListener(this)
        restoreData()
    }

    override fun onProfileChanged() {
        restoreData()
    }

    /**
     * Each read and edit of the groups holds the lock of this object (persistDataReal's read too, not its write): they're read and
     * edited on several threads (a video's metadata, the Notifications' sync, the subscribe and bell buttons, an import), and two edits
     * of the list at once could leave a null in it, as one of a group's items did (see ItemGroupImpl.getItems). A copy.
     */
    override val channelGroups: List<ItemGroup>
        get() = stateLock.withLock { allChannelGroups.filter { it.id != SUBSCRIPTIONS_GROUP_ID && it.id != NOTIFICATIONS_GROUP_ID } }

    override fun addChannelGroup(group: ItemGroup) {
        stateLock.withLock {
            // Move to the top
            allChannelGroups.remove(group)
            allChannelGroups.add(0, group)
            persistData()
        }
    }

    override fun removeChannelGroup(group: ItemGroup?) {
        stateLock.withLock {
            if (allChannelGroups.contains(group)) {
                allChannelGroups.remove(group)
                persistData()
            }
        }
    }

    override fun findChannelGroupById(channelGroupId: String?): ItemGroup? = stateLock.withLock {
        if (channelGroupId == null) {
            return@withLock null
        }

        // Else by an id the group had before its id came from its title: a reference made before, here or on another device
        allChannelGroups.firstOrNull { it.id == channelGroupId } ?: allChannelGroups.firstOrNull { ItemGroupImpl.hasId(it, channelGroupId) }
    }

    override fun findChannelGroupByTitle(title: String): ItemGroup? = stateLock.withLock {
        for (group in allChannelGroups) {
            if (group.title == title) {
                return@withLock group
            }
        }

        null
    }

    // fun backupSubscribedChannels(subscribedChannels: MediaGroup) {
    //    val items = subscribedChannels.mediaItems?.map {
    //        ItemImpl(it.channelId, it.title, it.cardImageUrl, it.videoId, it.secondTitle)
    //    } ?: return
    //    val group = ItemGroupImpl(SUBSCRIPTION_GROUP_ID, SUBSCRIPTION_GROUP_NAME, null, items.toMutableList())
    //    addChannelGroup(group)
    // }

    val subscribedChannelGroup: ItemGroup get() = findOrInitGroup(SUBSCRIPTIONS_GROUP_ID, SUBSCRIPTIONS_GROUP_NAME)

    val subscribedChannelIds: Array<String>? get() = findChannelIdsForGroup(SUBSCRIPTIONS_GROUP_ID)

    val notificationChannelGroup: ItemGroup get() = findOrInitGroup(NOTIFICATIONS_GROUP_ID, NOTIFICATIONS_GROUP_NAME)

    val notificationChannelIds: Array<String>? get() = findChannelIdsForGroup(NOTIFICATIONS_GROUP_ID)

    override fun findChannelIdsForGroup(channelGroupId: String?): Array<String>? {
        if (channelGroupId == null) {
            return null
        }

        val result: MutableList<String> = ArrayList()

        findChannelGroupById(channelGroupId)?.let {
            for (channel in it.items) {
                channel.channelId?.let { result.add(it) }
            }
        }

        return result.toTypedArray().ifEmpty { null }
    }

    override fun isEmpty(): Boolean = stateLock.withLock { allChannelGroups.isEmpty() }

    override fun importGroupsObserve(uri: Uri): Flow<List<ItemGroup>> = Coroutines.fromCallable { importGroupsReal(uri) }

    override fun importGroupsObserve(file: File): Flow<List<ItemGroup>> = Coroutines.fromCallable { importGroupsReal(file) }

    override fun createChannelGroup(title: String, iconUrl: String?, items: List<Item>): ItemGroup = ItemGroupImpl(
        id = ItemGroupImpl.subscriptionGroupId(title, ::findChannelGroupById),
        title = title,
        iconUrl = iconUrl,
        itemList = items.toMutableList()
    )

    /**
     * The id stays: what refers to the group keeps finding it
     */
    override fun renameChannelGroup(itemGroup: ItemGroup, title: String) {
        addChannelGroup(ItemGroupImpl(itemGroup.id, title, itemGroup.iconUrl, itemGroup.items.toMutableList(), itemGroup.badge, aliasesOf(itemGroup)))
    }

    private fun aliasesOf(group: ItemGroup): List<String> = ItemGroupImpl.aliasesOf(group)

    /**
     * See ItemGroupImpl.normalized. Subscriptions and Notifications keep their ids, and so does a group whose id already came
     * from a title (renamed since, maybe).
     */
    private fun normalized(groups: List<ItemGroup>): Pair<MutableList<ItemGroup>, Boolean> = ItemGroupImpl.normalized(groups, ::isKept) { title, groupOf -> ItemGroupImpl.subscriptionGroupId(title, groupOf) }

    private fun isKept(group: ItemGroup): Boolean = group.id == SUBSCRIPTIONS_GROUP_ID || group.id == NOTIFICATIONS_GROUP_ID || ItemGroupImpl.isTitleId(group.id)

    override fun createChannel(channelId: String, title: String?, iconUrl: String?): Item = ItemImpl(channelId = channelId, title = title, iconUrlValue = iconUrl)

    private fun importGroupsReal(uri: Uri): List<ItemGroup>? {
        val groups = importServices.firstNotNullOfOrNull { it.importGroups(uri) } ?: return null
        return persistGroups(groups)
    }

    private fun importGroupsReal(file: File): List<ItemGroup>? {
        val groups = importServices.firstNotNullOfOrNull {
            val result = it.importGroups(file)
            if (it is NewPipeService && result != null) {
                // NewPipe can export only subscribed channels
                result.firstOrNull()?.items?.let {
                    subscribedChannelGroup.addAll(it)
                }
                emptyList()
            } else {
                result
            }
        } ?: return null
        return persistGroups(groups)
    }

    private fun persistGroups(groups: List<ItemGroup>): List<ItemGroup> = stateLock.withLock {
        val result = mutableListOf<ItemGroup>()

        groups.forEach {
            // val idx = mChannelGroups?.indexOf(it) ?: -1
            val contains = allChannelGroups.any { item -> item.title == it.title }
            if (contains) { // already exists
                // mChannelGroups?.add(ChannelGroupImpl(title = "${it.title} 2", iconUrl = it.iconUrl, channels = it.channels))
                return@forEach
            }

            // The id from the title, as a group made here: the importers' are random, a file's may be another group's here
            val group = if (ItemGroupImpl.isTitleId(it.id) && findChannelGroupById(it.id) == null) {
                it
            } else {
                ItemGroupImpl(
                    ItemGroupImpl.subscriptionGroupId(it.title.orEmpty(), ::findChannelGroupById),
                    it.title.orEmpty(),
                    it.iconUrl,
                    it.items.toMutableList(),
                    it.badge
                )
            }
            allChannelGroups.add(group)
            result.add(group)
        }

        if (result.isNotEmpty()) {
            persistData()
        }

        result
    }

    override fun exportData(data: String?) {
        data?.let {
            restoreData(it)
            persistData()
        }
    }

    fun subscribe(subscribe: Boolean, channelId: String, title: String?, iconUrl: String?) {
        val group: ItemGroup = subscribedChannelGroup

        if (subscribe) {
            val realCachedChannel = cachedChannel
            val newChannel = if (channelId == realCachedChannel?.channelId) {
                realCachedChannel
            } else if (title == null || iconUrl == null) {
                val channelMetadata = YouTubeDataServiceInt.getChannelMetadata(channelId)
                val metadata = channelMetadata?.firstOrNull()
                ItemImpl(channelId, metadata?.title ?: title, metadata?.cardImageUrl ?: iconUrl)
            } else {
                ItemImpl(channelId, title, iconUrl)
            }
            group.add(newChannel)
        } else {
            group.remove(channelId)
        }
    }

    fun isSubscribed(channelId: String): Boolean {
        val group: ItemGroup? = findChannelGroupById(SUBSCRIPTIONS_GROUP_ID)

        return group?.contains(channelId) ?: false
    }

    private fun restoreData() {
        val data = MediaServicePrefs.getProfileData(CHANNEL_GROUP_DATA)
        restoreData(data)
    }

    private fun restoreData(data: String?) {
        stateLock.withLock {
            val split = Helpers.splitData(data)
            val (groups, changed) = normalized(Helpers.parseList(split, 0, ItemGroupImpl::fromString))

            allChannelGroups = groups

            if (changed) {
                persistData()
            }
        }
    }

    fun persistData() {
        Coroutines.disposeActions(persistAction)
        persistAction = Coroutines.runAsync(::persistDataReal)
    }

    // One write at a time, each taking the groups as they are when it starts: the one that runs last writes the newest. The file is
    // written outside the lock of the groups (see getChannelGroups): a lookup on the main thread (Home's rows, the menus) doesn't wait
    // for the disk.
    private fun persistDataReal() {
        (writeLock).withLock {
            val data = (stateLock).withLock { Helpers.mergeData(allChannelGroups) }
            MediaServicePrefs.setProfileData(CHANNEL_GROUP_DATA, data)
        }
    }

    /**
     * Found and made at once: two threads asking for a group not made yet (e.g. a video's metadata and the Notifications' sync) got
     * one each, and the edits of the one added first were lost
     */
    private fun findOrInitGroup(id: String, title: String): ItemGroup = stateLock.withLock { findChannelGroupById(id) ?: initGroup(id, title) }

    private fun initGroup(id: String, title: String): ItemGroup {
        val group = ItemGroupImpl(id, title, null, mutableListOf())
        addChannelGroup(group)

        return group
    }
}
