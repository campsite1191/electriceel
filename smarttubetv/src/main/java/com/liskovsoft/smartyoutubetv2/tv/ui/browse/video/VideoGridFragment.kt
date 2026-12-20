package com.liskovsoft.smartyoutubetv2.tv.ui.browse.video

import android.os.Bundle
import android.widget.Toast
import androidx.annotation.Nullable
import androidx.leanback.widget.OnItemViewSelectedListener
import androidx.leanback.widget.Presenter
import androidx.leanback.widget.Row
import androidx.leanback.widget.RowPresenter
import androidx.leanback.widget.VerticalGridPresenter
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter
import com.liskovsoft.smartyoutubetv2.common.app.presenters.interfaces.VideoGroupPresenter
import com.liskovsoft.smartyoutubetv2.common.misc.ShownVideoFilter
import com.liskovsoft.smartyoutubetv2.common.misc.TickleManager
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData
import com.liskovsoft.smartyoutubetv2.common.utils.LoadingManager
import com.liskovsoft.smartyoutubetv2.common.utils.Utils
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.adapter.VideoGroupObjectAdapter
import com.liskovsoft.smartyoutubetv2.tv.presenter.CustomVerticalGridPresenter
import com.liskovsoft.smartyoutubetv2.tv.presenter.ShortsCardPresenter
import com.liskovsoft.smartyoutubetv2.tv.presenter.VideoCardPresenter
import com.liskovsoft.smartyoutubetv2.tv.presenter.base.OnItemLongPressedListener
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.interfaces.VideoSection
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity
import com.liskovsoft.smartyoutubetv2.tv.ui.common.UriBackgroundManager
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.fragments.GridFragment
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil
import java.util.ArrayList

open class VideoGridFragment : GridFragment(), VideoSection {
    private companion object {
        private val TAG = VideoGridFragment::class.java.simpleName
        private const val RESTORE_MAX_SIZE = 10_000
    }

    private var gridAdapter: VideoGroupObjectAdapter? = null
    private val pendingUpdates = ArrayList<VideoGroup>()
    private lateinit var backgroundManager: UriBackgroundManager
    private lateinit var mainPresenter: VideoGroupPresenter
    private lateinit var cardPresenter: VideoCardPresenter
    private lateinit var verticalGridPresenter: VerticalGridPresenter

    // The cards are of shorts (see setShortsCards)
    private var isShortsCards = false
    private var selectedItemIndex = -1
    private var selectedItem: Video? = null
    private var videoGridScale = 0f
    private val restoreTask = Runnable { restorePosition() }

    override fun onCreate(@Nullable savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (getActivity() == null) {
            throw IllegalStateException("VideoGridFragment doesn't attached to the activity")
        }

        mainPresenter = getMainPresenter()
        isShortsCards = isShorts()
        cardPresenter = createCardPresenter()
        backgroundManager = (getActivity() as LeanbackActivity).getBackgroundManager()
        videoGridScale = MainUIData.instance(getActivity()).getVideoGridScale()

        setupAdapter()
        setupEventListeners()
        applyPendingUpdates()

        if (getMainFragmentAdapter().getFragmentHost() != null) {
            getMainFragmentAdapter().getFragmentHost().notifyDataReady(getMainFragmentAdapter())
        }
    }

    protected open fun getMainPresenter(): VideoGroupPresenter {
        return BrowsePresenter.instance(getContext())
    }

    private fun setupEventListeners() {
        setOnItemViewClickedListener(ItemViewClickedListener())
        setOnItemViewSelectedListener(ItemViewSelectedListener())
        cardPresenter.setOnItemViewLongPressedListener(ItemViewLongPressedListener())
    }

    private fun applyPendingUpdates() {
        // prevent modification within update method
        val copyArray: List<VideoGroup> = pendingUpdates.toList()

        pendingUpdates.clear()

        for (group in copyArray) {
            update(group)
        }
    }

    private fun setupAdapter() {
        val presenter: VerticalGridPresenter = CustomVerticalGridPresenter()
        presenter.setNumberOfColumns(getColumnsNum())
        presenter.enableChildRoundedCorners(getMainUIData().isUiTweakEnabled(MainUIData.UI_TWEAK_ROUNDED_CORNERS))
        setGridPresenter(presenter)
        verticalGridPresenter = presenter

        if (gridAdapter == null) {
            gridAdapter = VideoGroupObjectAdapter(cardPresenter)
            setAdapter(gridAdapter)
        }
    }

    private fun createCardPresenter(): VideoCardPresenter {
        val presenter: VideoCardPresenter = if (isShortsCards) ShortsCardPresenter() else VideoCardPresenter()
        presenter.enableImageHold()

        return presenter
    }

    private fun getColumnsNum(): Int {
        return GridFragmentHelper.getMaxColsNum(
            requireContext(),
            if (isShortsCards) R.dimen.shorts_card_width else R.dimen.card_width,
            videoGridScale
        )
    }

