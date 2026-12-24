package com.campsite1191.cove.playback.ui.glue

import android.content.Context
import android.graphics.drawable.Drawable
import android.view.KeyEvent
import com.campsite1191.cove.R

/**
 * The actions row of the player: the row's item, image, progress and its primary and
 * secondary action adapters.
 */
class PlaybackControlsRow(val item: Any? = null) {
    /**
     * Listener for progress or duration change.
     */
    open class OnPlaybackProgressCallback {
        open fun onCurrentPositionChanged(row: PlaybackControlsRow, currentTimeMs: Long) {
        }

        open fun onDurationChanged(row: PlaybackControlsRow, totalTime: Long) {
        }

        open fun onBufferedPositionChanged(row: PlaybackControlsRow, bufferedProgressMs: Long) {
        }
    }

    /**
     * Base class for an action with several states, such as play/pause.
     */
    open class MultiAction(id: Int) : Action(id) {
        private var mDrawables: Array<Drawable?>? = null
        private var mLabels: Array<String?>? = null
        private var mSecondaryLabels: Array<String?>? = null

        var index: Int = 0
            set(value) {
                field = value
                mDrawables?.let { icon = it.getOrNull(value) }
                mLabels?.let { label1 = it.getOrNull(value) }
                mSecondaryLabels?.let { label2 = it.getOrNull(value) }
            }

        fun setDrawables(drawables: Array<Drawable?>) {
            mDrawables = drawables
            index = 0
        }

        fun setLabels(labels: Array<String?>) {
            mLabels = labels
            index = 0
        }

        fun setSecondaryLabels(labels: Array<String?>) {
            mSecondaryLabels = labels
            index = 0
        }

        fun getDrawable(index: Int): Drawable? = mDrawables?.getOrNull(index)

        fun getLabel(index: Int): String? = mLabels?.getOrNull(index)

        fun getSecondaryLabel(index: Int): String? = mSecondaryLabels?.getOrNull(index)
    }

    /**
     * The play/pause action.
     */
    class PlayPauseAction : MultiAction(R.id.action_play_pause) {
        init {
            index = INDEX_PLAY
            addKeyCode(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            addKeyCode(KeyEvent.KEYCODE_MEDIA_PLAY)
            addKeyCode(KeyEvent.KEYCODE_MEDIA_PAUSE)
        }

        companion object {
            const val INDEX_PLAY = 0
            const val INDEX_PAUSE = 1
        }
    }

    /** The fast forward action. */
    class FastForwardAction : MultiAction(R.id.action_fast_forward) {
        init {
            addKeyCode(KeyEvent.KEYCODE_MEDIA_FAST_FORWARD)
        }
    }

    /** The rewind action. */
    class RewindAction : MultiAction(R.id.action_rewind) {
        init {
            addKeyCode(KeyEvent.KEYCODE_MEDIA_REWIND)
        }
    }

    /** The skip next action. */
    class SkipNextAction(context: Context) : Action(R.id.action_skip_next) {
        init {
            label1 = context.getString(com.campsite1191.cove.R.string.lb_playback_controls_skip_next)
            addKeyCode(KeyEvent.KEYCODE_MEDIA_NEXT)
        }
    }

    /** The skip previous action. */
    class SkipPreviousAction(context: Context) : Action(R.id.action_skip_previous) {
        init {
            label1 = context.getString(com.campsite1191.cove.R.string.lb_playback_controls_skip_previous)
            addKeyCode(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        }
    }

    var imageDrawable: Drawable? = null
    var primaryActionsAdapter: ArrayObjectAdapter? = null
    var secondaryActionsAdapter: ArrayObjectAdapter? = null

    var duration: Long = 0
        set(value) {
            if (field != value) {
                field = value
                listener?.onDurationChanged(this, value)
            }
        }

    var currentPosition: Long = 0
        set(value) {
            if (field != value) {
                field = value
                listener?.onCurrentPositionChanged(this, value)
            }
        }

    var bufferedPosition: Long = 0
        set(value) {
            if (field != value) {
                field = value
                listener?.onBufferedPositionChanged(this, value)
            }
        }

    private var listener: OnPlaybackProgressCallback? = null

    fun setOnPlaybackProgressChangedListener(listener: OnPlaybackProgressCallback?) {
        this.listener = listener
    }

    fun getActionForKeyCode(adapter: ArrayObjectAdapter?, keyCode: Int): Action? {
        adapter ?: return null
        for (i in 0 until adapter.size()) {
            val action = adapter.get(i) as? Action ?: continue
            if (action.respondsToKeyCode(keyCode)) {
                return action
            }
        }
        return null
    }

    fun getActionForKeyCode(keyCode: Int): Action? = getActionForKeyCode(primaryActionsAdapter, keyCode) ?: getActionForKeyCode(secondaryActionsAdapter, keyCode)
}
