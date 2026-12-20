package com.campsite1191.cove.ui.mod.fragments

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.fragment.app.Fragment
import androidx.leanback.app.BrowseSupportFragment
import androidx.leanback.transition.TransitionHelper
import androidx.leanback.widget.HorizontalGridView
import androidx.leanback.widget.ObjectAdapter
import androidx.leanback.widget.OnChildLaidOutListener
import androidx.leanback.widget.OnItemViewClickedListener
import androidx.leanback.widget.OnItemViewSelectedListener
import androidx.leanback.widget.Presenter
import androidx.leanback.widget.Row
import androidx.leanback.widget.RowPresenter
import androidx.leanback.widget.VerticalGridPresenter
import androidx.leanback.widget.VerticalGridView
import androidx.recyclerview.widget.RecyclerView
import com.campsite1191.cove.R

/**
 * Managing multiple grids at a time.<br></br>
 * Based on code from the [GridFragment]<br></br>
 * TODO: somehow fix same id (R.id.browse_grid) for both grids in [VerticalGridPresenter]
 */
open class MultiGridFragment : Fragment(), BrowseSupportFragment.MainFragmentAdapterProvider {
    private var adapter1: ObjectAdapter? = null
    private var adapter2: ObjectAdapter? = null
    private var presenter1: VerticalGridPresenter? = null
    private var presenter2: VerticalGridPresenter? = null
    private var gridViewHolder1: VerticalGridPresenter.ViewHolder? = null
    private var gridViewHolder2: VerticalGridPresenter.ViewHolder? = null
    private var onItemViewSelectedListener1: OnItemViewSelectedListener? = null
    private var onItemViewSelectedListener2: OnItemViewSelectedListener? = null
    private var onItemViewClickedListener1: OnItemViewClickedListener? = null
    private var onItemViewClickedListener2: OnItemViewClickedListener? = null
    private var sceneAfterEntranceTransition: Any? = null
    private var selectedPosition1 = -1
    private var selectedPosition2 = -1

    private val mainAdapter: BrowseSupportFragment.MainFragmentAdapter<Fragment> =
        object : BrowseSupportFragment.MainFragmentAdapter<Fragment>(this@MultiGridFragment) {
            override fun setEntranceTransitionState(state: Boolean) {
                this@MultiGridFragment.setEntranceTransitionState(state)
            }
        }

    /**
     * Sets the grid1 presenter.
     */
    fun setGridPresenter1(gridPresenter1: VerticalGridPresenter?) {
        val newPresenter = requireNotNull(gridPresenter1) { "Grid presenter may not be null" }
        presenter1 = newPresenter
        newPresenter.setOnItemViewSelectedListener(viewSelectedListener1)
        onItemViewClickedListener1?.let { newPresenter.setOnItemViewClickedListener(it) }
    }

    /**
     * Sets the grid1 presenter.
     */
    fun setGridPresenter2(gridPresenter2: VerticalGridPresenter?) {
        val newPresenter = requireNotNull(gridPresenter2) { "Grid presenter may not be null" }
        presenter2 = newPresenter
        newPresenter.setOnItemViewSelectedListener(viewSelectedListener2)
        onItemViewClickedListener2?.let { newPresenter.setOnItemViewClickedListener(it) }
    }

    /**
     * Returns the grid1 presenter.
     */
    fun getGridPresenter1(): VerticalGridPresenter? = presenter1

    /**
     * Returns the grid2 presenter.
     */
    fun getGridPresenter2(): VerticalGridPresenter? = presenter2

    fun getBrowseGrid1(): VerticalGridView =
        gridViewHolder1?.gridView ?: nullUntilViewCreated()

    fun getBrowseGrid2(): VerticalGridView =
        gridViewHolder2?.gridView ?: nullUntilViewCreated()

    /**
     * Sets the object adapter for the fragment.
     */
    fun setAdapter1(adapter: ObjectAdapter?) {
        adapter1 = adapter
        updateAdapter1()
    }

    /**
     * Returns the object adapter.
     */
    fun getAdapter1(): ObjectAdapter? = adapter1

    /**
     * Sets the object adapter for the fragment.
     */
    fun setAdapter2(adapter: ObjectAdapter?) {
        adapter2 = adapter
        updateAdapter2()
    }

