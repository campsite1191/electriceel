package com.campsite1191.cove.ui.modern.browse

import android.annotation.SuppressLint
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.annotation.NonNull
import androidx.leanback.widget.BaseGridView
import androidx.leanback.widget.HorizontalGridView
import androidx.leanback.widget.ItemBridgeAdapter
import androidx.leanback.widget.OnChildViewHolderSelectedListener
import androidx.leanback.widget.PresenterSelector
import androidx.leanback.widget.SinglePresenterSelector
import androidx.leanback.widget.VerticalGridView
import androidx.recyclerview.widget.RecyclerView
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.presenter.interfaces.VideoGroupPresenter
import com.campsite1191.cove.R
import com.campsite1191.cove.browse.adapter.VideoGroupObjectAdapter
import com.campsite1191.cove.ui.modern.common.ColorScheme
import com.campsite1191.cove.ui.modern.common.Tiles
import com.campsite1191.cove.ui.modern.common.sentenceCase
import com.campsite1191.cove.ui.modern.widgets.CardPresenter
import com.campsite1191.cove.ui.modern.widgets.VideoCardView
import com.campsite1191.cove.util.RowContinuation
import kotlin.math.ceil

/**
 * Vertical list of shelves. The focused shelf is aligned to the top and shows bigger tiles,
 * the focused tile is aligned to the content start.
 */
