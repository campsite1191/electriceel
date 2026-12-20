package com.liskovsoft.smartyoutubetv2.tv.ui.browse.video

import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.annotation.Nullable
import androidx.leanback.app.RowsSupportFragment
import androidx.leanback.widget.ArrayObjectAdapter
import androidx.leanback.widget.ClassPresenterSelector
import androidx.leanback.widget.HeaderItem
import androidx.leanback.widget.ListRow
import androidx.leanback.widget.ListRowPresenter
import androidx.leanback.widget.OnItemViewSelectedListener
import androidx.leanback.widget.Presenter
import androidx.leanback.widget.Row
import androidx.leanback.widget.RowPresenter
import androidx.leanback.widget.RowPresenter.ViewHolder
import androidx.recyclerview.widget.RecyclerView
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup
import com.liskovsoft.smartyoutubetv2.common.app.presenters.interfaces.VideoGroupPresenter
import com.liskovsoft.smartyoutubetv2.common.misc.ShownVideoFilter
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData
import com.liskovsoft.smartyoutubetv2.tv.adapter.VideoGroupObjectAdapter
import com.liskovsoft.smartyoutubetv2.tv.presenter.CardHold
import com.liskovsoft.smartyoutubetv2.tv.presenter.ChannelHeaderPresenter
import com.liskovsoft.smartyoutubetv2.tv.presenter.ChannelHeaderPresenter.ChannelHeaderCallback
import com.liskovsoft.smartyoutubetv2.tv.presenter.CustomListRowPresenter
import com.liskovsoft.smartyoutubetv2.tv.presenter.ShortsCardPresenter
import com.liskovsoft.smartyoutubetv2.tv.presenter.VideoCardPresenter
import com.liskovsoft.smartyoutubetv2.tv.presenter.base.OnItemLongPressedListener
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.interfaces.VideoSection
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity
import com.liskovsoft.smartyoutubetv2.tv.ui.common.UriBackgroundManager
import com.liskovsoft.smartyoutubetv2.tv.util.RowContinuation
import java.lang.ref.WeakReference
import java.util.ArrayList
import java.util.HashMap

abstract class MultipleRowsFragment : RowsSupportFragment(), VideoSection {
    private companion object {
        private val TAG = MultipleRowsFragment::class.java.simpleName
    }

    private lateinit var backgroundManager: UriBackgroundManager
    private var rowsAdapter: ArrayObjectAdapter? = null
    private var rowPresenter: CustomListRowPresenter? = null
    private var videoGroupAdapters: HashMap<Int, VideoGroupObjectAdapter>? = null

    // The row of each adapter of mVideoGroupAdapters, the hidden ones too
    private val listRows = HashMap<Int, ListRow>()

    // The rows that show no video now, to show again when the filters change (see ShownVideoFilter)
    private var hiddenRows: HiddenRows<Any>? = null
    private val pendingUpdates = ArrayList<VideoGroup>()
    private lateinit var mainPresenter: VideoGroupPresenter
    private lateinit var cardPresenter: VideoCardPresenter
    private lateinit var shortsPresenter: ShortsCardPresenter

    // Shared by the rows and their cards, so all bound together shows together
    private val imageHold = CardHold()
    private var selectedRowIndex = -1
    private var channelHeaderCallback: ChannelHeaderCallback? = null
    private val rowContinuation = RowContinuation()

    override fun onCreate(@Nullable savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mainPresenter = getMainPresenter()
        cardPresenter = VideoCardPresenter()
        shortsPresenter = ShortsCardPresenter()
        cardPresenter.enableImageHold(imageHold)
        shortsPresenter.enableImageHold(imageHold)
        backgroundManager = (getActivity() as LeanbackActivity).getBackgroundManager()

        setupAdapter()
        setupEventListeners()
        applyPendingUpdates()
    }

    protected fun addHeader(callback: ChannelHeaderCallback) {
        channelHeaderCallback = callback
    }

    protected abstract fun getMainPresenter(): VideoGroupPresenter

    private fun applyPendingUpdates() {
        // prevent modification within update method
        val copyArray: List<VideoGroup> = pendingUpdates.toList()

        pendingUpdates.clear()

        for (group in copyArray) {
            update(group)
        }
    }

