/*
 * Copyright (C) 2016 The Android Open Source Project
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
import android.os.Handler
import android.os.Message
import android.util.Log
import android.view.KeyEvent
import android.view.View
import androidx.leanback.media.MediaPlayerAdapter
import androidx.leanback.media.PlaybackGlueHost
import androidx.leanback.media.PlayerAdapter
import androidx.leanback.widget.AbstractDetailsDescriptionPresenter
import androidx.leanback.widget.Action
import androidx.leanback.widget.ArrayObjectAdapter
import androidx.leanback.widget.PlaybackControlsRow
import androidx.leanback.widget.PlaybackRowPresenter
import androidx.leanback.widget.PlaybackSeekDataProvider
import androidx.leanback.widget.PlaybackSeekUi
import androidx.leanback.widget.PlaybackTransportRowPresenter
import androidx.leanback.widget.RowPresenter
import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.playback.ui.other.Media3PlayerAdapter
import java.lang.ref.WeakReference

/**
 * A helper class for managing a [PlaybackControlsRow] being displayed in
 * [PlaybackGlueHost], it supports standard playback control actions play/pause, and
 * skip next/previous. This helper class is a glue layer in that manages interaction between the
 * leanback UI components [PlaybackControlsRow] [PlaybackTransportRowPresenter]
 * and a functional [PlayerAdapter] which represents the underlying
 * media player.
 *
 * App must pass a [PlayerAdapter] in constructor for a specific
 * implementation e.g. a [MediaPlayerAdapter].
 *
 * The glue has two actions bar: primary actions bar and secondary actions bar. App
 * can provide additional actions by overriding [onCreatePrimaryActions] and / or
 * [onCreateSecondaryActions] and respond to actions by override
 * [onActionClicked].
 *
 * It's also subclass's responsibility to implement the "repeat mode" in
 * [onPlayCompleted].
 *
 * Apps calls [setSeekProvider] to provide seek data. If the
 * [PlaybackGlueHost] is instance of [PlaybackSeekUi], the provider will be passed to
 * PlaybackGlueHost to render thumb bitmaps.
 *
 * @param T Type of [PlayerAdapter] passed in constructor.
 */
