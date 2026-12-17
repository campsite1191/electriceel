package com.liskovsoft.smartyoutubetv2.tv.ui.modern.common

import android.content.Context
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData
import com.liskovsoft.smartyoutubetv2.tv.R

/**
 * Tile sizes of the browse pages, scaled by the "Video grid scale" setting (UI scale settings).
 */
object ModernTiles {
    /**
     * A tile dimension (width, thumbnail height, channel size) multiplied by the grid scale.
     */
    @JvmStatic
    fun size(context: Context, dimenResId: Int): Int {
        return Math.round(context.resources.getDimensionPixelSize(dimenResId) * gridScale(context))
    }

    /**
     * The width of a Shorts tile.
     */
    @JvmStatic
    fun shortsWidth(context: Context): Int = size(context, R.dimen.modern_shorts_tile_width)

    /**
     * The thumbnail height of a Shorts tile.
     */
    @JvmStatic
    fun shortsHeight(context: Context): Int = size(context, R.dimen.modern_shorts_tile_height)

    private fun gridScale(context: Context): Float {
        val scale = MainUIData.instance(context).videoGridScale
        return if (scale > 0) scale else 1f
    }

    /**
     * How many whole tiles fit in the available width.
     */
    @JvmStatic
    fun columns(availableWidth: Int, tileWidth: Int, gap: Int): Int {
        return maxOf(1, (availableWidth + gap) / (tileWidth + gap))
    }
}
