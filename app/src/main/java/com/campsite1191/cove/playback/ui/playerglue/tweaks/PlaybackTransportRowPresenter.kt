/*
 * Copyright (C) 2017 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.campsite1191.cove.playback.ui.playerglue.tweaks

import com.campsite1191.cove.di.PlayerTweaksDataEntryPoint

import com.campsite1191.cove.di.PlayerDataEntryPoint

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.SystemClock
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.ColorInt
import androidx.core.content.ContextCompat
import androidx.leanback.R
import androidx.leanback.widget.AbstractDetailsDescriptionPresenter
import androidx.leanback.widget.Action
import androidx.leanback.widget.ObjectAdapter
import androidx.leanback.widget.OnActionClickedListener
import androidx.leanback.widget.PlaybackControlsRow
import androidx.leanback.widget.PlaybackRowPresenter
import androidx.leanback.widget.PlaybackSeekDataProvider
import androidx.leanback.widget.PlaybackSeekUi
import androidx.leanback.widget.Presenter
import androidx.leanback.widget.RowPresenter
import com.campsite1191.cove.util.helpers.DateHelper
import com.campsite1191.cove.playback.models.ui.SeekBarSegment
import com.campsite1191.cove.playback.ui.actions.LeanbackPlaybackAction
import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.config.prefs.PlayerTweaksData
import com.campsite1191.cove.ui.mod.leanback.misc.SeekBar
import com.campsite1191.cove.playback.ui.playerglue.seekpreview.ThumbsBar
import com.campsite1191.cove.playback.ui.playerglue.tooltips.ControlButtonPresenterSelector
import com.campsite1191.cove.playback.ui.playerglue.tweaks.ControlBarPresenter.OnControlClickedListener
import com.campsite1191.cove.playback.ui.playerglue.tweaks.ControlBarPresenter.OnControlLongClickedListener
import com.campsite1191.cove.playback.ui.playerglue.tweaks.ControlBarPresenter.OnControlSelectedListener
import com.campsite1191.cove.ui.mod.leanback.widget.OnActionLongClickedListener
import java.lang.ref.WeakReference
import java.util.Arrays
import kotlin.math.abs
import kotlin.math.roundToInt
import com.campsite1191.cove.R as AppR
import com.campsite1191.cove.R as CommonR

/**
 * A PlaybackTransportRowPresenter renders a [PlaybackControlsRow] to display a
 * series of playback control buttons. Typically this row will be the first row in a fragment
 * such as the [androidx.leanback.app.PlaybackSupportFragment].
 *
 * The detailed description is rendered using a [Presenter] passed in
 * [setDescriptionPresenter]. This can be an instance of
 * [AbstractDetailsDescriptionPresenter]. The application can access the
 * detailed description ViewHolder from [ViewHolder.getDescriptionViewHolder].
 */
open class PlaybackTransportRowPresenter : PlaybackRowPresenter() {
    open class BoundData : PlaybackControlsPresenter.BoundData() {
        lateinit var mRowViewHolder: ViewHolder
    }

    interface TopEdgeFocusListener {
        fun onTopEdgeFocused()
    }

    /**
     * MOD: the seek bar and its preview alone (the rest of the controls leave while the arrows seek, see
     * ViewHolder#isSeekUiShown) came or went, or a seek with them ended. They hide after a timeout of their own (#177).
     */
    interface SeekUiListener {
        fun onSeekUiChanged()
    }

    /**
     * The live indicator clicked: a button to the live position on a live stream (#135)
     */
    interface LiveClickListener {
        fun onLiveClicked()
    }

