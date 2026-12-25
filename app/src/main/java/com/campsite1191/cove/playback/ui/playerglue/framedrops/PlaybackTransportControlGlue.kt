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

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.KeyEvent
import android.view.View
import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.di.PlayerDataEntryPoint
import com.campsite1191.cove.playback.ui.glue.AbstractDetailsDescriptionPresenter
import com.campsite1191.cove.playback.ui.glue.Action
import com.campsite1191.cove.playback.ui.glue.PlaybackControlsRow
import com.campsite1191.cove.playback.ui.glue.PlaybackGlueHost
import com.campsite1191.cove.playback.ui.glue.PlaybackRowPresenter
import com.campsite1191.cove.playback.ui.glue.PlaybackSeekDataProvider
import com.campsite1191.cove.playback.ui.glue.PlaybackSeekUi
import com.campsite1191.cove.playback.ui.glue.PlayerAdapter
import com.campsite1191.cove.playback.ui.other.Media3PlayerAdapter
import com.campsite1191.cove.playback.ui.playerglue.tweaks.PlaybackTransportRowPresenter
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
 * If the [PlaybackGlueHost] is a [PlaybackSeekUi], the seek client below is passed to it:
 * that is the bridge PlaybackHostFragment forces. The storyboard preview is not part of
 * it (the Compose transport draws it, see TransportRow).
 *
 * @param T Type of [PlayerAdapter] passed in constructor.
 */
