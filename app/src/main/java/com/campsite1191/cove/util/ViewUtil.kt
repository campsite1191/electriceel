package com.campsite1191.cove.util

import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout

class ViewUtil private constructor() {
    companion object {
        // Magic value. Separate from the row's own.
        const val GRID_SCROLL_CONTINUE_NUM = 10
        const val ROW_SCROLL_CONTINUE_NUM = 4

        /**
         * How far ahead of the row's end the next page loads, so it is in before the user reaches it.
         */
        const val ROW_PRELOAD_NUM = 12

        fun updateGravity(view: View?, gravity: Int) {
            if (view != null) {
                val lp = view.layoutParams
                if (lp is FrameLayout.LayoutParams) {
                    lp.gravity = gravity
                } else if (lp is LinearLayout.LayoutParams) {
                    lp.gravity = gravity
                }
                view.layoutParams = lp
            }
        }

        fun updateWidth(view: View?, width: Int) {
            if (view != null) {
                val lp = view.layoutParams
                if (lp is ViewGroup.MarginLayoutParams) {
                    lp.width = width
                }
                view.layoutParams = lp
            }
        }

        fun setPadding(view: View?, padding: Int) {
            if (view != null) {
                view.setPadding(padding, view.paddingTop, padding, view.paddingBottom)
            }
        }
    }
}