open class PlaybackTransportControlGlue<T : PlayerAdapter>(
    context: Context,
    impl: T
) : PlaybackBaseControlGlue<T>(context, impl) {

    private var mSeekProvider: PlaybackSeekDataProvider? = null
    private var mSeekEnabled = false

    private val mGlueWeakReference: WeakReference<PlaybackBaseControlGlue<*>> =
        WeakReference(this)

    private class UpdatePlaybackStateHandler : Handler() {
        override fun handleMessage(msg: Message) {
            if (msg.what == MSG_UPDATE_PLAYBACK_STATE) {
                val glue = (msg.obj as WeakReference<PlaybackTransportControlGlue<*>>).get()
                if (glue != null) {
                    glue.onUpdatePlaybackState()
                }
            }
        }
    }

    override fun setControlsRow(controlsRow: PlaybackControlsRow) {
        super.setControlsRow(controlsRow)
        sHandler.removeMessages(MSG_UPDATE_PLAYBACK_STATE, mGlueWeakReference)
        onUpdatePlaybackState()
    }

    protected override fun onCreatePrimaryActions(primaryActionsAdapter: ArrayObjectAdapter) {
        val playPauseAction = PlaybackControlsRow.PlayPauseAction(context)
        mPlayPauseAction = playPauseAction
        primaryActionsAdapter.add(playPauseAction)
    }

    protected override fun onCreateRowPresenter(): PlaybackRowPresenter {
        val detailsPresenter: AbstractDetailsDescriptionPresenter =
            object : AbstractDetailsDescriptionPresenter() {
                override fun onBindDescription(viewHolder: ViewHolder, obj: Any?) {
                    val glue = obj as PlaybackBaseControlGlue<*>
                    viewHolder.title.text = glue.title
                    viewHolder.subtitle.text = glue.subtitle
                    // MOD: add extra title line
                    viewHolder.body.text = glue.body
                }
            }

        val rowPresenter: PlaybackTransportRowPresenter =
            object : PlaybackTransportRowPresenter() {
                override fun onBindRowViewHolder(vh: RowPresenter.ViewHolder, item: Any?) {
                    super.onBindRowViewHolder(vh, item)
                    vh.setOnKeyListener(this@PlaybackTransportControlGlue)
                }

                override fun onUnbindRowViewHolder(vh: RowPresenter.ViewHolder) {
                    super.onUnbindRowViewHolder(vh)
                    vh.setOnKeyListener(null)
                }
            }
        rowPresenter.setDescriptionPresenter(detailsPresenter)
        return rowPresenter
    }

    override fun onAttachedToHost(host: PlaybackGlueHost) {
        super.onAttachedToHost(host)

        if (host is PlaybackSeekUi) {
            host.setPlaybackSeekUiClient(mPlaybackSeekUiClient)
        }
    }

    override fun onDetachedFromHost() {
        super.onDetachedFromHost()

        val glueHost = host
        if (glueHost is PlaybackSeekUi) {
            glueHost.setPlaybackSeekUiClient(null)
        }
    }

    protected override fun onUpdateProgress() {
        if (!mPlaybackSeekUiClient.mIsSeek) {
            super.onUpdateProgress()
        }
    }

    override fun onActionClicked(action: Action) {
        dispatchAction(action, null)
    }

    override fun onKey(v: View?, keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_BACK,
            KeyEvent.KEYCODE_ESCAPE -> return false
        }

        val controlsRow = mControlsRow!!
        val primaryActionsAdapter = controlsRow.primaryActionsAdapter
        var action = controlsRow.getActionForKeyCode(primaryActionsAdapter, keyCode)
        if (action == null) {
            action = controlsRow.getActionForKeyCode(
                controlsRow.secondaryActionsAdapter,
                keyCode
            )
        }

        if (action != null) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                dispatchAction(action, event)
            }
            return true
        }
        return false
    }

    internal fun onUpdatePlaybackStatusAfterUserAction() {
        updatePlaybackState(mIsPlaying)

        // Sync playback state after a delay
        sHandler.removeMessages(MSG_UPDATE_PLAYBACK_STATE, mGlueWeakReference)
        sHandler.sendMessageDelayed(
            sHandler.obtainMessage(MSG_UPDATE_PLAYBACK_STATE, mGlueWeakReference),
            UPDATE_PLAYBACK_STATE_DELAY_MS.toLong()
        )
    }

    /**
     * Called when the given action is invoked, either by click or keyevent.
     */
    internal fun dispatchAction(action: Action, keyEvent: KeyEvent?): Boolean {
        var handled = false
        if (action is PlaybackControlsRow.PlayPauseAction) {
            val canPlay = keyEvent == null ||
                keyEvent.keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ||
                keyEvent.keyCode == KeyEvent.KEYCODE_MEDIA_PLAY
            val canPause = keyEvent == null ||
                keyEvent.keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ||
                keyEvent.keyCode == KeyEvent.KEYCODE_MEDIA_PAUSE
            //            PLAY_PAUSE    PLAY      PAUSE
            // playing    paused                  paused
            // paused     playing       playing
            // ff/rw      playing       playing   paused
            if (canPause && mIsPlaying) {
                mIsPlaying = false
                pause()
            } else if (canPlay && !mIsPlaying) {
                mIsPlaying = true
                play()
            }
            onUpdatePlaybackStatusAfterUserAction()
            handled = true
        } else if (action is PlaybackControlsRow.SkipNextAction) {
            next()
            handled = true
        } else if (action is PlaybackControlsRow.SkipPreviousAction) {
            previous()
            handled = true
        }
        return handled
    }

    protected override fun onPlayStateChanged() {
        if (DEBUG) Log.v(TAG, "onStateChanged")

        if (sHandler.hasMessages(MSG_UPDATE_PLAYBACK_STATE, mGlueWeakReference)) {
            sHandler.removeMessages(MSG_UPDATE_PLAYBACK_STATE, mGlueWeakReference)
            if (mPlayerAdapter.isPlaying != mIsPlaying) {
                if (DEBUG) Log.v(TAG, "Status expectation mismatch, delaying update")
                sHandler.sendMessageDelayed(
                    sHandler.obtainMessage(MSG_UPDATE_PLAYBACK_STATE, mGlueWeakReference),
                    UPDATE_PLAYBACK_STATE_DELAY_MS.toLong()
                )
            } else {
                if (DEBUG) Log.v(TAG, "Update state matches expectation")
                onUpdatePlaybackState()
            }
        } else {
            onUpdatePlaybackState()
        }

        super.onPlayStateChanged()
    }

    internal fun onUpdatePlaybackState() {
        mIsPlaying = mPlayerAdapter.isPlaying
        updatePlaybackState(mIsPlaying)
    }

    private fun updatePlaybackState(isPlaying: Boolean) {
        if (mControlsRow == null) {
            return
        }

        if (!isPlaying) {
            onUpdateProgress()
            mPlayerAdapter.setProgressUpdatingEnabled(mPlaybackSeekUiClient.mIsSeek)
        } else {
            mPlayerAdapter.setProgressUpdatingEnabled(true)
        }

        if (mFadeWhenPlaying) {
            host?.setControlsOverlayAutoHideEnabled(isPlaying)
        }

        val playPauseAction = mPlayPauseAction
        if (playPauseAction != null) {
            val index = if (!isPlaying) {
                PlaybackControlsRow.PlayPauseAction.INDEX_PLAY
            } else {
                PlaybackControlsRow.PlayPauseAction.INDEX_PAUSE
            }
            if (playPauseAction.index != index) {
                playPauseAction.index = index
                notifyItemChanged(
                    getControlsRow().primaryActionsAdapter as ArrayObjectAdapter,
                    playPauseAction
                )
            }
        }
    }

    private val mPlaybackSeekUiClient: SeekUiClient = SeekUiClient()

    inner class SeekUiClient : PlaybackSeekUi.Client() {
        private var mPausedBeforeSeek = false
        private var mPositionBeforeSeek = 0L
        private var mLastUserPosition = 0L
        internal var mIsSeek = false
        private val mPlayerData: PlayerData = PlayerDataEntryPoint.from(context)

        override fun getPlaybackSeekDataProvider(): PlaybackSeekDataProvider? {
            return mSeekProvider
        }

        override fun isSeekEnabled(): Boolean {
            return mSeekProvider != null || mSeekEnabled
        }

        override fun onSeekStarted() {
            mIsSeek = true
            // The decoder steps through the seeks faster while the gesture lasts (see ScrubbingMode)
            val playerAdapter = mPlayerAdapter
            if (playerAdapter is Media3PlayerAdapter) {
                playerAdapter.setScrubbingEnabled(true)
            }
            mPausedBeforeSeek = !isPlaying()
            mPlayerAdapter.setProgressUpdatingEnabled(true)
            // if we seek thumbnails, we don't need save original position because current
            // position is not changed during seeking.
            // otherwise we will call seekTo() and may need to restore the original position.
            // MOD: the glue's position (a stepped frame may be ahead of the player's)
            mPositionBeforeSeek = if (mSeekProvider == null) getCurrentPosition() else -1
            mLastUserPosition = -1
            if (!mPlayerData.isSeekConfirmPlayEnabled) {
                pause()
            }
        }

        override fun onSeekPositionChanged(pos: Long) {
            if (mSeekProvider == null) {
                seekTo(pos)
            } else {
                mLastUserPosition = pos
            }
            mControlsRow?.setCurrentPosition(pos)
        }

        override fun onSeekFinished(cancelled: Boolean) {
            // Before the seek or the resume below: normal playback from now on
            val playerAdapter = mPlayerAdapter
            if (playerAdapter is Media3PlayerAdapter) {
                playerAdapter.setScrubbingEnabled(false)
            }
            if (!cancelled) {
                if (mLastUserPosition >= 0) {
                    seekTo(mLastUserPosition)
                }
            } else {
                if (mPositionBeforeSeek >= 0) {
                    seekTo(mPositionBeforeSeek)
                }
            }
            mIsSeek = false
            if (!mPausedBeforeSeek) {
                play()
            } else {
                mPlayerAdapter.setProgressUpdatingEnabled(false)
                // we neeed update UI since PlaybackControlRow still saves previous position.
                onUpdateProgress()
            }
        }
    }

    /**
     * Set seek data provider used during user seeking.
     * @param seekProvider Seek data provider used during user seeking.
     */
    fun setSeekProvider(seekProvider: PlaybackSeekDataProvider?) {
        mSeekProvider = seekProvider
    }

    /**
     * Get seek data provider used during user seeking.
     * @return Seek data provider used during user seeking.
     */
    fun getSeekProvider(): PlaybackSeekDataProvider? {
        return mSeekProvider
    }

    /**
     * Enable or disable seek when [getSeekProvider] is null. When true,
     * [PlayerAdapter.seekTo] will be called during user seeking.
     *
     * @param seekEnabled True to enable seek, false otherwise
     */
    fun setSeekEnabled(seekEnabled: Boolean) {
        mSeekEnabled = seekEnabled
    }

    /**
     * @return True if seek is enabled without [PlaybackSeekDataProvider], false otherwise.
     */
    fun isSeekEnabled(): Boolean {
        return mSeekEnabled
    }

    /**
     * MOD: Check seek state to prevent UI auto hide
     */
    fun isSeeking(): Boolean {
        return mPlaybackSeekUiClient.mIsSeek
    }

    private companion object {
        private const val TAG = "PlaybackTransportGlue"
        private const val DEBUG = false

        private const val MSG_UPDATE_PLAYBACK_STATE = 100
        private const val UPDATE_PLAYBACK_STATE_DELAY_MS = 2000

        private val sHandler: Handler = UpdatePlaybackStateHandler()
    }
}
