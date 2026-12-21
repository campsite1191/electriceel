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
package com.campsite1191.cove.ui.mod.leanback.playerglue.seekpreview

import android.content.Context
import android.graphics.Bitmap
import android.util.AttributeSet
import android.util.SparseArray
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.annotation.RestrictTo

/**
 * @hide
 */
@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
class ThumbsBar : LinearLayout {
    // initial value for Thumb's number before measuring the screen size
    private var numOfThumbs = -1
    private var measuredNumOfThumbs = 0
    private var thumbWidthInPixel: Int
    private var thumbHeightInPixel: Int
    private var heroThumbWidthInPixel: Int
    private var heroThumbHeightInPixel: Int
    private var measuredMarginInPixel: Int
    private val bitmaps = SparseArray<Bitmap>()

    // flag to determine if the number of thumbs in thumbs bar is set by user through
    // setNumberofThumbs API or auto-calculated according to android tv design spec.
    private var isUserSets = false
    private var rotationAngle = 0

    constructor(context: Context, attrs: AttributeSet?) : this(context, attrs, 0)

    constructor(context: Context, attrs: AttributeSet?, defStyle: Int) : super(context, attrs, defStyle) {
        // According to the spec,
        // the width of non-hero thumb should be 80% of HeroThumb's Width, i.e. 0.8 * 192dp = 154dp
        thumbWidthInPixel = context.resources.getDimensionPixelSize(
            androidx.leanback.R.dimen.lb_playback_transport_thumbs_width
        )
        thumbHeightInPixel = (thumbWidthInPixel / 1.77).toInt() // limit height by 16:9 ratio (vertical videos fix)
        // According to the spec, the width of HeroThumb should be 192dp
        heroThumbWidthInPixel = context.resources.getDimensionPixelSize(
            androidx.leanback.R.dimen.lb_playback_transport_hero_thumbs_width
        )
        heroThumbHeightInPixel = (heroThumbWidthInPixel / 1.77).toInt() // limit height by 16:9 ratio (vertical videos fix)
        // According to the spec, the margin between thumbs to be 4dp
        measuredMarginInPixel = context.resources.getDimensionPixelSize(
            androidx.leanback.R.dimen.lb_playback_transport_thumbs_margin
        )
    }

    /**
     * Get hero index which is the middle child.
     */
    val heroIndex: Int
        get() = childCount / 2

    /**
     * Set size of thumb view in pixels
     */
    fun setThumbSize(width: Int, height: Int) {
        thumbHeightInPixel = height
        thumbWidthInPixel = width
        val heroIndex = heroIndex
        for (i in 0 until childCount) {
            if (heroIndex != i) {
                val child = getChildAt(i)
                val lp = child.layoutParams as LinearLayout.LayoutParams
                var changed = false
                if (lp.height != height) {
                    lp.height = height
                    changed = true
                }
                if (lp.width != width) {
                    lp.width = width
                    changed = true
                }
                if (changed) {
                    child.layoutParams = lp
                }
            }
        }
    }

    /**
     * Set size of hero thumb view in pixels, it is usually larger than other thumbs.
     */
    fun setHeroThumbSize(width: Int, height: Int) {
        heroThumbHeightInPixel = height
        heroThumbWidthInPixel = width
        val heroIndex = heroIndex
        for (i in 0 until childCount) {
            if (heroIndex == i) {
                val child = getChildAt(i)
                val lp = child.layoutParams as LinearLayout.LayoutParams
                var changed = false
                if (lp.height != height) {
                    lp.height = height
                    changed = true
                }
                if (lp.width != width) {
                    lp.width = width
                    changed = true
                }
                if (changed) {
                    child.layoutParams = lp
                }
            }
        }
    }

    /**
     * Set the space between thumbs in pixels
     */
    fun setThumbSpace(spaceInPixel: Int) {
        measuredMarginInPixel = spaceInPixel
        requestLayout()
    }

    /**
     * Set number of thumb views.
     */
    fun setNumberOfThumbs(numOfThumbs: Int) {
        val newNumOfThumbs = if (numOfThumbs != -1) numOfThumbs else measuredNumOfThumbs

        if (newNumOfThumbs == this.numOfThumbs) {
            return
        }

        isUserSets = true
        this.numOfThumbs = newNumOfThumbs
        setNumberOfThumbsInternal()
    }

