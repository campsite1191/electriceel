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

package com.campsite1191.cove.playback.ui.playerglue.framedrops

import android.content.Context
import android.graphics.drawable.Drawable
import android.text.TextUtils
import android.util.Log
import android.view.KeyEvent
import android.view.View
import androidx.annotation.CallSuper
import com.campsite1191.cove.playback.ui.glue.Action
import com.campsite1191.cove.playback.ui.glue.OnActionClickedListener
import com.campsite1191.cove.playback.ui.glue.PlaybackControlsRow
import com.campsite1191.cove.playback.ui.glue.PlaybackGlue
import com.campsite1191.cove.playback.ui.glue.PlaybackGlueHost
import com.campsite1191.cove.playback.ui.glue.PlaybackRowPresenter
import com.campsite1191.cove.playback.ui.glue.PlayerAdapter

/**
 * A base abstract class for managing a [PlaybackControlsRow] being displayed in
 * [PlaybackGlueHost]. It supports standard playback control actions play/pause and
 * skip next/previous. This helper class is a glue layer that manages interaction between the
 * leanback UI components [PlaybackControlsRow] [PlaybackRowPresenter]
 * and a functional [PlayerAdapter] which represents the underlying
 * media player.
 *
 * The app must pass a [PlayerAdapter] in constructor for a specific
 * implementation e.g. a [MediaPlayerAdapter].
 *
 * The glue has two action bars: primary action bars and secondary action bars. Apps
 * can provide additional actions by overriding [onCreatePrimaryActions] and / or
 * [onCreateSecondaryActions] and respond to actions by overriding
 * [onActionClicked].
 *
 * The subclass is responsible for implementing the "repeat mode" in
 * [onPlayCompleted].
 *
 * @param T Type of [PlayerAdapter] passed in constructor.
 */