    private fun setupAdapter() {
        if (videoGroupAdapters == null) {
            videoGroupAdapters = HashMap()
        }

        if (rowsAdapter == null) {
            val rowPresenter = CustomListRowPresenter()
            rowPresenter.enableImageHold(imageHold)
            rowPresenter.enableChildRoundedCorners(getMainUIData().isUiTweakEnabled(MainUIData.UI_TWEAK_ROUNDED_CORNERS))
            this.rowPresenter = rowPresenter

            val presenterSelector = ClassPresenterSelector()
            presenterSelector.addClassPresenter(ListRow::class.java, rowPresenter)
            presenterSelector.addClassPresenter(ChannelHeaderCallback::class.java, ChannelHeaderPresenter())

            rowsAdapter = ArrayObjectAdapter(presenterSelector)
            setAdapter(rowsAdapter)
        }

        if (hiddenRows == null) {
            hiddenRows = HiddenRows(object : HiddenRows.Rows<Any> {
                override fun size(): Int {
                    return rowsAdapter!!.size()
                }

                override fun get(index: Int): Any {
                    return rowsAdapter!!.get(index)
                }

                override fun add(index: Int, row: Any) {
                    rowsAdapter!!.add(index, row)
                }

                override fun remove(index: Int) {
                    rowsAdapter!!.removeItems(index, 1)
                }
            })
        }
    }

    private fun setupEventListeners() {
        setOnItemViewClickedListener(ItemViewClickedListener())
        setOnItemViewSelectedListener(ItemViewSelectedListener())
        cardPresenter.setOnItemViewLongPressedListener(ItemViewLongPressedListener())
        shortsPresenter.setOnItemViewLongPressedListener(ItemViewLongPressedListener())
    }

    override fun clear() {
        val rowsAdapter = rowsAdapter
        if (rowsAdapter != null) {
            rowsAdapter.clear()
            val channelHeaderCallback = channelHeaderCallback
            if (channelHeaderCallback != null) {
                rowsAdapter.add(channelHeaderCallback)
            }
        }

        videoGroupAdapters?.clear()
        listRows.clear()
        hiddenRows?.clear()

        // Reset the position (bug appeared after fragment been reused)
        setPosition(if (channelHeaderCallback != null) 1 else 0)
    }

    private fun removeByIndex(idx: Int) {
        val rowsAdapter = rowsAdapter
        if (rowsAdapter != null && rowsAdapter.size() > idx) {
            val row = rowsAdapter.get(idx) as ListRow
            rowsAdapter.remove(row)
            val group = row.getAdapter() as VideoGroupObjectAdapter
            videoGroupAdapters!!.values.remove(group)
            listRows.values.remove(row)
            hiddenRows!!.remove(row)
        }
    }

    /**
     * For good, a hidden row too
     */
    private fun removeById(id: Int) {
        val rowsAdapter = rowsAdapter
        val videoGroupAdapters = videoGroupAdapters
        if (rowsAdapter != null) {
            val needed = videoGroupAdapters!!.get(id)
            for (i in 0 until rowsAdapter.size()) {
                val row = rowsAdapter.get(i)

                if (row is ListRow) {
                    val adapter = row.getAdapter() as VideoGroupObjectAdapter
                    if (adapter === needed) {
                        rowsAdapter.remove(row)
                        videoGroupAdapters.remove(id)
                    }
                }
            }

            val hiddenRow = listRows[id]

            if (hiddenRow != null && hiddenRows!!.isHidden(hiddenRow)) {
                videoGroupAdapters.remove(id)
            }
        }

        val row = listRows.remove(id)

        if (row != null && hiddenRows != null) {
            hiddenRows!!.remove(row)
        }
    }

    /**
     * Hides the row when it shows no video (see VideoGroupObjectAdapter.showsNoVideo), or shows it again in its place
     */
    private fun updateRowVisibility(row: ListRow?) {
        if (row == null || hiddenRows == null) {
            return
        }

        val showsNoVideo = (row.getAdapter() as VideoGroupObjectAdapter).showsNoVideo()

        if (showsNoVideo && !hiddenRows!!.isHidden(row)) {
            hiddenRows!!.hide(row)
        } else if (!showsNoVideo && hiddenRows!!.isHidden(row)) {
            hiddenRows!!.show(row)
        }
    }

