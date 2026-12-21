package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.annotation.SuppressLint
import android.content.Context
import android.util.Pair
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.prefs.AppPrefs.ProfileChangeListener
import com.campsite1191.cove.smartyoutubetv2.common.prefs.common.PendingSave
import java.util.Comparator
import java.util.TreeSet
import java.util.concurrent.CopyOnWriteArrayList

/**
 * The channels are matched by the channel id, by the name only when there's no channel id to compare (see Channel#matches).<br></br>
 * Read for each video of the rows, maybe off the main thread, so the channels are read and changed under the lock.
 */
class BlockedChannelData private constructor(context: Context) : ProfileChangeListener {
    private val prefs: AppPrefs = AppPrefs.instance(context)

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
        if (Helpers.allNulls(channelId, channelName)) {
            return
        }

        synchronized(this) {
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
        if (Helpers.allNulls(channelId, channelName) || isEmpty) {
            return
        }

        synchronized(this) {
            removeMatching(channelId, channelName)
        }

        persistState()
        notifyListeners()
    }

    /**
     * Gives the channel blocked by its name alone its id, once it's found (see BlockedChannelManager.block).
     * Nothing when it's been unblocked since.
     */
    fun setChannelId(channelName: String?, channelId: String?) {
        setChannelId(channelName, channelId, channelName)
    }

    /**
     * As [.setChannelId], under the name the channel has now: renamed since it was blocked
     * (see BlockedChannelResolver)
     */
    fun setChannelId(channelName: String?, channelId: String?, currentName: String?) {
        if (channelName == null || !isChannelId(channelId)) {
            return
        }

        synchronized(this) {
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
    @Synchronized
    fun containsChannel(channelId: String?, channelName: String?): Boolean {
        if (Helpers.allNulls(channelId, channelName) || channels.isEmpty()) {
            return false
        }

        for (channel in channels) {
            if (channel.matches(channelId, channelName)) {
                return true
            }
        }

        return false
    }

    /**
     * A channel blocked with its id that a card without one might be of: by the card's name, or by the id found for that name
     * (see BlockedChannelManager). The card's video tells which channel it is.
     */
    @Synchronized
    fun mayContainChannel(channelId: String?, channelName: String?): Boolean {
        for (channel in channels) {
            if (isChannelId(channel.channelId) && (channel.matches(channelId, null) || channel.matches(null, channelName))) {
                return true
            }
        }

        return false
    }

    /**
     * A channel is blocked with its id: the cards that have none are looked up (see BlockedChannelManager)
     */
    @Synchronized
    fun hasChannelIds(): Boolean {
        for (channel in channels) {
            if (isChannelId(channel.channelId)) {
                return true
            }
        }

        return false
    }

    /**
     * Get all blocked channels with their names
     *
     * @return List of channelId -> channel name
     */
    @Synchronized
    fun getChannelIdsWithNames(): List<Pair<String?, String?>> {
        val result = ArrayList<Pair<String?, String?>>()

        for (item in channels) {
            result.add(Pair(item.channelId, item.channelName))
        }

        return result
    }

    /**
     * Get the count of blacklisted channels
     *
     * @return Number of blacklisted channels
     */
    @Synchronized
    fun getChannelCount(): Int = channels.size

    @get:Synchronized
    val isEmpty: Boolean
        get() = channels.isEmpty()

    /**
     * Clear all blacklisted channels
     */
    fun clear() {
        synchronized(this) {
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
    @Synchronized
    fun containsNameOnlyChannel(channelName: String?): Boolean = channelName != null && containsNameOnly(channelName)

    private fun containsNameOnly(channelName: String?): Boolean {
        for (channel in channels) {
            if (!isChannelId(channel.channelId) && channel.matches(null, channelName)) {
                return true
            }
        }

        return false
    }

    @Synchronized
    private fun restoreState() {
        val data = prefs.getProfileData(BLOCKED_CHANNEL_DATA)

        val split = Helpers.splitData(data)

        channels.clear()
        channels.addAll(Helpers.parseList(split, 0) { spec -> Channel.fromString(spec) })
        // null

        restoreOldData(split)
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

        synchronized(this) {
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

        @SuppressLint("StaticFieldLeak")
        private var instance: BlockedChannelData? = null

        @JvmStatic
        fun instance(context: Context?): BlockedChannelData =
            instance ?: BlockedChannelData(checkNotNull(context).applicationContext).also { instance = it }

        /**
         * A channel's id ("UC..."), not a playlist page's ("VL...")
         */
        @JvmStatic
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

        /**
         * The next instance reads the saved values again
         */
        @JvmStatic
        fun resetInstanceForTesting() {
            instance = null
        }
    }
}
