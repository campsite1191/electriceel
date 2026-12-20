package com.liskovsoft.smartyoutubetv2.tv.ui.browse.video

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.annotation.Nullable
import androidx.leanback.widget.ClassPresenterSelector
import androidx.leanback.widget.OnItemViewClickedListener
import androidx.leanback.widget.OnItemViewSelectedListener
import androidx.leanback.widget.Presenter
import androidx.leanback.widget.Row
import androidx.leanback.widget.RowPresenter
import androidx.leanback.widget.VerticalGridPresenter
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter
import com.liskovsoft.smartyoutubetv2.common.app.presenters.interfaces.VideoGroupPresenter
import com.liskovsoft.smartyoutubetv2.common.misc.TickleManager
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.adapter.HeaderVideoGroupObjectAdapter
import com.liskovsoft.smartyoutubetv2.tv.adapter.VideoGroupObjectAdapter
import com.liskovsoft.smartyoutubetv2.tv.presenter.ChannelCardPresenter
import com.liskovsoft.smartyoutubetv2.tv.presenter.CustomVerticalGridPresenter
import com.liskovsoft.smartyoutubetv2.tv.presenter.SearchFieldPresenter
import com.liskovsoft.smartyoutubetv2.tv.presenter.SearchFieldPresenter.SearchFieldCallback
import com.liskovsoft.smartyoutubetv2.tv.presenter.VideoCardPresenter
import com.liskovsoft.smartyoutubetv2.tv.presenter.base.LongClickPresenter
import com.liskovsoft.smartyoutubetv2.tv.presenter.base.OnItemLongPressedListener
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.interfaces.VideoSection
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity
import com.liskovsoft.smartyoutubetv2.tv.ui.common.UriBackgroundManager
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.fragments.MultiGridFragment
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil
import java.util.ArrayList

open class MultiVideoGridFragment : MultiGridFragment(), VideoSection {
    private var gridAdapter1: HeaderVideoGroupObjectAdapter? = null
    private var gridAdapter2: VideoGroupObjectAdapter? = null
    private val pendingUpdates1 = ArrayList<VideoGroup>()
    private val pendingUpdates2 = ArrayList<VideoGroup>()
    private lateinit var backgroundManager: UriBackgroundManager
    private lateinit var mainPresenter: VideoGroupPresenter
    private lateinit var cardPresenter1: LongClickPresenter
    private lateinit var cardPresenter2: LongClickPresenter
    private var selectedItemIndex1 = -1
    private var selectedItemIndex2 = -1
    private var selectedItem1: Video? = null
    private var videoGridScale = 0f
    private val restore1Task = Runnable { restorePosition1() }

