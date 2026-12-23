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

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Resources
import android.graphics.PixelFormat
import android.graphics.Rect
import android.util.Log
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.TextView
import androidx.annotation.RestrictTo
import com.campsite1191.cove.R

/**
 * A popup window displaying a text message aligned to a specified view.
 *
 * @hide
 */
@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
internal class TooltipPopup(private val context: Context) {
    private val contentView: View = LayoutInflater.from(context).inflate(R.layout.abc_tooltip, null)
    private val messageView: TextView = contentView.findViewById(R.id.message)
    private val layoutParams = WindowManager.LayoutParams()
    private val tmpDisplayFrame = Rect()
    private val tmpAnchorPos = IntArray(2)
    private val tmpAppPos = IntArray(2)

    init {
        layoutParams.title = javaClass.simpleName
        layoutParams.packageName = context.packageName
        layoutParams.type = WindowManager.LayoutParams.TYPE_APPLICATION_SUB_PANEL
        layoutParams.width = WindowManager.LayoutParams.WRAP_CONTENT
        layoutParams.height = WindowManager.LayoutParams.WRAP_CONTENT
        layoutParams.format = PixelFormat.TRANSLUCENT
        layoutParams.windowAnimations = androidx.appcompat.R.style.Animation_AppCompat_Tooltip
        layoutParams.flags = (
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            )
    }

    fun show(anchorView: View, anchorX: Int, anchorY: Int, fromTouch: Boolean, tooltipText: CharSequence?) {
        if (isShowing) {
            hide()
        }

        messageView.text = tooltipText

        computePosition(anchorView, anchorX, anchorY, fromTouch, layoutParams)

        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        wm.addView(contentView, layoutParams)
    }

    fun hide() {
        if (!isShowing) {
            return
        }

        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        wm.removeView(contentView)
    }

    val isShowing: Boolean
        get() = contentView.parent != null

    private fun computePosition(
        anchorView: View,
        anchorX: Int,
        anchorY: Int,
        fromTouch: Boolean,
        outParams: WindowManager.LayoutParams
    ) {
        outParams.token = anchorView.applicationWindowToken
        val tooltipPreciseAnchorThreshold = context.resources.getDimensionPixelOffset(
            androidx.appcompat.R.dimen.tooltip_precise_anchor_threshold
        )

        val offsetX: Int
        if (anchorView.width >= tooltipPreciseAnchorThreshold) {
            // Wide view. Align the tooltip horizontally to the precise X position.
            offsetX = anchorX
        } else {
            // Otherwise anchor the tooltip to the view center.
            offsetX = anchorView.width / 2 // Center on the view horizontally.
        }

        val offsetBelow: Int
        val offsetAbove: Int
        if (anchorView.height >= tooltipPreciseAnchorThreshold) {
            // Tall view. Align the tooltip vertically to the precise Y position.
            val offsetExtra = context.resources.getDimensionPixelOffset(
                androidx.appcompat.R.dimen.tooltip_precise_anchor_extra_offset
            )
            offsetBelow = anchorY + offsetExtra
            offsetAbove = anchorY - offsetExtra
        } else {
            // Otherwise anchor the tooltip to the view center.
            offsetBelow = anchorView.height // Place below the view in most cases.
            offsetAbove = 0 // Place above the view if the tooltip does not fit below.
        }

        outParams.gravity = Gravity.CENTER_HORIZONTAL or Gravity.TOP

        val tooltipOffset = context.resources.getDimensionPixelOffset(
            if (fromTouch) {
                androidx.appcompat.R.dimen.tooltip_y_offset_touch
            } else {
                androidx.appcompat.R.dimen.tooltip_y_offset_non_touch
            }
        )

        val appView = getAppRootView(anchorView)
        if (appView == null) {
            Log.e(TAG, "Cannot find app view")
            return
        }
        appView.getWindowVisibleDisplayFrame(tmpDisplayFrame)
        if (tmpDisplayFrame.left < 0 && tmpDisplayFrame.top < 0) {
            // No meaningful display frame, the anchor view is probably in a subpanel
            // (such as a popup window). Use the screen frame as a reasonable approximation.
            val res = context.resources
            var statusBarHeight: Int
            val resourceId = res.getIdentifier("status_bar_height", "dimen", "android")
            if (resourceId != 0) {
                statusBarHeight = res.getDimensionPixelSize(resourceId)
            } else {
                statusBarHeight = 0
            }
            val metrics = res.displayMetrics
            tmpDisplayFrame.set(0, statusBarHeight, metrics.widthPixels, metrics.heightPixels)
        }
        appView.getLocationOnScreen(tmpAppPos)

        anchorView.getLocationOnScreen(tmpAnchorPos)
        tmpAnchorPos[0] -= tmpAppPos[0]
        tmpAnchorPos[1] -= tmpAppPos[1]
        // tmpAnchorPos is now relative to the main app window.

        outParams.x = tmpAnchorPos[0] + offsetX - appView.width / 2

        val spec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        contentView.measure(spec, spec)
        val tooltipHeight = contentView.measuredHeight

        val yAbove = tmpAnchorPos[1] + offsetAbove - tooltipOffset - tooltipHeight
        val yBelow = tmpAnchorPos[1] + offsetBelow + tooltipOffset
        if (fromTouch) {
            if (yAbove >= 0) {
                outParams.y = yAbove
            } else {
                outParams.y = yBelow
            }
        } else {
            if (yBelow + tooltipHeight <= tmpDisplayFrame.height()) {
                outParams.y = yBelow
            } else {
                outParams.y = yAbove
            }
        }
    }

    private companion object {
        private val TAG = "TooltipPopup"

        private fun getAppRootView(anchorView: View): View? {
            val rootView = anchorView.rootView
            val lp: ViewGroup.LayoutParams = rootView.layoutParams
            if (lp is WindowManager.LayoutParams &&
                lp.type == WindowManager.LayoutParams.TYPE_APPLICATION
            ) {
                // This covers regular app windows and Dialog windows.
                return rootView
            }
            // For non-application window types (such as popup windows) try to find the main app window
            // through the context.
            var context: Context = anchorView.context
            while (context is ContextWrapper) {
                if (context is Activity) {
                    return context.window.decorView
                } else {
                    context = context.baseContext
                }
            }
            // Main app window not found, fall back to the anchor's root view. There is no guarantee
            // that the tooltip position will be computed correctly.
            return rootView
        }
    }
}
