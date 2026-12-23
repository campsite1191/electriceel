/*
 * Copyright (C) 2014 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License. You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the License
 * is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express
 * or implied. See the License for the specific language governing permissions and limitations under
 * the License.
 */
package com.campsite1191.cove.playback.ui.playerglue.tweaks

import android.content.Context
import android.util.SparseArray
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.leanback.widget.Action
import androidx.leanback.widget.ObjectAdapter
import androidx.leanback.widget.Presenter
import com.campsite1191.cove.R as AppR
import com.campsite1191.cove.playback.ui.playerglue.tooltips.ControlButtonPresenterSelector

/**
 * A presenter that assumes a LinearLayout container for a series
 * of control buttons backed by objects of type [Action].
 *
 * Different layouts may be passed to the presenter constructor.
 * The layout must contain a view with id control_bar.
 */
open class ControlBarPresenter(private var layoutResourceId: Int) : Presenter() {
    private var maxControls = MAX_CONTROLS
    var mOnControlClickedListener: OnControlClickedListener? = null
    var mOnControlLongClickedListener: OnControlLongClickedListener? = null
    var mOnControlSelectedListener: OnControlSelectedListener? = null
    var mDefaultFocusToMiddle = true
    var mFocusRecovery = true
    var mIsSharedFocusEnabled = true

    /**
     * The data type expected by this presenter.
     */
    open class BoundData {
        /**
         * Adapter containing objects of type [Action].
         */
        @JvmField
        var adapter: ObjectAdapter? = null

        /**
         * The presenter to be used for the adapter objects.
         */
        @JvmField
        var presenter: Presenter? = null
    }

    /**
     * Listener for control selected events.
     */
    fun interface OnControlSelectedListener {
        fun onControlSelected(controlViewHolder: Presenter.ViewHolder?, item: Any?, data: BoundData?)
    }

    /**
     * Listener for control clicked events.
     */
    fun interface OnControlClickedListener {
        fun onControlClicked(controlViewHolder: Presenter.ViewHolder?, item: Any?, data: BoundData?)
    }

    /**
     * MOD: Listener for control long clicked events.
     */
    fun interface OnControlLongClickedListener {
        fun onControlLongClicked(controlViewHolder: Presenter.ViewHolder?, item: Any?, data: BoundData?): Boolean
    }

    open inner class ViewHolder(rootView: View) : Presenter.ViewHolder(rootView) {
        @JvmField
        var mAdapter: ObjectAdapter? = null

        @JvmField
        var mData: BoundData? = null

        @JvmField
        var mPresenter: Presenter? = null

        @JvmField
        val mControlBar: ControlBar = rootView.findViewById(AppR.id.control_bar)
            ?: throw IllegalStateException("Couldn't find control_bar")

        // The app's control bar layout has no controls_container (it overrides Leanback's): the bar itself holds them
        @JvmField
        val mControlsContainer: View =
            rootView.findViewById<View?>(androidx.leanback.R.id.controls_container) ?: mControlBar

        @JvmField
        val mViewHolders: SparseArray<Presenter.ViewHolder> = SparseArray()

        @JvmField
        val mDataObserver: ObjectAdapter.DataObserver

        /**
         * Constructor for the ViewHolder.
         */
        init {
            mControlBar.setDefaultFocusToMiddle(mDefaultFocusToMiddle)
            mControlBar.setFocusRecovery(mFocusRecovery)
            mControlBar.setSharedFocusEnabled(mIsSharedFocusEnabled)
            mControlBar.setOnChildFocusedListener(ControlBar.OnChildFocusedListener { child, _ ->
                val listener = mOnControlSelectedListener ?: return@OnChildFocusedListener
                for (position in 0 until mViewHolders.size()) {
                    val vh = mViewHolders.get(position)
                    if (vh != null && vh.view === child) {
                        listener.onControlSelected(vh, getDisplayedAdapter()!!.get(position), mData)
                        break
                    }
                }
            })
            mDataObserver = object : ObjectAdapter.DataObserver() {
                override fun onChanged() {
                    if (mAdapter === getDisplayedAdapter()) {
                        showControls(mPresenter)
                    }
                }

                override fun onItemRangeChanged(positionStart: Int, itemCount: Int) {
                    if (mAdapter === getDisplayedAdapter()) {
                        for (i in 0 until itemCount) {
                            bindControlToAction(positionStart + i, mPresenter)
                        }
                    }
                }
            }
        }

        open fun getChildMarginFromCenter(context: Context, numControls: Int): Int {
            // Includes margin between icons plus two times half the icon width.
            // return getChildMarginDefault(context) + getControlIconWidth(context);

            // TODO: modified
            // Decrease margin between player's buttons
            return getChildMarginDefault(context) + getControlIconWidth(context) / 3
        }

        open fun showControls(presenter: Presenter?) {
            val adapter = getDisplayedAdapter()
            val adapterSize = adapter?.size() ?: 0
            // Shrink the number of attached views
            val focusedView = mControlBar.focusedChild
            if (focusedView != null && adapterSize > 0 && mControlBar.indexOfChild(focusedView) >= adapterSize) {
                mControlBar.getChildAt(adapter!!.size() - 1).requestFocus()
            }
            for (i in mControlBar.childCount - 1 downTo adapterSize) {
                mControlBar.removeViewAt(i)
            }
            var position = 0
            while (position < adapterSize && position < maxControls) {
                bindControlToAction(position, adapter, presenter)
                position++
            }
            mControlBar.setChildMarginFromCenter(getChildMarginFromCenter(mControlBar.context, adapterSize))
        }

        open fun bindControlToAction(position: Int, presenter: Presenter?) {
            bindControlToAction(position, getDisplayedAdapter(), presenter)
        }

        private fun bindControlToAction(position: Int, adapter: ObjectAdapter?, presenter: Presenter?) {
            var vh = mViewHolders.get(position)
            val item = adapter!!.get(position)
            if (vh == null) {
                vh = presenter!!.onCreateViewHolder(mControlBar)
                mViewHolders.put(position, vh)

                val itemViewHolder = vh
                presenter.setOnClickListener(vh, View.OnClickListener {
                    val item = getDisplayedAdapter()!!.get(position)
                    mOnControlClickedListener?.onControlClicked(itemViewHolder, item, mData)
                })
                // MOD: player controls: enable long clicks
                (presenter as ControlButtonPresenterSelector.ControlButtonPresenter)
                    .setOnLongClickListener(vh, View.OnLongClickListener {
                        val item = getDisplayedAdapter()!!.get(position)
                        mOnControlLongClickedListener?.onControlLongClicked(itemViewHolder, item, mData) ?: false
                    })
            }
            if (vh.view.parent == null) {
                mControlBar.addView(vh.view)
            }
            presenter!!.onBindViewHolder(vh, item)
        }

        /**
         * Returns the adapter currently bound to the displayed controls.
         * May be overridden in a subclass.
         */
        open fun getDisplayedAdapter(): ObjectAdapter? {
            return mAdapter
        }
    }