    override fun onCreate(@Nullable savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mainPresenter = getMainPresenter()
        cardPresenter1 = ChannelCardPresenter()
        val cardPresenter2 = VideoCardPresenter()
        cardPresenter2.enableImageHold()
        this.cardPresenter2 = cardPresenter2
        backgroundManager = (getActivity() as LeanbackActivity).getBackgroundManager()
        videoGridScale = MainUIData.instance(getActivity()).getVideoGridScale()

        setupAdapter()
        setupEventListeners()
        applyPendingUpdates()

        if (getMainFragmentAdapter().getFragmentHost() != null) {
            getMainFragmentAdapter().getFragmentHost().notifyDataReady(getMainFragmentAdapter())
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        removePadding()
    }

    override fun getPosition(): Int {
        return getSelectedPosition1()
    }

    override fun setPosition(index: Int) {
        if (index < 0) {
            return
        }

        selectedItemIndex1 = index

        val gridAdapter1 = gridAdapter1
        if (gridAdapter1 != null && index < gridAdapter1.size()) {
            setSelectedPosition1(index)
            selectedItemIndex1 = -1
        }
    }

    override fun selectItem(item: Video?) {
        if (item == null) {
            return
        }

        selectedItem1 = item

        val gridAdapter1 = gridAdapter1
        if (gridAdapter1 != null) {
            val index = gridAdapter1.indexOfAlt(item)

            if (index != -1) {
                setSelectedPosition1(index)
                selectedItem1 = null
            }
        }
    }

    override fun update(group: VideoGroup) {
        if (group.getPosition() == 0) {
            addSearchHeader()

            // Smooth remove animation
            if (group.getAction() == VideoGroup.ACTION_REMOVE) {
                updateGroup1(group)
                return
            }

            freeze1(true)
            updateGroup1(group)
            freeze1(false)
        } else if (group.getPosition() == 1) {
            val action = group.getAction()

            // Attempt to fix: IllegalStateException: Cannot call this method while RecyclerView is computing a layout or scrolling
            if ((action == VideoGroup.ACTION_SYNC || action == VideoGroup.ACTION_REPLACE) && getBrowseGrid2() != null && getBrowseGrid2().isComputingLayout) {
                return
            }

            // Smooth remove animation
            if (action == VideoGroup.ACTION_REMOVE) {
                updateGroup2(group)
                return
            }

            freeze2(true)
            updateGroup2(group)
            freeze2(false)
        }
    }

    /**
     * https://stackoverflow.com/questions/9685658/add-padding-on-view-programmatically
     */
    private fun removePadding() {
        var browseGrid = getBrowseGrid1()

        if (browseGrid != null) {
            // Don't remove padding at all. This could cause weird card zooming.
            browseGrid.setPadding(
                browseGrid.getPaddingLeft(), browseGrid.getPaddingTop(),
                browseGrid.getPaddingRight() / 3, browseGrid.getPaddingBottom()
            )
        }

        browseGrid = getBrowseGrid2()

        if (browseGrid != null) {
            // Don't remove padding at all. This could cause weird card zooming.
            browseGrid.setPadding(
                browseGrid.getPaddingLeft() / 3, browseGrid.getPaddingTop(),
                browseGrid.getPaddingRight(), browseGrid.getPaddingBottom()
            )
        }
    }

    protected open fun getMainPresenter(): VideoGroupPresenter {
        return BrowsePresenter.instance(getContext())
    }

    private fun setupEventListeners() {
        // We'll use attribute on Video item to differentiate between grids
        setOnItemViewClickedListener1(ItemViewClickedListener1())
        setOnItemViewSelectedListener1(ItemViewSelectedListener1())
        setOnItemViewClickedListener2(ItemViewClickedListener2())
        setOnItemViewSelectedListener2(ItemViewSelectedListener2())
        cardPresenter1.setOnItemViewLongPressedListener(ItemViewLongPressedListener())
        cardPresenter2.setOnItemViewLongPressedListener(ItemViewLongPressedListener())
    }

    private fun applyPendingUpdates() {
        applyPendingUpdates1()
        applyPendingUpdates2()
    }

    private fun applyPendingUpdates1() {
        // prevent modification within update method
        val copyArray: List<VideoGroup> = pendingUpdates1.toList()

        pendingUpdates1.clear()

        for (group in copyArray) {
            update(group)
        }
    }

    private fun applyPendingUpdates2() {
        // prevent modification within update method
        val copyArray: List<VideoGroup> = pendingUpdates2.toList()

        pendingUpdates2.clear()

        for (group in copyArray) {
            update(group)
        }
    }

    private fun setupAdapter() {
        // Left vertical list of channels
        val presenter1: VerticalGridPresenter = CustomVerticalGridPresenter(R.layout.lb_vertical_grid1, R.id.browse_grid1)
        presenter1.enableChildRoundedCorners(getMainUIData().isUiTweakEnabled(MainUIData.UI_TWEAK_ROUNDED_CORNERS))
        presenter1.setNumberOfColumns(1)

        // Right grid of channel's content
        val presenter2: VerticalGridPresenter = CustomVerticalGridPresenter(R.layout.lb_vertical_grid2, R.id.browse_grid2)
        presenter2.enableChildRoundedCorners(getMainUIData().isUiTweakEnabled(MainUIData.UI_TWEAK_ROUNDED_CORNERS))
        val maxColsNum = GridFragmentHelper.getMaxColsNum(requireContext(), R.dimen.card_width, videoGridScale)
        presenter2.setNumberOfColumns(Math.max(maxColsNum, 1) - 1)

        setGridPresenter1(presenter1)
        setGridPresenter2(presenter2)

        if (gridAdapter1 == null) {
            val presenterSelector = ClassPresenterSelector()
            presenterSelector.addClassPresenter(Video::class.java, cardPresenter1)
            presenterSelector.addClassPresenter(SearchFieldCallback::class.java, SearchFieldPresenter())

            gridAdapter1 = HeaderVideoGroupObjectAdapter(presenterSelector)
            setAdapter1(gridAdapter1)
        }

        if (gridAdapter2 == null) {
            gridAdapter2 = VideoGroupObjectAdapter(cardPresenter2)
            setAdapter2(gridAdapter2)
        }
    }

    private fun updateGroup1(group: VideoGroup) {
        val gridAdapter1 = gridAdapter1
        if (gridAdapter1 == null) {
            pendingUpdates1.add(group)
            return
        }

        val action = group.getAction()

        // Clear both because second grid is dependable on first one
        if (action == VideoGroup.ACTION_REPLACE) {
            clear1()
            clear2()
        } else if (action == VideoGroup.ACTION_REMOVE) {
            gridAdapter1.remove(group)
            return
        } else if (action == VideoGroup.ACTION_SYNC) {
            gridAdapter1.sync(group)
            return
        }

        if (group.isEmpty()) {
            return
        }

        gridAdapter1.add(group)

        restorePosition1()
    }

    private fun updateGroup2(group: VideoGroup) {
        val gridAdapter2 = gridAdapter2
        if (gridAdapter2 == null) {
            pendingUpdates2.add(group)
            return
        }

        val action = group.getAction()

        if (action == VideoGroup.ACTION_REPLACE) {
            clear2()
        } else if (action == VideoGroup.ACTION_REMOVE) {
            // Remove not supported
            return
        } else if (action == VideoGroup.ACTION_SYNC) {
            gridAdapter2.sync(group)
            return
        }

        // Its videos all hidden: added still, to show them when the filters change
        if (group.isEmpty() && !group.hasHiddenCards()) {
            return
        }

        gridAdapter2.add(group)

        // Position isn't restored on the second group
    }

    private fun restorePosition1() {
        setPosition(selectedItemIndex1)
        selectItem(selectedItem1)

        // Item not found? Lookup in next group.
        if (selectedItemIndex1 != -1) {
            if (mainPresenter.hasPendingActions()) {
                TickleManager.instance().runTask(restore1Task, 500L)
            } else {
                mainPresenter.onScrollEnd(gridAdapter1!!.get(gridAdapter1!!.size() - 1) as Video)
            }
        }
    }

    override fun clear() {
        clear1()
        clear2()
    }

    private fun clear1() {
        val gridAdapter1 = gridAdapter1
        if (gridAdapter1 != null) {
            gridAdapter1.setHeader(null)
            gridAdapter1.clear()
        }
    }

    private fun clear2() {
        gridAdapter2?.clear()
    }

    private fun addSearchHeader() {
        val gridAdapter1 = gridAdapter1
        if (gridAdapter1 == null || gridAdapter1.getHeader() != null || !getMainUIData().isChannelsFilterEnabled()) {
            return
        }

        setPosition(1)

        gridAdapter1.setHeader(object : SearchFieldCallback() {
            override fun onTextChanged(text: String?) {
                super.onTextChanged(text)
                gridAdapter1.filter(text)
            }
        })
    }

    /**
     * The field that filters the channels by name is shown (UI setting): the search button of the title filters them too (see
     * BrowseFragment.onSearchClicked)
     */
    fun isChannelsFilterShown(): Boolean {
        return gridAdapter1 != null && gridAdapter1!!.getHeader() is SearchFieldCallback
    }

    /**
     * The text of the field that filters the channels, null without one
     */
    @Nullable
    fun getChannelsFilter(): String? {
        return if (isChannelsFilterShown()) (gridAdapter1!!.getHeader() as SearchFieldCallback).getText() else null
    }

    /**
     * As typed in the field that filters the channels: the ones whose name has the text (empty: all of them), the field showing it
     */
    fun setChannelsFilter(@Nullable text: String?) {
        if (!isChannelsFilterShown()) {
            return
        }

        (gridAdapter1!!.getHeader() as SearchFieldCallback).onTextChanged(text ?: "")
        gridAdapter1!!.notifyHeaderChanged()
    }

    override fun isEmpty(): Boolean {
        return isEmpty1() && isEmpty2()
    }

    private fun isEmpty1(): Boolean {
        val gridAdapter1 = gridAdapter1
        if (gridAdapter1 == null) {
            return pendingUpdates1.isEmpty()
        }

        return gridAdapter1.isEmpty()
    }

    private fun isEmpty2(): Boolean {
        val gridAdapter2 = gridAdapter2
        if (gridAdapter2 == null) {
            return pendingUpdates2.isEmpty()
        }

        return gridAdapter2.isEmpty()
    }

    /**
     * Disable scrolling on partially updated grid. This prevent cards from misbehaving.
     */
    private fun freeze1(freeze: Boolean) {
        val browseGrid1 = getBrowseGrid1()
        if (browseGrid1 != null) {
            browseGrid1.setScrollEnabled(!freeze)
            browseGrid1.setAnimateChildLayout(!freeze)
        }
    }

    /**
     * Disable scrolling on partially updated grid. This prevent cards from misbehaving.
     */
    private fun freeze2(freeze: Boolean) {
        val browseGrid2 = getBrowseGrid2()
        if (browseGrid2 != null) {
            browseGrid2.setScrollEnabled(!freeze)
            browseGrid2.setAnimateChildLayout(!freeze)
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

    private inner class ItemViewClickedListener2 : androidx.leanback.widget.OnItemViewClickedListener {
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

    private inner class ItemViewClickedListener1 : OnItemViewClickedListener {
        override fun onItemClicked(
            itemViewHolder: Presenter.ViewHolder?,
            item: Any?,
            rowViewHolder: RowPresenter.ViewHolder?,
            row: Row?
        ) {
            if (item is Video) {
                mainPresenter.onVideoItemClicked(item)
            }
        }
    }

    private inner class ItemViewSelectedListener1 : OnItemViewSelectedListener {
        override fun onItemSelected(
            itemViewHolder: Presenter.ViewHolder?,
            item: Any?,
            rowViewHolder: RowPresenter.ViewHolder?,
            row: Row?
        ) {
            if (item is Video) {
                mainPresenter.onVideoItemSelected(item)

                // Not working: Exception: Cannot call this method while RecyclerView is computing a layout
                // Change unwatched state (remove red mark).
                // Possible this isn't what you want. Red mark improve navigation inside the channel list.
                //((Video) item).hasNewContent() = false;
                //mGridAdapter1.notifyItemRangeChanged(mGridAdapter1.indexOf((Video) item), 1);
            }
        }
    }

    private inner class ItemViewSelectedListener2 : OnItemViewSelectedListener {
        override fun onItemSelected(
            itemViewHolder: Presenter.ViewHolder?,
            item: Any?,
            rowViewHolder: RowPresenter.ViewHolder?,
            row: Row?
        ) {
            if (item is Video) {
                backgroundManager.setBackgroundFrom(item)

                checkScrollEnd(item)
            }
        }

        private fun checkScrollEnd(item: Video) {
            val adapter = gridAdapter2 ?: return

            val size = adapter.size()
            val index = adapter.indexOf(item)

            if (index > (size - ViewUtil.GRID_SCROLL_CONTINUE_NUM)) {
                mainPresenter.onScrollEnd(adapter.get(size - 1) as Video)
            }
        }
    }
}
