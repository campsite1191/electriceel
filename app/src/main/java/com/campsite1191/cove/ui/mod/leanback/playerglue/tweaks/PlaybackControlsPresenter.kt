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
package com.campsite1191.cove.ui.mod.leanback.playerglue.tweaks

import android.content.Context
import android.graphics.drawable.ClipDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.MarginLayoutParams
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.annotation.ColorInt
import androidx.leanback.widget.Action
import androidx.leanback.widget.ObjectAdapter
import androidx.leanback.widget.PlaybackControlsRow
import androidx.leanback.widget.Presenter
import com.campsite1191.cove.ui.mod.leanback.playerglue.MathUtil
import com.campsite1191.cove.R as AppR

/**
 * A presenter for a control bar that supports "more actions",
 * and toggling the set of controls between primary and secondary
 * sets of [Actions].
 */
class PlaybackControlsPresenter(layoutResourceId: Int) : ControlBarPresenter(layoutResourceId) {
    /**
     * The data type expected by this presenter.
     */
    open class BoundData : ControlBarPresenter.BoundData() {
        /**
         * The adapter containing secondary actions.
         */
        @JvmField
        var secondaryActionsAdapter: ObjectAdapter? = null
    }

    inner class ViewHolder(rootView: View) : ControlBarPresenter.ViewHolder(rootView) {
        @JvmField
        var mMoreActionsAdapter: ObjectAdapter? = null

        @JvmField
        val mMoreActionsObserver: ObjectAdapter.DataObserver

        @JvmField
        val mMoreActionsDock: FrameLayout = rootView.findViewById(androidx.leanback.R.id.more_actions_dock)

        @JvmField
        var mMoreActionsViewHolder: Presenter.ViewHolder? = null

        @JvmField
        var mMoreActionsShowing = false

        @JvmField
        val mCurrentTime: TextView = rootView.findViewById(AppR.id.current_time)

        @JvmField
        val mTotalTime: TextView = rootView.findViewById(AppR.id.total_time)

        @JvmField
        val mProgressBar: ProgressBar = rootView.findViewById(AppR.id.playback_progress)

        @JvmField
        var mCurrentTimeInMs = -1L // Hold current time in milliseconds

        @JvmField
        var mTotalTimeInMs = -1L // Hold total time in milliseconds

        @JvmField
        var mSecondaryProgressInMs = -1L // Hold secondary progress in milliseconds

        @JvmField
        val mTotalTimeStringBuilder = StringBuilder()

        @JvmField
        val mCurrentTimeStringBuilder = StringBuilder()

        @JvmField
        var mCurrentTimeMarginStart = 0

        @JvmField
        var mTotalTimeMarginEnd = 0

        init {
            mMoreActionsObserver = object : ObjectAdapter.DataObserver() {
                override fun onChanged() {
                    if (mMoreActionsShowing) {
                        showControls(mPresenter)
                    }
                }

                override fun onItemRangeChanged(positionStart: Int, itemCount: Int) {
                    if (mMoreActionsShowing) {
                        for (i in 0 until itemCount) {
                            bindControlToAction(positionStart + i, mPresenter)
                        }
                    }
                }
            }
            mCurrentTimeMarginStart = (mCurrentTime.layoutParams as MarginLayoutParams).marginStart
            mTotalTimeMarginEnd = (mTotalTime.layoutParams as MarginLayoutParams).marginEnd
        }

        fun showMoreActions(show: Boolean) {
            if (show) {
                if (mMoreActionsViewHolder == null) {
                    val action = PlaybackControlsRow.MoreActions(mMoreActionsDock.context)
                    val viewHolder = mPresenter!!.onCreateViewHolder(mMoreActionsDock)
                    mMoreActionsViewHolder = viewHolder
                    mPresenter!!.onBindViewHolder(viewHolder, action)
                    mPresenter!!.setOnClickListener(viewHolder, View.OnClickListener { toggleMoreActions() })
                }
                val viewHolder = mMoreActionsViewHolder!!
                if (viewHolder.view.parent == null) {
                    mMoreActionsDock.addView(viewHolder.view)
                }
            } else {
                val viewHolder = mMoreActionsViewHolder
                if (viewHolder != null && viewHolder.view.parent != null) {
                    mMoreActionsDock.removeView(viewHolder.view)
                }
            }
        }

        fun toggleMoreActions() {
            mMoreActionsShowing = !mMoreActionsShowing
            showControls(mPresenter)
        }

        override fun getDisplayedAdapter(): ObjectAdapter? {
            return if (mMoreActionsShowing) mMoreActionsAdapter else mAdapter
        }

        override fun getChildMarginFromCenter(context: Context, numControls: Int): Int {
            var margin = getControlIconWidth(context)
            if (numControls < 4) {
                margin += getChildMarginBiggest(context)
            } else if (numControls < 6) {
                margin += getChildMarginBigger(context)
            } else {
                margin += getChildMarginDefault(context)
            }
            return margin
        }

        fun setTotalTime(totalTimeMs: Long) {
            if (totalTimeMs <= 0) {
                mTotalTime.visibility = View.GONE
                mProgressBar.visibility = View.GONE
            } else {
                mTotalTime.visibility = View.VISIBLE
                mProgressBar.visibility = View.VISIBLE
                mTotalTimeInMs = totalTimeMs
                formatTime(totalTimeMs / 1000, mTotalTimeStringBuilder)
                mTotalTime.text = mTotalTimeStringBuilder.toString()
                mProgressBar.max = Int.MAX_VALUE //current progress will be a fraction of this
            }
        }

        fun getTotalTime(): Long {
            return mTotalTimeInMs
        }

        fun setCurrentTime(currentTimeMs: Long) {
            val seconds = currentTimeMs / 1000
            if (currentTimeMs != mCurrentTimeInMs) {
                mCurrentTimeInMs = currentTimeMs
                formatTime(seconds, mCurrentTimeStringBuilder)
                mCurrentTime.text = mCurrentTimeStringBuilder.toString()
            }
            // Use ratio to represent current progres
            val ratio = mCurrentTimeInMs.toDouble() / mTotalTimeInMs // Range: [0, 1]
            val progressRatio = ratio * Int.MAX_VALUE // Could safely cast to int
            mProgressBar.progress = progressRatio.toInt()
        }

        fun getCurrentTime(): Long {
            return mTotalTimeInMs
        }

        fun setSecondaryProgress(progressMs: Long) {
            mSecondaryProgressInMs = progressMs
            // Solve the progress bar by using ratio
            val ratio = progressMs.toDouble() / mTotalTimeInMs // Range: [0, 1]
            val progressRatio = ratio * Int.MAX_VALUE // Could safely cast to int
            mProgressBar.secondaryProgress = progressRatio.toInt()
        }

        fun getSecondaryProgress(): Long {
            return mSecondaryProgressInMs
        }
    }