    /**
     * Returns the object adapter.
     */
    fun getAdapter2(): ObjectAdapter? = adapter2

    private val viewSelectedListener1 =
        OnItemViewSelectedListener { itemViewHolder, item, rowViewHolder, row ->
            if (gridViewHolder1 == null || itemViewHolder == null) {
                return@OnItemViewSelectedListener
            }
            val position = gridViewHolder1!!.gridView.selectedPosition
            if (DEBUG) Log.v(TAG, "grid selected position $position")
            grid1OnItemSelected(position, itemViewHolder.view.findFocus() != null)
            onItemViewSelectedListener1?.onItemSelected(itemViewHolder, item, rowViewHolder, row)
        }

    private val viewSelectedListener2 =
        OnItemViewSelectedListener { itemViewHolder, item, rowViewHolder, row ->
            if (gridViewHolder2 == null || itemViewHolder == null) {
                return@OnItemViewSelectedListener
            }
            val position = gridViewHolder2!!.gridView.selectedPosition
            if (DEBUG) Log.v(TAG, "grid selected position $position")
            grid2OnItemSelected(position, itemViewHolder.view.isFocused)
            onItemViewSelectedListener2?.onItemSelected(itemViewHolder, item, rowViewHolder, row)
        }

    private val childLaidOutListener1 = OnChildLaidOutListener { _, _, position, _ ->
        if (position == 0) {
            // First child has been added.
            // Check title on first grid only!
            showOrHideTitle1()
        }
    }

    private val childLaidOutListener2 = OnChildLaidOutListener { _, _, position, _ ->
        if (position == 0) {
            // First child has been added.
            // Don't check title on second grid.
            // showOrHideTitle2();
        }
    }

    /**
     * Sets an item selection listener for the grid1.
     */
    fun setOnItemViewSelectedListener1(listener: OnItemViewSelectedListener?) {
        onItemViewSelectedListener1 = listener
    }

    /**
     * Sets an item selection listener for the grid2.
     */
    fun setOnItemViewSelectedListener2(listener: OnItemViewSelectedListener?) {
        onItemViewSelectedListener2 = listener
    }

    private fun grid1OnItemSelected(position: Int, isFocused: Boolean) {
        if (position != selectedPosition1) {
            selectedPosition1 = position

            // Grid might not have been focused (e.g. just created)
            if (isFocused) {
                showOrHideTitle1()
            }
        }
    }

    private fun grid2OnItemSelected(position: Int, isFocused: Boolean) {
        if (position != selectedPosition2) {
            selectedPosition2 = position

            // Grid might not have been focused (e.g. just created)
            if (isFocused) {
                showOrHideTitle2()
            }
        }
    }

    private fun showOrHideTitle1() {
        val holder = gridViewHolder1 ?: return
        if (holder.gridView.findViewHolderForAdapterPosition(selectedPosition1) == null ||
            mainAdapter.fragmentHost == null
        ) {
            return
        }

        // TODO: set value depending on card size. Current settings for small cards.
        mainAdapter.fragmentHost?.showTitleView(selectedPosition1 < 4)

        //if (!gridViewHolder1!!.gridView.hasPreviousViewInSameRow(selectedPosition1)) {
        //    mainAdapter.fragmentHost!!.showTitleView(true);
        //} else {
        //    mainAdapter.fragmentHost!!.showTitleView(false);
        //}
    }

    private fun showOrHideTitle2() {
        val holder = gridViewHolder2 ?: return
        if (holder.gridView.findViewHolderForAdapterPosition(selectedPosition2) == null ||
            mainAdapter.fragmentHost == null
        ) {
            return
        }
        mainAdapter.fragmentHost?.showTitleView(
            !holder.gridView.hasPreviousViewInSameRow(selectedPosition2)
        )
    }

    /**
     * Sets an item clicked listener.
     */
    fun setOnItemViewClickedListener1(listener: OnItemViewClickedListener?) {
        onItemViewClickedListener1 = listener
        presenter1?.setOnItemViewClickedListener(listener)
    }

    /**
     * Sets an item clicked listener.
     */
    fun setOnItemViewClickedListener2(listener: OnItemViewClickedListener?) {
        onItemViewClickedListener2 = listener
        presenter2?.setOnItemViewClickedListener(listener)
    }

