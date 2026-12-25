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

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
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
import androidx.core.content.res.getColorOrThrow
import androidx.core.view.isVisible
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.di.PlayerDataEntryPoint
import com.campsite1191.cove.playback.models.ui.SeekBarSegment
import com.campsite1191.cove.playback.ui.glue.AbstractDetailsDescriptionPresenter
import com.campsite1191.cove.playback.ui.glue.OnActionClickedListener
import com.campsite1191.cove.playback.ui.glue.PlaybackControlsRow
import com.campsite1191.cove.playback.ui.glue.PlaybackRowPresenter
import com.campsite1191.cove.playback.ui.glue.PlaybackSeekDataProvider
import com.campsite1191.cove.playback.ui.glue.PlaybackSeekUi
import com.campsite1191.cove.ui.mod.leanback.misc.SeekBar
import com.campsite1191.cove.util.helpers.DateHelper
import java.lang.ref.WeakReference
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A PlaybackTransportRowPresenter renders a [PlaybackControlsRow] to display a
 * series of playback control buttons. Typically this row will be the first row in a fragment
 * such as the [com.campsite1191.cove.playback.ui.host.PlaybackHostFragment].
 *
 * The detailed description is rendered using a [Presenter] passed in
 * [setDescriptionPresenter]. This can be an instance of
 * [AbstractDetailsDescriptionPresenter]. The application can access the
 * detailed description ViewHolder from [ViewHolder.getDescriptionViewHolder].
 *
 * The controls bar is not part of this row: the transport (play/pause) and the action pills are
 * drawn in Compose (see TransportRow), and the app-owned actions are clicked there directly.
 * This presenter stays as the host of the row's seek bar, time labels, live indicator and
 * description, which the player glue's seek mode and progress updates are wired through (see
 * PlaybackTransportControlGlue). The storyboard preview is the Compose transport's (see
 * TransportRow).
 */
