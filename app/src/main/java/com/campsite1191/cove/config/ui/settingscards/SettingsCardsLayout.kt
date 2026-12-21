package com.campsite1191.cove.config.ui.settingscards

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import android.widget.TextView
import androidx.annotation.Nullable
import androidx.leanback.widget.VerticalGridView
import com.campsite1191.cove.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsItem
import kotlin.math.max
import kotlin.math.min

/**
 * The settings cards between their title and the description of the focused card, placed the same on every screen that has
 * them (the Settings section, a settings section on its own screen), so both land on the same pixels.<br></br>
 * The description is always two lines high at the bottom of the screen, and the grid ends above it (see settings_cards).
 * Whatever the number of rows, they stay where the grid scrolls three when the second has focus: the third row ends as far from
 * the description as the title starts from the top, and moving between three rows doesn't scroll them. The title moves up to a
 * row spacing above them. When it reaches the top of the screen, the rows stop under it instead.<br></br>
 * The search bar under the title, when it's shown (see SettingsSearchBar), is part of the title's block: the rows are a row
 * spacing below the bar.
 */
class SettingsCardsLayout private constructor(root: View, private val grid: VerticalGridView) {
    private val titleView: TextView = root.findViewById(R.id.settings_cards_title)
    private val descriptionView: TextView = root.findViewById(R.id.settings_cards_description)
    private val searchBar: View? = root.findViewById(R.id.settings_search)
    private val searchField: View? = root.findViewById(R.id.settings_search_field)
    private val searchGap: Int = root.resources.getDimensionPixelSize(R.dimen.settings_search_title_gap)
    private val defaultRowsTop: Int = grid.paddingTop
    private val defaultTitleTop: Int = titleView.paddingTop
    private val gridLocation = IntArray(2)
    private val titleLocation = IntArray(2)
    // Before the draw, so the rows and the title are drawn once, where they land
    private val onPreDraw = ViewTreeObserver.OnPreDrawListener { !update() }

    fun detach() {
        grid.viewTreeObserver.removeOnPreDrawListener(onPreDraw)
    }

    fun setTitle(title: CharSequence?) {
        titleView.text = title
    }

    /**
     * @param item the focused card, null for none: the description is emptied, its place stays
     */
    fun setDescription(@Nullable item: Any?) {
        val description = if (item is SettingsItem) item.description else null
        descriptionView.text = description
    }

    /**
     * @return a padding changed, the screen is laid out again before it's drawn
     */
    private fun update(): Boolean {
        if (grid.childCount == 0) {
            return false
        }

        val margin = defaultTitleTop
        val spacing = grid.verticalSpacing
        val threeRowsHeight = 3 * grid.getChildAt(0).height + 2 * spacing
        // The title's text, and the search bar under it when it's shown
        var titleHeight = titleView.height - titleView.paddingTop - titleView.paddingBottom

        if (searchBar != null && searchField != null && searchBar.visibility == View.VISIBLE) {
            titleHeight += searchGap + searchField.height
        }

        grid.getLocationInWindow(gridLocation)
        titleView.getLocationInWindow(titleLocation)
        val titleOffset = titleLocation[1] - gridLocation[1]

        var rowsTop = min(defaultRowsTop, grid.height - margin - threeRowsHeight)
        val titleTop = max(0, min(margin, rowsTop - spacing - titleHeight - titleOffset))
        rowsTop = max(rowsTop, titleOffset + titleTop + titleHeight + spacing)
        // Less than the margin when the rows stopped under the title. None when three don't fit: the third scrolls to the edge.
        val rowsBottom = max(0, min(margin, grid.height - rowsTop - threeRowsHeight))

        var isChanged = false

        if (grid.paddingTop != rowsTop || grid.paddingBottom != rowsBottom) {
            grid.setPaddingRelative(grid.paddingStart, rowsTop, grid.paddingEnd, rowsBottom)
            isChanged = true
        }

        if (titleView.paddingTop != titleTop) {
            titleView.setPaddingRelative(titleView.paddingStart, titleTop, titleView.paddingEnd, titleView.paddingBottom)
            isChanged = true
        }

        return isChanged
    }

    companion object {
        /**
         * @param gridView the view of the grid fragment
         * @return the view of the fragment: the grid under the title, above the description
         */
        @JvmStatic
        fun wrap(inflater: LayoutInflater, @Nullable container: ViewGroup?, gridView: View?): View {
            val root = inflater.inflate(R.layout.settings_cards, container, false)
            val gridContainer = root.findViewById<FrameLayout>(R.id.settings_cards_grid)
            gridContainer.addView(gridView!!, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

            return root
        }

        /**
         * Places the cards and the title until [detach]
         *
         * @param root the view made by [wrap]
         */
        @JvmStatic
        fun attach(root: View, grid: VerticalGridView): SettingsCardsLayout {
            val layout = SettingsCardsLayout(root, grid)
            grid.viewTreeObserver.addOnPreDrawListener(layout.onPreDraw)

            return layout
        }
    }
}
