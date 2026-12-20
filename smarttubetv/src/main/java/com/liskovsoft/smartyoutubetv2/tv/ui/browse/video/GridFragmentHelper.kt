package com.liskovsoft.smartyoutubetv2.tv.ui.browse.video

import android.content.Context
import android.content.res.Resources
import android.graphics.Rect
import android.os.Build.VERSION
import android.util.DisplayMetrics
import android.util.Pair
import android.view.KeyEvent
import android.view.WindowManager
import androidx.annotation.Nullable
import androidx.leanback.widget.BaseGridView
import androidx.leanback.widget.VerticalGridView
import androidx.recyclerview.widget.RecyclerView
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup
import com.liskovsoft.smartyoutubetv2.common.app.views.ViewManager
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.adapter.VideoGroupObjectAdapter
import java.util.HashMap

object GridFragmentHelper {
    private val cardDimensPx = HashMap<Int, Pair<Int, Int>>()
    private val maxColsNum = HashMap<Int, Float>()
    private val invalidateAction = Runnable { invalidate() }
    private const val MIN_ADAPTER_SIZE = 6

    private fun invalidate() {
        cardDimensPx.clear()
        maxColsNum.clear()
    }

    /**
     * Max number of cards that could fit horizontally
     */
    @JvmStatic
    fun getMaxColsNum(context: Context, cardWidthResId: Int): Int {
        return getMaxColsNum(context, cardWidthResId, 1.0f)
    }

    /**
     * Max number of cards that could fit horizontally
     */
    @JvmStatic
    fun getMaxColsNum(context: Context, cardWidthResId: Int, cardScale: Float): Int {
        return getMaxColsNumFloat(context, cardWidthResId, cardScale).toInt()
    }

    private fun getMaxColsNumFloat(context: Context, cardWidthResId: Int, cardScale: Float): Float {
        val cached = maxColsNum[cardWidthResId]

        if (cached != null) {
            return cached
        }

        ViewManager.instance(context).addOnFinish(invalidateAction)

        val maxCols = getMaxColsNumFloatInt(context, cardWidthResId, cardScale)

        maxColsNum[cardWidthResId] = maxCols

        return maxCols
    }

    private fun getMaxColsNumFloatInt(context: Context, cardWidthResId: Int, cardScale: Float): Float {
        val uiScale = MainUIData.instance(context).getUIScale()

        val res = context.getResources()
        val displayWidthPx: Int

        // Take into the account screen orientation (e.g. when running on phone)
        if (VERSION.SDK_INT >= 30 && Helpers.isCutoutMode(context)) {
            // Take into the account screen cutout/notch area
            val bounds: Rect = context.getSystemService(WindowManager::class.java)
                .getCurrentWindowMetrics().getBounds()

            displayWidthPx = Math.max(bounds.width(), bounds.height())
        } else {
            // Use regular display metrics
            val displayMetrics: DisplayMetrics = res.getDisplayMetrics()
            displayWidthPx = Math.max(displayMetrics.widthPixels, displayMetrics.heightPixels)
        }

        val cardWidthPx = res.getDimensionPixelSize(cardWidthResId) * cardScale
        val cardSpacingPx = res.getDimensionPixelSize(R.dimen.grid_item_horizontal_spacing).toFloat()

        // Get into consideration space from grid sides
        return (displayWidthPx - displayWidthPx * 0.1f * uiScale) / (cardWidthPx + cardSpacingPx)
    }

    @JvmStatic
    fun getCardDimensPx(context: Context, cardWidthResId: Int, cardHeightResId: Int, cardScale: Float): Pair<Int, Int> {
        return getCardDimensPx(context, cardWidthResId, cardHeightResId, cardScale, false)
    }

    @JvmStatic
    fun getCardDimensPx(
        context: Context, cardWidthResId: Int, cardHeightResId: Int, cardScale: Float, isSingleColumn: Boolean
    ): Pair<Int, Int> {
        var cardDimensPx = cardDimensPx[cardWidthResId]
        if (cardDimensPx != null) {
            return cardDimensPx
        }

        cardDimensPx = getCardDimensPxInt(context, cardWidthResId, cardHeightResId, cardScale, isSingleColumn)

        GridFragmentHelper.cardDimensPx[cardWidthResId] = cardDimensPx

        return cardDimensPx
    }

    /**
     * Calculate card dimension depending on card scale param<br></br>
     * Trying to not leave empty space (useful in grids).
     */
    private fun getCardDimensPxInt(
        context: Context, cardWidthResId: Int, cardHeightResId: Int, cardScale: Float, isSingleColumn: Boolean
    ): Pair<Int, Int> {
        val res = context.getResources()

        val cardWidthPx = res.getDimensionPixelSize(cardWidthResId) * cardScale
        val cardHeightPx = res.getDimensionPixelSize(cardHeightResId) * cardScale

        // Get into consideration the space from the grid sides
        val colsNum = getMaxColsNumFloat(context, cardWidthResId, cardScale)
        val colsNumRounded = colsNum.toInt()
        val colsReminder = (colsNum - colsNumRounded) / colsNumRounded

        var width = cardWidthPx + cardWidthPx * colsReminder
        var height = cardHeightPx + cardHeightPx * colsReminder

        if (isSingleColumn) { // single column grids have a huge margin
            width -= res.getDimensionPixelSize(R.dimen.grid_horizontal_margin)
        }

        return Pair(width.toInt(), height.toInt())
    }

