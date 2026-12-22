package com.campsite1191.cove.ui.modern.browse

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ProgressBar
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.viewinterop.AndroidView
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.presenter.interfaces.VideoGroupPresenter
import com.campsite1191.cove.R
import com.campsite1191.cove.ui.modern.common.ColorScheme
import com.campsite1191.cove.ui.modern.common.Spinner
import com.campsite1191.cove.ui.modern.common.StatePage
import com.campsite1191.cove.ui.modern.common.Theme
import com.campsite1191.cove.ui.modern.common.sentenceCase
import com.campsite1191.cove.ui.modern.compose.CoveTheme
import com.campsite1191.cove.ui.modern.widgets.CardPresenter

/**
 * Page with a title, a list on the start side and a videos grid on the end side (channels).<br></br>
 * The list is shown only when it's ready, the spinner covers the grid area only and the tiles fade in.
 *
 * The page chrome (title, divider, spinner, shifts) is Compose (see [SideListContent]); the grid and
 * the side column stay Views it hosts, since their own Compose content and focus handling live there.
 */
abstract class SideListView(
    context: Context,
    private val title: String,
    presenter: VideoGroupPresenter,
    cardPresenter: CardPresenter,
) : FrameLayout(context), Section, Section.LoadingHost {
    // Kept a field: the Java subclasses of this class read it
    @JvmField
    protected val mGrid: GridView
    private val column: FrameLayout
    private val spinner: ProgressBar
    private val gridShift: Int
    private val columnShift: Int
    private val gridLeft: Int
    private val columnsWidth: Int
    private val gridWidth: Int
    private var state: View? by mutableStateOf(null)
    private var columnReady: Boolean by mutableStateOf(false)
    private var collapsed: Boolean by mutableStateOf(false)
    private val showSpinnerRunnable = Runnable { spinner.visibility = View.VISIBLE }

    init {
        clipChildren = false
        val res = resources

        // Content starts below the top bar: compensate the browse content offset. The title is below the search group of the
        // top bar too, shown or not (see BrowseFragment.updateSearchGroup)
        val offsetTop = -res.getDimensionPixelSize(R.dimen.first_shelf_y)

        column = FrameLayout(context)
        column.clipChildren = false

        val gridLeft = res.getDimensionPixelSize(R.dimen.subs_grid_left)

        mGrid = GridView(context, presenter, cardPresenter)
        mGrid.setContentLeft(gridLeft)
        mGrid.setSoftReplace(true)
        // While the grid has the focus the list slides out and the grid takes the content start: every column is fully visible
        gridShift = res.getDimensionPixelSize(R.dimen.content_left) - gridLeft
        columnShift = -res.getDimensionPixelSize(R.dimen.subs_divider_left)
        gridWidth = gridLeft + mGrid.getColumnsWidth() + res.getDimensionPixelSize(R.dimen.tile_gap)

        // Centered on the grid columns
        spinner = Spinner.create(context)
        spinner.visibility = View.GONE

        this.gridLeft = gridLeft
        columnsWidth = gridWidth - gridLeft - res.getDimensionPixelSize(R.dimen.tile_gap)

        val composeView = ComposeView(context)
        composeView.clipChildren = false
        composeView.setContent { CoveTheme { SideListContent() } }
        addView(composeView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    /**
     * Empty or error state of the shown item (e.g. a channel without videos) in place of the videos: the list stays.
     */
    fun showState(state: View) {
        val hadFocus = mGrid.hasFocus() || this.state?.hasFocus() == true
        clearState()
        this.state = state
        state.setPadding(0, 0, 0, 0)
        state.layoutParams = ViewGroup.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        mGrid.visibility = View.INVISIBLE

        if (hadFocus && !StatePage.focus(state)) {
            focusColumn()
        }
    }

    fun clearState() {
        val state = this.state
        if (state != null) {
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
        // The grid is nested in Compose: the focused view can be one of its tiles rather than the grid itself
        updateCollapsed(isWithin(focused, mGrid))
    }

    /**
     * Grid focused: the list slides out to the start and the grid moves to the content start.
     */
    private fun updateCollapsed(collapsed: Boolean) {
        this.collapsed = collapsed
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

    /**
     * The page chrome in Compose: title, column and divider (sliding out while the grid is focused) and
     * the spinner over the grid. Sizes are the XML dimensions, converted to dp.
     */
    @Composable
    private fun SideListContent() {
        val context = LocalContext.current
        val density = LocalDensity.current
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val resources = context.resources

        fun dimen(id: Int): Dp = with(density) { resources.getDimension(id).toDp() }

        val contentOffset = -dimen(R.dimen.first_shelf_y)
        val columnTop = contentOffset + dimen(R.dimen.subs_column_top)
        val gridTop = contentOffset + dimen(R.dimen.subs_grid_top)

        val columnAlpha by animateFloatAsState(
            targetValue = if (collapsed || !columnReady) 0f else 1f,
            animationSpec = tween(durationMillis = if (collapsed) Theme.ANIM_SCROLL_MS else Theme.ANIM_FAST_MS),
            label = "columnAlpha",
        )
        val shift by animateFloatAsState(
            targetValue = if (collapsed) 1f else 0f,
            animationSpec = tween(durationMillis = Theme.ANIM_SCROLL_MS),
            label = "columnShift",
        )
        // The shifts are toward the start: to the right in a right-to-left language
        val columnTranslation = (if (rtl) -columnShift else columnShift) * shift
        val gridTranslation = (if (rtl) -gridShift else gridShift) * shift

        Box(Modifier.fillMaxSize()) {
            Text(
                text = title.sentenceCase() ?: "",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = with(density) { resources.getDimension(R.dimen.subs_title_size).toSp() },
                    fontWeight = FontWeight.Bold,
                ),
                color = Color(ColorScheme.textPrimary(context)),
                maxLines = 1,
                modifier = Modifier
                    .offset(y = contentOffset + dimen(R.dimen.subs_title_top))
                    .padding(start = dimen(R.dimen.subs_title_left)),
            )

            Box(
                modifier = Modifier
                    .offset(y = columnTop)
                    .padding(start = dimen(R.dimen.subs_column_left))
                    .width(dimen(R.dimen.subs_column_width))
                    .fillMaxHeight()
                    .graphicsLayer {
                        translationX = columnTranslation
                        alpha = columnAlpha
                    },
            ) {
                AndroidView(factory = { column }, modifier = Modifier.fillMaxSize())
            }

            Box(
                modifier = Modifier
                    .offset(y = columnTop)
                    .padding(start = dimen(R.dimen.subs_divider_left))
                    .width(dimen(R.dimen.rail_divider))
                    .fillMaxHeight()
                    .graphicsLayer {
                        translationX = columnTranslation
                        alpha = columnAlpha
                    }
                    .background(Color(ColorScheme.surface10(context))),
            )

            Box(
                modifier = Modifier
                    .offset(y = gridTop)
                    .width(with(density) { gridWidth.toDp() })
                    .fillMaxHeight()
                    .graphicsLayer { translationX = gridTranslation },
            ) {
                AndroidView(factory = { mGrid }, modifier = Modifier.fillMaxSize())
            }

            val shownState = state
            if (shownState != null) {
                key(shownState) {
                    AndroidView(
                        factory = { shownState },
                        modifier = Modifier
                            .offset(y = gridTop)
                            .padding(start = dimen(R.dimen.subs_grid_left))
                            .width(with(density) { columnsWidth.toDp() })
                            .fillMaxHeight(),
                    )
                }
            }

            AndroidView(
                factory = { spinner },
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(
                        start = with(density) {
                            (gridLeft + (columnsWidth - resources.getDimensionPixelSize(R.dimen.spinner_size)) / 2).toDp()
                        },
                    )
                    .size(with(density) { resources.getDimensionPixelSize(R.dimen.spinner_size).toDp() })
                    .graphicsLayer { translationX = gridTranslation },
            )
        }
    }

    private companion object {
        /**
         * Short loads don't show the spinner at all.
         */
        private const val SPINNER_DELAY_MS = 500L

        /**
         * Whether the focused view is the ancestor or one of its descendants: the grid's tiles are.
         */
        private fun isWithin(view: View?, ancestor: View): Boolean {
            var current = view
            while (current != null) {
                if (current === ancestor) {
                    return true
                }
                current = current.parent as? View
            }
            return false
        }
    }
}
