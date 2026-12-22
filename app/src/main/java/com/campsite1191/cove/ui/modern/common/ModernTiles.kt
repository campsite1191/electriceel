package com.campsite1191.cove.ui.modern.common

import android.content.Context
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.R
import com.campsite1191.cove.di.MainUIDataEntryPoint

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
    fun shortsWidth(context: Context): Int = size(context, R.dimen.shorts_tile_width)

    /**
     * The thumbnail height of a Shorts tile.
     */
    @JvmStatic
    fun shortsHeight(context: Context): Int = size(context, R.dimen.shorts_tile_height)

    private fun gridScale(context: Context): Float {
        val scale = MainUIDataEntryPoint.from(context).videoGridScale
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