    /**
     * Returns the item clicked listener.
     */
    fun getOnItemViewClickedListener1(): OnItemViewClickedListener? = onItemViewClickedListener1

    /**
     * Returns the item clicked listener.
     */
    fun getOnItemViewClickedListener2(): OnItemViewClickedListener? = onItemViewClickedListener2

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_multi_grid, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val gridDock = view.findViewById<HorizontalGridView>(R.id.browse_grid_dock)
        gridDock.adapter = MultiGridAdapter()
        gridDock.setOnChildSelectedListener { _, _, position, _ ->
            Log.d(TAG, "onChildSelected")
            // Handle focus when switching between grids
            // (OnItemSelectedListener doesn't help in this case)
            when (position) {
                0 -> showOrHideTitle1()
                1 -> showOrHideTitle2()
            }
        }

        val holder1 = presenter1!!.onCreateViewHolder(gridDock)
        gridViewHolder1 = holder1
        holder1.gridView.setOnChildLaidOutListener(childLaidOutListener1)
        //gridDock.addView(holder1.view);

        val holder2 = presenter2!!.onCreateViewHolder(gridDock)
        gridViewHolder2 = holder2
        holder2.gridView.setOnChildLaidOutListener(childLaidOutListener2)
        //gridDock.addView(holder2.view);

        sceneAfterEntranceTransition = TransitionHelper.createScene(gridDock) {
            setEntranceTransitionState(true)
        }

        mainAdapter.fragmentHost?.notifyViewCreated(mainAdapter)

        updateAdapter1()
        updateAdapter2()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        gridViewHolder1 = null
        gridViewHolder2 = null
    }

    override fun getMainFragmentAdapter(): BrowseSupportFragment.MainFragmentAdapter<Fragment> {
        return mainAdapter
    }

    /**
     * Sets the grid1 selected item position.
     */
    fun setSelectedPosition1(position: Int) {
        selectedPosition1 = position
        val holder = gridViewHolder1
        if (holder != null && holder.gridView.adapter != null) {
            holder.gridView.setSelectedPosition(position)
        }
    }

    /**
     * Sets the grid2 selected item position.
     */
    fun setSelectedPosition2(position: Int) {
        selectedPosition2 = position
        val holder = gridViewHolder2
        if (holder != null && holder.gridView.adapter != null) {
            holder.gridView.setSelectedPosition(position)
        }
    }

    fun getSelectedPosition1(): Int = selectedPosition1

    fun getSelectedPosition2(): Int = selectedPosition2

    private fun updateAdapter1() {
        val holder = gridViewHolder1 ?: return
        presenter1!!.onBindViewHolder(holder, adapter1)
        if (selectedPosition1 != -1) {
            holder.gridView.setSelectedPosition(selectedPosition1)
        }
    }

    private fun updateAdapter2() {
        val holder = gridViewHolder2 ?: return
        // The first presenter, as the Java code had it
        presenter1!!.onBindViewHolder(holder, adapter2)
        if (selectedPosition2 != -1) {
            holder.gridView.setSelectedPosition(selectedPosition2)
        }
    }

    private fun setEntranceTransitionState(afterTransition: Boolean) {
        presenter1!!.setEntranceTransitionState(gridViewHolder1, afterTransition)
        presenter1!!.setEntranceTransitionState(gridViewHolder2, afterTransition)
    }

    private inner class MultiGridAdapter : RecyclerView.Adapter<ViewHolder>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            return ViewHolder(FrameLayout(parent.context))
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val frame = holder.itemView as FrameLayout
            when (position) {
                0 -> frame.addView(gridViewHolder1!!.view)
                1 -> frame.addView(gridViewHolder2!!.view)
            }
        }

        override fun getItemCount(): Int = 2
    }

    private class ViewHolder(view: View) : RecyclerView.ViewHolder(view)

    /**
     * The grid is null until the view is created, and the Kotlin subclasses still test it for
     * null as they did from Java: return null under the non-null type they need, as Java did,
     * instead of throwing where they would have skipped it.
     */
    @Suppress("UNCHECKED_CAST")
    private fun <T> nullUntilViewCreated(): T = null as T

    private companion object {
        private const val TAG = "VerticalGridFragment"
        private val DEBUG = false
    }
}
