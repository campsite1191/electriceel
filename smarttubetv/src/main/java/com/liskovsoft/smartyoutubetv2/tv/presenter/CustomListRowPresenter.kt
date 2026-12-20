package com.liskovsoft.smartyoutubetv2.tv.presenter

import android.view.View
import android.view.ViewGroup
import android.view.ViewParent
import androidx.leanback.widget.ListRowPresenter
import androidx.leanback.widget.RowPresenter
import androidx.leanback.widget.VerticalGridView
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil
import java.util.Collections
import java.util.WeakHashMap

open class CustomListRowPresenter @JvmOverloads constructor(
    focusZoomFactor: Int = ViewUtil.FOCUS_ZOOM_FACTOR,
    useFocusDimmer: Boolean = ViewUtil.FOCUS_DIMMER_ENABLED
) : ListRowPresenter(focusZoomFactor, useFocusDimmer) {
    private var hold: CardHold? = null
    // The lists of the rows that lay out a row past their ends (see onRowViewAttachedToWindow)
    private val preloadedLists: MutableSet<VerticalGridView> =
        Collections.newSetFromMap(WeakHashMap<VerticalGridView, Boolean>())

    init {
        setSelectEffectEnabled(ViewUtil.ROW_SELECT_EFFECT_ENABLED)
    }

    /**
     * A new row shows its title together with its cards (see CardHold), and the cards and the rows next to the shown ones
     * are bound before they scroll in. Set before the rows are created.
     */
    fun enableImageHold(hold: CardHold) {
        this.hold = hold
    }

    override fun initializeRowViewHolder(holder: RowPresenter.ViewHolder) {
        super.initializeRowViewHolder(holder)

        hold?.let {
            ViewUtil.preloadNextItem((holder as ViewHolder).gridView)
        }
    }

    override fun onBindRowViewHolder(holder: RowPresenter.ViewHolder, item: Any?) {
        // Bound again in place (e.g. its cards changed): its title is shown, so it isn't hidden
        val isNewRow = holder.rowObject !== item

        super.onBindRowViewHolder(holder, item)

        val hold = hold
        if (hold != null && isNewRow) {
            for (titleView in getTitleViews(holder)) {
                hold.holdWith(titleView)
            }
        }
    }

    override fun onUnbindRowViewHolder(holder: RowPresenter.ViewHolder) {
        val hold = hold
        if (hold != null) {
            for (titleView in getTitleViews(holder)) {
                hold.drop(titleView)
            }
        }

        super.onUnbindRowViewHolder(holder)
    }

    override fun onRowViewAttachedToWindow(holder: RowPresenter.ViewHolder) {
        super.onRowViewAttachedToWindow(holder)

        val rowsList = if (hold != null) findRowsList(holder.view) else null

        if (rowsList != null && preloadedLists.add(rowsList)) {
            ViewUtil.preloadNextItem(rowsList)
        }
    }

    private companion object {
        /**
         * The title and the description of the row, not the header that holds them: leanback sets the alpha of the header
         * (the select level, see RowHeaderPresenter) and its visibility (the entrance transition, the expanded state, see RowPresenter)
         */
        private fun getTitleViews(holder: RowPresenter.ViewHolder): Array<View> {
            val header = holder.headerViewHolder?.view

            if (header !is ViewGroup) {
                return emptyArray()
            }

            return Array(header.childCount) { header.getChildAt(it) }
        }

        private fun findRowsList(rowView: View): VerticalGridView? {
            var parent: ViewParent? = rowView.parent

            while (parent != null && parent !is VerticalGridView) {
                parent = parent.parent
            }

            return parent as VerticalGridView?
        }
    }
}