    private fun findRow(adapter: VideoGroupObjectAdapter): ListRow? {
        for (row in listRows.values) {
            if (row.getAdapter() === adapter) {
                return row
            }
        }

        return null
    }

    private fun findPositionById(id: Int): Int {
        val rowsAdapter = rowsAdapter
        if (rowsAdapter != null) {
            val needed = videoGroupAdapters!!.get(id)
            for (i in 0 until rowsAdapter.size()) {
                val row = rowsAdapter.get(i)

                if (row is ListRow) {
                    val adapter = row.getAdapter() as VideoGroupObjectAdapter
                    if (adapter === needed) {
                        return i
                    }
                }
            }
        }

        return -1
    }

    private fun isComputingLayout(group: VideoGroup): Boolean {
        val action = group.getAction()

        // Attempt to fix: IllegalStateException: Cannot call this method while RecyclerView is computing a layout or scrolling
        val gridView = getVerticalGridView()
        if ((action == VideoGroup.ACTION_SYNC || action == VideoGroup.ACTION_REPLACE) && gridView != null) {
            if (gridView.isComputingLayout) {
                return true
            }
            val position = findPositionById(group.getId())
            if (position != -1) {
                val viewHolder = gridView.findViewHolderForAdapterPosition(position)
                if (viewHolder != null) {
                    val nestedRecyclerView = Helpers.getField(viewHolder, "mNestedRecyclerView")
                    if (nestedRecyclerView is WeakReference<*>) {
                        val recyclerView = nestedRecyclerView.get()
                        return recyclerView is RecyclerView && recyclerView.isComputingLayout
                    }
                }
            }
        }

        return false
    }

    override fun isEmpty(): Boolean {
        val rowsAdapter = rowsAdapter
        if (rowsAdapter == null) {
            return pendingUpdates.isEmpty()
        }

        return rowsAdapter.size() == 0
    }

    override fun update(group: VideoGroup) {
        if (isComputingLayout(group)) {
            return
        }

        if (videoGroupAdapters == null) {
            pendingUpdates.add(group)
            return
        }

        // Correct position depending on the search bar presence
        if (group.getPosition() != -1 && channelHeaderCallback != null) {
            group.setPosition(group.getPosition() + 1)
        }

        val action = group.getAction()

        if (action == VideoGroup.ACTION_REPLACE) {
            if (group.getPosition() == -1) {
                clear()
            } else {
                removeById(group.getId())
            }
        } else if (action == VideoGroup.ACTION_REMOVE) {
            val adapter = videoGroupAdapters!!.get(group.getId())
            if (adapter != null) {
                adapter.remove(group)

                // Its last card (e.g. in the Unhide section): no empty row is left
                if (adapter.isEmpty()) {
                    removeById(group.getId())
                }
            }
            // Marked "Not interested" or "Don't recommend channel", hidden, its channel blocked: it goes with the filters, from the
            // other rows and screens too, and shows again when they change
            ShownVideoFilter.apply(getContext())
            return
        } else if (action == VideoGroup.ACTION_SYNC) {
            val adapter = videoGroupAdapters!!.get(group.getId())
            if (adapter != null) {
                freeze(true)
                adapter.sync(group)
                freeze(false)
            }
            return
        }

        // A row whose videos are all hidden is kept, to show when the filters change
        if (group.isEmpty() && !group.hasHiddenCards()) {
            return
        }

        val existingAdapter = GridFragmentHelper.findRelatedAdapter(videoGroupAdapters, group) { frozen -> freeze(frozen) }

        if (existingAdapter == null) {
            val rowHeader = HeaderItem(group.getTitle())
            val videoGroupId = group.getId() // Create unique int from category.

            val videoGroupAdapter = VideoGroupObjectAdapter(group, if (group.isShorts()) shortsPresenter else cardPresenter)

            videoGroupAdapters!![videoGroupId] = videoGroupAdapter

            val row = ListRow(rowHeader, videoGroupAdapter)
            listRows[videoGroupId] = row
            // Its cards changed with the filters: no row without a video is left, and one that has some again shows. Not another row
            // with its id.
            videoGroupAdapter.setOnFiltered {
                if (videoGroupAdapters != null && videoGroupAdapters!!.get(videoGroupId) === videoGroupAdapter) {
                    updateRowVisibility(listRows[videoGroupId])
                }
            }

            val index = if (group.getPosition() == -1 || group.getPosition() > rowsAdapter!!.size()) rowsAdapter!!.size() else group.getPosition()

            if (group.showsNoVideo()) {
                // Its videos are all hidden (see BrowsePresenter): kept to show when the filters change
                hiddenRows!!.addHidden(row, index)
            } else {
                rowsAdapter!!.add(index, row)
                hiddenRows!!.onShown(row)
            }
        } else {
            Log.d(TAG, String.format("Continue row %s %s", group.getTitle(), System.currentTimeMillis()))

            freeze(true)

            existingAdapter.add(group) // continue

            freeze(false)

            // A hidden row that the page gave videos to show
            updateRowVisibility(findRow(existingAdapter))
        }

        restorePosition()
    }

