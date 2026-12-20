package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.annotation.SuppressLint
import android.content.Context
import android.util.Pair
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.prefs.AppPrefs.ProfileChangeListener
import java.util.Collections

/**
 * The channels excluded from the hiding of the Hide or mark content filters, each from the ones picked
 * (Collaborations, Watch later, Streamed): their videos are marked instead (see VideoGroup).<br></br>
 * A channel is known by its id, or by its name when a card has no id (most TV cards). Each account has its own channels.
 */
class FilterExclusionData private constructor(context: Context) : ProfileChangeListener {
    private val appPrefs: AppPrefs = AppPrefs.instance(context)

    // Read while the videos are added, maybe off the main thread. Replaced on each change.
    @Volatile
    private var channels: List<Channel> = emptyList()

    init {
        appPrefs.addListener(this)
        restoreState()
    }

    /**
     * @param filter one of FILTER_*
     */
    fun isExcluded(filter: Int, channelId: String?, channelName: String?): Boolean {
        val channel = findChannel(channels, channelId, channelName)

        return channel != null && (channel.filters and filter) != 0
    }

    /**
     * Keeps the id or the name the channel had when the card has none
     * @param filter one of FILTER_*
     */
    fun setExcluded(filter: Int, channelIdParam: String?, channelNameParam: String?, exclude: Boolean) {
        var channelId = channelIdParam
        var channelName = channelNameParam

        if (Helpers.allNulls(channelId, channelName)) {
            return
        }

        val channels = ArrayList(this.channels)
        val channel = findChannel(channels, channelId, channelName)
        val filters = channel?.filters ?: 0
        val newFilters = if (exclude) filters or filter else filters and filter.inv()

        if (channel != null && newFilters == filters) {
            return
        }

        val index = channels.indexOf(channel)

        if (channel != null) {
            channels.remove(channel)
            channelId = channelId ?: channel.channelId
            channelName = channelName ?: channel.channelName
        }

        val newChannel = Channel(channelId, channelName, newFilters)

        if (!newChannel.isEmpty()) {
            channels.add(if (index != -1) index else channels.size, newChannel)
        }

        this.channels = channels
        persistState()
    }

    /**
     * @param filter one of FILTER_*
     * @return the id and the name of each channel excluded from the filter, by name
     */
    fun getChannels(filter: Int): List<Pair<String?, String?>> {
        val channels = ArrayList<Channel>()

        for (channel in this.channels) {
            if ((channel.filters and filter) != 0) {
                channels.add(channel)
            }
        }

        channels.sortWith(Comparator { channel1, channel2 ->
            Helpers.compareToIgnoreCase(getTitle(channel1), getTitle(channel2))
        })

        val result = ArrayList<Pair<String?, String?>>()

        for (channel in channels) {
            result.add(Pair(channel.channelId, channel.channelName))
        }

        return result
    }

    private fun restoreState() {
        val split = Helpers.splitData(appPrefs.getProfileData(FILTER_EXCLUSION_DATA))

        @Suppress("UNCHECKED_CAST")
        channels = Collections.unmodifiableList(
            Helpers.parseList(split, 0) { spec -> Channel.fromString(spec) } as MutableList<Channel>
        )
    }

    /**
     * Saved right away: a save still pending when the account changes would go to the new account
     */
    private fun persistState() {
        appPrefs.setProfileData(FILTER_EXCLUSION_DATA, Helpers.mergeData(channels))
    }

    override fun onProfileChanged() {
        restoreState()
    }

    override fun onProfileDataSynced(keys: Set<String>) {
        if (keys.contains(FILTER_EXCLUSION_DATA)) {
            onProfileChanged()
        }
    }

    private class Channel(
        val channelId: String?,
        val channelName: String?,
        val filters: Int
    ) {
        fun isEmpty(): Boolean = filters == 0 || Helpers.allNulls(channelId, channelName)

        /**
         * The same id when both have one, the same name otherwise
         */
        fun isSame(channelId: String?, channelName: String?): Boolean {
            if (this.channelId != null && channelId != null) {
                return this.channelId == channelId
            }

            return this.channelName != null && this.channelName == channelName
        }

        override fun toString(): String = Helpers.mergeObj(channelId, channelName, filters)

        companion object {
            fun fromString(specs: String?): Channel? {
                val split = Helpers.splitObj(specs)

                if (split == null || split.size != 3) {
                    return null
                }

                val channel = Channel(Helpers.parseStr(split[0]), Helpers.parseStr(split[1]), Helpers.parseInt(split, 2, 0))

                return if (channel.isEmpty()) null else channel
            }
        }
    }

    companion object {
        @JvmField
        val FILTER_EXCLUSION_DATA = "filter_exclusion_data"

        // A bit per filter. Saved: don't change them.
        const val FILTER_COLLABORATIONS = 1
        const val FILTER_WATCH_LATER = 1 shl 1
        const val FILTER_STREAMED = 1 shl 2

        /**
         * The filters a channel can be excluded from, in the order of the Hide or mark content settings.
         * Not Shows: a show card has the show, not its channel. Not Top channels and Explore topics: they hide whole rows.
         */
        @JvmField
        val FILTERS = intArrayOf(FILTER_COLLABORATIONS, FILTER_WATCH_LATER, FILTER_STREAMED)

        @SuppressLint("StaticFieldLeak")
        private var instance: FilterExclusionData? = null

        @JvmStatic
        fun instance(context: Context?): FilterExclusionData =
            instance ?: FilterExclusionData(checkNotNull(context).applicationContext).also { instance = it }

        private fun getTitle(channel: Channel): String? = channel.channelName ?: channel.channelId

        private fun findChannel(channels: List<Channel>, channelId: String?, channelName: String?): Channel? {
            if (Helpers.allNulls(channelId, channelName)) {
                return null
            }

            for (channel in channels) {
                if (channel.isSame(channelId, channelName)) {
                    return channel
                }
            }

            return null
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
