package com.liskovsoft.smartyoutubetv2.tv.ui.playback.mod

import android.os.Bundle
import android.view.InputEvent
import android.view.KeyEvent
import android.view.View
import androidx.leanback.widget.BaseGridView
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.mod.surface.SurfacePlaybackFragment

/**
 *  Every successfully handled event invokes [androidx.leanback.app.PlaybackSupportFragment.tickle] that makes ui to appear.
 *  Fixing that for keys.
 */
open class EventsOverridePlaybackFragment : SurfacePlaybackFragment() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val onTouchInterceptListener = Helpers.getField(this, "mOnTouchInterceptListener")

        if (onTouchInterceptListener != null) {
            Helpers.setField(this, "mOnTouchInterceptListener", BaseGridView.OnTouchInterceptListener { event -> onInterceptInputEvent(event) })
        }

        val onKeyInterceptListener = Helpers.getField(this, "mOnKeyInterceptListener")

        if (onKeyInterceptListener != null) {
            Helpers.setField(this, "mOnKeyInterceptListener", BaseGridView.OnKeyInterceptListener { event -> onInterceptInputEvent(event) })
        }
    }

    private fun onInterceptInputEvent(event: InputEvent): Boolean {
        val controlsHidden = !isControlsOverlayVisible
        //if (DEBUG) Log.v(TAG, "onInterceptInputEvent hidden " + controlsHidden + " " + event);
        var consumeEvent = false
        var keyCode = KeyEvent.KEYCODE_UNKNOWN
        var keyAction = 0

        if (event is KeyEvent) {
            keyCode = event.keyCode
            keyAction = event.action
            val inputEventHandler = inputEventHandler
            if (inputEventHandler != null) {
                // VideoPlayerGlue handler
                consumeEvent = inputEventHandler.onKey(view, keyCode, event)
            }
        }

        if (consumeEvent) {
            return true
        }

        when (keyCode) {
            // Confirm key
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_SPACE,
            KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_BUTTON_A,
            // Navigation key
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                // Event may be consumed; regardless, if controls are hidden then these keys will
                // bring up the controls.

                // MOD: show ui and apply key immediately
                //if (controlsHidden) {
                //    consumeEvent = true;
                //}

                if (keyAction == KeyEvent.ACTION_DOWN) {
                    tickle()
                }
            }
            KeyEvent.KEYCODE_BACK,
            KeyEvent.KEYCODE_ESCAPE -> {
                if (isInSeek()) {
                    // when in seek, the SeekUi will handle the BACK.
                    return false
                }
                // If controls are not hidden, back will be consumed to fade
                // them out (even if the key was consumed by the handler).
                if (!controlsHidden) {
                    consumeEvent = true

                    if ((event as KeyEvent).action == KeyEvent.ACTION_UP) {
                        hideControlsOverlay(true)
                    }
                }
            }
            else -> {
                if (consumeEvent) {
                    if (keyAction == KeyEvent.ACTION_DOWN) {
                        tickle()
                    }
                }
            }
        }
        return consumeEvent
    }

    private val inputEventHandler: View.OnKeyListener?
        get() = Helpers.getField(this, "mInputEventHandler") as View.OnKeyListener?

    private fun isInSeek(): Boolean {
        val inSeek = Helpers.getField(this, "mInSeek")
        return inSeek != null && inSeek as Boolean
    }
}
