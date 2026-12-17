package com.liskovsoft.smartyoutubetv2.tv.ui.modern.browse

import androidx.leanback.widget.PresenterSelector
import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup
import com.liskovsoft.smartyoutubetv2.common.misc.ShownVideoFilter
import com.liskovsoft.smartyoutubetv2.tv.adapter.VideoGroupObjectAdapter
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.GridFragmentHelper
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.HiddenRows
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil
import java.util.regex.Pattern

/**
 * Shelves (rows) of a section.
 * Applies VideoGroup actions with the same semantics as the classic rows fragment.
 */
class ShelfListModel(
    private val cardPresenter: PresenterSelector,
    private val listener: Listener,
) {
    interface Listener {
        fun onShelfInserted(position: Int)
        fun onShelfRemoved(position: Int)
        fun onShelvesCleared()
    }

    class Shelf internal constructor(
        val title: String?,
        val isShorts: Boolean,
        val adapter: VideoGroupObjectAdapter,
    )

    private val shelves = mutableListOf<Shelf>()
    private val adapters = hashMapOf<Int, VideoGroupObjectAdapter>()
    private val shelvesById = hashMapOf<Int, Shelf>()
    private val hiddenShelves = HiddenRows(object : HiddenRows.Rows<Shelf> {
        override fun size(): Int = shelves.size

        override fun get(index: Int): Shelf = shelves[index]

        override fun add(index: Int, row: Shelf) {
            shelves.add(index, row)
            listener.onShelfInserted(index)
        }

        override fun remove(index: Int) {
            shelves.removeAt(index)
            listener.onShelfRemoved(index)
        }
    })

    fun apply(group: VideoGroup) {
        val action = group.action

        when (action) {
            VideoGroup.ACTION_REPLACE -> {
                if (group.position == -1) {
                    clear()
                } else {
                    removeById(group.id)
                }
            }
            VideoGroup.ACTION_REMOVE -> {
                adapters[group.id]?.let { adapter ->
                    adapter.remove(group)

                    if (adapter.isEmpty) {
                        removeById(group.id)
                    }
                }

                ShownVideoFilter.apply(GlobalPreferences.context())
                return
            }
            VideoGroup.ACTION_REMOVE_AUTHOR -> {
                adapters[group.id]?.removeAuthor(group)
                return
            }
            VideoGroup.ACTION_SYNC -> {
                adapters[group.id]?.sync(group)
                return
            }
        }

        if (group.isEmpty && !group.hasHiddenCards()) {
            return
        }

        val existing = GridFragmentHelper.findRelatedAdapter(adapters, group) { _: Boolean -> }

        if (existing != null) {
            existing.add(group)
            updateShelfVisibility(findShelf(existing))
            return
        }

        val adapter = VideoGroupObjectAdapter(group, cardPresenter)
        val id = group.id
        adapters[id] = adapter
        val shelf = Shelf(group.title, isShorts(group), adapter)
        shelvesById[id] = shelf
        adapter.setOnFiltered {
            if (adapters[id] === adapter) {
                updateShelfVisibility(shelvesById[id])
            }
        }

        var position = group.position
        if (position == -1 || position > shelves.size) {
            position = shelves.size
        }

        if (group.showsNoVideo()) {
            hiddenShelves.addHidden(shelf, position)
            return
        }

        shelves.add(position, shelf)
        listener.onShelfInserted(position)
        hiddenShelves.onShown(shelf)
    }

    private fun updateShelfVisibility(shelf: Shelf?) {
        if (shelf == null) {
            return
        }

        val showsNoVideo = shelf.adapter.showsNoVideo()

        if (showsNoVideo && !hiddenShelves.isHidden(shelf)) {
            hiddenShelves.hide(shelf)
        } else if (!showsNoVideo && hiddenShelves.isHidden(shelf)) {
            hiddenShelves.show(shelf)
        }
    }

    private fun findShelf(adapter: VideoGroupObjectAdapter): Shelf? {
        return shelvesById.values.firstOrNull { it.adapter === adapter }
    }

    fun clear() {
        shelves.clear()
        adapters.clear()
        shelvesById.clear()
        hiddenShelves.clear()
        listener.onShelvesCleared()
    }

    fun size(): Int = shelves.size

    fun get(position: Int): Shelf = shelves[position]

    fun isEmpty(): Boolean = shelves.isEmpty()

    fun isNearEnd(shelfPosition: Int, itemIndex: Int): Boolean {
        if (shelfPosition < 0 || shelfPosition >= shelves.size) {
            return false
        }

        return itemIndex > shelves[shelfPosition].adapter.size() - ViewUtil.ROW_SCROLL_CONTINUE_NUM
    }

    private fun removeById(id: Int) {
        val adapter = adapters.remove(id)
        val removed = shelvesById.remove(id)

        if (removed != null) {
            hiddenShelves.remove(removed)
        }

        if (adapter == null) {
            return
        }

        val index = shelves.indexOfFirst { it.adapter === adapter }

        if (index != -1) {
            shelves.removeAt(index)
            listener.onShelfRemoved(index)
        }
    }

    companion object {
        private val VERTICAL_THUMB = Pattern.compile("/(oar\\d*|oardefault|sardefault)\\.")

        /**
         * Some sources (search) don't flag their shorts: vertical thumbnails tell them apart.
         */
        @JvmStatic
        fun isShorts(group: VideoGroup): Boolean {
            if (group.isShorts) {
                return true
            }

            val videos = group.videos

            if (videos.isNullOrEmpty()) {
                return false
            }

            return videos.take(8).all { video ->
                val url = video.cardImageUrl
                url != null && VERTICAL_THUMB.matcher(url).find()
            }
        }
    }
}
