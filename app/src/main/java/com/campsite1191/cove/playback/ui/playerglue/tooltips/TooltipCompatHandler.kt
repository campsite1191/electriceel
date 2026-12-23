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
package com.campsite1191.cove.playback.ui.playerglue.tooltips

import android.content.Context
import android.text.TextUtils
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityManager
import androidx.annotation.RestrictTo
import androidx.core.view.ViewCompat
import androidx.core.view.ViewConfigurationCompat
import kotlin.math.abs

/**
 * Event handler used used to emulate the behavior of [View.setTooltipText]
 * prior to API level 26.
 *
 * @hide
 */
@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
class TooltipCompatHandler private constructor(
    private val anchor: View,
    private val tooltipText: CharSequence
) : View.OnLongClickListener,
    View.OnHoverListener,
    View.OnAttachStateChangeListener,
    View.OnFocusChangeListener {
    private val hoverSlop: Int = ViewConfigurationCompat.getScaledHoverSlop(ViewConfiguration.get(anchor.context))

    // Not from touch
    private val showRunnable = Runnable { show(false) }
    private val hideRunnable = Runnable { hide() }

    private var anchorX = 0
    private var anchorY = 0

    private var popup: TooltipPopup? = null
    private var fromTouch = false

    init {
        clearAnchorPos()

        // MOD: listener already added in ControlBarPresenter
        // anchor.setOnLongClickListener(this);

        // Invisible controls bar can react on mouse pointer
        // anchor.setOnHoverListener(this);

        anchor.setOnFocusChangeListener(this)
    }

    override fun onLongClick(v: View): Boolean {
        anchorX = v.width / 2
        anchorY = v.height / 2
        show(true) // from touch
        return true
    }

    override fun onHover(v: View, event: MotionEvent): Boolean {
        if (popup != null && fromTouch) {
            return false
        }
        val manager = anchor.context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        if (manager.isEnabled && manager.isTouchExplorationEnabled) {
            return false
        }
        when (event.action) {
            MotionEvent.ACTION_HOVER_MOVE -> {
                if (anchor.isEnabled && popup == null && updateAnchorPos(event)) {
                    setPendingHandler(this)
                }
            }

            MotionEvent.ACTION_HOVER_EXIT -> {
                clearAnchorPos()
                hide()
            }
        }

        return false
    }

    override fun onFocusChange(v: View, hasFocus: Boolean) {
        if (hasFocus) {
            // Wait till probable animation complete (button is moving)
            setPendingHandler(this)
        } else {
            hide()
        }
    }

    override fun onViewAttachedToWindow(v: View) {
        // no-op.
    }

    override fun onViewDetachedFromWindow(v: View) {
        hide()
    }

    fun show(fromTouch: Boolean) {
        if (!ViewCompat.isAttachedToWindow(anchor)) {
            return
        }
        setPendingHandler(null)
        activeHandler?.hide()
        activeHandler = this

        this.fromTouch = fromTouch
        val popup = TooltipPopup(anchor.context)
        this.popup = popup
        popup.show(anchor, anchorX, anchorY, this.fromTouch, tooltipText)
        // Only listen for attach state change while the popup is being shown.
        anchor.addOnAttachStateChangeListener(this)

        val timeout: Long = if (this.fromTouch) {
            LONG_CLICK_HIDE_TIMEOUT_MS
        } else if ((
                ViewCompat.getWindowSystemUiVisibility(anchor)
                    and View.SYSTEM_UI_FLAG_LOW_PROFILE
                ) == View.SYSTEM_UI_FLAG_LOW_PROFILE
        ) {
            HOVER_HIDE_TIMEOUT_SHORT_MS - ViewConfiguration.getLongPressTimeout()
        } else {
            HOVER_HIDE_TIMEOUT_MS - ViewConfiguration.getLongPressTimeout()
        }
        anchor.removeCallbacks(hideRunnable)
        anchor.postDelayed(hideRunnable, timeout)
    }

    fun hide() {
        if (activeHandler === this) {
            activeHandler = null
            val popup = popup
            if (popup != null) {
                popup.hide()
                this.popup = null
                clearAnchorPos()
                anchor.removeOnAttachStateChangeListener(this)
            } else {
                Log.e(TAG, "sActiveHandler.mPopup == null")
            }
        }
        if (pendingHandler === this) {
            setPendingHandler(null)
        }
        anchor.removeCallbacks(hideRunnable)
    }

    private fun scheduleShow() {
        anchor.postDelayed(showRunnable, ViewConfiguration.getLongPressTimeout().toLong())
    }

    private fun cancelPendingShow() {
        anchor.removeCallbacks(showRunnable)
    }

    /**
     * Update the anchor position if it significantly (that is by at least mHoverSlope)
     * different from the previously stored position. Ignoring insignificant changes
     * filters out the jitter which is typical for such input sources as stylus.
     *
     * @return True if the position has been updated.
     */
    private fun updateAnchorPos(event: MotionEvent): Boolean {
        val newAnchorX = event.x.toInt()
        val newAnchorY = event.y.toInt()
        if (abs(newAnchorX - anchorX) <= hoverSlop && abs(newAnchorY - anchorY) <= hoverSlop) {
            return false
        }
        anchorX = newAnchorX
        anchorY = newAnchorY
        return true
    }

    /**
     *  Clear the anchor position to ensure that the next change is considered significant.
     */
    private fun clearAnchorPos() {
        anchorX = Int.MAX_VALUE
        anchorY = Int.MAX_VALUE
    }

    companion object {
        private val TAG = "TooltipCompatHandler"

        private const val LONG_CLICK_HIDE_TIMEOUT_MS = 2500L
        private const val HOVER_HIDE_TIMEOUT_MS = 15000L
        private const val HOVER_HIDE_TIMEOUT_SHORT_MS = 3000L

        // The handler currently scheduled to show a tooltip, triggered by a hover
        // (there can be only one).
        private var pendingHandler: TooltipCompatHandler? = null

        // The handler currently showing a tooltip (there can be only one).
        private var activeHandler: TooltipCompatHandler? = null

        /**
         * Set the tooltip text for the view.
         *
         * @param view        view to set the tooltip on
         * @param tooltipText the tooltip text
         */
        fun setTooltipText(view: View?, tooltipText: CharSequence?) {
            // The code below is not attempting to update the tooltip text
            // for a pending or currently active tooltip, because it may lead
            // to updating the wrong tooltip in in some rare cases (e.g. when
            // action menu item views are recycled). Instead, the tooltip is
            // canceled/hidden. This might still be the wrong tooltip,
            // but hiding a wrong tooltip is less disruptive UX.
            if (view == null) {
                return
            }

            if (pendingHandler != null && pendingHandler!!.anchor === view) {
                setPendingHandler(null)
            }

            val sameAnchor = activeHandler != null && activeHandler!!.anchor === view

            if (sameAnchor) {
                activeHandler!!.hide()
            }

            // MOD: listener already added in ControlBarPresenter
            // view.setOnLongClickListener(null);
            // view.setLongClickable(false);

            // Invisible controls bar can react on mouse pointer
            // view.setOnHoverListener(null);

            view.setOnFocusChangeListener(null)

            if (!TextUtils.isEmpty(tooltipText)) {
                val handler = TooltipCompatHandler(view, tooltipText!!)

                // Circle through the button states
                if (sameAnchor) {
                    handler.show(false)
                }
            }
        }

        private fun setPendingHandler(handler: TooltipCompatHandler?) {
            pendingHandler?.cancelPendingShow()
            pendingHandler = handler
            pendingHandler?.scheduleShow()
        }
    }
}