    private var moreActionsEnabled = true

    /**
     * Enables the display of secondary actions.
     * A "more actions" button will be displayed.  When "more actions" is selected,
     * the primary actions are replaced with the secondary actions.
     */
    fun enableSecondaryActions(enable: Boolean) {
        moreActionsEnabled = enable
    }

    /**
     * Returns true if secondary actions are enabled.
     */
    fun areMoreActionsEnabled(): Boolean {
        return moreActionsEnabled
    }

    fun setProgressColor(vh: ViewHolder, @ColorInt color: Int) {
        val drawable = ClipDrawable(ColorDrawable(color), Gravity.LEFT, ClipDrawable.HORIZONTAL)
        (vh.mProgressBar.progressDrawable as LayerDrawable)
            .setDrawableByLayerId(android.R.id.progress, drawable)
    }

    fun setTotalTime(vh: ViewHolder, ms: Int) {
        setTotalTimeLong(vh, ms.toLong())
    }

    fun setTotalTimeLong(vh: ViewHolder, ms: Long) {
        vh.setTotalTime(ms)
    }

    fun getTotalTime(vh: ViewHolder): Int {
        return MathUtil.safeLongToInt(getTotalTimeLong(vh))
    }

    fun getTotalTimeLong(vh: ViewHolder): Long {
        return vh.getTotalTime()
    }

    fun setCurrentTime(vh: ViewHolder, ms: Int) {
        setCurrentTimeLong(vh, ms.toLong())
    }

