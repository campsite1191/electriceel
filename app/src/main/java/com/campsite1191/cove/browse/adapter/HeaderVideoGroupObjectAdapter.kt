package com.campsite1191.cove.browse.adapter

import android.text.TextUtils
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.util.helpers.Helpers

class HeaderVideoGroupObjectAdapter : VideoGroupObjectAdapter() {
    private var header: Any? = null
    private var allItems: List<Video>? = null
    private var allGroupsKept: List<VideoGroup>? = null // keep away from garbage collector

    override fun size(): Int = super.size() + if (header != null) 1 else 0

    override fun get(index: Int): Any? {
        if (index == 0 && header != null) {
            return header
        }

        return super.get(if (header != null) index - 1 else index)
    }

    override fun indexOf(item: Video?): Int {
        val index = super.indexOf(item)
        return if (header != null && index != -1) index + 1 else index
    }

    override fun indexOfAlt(item: Video?): Int {
        val index = super.indexOfAlt(item)
        return if (header != null && index != -1) index + 1 else index
    }

    override fun clear() {
        super.clear()

        allItems = null
        allGroupsKept = null
    }

    fun applyHeader(header: Any?) {
        if (header == null && this.header != null) {
            notifyItemRangeRemoved(0, 1)
        }

        this.header = header
    }

    val headerProp: Any? get() = header

    /**
     * The header is bound again, e.g. the field that filters the channels shows a text set elsewhere
     */
    fun notifyHeaderChanged() {
        if (header != null) {
            // Not this class's: it counts the items after the header
            super.notifyItemRangeChanged(0, 1)
        }
    }

    fun filter(text: String?) {
        if (allItems == null) {
            allItems = ArrayList(all)
            allGroupsKept = ArrayList(allGroups)
        }

        super.clear()

        if (TextUtils.isEmpty(text)) {
            add(allItems)
            return
        }

        val result = allItems?.filter { video ->
            if (requireNotNull(text).length > 1 || Helpers.isNumeric(text)) {
                Helpers.contains(video.displayTitle(), text)
            } else {
                Helpers.startsWith(video.displayTitle(), text)
            }
        }?.toMutableList()

        // Move 'started with text' channels to the top
        if (result != null && (requireNotNull(text).length > 1 || Helpers.isNumeric(text))) {
            result.sortWith(
                Comparator { o1, o2 ->
                    val title1 = o1.displayTitle()
                    val title2 = o2.displayTitle()
                    val starts1 = Helpers.startsWith(title1, text)
                    val starts2 = Helpers.startsWith(title2, text)

                    if (starts1 == starts2) {
                        requireNotNull(title1).compareTo(requireNotNull(title2))
                    } else if (starts1) {
                        -1
                    } else {
                        1
                    }
                }
            )
        }

        add(result)
    }
}
