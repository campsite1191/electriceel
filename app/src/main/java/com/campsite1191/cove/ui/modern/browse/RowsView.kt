package com.campsite1191.cove.ui.modern.browse

import android.annotation.SuppressLint
import android.content.Context
import android.view.View
import android.widget.FrameLayout
import androidx.leanback.widget.PresenterSelector
import androidx.leanback.widget.SinglePresenterSelector
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.presenter.interfaces.VideoGroupPresenter
import com.campsite1191.cove.ui.modern.widgets.CardPresenter

/**
 * Vertical list of shelves, the rows of a page: Compose content (see [ComposeRowsSection], which draws
 * the shelves with the modern theme and cards) behind the [Section] API its callers use.
 *
 * Kept as a thin host so callers keep one type for the rows: titles, per-row adapters and updates,
 * focus/selection, clicks and long clicks to the presenter, scrolling and position all live in the
 * Compose rows.
 */
@SuppressLint("ViewConstructor") // created from code with its presenter, never inflated from a layout
class RowsView(
    context: Context,
    presenter: VideoGroupPresenter,
    cardPresenter: PresenterSelector,
) : FrameLayout(context), Section {
    private val rows = ComposeRowsSection(context, presenter, cardPresenter)

    constructor(context: Context, presenter: VideoGroupPresenter, cardPresenter: CardPresenter) :
        this(context, presenter, SinglePresenterSelector(cardPresenter))

    constructor(context: Context, presenter: VideoGroupPresenter) :
        this(context, presenter, SinglePresenterSelector(CardPresenter()))

    init {
        addView(rows, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    override fun getView(): View {
        return this
    }

    /**
     * Start of shelf titles and tiles. Call before the first update.
     */
    fun setContentLeft(contentLeft: Int) {
        rows.setContentLeft(contentLeft)
    }

    /**
     * Pages without the navigation rail keep the same tile size in every shelf.
     */
    fun setEnlargeFocusedShelf(enlarge: Boolean) {
        rows.setEnlargeFocusedShelf(enlarge)
    }

    /**
     * Runs the action once the shelves are in place.
     */
    fun runWhenSettled(action: Runnable) {
        rows.runWhenSettled(action)
    }

    override fun update(group: VideoGroup?) {
        rows.update(group)
    }

    override fun clear() {
        rows.clear()
    }

    override fun isEmpty(): Boolean {
        return rows.isEmpty()
    }

    override fun getPosition(): Int {
        return rows.getPosition()
    }

    override fun setPosition(index: Int) {
        rows.setPosition(index)
    }

    override fun selectItem(item: Video?) {
        rows.selectItem(item)
    }

    override fun focusContent(): Boolean {
        return rows.focusContent()
    }
}
