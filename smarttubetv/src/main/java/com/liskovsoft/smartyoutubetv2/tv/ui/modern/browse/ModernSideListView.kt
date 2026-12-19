package com.liskovsoft.smartyoutubetv2.tv.ui.modern.browse

import android.content.Context
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.leanback.widget.PresenterSelector
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.app.presenters.interfaces.VideoGroupPresenter
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernRtl
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernSpinner
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernStatePage
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernText
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernTheme

/**
 * Page with a title, a list on the start side and a videos grid on the end side (channels).<br></br>
 * The list is shown only when it's ready, the spinner covers the grid area only and the tiles fade in.
 */
abstract class ModernSideListView(
    context: Context,
    title: String,
    presenter: VideoGroupPresenter,
    cardPresenter: PresenterSelector,
) : FrameLayout(context), ModernSection, ModernSection.LoadingHost {
    // Kept a field: the Java subclasses of this class read it
    @JvmField
    protected val mGrid: ModernGridView
    private val column: FrameLayout
    private val divider: View
    private val spinner: ProgressBar
    private val gridShift: Int
    private val columnShift: Int
    private val gridLeft: Int
    private val gridTop: Int
    private val columnsWidth: Int
    private var state: View? = null
    private var columnReady = false
    private var collapsed = false
    private val showSpinnerRunnable = Runnable { spinner.visibility = View.VISIBLE }

    init {
        clipChildren = false
        val res = resources

        // Content starts below the top bar: compensate the browse content offset. The title is below the search group of the
        // top bar too, shown or not (see ModernBrowseFragment.updateSearchGroup)
        val offsetTop = -res.getDimensionPixelSize(R.dimen.modern_first_shelf_y)

        val titleView = TextView(context)
        titleView.text = ModernText.sentenceCase(title)
        titleView.setTextColor(ModernColorScheme.textPrimary(context))
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(R.dimen.modern_subs_title_size))
        titleView.setTypeface(titleView.typeface, Typeface.BOLD)
        titleView.includeFontPadding = false
        val titleParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
        titleParams.marginStart = res.getDimensionPixelSize(R.dimen.modern_subs_title_left)
        titleParams.topMargin = offsetTop + res.getDimensionPixelSize(R.dimen.modern_subs_title_top)
        addView(titleView, titleParams)

        column = FrameLayout(context)
        column.alpha = 0f
        val columnParams = LayoutParams(res.getDimensionPixelSize(R.dimen.modern_subs_column_width), LayoutParams.MATCH_PARENT)
        columnParams.marginStart = res.getDimensionPixelSize(R.dimen.modern_subs_column_left)
        columnParams.topMargin = offsetTop + res.getDimensionPixelSize(R.dimen.modern_subs_column_top)
        addView(column, columnParams)

        divider = View(context)
        divider.setBackgroundColor(ModernColorScheme.surface10(context))
        divider.alpha = 0f
        val dividerParams = LayoutParams(res.getDimensionPixelSize(R.dimen.modern_rail_divider), LayoutParams.MATCH_PARENT)
        dividerParams.marginStart = res.getDimensionPixelSize(R.dimen.modern_subs_divider_left)
        dividerParams.topMargin = columnParams.topMargin
        addView(divider, dividerParams)

        val gridLeft = res.getDimensionPixelSize(R.dimen.modern_subs_grid_left)
        val gridTop = offsetTop + res.getDimensionPixelSize(R.dimen.modern_subs_grid_top)

        mGrid = ModernGridView(context, presenter, cardPresenter)
        mGrid.setContentLeft(gridLeft)
        mGrid.setSoftReplace(true)
        // While the grid has the focus the list slides out and the grid takes the content start: every column is fully visible
        gridShift = res.getDimensionPixelSize(R.dimen.modern_content_left) - gridLeft
        columnShift = -res.getDimensionPixelSize(R.dimen.modern_subs_divider_left)
        val gridWidth = gridLeft + mGrid.getColumnsWidth() + res.getDimensionPixelSize(R.dimen.modern_tile_gap)
        val gridParams = LayoutParams(gridWidth, LayoutParams.MATCH_PARENT)
        gridParams.topMargin = gridTop
        addView(mGrid, gridParams)

        // Centered on the grid columns
        spinner = ModernSpinner.create(context)
        spinner.visibility = View.GONE
        val spinnerSize = res.getDimensionPixelSize(R.dimen.modern_spinner_size)
        val spinnerParams = LayoutParams(spinnerSize, spinnerSize, Gravity.CENTER_VERTICAL or Gravity.START)
        val columnsWidth = gridWidth - gridLeft - res.getDimensionPixelSize(R.dimen.modern_tile_gap)
        spinnerParams.marginStart = gridLeft + (columnsWidth - spinnerSize) / 2
        addView(spinner, spinnerParams)

        this.gridLeft = gridLeft
        this.gridTop = gridTop
        this.columnsWidth = columnsWidth
    }

    /**
     * Empty or error state of the shown item (e.g. a channel without videos) in place of the videos: the list stays.
     */
    fun showState(state: View) {
        val hadFocus = mGrid.hasFocus() || this.state?.hasFocus() == true
        clearState()
        this.state = state
        state.setPadding(0, 0, 0, 0)
        val params = LayoutParams(columnsWidth, LayoutParams.MATCH_PARENT)
        params.marginStart = gridLeft
        params.topMargin = gridTop
        addView(state, params)
        mGrid.visibility = View.INVISIBLE

        if (hadFocus && !ModernStatePage.focus(state)) {
            focusColumn()
        }
    }

    fun clearState() {
        val state = this.state
        if (state != null) {
            removeView(state)
            this.state = null
            mGrid.visibility = View.VISIBLE
        }
    }

    fun hasState(): Boolean = state != null

    /**
     * Loads again the item shown in the grid ("Try again" of the state).
     */
    abstract fun reloadShown()

    override fun requestChildFocus(child: View?, focused: View?) {
        super.requestChildFocus(child, focused)
        setCollapsed(child == mGrid)
    }

    /**
     * Grid focused: the list slides out to the start and the grid moves to the content start.
     */
    private fun setCollapsed(collapsed: Boolean) {
        if (this.collapsed == collapsed) {
            return
        }

        this.collapsed = collapsed
        val columnAlpha = if (collapsed || !columnReady) 0f else 1f
        // The shifts are toward the start: to the right in a right-to-left language
        val columnShift = ModernRtl.towardEnd(this, if (collapsed) this.columnShift.toFloat() else 0f)
        val gridShift = ModernRtl.towardEnd(this, if (collapsed) this.gridShift.toFloat() else 0f)
        animateTo(column, columnShift, columnAlpha)
        animateTo(divider, columnShift, columnAlpha)
        animateTo(mGrid, gridShift, 1f)
        animateTo(spinner, gridShift, 1f)
    }

    /**
     * The view of the start side list.
     */
    protected fun setColumn(column: View) {
        this.column.addView(column, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    /**
     * The list is complete: show it.
     */
    protected fun showColumn() {
        if (columnReady) {
            return
        }

        columnReady = true

        if (!collapsed) {
            column.animate().alpha(1f).setDuration(ModernTheme.ANIM_FAST_MS.toLong()).interpolator = ModernTheme.fadeInterpolator()
            divider.animate().alpha(1f).setDuration(ModernTheme.ANIM_FAST_MS.toLong()).interpolator = ModernTheme.fadeInterpolator()
        }
    }

    /**
     * The start key from the first grid column goes to the list, not to the rail.
     * @return true if the focus moved
     */
    fun onStartEdge(): Boolean {
        return mGrid.hasFocus() && isColumnShown() && focusColumn()
    }

    protected abstract fun focusColumn(): Boolean

    fun isColumnShown(): Boolean = columnReady

    override fun showLoading(show: Boolean) {
        removeCallbacks(showSpinnerRunnable)

        if (show) {
            postDelayed(showSpinnerRunnable, SPINNER_DELAY_MS)
        } else {
            spinner.visibility = View.GONE
            mGrid.onLoadFinished()
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        removeCallbacks(showSpinnerRunnable)
    }

    override fun getView(): View = this

    override fun clear() {
        clearState()
        mGrid.clear()
    }

    override fun isEmpty(): Boolean = mGrid.isEmpty()

    override fun getPosition(): Int = mGrid.getPosition()

    override fun setPosition(index: Int) {
        mGrid.setPosition(index)
    }

    override fun selectItem(item: Video?) {
        mGrid.selectItem(item)
    }

    private companion object {
        /**
         * Short loads don't show the spinner at all.
         */
        private const val SPINNER_DELAY_MS = 500L

        private fun animateTo(view: View, translationX: Float, alpha: Float) {
            view.animate().translationX(translationX).alpha(alpha)
                .setDuration(ModernTheme.ANIM_SCROLL_MS.toLong()).interpolator = ModernTheme.scrollInterpolator()
        }
    }
}
