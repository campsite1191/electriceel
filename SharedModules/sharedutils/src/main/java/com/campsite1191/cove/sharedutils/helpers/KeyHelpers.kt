package com.campsite1191.cove.sharedutils.helpers

import android.app.Activity
import android.view.KeyEvent
import android.widget.EditText

open class KeyHelpers {
    companion object {
        // Philips ambilight button
        private const val KEYCODE_SVC_EXIT = 319

        /** Key code constant: Contents menu key.
         * Goes to the title list. Corresponds to Contents Menu (0x0B) of CEC User Control
         * Code */
        private const val KEYCODE_TV_CONTENTS_MENU = 256

        /** Key code constant: Media context menu key.
         * Goes to the context menu of media contents. Corresponds to Media Context-sensitive
         * Menu (0x11) of CEC User Control Code. */
        private const val KEYCODE_TV_MEDIA_CONTEXT_MENU = 257

        @JvmStatic
        fun press(activity: Activity, keyCode: Int) {
            val newEventDown = newEvent(KeyEvent.ACTION_DOWN, keyCode)
            val newEventUp = newEvent(KeyEvent.ACTION_UP, keyCode)

            activity.dispatchKeyEvent(newEventDown)
            activity.dispatchKeyEvent(newEventUp)
        }

        @JvmStatic
        fun newEvent(origin: KeyEvent, newKeyCode: Int): KeyEvent {
            return KeyEvent(
                origin.downTime,
                origin.eventTime,
                origin.action,
                newKeyCode,
                origin.repeatCount,
                origin.metaState,
                origin.deviceId,
                origin.scanCode,
                origin.flags,
                origin.source
            )
        }

        @JvmStatic
        fun newEvent(action: Int, keyCode: Int): KeyEvent {
            return KeyEvent(action, keyCode)
        }

        /** Whether the key will, by default, trigger a click on the focused view.
         */
        @JvmStatic
        fun isConfirmKey(keyCode: Int): Boolean {
            return when (keyCode) {
                KeyEvent.KEYCODE_DPAD_CENTER,
                KeyEvent.KEYCODE_ENTER,
                KeyEvent.KEYCODE_SPACE,
                KeyEvent.KEYCODE_NUMPAD_ENTER,
                KeyEvent.KEYCODE_BUTTON_A -> true
                else -> false
            }
        }

        /**
         * Whether this key is a media key, which can be send to apps that are
         * interested in media key events.
         *
         * @hide
         */
        @JvmStatic
        fun isMediaKey(keyCode: Int): Boolean {
            when (keyCode) {
                KeyEvent.KEYCODE_MEDIA_PLAY,
                KeyEvent.KEYCODE_MEDIA_PAUSE,
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                KeyEvent.KEYCODE_MUTE,
                KeyEvent.KEYCODE_HEADSETHOOK,
                KeyEvent.KEYCODE_MEDIA_STOP,
                KeyEvent.KEYCODE_MEDIA_NEXT,
                KeyEvent.KEYCODE_MEDIA_PREVIOUS,
                KeyEvent.KEYCODE_MEDIA_REWIND,
                KeyEvent.KEYCODE_MEDIA_RECORD,
                KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> return true
            }
            return false
        }

        /**
         * Philips ambilight button
         */
        @JvmStatic
        fun isAmbilightKey(keyCode: Int): Boolean {
            return keyCode == KEYCODE_SVC_EXIT
        }

        @JvmStatic
        fun isBackKey(keyCode: Int): Boolean {
            return keyCode == KeyEvent.KEYCODE_BACK ||
                keyCode == KeyEvent.KEYCODE_ESCAPE
        }

        @JvmStatic
        fun isMenuKey(keyCode: Int): Boolean {
            return keyCode == KeyEvent.KEYCODE_MENU ||
                keyCode == KEYCODE_TV_CONTENTS_MENU ||
                keyCode == KEYCODE_TV_MEDIA_CONTEXT_MENU ||
                keyCode == KeyEvent.KEYCODE_INFO
        }

        @JvmStatic
        fun isStopKey(keyCode: Int): Boolean {
            return keyCode == KeyEvent.KEYCODE_MEDIA_STOP
        }

        @JvmStatic
        fun isTogglePlaybackKey(keyCode: Int): Boolean {
            return keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        }

        @JvmStatic
        fun isLeftRightKey(keyCode: Int): Boolean {
            return keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
        }

        @JvmStatic
        fun isUpDownKey(keyCode: Int): Boolean {
            return keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN
        }

        /**
         * The key that steps to the next frame of the video
         */
        @JvmStatic
        fun isNextFrameKey(keyCode: Int): Boolean {
            return keyCode == KeyEvent.KEYCODE_MEDIA_STEP_FORWARD || keyCode == KeyEvent.KEYCODE_PERIOD
        }

        @JvmStatic
        fun isNavigationKey(keyCode: Int): Boolean {
            return keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT ||
                keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN
        }

        /**
         * G20s fix (Enter mapped to OK): show soft keyboard on textview click<br></br>
         * More info: https://stackoverflow.com/questions/1489852/android-handle-enter-in-an-edittext
         */
        @JvmStatic
        fun fixEnterKey(vararg editFields: EditText) {
            if (editFields.isEmpty()) {
                return
            }

            for (editField in editFields) {
                editField.setOnKeyListener { v, keyCode, event ->
                    // Skip physical keyboard. Cause bugs. Soft keyboard won't pop in.
                    //if (v.getResources().getConfiguration().keyboard == Configuration.KEYBOARD_QWERTY) {
                    //    return false;
                    //}

                    if (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                        // Perform action on key press
                        if (event.action == KeyEvent.ACTION_DOWN) {
                            Helpers.showKeyboardAlt(v.context, v)
                        }
                        true // disable default action (text auto commit)
                    } else {
                        false
                    }
                }
            }
        }

        @JvmStatic
        fun fixShowKeyboard(vararg editFields: EditText) {
            if (editFields.isEmpty()) {
                return
            }

            for (editField in editFields) {
                if (editField.onFocusChangeListener != null) {
                    continue
                }

                editField.setOnFocusChangeListener { v, hasFocus ->
                    if (hasFocus) {
                        Helpers.showKeyboardAlt(v.context, v)
                    }
                }
            }
        }
    }
}
