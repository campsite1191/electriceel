package com.campsite1191.cove.ui.mod.fragments

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.leanback.app.BrowseSupportFragment
import androidx.leanback.transition.TransitionHelper
import androidx.leanback.widget.ObjectAdapter
import androidx.leanback.widget.OnChildLaidOutListener
import androidx.leanback.widget.OnItemViewClickedListener
import androidx.leanback.widget.OnItemViewSelectedListener
import androidx.leanback.widget.Presenter
import androidx.leanback.widget.Row
import androidx.leanback.widget.RowPresenter
import androidx.leanback.widget.VerticalGridPresenter
import androidx.leanback.widget.VerticalGridView
import com.campsite1191.cove.R

/**
 * NOTE: All code was new. It's copied from:<br></br>
 * https://github.com/googlearchive/leanback-showcase/blob/master/app/src/main/java/android/support/v17/leanback/supportleanbackshowcase/app/page/PageAndListRowFragment.java<br></br>
 * Description: A fragment for rendering items in a vertical grids.
 */
open class GridFragment : Fragment(), BrowseSupportFragment.MainFragmentAdapterProvider {
    private var adapter: ObjectAdapter? = null
    private var presenter: VerticalGridPresenter? = null
    private var gridViewHolder: VerticalGridPresenter.ViewHolder? = null
    private var messageView: TextView? = null
    private var onItemViewSelectedListener: OnItemViewSelectedListener? = null
    private var onItemViewClickedListener: OnItemViewClickedListener? = null
    private var sceneAfterEntranceTransition: Any? = null
    private var selectedPositionValue = -1

    val selectedPosition: Int
        get() = selectedPositionValue

    private val mainAdapter: BrowseSupportFragment.MainFragmentAdapter<Fragment> =
        object : BrowseSupportFragment.MainFragmentAdapter<Fragment>(this@GridFragment) {
            override fun setEntranceTransitionState(state: Boolean) {
                this@GridFragment.setEntranceTransitionState(state)
            }
        }

    private val viewSelectedListener =
        OnItemViewSelectedListener { itemViewHolder, item, rowViewHolder, row ->
            val holder = gridViewHolder ?: return@OnItemViewSelectedListener
            val position = holder.gridView.selectedPosition
            if (DEBUG) Log.v(TAG, "grid selected position $position")
            gridOnItemSelected(position)
            onItemViewSelectedListener?.onItemSelected(itemViewHolder, item, rowViewHolder, row)
        }

    private val childLaidOutListener = OnChildLaidOutListener { _, _, position, _ ->
        if (position == 0) {
            showOrHideTitle()
        }
    }

    /**
     * Explains the section above the first row. Call before the fragment is added.
     */
    fun setMessage(message: String?) {
        val args = arguments ?: Bundle()
        args.putString(ARG_MESSAGE, message)
        arguments = args
    }

    /**
     * Sets the grid presenter.
     */
    fun setGridPresenter(gridPresenter: VerticalGridPresenter?) {
        val newPresenter = requireNotNull(gridPresenter) { "Grid presenter may not be null" }
        presenter = newPresenter
        newPresenter.setOnItemViewSelectedListener(viewSelectedListener)
        onItemViewClickedListener?.let { newPresenter.setOnItemViewClickedListener(it) }
    }

    /**
     * Returns the grid presenter: the Kotlin subclasses read it as a property (see [getGridPresenter]).
     */
    @get:JvmName("gridPresenterValue")
    val gridPresenter: VerticalGridPresenter
        get() = checkNotNull(presenter) { "Grid presenter is not set" }

    /**
     * Returns the grid presenter.
     */
    fun getGridPresenter(): VerticalGridPresenter = gridPresenter

    /**
     * Returns R.id.browse_grid
     */
    open fun getBrowseGrid(): VerticalGridView =
        gridViewHolder?.gridView ?: nullUntilViewCreated()

    /**
     * Sets the object adapter for the fragment.
     */
    fun setAdapter(adapter: ObjectAdapter?) {
        this.adapter = adapter
        updateAdapter()
    }

    /**
     * Returns the object adapter.
     */
    fun getAdapter(): ObjectAdapter? = adapter

    /**
     * Sets an item selection listener.
     */
    fun setOnItemViewSelectedListener(listener: OnItemViewSelectedListener?) {
        onItemViewSelectedListener = listener

        // Don't do that. We have hook here for show/hide title view.
        //if (presenter != null) {
        //    presenter.setOnItemViewSelectedListener(onItemViewSelectedListener);
        //}
    }

    private fun gridOnItemSelected(position: Int) {
        if (position != selectedPositionValue) {
            selectedPositionValue = position
            showOrHideTitle()
        }
    }

    protected open fun showOrHideTitle() {
        val holder = gridViewHolder ?: return
        if (holder.gridView.findViewHolderForAdapterPosition(selectedPositionValue) == null ||
            mainAdapter.fragmentHost == null
        ) {
            return
        }
        val show = !holder.gridView.hasPreviousViewInSameRow(selectedPositionValue)
        mainAdapter.fragmentHost?.showTitleView(show)
        showMessage(show)
    }

    /**
     * Goes with the title: the rows below the first one scroll through its space
     */
    private fun showMessage(show: Boolean) {
        val view = messageView
        if (view != null && view.visibility != View.GONE) {
            view.visibility = if (show) View.VISIBLE else View.INVISIBLE
        }
    }

    /**
     * Sets an item clicked listener.
     */
    fun setOnItemViewClickedListener(listener: OnItemViewClickedListener?) {
        onItemViewClickedListener = listener
        presenter?.setOnItemViewClickedListener(listener)
    }

    /**
     * Returns the item clicked listener.
     */
    fun getOnItemViewClickedListener(): OnItemViewClickedListener? = onItemViewClickedListener

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_grid, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val gridDock = view.findViewById<ViewGroup>(R.id.browse_grid_dock)
        val holder = gridPresenter.onCreateViewHolder(gridDock)
        gridViewHolder = holder
        gridDock.addView(holder.view)
        holder.gridView.setOnChildLaidOutListener(childLaidOutListener)

        val message = arguments?.getString(ARG_MESSAGE)
        messageView = view.findViewById(R.id.grid_message)

        if (message != null) {
            messageView?.text = message
            messageView?.visibility = View.VISIBLE
        }

        sceneAfterEntranceTransition = TransitionHelper.createScene(gridDock) {
            setEntranceTransitionState(true)
        }

        mainAdapter.fragmentHost?.notifyViewCreated(mainAdapter)

        updateAdapter()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        gridViewHolder = null
        messageView = null
    }

    override fun getMainFragmentAdapter(): BrowseSupportFragment.MainFragmentAdapter<Fragment> {
        return mainAdapter
    }

    /**
     * Sets the selected item position.
     */
    fun setSelectedPosition(position: Int) {
        selectedPositionValue = position
        val holder = gridViewHolder
        if (holder != null && holder.gridView.adapter != null) {
            holder.gridView.setSelectedPosition(position)
        }
    }

    private fun updateAdapter() {
        val holder = gridViewHolder ?: return
        gridPresenter.onBindViewHolder(holder, adapter)
        if (selectedPositionValue != -1) {
            holder.gridView.setSelectedPosition(selectedPositionValue)
        }
    }

    private fun setEntranceTransitionState(afterTransition: Boolean) {
        gridPresenter.setEntranceTransitionState(gridViewHolder, afterTransition)
    }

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
        private const val ARG_MESSAGE = "message"
    }
}