@SuppressLint("ViewConstructor") // created from code with its presenter, never inflated from a layout
class RowsView(
    context: Context,
    private val presenter: VideoGroupPresenter,
    cardPresenter: PresenterSelector
) : FrameLayout(context), Section, ShelfListModel.Listener {
    private val shelvesView: VerticalGridView
    // Cards are shared by all the shelves: a new shelf reuses cards instead of inflating them
    private val cardPool = RecyclerView.RecycledViewPool()
    private val model = ShelfListModel(cardPresenter, this)
    private val adapter = ShelvesAdapter()
    private val continuation = RowContinuation()
    private var contentLeft: Int
    /** The focused shelf grows under the focus */
    private var enlargeFocusedShelf = true
    private val tileGap: Int
    private val focusedWidth: Int
    private val focusedThumbHeight: Int
    private val width: Int
    private val thumbHeight: Int
    private val textArea: Int
    private val tileTopMargin: Int
    private val ringRoom: Int
    private val channelSize: Int
    private val tabHeight: Int
    private val tabRingRoom: Int
    private val shortsWidth: Int
    private val shortsHeight: Int
    private val headerFocusedColor: Int
    private val headerColor: Int
    private var focusedShelf = 0
    private var pendingPosition = -1

    constructor(context: Context, presenter: VideoGroupPresenter, cardPresenter: CardPresenter) :
        this(context, presenter, SinglePresenterSelector(cardPresenter))

    constructor(context: Context, presenter: VideoGroupPresenter) :
        this(context, presenter, SinglePresenterSelector(CardPresenter()))

    init {
        // Shelves scrolled above the content top never show under the top bar
        clipChildren = true

        val res = resources
        contentLeft = res.getDimensionPixelSize(R.dimen.content_left)
        tileGap = res.getDimensionPixelSize(R.dimen.tile_gap)
        focusedWidth = Tiles.size(context, R.dimen.tile_width_focused_row)
        focusedThumbHeight = Tiles.size(context, R.dimen.tile_thumb_height_focused_row)
        width = Tiles.size(context, R.dimen.tile_width_row)
        thumbHeight = Tiles.size(context, R.dimen.tile_thumb_height_row)
        textArea = res.getDimensionPixelSize(R.dimen.tile_text_area)
        tileTopMargin = res.getDimensionPixelSize(R.dimen.tile_top_margin)
        ringRoom = 0
        channelSize = Tiles.size(context, R.dimen.channel_tile_size)
        tabHeight = Tiles.size(context, R.dimen.tab_tile_height)
        // The tabs of a channel's page have no text below their tiles: room there for the focus ring, in both skins
        tabRingRoom = ceil(res.getDimension(R.dimen.focus_ring_inset).toDouble()).toInt()
        shortsWidth = Tiles.shortsWidth(context)
        shortsHeight = Tiles.shortsHeight(context)
        // The headers keep the primary color without the focus: only the ring and the row growth show it
        headerFocusedColor = ColorScheme.textPrimary(context)
        headerColor = headerFocusedColor

        cardPool.setMaxRecycledViews(0, 30)
        shelvesView = VerticalGridView(context)
        shelvesView.clipChildren = false
        shelvesView.verticalSpacing = res.getDimensionPixelSize(R.dimen.shelf_spacing)
        shelvesView.windowAlignment = BaseGridView.WINDOW_ALIGN_NO_EDGE
        shelvesView.windowAlignmentOffset = 0
        shelvesView.windowAlignmentOffsetPercent = BaseGridView.WINDOW_ALIGN_OFFSET_PERCENT_DISABLED
        shelvesView.itemAlignmentOffset = 0
        shelvesView.itemAlignmentOffsetPercent = 0f
        shelvesView.adapter = adapter
        shelvesView.setOnChildViewHolderSelectedListener(object : OnChildViewHolderSelectedListener() {
            override fun onChildViewHolderSelected(
                parent: RecyclerView,
                child: RecyclerView.ViewHolder?,
                position: Int,
                subposition: Int
            ) {
                setFocusedShelf(position)
            }
        })

        addView(shelvesView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    override fun getView(): View {
        return this
    }

    /**
     * Start of shelf titles and tiles. Call before the first update.
     */
    fun setContentLeft(contentLeft: Int) {
        this.contentLeft = contentLeft
    }

    /**
     * Pages without the navigation rail keep the same tile size in every shelf.
     */
    fun setEnlargeFocusedShelf(enlarge: Boolean) {
        enlargeFocusedShelf = enlarge
    }

    override fun update(group: VideoGroup?) {
        model.apply(group ?: return)

        if (pendingPosition != -1 && pendingPosition < model.size()) {
            setPosition(pendingPosition)
        }
    }

    override fun clear() {
        model.clear()
        focusedShelf = 0
    }

    override fun isEmpty(): Boolean {
        return model.isEmpty()
    }

    /**
     * Runs the action once the shelves are in place: the ones just inserted fade in (see the item animator), at once when none does.
     * E.g. a page that shows with its shelves complete.
     */
    fun runWhenSettled(action: Runnable) {
        val animator = shelvesView.itemAnimator

        if (animator == null) {
            action.run()
        } else {
            animator.isRunning(RecyclerView.ItemAnimator.ItemAnimatorFinishedListener { action.run() })
        }
    }

    override fun getPosition(): Int {
        return shelvesView.selectedPosition
    }

    override fun setPosition(index: Int) {
        if (index < 0) {
            return
        }

        if (index < model.size()) {
            shelvesView.selectedPosition = index
            pendingPosition = -1
        } else {
            pendingPosition = index
        }
    }

    override fun selectItem(item: Video?) {
        // NOP: rows restore the shelf position only (same as classic rows)
    }

    override fun focusContent(): Boolean {
        return shelvesView.requestFocus()
    }

    override fun onShelfInserted(position: Int) {
        adapter.notifyItemInserted(position)
    }

    override fun onShelfRemoved(position: Int) {
        adapter.notifyItemRemoved(position)
    }

    @SuppressLint("NotifyDataSetChanged") // every shelf is gone
    override fun onShelvesCleared() {
        adapter.notifyDataSetChanged()
    }

    private fun setFocusedShelf(position: Int) {
        if (position == focusedShelf) {
            return
        }

        val previous = focusedShelf
        focusedShelf = position
        applyShelfState(previous)
        applyShelfState(position)
    }

    private fun applyShelfState(position: Int) {
        val holder = shelvesView.findViewHolderForAdapterPosition(position)

        if (holder is ShelfViewHolder) {
            holder.applyFocusedState(position == focusedShelf)
        }
    }

    private fun applyCardSize(view: View, isFocusedShelf: Boolean, isShorts: Boolean) {
        val focusedShelf = isFocusedShelf && enlargeFocusedShelf

        if (view is VideoCardView) {
            val width = if (isShorts) shortsWidth else if (focusedShelf) focusedWidth else this.width
            val thumbHeight = if (isShorts) shortsHeight else if (focusedShelf) focusedThumbHeight else this.thumbHeight
            view.setThumbSize(width, thumbHeight)
            val params = view.layoutParams
            if (params != null) {
                // A tab of a channel's page has its name in the tile
                params.height = view.thumbHeight + if (view.kind == VideoCardView.KIND_TAB) 0 else textArea
                view.layoutParams = params
            }
        }
    }

    private inner class ShelvesAdapter : RecyclerView.Adapter<ShelfViewHolder>() {
        @NonNull
        override fun onCreateViewHolder(@NonNull parent: ViewGroup, viewType: Int): ShelfViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.shelf, parent, false)
            return ShelfViewHolder(view)
        }

        override fun onBindViewHolder(@NonNull holder: ShelfViewHolder, position: Int) {
            holder.bind(model.get(position), position)
        }

        override fun onViewRecycled(@NonNull holder: ShelfViewHolder) {
            // Give the cards back to the shared pool
            holder.clearAdapter()
        }

        override fun getItemCount(): Int {
            return model.size()
        }
    }

    private inner class ShelfViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val title: TextView = view.findViewById(R.id.modern_shelf_title)
        private val itemsView: HorizontalGridView = view.findViewById(R.id.modern_shelf_items)

        fun clearAdapter() {
            itemsView.adapter = null
        }
        private var isFocused = false
        private var isShorts = false
        private var shelfPosition = 0

        init {
            itemsView.horizontalSpacing = tileGap
            itemsView.setRecycledViewPool(cardPool)
            // The row is clipped a little before the content start: room for the focus ring,
            // previous tiles never slide under the navigation rail
            val clipRoom = resources.getDimensionPixelSize(R.dimen.tile_clip_room)
            itemsView.setPaddingRelative(clipRoom, itemsView.paddingTop, itemsView.paddingEnd, ringRoom)
            val itemsParams = itemsView.layoutParams as ViewGroup.MarginLayoutParams
            itemsParams.marginStart = contentLeft - clipRoom
            itemsView.layoutParams = itemsParams
            val titleParams = title.layoutParams as ViewGroup.MarginLayoutParams
            titleParams.marginStart = contentLeft
            title.layoutParams = titleParams
            itemsView.windowAlignment = BaseGridView.WINDOW_ALIGN_NO_EDGE
            itemsView.windowAlignmentOffset = clipRoom
            itemsView.windowAlignmentOffsetPercent = BaseGridView.WINDOW_ALIGN_OFFSET_PERCENT_DISABLED
            itemsView.itemAlignmentOffset = 0
            itemsView.itemAlignmentOffsetPercent = 0f
            itemsView.setOnChildViewHolderSelectedListener(object : OnChildViewHolderSelectedListener() {
                override fun onChildViewHolderSelected(
                    parent: RecyclerView,
                    child: RecyclerView.ViewHolder?,
                    position: Int,
                    subposition: Int
                ) {
                    onItemSelected(position)
                }
            })
        }

        fun bind(shelf: ShelfListModel.Shelf, position: Int) {
            shelfPosition = position
            isShorts = shelf.isShorts
            title.text = shelf.title.sentenceCase()
            title.visibility = if (shelf.title == null) View.GONE else View.VISIBLE

            val bridge = ItemBridgeAdapter(shelf.adapter)
            bridge.setAdapterListener(object : ItemBridgeAdapter.AdapterListener() {
                override fun onBind(viewHolder: ItemBridgeAdapter.ViewHolder) {
                    applyCardSize(viewHolder.itemView, isFocused, isShorts)
                    viewHolder.itemView.setOnClickListener { presenter.onVideoItemClicked(viewHolder.item as Video) }
                }
            })
            itemsView.adapter = bridge
            applyFocusedState(position == focusedShelf)
        }

        fun applyFocusedState(focused: Boolean) {
            isFocused = focused
            title.setTextColor(if (focused) headerFocusedColor else headerColor)

            val big = focused && enlargeFocusedShelf
            val kind = shelfKind()
            // The tabs of a channel's page: their tiles, nothing below
            val rowHeight = if (kind == VideoCardView.KIND_TAB) tabHeight
                else (if (isShorts) shortsHeight else if (kind == VideoCardView.KIND_CHANNEL) channelSize else if (big) focusedThumbHeight else thumbHeight) + textArea
            itemsView.setRowHeight(rowHeight)
            // Below the tiles, room for the focus ring where nothing below them takes it (the row clips what's past its bottom).
            // Per shelf: a row is bound to shelves of other kinds.
            val ringRoom = if (kind == VideoCardView.KIND_TAB) tabRingRoom else this@RowsView.ringRoom
            if (itemsView.paddingBottom != ringRoom) {
                itemsView.setPaddingRelative(itemsView.paddingStart, itemsView.paddingTop, itemsView.paddingEnd, ringRoom)
            }
            val params = itemsView.layoutParams
            params.height = rowHeight + tileTopMargin + ringRoom
            itemsView.layoutParams = params

            for (i in 0 until itemsView.childCount) {
                applyCardSize(itemsView.getChildAt(i), focused, isShorts)
            }
        }

        /**
         * The kind of the tiles of the shelf, as its first one (e.g. a shelf of channels)
         */
        private fun shelfKind(): Int {
            val position = absoluteAdapterPosition

            if (position == RecyclerView.NO_POSITION || position >= model.size()) {
                return VideoCardView.KIND_VIDEO
            }

            val adapter = model.get(position).adapter
            return if (adapter.size() > 0) VideoCardView.kindOf(adapter.get(0) as Video) else VideoCardView.KIND_VIDEO
        }

        private fun onItemSelected(position: Int) {
            val shelfPosition = absoluteAdapterPosition

            if (shelfPosition == RecyclerView.NO_POSITION || shelfPosition >= model.size() || !itemsView.hasFocus()) {
                return
            }

            val shelf = model.get(shelfPosition)

            if (position < 0 || position >= shelf.adapter.size()) {
                return
            }

            val video = shelf.adapter.get(position) as Video
            presenter.onVideoItemSelected(video)

            // As the classic rows (see RowContinuation): moving right, the next page is loaded well before the end
            val last = shelf.adapter.get(shelf.adapter.size() - 1) as Video
            val continuation = continuation.onItemSelected(shelf.adapter, position)

            if (continuation == RowContinuation.END) {
                presenter.onScrollEnd(last)
            } else if (continuation == RowContinuation.NEAR_END) {
                presenter.onScrollNearEnd(last)
            }
        }
    }
}