abstract class PlaybackBaseControlGlue<T : PlayerAdapter>(
    context: Context,
    impl: T
) : PlaybackGlue(context),
    OnActionClickedListener,
    View.OnKeyListener {

    // The m-prefixed fields are read directly by Java subclasses (e.g. PlaybackTransportControlGlue),
    // so they stay with their original names.

    val playerAdapterValue: T = impl

    /**
     * Kotlin-friendly alias of [mPlayerAdapter]: a field (not a getter) so the
     * [getPlayerAdapter] method stays callable from Kotlin subclasses too.
     */
    val playerAdapter: T = playerAdapterValue

    var controlsRowValue: PlaybackControlsRow? = null

    var controlsRowPresenter: PlaybackRowPresenter? = null

    var playPauseActionValue: PlaybackControlsRow.PlayPauseAction? = null

    var isPlayingValue: Boolean = false

    var fadeWhenPlaying: Boolean = true

    var bodyValue: CharSequence? = null

    var subtitleValue: CharSequence? = null

    var titleValue: CharSequence? = null

    var coverValue: Drawable? = null

    var playerCallbackValue: PlaybackGlueHost.PlayerCallback? = null

    var buffering: Boolean = false

    var videoWidth: Int = 0

    var videoHeight: Int = 0

    var errorSet: Boolean = false

    var errorCodeValue: Int = 0

    var errorMessageValue: String? = null

    var isControlsVisibleValue: Boolean = false

    val adapterCallback: PlayerAdapter.Callback = object : PlayerAdapter.Callback() {

        override fun onPlayStateChanged(wrapper: PlayerAdapter) {
            if (DEBUG) Log.v(TAG, "onPlayStateChanged")
            this@PlaybackBaseControlGlue.onPlayStateChanged()
        }

        override fun onCurrentPositionChanged(wrapper: PlayerAdapter) {
            if (DEBUG) Log.v(TAG, "onCurrentPositionChanged")
            this@PlaybackBaseControlGlue.onUpdateProgress()
        }

        override fun onBufferedPositionChanged(wrapper: PlayerAdapter) {
            if (DEBUG) Log.v(TAG, "onBufferedPositionChanged")
            this@PlaybackBaseControlGlue.onUpdateBufferedProgress()
        }

        override fun onDurationChanged(wrapper: PlayerAdapter) {
            if (DEBUG) Log.v(TAG, "onDurationChanged")
            this@PlaybackBaseControlGlue.onUpdateDuration()
        }

        override fun onPlayCompleted(wrapper: PlayerAdapter) {
            if (DEBUG) Log.v(TAG, "onPlayCompleted")
            this@PlaybackBaseControlGlue.onPlayCompleted()
        }

        override fun onPreparedStateChanged(wrapper: PlayerAdapter) {
            if (DEBUG) Log.v(TAG, "onPreparedStateChanged")
            this@PlaybackBaseControlGlue.onPreparedStateChanged()
        }

        override fun onVideoSizeChanged(wrapper: PlayerAdapter, width: Int, height: Int) {
            videoWidth = width
            videoHeight = height
            playerCallbackValue?.onVideoSizeChanged(width, height)
        }

        override fun onError(wrapper: PlayerAdapter, errorCode: Int, errorMessage: String?) {
            errorSet = true
            errorCodeValue = errorCode
            errorMessageValue = errorMessage
            playerCallbackValue?.onError(errorCode, errorMessage)
        }

        override fun onBufferingStateChanged(wrapper: PlayerAdapter, start: Boolean) {
            buffering = start
            playerCallbackValue?.onBufferingStateChanged(start)
        }

        override fun onMetadataChanged(wrapper: PlayerAdapter) {
            this@PlaybackBaseControlGlue.onMetadataChanged()
        }
    }

    init {
        playerAdapterValue.updateCallback(adapterCallback)
    }

    // Keeping a parameter (vararg) gives this a different signature than the playerAdapter
    // field's accessor, so Kotlin callers can still call it; Java callers pass no arguments.
    fun getPlayerAdapter(vararg unused: Any?): T = playerAdapterValue

    open val controlsRowProp: PlaybackControlsRow get() = requireNotNull(controlsRowValue)

    override fun onAttachedToHost(host: PlaybackGlueHost) {
        super.onAttachedToHost(host)
        host.updateOnKeyInterceptListener(this)
        host.updateOnActionClickedListener(this)
        onCreateDefaultControlsRow()
        onCreateDefaultRowPresenter()
        host.updatePlaybackRowPresenter(playbackRowPresenter)
        host.updatePlaybackRow(controlsRowProp)

        playerCallbackValue = host.playerCallback
        onAttachHostCallback()
        playerAdapterValue.onAttachedToHost(host)
    }

    protected open fun onAttachHostCallback() {
        val playerCallback = playerCallbackValue ?: return
        if (videoWidth != 0 && videoHeight != 0) {
            playerCallback.onVideoSizeChanged(videoWidth, videoHeight)
        }
        if (errorSet) {
            playerCallback.onError(errorCodeValue, errorMessageValue)
        }
        playerCallback.onBufferingStateChanged(buffering)
    }

    protected open fun onDetachHostCallback() {
        errorSet = false
        errorCodeValue = 0
        errorMessageValue = null
        playerCallbackValue?.onBufferingStateChanged(false)
    }

    override fun onHostStart() {
        playerAdapterValue.updateProgressUpdatingEnabled(true)
    }

    override fun onHostStop() {
        playerAdapterValue.updateProgressUpdatingEnabled(false)
    }

    override fun onDetachedFromHost() {
        onDetachHostCallback()
        playerCallbackValue = null
        playerAdapterValue.onDetachedFromHost()
        playerAdapterValue.updateProgressUpdatingEnabled(false)
        super.onDetachedFromHost()
    }

    protected open fun onCreateDefaultControlsRow() {
        if (controlsRowValue == null) {
            applyControlsRow(PlaybackControlsRow(this))
        }
    }

    protected open fun onCreateDefaultRowPresenter() {
        if (controlsRowPresenter == null) {
            updatePlaybackRowPresenter(onCreateRowPresenter())
        }
    }

    protected abstract fun onCreateRowPresenter(): PlaybackRowPresenter

    /**
     * Sets the controls to auto hide after a timeout when media is playing.
     * @param enable True to enable auto hide after a timeout when media is playing.
     * @see PlaybackGlueHost.setControlsOverlayAutoHideEnabled
     */
    open fun updateControlsOverlayAutoHideEnabled(enable: Boolean) {
        fadeWhenPlaying = enable
        if (!fadeWhenPlaying) {
            host?.updateControlsOverlayAutoHideEnabled(false)
        }
    }

    /**
     * Returns true if the controls auto hides after a timeout when media is playing.
     * @see PlaybackGlueHost.isControlsOverlayAutoHideEnabled
     */
    open fun isControlsOverlayAutoHideEnabled(): Boolean = fadeWhenPlaying

    /**
     * Sets the controls row to be managed by the glue layer. If
     * [PlaybackControlsRow.getPrimaryActionsAdapter] is not provided, a default
     * [MutableList] will be created and initialized in
     * [onCreatePrimaryActions]. If
     * [PlaybackControlsRow.getSecondaryActionsAdapter] is not provided, a default
     * [MutableList] will be created and initialized in
     * [onCreateSecondaryActions].
     * The primary actions and playback state related aspects of the row
     * are updated by the glue.
     */
    open fun applyControlsRow(controlsRow: PlaybackControlsRow) {
        controlsRowValue = controlsRow
        controlsRow.currentPosition = -1L
        controlsRow.duration = -1L
        controlsRow.bufferedPosition = -1L
        if (controlsRow.primaryActionsAdapter == null) {
            val adapter = mutableListOf<Any>()
            onCreatePrimaryActions(adapter)
            controlsRow.primaryActionsAdapter = adapter
        }
        // Add secondary actions
        if (controlsRow.secondaryActionsAdapter == null) {
            val secondaryActions = mutableListOf<Any>()
            onCreateSecondaryActions(secondaryActions)
            controlsRowProp.secondaryActionsAdapter = secondaryActions
        }
        updateControlsRow()
    }

    /**
     * Sets the controls row Presenter to be managed by the glue layer.
     */
    open fun updatePlaybackRowPresenter(presenter: PlaybackRowPresenter?) {
        controlsRowPresenter = presenter
    }

    /**
     * Returns the playback controls row Presenter managed by the glue layer.
     */
    open val playbackRowPresenter: PlaybackRowPresenter? get() = controlsRowPresenter

    /**
     * Handles action clicks.  A subclass may override this add support for additional actions.
     */
    abstract override fun onActionClicked(action: Action)

    /**
     * Handles key events and returns true if handled.  A subclass may override this to provide
     * additional support.
     */
    abstract override fun onKey(v: View?, keyCode: Int, event: KeyEvent): Boolean

    private fun updateControlsRow() {
        onMetadataChanged()
    }

    final override fun isPlaying(): Boolean = playerAdapterValue.isPlaying()

    override fun isPrepared(): Boolean = playerAdapterValue.isPrepared()

    /**
     * Whether a seek to the position is refused (e.g. a rewind past a live stream's start, see PlaybackController#refuseRewind).
     */
    fun interface SeekRefuser {
        fun isSeekRefused(positionMs: Long): Boolean
    }

    private var seekRefuserValue: SeekRefuser? = null

    open fun updateSeekRefuser(seekRefuser: SeekRefuser?) {
        seekRefuserValue = seekRefuser
    }

    override fun play() {
        playerAdapterValue.play()
    }

    override fun pause() {
        playerAdapterValue.pause()
    }

    override fun next() {
        playerAdapterValue.next()
    }

    override fun previous() {
        playerAdapterValue.previous()
    }

    /**
     * May be overridden to add primary actions to the adapter. Default implementation add
     * [PlaybackControlsRow.PlayPauseAction].
     *
     * @param primaryActionsAdapter The adapter to add primary [Action]s.
     */
    protected open fun onCreatePrimaryActions(primaryActionsAdapter: MutableList<Any>) {
    }

    /**
     * May be overridden to add secondary actions to the adapter.
     *
     * @param secondaryActionsAdapter The adapter you need to add the [Action]s to.
     */
    protected open fun onCreateSecondaryActions(secondaryActionsAdapter: MutableList<Any>) {
    }

    // MOD: fix frame drops: don't update progress too often

    protected open fun onUpdateControlsVisibility() {
        if (isControlsVisibleValue) {
            updateProgress()
            updateBufferedProgress()
        }
    }

    open fun updateControlsVisibility(show: Boolean) {
        isControlsVisibleValue = show
        onUpdateControlsVisibility()
    }

    open fun isControlsVisible(): Boolean = isControlsVisibleValue

    @CallSuper
    protected open fun onUpdateProgress() {
        if (isControlsVisibleValue) {
            updateProgress()
        }
    }

    private fun updateProgress() {
        controlsRowValue?.currentPosition = if (playerAdapterValue.isPrepared()) currentPosition else -1L
    }

    @CallSuper
    protected open fun onUpdateBufferedProgress() {
        if (isControlsVisibleValue) {
            updateBufferedProgress()
        }
    }

    private fun updateBufferedProgress() {
        controlsRowValue?.bufferedPosition = playerAdapterValue.bufferedPosition
    }

    @CallSuper
    protected open fun onUpdateDuration() {
        controlsRowValue?.duration = if (playerAdapterValue.isPrepared()) playerAdapterValue.duration else -1L
    }

    /**
     * @return The duration of the media item in milliseconds.
     */
    val duration: Long
        get() = playerAdapterValue.duration

    /**
     * @return The current position of the media item in milliseconds.
     */
    open val currentPosition: Long get() = playerAdapterValue.currentPosition

    /**
     * @return The current buffered position of the media item in milliseconds.
     */
    val bufferedPosition: Long get() = playerAdapterValue.bufferedPosition

    /**
     * Sets the drawable representing cover image. The drawable will be rendered by default
     * description presenter in
     * [PlaybackTransportRowPresenter.setDescriptionPresenter].
     * @param cover The drawable representing cover image.
     */
    open fun updateArt(cover: Drawable?) {
        if (coverValue === cover) {
            return
        }
        coverValue = cover
        controlsRowValue?.imageDrawable = coverValue
        host?.notifyPlaybackRowChanged()
    }

    /**
     * @return The drawable representing cover image.
     */
    open val art: Drawable?
        get() = coverValue

    /**
     * Sets the media body (located under subtitle). The body will be rendered by default description presenter
     * [PlaybackTransportRowPresenter.setDescriptionPresenter].
     * @param body Body to set.
     */
    open fun updateBody(body: CharSequence?) {
        if (TextUtils.equals(body, bodyValue)) {
            return
        }
        bodyValue = body
        host?.notifyPlaybackRowChanged()
    }

    /**
     * Return The media body (located under subtitle).
     */
    open val body: CharSequence?
        get() = bodyValue

    /**
     * Sets the media subtitle. The subtitle will be rendered by default description presenter
     * [PlaybackTransportRowPresenter.setDescriptionPresenter].
     * @param subtitle Subtitle to set.
     */
    open fun updateSubtitle(subtitle: CharSequence?) {
        if (TextUtils.equals(subtitle, subtitleValue)) {
            return
        }
        subtitleValue = subtitle
        host?.notifyPlaybackRowChanged()
    }

    /**
     * Return The media subtitle.
     */
    open val subtitle: CharSequence?
        get() = subtitleValue

    /**
     * Sets the media title. The title will be rendered by default description presenter
     * [PlaybackTransportRowPresenter.setDescriptionPresenter].
     */
    open fun updateTitle(title: CharSequence?) {
        if (TextUtils.equals(title, titleValue)) {
            return
        }
        titleValue = title
        host?.notifyPlaybackRowChanged()
    }

    /**
     * Returns the title of the media item.
     */
    open val title: CharSequence?
        get() = titleValue

    /**
     * Event when metadata changed
     */
    protected open fun onMetadataChanged() {
        val controlsRow = controlsRowValue ?: return

        if (DEBUG) Log.v(TAG, "updateRowMetadata")

        controlsRow.imageDrawable = art
        controlsRow.duration = duration
        controlsRow.currentPosition = currentPosition

        host?.notifyPlaybackRowChanged()
    }

    /**
     * Event when play state changed.
     */
    @CallSuper
    protected open fun onPlayStateChanged() {
        playerCallbacksValue?.forEach { it.onPlayStateChanged(this) }
    }

    /**
     * Event when play finishes, subclass may handling repeat mode here.
     */
    @CallSuper
    protected open fun onPlayCompleted() {
        playerCallbacksValue?.forEach { it.onPlayCompleted(this) }
    }

    /**
     * Event when ready state for play changes.
     */
    @CallSuper
    protected open fun onPreparedStateChanged() {
        onUpdateDuration()
        playerCallbacksValue?.forEach { it.onPreparedStateChanged(this) }
    }

    /**
     * Seek media to a new position.
     * @param position New position.
     */
    fun seekTo(position: Long) {
        val seekRefuser = seekRefuserValue
        if (seekRefuser != null && seekRefuser.isSeekRefused(position)) {
            return
        }

        playerAdapterValue.seekTo(position)
    }

    /**
     * Returns a bitmask of actions supported by the media player.
     */
    open val supportedActions: Long get() = playerAdapterValue.supportedActions

    companion object {
        /**
         * The adapter key for the first custom control on the left side
         * of the predefined primary controls.
         */
        const val ACTION_CUSTOM_LEFT_FIRST = 0x1

        /**
         * The adapter key for the skip to previous control.
         */
        const val ACTION_SKIP_TO_PREVIOUS = 0x10

        /**
         * The adapter key for the rewind control.
         */
        const val ACTION_REWIND = 0x20

        /**
         * The adapter key for the play/pause control.
         */
        const val ACTION_PLAY_PAUSE = 0x40

        /**
         * The adapter key for the fast forward control.
         */
        const val ACTION_FAST_FORWARD = 0x80

        /**
         * The adapter key for the skip to next control.
         */
        const val ACTION_SKIP_TO_NEXT = 0x100

        /**
         * The adapter key for the repeat control.
         */
        const val ACTION_REPEAT = 0x200

        /**
         * The adapter key for the shuffle control.
         */
        const val ACTION_SHUFFLE = 0x400

        /**
         * The adapter key for the first custom control on the right side
         * of the predefined primary controls.
         */
        const val ACTION_CUSTOM_RIGHT_FIRST = 0x1000

        private const val TAG = "PlaybackTransportGlue"
        private const val DEBUG = false

        // Companion extension properties keep Kotlin property syntax working in subclasses
        // (even across the Java glue), while the Java-style getters stay callable/overridable.
        val PlaybackBaseControlGlue<*>.currentPosition: Long
            get() = currentPosition

        val PlaybackBaseControlGlue<*>.controlsRow: PlaybackControlsRow
            get() = controlsRowProp
    }
}
