package com.campsite1191.cove.presenter

import android.view.View
import android.view.ViewGroup
import androidx.leanback.widget.ListRowPresenter
import androidx.leanback.widget.RowPresenter
import com.campsite1191.cove.util.ViewUtil

/**
 * A [ListRowPresenter] that keeps a row's title hidden with its cards till their images are in (see [CardHold]).<br></br>
 * The classic playback path still draws its suggestions as Leanback rows ([androidx.leanback.widget.ListRow]s in a
 * [androidx.leanback.app.RowsSupportFragment], with Leanback card presenters), so it keeps this presenter. The modern
 * path no longer puts its suggestions in that host: they are Compose rows of the existing Compose card (see
 * ModernPlaybackFragment / PlaybackSuggestions), and only the controls row stays in the Leanback one.<br></br>
 * This is the part of the host that needs the row's bind lifecycle: the title views are children of the header the
 * presenter binds and unbinds, and they join the same [CardHold] batch as the cards bound with them. Laying out the next
 * item of a grid is a RecyclerView concern, done where the rows are set up (see [ViewUtil.preloadNextItem]).
 */
open class CustomListRowPresenter @JvmOverloads constructor(
    focusZoomFactor: Int = ViewUtil.FOCUS_ZOOM_FACTOR,
    useFocusDimmer: Boolean = ViewUtil.FOCUS_DIMMER_ENABLED
) : ListRowPresenter(focusZoomFactor, useFocusDimmer) {
    private var hold: CardHold? = null

    init {
        setSelectEffectEnabled(ViewUtil.ROW_SELECT_EFFECT_ENABLED)
    }

    /**
     * A new row shows its title together with its cards (see CardHold). Set before the rows are created.
     */
    fun enableImageHold(hold: CardHold) {
        this.hold = hold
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
    }
}