    /**
     * Max number of controls shown by the bar (default [MAX_CONTROLS]).
     */
    fun setMaxControls(maxControls: Int) {
        this.maxControls = maxControls
    }

    fun setLayoutResourceId(layoutResourceId: Int) {
        this.layoutResourceId = layoutResourceId
    }

    /**
     * Returns the layout resource id.
     */
    fun getLayoutResourceId(): Int {
        return layoutResourceId
    }

    /**
     * Sets the listener for control clicked events.
     */
    fun setOnControlClickedListener(listener: OnControlClickedListener?) {
        mOnControlClickedListener = listener
    }

    /**
     * MOD: Sets the listener for control long clicked events.
     */
    fun setOnControlLongClickedListener(listener: OnControlLongClickedListener?) {
        mOnControlLongClickedListener = listener
    }

    /**
     * Returns the listener for control clicked events.
     */
    fun getOnItemViewClickedListener(): OnControlClickedListener? {
        return mOnControlClickedListener
    }

    /**
     * Sets the listener for control selection.
     */
    fun setOnControlSelectedListener(listener: OnControlSelectedListener?) {
        mOnControlSelectedListener = listener
    }

    /**
     * Returns the listener for control selection.
     */
    fun getOnItemControlListener(): OnControlSelectedListener? {
        return mOnControlSelectedListener
    }

    fun setBackgroundColor(vh: ViewHolder, color: Int) {
        vh.mControlsContainer.setBackgroundColor(color)
    }

    override fun onCreateViewHolder(parent: ViewGroup): Presenter.ViewHolder {
        val v = LayoutInflater.from(parent.context)
            .inflate(getLayoutResourceId(), parent, false)
        return ViewHolder(v)
    }

    override fun onBindViewHolder(holder: Presenter.ViewHolder, item: Any?) {
        val vh = holder as ViewHolder
        val data = item as BoundData
        if (vh.mAdapter !== data.adapter) {
            vh.mAdapter = data.adapter
            if (vh.mAdapter != null) {
                vh.mAdapter!!.registerObserver(vh.mDataObserver)
            }
        }
        vh.mPresenter = data.presenter
        vh.mData = data
        vh.showControls(vh.mPresenter)
    }

    override fun onUnbindViewHolder(holder: Presenter.ViewHolder) {
        val vh = holder as ViewHolder
        if (vh.mAdapter != null) {
            vh.mAdapter!!.unregisterObserver(vh.mDataObserver)
            vh.mAdapter = null
        }
        vh.mData = null
    }

    fun getChildMarginDefault(context: Context): Int {
        if (childMarginDefault == 0) {
            childMarginDefault = context.resources.getDimensionPixelSize(
                androidx.leanback.R.dimen.lb_playback_controls_child_margin_default
            )
        }
        return childMarginDefault
    }

    fun getControlIconWidth(context: Context): Int {
        if (controlIconWidth == 0) {
            controlIconWidth = context.resources.getDimensionPixelSize(
                androidx.leanback.R.dimen.lb_control_icon_width
            )
        }
        return controlIconWidth
    }

    /**
     * @param defaultFocusToMiddle True for middle item, false for 0.
     */
    fun setDefaultFocusToMiddle(defaultFocusToMiddle: Boolean) {
        mDefaultFocusToMiddle = defaultFocusToMiddle
    }

    /**
     * MOD: enable/disable focus restoration
     */
    fun setFocusRecovery(focusRecovery: Boolean) {
        mFocusRecovery = focusRecovery
    }

    /**
     * MOD: global navigation
     */
    fun setSharedFocusEnabled(enabled: Boolean) {
        mIsSharedFocusEnabled = enabled
    }

    companion object {
        // MOD: increase player's controls number. Origin: 7. Leanback version 1.0.0
        const val MAX_CONTROLS = 12
        private var childMarginDefault = 0
        private var controlIconWidth = 0
    }
}