open class PlaybackTransportControlGlue<T : PlayerAdapter>(
    context: Context,
    impl: T
) : PlaybackBaseControlGlue<T>(context, impl) {

    private var seekEnabledValue = false

    private val glueWeakReference: WeakReference<PlaybackBaseControlGlue<*>> =
        WeakReference(this)

    override fun applyControlsRow(controlsRow: PlaybackControlsRow) {
        super.applyControlsRow(controlsRow)
        handler.removeMessages(MSG_UPDATE_PLAYBACK_STATE, glueWeakReference)
        onUpdatePlaybackState()
    }

    protected override fun onCreatePrimaryActions(primaryActionsAdapter: MutableList<Any>) {
        val playPauseAction = PlaybackControlsRow.PlayPauseAction()
        playPauseActionValue = playPauseAction
        primaryActionsAdapter.add(playPauseAction)
    }

    protected override fun onCreateRowPresenter(): PlaybackRowPresenter {
        val detailsPresenter: AbstractDetailsDescriptionPresenter =
            object : AbstractDetailsDescriptionPresenter() {
                override fun onBindDescription(viewHolder: ViewHolder, obj: Any) {
                    val glue = obj as PlaybackBaseControlGlue<*>
                    viewHolder.title.text = glue.title
                    viewHolder.subtitle.text = glue.subtitle
                    // MOD: add extra title line
                    viewHolder.body.text = glue.body
                }
            }

        val rowPresenter: PlaybackTransportRowPresenter =
            object : PlaybackTransportRowPresenter() {
                override fun onBindRowViewHolder(vh: PlaybackRowPresenter.ViewHolder, item: Any) {
                    super.onBindRowViewHolder(vh, item)
                    vh.onKeyListener = this@PlaybackTransportControlGlue
                }

                override fun onUnbindRowViewHolder(vh: PlaybackRowPresenter.ViewHolder) {
                    super.onUnbindRowViewHolder(vh)
                    vh.onKeyListener = null
                }
            }
        rowPresenter.updateDescriptionPresenter(detailsPresenter)
        return rowPresenter
    }

    override fun onAttachedToHost(host: PlaybackGlueHost) {
        super.onAttachedToHost(host)

        if (host is PlaybackSeekUi) {
            host.updatePlaybackSeekUiClient(playbackSeekUiClient)
        }
    }

    override fun onDetachedFromHost() {
        super.onDetachedFromHost()

        val glueHost = host
        if (glueHost is PlaybackSeekUi) {
            glueHost.updatePlaybackSeekUiClient(null)
        }
    }

    protected override fun onUpdateProgress() {
        if (!playbackSeekUiClient.isSeek) {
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

        val controlsRow = requireNotNull(controlsRowValue)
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
        updatePlaybackState(isPlayingValue)

        // Sync playback state after a delay
        handler.removeMessages(MSG_UPDATE_PLAYBACK_STATE, glueWeakReference)
        handler.sendMessageDelayed(
            handler.obtainMessage(MSG_UPDATE_PLAYBACK_STATE, glueWeakReference),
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
            if (canPause && isPlayingValue) {
                isPlayingValue = false
                pause()
            } else if (canPlay && !isPlayingValue) {
                isPlayingValue = true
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

        if (handler.hasMessages(MSG_UPDATE_PLAYBACK_STATE, glueWeakReference)) {
            handler.removeMessages(MSG_UPDATE_PLAYBACK_STATE, glueWeakReference)
            if (playerAdapterValue.isPlaying() != isPlayingValue) {
                if (DEBUG) Log.v(TAG, "Status expectation mismatch, delaying update")
                handler.sendMessageDelayed(
                    handler.obtainMessage(MSG_UPDATE_PLAYBACK_STATE, glueWeakReference),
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
        isPlayingValue = playerAdapterValue.isPlaying()
        updatePlaybackState(isPlayingValue)
    }

    private fun updatePlaybackState(isPlaying: Boolean) {
        if (controlsRowValue == null) {
            return
        }

        if (!isPlaying) {
            onUpdateProgress()
            playerAdapterValue.updateProgressUpdatingEnabled(playbackSeekUiClient.isSeek)
        } else {
            playerAdapterValue.updateProgressUpdatingEnabled(true)
        }

        if (fadeWhenPlaying) {
            host?.updateControlsOverlayAutoHideEnabled(isPlaying)
        }

        val playPauseAction = playPauseActionValue
        if (playPauseAction != null) {
            val index = if (!isPlaying) {
                PlaybackControlsRow.PlayPauseAction.INDEX_PLAY
            } else {
                PlaybackControlsRow.PlayPauseAction.INDEX_PAUSE
            }
            if (playPauseAction.index != index) {
                playPauseAction.index = index
            }
        }
    }

    private val playbackSeekUiClient: SeekUiClient = SeekUiClient()

    inner class SeekUiClient : PlaybackSeekUi.Client() {
        private var pausedBeforeSeek = false
        private var positionBeforeSeek = 0L
        internal var isSeek = false
        private val playerData: PlayerData = PlayerDataEntryPoint.from(context)

        // The bridge PlaybackHostFragment forces: the interface asks for a provider, the
        // storyboard preview is the Compose transport's now, so there is none.
        override val playbackSeekDataProvider: PlaybackSeekDataProvider? get() = null

        override fun isSeekEnabled(): Boolean = seekEnabledValue

        override fun onSeekStarted() {
            isSeek = true
            // The decoder steps through the seeks faster while the gesture lasts (see ScrubbingMode)
            val playerAdapter = playerAdapterValue
            if (playerAdapter is Media3PlayerAdapter) {
                playerAdapter.updateScrubbingEnabled(true)
            }
            pausedBeforeSeek = !isPlaying()
            playerAdapterValue.updateProgressUpdatingEnabled(true)
            // The seek itself moves the player: the original position is kept to restore it on cancel.
            // MOD: the glue's position (a stepped frame may be ahead of the player's)
            positionBeforeSeek = currentPosition
            if (!playerData.isSeekConfirmPlayEnabled) {
                pause()
            }
        }

        override fun onSeekPositionChanged(pos: Long) {
            seekTo(pos)
            controlsRowValue?.currentPosition = pos
        }

        override fun onSeekFinished(cancelled: Boolean) {
            // Before the seek or the resume below: normal playback from now on
            val playerAdapter = playerAdapterValue
            if (playerAdapter is Media3PlayerAdapter) {
                playerAdapter.updateScrubbingEnabled(false)
            }
            if (cancelled && positionBeforeSeek >= 0) {
                seekTo(positionBeforeSeek)
            }
            isSeek = false
            if (!pausedBeforeSeek) {
                play()
            } else {
                playerAdapterValue.updateProgressUpdatingEnabled(false)
                // we neeed update UI since PlaybackControlRow still saves previous position.
                onUpdateProgress()
            }
        }
    }

    /**
     * Enable or disable seek. When true, [PlayerAdapter.seekTo] will be called during user seeking.
     *
     * @param seekEnabled True to enable seek, false otherwise
     */
    fun updateSeekEnabled(seekEnabled: Boolean) {
        seekEnabledValue = seekEnabled
    }

    /**
     * @return True if seek is enabled, false otherwise.
     */
    fun isSeekEnabled(): Boolean = seekEnabledValue

    /**
     * MOD: Check seek state to prevent UI auto hide
     */
    fun isSeeking(): Boolean = playbackSeekUiClient.isSeek

    private companion object {
        private const val TAG = "PlaybackTransportGlue"
        private const val DEBUG = false

        private const val MSG_UPDATE_PLAYBACK_STATE = 100
        private const val UPDATE_PLAYBACK_STATE_DELAY_MS = 2000

        private val handler: Handler = Handler.createAsync(
            Looper.getMainLooper(),
            Handler.Callback { msg ->
                if (msg.what == MSG_UPDATE_PLAYBACK_STATE) {
                    val glue = (msg.obj as WeakReference<PlaybackTransportControlGlue<*>>).get()
                    glue?.onUpdatePlaybackState()
                }
                true
            }
        )
    }
}