    fun interface RowFreezer {
        fun freeze(freeze: Boolean)
    }

    @JvmStatic
    fun findRelatedAdapter(
        mediaGroupAdapters: Map<Int, VideoGroupObjectAdapter>?,
        group: VideoGroup?,
        freezer: RowFreezer
    ): VideoGroupObjectAdapter? {
        if (group == null || mediaGroupAdapters == null) {
            return null
        }

        val mediaGroupId = group.getId()

        var existingAdapter = mediaGroupAdapters[mediaGroupId]

        // Find out could we continue an existing one (vertical scroll YouTube layout)
        if (existingAdapter == null) {
            val value = maxColsNum[if (group.isShorts()) R.dimen.shorts_card_width else R.dimen.card_width]
            val minAdapterSize = value?.toInt() ?: MIN_ADAPTER_SIZE

            for (adapter in mediaGroupAdapters.values) {
                if (canMergeWithGroup(adapter, group)) {
                    // Remain other rows of the same type untitled (usually the such rows share the same titles)
                    group.setTitle(null)

                    if (adapter.size() < minAdapterSize && group.getSize() < minAdapterSize) {
                        val missingCount = minAdapterSize - adapter.size()
                        if (group.getSize() > missingCount) {
                            // Split the group to match 'minAdapterSize'
                            val missingGroup = VideoGroup.from(group.getVideos().subList(0, missingCount))
                            missingGroup.setId(missingGroup.hashCode())
                            group.removeAllBefore(missingCount)
                            freezer.freeze(true)
                            adapter.add(missingGroup)
                            freezer.freeze(false)
                        } else {
                            existingAdapter = adapter // continue inside a caller
                        }
                        break
                    }
                }
            }
        }

        return existingAdapter
    }

    private fun canMergeWithGroup(adapter: VideoGroupObjectAdapter, group: VideoGroup): Boolean {
        if (adapter.isEmpty()) {
            return false
        }

        val lastGroup = adapter.getAll().get(adapter.size() - 1).getGroup()
        return lastGroup != null &&
            lastGroup.getMediaGroup() != null &&
            lastGroup.getMediaGroup().getNextPageKey() == null &&
            group.getMediaGroup() != null &&
            group.getMediaGroup().getNextPageKey() == null &&
            lastGroup.getType() == group.getType() &&
            lastGroup.isShorts() == group.isShorts() &&
            (Helpers.equals(lastGroup.getTitle(), group.getTitle()) || lastGroup.getTitle() == null) // we could set title to null in the previous iteration
    }

    /**
     * Down on a card with no card below it goes to the last card of the next row, when that row is shorter
     * (e.g. from the 3rd to 5th card of a row of five onto a row of two). The grid ignores it otherwise.
     */
    @JvmStatic
    fun enableDownToShorterRow(grid: VerticalGridView?, numColumns: Int) {
        enableDownToShorterRow(grid, numColumns, null)
    }

    /**
     * @param otherKeys the keys this doesn't take go to it first (the grid has one listener), null for none
     */
    @JvmStatic
    fun enableDownToShorterRow(
        grid: VerticalGridView?, numColumns: Int, @Nullable otherKeys: BaseGridView.OnKeyInterceptListener?
    ) {
        if (grid == null) {
            return
        }

        if (numColumns <= 1) {
            grid.setOnKeyInterceptListener(otherKeys)
            return
        }

        grid.setOnKeyInterceptListener { event ->
            if (event.keyCode != KeyEvent.KEYCODE_DPAD_DOWN) {
                return@setOnKeyInterceptListener otherKeys != null && otherKeys.onInterceptKeyEvent(event)
            }

            val adapter: RecyclerView.Adapter<*>? = grid.getAdapter()
            val selected = grid.getSelectedPosition()

            if (adapter == null || selected < 0) {
                return@setOnKeyInterceptListener false
            }

            val count = adapter.getItemCount()
            val hasCardBelow = selected + numColumns < count
            val isLastRow = selected / numColumns >= (count - 1) / numColumns

            if (hasCardBelow || isLastRow) {
                return@setOnKeyInterceptListener false
            }

            // The key comes down and up: move once, swallow both
            if (event.action == KeyEvent.ACTION_DOWN) {
                grid.setSelectedPositionSmooth(count - 1)
            }

            true
        }
    }
}