open class PlaybackTransportRowPresenter : PlaybackRowPresenter() {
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
    open inner class ViewHolder(
        rootView: View,
        descriptionPresenter: AbstractDetailsDescriptionPresenter?
    ) : PlaybackRowPresenter.ViewHolder(rootView),
        PlaybackSeekUi {
        val descriptionViewHolderValue: AbstractDetailsDescriptionPresenter.ViewHolder?
        val imageView: ImageView
        val descriptionDock: ViewGroup

        /**
         * The total time label's own padding before the room of the live indicator's focus (see setLiveButton)
         */
        val totalTimePaddingLeft: Int

        /**
         * The dots between the elapsed and the remaining time, and between the quality line and the duration
         * (modern row only)
         */
        val qualitySeparatorValue: TextView?
        val timeSeparator: TextView?

        /**
         * The modern row shows the quality info in the time row, before the ending time. The classic row keeps it hidden.
         */
        val showsQualityInfo: Boolean
        val topEdge: ViewGroup
        val progressBar: SeekBar
        val remainingTimeFormat: String
        val endingTimeFormat: String
        val liveText: String

        val totalTimeValue: TextView?
        val currentTimeValue: TextView?
        val endingTimeValue: TextView?
        val qualityInfoValue: TextView?
        val timeInfo: ViewGroup?

        var totalTimeInMs = Long.MIN_VALUE
        var currentTimeInMs = Long.MIN_VALUE
        var remainingTimeInMs = Long.MIN_VALUE
        var liveStateValue = LIVE_NONE
        var liveDotValue: GradientDrawable? = null
        val endingTimeUpdater: Runnable = { onSetEndingTimeLabel(remainingTimeInMs) }
        var playerIsPlaying = true
        var secondaryProgressInMs = 0L
        val tempBuilder = StringBuilder()
        var playPauseActionValue: PlaybackControlsRow.PlayPauseAction? = null

        var seekClientValue: PlaybackSeekUi.Client? = null
        var inSeek = false
        var isPlayingValue = true
        var seekDataProvider: PlaybackSeekDataProvider? = null
        var positionsValue: LongArray? = null
        var positionsLength = 0
        private val seekAccelerator = SeekAccelerator { SystemClock.uptimeMillis() }
        val playerData: PlayerData

        // MOD: update quality info
        private var topEdgeFocusListener: WeakReference<TopEdgeFocusListener>? = null

        // MOD: the seek bar and its preview alone hide after their own timeout (#177)
        private var seekUiListener: WeakReference<SeekUiListener>? = null

        // MOD: the live indicator is a button to the live position (#135)
        private var liveClickListener: WeakReference<LiveClickListener>? = null

        /**
         * As the layouts start: the preview hidden, the rest shown
         */
        private var controlsMode = CONTROLS_MODE_FULL

        val listenerValue: PlaybackControlsRow.OnPlaybackProgressCallback =
            object : PlaybackControlsRow.OnPlaybackProgressCallback() {
                override fun onCurrentPositionChanged(row: PlaybackControlsRow, ms: Long) {
                    updateCurrentPosition(ms)
                    applyEndingTime(ms)
                    updateTotalTime()
                }

                override fun onDurationChanged(row: PlaybackControlsRow, ms: Long) {
                    applyTotalTime(ms)
                }

                override fun onBufferedPositionChanged(row: PlaybackControlsRow, ms: Long) {
                    updateBufferedPosition(ms)
                }
            }

        init {
            playerData = PlayerDataEntryPoint.from(rootView.context)
            imageView = rootView.findViewById(R.id.image)
            descriptionDock = rootView.findViewById(R.id.description_dock)
            currentTimeValue = rootView.findViewById(R.id.current_time)
            totalTimeValue = rootView.findViewById(R.id.total_time)
            liveText = rootView.context.getString(R.string.badge_live)
            qualityInfoValue = rootView.findViewById(R.id.quality_info)
            endingTimeValue = rootView.findViewById(R.id.ending_time)
            endingTimeFormat = rootView.context.getString(R.string.player_ending_time)
            remainingTimeFormat = rootView.context.getString(R.string.player_remaining_time)
            timeInfo = rootView.findViewById(R.id.time_info)
            qualitySeparatorValue = rootView.findViewById(R.id.quality_separator)
            timeSeparator = rootView.findViewById(R.id.time_separator)
            showsQualityInfo = qualityInfoValue != null && timeInfo != null &&
                timeInfo.findViewById<View>(R.id.quality_info) != null
            if (!showsQualityInfo && qualityInfoValue != null) {
                qualityInfoValue.visibility = View.GONE
            }
            topEdge = rootView.findViewById(R.id.top_edge)
            topEdge.setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) {
                    topEdge.clearFocus()

                    topEdgeFocusListener?.get()?.onTopEdgeFocused()
                }
            }
            totalTimePaddingLeft = totalTimeValue?.paddingLeft ?: 0
            initLiveButton()
            progressBar = rootView.findViewById(R.id.playback_progress)
            progressBar.setOnClickListener {
                onProgressBarClicked(this)
            }
            progressBar.setOnKeyListener(object : View.OnKeyListener {
                override fun onKey(view: View?, keyCode: Int, keyEvent: KeyEvent): Boolean {
                    // when in seek only allow this keys
                    when (keyCode) {
                        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                            if (!inSeek) {
                                updateControlsMode(CONTROLS_MODE_FULL)
                            }

                            // eat DPAD UP/DOWN in seek mode
                            return inSeek
                        }

                        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_MINUS,
                        KeyEvent.KEYCODE_MEDIA_REWIND -> {
                            if (keyEvent.action == KeyEvent.ACTION_DOWN) {
                                updateControlsMode(CONTROLS_MODE_COMPACT)
                                // MOD: only the repeats of a held key speed up the seek, separate presses don't
                                onSeekStep(false, keyEvent.repeatCount > 0)
                            } else {
                                // MOD: resume immediately after seeking

                                if ((
                                        playerData.isSeekConfirmPauseEnabled ||
                                            playerData.isSeekConfirmPlayEnabled
                                        ) &&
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
                                updateControlsMode(CONTROLS_MODE_COMPACT)
                                // MOD: only the repeats of a held key speed up the seek, separate presses don't
                                onSeekStep(true, keyEvent.repeatCount > 0)
                            } else {
                                // MOD: resume immediately after seeking

                                if ((
                                        playerData.isSeekConfirmPauseEnabled ||
                                            playerData.isSeekConfirmPlayEnabled
                                        ) &&
                                    keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
                                ) {
                                    return true
                                }

                                stopSeek(false)
                            }
                            return true
                        }

                        // case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE: // MOD: act as OK? (handled somewhere else, inside player glue)
                        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                            if (!inSeek) {
                                return false // use pause toggle handler
                            }
                            if (keyEvent.action == KeyEvent.ACTION_DOWN) {
                                stopSeek(false)
                            }
                            // Fix: is video is paused previously then you should click OK twice to play
                            return isPlayingValue // use pause toggle handler only if playback is paused
                        }

                        KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> {
                            if (!inSeek) {
                                return false
                            }
                            if (keyEvent.action == KeyEvent.ACTION_UP) {
                                // SeekBar does not support cancel in accessibility mode, so always
                                // "confirm" if accessibility is on.
                                stopSeek(!progressBar.isAccessibilityFocused)
                            }
                            return true
                        }
                    }
                    return false
                }
            })
            progressBar.updateAccessibilitySeekListener(object : SeekBar.AccessibilitySeekListener() {
                override fun onAccessibilitySeekForward(): Boolean = onForward()

                override fun onAccessibilitySeekBackward(): Boolean = onBackward()

                override fun onAccessibilitySeekProgress(progress: Int): Boolean {
                    requireNotNull(seekClientValue).onSeekPositionChanged(
                        (progress.toDouble() / Integer.MAX_VALUE * totalTimeInMs).toLong()
                    )
                    requireNotNull(seekClientValue).onSeekFinished(false)
                    return true
                }
            })
            progressBar.updateMax(Integer.MAX_VALUE) // current progress will be a fraction of this
            descriptionViewHolderValue = descriptionPresenter?.onCreateViewHolder(descriptionDock)
            if (descriptionViewHolderValue != null) {
                descriptionDock.addView(descriptionViewHolderValue.view)
            }
        }

        fun updateProgressInSeek(forward: Boolean, isKeyRepeat: Boolean) {
            var newPos = 0L
            val pos = currentTimeInMs
            if (positionsLength > 0) {
                val positions = requireNotNull(positionsValue)
                val index = positions.binarySearch(pos, 0, positionsLength)
                if (forward) {
                    if (index >= 0) {
                        // found it, seek to neighbour key position at higher side
                        newPos = if (index < positionsLength - 1) positions[index + 1] else totalTimeInMs
                    } else {
                        // not found, seek to neighbour key position at higher side.
                        val insertIndex = -1 - index
                        newPos = if (insertIndex <= positionsLength - 1) positions[insertIndex] else totalTimeInMs
                    }
                } else {
                    if (index >= 0) {
                        // found it, seek to neighbour key position at lower side.
                        newPos = if (index > 0) positions[index - 1] else 0
                    } else {
                        // not found, seek to neighbour key position at lower side.
                        var insertIndex = -1 - index

                        // MOD: Fix no seek backwards bug: keyframe is close to current position
                        if (insertIndex > 0) {
                            newPos = positions[insertIndex - 1]
                            if (abs(currentTimeInMs - newPos) < 3_000) {
                                insertIndex--
                            }
                        }

                        newPos = if (insertIndex > 0) positions[insertIndex - 1] else 0
                    }
                }
            } else {
                val interval = calculateSeekIncrement(isKeyRepeat)
                newPos = pos + if (forward) interval else -interval
                if (newPos > totalTimeInMs) {
                    newPos = totalTimeInMs
                } else if (newPos < 0) {
                    newPos = 0
                }
            }
            val ratio = newPos.toDouble() / totalTimeInMs // Range: [0, 1]
            progressBar.changeProgress((ratio * Integer.MAX_VALUE).toInt()) // Could safely cast to int
            requireNotNull(seekClientValue).onSeekPositionChanged(newPos)
        }

        /**
         * MOD: implement fast seeking for videos with storyboard (indexed thumbnails)
         */
        fun updateProgressInSeekMod(forward: Boolean, isKeyRepeat: Boolean) {
            val pos = currentTimeInMs

            // Use common seeking calculations for all cases
            val interval = calculateSeekIncrement(isKeyRepeat)
            var newPos = pos + if (forward) interval else -interval
            if (newPos > totalTimeInMs) {
                newPos = totalTimeInMs
            } else if (newPos < 0) {
                newPos = 0
            }

            val ratio = newPos.toDouble() / totalTimeInMs // Range: [0, 1]
            progressBar.changeProgress((ratio * Integer.MAX_VALUE).toInt()) // Could safely cast to int
            requireNotNull(seekClientValue).onSeekPositionChanged(newPos)
        }

        fun resetSeekIncrement() {
            seekAccelerator.reset()
        }

        /**
         * Implement non-linear seek speed<br></br>
         * By increasing seek speed by 1.5 every 1 second, only while the key is held (see [SeekAccelerator]).
         */
        fun calculateSeekIncrement(isKeyRepeat: Boolean): Long = seekAccelerator.nextStepMs(playerData.seekIncrementMs.toLong(), isKeyRepeat)

        /**
         * A single step that no held key repeats (e.g. an accessibility action): never sped up
         */
        fun onForward(): Boolean = onSeekStep(true, false)

        /**
         * A single step that no held key repeats (e.g. an accessibility action): never sped up
         */
        fun onBackward(): Boolean = onSeekStep(false, false)

        /**
         * @param isKeyRepeat the step comes from the auto repeat of a held key: only these speed up the seek
         */
        fun onSeekStep(forward: Boolean, isKeyRepeat: Boolean): Boolean {
            if (!startSeek()) {
                return false
            }

            when (playerData.seekPreviewMode) {
                PlayerData.SEEK_PREVIEW_CAROUSEL_SLOW -> updateProgressInSeek(forward, isKeyRepeat)
                else -> updateProgressInSeekMod(forward, isKeyRepeat)
            }

            return true
        }

        /**
         * @return The ViewHolder for description.
         */
        val descriptionViewHolderProp: AbstractDetailsDescriptionPresenter.ViewHolder? get() = descriptionViewHolderValue

        override fun updatePlaybackSeekUiClient(client: PlaybackSeekUi.Client?) {
            seekClientValue = client
        }

        fun startSeek(): Boolean {
            if (inSeek) {
                return true
            }
            val seekClient = seekClientValue
            if (seekClient == null || !seekClient.isSeekEnabled() || totalTimeInMs <= 0) {
                return false
            }
            inSeek = true
            seekClient.onSeekStarted()
            seekDataProvider = seekClient.playbackSeekDataProvider
            positionsValue = seekDataProvider?.seekPositions
            val positions = positionsValue
            if (positions != null) {
                val pos = positions.binarySearch(totalTimeInMs)
                positionsLength = if (pos >= 0) pos + 1 else -1 - pos
            } else {
                positionsLength = 0
            }

            return true
        }

        fun stopSeek(cancelled: Boolean) {
            if (!inSeek) {
                return
            }
            inSeek = false
            requireNotNull(seekClientValue).onSeekFinished(cancelled)
            seekDataProvider?.reset()
            seekDataProvider = null
            positionsValue = null
            positionsLength = 0
            resetSeekIncrement()
            // MOD: their timeout starts when the seek ends (#177)
            notifySeekUiChanged()
        }

        /**
         * MOD: the seek bar and its preview alone, the rest of the controls left while the arrows seek, till up or down brings
         * them back (see setControlsMode)
         */
        fun isSeekUiShown(): Boolean = controlsMode == CONTROLS_MODE_COMPACT

        fun updateSeekUiListener(listener: SeekUiListener) {
            seekUiListener = WeakReference(listener)
        }

        private fun notifySeekUiChanged() {
            seekUiListener?.get()?.onSeekUiChanged()
        }

        // MOD: seek ui tweaks
        fun updateControlsMode(mode: Int) {
            val isChanged = mode != controlsMode
            controlsMode = mode

            when (mode) {
                CONTROLS_MODE_FULL -> {
                    requireNotNull(descriptionViewHolderValue).view.visibility = View.VISIBLE
                }

                CONTROLS_MODE_COMPACT -> {
                    requireNotNull(descriptionViewHolderValue).view.visibility = View.GONE
                }
            }

            // Set again on every step of a seek: told when it changes only
            if (isChanged) {
                notifySeekUiChanged()
            }
        }

        /**
         * Returns the TextView that showing total time label. This method might be used in
         * [onSetDurationLabel].
         * @return The TextView that showing total time label.
         */
        val durationView: TextView? get() = totalTimeValue

        /**
         * Called to update total time label. Default implementation updates the TextView
         * [getDurationView]. Subclass might override.
         * @param totalTimeMs Total duration of the media in milliseconds.
         */
        protected open fun onSetDurationLabel(totalTimeMs: Long) {
            val totalTime = totalTimeValue ?: return
            if (liveStateValue != LIVE_NONE) {
                totalTime.text = liveText
                return
            }

            formatTime(totalTimeMs, tempBuilder)
            totalTime.text = tempBuilder.toString()
        }

        /**
         * On a live stream the total time label is the live indicator: its text and size stay the same, only the color of its
         * dot tells at the live position or behind it. In the classic layout the "/" before it goes too. It's a button to the live
         * position then (see setLiveButton).
         * @param liveState [LIVE_NONE], [LIVE_AT_EDGE] or [LIVE_BEHIND]
         */
        fun applyLiveState(liveState: Int) {
            val totalTime = totalTimeValue ?: return
            if (liveStateValue == liveState) {
                return
            }

            val wasLive = liveStateValue != LIVE_NONE
            liveStateValue = liveState

            if (liveState == LIVE_NONE) {
                totalTime.setCompoundDrawables(null, null, null, null)
                totalTime.compoundDrawablePadding = 0
            } else {
                val context = totalTime.context

                var liveDot = liveDotValue
                if (liveDot == null) {
                    val size = (totalTime.textSize * LIVE_DOT_SIZE_EM).roundToInt()
                    liveDot = GradientDrawable()
                    liveDot.setShape(GradientDrawable.OVAL)
                    liveDot.setSize(size, size)
                    liveDot.setBounds(0, 0, size, size)
                    liveDotValue = liveDot
                }

                liveDot.setColor(
                    ContextCompat.getColor(
                        context,
                        if (liveState == LIVE_AT_EDGE) {
                            R.color.player_live_dot
                        } else {
                            R.color.player_live_dot_behind
                        }
                    )
                )

                if (!wasLive) {
                    totalTime.setCompoundDrawables(liveDot, null, null, null)
                    totalTime.compoundDrawablePadding =
                        (totalTime.textSize * LIVE_DOT_GAP_EM).roundToInt()
                }
            }

            if (wasLive != (liveState != LIVE_NONE)) {
                updateLiveButton(liveState != LIVE_NONE)
            }

            onSetDurationLabel(totalTimeInMs)
        }

        /**
         * The total time label clicked is the live indicator clicked, a button to the live position on a live stream (#135). Its
         * focus is the layout's background of the label, drawn past it (see LiveFocusDrawable).
         */
        private fun initLiveButton() {
            val totalTime = totalTimeValue ?: return

            totalTime.setOnClickListener {
                val listener = liveClickListener?.get()

                if (liveStateValue != LIVE_NONE && listener != null) {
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
        private fun updateLiveButton(isLive: Boolean) {
            val totalTime = requireNotNull(totalTimeValue)
            val focusPadding =
                if (isLive) (totalTime.textSize * LIVE_FOCUS_PADDING_EM).roundToInt() else 0
            totalTime.setPadding(
                totalTimePaddingLeft + focusPadding,
                totalTime.paddingTop,
                totalTime.paddingRight,
                totalTime.paddingBottom
            )

            // The live stream ended, or another video: the focus goes to the seek bar, not wherever the framework puts it
            if (!isLive && totalTime.hasFocus() && progressBar.isFocusable) {
                progressBar.requestFocus()
            }

            totalTime.isFocusable = isLive
            totalTime.isClickable = isLive
        }

        fun updateLiveClickListener(listener: LiveClickListener) {
            liveClickListener = WeakReference(listener)
        }

        fun applyTotalTime(totalTimeMs: Long) {
            if (totalTimeInMs != totalTimeMs) {
                totalTimeInMs = totalTimeMs
                onSetDurationLabel(totalTimeMs)
            }
        }

        /**
         * Returns the TextView that showing current position label. This method might be used in
         * [onSetCurrentPositionLabel].
         * @return The TextView that showing current position label.
         */
        val currentPositionView: TextView? get() = currentTimeValue

        /**
         * Called to update current time label. Default implementation updates the TextView
         * [getCurrentPositionView]. Subclass might override.
         * @param currentTimeMs Current playback position in milliseconds.
         */
        protected open fun onSetCurrentPositionLabel(currentTimeMs: Long) {
            val currentTime = currentTimeValue ?: return
            formatTime(currentTimeMs, tempBuilder)
            currentTime.text = tempBuilder.toString()
        }

        fun updateCurrentPosition(currentTimeMs: Long) {
            if (currentTimeMs != currentTimeInMs) {
                currentTimeInMs = currentTimeMs
                onSetCurrentPositionLabel(currentTimeMs)
            }
            if (!inSeek) {
                var progressRatio = 0
                if (totalTimeInMs > 0) {
                    // Use ratio to represent current progress
                    val ratio = currentTimeInMs.toDouble() / totalTimeInMs // Range: [0, 1]
                    progressRatio = (ratio * Integer.MAX_VALUE).toInt() // Could safely cast to int
                }
                progressBar.changeProgress(progressRatio)
            }
        }

        fun updateBufferedPosition(progressMs: Long) {
            secondaryProgressInMs = progressMs
            // Solve the progress bar by using ratio
            val ratio = progressMs.toDouble() / totalTimeInMs // Range: [0, 1]
            val progressRatio = ratio * Integer.MAX_VALUE // Could safely cast to int
            progressBar.updateSecondaryProgress(progressRatio.toInt())
        }

        fun applyEndingTime(currentTimeMs: Long) {
            val remainingTimeMs = totalTimeInMs - currentTimeMs

            if (remainingTimeInMs != remainingTimeMs) {
                remainingTimeInMs = remainingTimeMs
                onSetEndingTimeLabel(remainingTimeMs)
            }
        }

        protected open fun onSetEndingTimeLabel(remainingTimeMs: Long) {
            val correctedRemainingTimeMs = applySpeedCorrection(remainingTimeMs)

            val endingTime = endingTimeValue
            if (endingTime != null) {
                endingTime.removeCallbacks(endingTimeUpdater)

                if (playerData.isRemainingTimeEnabled) {
                    formatTime(correctedRemainingTimeMs, tempBuilder)
                    endingTime.text =
                        String.format(remainingTimeFormat, tempBuilder.toString())
                    endingTime.visibility = View.VISIBLE
                } else if (playerData.isEndingTimeEnabled) {
                    val endingTimeMs = System.currentTimeMillis() + correctedRemainingTimeMs
                    endingTime.text =
                        String.format(endingTimeFormat, DateHelper.toShortTime(endingTimeMs))
                    endingTime.visibility = View.VISIBLE
                    // Paused, the remaining time stands still while the ending time moves with the clock.
                    // Re-render it when its minute changes.
                    if (!playerIsPlaying) {
                        endingTime.postDelayed(endingTimeUpdater, 60_000L - endingTimeMs % 60_000L)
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
            val qualityInfo = qualityInfoValue
            qualitySeparatorValue?.visibility = if (showsQualityInfo && qualityInfo != null &&
                qualityInfo.isVisible
            ) {
                View.VISIBLE
            } else {
                View.GONE
            }

            val endingTime = endingTimeValue
            timeSeparator?.visibility = if (endingTime != null &&
                endingTime.isVisible
            ) {
                View.VISIBLE
            } else {
                View.GONE
            }
        }

        /**
         * Speed, video quality and audio quality, before the ending time (modern row only)
         */
        fun updateQualityInfo(content: String?) {
            if (!showsQualityInfo) {
                return
            }

            val qualityInfo = qualityInfoValue ?: return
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
            val qualitySeparator = qualitySeparatorValue ?: return content

            val text = SpannableString(content)
            val color = qualitySeparator.currentTextColor

            var i = content.indexOf('·')
            while (i >= 0) {
                text.setSpan(
                    ForegroundColorSpan(color),
                    i,
                    i + 1,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                i = content.indexOf('·', i + 1)
            }

            return text
        }

        fun updateSeekBarSegments(segments: List<SeekBarSegment>?) {
            progressBar.updateSegments(segments)
        }

        fun updatePlay(play: Boolean) {
            isPlayingValue = play
        }

        /**
         * The ending time label stands still while playing and moves with the clock while paused
         */
        fun updatePlayerPlaying(playing: Boolean) {
            playerIsPlaying = playing

            if (remainingTimeInMs != Long.MIN_VALUE) {
                onSetEndingTimeLabel(remainingTimeInMs)
            }
        }

        fun updateTopEdgeFocusListener(listener: TopEdgeFocusListener) {
            topEdgeFocusListener = WeakReference(listener)
        }

        fun updateTotalTime() {
            onSetDurationLabel(totalTimeInMs)
        }

        /**
         * Correct time with respect of speed
         */
        fun applySpeedCorrection(timeMs: Long): Long {
            val correctedTimeMs = (timeMs / playerData.speed).toLong()

            return if (correctedTimeMs >= 0) correctedTimeMs else 0
        }
    }

    var defaultSeekIncrementValue = 0.01f
    var progressColorValue = Color.TRANSPARENT
    var secondaryProgressColorValue = Color.TRANSPARENT
    var progressColorSet = false
    var secondaryProgressColorSet = false
    var descriptionPresenterValue: AbstractDetailsDescriptionPresenter? = null
    var onActionClickedListenerValue: OnActionClickedListener? = null

    private var rowLayoutIdValue = R.layout.playback_transport_row

    /**
     * Replace the row layout. Views are bound by id, so a layout must keep the original ids.
     */
    fun updateLayout(rowLayoutId: Int) {
        rowLayoutIdValue = rowLayoutId
    }

    /**
     * @param descriptionPresenter Presenter for displaying item details.
     */
    fun updateDescriptionPresenter(descriptionPresenter: AbstractDetailsDescriptionPresenter?) {
        descriptionPresenterValue = descriptionPresenter
    }

    /**
     * Sets the listener for action click events.
     */
    fun updateOnActionClickedListener(listener: OnActionClickedListener?) {
        onActionClickedListenerValue = listener
    }

    /**
     * Returns the listener for action click events.
     */
    val onActionClickedListener: OnActionClickedListener? get() = onActionClickedListenerValue

    /**
     * Sets the primary color for the progress bar.  If not set, a default from
     * the theme will be used.
     */
    fun updateProgressColor(@ColorInt color: Int) {
        progressColorValue = color
        progressColorSet = true
    }

    /**
     * Returns the primary color for the progress bar.  If no color was set, transparent
     * is returned.
     */
    @get:ColorInt
    val progressColor: Int get() = progressColorValue

    /**
     * Sets the secondary color for the progress bar.  If not set, a default from
     * the theme [R.attr.playerProgressSecondaryColor] will be used.
     * @param color Color used to draw secondary progress.
     */
    fun updateSecondaryProgressColor(@ColorInt color: Int) {
        secondaryProgressColorValue = color
        secondaryProgressColorSet = true
    }

    /**
     * Returns the secondary color for the progress bar.  If no color was set, transparent
     * is returned.
     */
    @get:ColorInt
    val secondaryProgressColor: Int get() = secondaryProgressColorValue

    override fun onReappear(rowViewHolder: PlaybackRowPresenter.ViewHolder) {
        val vh = rowViewHolder as ViewHolder
        if (vh.view.hasFocus()) {
            // Reset position in mode 'Seek with confirmation (play while seeking)'
            vh.stopSeek(!vh.progressBar.isAccessibilityFocused)

            // player controls hidden
            vh.updateControlsMode(CONTROLS_MODE_FULL)
            vh.progressBar.requestFocus()
        }
    }

    override fun createRowViewHolder(parent: ViewGroup): PlaybackRowPresenter.ViewHolder {
        val v = LayoutInflater.from(parent.context).inflate(rowLayoutIdValue, parent, false)
        val vh = ViewHolder(v, descriptionPresenterValue)
        initRow(vh)
        return vh
    }

    private fun initRow(vh: ViewHolder) {
        vh.progressBar.updateProgressColor(
            if (progressColorSet) {
                progressColorValue
            } else {
                getDefaultProgressColor(vh.progressBar.context)
            }
        )
        vh.progressBar.updateSecondaryProgressColor(
            if (secondaryProgressColorSet) {
                secondaryProgressColorValue
            } else {
                getDefaultSecondaryProgressColor(vh.progressBar.context)
            }
        )

        vh.view.findViewById<PlaybackTransportRowView>(R.id.transport_row)
            .updateOnUnhandledKeyListener(object : PlaybackTransportRowView.OnUnhandledKeyListener {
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

    override fun onBindRowViewHolder(holder: PlaybackRowPresenter.ViewHolder, item: Any) {
        super.onBindRowViewHolder(holder, item)

        val vh = holder as ViewHolder
        val row = vh.row ?: return

        if (row.item == null) {
            vh.descriptionDock.visibility = View.GONE
        } else {
            vh.descriptionDock.visibility = View.VISIBLE
            val descriptionViewHolder = vh.descriptionViewHolderValue
            if (descriptionViewHolder != null) {
                descriptionPresenterValue?.onBindViewHolder(descriptionViewHolder, row.item)
            }
        }

        if (row.imageDrawable == null) {
            vh.imageView.visibility = View.GONE
        } else {
            vh.imageView.visibility = View.VISIBLE
        }
        vh.imageView.setImageDrawable(row.imageDrawable)

        vh.applyTotalTime(row.duration)
        vh.updateCurrentPosition(row.currentPosition)
        vh.updateBufferedPosition(row.bufferedPosition)
        row.updateOnPlaybackProgressChangedListener(vh.listenerValue)
    }

    override fun onUnbindRowViewHolder(holder: PlaybackRowPresenter.ViewHolder) {
        val vh = holder as ViewHolder
        val row = vh.row

        val descriptionViewHolder = vh.descriptionViewHolderValue
        if (descriptionViewHolder != null) {
            descriptionPresenterValue?.onUnbindViewHolder(descriptionViewHolder)
        }
        if (row != null) {
            row.updateOnPlaybackProgressChangedListener(null)
        }
        vh.endingTimeValue?.removeCallbacks(vh.endingTimeUpdater)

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
            val playPauseAction = vh.playPauseActionValue
                ?: PlaybackControlsRow.PlayPauseAction().also {
                    vh.playPauseActionValue = it
                }
            vh.onItemClicked?.invoke(playPauseAction)
            onActionClickedListenerValue?.onActionClicked(playPauseAction)
        }
    }

    /**
     * Set default seek increment if [PlaybackSeekDataProvider] is null.
     * @param ratio float value between 0(inclusive) and 1(inclusive).
     */
    fun updateDefaultSeekIncrement(ratio: Float) {
        defaultSeekIncrementValue = ratio
    }

    /**
     * Get default seek increment if [PlaybackSeekDataProvider] is null.
     * @return float value between 0(inclusive) and 1(inclusive).
     */
    val defaultSeekIncrement: Float get() = defaultSeekIncrementValue

    override fun onRowViewAttachedToWindow(vh: PlaybackRowPresenter.ViewHolder) {
        super.onRowViewAttachedToWindow(vh)
        val descriptionPresenter = descriptionPresenterValue
        val descriptionViewHolder = (vh as ViewHolder).descriptionViewHolderValue
        if (descriptionPresenter != null && descriptionViewHolder != null) {
            descriptionPresenter.onViewAttachedToWindow(descriptionViewHolder)
        }
    }

    override fun onRowViewDetachedFromWindow(vh: PlaybackRowPresenter.ViewHolder) {
        super.onRowViewDetachedFromWindow(vh)
        val descriptionPresenter = descriptionPresenterValue
        val descriptionViewHolder = (vh as ViewHolder).descriptionViewHolderValue
        if (descriptionPresenter != null && descriptionViewHolder != null) {
            descriptionPresenter.onViewDetachedFromWindow(descriptionViewHolder)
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
                    R.attr.playerProgressPrimaryColor,
                    outValue,
                    true
                )
            ) {
                return context.resources.getColor(outValue.resourceId)
            }
            return context.resources.getColor(R.color.player_progress_default)
        }

        private fun getDefaultSecondaryProgressColor(context: Context): Int {
            val outValue = TypedValue()
            if (context.theme.resolveAttribute(
                    R.attr.playerProgressSecondaryColor,
                    outValue,
                    true
                )
            ) {
                return context.resources.getColor(outValue.resourceId)
            }
            return context.resources.getColor(
                R.color.player_progress_secondary_default
            )
        }
    }
}
