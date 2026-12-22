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

import com.campsite1191.cove.di.PlayerDataEntryPoint

import android.content.Context
import android.graphics.drawable.Drawable
import android.text.TextUtils
import android.util.Log
import android.view.KeyEvent
import android.view.View
import androidx.annotation.CallSuper
import androidx.leanback.media.MediaPlayerAdapter
import androidx.leanback.media.PlaybackGlue
import androidx.leanback.media.PlaybackGlueHost
import androidx.leanback.media.PlayerAdapter
import androidx.leanback.widget.Action
import androidx.leanback.widget.ArrayObjectAdapter
import androidx.leanback.widget.OnActionClickedListener
import androidx.leanback.widget.PlaybackControlsRow
import androidx.leanback.widget.PlaybackRowPresenter
import androidx.leanback.widget.PlaybackTransportRowPresenter
import androidx.leanback.widget.Presenter
import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.playback.ui.playerglue.tooltips.ControlButtonPresenterSelector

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
) : PlaybackGlue(context), OnActionClickedListener, View.OnKeyListener {

    // The m-prefixed fields are read directly by Java subclasses (e.g. PlaybackTransportControlGlue),
    // so they stay @JvmField with their original names.

    @JvmField
    val mPlayerAdapter: T = impl

    /**
     * Kotlin-friendly alias of [mPlayerAdapter]: a field (not a getter) so the
     * [getPlayerAdapter] method stays callable from Kotlin subclasses too.
     */
    @JvmField
    val playerAdapter: T = mPlayerAdapter

    @JvmField
    var mControlsRow: PlaybackControlsRow? = null

    @JvmField
    var mControlsRowPresenter: PlaybackRowPresenter? = null

    @JvmField
    var mPlayPauseAction: PlaybackControlsRow.PlayPauseAction? = null

    @JvmField
    var mIsPlaying: Boolean = false

    @JvmField
    var mFadeWhenPlaying: Boolean = true

    @JvmField
    var mBody: CharSequence? = null

    @JvmField
    var mSubtitle: CharSequence? = null

    @JvmField
    var mTitle: CharSequence? = null

    @JvmField
    var mCover: Drawable? = null

    @JvmField
    var mPlayerCallback: PlaybackGlueHost.PlayerCallback? = null

    @JvmField
    var mBuffering: Boolean = false

    @JvmField
    var mVideoWidth: Int = 0

    @JvmField
    var mVideoHeight: Int = 0

    @JvmField
    var mErrorSet: Boolean = false

    @JvmField
    var mErrorCode: Int = 0

    @JvmField
    var mErrorMessage: String? = null

    @JvmField
    var mIsControlsVisible: Boolean = false

    @JvmField
    val mAdapterCallback: PlayerAdapter.Callback = object : PlayerAdapter.Callback() {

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
            mVideoWidth = width
            mVideoHeight = height
            mPlayerCallback?.onVideoSizeChanged(width, height)
        }

        override fun onError(wrapper: PlayerAdapter, errorCode: Int, errorMessage: String?) {
            mErrorSet = true
            mErrorCode = errorCode
            mErrorMessage = errorMessage
            mPlayerCallback?.onError(errorCode, errorMessage)
        }

        override fun onBufferingStateChanged(wrapper: PlayerAdapter, start: Boolean) {
            mBuffering = start
            mPlayerCallback?.onBufferingStateChanged(start)
        }

        override fun onMetadataChanged(wrapper: PlayerAdapter) {
            this@PlaybackBaseControlGlue.onMetadataChanged()
        }
    }

    init {
        mPlayerAdapter.setCallback(mAdapterCallback)
    }

    // Keeping a parameter (vararg) gives this a different signature than the playerAdapter
    // field's accessor, so Kotlin callers can still call it; Java callers pass no arguments.
    fun getPlayerAdapter(vararg unused: Any?): T = mPlayerAdapter

    open fun getControlsRow(): PlaybackControlsRow = mControlsRow!!

    override fun onAttachedToHost(host: PlaybackGlueHost) {
        super.onAttachedToHost(host)
        host.setOnKeyInterceptListener(this)
        host.setOnActionClickedListener(this)
        onCreateDefaultControlsRow()
        onCreateDefaultRowPresenter()
        host.setPlaybackRowPresenter(getPlaybackRowPresenter())
        host.setPlaybackRow(getControlsRow())

        mPlayerCallback = host.playerCallback
        onAttachHostCallback()
        mPlayerAdapter.onAttachedToHost(host)
    }

    protected open fun onAttachHostCallback() {
        val playerCallback = mPlayerCallback ?: return
        if (mVideoWidth != 0 && mVideoHeight != 0) {
            playerCallback.onVideoSizeChanged(mVideoWidth, mVideoHeight)
        }
        if (mErrorSet) {
            playerCallback.onError(mErrorCode, mErrorMessage)
        }
        playerCallback.onBufferingStateChanged(mBuffering)
    }

    protected open fun onDetachHostCallback() {
        mErrorSet = false
        mErrorCode = 0
        mErrorMessage = null
        mPlayerCallback?.onBufferingStateChanged(false)
    }

    override fun onHostStart() {
        mPlayerAdapter.setProgressUpdatingEnabled(true)
    }

    override fun onHostStop() {
        mPlayerAdapter.setProgressUpdatingEnabled(false)
    }

    override fun onDetachedFromHost() {
        onDetachHostCallback()
        mPlayerCallback = null
        mPlayerAdapter.onDetachedFromHost()
        mPlayerAdapter.setProgressUpdatingEnabled(false)
        super.onDetachedFromHost()
    }

    protected open fun onCreateDefaultControlsRow() {
        if (mControlsRow == null) {
            setControlsRow(PlaybackControlsRow(this))
        }
    }

    protected open fun onCreateDefaultRowPresenter() {
        if (mControlsRowPresenter == null) {
            setPlaybackRowPresenter(onCreateRowPresenter())
        }
    }

    protected abstract fun onCreateRowPresenter(): PlaybackRowPresenter

    /**
     * Sets the controls to auto hide after a timeout when media is playing.
     * @param enable True to enable auto hide after a timeout when media is playing.
     * @see PlaybackGlueHost.setControlsOverlayAutoHideEnabled
     */
    open fun setControlsOverlayAutoHideEnabled(enable: Boolean) {
        mFadeWhenPlaying = enable
        if (!mFadeWhenPlaying) {
            host?.setControlsOverlayAutoHideEnabled(false)
        }
    }

    /**
     * Returns true if the controls auto hides after a timeout when media is playing.
     * @see PlaybackGlueHost.isControlsOverlayAutoHideEnabled
     */
    open fun isControlsOverlayAutoHideEnabled(): Boolean {
        return mFadeWhenPlaying
    }

    /**
     * Presenter selector of the primary and secondary control buttons.
     */
    protected open fun onCreateControlButtonPresenterSelector(): ControlButtonPresenterSelector {
        return ControlButtonPresenterSelector(PlayerDataEntryPoint.from(context).isTooltipsEnabled)
    }

    /**
     * Sets the controls row to be managed by the glue layer. If
     * [PlaybackControlsRow.getPrimaryActionsAdapter] is not provided, a default
     * [ArrayObjectAdapter] will be created and initialized in
     * [onCreatePrimaryActions]. If
     * [PlaybackControlsRow.getSecondaryActionsAdapter] is not provided, a default
     * [ArrayObjectAdapter] will be created and initialized in
     * [onCreateSecondaryActions].
     * The primary actions and playback state related aspects of the row
     * are updated by the glue.
     */
    open fun setControlsRow(controlsRow: PlaybackControlsRow) {
        mControlsRow = controlsRow
        controlsRow.currentPosition = -1L
        controlsRow.duration = -1L
        controlsRow.bufferedPosition = -1L
        if (controlsRow.primaryActionsAdapter == null) {
            val adapter = ArrayObjectAdapter(onCreateControlButtonPresenterSelector())
            onCreatePrimaryActions(adapter)
            controlsRow.primaryActionsAdapter = adapter
        }
        // Add secondary actions
        if (controlsRow.secondaryActionsAdapter == null) {
            val secondaryActions = ArrayObjectAdapter(onCreateControlButtonPresenterSelector())
            onCreateSecondaryActions(secondaryActions)
            getControlsRow().secondaryActionsAdapter = secondaryActions
        }
        updateControlsRow()
    }

    /**
     * Sets the controls row Presenter to be managed by the glue layer.
     */
    open fun setPlaybackRowPresenter(presenter: PlaybackRowPresenter?) {
        mControlsRowPresenter = presenter
    }

    /**
     * Returns the playback controls row Presenter managed by the glue layer.
     */
    open fun getPlaybackRowPresenter(): PlaybackRowPresenter? {
        return mControlsRowPresenter
    }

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

    final override fun isPlaying(): Boolean {
        return mPlayerAdapter.isPlaying
    }

    override fun isPrepared(): Boolean {
        return mPlayerAdapter.isPrepared
    }

    /**
     * Whether a seek to the position is refused (e.g. a rewind past a live stream's start, see PlaybackFragment#refuseRewind).
     */
    fun interface SeekRefuser {
        fun isSeekRefused(positionMs: Long): Boolean
    }

    private var mSeekRefuser: SeekRefuser? = null

    open fun setSeekRefuser(seekRefuser: SeekRefuser?) {
        mSeekRefuser = seekRefuser
    }

    override fun play() {
        mPlayerAdapter.play()
    }

    override fun pause() {
        mPlayerAdapter.pause()
    }

    override fun next() {
        mPlayerAdapter.next()
    }

    override fun previous() {
        mPlayerAdapter.previous()
    }

    /**
     * May be overridden to add primary actions to the adapter. Default implementation add
     * [PlaybackControlsRow.PlayPauseAction].
     *
     * @param primaryActionsAdapter The adapter to add primary [Action]s.
     */
    protected open fun onCreatePrimaryActions(primaryActionsAdapter: ArrayObjectAdapter) {
    }

    /**
     * May be overridden to add secondary actions to the adapter.
     *
     * @param secondaryActionsAdapter The adapter you need to add the [Action]s to.
     */
    protected open fun onCreateSecondaryActions(secondaryActionsAdapter: ArrayObjectAdapter) {
    }

    // MOD: fix frame drops: don't update progress too often

    protected open fun onUpdateControlsVisibility() {
        if (mIsControlsVisible) {
            updateProgress()
            updateBufferedProgress()
        }
    }

    open fun setControlsVisibility(show: Boolean) {
        mIsControlsVisible = show
        onUpdateControlsVisibility()
    }

    open fun isControlsVisible(): Boolean {
        return mIsControlsVisible
    }

    @CallSuper
    protected open fun onUpdateProgress() {
        if (mIsControlsVisible) {
            updateProgress()
        }
    }

    private fun updateProgress() {
        mControlsRow?.setCurrentPosition(
            if (mPlayerAdapter.isPrepared) getCurrentPosition() else -1L
        )
    }

    @CallSuper
    protected open fun onUpdateBufferedProgress() {
        if (mIsControlsVisible) {
            updateBufferedProgress()
        }
    }

    private fun updateBufferedProgress() {
        mControlsRow?.setBufferedPosition(mPlayerAdapter.bufferedPosition)
    }

    @CallSuper
    protected open fun onUpdateDuration() {
        mControlsRow?.setDuration(
            if (mPlayerAdapter.isPrepared) mPlayerAdapter.duration else -1L
        )
    }

    /**
     * @return The duration of the media item in milliseconds.
     */
    val duration: Long
        get() = mPlayerAdapter.duration

    /**
     * @return The current position of the media item in milliseconds.
     */
    open fun getCurrentPosition(): Long {
        return mPlayerAdapter.currentPosition
    }

    /**
     * @return The current buffered position of the media item in milliseconds.
     */
    fun getBufferedPosition(): Long {
        return mPlayerAdapter.bufferedPosition
    }

    /**
     * Sets the drawable representing cover image. The drawable will be rendered by default
     * description presenter in
     * [PlaybackTransportRowPresenter.setDescriptionPresenter].
     * @param cover The drawable representing cover image.
     */
    open fun setArt(cover: Drawable?) {
        if (mCover === cover) {
            return
        }
        mCover = cover
        mControlsRow?.setImageDrawable(mCover)
        host?.notifyPlaybackRowChanged()
    }

    /**
     * @return The drawable representing cover image.
     */
    open val art: Drawable?
        get() = mCover

    /**
     * Sets the media body (located under subtitle). The body will be rendered by default description presenter
     * [PlaybackTransportRowPresenter.setDescriptionPresenter].
     * @param body Body to set.
     */
    open fun setBody(body: CharSequence?) {
        if (TextUtils.equals(body, mBody)) {
            return
        }
        mBody = body
        host?.notifyPlaybackRowChanged()
    }

    /**
     * Return The media body (located under subtitle).
     */
    open val body: CharSequence?
        get() = mBody

    /**
     * Sets the media subtitle. The subtitle will be rendered by default description presenter
     * [PlaybackTransportRowPresenter.setDescriptionPresenter].
     * @param subtitle Subtitle to set.
     */
    open fun setSubtitle(subtitle: CharSequence?) {
        if (TextUtils.equals(subtitle, mSubtitle)) {
            return
        }
        mSubtitle = subtitle
        host?.notifyPlaybackRowChanged()
    }

    /**
     * Return The media subtitle.
     */
    open val subtitle: CharSequence?
        get() = mSubtitle

    /**
     * Sets the media title. The title will be rendered by default description presenter
     * [PlaybackTransportRowPresenter.setDescriptionPresenter].
     */
    open fun setTitle(title: CharSequence?) {
        if (TextUtils.equals(title, mTitle)) {
            return
        }
        mTitle = title
        host?.notifyPlaybackRowChanged()
    }

    /**
     * Returns the title of the media item.
     */
    open val title: CharSequence?
        get() = mTitle

    /**
     * Event when metadata changed
     */
    protected open fun onMetadataChanged() {
        val controlsRow = mControlsRow ?: return

        if (DEBUG) Log.v(TAG, "updateRowMetadata")

        controlsRow.setImageDrawable(art)
        controlsRow.duration = duration
        controlsRow.currentPosition = getCurrentPosition()

        host?.notifyPlaybackRowChanged()
    }

    /**
     * Event when play state changed.
     */
    @CallSuper
    protected open fun onPlayStateChanged() {
        getPlayerCallbacks()?.forEach { it.onPlayStateChanged(this) }
    }

    /**
     * Event when play finishes, subclass may handling repeat mode here.
     */
    @CallSuper
    protected open fun onPlayCompleted() {
        getPlayerCallbacks()?.forEach { it.onPlayCompleted(this) }
    }

    /**
     * Event when ready state for play changes.
     */
    @CallSuper
    protected open fun onPreparedStateChanged() {
        onUpdateDuration()
        getPlayerCallbacks()?.forEach { it.onPreparedStateChanged(this) }
    }

    /**
     * Seek media to a new position.
     * @param position New position.
     */
    fun seekTo(position: Long) {
        val seekRefuser = mSeekRefuser
        if (seekRefuser != null && seekRefuser.isSeekRefused(position)) {
            return
        }

        mPlayerAdapter.seekTo(position)
    }

    /**
     * Returns a bitmask of actions supported by the media player.
     */
    open fun getSupportedActions(): Long {
        return mPlayerAdapter.supportedActions
    }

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
            get() = getCurrentPosition()

        val PlaybackBaseControlGlue<*>.controlsRow: PlaybackControlsRow
            get() = getControlsRow()

        @JvmStatic
        protected fun notifyItemChanged(adapter: ArrayObjectAdapter, obj: Any?) {
            val index = adapter.indexOf(obj)
            if (index >= 0) {
                adapter.notifyArrayItemRangeChanged(index, 1)
            }
        }
    }
}