    /**
     * Helper function for setNumberOfThumbs.
     * Will Update the layout settings in ThumbsBar based on mNumOfThumbs
     */
    private fun setNumberOfThumbsInternal() {
        while (childCount > numOfThumbs) {
            removeView(getChildAt(childCount - 1))
        }
        while (childCount < numOfThumbs) {
            val view = createThumbView(this)
            val lp = LinearLayout.LayoutParams(thumbWidthInPixel, thumbHeightInPixel)
            addView(view, lp)
        }
        val heroIndex = heroIndex
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            val lp = child.layoutParams as LinearLayout.LayoutParams
            if (heroIndex == i) {
                lp.width = heroThumbWidthInPixel
                lp.height = heroThumbHeightInPixel
            } else {
                lp.width = thumbWidthInPixel
                lp.height = thumbHeightInPixel
            }
            child.layoutParams = lp
        }
    }

    /**
     * Helper function to compute how many thumbs should be put in the screen
     * Assume we should put x's non-hero thumbs in the screen, the equation should be
     *   192dp (width of hero thumbs) +
     *   154dp (width of common thumbs) * x +
     *   4dp (width of the margin between thumbs) * x
     *     = width
     * So the calculated number of non-hero thumbs should be (width - 192dp) / 158dp.
     * If the calculated number of non-hero thumbs is less than 2, it will be updated to 2
     * or if the calculated number or non-hero thumbs is not an even number, it will be
     * decremented by one.
     * This processing is used to make sure the arrangement of non-hero thumbs
     * in ThumbsBar is symmetrical.
     * Also there should be a hero thumb in the middle of the ThumbsBar,
     * the final result should be non-hero thumbs (after processing) + 1.
     *
     * @param  widthInPixel measured width in pixel
     * @return The number of thumbs
     */
    private fun calculateNumOfThumbs(widthInPixel: Int): Int {
        var nonHeroThumbNum = roundUp(widthInPixel - heroThumbWidthInPixel, thumbWidthInPixel + measuredMarginInPixel)
        if (nonHeroThumbNum < 2) {
            // If the calculated number of non-hero thumbs is less than 2,
            // it will be updated to 2
            nonHeroThumbNum = 2
        } else if ((nonHeroThumbNum and 1) != 0) {
            // If the calculated number or non-hero thumbs is not an even number,
            // it will be increased by one.
            nonHeroThumbNum++
        }
        // Count Hero Thumb to the final result
        return nonHeroThumbNum + 1
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        val width = measuredWidth
        // If the number of thumbs in ThumbsBar is not set by user explicitly, it will be
        // recalculated based on Android TV Design Spec
        if (!isUserSets) {
            val numOfThumbs = calculateNumOfThumbs(width)
            // Set new number of thumbs when calculation result is different with current number
            if (this.numOfThumbs != numOfThumbs) {
                this.numOfThumbs = numOfThumbs
                measuredNumOfThumbs = numOfThumbs
                setNumberOfThumbsInternal()
            }
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        val heroIndex = heroIndex
        val heroView = getChildAt(heroIndex)
        var heroLeft = width / 2 - heroView.measuredWidth / 2
        var heroRight = width / 2 + heroView.measuredWidth / 2
        heroView.layout(heroLeft, paddingTop, heroRight, paddingTop + heroView.measuredHeight)
        val heroCenter = paddingTop + heroView.measuredHeight / 2

        for (i in heroIndex - 1 downTo 0) {
            heroLeft -= measuredMarginInPixel
            val child = getChildAt(i)
            child.layout(
                heroLeft - child.measuredWidth,
                heroCenter - child.measuredHeight / 2,
                heroLeft,
                heroCenter + child.measuredHeight / 2
            )
            heroLeft -= child.measuredWidth
        }
        for (i in heroIndex + 1 until numOfThumbs) {
            heroRight += measuredMarginInPixel
            val child = getChildAt(i)
            child.layout(
                heroRight,
                heroCenter - child.measuredHeight / 2,
                heroRight + child.measuredWidth,
                heroCenter + child.measuredHeight / 2
            )
            heroRight += child.measuredWidth
        }
    }

    /**
     * Create a thumb view, it's by default a ImageView.
     */
    protected open fun createThumbView(parent: ViewGroup): View {
        val imageView = ImageView(parent.context)
        imageView.adjustViewBounds = true // MOD: fit width
        if (rotationAngle > 0) {
            imageView.rotation = rotationAngle.toFloat()
        }
        return imageView
    }

    /**
     * Clear all thumb bitmaps set on thumb views.
     */
    fun clearThumbBitmaps() {
        for (i in 0 until childCount) {
            setThumbBitmap(i, null)
        }
        bitmaps.clear()
    }

    /**
     * Get bitmap of given child index.
     */
    fun getThumbBitmap(index: Int): Bitmap? {
        return bitmaps.get(index)
    }

    /**
     * Set thumb bitmap for a given index of child.
     */
    fun setThumbBitmap(index: Int, bitmap: Bitmap?) {
        bitmaps.put(index, bitmap)
        val imageView = getChildAt(index) as ImageView
        imageView.setImageBitmap(bitmap)
        // MOD: exclude impact to final size of invisible images
        imageView.visibility = if (bitmap != null) View.VISIBLE else View.GONE
    }

    fun setThumbsRotation(angle: Int) {
        rotationAngle = angle

        for (i in 0 until childCount) {
            (getChildAt(i) as ImageView).rotation = rotationAngle.toFloat()
        }
    }

    private companion object {
        private fun roundUp(num: Int, divisor: Int): Int {
            return (num + divisor - 1) / divisor
        }
    }
}