    private fun restorePosition() {
        setPosition(selectedRowIndex)

        // Maybe we don't need to load next group since all rows already fetched?
    }

    override fun getPosition(): Int {
        return getSelectedPosition()
    }

    override fun setPosition(index: Int) {
        if (index < 0) {
            return
        }

        val rowsAdapter = rowsAdapter
        if (rowsAdapter != null && index < rowsAdapter.size()) {
            setSelectedPosition(index, false)
            selectedRowIndex = -1
        } else {
            selectedRowIndex = index
        }
    }

    override fun selectItem(item: Video?) {
        // NOP
    }

    /**
     * Disable scrolling on partially updated rows. This prevent cards from misbehaving.
     */
    private fun freeze(freeze: Boolean) {
        // Disable scrolling on partially updated rows. This prevent controls from misbehaving.
        val rowPresenter = rowPresenter
        if (rowPresenter != null) {
            val vh = getRowViewHolder(getSelectedPosition())
            if (vh is ListRowPresenter.ViewHolder) {
                rowPresenter.freeze(vh, freeze)
            }
        }
    }

    private fun getMainUIData(): MainUIData {
        return MainUIData.instance(getContext())
    }

    private inner class ItemViewLongPressedListener : OnItemLongPressedListener {
        override fun onItemLongPressed(itemViewHolder: Presenter.ViewHolder?, item: Any?) {
            if (item is Video) {
                mainPresenter.onVideoItemLongClicked(item)
            } else {
                Toast.makeText(getActivity(), item.toString(), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private inner class ItemViewClickedListener : androidx.leanback.widget.OnItemViewClickedListener {
        override fun onItemClicked(
            itemViewHolder: Presenter.ViewHolder?,
            item: Any?,
            rowViewHolder: RowPresenter.ViewHolder?,
            row: Row?
        ) {
            if (item is Video) {
                mainPresenter.onVideoItemClicked(item)
            } else {
                Toast.makeText(getActivity(), item.toString(), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private inner class ItemViewSelectedListener : OnItemViewSelectedListener {
        override fun onItemSelected(
            itemViewHolder: Presenter.ViewHolder?,
            item: Any?,
            rowViewHolder: RowPresenter.ViewHolder?,
            row: Row?
        ) {
            if (item is Video) {
                backgroundManager.setBackgroundFrom(item)

                mainPresenter.onVideoItemSelected(item)

                checkScrollEnd(item)
            }
        }

        private fun checkScrollEnd(item: Video) {
            val videoGroupAdapters = videoGroupAdapters ?: return
            for (adapter in videoGroupAdapters.values) {
                val index = adapter.indexOf(item)

                if (index != -1) {
                    val last = adapter.get(adapter.size() - 1) as Video
                    val continuation = rowContinuation.onItemSelected(adapter, index)
                    if (continuation == RowContinuation.END) {
                        mainPresenter.onScrollEnd(last)
                    } else if (continuation == RowContinuation.NEAR_END) {
                        mainPresenter.onScrollNearEnd(last)
                    }
                    break
                }
            }
        }
    }
}