    fun setCurrentTimeLong(vh: ViewHolder, ms: Long) {
        vh.setCurrentTime(ms)
    }

    fun getCurrentTime(vh: ViewHolder): Int {
        return MathUtil.safeLongToInt(getCurrentTimeLong(vh))
    }

    fun getCurrentTimeLong(vh: ViewHolder): Long {
        return vh.getCurrentTime()
    }

    fun setSecondaryProgress(vh: ViewHolder, progressMs: Int) {
        setSecondaryProgressLong(vh, progressMs.toLong())
    }

    fun setSecondaryProgressLong(vh: ViewHolder, progressMs: Long) {
        vh.setSecondaryProgress(progressMs)
    }

    fun getSecondaryProgress(vh: ViewHolder): Int {
        return MathUtil.safeLongToInt(getSecondaryProgressLong(vh))
    }

    fun getSecondaryProgressLong(vh: ViewHolder): Long {
        return vh.getSecondaryProgress()
    }

    fun showPrimaryActions(vh: ViewHolder) {
        if (vh.mMoreActionsShowing) {
            vh.toggleMoreActions()
        }
    }

    fun resetFocus(vh: ViewHolder) {
        vh.mControlBar.requestFocus()
    }

    fun enableTimeMargins(vh: ViewHolder, enable: Boolean) {
        var lp = vh.mCurrentTime.layoutParams as MarginLayoutParams
        lp.marginStart = if (enable) vh.mCurrentTimeMarginStart else 0
        vh.mCurrentTime.layoutParams = lp

        lp = vh.mTotalTime.layoutParams as MarginLayoutParams
        lp.marginEnd = if (enable) vh.mTotalTimeMarginEnd else 0
        vh.mTotalTime.layoutParams = lp
    }

    override fun onCreateViewHolder(parent: ViewGroup): Presenter.ViewHolder {
        val v = LayoutInflater.from(parent.context)
            .inflate(getLayoutResourceId(), parent, false)
        return ViewHolder(v)
    }

    override fun onBindViewHolder(holder: Presenter.ViewHolder, item: Any?) {
        val vh = holder as ViewHolder
        val data = item as BoundData

        // If binding to a new adapter, display primary actions.
        if (vh.mMoreActionsAdapter !== data.secondaryActionsAdapter) {
            vh.mMoreActionsAdapter = data.secondaryActionsAdapter
            vh.mMoreActionsAdapter!!.registerObserver(vh.mMoreActionsObserver)
            vh.mMoreActionsShowing = false
        }

        super.onBindViewHolder(holder, item)
        vh.showMoreActions(moreActionsEnabled)
    }

    override fun onUnbindViewHolder(holder: Presenter.ViewHolder) {
        super.onUnbindViewHolder(holder)
        val vh = holder as ViewHolder
        if (vh.mMoreActionsAdapter != null) {
            vh.mMoreActionsAdapter!!.unregisterObserver(vh.mMoreActionsObserver)
            vh.mMoreActionsAdapter = null
        }
    }

    fun getChildMarginBigger(context: Context): Int {
        if (childMarginBigger == 0) {
            childMarginBigger = context.resources.getDimensionPixelSize(
                androidx.leanback.R.dimen.lb_playback_controls_child_margin_bigger
            )
        }
        return childMarginBigger
    }

    fun getChildMarginBiggest(context: Context): Int {
        if (childMarginBiggest == 0) {
            childMarginBiggest = context.resources.getDimensionPixelSize(
                androidx.leanback.R.dimen.lb_playback_controls_child_margin_biggest
            )
        }
        return childMarginBiggest
    }

    companion object {
        private var childMarginBigger = 0
        private var childMarginBiggest = 0

        @JvmStatic
        fun formatTime(seconds: Long, sb: StringBuilder) {
            var seconds = seconds
            var minutes = seconds / 60
            val hours = minutes / 60
            seconds -= minutes * 60
            minutes -= hours * 60

            sb.setLength(0)
            if (hours > 0) {
                sb.append(hours).append(':')
                if (minutes < 10) {
                    sb.append('0')
                }
            }
            sb.append(minutes).append(':')
            if (seconds < 10) {
                sb.append('0')
            }
            sb.append(seconds)
        }
    }
}