    /**
     * A ViewHolder for the PlaybackControlsRow supporting seek UI.
     */
    inner open class ViewHolder(
        rootView: View,
        descriptionPresenter: Presenter?
    ) : PlaybackRowPresenter.ViewHolder(rootView), PlaybackSeekUi {
        val mDescriptionViewHolder: Presenter.ViewHolder?
        val mImageView: ImageView
        val mDescriptionDock: ViewGroup
        val mControlsDock: ViewGroup
        val mSecondaryControlsDock: ViewGroup

        /**
         * The total time label's own padding before the room of the live indicator's focus (see setLiveButton)
         */
        val mTotalTimePaddingLeft: Int

        /**
         * The "/" between the current and the total time (classic layout only)
         */
        val mSeparateTime: View?

        /**
         * The dots between the elapsed and the remaining time, and between the quality line and the duration
         * (modern row only)
         */
        val mQualitySeparator: TextView?
        val mTimeSeparator: TextView?

        /**
         * The modern row shows the quality info in the time row, before the ending time. The classic row keeps it hidden.
         */
        val mShowsQualityInfo: Boolean
        val mTopEdge: ViewGroup
        val mProgressBar: SeekBar
        val mThumbsBar: ThumbsBar
        val mThumbsBarTitle: TextView
        val mThumbsBarWrapper: ViewGroup
        val mRemainingTimeFormat: String
        val mEndingTimeFormat: String
        val mLiveText: String

        val mTotalTime: TextView?
        val mCurrentTime: TextView?
        val mEndingTime: TextView?
        val mQualityInfo: TextView?
        val mAdditionalInfo: ViewGroup?
        val mTimeInfo: ViewGroup?

        var mTotalTimeInMs = Long.MIN_VALUE
        var mCurrentTimeInMs = Long.MIN_VALUE
        var mRemainingTimeInMs = Long.MIN_VALUE
        var mLiveState = LIVE_NONE
        var mLiveDot: GradientDrawable? = null
        val mEndingTimeUpdater: Runnable = Runnable { onSetEndingTimeLabel(mRemainingTimeInMs) }
        var mIsPlayerPlaying = true
        var mSecondaryProgressInMs = 0L
        val mTempBuilder = StringBuilder()
        lateinit var mControlsVh: ControlBarPresenter.ViewHolder
        lateinit var mSecondaryControlsVh: ControlBarPresenter.ViewHolder
        val mControlsBoundData = BoundData()
        val mSecondaryBoundData = BoundData()
        var mSelectedViewHolder: Presenter.ViewHolder? = null
        var mSelectedItem: Any? = null
        var mPlayPauseAction: PlaybackControlsRow.PlayPauseAction? = null
        var mThumbHeroIndex = -1

        var mSeekClient: PlaybackSeekUi.Client? = null
        var mInSeek = false
        var mIsPlaying = true
        var mSeekDataProvider: PlaybackSeekDataProvider? = null
        var mPositions: LongArray? = null
        var mPositionsLength = 0
        private val mSeekAccelerator = SeekAccelerator { SystemClock.uptimeMillis() }
        val mPlayerData: PlayerData

        // MOD: update quality info
        private var mTopEdgeFocusListener: WeakReference<TopEdgeFocusListener>? = null
        // MOD: the seek bar and its preview alone hide after their own timeout (#177)
        private var mSeekUiListener: WeakReference<SeekUiListener>? = null
        // MOD: the live indicator is a button to the live position (#135)
        private var mLiveClickListener: WeakReference<LiveClickListener>? = null

        /**
         * As the layouts start: the preview hidden, the rest shown
         */
        private var mControlsMode = CONTROLS_MODE_FULL

        val mListener: PlaybackControlsRow.OnPlaybackProgressCallback =
            object : PlaybackControlsRow.OnPlaybackProgressCallback() {
                override fun onCurrentPositionChanged(row: PlaybackControlsRow, ms: Long) {
                    setCurrentPosition(ms)
                    setEndingTime(ms)
                    updateTotalTime()
                }

                override fun onDurationChanged(row: PlaybackControlsRow, ms: Long) {
                    setTotalTime(ms)
                }

                override fun onBufferedPositionChanged(row: PlaybackControlsRow, ms: Long) {
                    setBufferedPosition(ms)
                }
            }

        val mThumbResult: PlaybackSeekDataProvider.ResultCallback =
            object : PlaybackSeekDataProvider.ResultCallback() {
                override fun onThumbnailLoaded(bitmap: Bitmap?, index: Int) {
                    val childIndex = if (mThumbsBar.childCount == 1) { // single frame carousel check
                        0
                    } else {
                        index - (mThumbHeroIndex - mThumbsBar.childCount / 2)
                    }
                    if (childIndex < 0 || childIndex >= mThumbsBar.childCount) {
                        return
                    }
                    mThumbsBar.setThumbBitmap(childIndex, bitmap)
                }
            }

        init {
            mPlayerData = PlayerDataEntryPoint.from(rootView.context)
            // MOD: switch between navigation modes
            val tweaksData = PlayerTweaksDataEntryPoint.from(rootView.context)
            this@PlaybackTransportRowPresenter.mPlaybackControlsPresenter
                .setSharedFocusEnabled(tweaksData.isSyncRowButtonIndexEnabled())
            this@PlaybackTransportRowPresenter.mSecondaryControlsPresenter
                .setSharedFocusEnabled(tweaksData.isSyncRowButtonIndexEnabled())
            mImageView = rootView.findViewById(R.id.image)
            mDescriptionDock = rootView.findViewById(R.id.description_dock)
            mCurrentTime = rootView.findViewById(R.id.current_time)
            mTotalTime = rootView.findViewById(R.id.total_time)
            mSeparateTime = rootView.findViewById(AppR.id.separate_time)
            mLiveText = rootView.context.getString(CommonR.string.badge_live)
            mQualityInfo = rootView.findViewById(AppR.id.quality_info)
            mEndingTime = rootView.findViewById(AppR.id.ending_time)
            mEndingTimeFormat = rootView.context.getString(CommonR.string.player_ending_time)
            mRemainingTimeFormat = rootView.context.getString(CommonR.string.player_remaining_time)
            mAdditionalInfo = rootView.findViewById(AppR.id.additional_info)
            mTimeInfo = rootView.findViewById(AppR.id.time_info)
            mQualitySeparator = rootView.findViewById(AppR.id.quality_separator)
            mTimeSeparator = rootView.findViewById(AppR.id.time_separator)
            mShowsQualityInfo = mQualityInfo != null && mTimeInfo != null &&
                mTimeInfo.findViewById<View>(AppR.id.quality_info) != null
            if (!mShowsQualityInfo && mQualityInfo != null) {
                mQualityInfo.visibility = View.GONE
            }
            mTopEdge = rootView.findViewById(AppR.id.top_edge)
            mTopEdge.setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) {
                    mTopEdge.clearFocus()

                    mTopEdgeFocusListener?.get()?.onTopEdgeFocused()
                }
            }
            mTotalTimePaddingLeft = mTotalTime?.paddingLeft ?: 0
            initLiveButton()
            mProgressBar = rootView.findViewById(R.id.playback_progress)
            mProgressBar.setOnClickListener {
                onProgressBarClicked(this)
            }
            mProgressBar.setOnKeyListener(object : View.OnKeyListener {
                override fun onKey(view: View?, keyCode: Int, keyEvent: KeyEvent): Boolean {
                    // when in seek only allow this keys
                    when (keyCode) {
                        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                            if (!mInSeek) {
                                setControlsMode(CONTROLS_MODE_FULL)
                            }

                            // eat DPAD UP/DOWN in seek mode
                            return mInSeek
                        }

                        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_MINUS,
                        KeyEvent.KEYCODE_MEDIA_REWIND -> {
                            if (keyEvent.action == KeyEvent.ACTION_DOWN) {
                                setControlsMode(CONTROLS_MODE_COMPACT)
                                // MOD: only the repeats of a held key speed up the seek, separate presses don't
                                onSeekStep(false, keyEvent.repeatCount > 0)
                            } else {
                                // MOD: resume immediately after seeking

                                if ((mPlayerData.isSeekConfirmPauseEnabled ||
                                        mPlayerData.isSeekConfirmPlayEnabled) &&
                                    keyCode == KeyEvent.KEYCODE_DPAD_LEFT
                                ) {
                                    return true
                                }

                                stopSeek(false)
                            }
                            return true
                        }

                        KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_PLUS,
                        KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                            if (keyEvent.action == KeyEvent.ACTION_DOWN) {
                                setControlsMode(CONTROLS_MODE_COMPACT)
                                // MOD: only the repeats of a held key speed up the seek, separate presses don't
                                onSeekStep(true, keyEvent.repeatCount > 0)
                            } else {
                                // MOD: resume immediately after seeking

                                if ((mPlayerData.isSeekConfirmPauseEnabled ||
                                        mPlayerData.isSeekConfirmPlayEnabled) &&
                                    keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
                                ) {
                                    return true
                                }

                                stopSeek(false)
                            }
                            return true
                        }
                        //case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE: // MOD: act as OK? (handled somewhere else, inside player glue)
                        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                            if (!mInSeek) {
                                return false // use pause toggle handler
                            }
                            if (keyEvent.action == KeyEvent.ACTION_DOWN) {
                                stopSeek(false)
                            }
                            // Fix: is video is paused previously then you should click OK twice to play
                            return mIsPlaying // use pause toggle handler only if playback is paused
                        }

                        KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> {
                            if (!mInSeek) {
                                return false
                            }
                            if (keyEvent.action == KeyEvent.ACTION_UP) {
                                // SeekBar does not support cancel in accessibility mode, so always
                                // "confirm" if accessibility is on.
                                stopSeek(
                                    if (Build.VERSION.SDK_INT >= 21) {
                                        !mProgressBar.isAccessibilityFocused
                                    } else {
                                        true
                                    }
                                )
                            }
                            return true
                        }
                    }
                    return false
                }
            })
            mProgressBar.setAccessibilitySeekListener(object : SeekBar.AccessibilitySeekListener() {
                override fun onAccessibilitySeekForward(): Boolean {
                    return onForward()
                }

                override fun onAccessibilitySeekBackward(): Boolean {
                    return onBackward()
                }

                override fun onAccessibilitySeekProgress(progress: Int): Boolean {
                    mSeekClient!!.onSeekPositionChanged(
                        (progress.toDouble() / Integer.MAX_VALUE * mTotalTimeInMs).toLong()
                    )
                    mSeekClient!!.onSeekFinished(false)
                    return true
                }
            })
            mProgressBar.setMax(Integer.MAX_VALUE) //current progress will be a fraction of this
            mControlsDock = rootView.findViewById(R.id.controls_dock)
            mSecondaryControlsDock = rootView.findViewById(R.id.secondary_controls_dock)
            mDescriptionViewHolder = descriptionPresenter?.onCreateViewHolder(mDescriptionDock)
            if (mDescriptionViewHolder != null) {
                mDescriptionDock.addView(mDescriptionViewHolder.view)
            }
            mThumbsBar = rootView.findViewById(R.id.thumbs_row)
            mThumbsBarTitle = rootView.findViewById(AppR.id.thumbs_row_title)
            mThumbsBarWrapper = rootView.findViewById(AppR.id.thumbs_row_wrapper)
        }

        fun updateProgressInSeek(forward: Boolean, isKeyRepeat: Boolean) {
            var newPos = 0L
            val pos = mCurrentTimeInMs
            if (mPositionsLength > 0) {
                val positions = mPositions!!
                val index = Arrays.binarySearch(positions, 0, mPositionsLength, pos)
                var thumbHeroIndex = 0
                if (forward) {
                    if (index >= 0) {
                        // found it, seek to neighbour key position at higher side
                        if (index < mPositionsLength - 1) {
                            newPos = positions[index + 1]
                            thumbHeroIndex = index + 1
                        } else {
                            newPos = mTotalTimeInMs
                            thumbHeroIndex = index
                        }
                    } else {
                        // not found, seek to neighbour key position at higher side.
                        val insertIndex = -1 - index
                        if (insertIndex <= mPositionsLength - 1) {
                            newPos = positions[insertIndex]
                            thumbHeroIndex = insertIndex
                        } else {
                            newPos = mTotalTimeInMs
                            thumbHeroIndex = if (insertIndex > 0) insertIndex - 1 else 0
                        }
                    }
                } else {
                    if (index >= 0) {
                        // found it, seek to neighbour key position at lower side.
                        if (index > 0) {
                            newPos = positions[index - 1]
                            thumbHeroIndex = index - 1
                        } else {
                            newPos = 0
                            thumbHeroIndex = 0
                        }
                    } else {
                        // not found, seek to neighbour key position at lower side.
                        var insertIndex = -1 - index

                        // MOD: Fix no seek backwards bug: keyframe is close to current position
                        if (insertIndex > 0) {
                            newPos = positions[insertIndex - 1]
                            if (abs(mCurrentTimeInMs - newPos) < 3_000) {
                                insertIndex--
                            }
                        }

                        if (insertIndex > 0) {
                            newPos = positions[insertIndex - 1]
                            thumbHeroIndex = insertIndex - 1
                        } else {
                            newPos = 0
                            thumbHeroIndex = 0
                        }
                    }
                }
                updateThumbsInSeek(thumbHeroIndex, forward)
            } else {
                val interval = calculateSeekIncrement(isKeyRepeat)
                newPos = pos + if (forward) interval else -interval
                if (newPos > mTotalTimeInMs) {
                    newPos = mTotalTimeInMs
                } else if (newPos < 0) {
                    newPos = 0
                }
            }
            val ratio = newPos.toDouble() / mTotalTimeInMs // Range: [0, 1]
            mProgressBar.setProgress((ratio * Integer.MAX_VALUE).toInt()) // Could safely cast to int
            mSeekClient!!.onSeekPositionChanged(newPos)
        }

        /**
         * MOD: implement fast seeking for videos with storyboard (indexed thumbnails)
         */
        fun updateProgressInSeekMod(forward: Boolean, isKeyRepeat: Boolean) {
            val pos = mCurrentTimeInMs

            // Use common seeking calculations for all cases
            val interval = calculateSeekIncrement(isKeyRepeat)
            var newPos = pos + if (forward) interval else -interval
            if (newPos > mTotalTimeInMs) {
                newPos = mTotalTimeInMs
            } else if (newPos < 0) {
                newPos = 0
            }

            if (mPositionsLength > 0) {
                val positions = mPositions!!
                var thumbHeroIndex = 0
                val newPosIndex = Arrays.binarySearch(positions, 0, mPositionsLength, newPos)

                if (forward) {
                    if (newPosIndex >= 0) {
                        // found it, seek to neighbour key position at higher side
                        thumbHeroIndex = newPosIndex
                    } else {
                        // not found, seek to neighbour key position at higher side.
                        val insertIndex = -newPosIndex
                        thumbHeroIndex = if (insertIndex <= mPositionsLength - 1) {
                            insertIndex
                        } else {
                            if (insertIndex > 0) insertIndex - 1 else 0
                        }
                    }
                } else {
                    if (newPosIndex >= 0) {
                        // found it, seek to neighbour key position at lower side.
                        thumbHeroIndex = if (newPosIndex > 0) newPosIndex else 0
                    } else {
                        // not found, seek to neighbour key position at lower side.
                        val insertIndex = -newPosIndex
                        thumbHeroIndex = if (insertIndex > 0) insertIndex - 1 else 0
                    }
                }
                updateThumbsInSeek(if (forward) thumbHeroIndex - 1 else thumbHeroIndex, forward)
            }

            val ratio = newPos.toDouble() / mTotalTimeInMs // Range: [0, 1]
            mProgressBar.setProgress((ratio * Integer.MAX_VALUE).toInt()) // Could safely cast to int
            mSeekClient!!.onSeekPositionChanged(newPos)
        }

        fun resetSeekIncrement() {
            mSeekAccelerator.reset()
        }

        /**
         * Implement non-linear seek speed<br></br>
         * By increasing seek speed by 1.5 every 1 second, only while the key is held (see [SeekAccelerator]).
         */
        fun calculateSeekIncrement(isKeyRepeat: Boolean): Long {
            return mSeekAccelerator.nextStepMs(mPlayerData.seekIncrementMs.toLong(), isKeyRepeat)
        }

        fun updateThumbsInSeek(thumbHeroIndex: Int, forward: Boolean) {
            if (mThumbHeroIndex == thumbHeroIndex) {
                return
            }

            val totalNum = mThumbsBar.childCount
            if (totalNum < 0 || (totalNum and 1) == 0) {
                throw RuntimeException()
            }
            val heroChildIndex = totalNum / 2
            val start = maxOf(thumbHeroIndex - (totalNum / 2), 0)
            val end = minOf(thumbHeroIndex + (totalNum / 2), mPositionsLength - 1)
            val newRequestStart: Int
            val newRequestEnd: Int
            var isForward = forward

            if (mThumbHeroIndex < 0) {
                // first time
                newRequestStart = start
                newRequestEnd = end
            } else {
                isForward = thumbHeroIndex > mThumbHeroIndex
                val oldStart = maxOf(mThumbHeroIndex - (totalNum / 2), 0)
                val oldEnd = minOf(mThumbHeroIndex + (totalNum / 2), mPositionsLength - 1)
                if (isForward) {
                    newRequestStart = maxOf(oldEnd + 1, start)
                    newRequestEnd = end
                    // overlapping area directly assign bitmap from previous result
                    for (i in start..newRequestStart - 1) {
                        mThumbsBar.setThumbBitmap(
                            heroChildIndex + (i - thumbHeroIndex),
                            mThumbsBar.getThumbBitmap(heroChildIndex + (i - mThumbHeroIndex))
                        )
                    }
                } else {
                    newRequestEnd = minOf(oldStart - 1, end)
                    newRequestStart = start
                    // overlapping area directly assign bitmap from previous result in backward
                    for (i in end downTo newRequestEnd + 1) {
                        mThumbsBar.setThumbBitmap(
                            heroChildIndex + (i - thumbHeroIndex),
                            mThumbsBar.getThumbBitmap(heroChildIndex + (i - mThumbHeroIndex))
                        )
                    }
                }
            }
            // processing new requests with mThumbHeroIndex updated
            mThumbHeroIndex = thumbHeroIndex
            val seekDataProvider = mSeekDataProvider!!
            if (isForward) {
                for (i in newRequestStart..newRequestEnd) {
                    seekDataProvider.getThumbnail(i, mThumbResult)
                }
            } else {
                for (i in newRequestEnd downTo newRequestStart) {
                    seekDataProvider.getThumbnail(i, mThumbResult)
                }
            }
            // set thumb bitmaps outside (start , end) to null
            for (childIndex in 0 until heroChildIndex - mThumbHeroIndex + start) {
                mThumbsBar.setThumbBitmap(childIndex, null)
            }
            for (childIndex in heroChildIndex + end - mThumbHeroIndex + 1 until totalNum) {
                mThumbsBar.setThumbBitmap(childIndex, null)
            }
        }

        /**
         * A single step that no held key repeats (e.g. an accessibility action): never sped up
         */
        fun onForward(): Boolean {
            return onSeekStep(true, false)
        }

        /**
         * A single step that no held key repeats (e.g. an accessibility action): never sped up
         */
        fun onBackward(): Boolean {
            return onSeekStep(false, false)
        }

        /**
         * @param isKeyRepeat the step comes from the auto repeat of a held key: only these speed up the seek
         */
        fun onSeekStep(forward: Boolean, isKeyRepeat: Boolean): Boolean {
            if (!startSeek()) {
                return false
            }

            when (mPlayerData.seekPreviewMode) {
                PlayerData.SEEK_PREVIEW_CAROUSEL_SLOW -> {
                    // Calculate thumbs size based on width
                    mThumbsBar.setNumberOfThumbs(-1)
                    updateProgressInSeek(forward, isKeyRepeat)
                }

                PlayerData.SEEK_PREVIEW_CAROUSEL_FAST -> {
                    // Calculate thumbs size based on width
                    mThumbsBar.setNumberOfThumbs(-1)
                    updateProgressInSeekMod(forward, isKeyRepeat)
                }

                else -> {
                    mThumbsBar.setNumberOfThumbs(1)
                    updateProgressInSeekMod(forward, isKeyRepeat)
                }
            }

            return true
        }

        /**
         * @return The ViewHolder for description.
         */
        fun getDescriptionViewHolder(): Presenter.ViewHolder? {
            return mDescriptionViewHolder
        }

        override fun setPlaybackSeekUiClient(client: PlaybackSeekUi.Client?) {
            mSeekClient = client
        }

        fun startSeek(): Boolean {
            if (mInSeek) {
                return true
            }
            val seekClient = mSeekClient
            if (seekClient == null || !seekClient.isSeekEnabled || mTotalTimeInMs <= 0) {
                return false
            }
            mInSeek = true
            seekClient.onSeekStarted()
            mSeekDataProvider = seekClient.playbackSeekDataProvider
            mPositions = mSeekDataProvider?.seekPositions
            val positions = mPositions
            if (positions != null) {
                val pos = Arrays.binarySearch(positions, mTotalTimeInMs)
                mPositionsLength = if (pos >= 0) pos + 1 else -1 - pos
            } else {
                mPositionsLength = 0

                // MOD: Clear thumb bar if there's no seek previews
                mThumbsBar.clearThumbBitmaps()
            }

            return true
        }

        fun stopSeek(cancelled: Boolean) {
            if (!mInSeek) {
                return
            }
            mInSeek = false
            mSeekClient!!.onSeekFinished(cancelled)
            mSeekDataProvider?.reset()
            mThumbHeroIndex = -1
            // MOD: always show storyboard
            //mThumbsBar.clearThumbBitmaps();
            mSeekDataProvider = null
            mPositions = null
            mPositionsLength = 0
            resetSeekIncrement()
            // MOD: their timeout starts when the seek ends (#177)
            notifySeekUiChanged()
        }

        /**
         * MOD: the seek bar and its preview alone, the rest of the controls left while the arrows seek, till up or down brings
         * them back (see setControlsMode)
         */
        fun isSeekUiShown(): Boolean {
            return mControlsMode == CONTROLS_MODE_COMPACT
        }

        fun setSeekUiListener(listener: SeekUiListener) {
            mSeekUiListener = WeakReference(listener)
        }

        private fun notifySeekUiChanged() {
            mSeekUiListener?.get()?.onSeekUiChanged()
        }

        // MOD: seek ui tweaks
        fun setControlsMode(mode: Int) {
            val isChanged = mode != mControlsMode
            mControlsMode = mode

            when (mode) {
                CONTROLS_MODE_FULL -> {
                    mControlsVh.view.visibility = View.VISIBLE
                    mSecondaryControlsVh.view.visibility = View.VISIBLE
                    mDescriptionViewHolder!!.view.visibility = View.VISIBLE
                    mAdditionalInfo?.visibility = View.VISIBLE
                    //mTimeInfo.setVisibility(View.VISIBLE);
                    // Don't set to GONE or carousel will crash (can't properly calculate length)
                    mThumbsBarWrapper.visibility = View.INVISIBLE
                    // MOD: fix old preview image on seek start
                    mThumbsBar.clearThumbBitmaps()
                }

                CONTROLS_MODE_COMPACT -> {
                    mControlsVh.view.visibility = View.GONE
                    // MOD: use GONE to move previews closer to seek bar
                    mSecondaryControlsVh.view.visibility = View.GONE
                    mDescriptionViewHolder!!.view.visibility = View.GONE
                    mAdditionalInfo?.visibility = View.GONE
                    //mTimeInfo.setVisibility(View.GONE);
                    mThumbsBarWrapper.visibility = View.VISIBLE
                }
            }

            // Set again on every step of a seek: told when it changes only
            if (isChanged) {
                notifySeekUiChanged()
            }
        }

        fun dispatchItemSelection() {
            if (!isSelected) {
                return
            }
            val listener = onItemViewSelectedListener ?: return
            val selectedViewHolder = mSelectedViewHolder
            if (selectedViewHolder == null) {
                listener.onItemSelected(null, null, this, row)
            } else {
                listener.onItemSelected(selectedViewHolder, mSelectedItem, this, row)
            }
        }

        fun getPresenter(primary: Boolean): Presenter? {
            val controlsRow = row as PlaybackControlsRow
            val adapter: ObjectAdapter? = if (primary) {
                controlsRow.primaryActionsAdapter
            } else {
                controlsRow.secondaryActionsAdapter
            }
            if (adapter == null) {
                return null
            }
            val selector = adapter.presenterSelector
            if (selector is ControlButtonPresenterSelector) {
                return selector.getSecondaryPresenter()
            }
            return adapter.getPresenter(if (adapter.size() > 0) adapter.get(0) else null)
        }

        /**
         * Returns the TextView that showing total time label. This method might be used in
         * [onSetDurationLabel].
         * @return The TextView that showing total time label.
         */
        fun getDurationView(): TextView? {
            return mTotalTime
        }

        /**
         * Called to update total time label. Default implementation updates the TextView
         * [getDurationView]. Subclass might override.
         * @param totalTimeMs Total duration of the media in milliseconds.
         */
        protected open fun onSetDurationLabel(totalTimeMs: Long) {
            val totalTime = mTotalTime ?: return
            if (mLiveState != LIVE_NONE) {
                totalTime.text = mLiveText
                return
            }

            formatTime(totalTimeMs, mTempBuilder)
            totalTime.text = mTempBuilder.toString()
        }

        /**
         * On a live stream the total time label is the live indicator: its text and size stay the same, only the color of its
         * dot tells at the live position or behind it. In the classic layout the "/" before it goes too. It's a button to the live
         * position then (see setLiveButton).
         * @param liveState [LIVE_NONE], [LIVE_AT_EDGE] or [LIVE_BEHIND]
         */
        fun setLiveState(liveState: Int) {
            val totalTime = mTotalTime ?: return
            if (mLiveState == liveState) {
                return
            }

            val wasLive = mLiveState != LIVE_NONE
            mLiveState = liveState

            if (liveState == LIVE_NONE) {
                totalTime.setCompoundDrawables(null, null, null, null)
                totalTime.compoundDrawablePadding = 0
            } else {
                val context = totalTime.context

                var liveDot = mLiveDot
                if (liveDot == null) {
                    val size = (totalTime.textSize * LIVE_DOT_SIZE_EM).roundToInt()
                    liveDot = GradientDrawable()
                    liveDot.setShape(GradientDrawable.OVAL)
                    liveDot.setSize(size, size)
                    liveDot.setBounds(0, 0, size, size)
                    mLiveDot = liveDot
                }

                liveDot.setColor(
                    ContextCompat.getColor(
                        context,
                        if (liveState == LIVE_AT_EDGE) {
                            AppR.color.player_live_dot
                        } else {
                            AppR.color.player_live_dot_behind
                        }
                    )
                )

                if (!wasLive) {
                    totalTime.setCompoundDrawables(liveDot, null, null, null)
                    totalTime.compoundDrawablePadding =
                        (totalTime.textSize * LIVE_DOT_GAP_EM).roundToInt()
                }
            }

            mSeparateTime?.visibility = if (liveState == LIVE_NONE) View.VISIBLE else View.GONE

            if (wasLive != (liveState != LIVE_NONE)) {
                setLiveButton(liveState != LIVE_NONE)
            }

            onSetDurationLabel(mTotalTimeInMs)
        }

        /**
         * The total time label clicked is the live indicator clicked, a button to the live position on a live stream (#135). Its
         * focus is the layout's background of the label, drawn past it (see LiveFocusDrawable).
         */
        private fun initLiveButton() {
            val totalTime = mTotalTime ?: return

            totalTime.setOnClickListener {
                val listener = mLiveClickListener?.get()

                if (mLiveState != LIVE_NONE && listener != null) {
                    listener.onLiveClicked()
                }
            }
            // Not a button until it's the live indicator (see setLiveButton)
            totalTime.isClickable = false
            totalTime.isFocusable = false

            val liveFocus: Drawable = totalTime.background ?: return

            val textSize = totalTime.textSize
            // Off the label first: given a new background, the label clears the callback of its old one, the pill's own by then
            totalTime.background = null
            totalTime.background = LiveFocusDrawable(
                liveFocus,
                (textSize * LIVE_FOCUS_PADDING_EM).roundToInt(),
                (textSize * LIVE_FOCUS_HEIGHT_EM).roundToInt()
            )
        }

        /**
         * On a live stream the live indicator is a button to the live position (#135): focusable, clickable, and with room before its
         * dot for the pill of its focus (the room past its end is drawn over, see LiveFocusDrawable). The room is there focused or
         * not, so the dot and the text never move. Only the labels before it are moved by it, while the stream is live.
         */
        private fun setLiveButton(isLive: Boolean) {
            val totalTime = mTotalTime!!
            val focusPadding =
                if (isLive) (totalTime.textSize * LIVE_FOCUS_PADDING_EM).roundToInt() else 0
            totalTime.setPadding(
                mTotalTimePaddingLeft + focusPadding, totalTime.paddingTop,
                totalTime.paddingRight, totalTime.paddingBottom
            )

            // The live stream ended, or another video: the focus goes to the seek bar, not wherever the framework puts it
            if (!isLive && totalTime.hasFocus() && mProgressBar.isFocusable) {
                mProgressBar.requestFocus()
            }

            totalTime.isFocusable = isLive
            totalTime.isClickable = isLive
        }

        fun setLiveClickListener(listener: LiveClickListener) {
            mLiveClickListener = WeakReference(listener)
        }

        fun setTotalTime(totalTimeMs: Long) {
            if (mTotalTimeInMs != totalTimeMs) {
                mTotalTimeInMs = totalTimeMs
                onSetDurationLabel(totalTimeMs)
            }
        }

        /**
         * Returns the TextView that showing current position label. This method might be used in
         * [onSetCurrentPositionLabel].
         * @return The TextView that showing current position label.
         */
        fun getCurrentPositionView(): TextView? {
            return mCurrentTime
        }

        /**
         * Called to update current time label. Default implementation updates the TextView
         * [getCurrentPositionView]. Subclass might override.
         * @param currentTimeMs Current playback position in milliseconds.
         */
        protected open fun onSetCurrentPositionLabel(currentTimeMs: Long) {
            val currentTime = mCurrentTime ?: return
            formatTime(currentTimeMs, mTempBuilder)
            currentTime.text = mTempBuilder.toString()
        }

        fun setCurrentPosition(currentTimeMs: Long) {
            if (currentTimeMs != mCurrentTimeInMs) {
                mCurrentTimeInMs = currentTimeMs
                onSetCurrentPositionLabel(currentTimeMs)
            }
            if (!mInSeek) {
                var progressRatio = 0
                if (mTotalTimeInMs > 0) {
                    // Use ratio to represent current progress
                    val ratio = mCurrentTimeInMs.toDouble() / mTotalTimeInMs // Range: [0, 1]
                    progressRatio = (ratio * Integer.MAX_VALUE).toInt() // Could safely cast to int
                }
                mProgressBar.setProgress(progressRatio)
            }
        }

        fun setBufferedPosition(progressMs: Long) {
            mSecondaryProgressInMs = progressMs
            // Solve the progress bar by using ratio
            val ratio = progressMs.toDouble() / mTotalTimeInMs // Range: [0, 1]
            val progressRatio = ratio * Integer.MAX_VALUE // Could safely cast to int
            mProgressBar.setSecondaryProgress(progressRatio.toInt())
        }

        fun setEndingTime(currentTimeMs: Long) {
            val remainingTimeMs = mTotalTimeInMs - currentTimeMs

            if (mRemainingTimeInMs != remainingTimeMs) {
                mRemainingTimeInMs = remainingTimeMs
                onSetEndingTimeLabel(remainingTimeMs)
            }
        }

        protected open fun onSetEndingTimeLabel(remainingTimeMs: Long) {
            val correctedRemainingTimeMs = applySpeedCorrection(remainingTimeMs)

            val endingTime = mEndingTime
            if (endingTime != null) {
                endingTime.removeCallbacks(mEndingTimeUpdater)

                if (mPlayerData.isRemainingTimeEnabled) {
                    formatTime(correctedRemainingTimeMs, mTempBuilder)
                    endingTime.text =
                        String.format(mRemainingTimeFormat, mTempBuilder.toString())
                    endingTime.visibility = View.VISIBLE
                } else if (mPlayerData.isEndingTimeEnabled) {
                    val endingTimeMs = System.currentTimeMillis() + correctedRemainingTimeMs
                    endingTime.text =
                        String.format(mEndingTimeFormat, DateHelper.toShortTime(endingTimeMs))
                    endingTime.visibility = View.VISIBLE
                    // Paused, the remaining time stands still while the ending time moves with the clock.
                    // Re-render it when its minute changes.
                    if (!mIsPlayerPlaying) {
                        endingTime.postDelayed(mEndingTimeUpdater, 60_000L - endingTimeMs % 60_000L)
                    }
                } else {
                    endingTime.visibility = View.GONE
                }
            }

            updateTimeSeparators()
        }

        /**
         * A dot only between two labels: between the elapsed and the remaining time, and after the quality line
         */
        private fun updateTimeSeparators() {
            val qualityInfo = mQualityInfo
            mQualitySeparator?.visibility = if (mShowsQualityInfo && qualityInfo != null &&
                qualityInfo.visibility == View.VISIBLE
            ) {
                View.VISIBLE
            } else {
                View.GONE
            }

            val endingTime = mEndingTime
            mTimeSeparator?.visibility = if (endingTime != null &&
                endingTime.visibility == View.VISIBLE
            ) {
                View.VISIBLE
            } else {
                View.GONE
            }
        }

        /**
         * Speed, video quality and audio quality, before the ending time (modern row only)
         */
        fun setQualityInfo(content: String?) {
            if (!mShowsQualityInfo) {
                return
            }

            val qualityInfo = mQualityInfo ?: return
            qualityInfo.text = separatorSpans(content)
            qualityInfo.visibility =
                if (content == null || content.isEmpty()) View.GONE else View.VISIBLE
            updateTimeSeparators()
        }

        /**
         * The dots inside the quality line (speed, video, audio) take the look of the row's dots
         */
        private fun separatorSpans(content: String?): CharSequence? {
            if (content == null) {
                return content
            }
            val qualitySeparator = mQualitySeparator ?: return content

            val text = SpannableString(content)
            val color = qualitySeparator.currentTextColor

            var i = content.indexOf('·')
            while (i >= 0) {
                text.setSpan(
                    ForegroundColorSpan(color), i, i + 1,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                i = content.indexOf('·', i + 1)
            }

            return text
        }

        fun setSeekPreviewTitle(title: String?) {
            if (title != null) {
                mThumbsBarTitle.text = title
                mThumbsBarTitle.visibility = View.VISIBLE
            } else {
                mThumbsBarTitle.visibility = View.GONE
            }
        }

        fun setSeekBarSegments(segments: List<SeekBarSegment>?) {
            mProgressBar.setSegments(segments)
        }

        fun setPlay(play: Boolean) {
            mIsPlaying = play
        }

        /**
         * The ending time label stands still while playing and moves with the clock while paused
         */
        fun setPlayerPlaying(playing: Boolean) {
            mIsPlayerPlaying = playing

            if (mRemainingTimeInMs != Long.MIN_VALUE) {
                onSetEndingTimeLabel(mRemainingTimeInMs)
            }
        }

        fun setTopEdgeFocusListener(listener: TopEdgeFocusListener) {
            mTopEdgeFocusListener = WeakReference(listener)
        }

        fun updateTotalTime() {
            onSetDurationLabel(mTotalTimeInMs)
        }

        /**
         * Correct time with respect of speed
         */
        fun applySpeedCorrection(timeMs: Long): Long {
            val correctedTimeMs = (timeMs / mPlayerData.speed).toLong()

            return if (correctedTimeMs >= 0) correctedTimeMs else 0
        }
    }

    var mDefaultSeekIncrement = 0.01f
    var mProgressColor = Color.TRANSPARENT
    var mSecondaryProgressColor = Color.TRANSPARENT
    var mProgressColorSet = false
    var mSecondaryProgressColorSet = false
    var mDescriptionPresenter: Presenter? = null
    val mPlaybackControlsPresenter: ControlBarPresenter
    val mSecondaryControlsPresenter: ControlBarPresenter
    var mOnActionClickedListener: OnActionClickedListener? = null
    var mOnActionLongClickedListener: OnActionLongClickedListener? = null

    private val mOnControlSelectedListener: OnControlSelectedListener =
        object : OnControlSelectedListener {
            override fun onControlSelected(
                controlViewHolder: Presenter.ViewHolder?,
                item: Any?,
                data: ControlBarPresenter.BoundData?
            ) {
                val vh = (data as BoundData).mRowViewHolder
                if (vh.mSelectedViewHolder != controlViewHolder || vh.mSelectedItem != item) {
                    vh.mSelectedViewHolder = controlViewHolder
                    vh.mSelectedItem = item
                    vh.dispatchItemSelection()
                }
            }
        }

    private val mOnControlClickedListener: OnControlClickedListener =
        object : OnControlClickedListener {
            override fun onControlClicked(
                controlViewHolder: Presenter.ViewHolder?,
                item: Any?,
                data: ControlBarPresenter.BoundData?
            ) {
                val vh = (data as BoundData).mRowViewHolder
                vh.onItemViewClickedListener?.onItemClicked(
                    controlViewHolder, item, vh, vh.row
                )
                val listener = mOnActionClickedListener
                if (listener != null && item is Action) {
                    listener.onActionClicked(item)
                }
            }
        }

    private val mOnControlLongClickedListener: OnControlLongClickedListener =
        object : OnControlLongClickedListener {
            override fun onControlLongClicked(
                controlViewHolder: Presenter.ViewHolder?,
                item: Any?,
                data: ControlBarPresenter.BoundData?
            ): Boolean {
                val listener = mOnActionLongClickedListener
                if (listener != null && item is LeanbackPlaybackAction) {
                    // The row holds Leanback actions: hand the listener the app-owned action
                    // behind the bridge.
                    return listener.onActionLongClicked(item.delegate)
                }

                // Unbridged Leanback actions (the classically native ones) have no app-owned
                // counterpart and no app-owned long-click handling, so they stay ignored.
                return false
            }
        }

    private var mRowLayoutId = AppR.layout.lb_playback_transport_controls_row

    init {
        setHeaderPresenter(null)
        setSelectEffectEnabled(false)

        mPlaybackControlsPresenter = ControlBarPresenter(AppR.layout.lb_control_bar)
        mPlaybackControlsPresenter.setDefaultFocusToMiddle(false)
        mPlaybackControlsPresenter.setFocusRecovery(true)
        mSecondaryControlsPresenter = ControlBarPresenter(AppR.layout.lb_control_bar)
        mSecondaryControlsPresenter.setDefaultFocusToMiddle(false)
        mSecondaryControlsPresenter.setFocusRecovery(true)

        mPlaybackControlsPresenter.setOnControlSelectedListener(mOnControlSelectedListener)
        mSecondaryControlsPresenter.setOnControlSelectedListener(mOnControlSelectedListener)
        mPlaybackControlsPresenter.setOnControlClickedListener(mOnControlClickedListener)
        mSecondaryControlsPresenter.setOnControlClickedListener(mOnControlClickedListener)
        mPlaybackControlsPresenter.setOnControlLongClickedListener(mOnControlLongClickedListener)
        mSecondaryControlsPresenter.setOnControlLongClickedListener(mOnControlLongClickedListener)
    }

    /**
     * Replace the row and control bar layouts. Views are bound by id, so a layout must keep the original ids.
     */
    fun setLayouts(rowLayoutId: Int, controlBarLayoutId: Int) {
        mRowLayoutId = rowLayoutId
        mPlaybackControlsPresenter.setLayoutResourceId(controlBarLayoutId)
        mSecondaryControlsPresenter.setLayoutResourceId(controlBarLayoutId)
    }

    /**
     * Max number of controls of the secondary bar (default 12).
     */
    fun setMaxSecondaryControls(maxControls: Int) {
        mSecondaryControlsPresenter.setMaxControls(maxControls)
    }

    /**
     * @param descriptionPresenter Presenter for displaying item details.
     */
    fun setDescriptionPresenter(descriptionPresenter: Presenter?) {
        mDescriptionPresenter = descriptionPresenter
    }

    /**
     * Sets the listener for [Action] click events.
     */
    fun setOnActionClickedListener(listener: OnActionClickedListener?) {
        mOnActionClickedListener = listener
    }

    /**
     * MOD: Sets the listener for [Action] long click events.
     */
    fun setOnActionLongClickedListener(listener: OnActionLongClickedListener?) {
        mOnActionLongClickedListener = listener
    }

    /**
     * Returns the listener for [Action] click events.
     */
    fun getOnActionClickedListener(): OnActionClickedListener? {
        return mOnActionClickedListener
    }

    /**
     * Sets the primary color for the progress bar.  If not set, a default from
     * the theme will be used.
     */
    fun setProgressColor(@ColorInt color: Int) {
        mProgressColor = color
        mProgressColorSet = true
    }

    /**
     * Returns the primary color for the progress bar.  If no color was set, transparent
     * is returned.
     */
    @ColorInt
    fun getProgressColor(): Int {
        return mProgressColor
    }

    /**
     * Sets the secondary color for the progress bar.  If not set, a default from
     * the theme [R.attr.playbackProgressSecondaryColor] will be used.
     * @param color Color used to draw secondary progress.
     */
    fun setSecondaryProgressColor(@ColorInt color: Int) {
        mSecondaryProgressColor = color
        mSecondaryProgressColorSet = true
    }

    /**
     * Returns the secondary color for the progress bar.  If no color was set, transparent
     * is returned.
     */
    @ColorInt
    fun getSecondaryProgressColor(): Int {
        return mSecondaryProgressColor
    }

    override fun onReappear(rowViewHolder: RowPresenter.ViewHolder) {
        val vh = rowViewHolder as ViewHolder
        if (vh.view.hasFocus()) {
            // Reset position in mode 'Seek with confirmation (play while seeking)'
            vh.stopSeek(
                if (Build.VERSION.SDK_INT >= 21) {
                    !vh.mProgressBar.isAccessibilityFocused
                } else {
                    true
                }
            )

            // player controls hidden
            vh.setControlsMode(CONTROLS_MODE_FULL)
            vh.mProgressBar.requestFocus()
        }

        // MOD: reset player focus
        //vh.mControlsVh.mControlBar.resetFocus();
        //vh.mSecondaryControlsVh.mControlBar.resetFocus();
    }

    override fun createRowViewHolder(parent: ViewGroup): RowPresenter.ViewHolder {
        val v = LayoutInflater.from(parent.context).inflate(mRowLayoutId, parent, false)
        val vh = ViewHolder(v, mDescriptionPresenter)
        initRow(vh)
        return vh
    }

    private fun initRow(vh: ViewHolder) {
        vh.mControlsVh = mPlaybackControlsPresenter
            .onCreateViewHolder(vh.mControlsDock) as ControlBarPresenter.ViewHolder
        vh.mProgressBar.setProgressColor(
            if (mProgressColorSet) {
                mProgressColor
            } else {
                getDefaultProgressColor(vh.mControlsDock.context)
            }
        )
        vh.mProgressBar.setSecondaryProgressColor(
            if (mSecondaryProgressColorSet) {
                mSecondaryProgressColor
            } else {
                getDefaultSecondaryProgressColor(vh.mControlsDock.context)
            }
        )
        vh.mControlsDock.addView(vh.mControlsVh.view)

        vh.mSecondaryControlsVh = mSecondaryControlsPresenter
            .onCreateViewHolder(vh.mSecondaryControlsDock) as ControlBarPresenter.ViewHolder
        vh.mSecondaryControlsDock.addView(vh.mSecondaryControlsVh.view)
        vh.view.findViewById<PlaybackTransportRowView>(R.id.transport_row)
            .setOnUnhandledKeyListener(object : PlaybackTransportRowView.OnUnhandledKeyListener {
                override fun onUnhandledKey(event: KeyEvent): Boolean {
                    val keyListener = vh.onKeyListener
                    if (keyListener != null) {
                        if (keyListener.onKey(vh.view, event.keyCode, event)) {
                            return true
                        }
                    }
                    return false
                }
            })
    }

    override fun onBindRowViewHolder(holder: RowPresenter.ViewHolder, item: Any?) {
        super.onBindRowViewHolder(holder, item)

        val vh = holder as ViewHolder
        val row = vh.row as PlaybackControlsRow

        if (row.item == null) {
            vh.mDescriptionDock.visibility = View.GONE
        } else {
            vh.mDescriptionDock.visibility = View.VISIBLE
            val descriptionViewHolder = vh.mDescriptionViewHolder
            if (descriptionViewHolder != null) {
                mDescriptionPresenter?.onBindViewHolder(descriptionViewHolder, row.item)
            }
        }

        if (row.imageDrawable == null) {
            vh.mImageView.visibility = View.GONE
        } else {
            vh.mImageView.visibility = View.VISIBLE
        }
        vh.mImageView.setImageDrawable(row.imageDrawable)

        vh.mControlsBoundData.adapter = row.primaryActionsAdapter
        vh.mControlsBoundData.presenter = vh.getPresenter(true)
        vh.mControlsBoundData.mRowViewHolder = vh
        mPlaybackControlsPresenter.onBindViewHolder(vh.mControlsVh, vh.mControlsBoundData)

        vh.mSecondaryBoundData.adapter = row.secondaryActionsAdapter
        vh.mSecondaryBoundData.presenter = vh.getPresenter(false)
        vh.mSecondaryBoundData.mRowViewHolder = vh
        mSecondaryControlsPresenter.onBindViewHolder(
            vh.mSecondaryControlsVh,
            vh.mSecondaryBoundData
        )

        vh.setTotalTime(row.duration)
        vh.setCurrentPosition(row.currentPosition)
        vh.setBufferedPosition(row.bufferedPosition)
        row.setOnPlaybackProgressChangedListener(vh.mListener)
    }

    override fun onUnbindRowViewHolder(holder: RowPresenter.ViewHolder) {
        val vh = holder as ViewHolder
        val row = vh.row as? PlaybackControlsRow

        val descriptionViewHolder = vh.mDescriptionViewHolder
        if (descriptionViewHolder != null) {
            mDescriptionPresenter?.onUnbindViewHolder(descriptionViewHolder)
        }
        mPlaybackControlsPresenter.onUnbindViewHolder(vh.mControlsVh)
        mSecondaryControlsPresenter.onUnbindViewHolder(vh.mSecondaryControlsVh)
        if (row != null) {
            row.setOnPlaybackProgressChangedListener(null)
        }
        vh.mEndingTime?.removeCallbacks(vh.mEndingTimeUpdater)

        super.onUnbindRowViewHolder(holder)
    }

    /**
     * Client of progress bar is clicked, default implementation delegate click to
     * PlayPauseAction.
     *
     * @param vh ViewHolder of PlaybackTransportRowPresenter
     */
    protected open fun onProgressBarClicked(vh: ViewHolder?) {
        if (vh != null) {
            val playPauseAction = vh.mPlayPauseAction
                ?: PlaybackControlsRow.PlayPauseAction(vh.view.context).also {
                    vh.mPlayPauseAction = it
                }
            vh.onItemViewClickedListener?.onItemClicked(vh, playPauseAction, vh, vh.row)
            mOnActionClickedListener?.onActionClicked(playPauseAction)
        }
    }

    /**
     * Set default seek increment if [PlaybackSeekDataProvider] is null.
     * @param ratio float value between 0(inclusive) and 1(inclusive).
     */
    fun setDefaultSeekIncrement(ratio: Float) {
        mDefaultSeekIncrement = ratio
    }

    /**
     * Get default seek increment if [PlaybackSeekDataProvider] is null.
     * @return float value between 0(inclusive) and 1(inclusive).
     */
    fun getDefaultSeekIncrement(): Float {
        return mDefaultSeekIncrement
    }

    override fun onRowViewSelected(vh: RowPresenter.ViewHolder, selected: Boolean) {
        super.onRowViewSelected(vh, selected)
        if (selected) {
            (vh as ViewHolder).dispatchItemSelection()
        }
    }

    override fun onRowViewAttachedToWindow(vh: RowPresenter.ViewHolder) {
        super.onRowViewAttachedToWindow(vh)
        val descriptionPresenter = mDescriptionPresenter
        if (descriptionPresenter != null) {
            descriptionPresenter.onViewAttachedToWindow(
                (vh as ViewHolder).mDescriptionViewHolder
            )
        }
    }

    override fun onRowViewDetachedFromWindow(vh: RowPresenter.ViewHolder) {
        super.onRowViewDetachedFromWindow(vh)
        val descriptionPresenter = mDescriptionPresenter
        if (descriptionPresenter != null) {
            descriptionPresenter.onViewDetachedFromWindow(
                (vh as ViewHolder).mDescriptionViewHolder
            )
        }
    }

    companion object {
        /**
         * Not a live stream: the total time label shows the duration
         */
        const val LIVE_NONE = 0

        /**
         * A live stream played at its live position: the total time label is the live indicator, with a red dot
         */
        const val LIVE_AT_EDGE = 1

        /**
         * A live stream played behind its live position: the live indicator with a grey dot
         */
        const val LIVE_BEHIND = 2

        /**
         * The live indicator's dot and its gap to the text, in the label's text size (the official app's proportions)
         */
        private const val LIVE_DOT_SIZE_EM = 0.85f
        private const val LIVE_DOT_GAP_EM = 0.5f

        /**
         * The pill of the focused live indicator (see LiveFocusDrawable), in the label's text size: its room on each side of the dot and
         * the text (as the gap between them), and its height (the dot's 0.85 with room above and below)
         */
        private const val LIVE_FOCUS_PADDING_EM = LIVE_DOT_GAP_EM
        private const val LIVE_FOCUS_HEIGHT_EM = 1.4f

        private const val CONTROLS_MODE_FULL = 0
        private const val CONTROLS_MODE_COMPACT = 1

        fun formatTime(ms: Long, sb: StringBuilder) {
            sb.setLength(0)
            if (ms < 0) {
                sb.append("--")
                return
            }
            var seconds = ms / 1000
            var minutes = seconds / 60
            val hours = minutes / 60
            seconds -= minutes * 60
            minutes -= hours * 60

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

        private fun getDefaultProgressColor(context: Context): Int {
            val outValue = TypedValue()
            if (context.theme.resolveAttribute(
                    R.attr.playbackProgressPrimaryColor, outValue, true
                )
            ) {
                return context.resources.getColor(outValue.resourceId)
            }
            return context.resources.getColor(R.color.lb_playback_progress_color_no_theme)
        }

        private fun getDefaultSecondaryProgressColor(context: Context): Int {
            val outValue = TypedValue()
            if (context.theme.resolveAttribute(
                    R.attr.playbackProgressSecondaryColor, outValue, true
                )
            ) {
                return context.resources.getColor(outValue.resourceId)
            }
            return context.resources.getColor(
                R.color.lb_playback_progress_secondary_color_no_theme
            )
        }
    }
}
