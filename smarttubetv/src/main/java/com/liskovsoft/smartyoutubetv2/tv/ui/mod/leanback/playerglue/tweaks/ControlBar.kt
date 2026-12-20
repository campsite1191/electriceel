/*
 * Copyright (C) 2014 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License. You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the License
 * is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express
 * or implied. See the License for the specific language governing permissions and limitations under
 * the License.
 */
package com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks

import android.content.Context
import android.graphics.Rect
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import java.util.ArrayList

open class ControlBar : LinearLayout {
    fun interface OnChildFocusedListener {
        fun onChildFocusedListener(child: View?, focused: View?)
    }

    private var childMarginFromCenter = 0
    private var onChildFocusedListener: OnChildFocusedListener? = null
    // Can't set to static. Because we have two control bars.
    private var lastFocusIndex = -1
    private var isSharedFocusEnabled = true
    private var defaultFocusToMiddle = true
    private var focusRecovery = true

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs) {
        resetFocus() // MOD: reset global focus index
    }

    constructor(context: Context, attrs: AttributeSet?, defStyle: Int) : super(context, attrs, defStyle) {
        resetFocus() // MOD: reset global focus index
    }

    fun setDefaultFocusToMiddle(defaultFocusToMiddle: Boolean) {
        this.defaultFocusToMiddle = defaultFocusToMiddle
    }

    /**
     * MOD: enable/disable focus restoration
     */
    fun setFocusRecovery(focusRecovery: Boolean) {
        this.focusRecovery = focusRecovery
    }

    /**
     * MOD: synced navigation between rows
     */
    fun setSharedFocusEnabled(enabled: Boolean) {
        isSharedFocusEnabled = enabled
    }

    fun resetFocus() {
        setFocusIndex(-1)
    }

    fun getDefaultFocusIndex(): Int {
        return if (defaultFocusToMiddle) childCount / 2 else 0
    }

    override fun onRequestFocusInDescendants(direction: Int, previouslyFocusedRect: Rect?): Boolean {
        if (childCount > 0) {
            // MOD: fix situation when rows have different length
            if (focusIndex >= childCount) {
                setFocusIndex(childCount - 1)
            }

            val index = if (focusIndex in 0 until childCount) focusIndex else getDefaultFocusIndex()

            if (getChildAt(index).requestFocus(direction, previouslyFocusedRect)) {
                return true
            }
        }
        return super.onRequestFocusInDescendants(direction, previouslyFocusedRect)
    }

    override fun addFocusables(views: ArrayList<View>, direction: Int, focusableMode: Int) {
        if (direction == ViewGroup.FOCUS_UP || direction == ViewGroup.FOCUS_DOWN) {
            if (focusIndex in 0 until childCount) {
                views.add(getChildAt(focusIndex))
            } else if (childCount > 0) {
                views.add(getChildAt(getDefaultFocusIndex()))
            }
        } else {
            super.addFocusables(views, direction, focusableMode)
        }
    }

    fun setOnChildFocusedListener(listener: OnChildFocusedListener?) {
        onChildFocusedListener = listener
    }

    fun setChildMarginFromCenter(marginFromCenter: Int) {
        childMarginFromCenter = marginFromCenter
    }

    override fun requestChildFocus(child: View?, focused: View?) {
        super.requestChildFocus(child, focused)
        if (focusRecovery) {
            setFocusIndex(if (child != null) indexOfChild(child) else -1)
        }
        onChildFocusedListener?.onChildFocusedListener(child, focused)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        if (childMarginFromCenter <= 0) {
            return
        }

        var totalExtraMargin = 0
        for (i in 0 until childCount - 1) {
            val first = getChildAt(i)
            val second = getChildAt(i + 1)
            val measuredWidth = first.measuredWidth + second.measuredWidth
            val marginStart = childMarginFromCenter - measuredWidth / 2
            val lp = second.layoutParams as LinearLayout.LayoutParams
            val extraMargin = marginStart - lp.marginStart
            lp.marginStart = marginStart
            second.layoutParams = lp
            totalExtraMargin += extraMargin
        }
        setMeasuredDimension(measuredWidth + totalExtraMargin, measuredHeight)
    }

    private fun setFocusIndex(index: Int) {
        lastFocusIndex = index
        if (index != -1) // don't reset global focus between player launches
            sharedFocusIndex = index
    }

    private val focusIndex: Int
        get() = if (isSharedFocusEnabled) sharedFocusIndex else lastFocusIndex

    private companion object {
        // MOD: Sync focus index between rows
        private var sharedFocusIndex = -1
    }
}
