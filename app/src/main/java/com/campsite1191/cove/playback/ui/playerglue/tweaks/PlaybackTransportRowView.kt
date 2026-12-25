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
import android.graphics.Rect
import android.util.AttributeSet
import android.view.FocusFinder
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.annotation.RestrictTo
import com.campsite1191.cove.R

/**
 * View for PlaybackTransportRowPresenter that has a custom focusSearch.
 * @hide
 */
@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
class PlaybackTransportRowView : LinearLayout {
    /**
     * @hide
     */
    @RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
    fun interface OnUnhandledKeyListener {
        /**
         * Returns true if the key event should be consumed.
         */
        fun onUnhandledKey(event: KeyEvent): Boolean
    }

    private var onUnhandledKeyListener: OnUnhandledKeyListener? = null

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)

    constructor(context: Context, attrs: AttributeSet?, defStyle: Int) : super(context, attrs, defStyle)

    fun updateOnUnhandledKeyListener(listener: OnUnhandledKeyListener?) {
        onUnhandledKeyListener = listener
    }

    val onUnhandledKeyListenerValue: OnUnhandledKeyListener? get() = onUnhandledKeyListener

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (super.dispatchKeyEvent(event)) {
            return true
        }
        return onUnhandledKeyListener?.onUnhandledKey(event) == true
    }

    override fun onRequestFocusInDescendants(direction: Int, previouslyFocusedRect: Rect?): Boolean {
        val focused = findFocus()
        if (focused != null && focused.requestFocus(direction, previouslyFocusedRect)) {
            return true
        }
        val progress = findViewById<View>(R.id.playback_progress)
        if (progress != null && progress.isFocusable) {
            if (progress.requestFocus(direction, previouslyFocusedRect)) {
                return true
            }
        }
        return super.onRequestFocusInDescendants(direction, previouslyFocusedRect)
    }

    override fun focusSearch(focused: View?, direction: Int): View? {
        // when focusSearch vertically, return the next immediate focusable child
        if (focused != null) {
            if (direction == View.FOCUS_UP) {
                var index = indexOfChild(focusedChild)
                index--
                while (index >= 0) {
                    val view = getChildAt(index)
                    if (view.hasFocusable()) {
                        return view
                    }
                    index--
                }
            } else if (direction == View.FOCUS_DOWN) {
                var index = indexOfChild(focusedChild)
                index++
                while (index < childCount) {
                    val view = getChildAt(index)
                    if (view.hasFocusable()) {
                        return view
                    }
                    index++
                }
            } else if (direction == View.FOCUS_LEFT || direction == View.FOCUS_RIGHT) {
                val focusedChild = focusedChild
                if (focusedChild is ViewGroup) {
                    return FocusFinder.getInstance().findNextFocus(
                        focusedChild,
                        focused,
                        direction
                    )
                }
            }
        }
        return super.focusSearch(focused, direction)
    }

    override fun hasOverlappingRendering(): Boolean = false
}