    /**
     * The cards of shorts as the Shorts section has them, or of videos, from now on (e.g. the Videos/Shorts toggle of a playlist, see
     * ChannelUploadsFragment): the grid is emptied, its columns of their width
     */
    protected open fun setShortsCards(isShorts: Boolean) {
        if (gridAdapter == null || isShorts == isShortsCards) {
            return
        }

        isShortsCards = isShorts
        cardPresenter = createCardPresenter()
        cardPresenter.setOnItemViewLongPressedListener(ItemViewLongPressedListener())
        val columns = getColumnsNum()
        verticalGridPresenter.setNumberOfColumns(columns)

        val browseGrid = getBrowseGrid()
        if (browseGrid != null) {
            browseGrid.setNumColumns(columns)
        }

        pendingUpdates.clear()
        gridAdapter = VideoGroupObjectAdapter(cardPresenter)
        setAdapter(gridAdapter)
    }

    override fun getPosition(): Int {
        return getSelectedPosition()
    }

    override fun setPosition(index: Int) {
        if (index < 0) {
            return
        }

        selectedItemIndex = index
        selectedItem = null

        val gridAdapter = gridAdapter
        if (gridAdapter != null && index < gridAdapter.size()) {
            setSelectedPosition(index)
            selectedItemIndex = -1
        }
    }

    override fun selectItem(item: Video?) {
        if (item == null) {
            return
        }

        selectedItem = item
        selectedItemIndex = -1

        val gridAdapter = gridAdapter
        if (gridAdapter != null) {
            val index = gridAdapter.indexOfAlt(item)

            if (index != -1) {
                setSelectedPosition(index)
                selectedItem = null
            }
        }
    }

    override fun update(group: VideoGroup) {
        val action = group.getAction()

        // Attempt to fix: IllegalStateException: Cannot call this method while RecyclerView is computing a layout or scrolling
        if ((action == VideoGroup.ACTION_SYNC || action == VideoGroup.ACTION_REPLACE) && getBrowseGrid() != null && getBrowseGrid().isComputingLayout) {
            return
        }

        // Smooth remove animation
        if (action == VideoGroup.ACTION_REMOVE || action == VideoGroup.ACTION_REMOVE_AUTHOR) {
            updateInt(group)
            return
        }

        freeze(true)

        updateInt(group)

        freeze(false)
    }

    private fun updateInt(group: VideoGroup) {
        val gridAdapter = gridAdapter
        if (gridAdapter == null) {
            pendingUpdates.add(group)
            return
        }

        val action = group.getAction()

        if (action == VideoGroup.ACTION_REPLACE) {
            clear()
        } else if (action == VideoGroup.ACTION_REMOVE) {
            gridAdapter.remove(group)
            // Marked "Don't recommend channel", its channel blocked: the channel's other videos too, from the other screens as well, and
            // they show again when the filters change
            ShownVideoFilter.apply(getContext())
            return
        } else if (action == VideoGroup.ACTION_REMOVE_AUTHOR) {
            gridAdapter.removeAuthor(group)
            return
        } else if (action == VideoGroup.ACTION_SYNC) {
            gridAdapter.sync(group)
            return
        }

        // Its videos all hidden: added still, to show them when the filters change
        if (group.isEmpty() && !group.hasHiddenCards()) {
            return
        }

        gridAdapter.add(group)

        // A page of hidden cards only has no card to look for the position by: the next page is asked for when the grid is short
        if (!group.isEmpty()) {
            restorePosition()
        }
    }

    private fun restorePosition() {
        setPosition(selectedItemIndex)
        selectItem(selectedItem)

        val gridAdapter = gridAdapter
        if ((selectedItemIndex == -1 && selectedItem == null) || gridAdapter == null || gridAdapter.size() > RESTORE_MAX_SIZE) {
            LoadingManager.showLoading(getContext(), false)
            return
        }

        // Item not found? Lookup item in next group.
        if (mainPresenter.hasPendingActions()) {
            TickleManager.instance().runTask(restoreTask, 500L)
        } else {
            mainPresenter.onScrollEnd(gridAdapter.get(gridAdapter.size() - 1) as Video)
        }

        // Run after all rx handlers
        Utils.post { LoadingManager.showLoading(getContext(), true) }
    }

    /**
     * Disable scrolling on partially updated grid. This shouldn't fix card position bug on Android 4.4.
     */
    private fun freeze(freeze: Boolean) {
        val browseGrid = getBrowseGrid()
        if (browseGrid != null) {
            browseGrid.setScrollEnabled(!freeze)
            browseGrid.setAnimateChildLayout(!freeze)
        }
    }

    override fun clear() {
        if (gridAdapter != null) {
            // Fix: Invalid item position -1(-1). Item count:84 androidx.leanback.widget.VerticalGridView
            freeze(true)

            gridAdapter!!.clear()
        }
    }

    override fun isEmpty(): Boolean {
        val gridAdapter = gridAdapter
        if (gridAdapter == null) {
            return pendingUpdates.isEmpty()
        }

        return gridAdapter.isEmpty()
    }

    protected open fun isShorts(): Boolean {
        return false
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
            val gridAdapter = gridAdapter ?: return
            val size = gridAdapter.size()
            val index = gridAdapter.indexOf(item)

            if (index > (size - (if (isShortsCards) ViewUtil.GRID_SCROLL_CONTINUE_NUM * 2 else ViewUtil.GRID_SCROLL_CONTINUE_NUM))) {
                mainPresenter.onScrollEnd(gridAdapter.get(size - 1) as Video)
            }
        }
    }
}
