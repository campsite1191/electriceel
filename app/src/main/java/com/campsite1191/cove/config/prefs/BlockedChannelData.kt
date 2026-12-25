package com.campsite1191.cove.config.prefs

import android.content.Context
import com.campsite1191.cove.config.prefs.AppPrefs.ProfileChangeListener
import com.campsite1191.cove.config.prefs.common.PendingSave
import com.campsite1191.cove.util.helpers.Helpers
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.TreeSet
import java.util.concurrent.CopyOnWriteArrayList
import javax.inject.Inject
import javax.inject.Singleton
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * The channels are matched by the channel id, by the name only when there's no channel id to compare (see Channel#matches).<br></br>
 * Read for each video of the rows, maybe off the main thread, so the channels are read and changed under the lock.
 */
@Singleton
class BlockedChannelData @Inject constructor(
    @ApplicationContext context: Context,
    private val prefs: AppPrefs
) : ProfileChangeListener {
    private val stateLock = ReentrantLock()

    // Alphabetical, as the Blocked channels section shows them. Two channels of the same name are two entries.
    private val channels = TreeSet<Channel>(Comparator { channel1, channel2 -> compare(channel1, channel2) })
    private val pendingSave = PendingSave { persistStateInt() }

    // Notified on the thread of the change: the storage sync's for a synced list
    private val listeners = CopyOnWriteArrayList<BlockedChannelListener>()

    private class Channel(val channelId: String?, val channelName: String?) {
        /**
         * By the channel id when both have one: the channel stays blocked after it's renamed, and another channel of the same name
         * isn't blocked. Otherwise by the name, ignoring case: a card without the id (e.g. of Home), a channel blocked from one, or
         * a card of a playlist, whose id is its page's ("VL...") rather than its channel's.
         */
        fun matches(id: String?, name: String?): Boolean {
            if (isChannelId(channelId) && isChannelId(id)) {
                return channelId == id
            }

            return channelName != null && channelName.equals(name, ignoreCase = true)
        }

        override fun toString(): String = Helpers.mergeObj(channelId, channelName)

        companion object {
            fun fromString(specs: String?): Channel? {
                val split = Helpers.splitObj(specs)

                if (split == null || split.size != 2) {
                    return null
                }

                return Channel(Helpers.parseStr(split[0]), Helpers.parseStr(split[1]))
            }
        }
    }

    fun interface BlockedChannelListener {
        fun onChanged()
    }

    init {
        prefs.addListener(this)
        restoreState()
    }

    /**
     * Add a channel to the block list. Its entry of before goes (e.g. under the name the channel had then).
     */
    fun addChannel(channelId: String?, channelName: String?) {
        if (listOf(channelId, channelName).all { it == null }) {
            return
        }

        (stateLock).withLock {
            removeMatching(channelId, channelName)
            channels.add(Channel(channelId, channelName))
        }

        persistState()
        notifyListeners()
    }

    /**
     * Remove a channel from the list: every entry that blocks it (see containsChannel)
     */
    fun removeChannel(channelId: String?, channelName: String?) {
        if (listOf(channelId, channelName).all { it == null } || isEmpty) {
            return
        }

        (stateLock).withLock {
            removeMatching(channelId, channelName)
        }

        persistState()
        notifyListeners()
    }

    /**
     * Gives the channel blocked by its name alone its id, once it's found (see BlockedChannelManager.block).
     * Nothing when it's been unblocked since.
     */
    fun updateChannelId(channelName: String?, channelId: String?) {
        updateChannelId(channelName, channelId, channelName)
    }

    /**
     * As [.setChannelId], under the name the channel has now: renamed since it was blocked
     * (see BlockedChannelResolver)
     */
    fun updateChannelId(channelName: String?, channelId: String?, currentName: String?) {
        if (channelName == null || !isChannelId(channelId)) {
            return
        }

        (stateLock).withLock {
            if (!containsNameOnly(channelName)) {
                return
            }

            removeMatching(channelId, channelName)
            channels.add(Channel(channelId, currentName ?: channelName))
        }

        persistState()
        notifyListeners()
    }

    /**
     * Check if a channel is blocked
     */
    fun containsChannel(channelId: String?, channelName: String?): Boolean = stateLock.withLock {
        if (listOf(channelId, channelName).all { it == null } || channels.isEmpty()) {
            return@withLock false
        }

        for (channel in channels) {
            if (channel.matches(channelId, channelName)) {
                return@withLock true
            }
        }

        false
    }

    /**
     * A channel blocked with its id that a card without one might be of: by the card's name, or by the id found for that name
     * (see BlockedChannelManager). The card's video tells which channel it is.
     */
    fun mayContainChannel(channelId: String?, channelName: String?): Boolean = stateLock.withLock {
        for (channel in channels) {
            if (isChannelId(channel.channelId) && (channel.matches(channelId, null) || channel.matches(null, channelName))) {
                return@withLock true
            }
        }

        false
    }

    /**
     * A channel is blocked with its id: the cards that have none are looked up (see BlockedChannelManager)
     */
    fun hasChannelIds(): Boolean = stateLock.withLock {
        for (channel in channels) {
            if (isChannelId(channel.channelId)) {
                return@withLock true
            }
        }

        false
    }

    /**
     * Get all blocked channels with their names
     *
     * @return List of channelId -> channel name
     */
    val channelIdsWithNames: List<Pair<String?, String?>>
        get() = stateLock.withLock {
            val result = ArrayList<Pair<String?, String?>>()

            for (item in channels) {
                result.add(Pair(item.channelId, item.channelName))
            }

            result
        }

    /**
     * Get the count of blacklisted channels
     *
     * @return Number of blacklisted channels
     */
    val channelCount: Int get() = stateLock.withLock { channels.size }

    val isEmpty: Boolean
        get() = stateLock.withLock { channels.isEmpty() }

    /**
     * Clear all blacklisted channels
     */
    fun clear() {
        (stateLock).withLock {
            channels.clear()
        }

        persistState()
    }

    private fun removeMatching(channelId: String?, channelName: String?) {
        channels.removeIf { channel -> channel.matches(channelId, channelName) }
    }

    /**
     * The channel of this name is blocked by the name alone (no id, or a playlist page's "VL..."): it can get its id (see setChannelId)
     */
    fun containsNameOnlyChannel(channelName: String?): Boolean = stateLock.withLock { channelName != null && containsNameOnly(channelName) }

    private fun containsNameOnly(channelName: String?): Boolean {
        for (channel in channels) {
            if (!isChannelId(channel.channelId) && channel.matches(null, channelName)) {
                return true
            }
        }

        return false
    }

    private fun restoreState() {
        stateLock.withLock {
            val data = prefs.getProfileData(BLOCKED_CHANNEL_DATA)

            val split = Helpers.splitData(data)

            channels.clear()
            channels.addAll(Helpers.parseList(split, 0) { spec -> Channel.fromString(spec) })
            // null

            restoreOldData(split)
        }
    }

    private fun restoreOldData(split: Array<String>?) {
        val channelIdsWithNames = Helpers.parseMap(split, 1, { value -> Helpers.parseStr(value) }, { value -> Helpers.parseStr(value) })

        if (channelIdsWithNames.isNotEmpty()) {
            for ((channelId, channelName) in channelIdsWithNames) {
                if (!containsChannel(channelId, channelName)) {
                    channels.add(Channel(channelId, channelName))
                }
            }
        }
    }

    fun persistNow() {
        pendingSave.post()
    }

    private fun persistState() {
        pendingSave.post()
    }

    private fun persistStateInt() {
        val channels: List<Channel>

        (stateLock).withLock {
            channels = ArrayList(this.channels)
        }

        prefs.setProfileData(BLOCKED_CHANNEL_DATA, Helpers.mergeData(channels, null))
    }

    fun addListener(listener: BlockedChannelListener) {
        if (!listeners.contains(listener)) {
            listeners.add(listener)
        }
    }

    fun removeListener(listener: BlockedChannelListener) {
        listeners.remove(listener)
    }

    private fun notifyListeners() {
        for (listener in listeners) {
            listener.onChanged()
        }
    }

    /**
     * Another account's list, or the list synced from another device: its channels without an id are looked up too
     * (see BlockedChannelResolver)
     */
    override fun onProfileChanged() {
        restoreState()
        notifyListeners()
    }

    override fun persistPendingData() {
        pendingSave.flush()
    }

    override fun onProfileDataSynced(keys: Set<String>) {
        if (keys.contains(BLOCKED_CHANNEL_DATA)) {
            onProfileChanged()
        }
    }

    companion object {
        const val BLOCKED_CHANNEL_DATA = "blocked_channel_data"
        private const val CHANNEL_ID_PREFIX = "UC"

        /**
         * A channel's id ("UC..."), not a playlist page's ("VL...")
         */
        fun isChannelId(id: String?): Boolean = id != null && id.startsWith(CHANNEL_ID_PREFIX)

        /**
         * By the name, then by the id: the entries of two channels of the same name are both kept
         */
        private fun compare(channel1: Channel, channel2: Channel): Int {
            val result = Helpers.compareToIgnoreCase(channel1.channelName, channel2.channelName)

            if (result != 0) {
                return result
            }

            if (channel1.channelId == null || channel2.channelId == null) {
                return if (channel1.channelId == null) (if (channel2.channelId == null) 0 else -1) else 1 // nulls first
            }

            return channel1.channelId.compareTo(channel2.channelId)
        }
    }
}
