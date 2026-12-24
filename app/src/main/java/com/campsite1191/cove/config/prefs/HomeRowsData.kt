package com.campsite1191.cove.config.prefs

import android.content.Context
import android.text.TextUtils
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import com.campsite1191.cove.config.prefs.AppPrefs.ProfileChangeListener
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.util.helpers.Helpers
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The order of the rows of Home and the rows added to it: the Subscriptions feed, subscription groups (each a row of the uploads
 * of its channels) and channels (each a row of its uploads).<br></br>
 * YouTube's rows come in YouTube's order as one entry, until the ones it shows on every load are put in an order of their own
 * (see [.orderYouTubeRows]). The rest of them stay in YouTube's order, where that entry is.<br></br>
 * Each account has its own, as it has its own sidebar.
 */
@Singleton
class HomeRowsData @Inject constructor(
    @ApplicationContext context: Context,
    private val prefs: AppPrefs
) : ProfileChangeListener {
    private val rowsList: MutableList<Row> = ArrayList()

    // YouTube's rows taken out of Home, by their kind: MediaGroup.ROW_KIND_NONE is the rest of them (see isYouTubeRowShown)
    private val hiddenKindsSet: MutableSet<Int> = HashSet()

    /**
     * A row of Home, or YouTube's rows that aren't in the list on their own
     */
    class Row private constructor(
        val type: Int,
        val kind: Int,
        val channelId: String?,
        /**
         * The title when it was added. A subscription group has its own, it can be renamed.
         */
        val title: String?,
        val channelGroupId: String?
    ) {
        /**
         * Added to Home: not one of YouTube's rows
         */
        fun isAdded(): Boolean = type == TYPE_SUBSCRIPTIONS || type == TYPE_CHANNEL || type == TYPE_CHANNEL_GROUP

        /**
         * The same row: a channel or a subscription group under another title too
         */
        override fun equals(obj: Any?): Boolean {
            if (obj !is Row) {
                return false
            }

            return type == obj.type && kind == obj.kind && Helpers.equals(channelId, obj.channelId) &&
                Helpers.equals(channelGroupId, obj.channelGroupId)
        }

        override fun hashCode(): Int {
            val result = 31 * (31 * type + kind) + (channelId?.hashCode() ?: 0)

            return 31 * result + (channelGroupId?.hashCode() ?: 0)
        }

        override fun toString(): String = Helpers.mergeObj(type, kind, channelId, title, channelGroupId)

        companion object {
            /**
             * YouTube's rows that aren't in the list on their own, in YouTube's order
             */
            const val TYPE_YOUTUBE = 0

            /**
             * One of YouTube's rows that are on every load, by its kind (MediaGroup.ROW_KIND_*)
             */
            const val TYPE_KIND = 1
            const val TYPE_SUBSCRIPTIONS = 2

            /**
             * The uploads of a channel
             */
            const val TYPE_CHANNEL = 3

            /**
             * The uploads of the channels of a subscription group (see ChannelGroupServiceWrapper)
             */
            const val TYPE_CHANNEL_GROUP = 4

            fun youTube(): Row = Row(TYPE_YOUTUBE, MediaGroup.ROW_KIND_NONE, null, null, null)

            fun kind(kind: Int): Row = Row(TYPE_KIND, kind, null, null, null)

            fun subscriptions(): Row = Row(TYPE_SUBSCRIPTIONS, MediaGroup.ROW_KIND_NONE, null, null, null)

            fun channel(channelId: String, title: String?): Row = Row(TYPE_CHANNEL, MediaGroup.ROW_KIND_NONE, channelId, title, null)

            fun channelGroup(channelGroupId: String, title: String?): Row = Row(TYPE_CHANNEL_GROUP, MediaGroup.ROW_KIND_NONE, null, title, channelGroupId)

            internal fun fromString(spec: String?): Row? {
                val split = Helpers.splitObj(spec)

                if (split == null || split.size < 4) {
                    return null
                }

                val type = Helpers.parseInt(split[0])
                val channelId = Helpers.parseStr(split[2])
                // Not in the rows saved before subscription groups could be added
                val channelGroupId = if (split.size > 4) Helpers.parseStr(split[4]) else null

                if (type < TYPE_YOUTUBE || type > TYPE_CHANNEL_GROUP || (type == TYPE_CHANNEL && channelId == null) ||
                    (type == TYPE_CHANNEL_GROUP && channelGroupId == null)
                ) {
                    return null
                }

                return Row(type, Helpers.parseInt(split[1]), channelId, Helpers.parseStr(split[3]), channelGroupId)
            }
        }
    }

    init {
        prefs.addListener(this)
        restoreState()
    }

    /**
     * In their order. YouTube's rows not in the list on their own are where [Row.youTube] is.
     */
    @get:Synchronized
    val rows: List<Row> get() = ArrayList(rowsList)

    /**
     * Home is as YouTube shows it: no row is added and YouTube's rows are in YouTube's order
     */
    @get:Synchronized
    val isDefault: Boolean get() = rowsList.size == 1 && rowsList[0].type == Row.TYPE_YOUTUBE && hiddenKindsSet.isEmpty()

    /**
     * The rows of YouTube of the kind are in Home (see MediaGroup.getRowKind). MediaGroup.ROW_KIND_NONE: the rest of them.
     */
    @Synchronized
    fun isYouTubeRowShown(kind: Int): Boolean = !hiddenKindsSet.contains(kind)

    @Synchronized
    fun setYouTubeRowShown(kind: Int, shown: Boolean) {
        if (if (shown) hiddenKindsSet.remove(kind) else hiddenKindsSet.add(kind)) {
            persistState()
        }
    }

    /**
     * YouTube's rows taken out of Home, by their kind (see isYouTubeRowShown)
     */
    @get:Synchronized
    val hiddenKinds: Set<Int> get() = HashSet(hiddenKindsSet)

    /**
     * In Home: an added row, or YouTube's not taken out (see isYouTubeRowShown)
     */
    @Synchronized
    fun isShown(row: Row): Boolean = row.isAdded() || isYouTubeRowShown(if (row.type == Row.TYPE_KIND) row.kind else MediaGroup.ROW_KIND_NONE)

    /**
     * YouTube's rows that are on every load are in an order of their own (see [.orderYouTubeRows])
     */
    @Synchronized
    fun isYouTubeOrdered(): Boolean = rowsList.any { row -> row.type == Row.TYPE_KIND }

    /**
     * YouTube's rows that are on every load get places of their own, where YouTube's rows were, before the rest of them
     */
    @Synchronized
    fun orderYouTubeRows() {
        if (isYouTubeOrdered()) {
            return
        }

        var index = rowsList.indexOf(Row.youTube())

        for (kind in DEFAULT_KINDS) {
            rowsList.add(index++, Row.kind(kind))
        }

        persistState()
    }

    /**
     * Back to YouTube's order: the added rows keep their places
     */
    @Synchronized
    fun resetYouTubeOrder() {
        if (!isYouTubeOrdered()) {
            return
        }

        rowsList.removeAll { row -> row.type == Row.TYPE_KIND }

        persistState()
    }

    /**
     * To the place, the rows from there on go one down
     */
    @Synchronized
    fun moveRow(row: Row, index: Int) {
        val from = rowsList.indexOf(row)

        if (from == -1 || index < 0 || index >= rowsList.size || from == index) {
            return
        }

        rowsList.add(index, rowsList.removeAt(from))

        persistState()
    }

    /**
     * Rows in a new order, e.g. the ones in Home (see isShown). The others come after them, in their order.
     * Left as they are when one isn't a row (e.g. it was removed since) or one is there twice.
     */
    @Synchronized
    fun applyRows(rows: List<Row>?) {
        if (rows == null || !rowsList.containsAll(rows) || HashSet(rows).size != rows.size) {
            return
        }

        val result = ArrayList(rows)

        for (row in rowsList) {
            if (!result.contains(row)) {
                result.add(row)
            }
        }

        if (result == rowsList) {
            return
        }

        rowsList.clear()
        rowsList.addAll(result)

        persistState()
    }

    @Synchronized
    fun isSubscriptionsAdded(): Boolean = rowsList.contains(Row.subscriptions())

    @Synchronized
    fun applySubscriptionsAdded(added: Boolean) {
        if (added) {
            add(Row.subscriptions())
        } else {
            remove(Row.subscriptions())
        }
    }

    @Synchronized
    fun isChannelAdded(channelId: String?): Boolean = channelId != null && rowsList.contains(Row.channel(channelId, null))

    /**
     * After the rows added before it at the top. Added again, it keeps its place under the new title.
     */
    @Synchronized
    fun addChannel(channelId: String?, title: String?) {
        if (channelId == null) {
            return
        }

        val row = Row.channel(channelId, title)
        val index = rowsList.indexOf(row)

        if (index != -1) {
            if (!Helpers.equals(title, rowsList[index].title)) {
                rowsList[index] = row
                persistState()
            }
            return
        }

        add(row)
    }

    @Synchronized
    fun removeChannel(channelId: String?) {
        if (channelId != null) {
            remove(Row.channel(channelId, null))
        }
    }

    @Synchronized
    fun isChannelGroupAdded(channelGroupId: String?): Boolean = channelGroupId != null && rowsList.contains(Row.channelGroup(channelGroupId, null))

    /**
     * After the rows added before it at the top
     */
    @Synchronized
    fun addChannelGroup(channelGroupId: String?, title: String?) {
        if (channelGroupId != null) {
            add(Row.channelGroup(channelGroupId, title))
        }
    }

    /**
     * The rows of subscription groups refer to the groups by the ids they have now: a group's id comes from its title, the
     * random one it had before is kept as an alias (see ChannelGroupServiceImpl). Rows synced from another device then find the
     * group here. Saved when a row changed.
     * @param canonicalId the group's id now, from any id it had; null when no group has it
     */
    @Synchronized
    fun normalizeChannelGroupIds(canonicalId: (String) -> String?) {
        var isChanged = false
        val result = ArrayList<Row>()

        for (row in rowsList) {
            var normalized = row

            if (row.type == Row.TYPE_CHANNEL_GROUP) {
                val groupId = row.channelGroupId

                if (groupId != null) {
                    val id: String? = canonicalId(groupId)

                    if (id != null && id != groupId) {
                        normalized = Row.channelGroup(id, row.title)
                        isChanged = true
                    }
                }
            }

            // Two rows of one group, made by two devices before
            if (result.contains(normalized)) {
                isChanged = true
            } else {
                result.add(normalized)
            }
        }

        if (isChanged) {
            rowsList.clear()
            rowsList.addAll(result)
            persistState()
        }
    }

    @Synchronized
    fun removeChannelGroup(channelGroupId: String?) {
        if (channelGroupId != null) {
            remove(Row.channelGroup(channelGroupId, null))
        }
    }

    @Synchronized
    fun remove(row: Row) {
        if (row.isAdded() && rowsList.remove(row)) {
            persistState()
        }
    }

    /**
     * New rows go to the top, after the rows added before at the top
     */
    private fun add(row: Row) {
        if (rowsList.contains(row)) {
            return
        }

        var index = 0

        while (index < rowsList.size && rowsList[index].isAdded()) {
            index++
        }

        rowsList.add(index, row)

        persistState()
    }

    @Synchronized
    private fun restoreState() {
        val data = prefs.getProfileData(HOME_ROWS_DATA)
        val split = Helpers.splitData(data)

        rowsList.clear()
        hiddenKindsSet.clear()

        // A fresh install: the Subscriptions feed above YouTube's rows, top channels hidden
        if (TextUtils.isEmpty(data)) {
            rowsList.add(Row.subscriptions())
            rowsList.add(Row.youTube())
            hiddenKindsSet.add(MediaGroup.ROW_KIND_TOP_CHANNELS)
            return
        }

        for (row in Helpers.parseList(split, 0) { spec -> Row.fromString(spec) }) {
            if (!rowsList.contains(row)) {
                rowsList.add(row)
            }
        }

        for (kind in Helpers.parseList(split, 1) { value -> value }) {
            val value = Helpers.parseInt(kind, -1)

            if (value != -1) {
                hiddenKindsSet.add(value)
            }
        }

        // YouTube's rows are always somewhere: after the others when they weren't
        if (!rowsList.contains(Row.youTube())) {
            rowsList.add(Row.youTube())
        }
    }

    /**
     * Right away: Home is loaded again with it
     */
    private fun persistState() {
        prefs.setProfileData(HOME_ROWS_DATA, Helpers.mergeData(Helpers.mergeList(rowsList), Helpers.mergeList(hiddenKindsSet)))
    }

    override fun onProfileChanged() {
        restoreState()
    }

    override fun onProfileDataSynced(keys: Set<String>) {
        if (keys.contains(HOME_ROWS_DATA)) {
            onProfileChanged()
        }
    }

    companion object {
        const val HOME_ROWS_DATA = "home_rows_data"

        /**
         * The order of YouTube's rows that are on every load (see MediaGroup.getRowKind), once they're put in an order of their own
         */
        private val DEFAULT_KINDS = intArrayOf(
            MediaGroup.ROW_KIND_RECOMMENDED,
            MediaGroup.ROW_KIND_RECENTLY_UPLOADED,
            MediaGroup.ROW_KIND_CONTINUE_WATCHING,
            MediaGroup.ROW_KIND_WATCH_LATER,
            MediaGroup.ROW_KIND_SHOWS,
            MediaGroup.ROW_KIND_TOP_CHANNELS,
            MediaGroup.ROW_KIND_SEARCH_TOPICS,
            MediaGroup.ROW_KIND_SHORTS
        )

        /**
         * YouTube's rows that are on every load, by their kind, in the order they get (see orderYouTubeRows)
         */
        val youTubeKinds: List<Int> get() = ArrayList(DEFAULT_KINDS.toList())
    }
}
