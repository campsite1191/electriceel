package com.liskovsoft.smartyoutubetv2.tv.ui.modern.browse

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.View
import androidx.leanback.widget.BaseGridView
import androidx.leanback.widget.ItemBridgeAdapter
import androidx.leanback.widget.OnChildViewHolderSelectedListener
import androidx.leanback.widget.PresenterSelector
import androidx.leanback.widget.VerticalGridView
import androidx.recyclerview.widget.RecyclerView
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup
import com.liskovsoft.smartyoutubetv2.common.app.presenters.interfaces.VideoGroupPresenter
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData
import com.liskovsoft.smartyoutubetv2.tv.adapter.HeaderVideoGroupObjectAdapter
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil

/**
 * Channels: subscribed channels on the start side, uploads of the selected channel on the end side.
 *
 * Groups of the first column are the channels, groups of the second one the uploads.
 *
 * UI setting: the mic and the search box of the top bar filter the channels by name, like the field of the classic look (see
 * ModernBrowseFragment.isChannelsSearch).
 */
@SuppressLint("ViewConstructor") // created from code with its presenter, never inflated from a layout
class ModernChannelsView(
    context: Context,
    title: String,
    private val presenter: VideoGroupPresenter,
    cardPresenter: PresenterSelector,
) : ModernSideListView(context, title, presenter, cardPresenter) {
    private val list = VerticalGridView(context)
    private val channels = HeaderVideoGroupObjectAdapter(ModernChannelItemPresenter())
    private val handler = Handler(Looper.getMainLooper())
    private var selectedChannel: Video? = null
    private var shownChannel: Video? = null
    private var pendingPosition = -1
    private var pendingItem: Video? = null
    private val loadSelectedTask = Runnable { loadSelected() }

    /**
     * The text the channels are filtered by, null or empty while they're all shown. Only the channels whose name has the text
     * (empty: all of them). The first of them is selected and its uploads load, as the first channel's do: the list takes the
     * focus on it.
     */
    var filter: String? = null
        set(text) {
            field = text
            channels.filter(text)

            if (channels.size() > 0) {
                list.selectedPosition = 0
                selectedChannel = channelAt(0)
                handler.removeCallbacks(loadSelectedTask)
                handler.postDelayed(loadSelectedTask, SELECT_DELAY_MS)
            }
        }

    init {
        list.setNumColumns(1)
        list.isVerticalScrollBarEnabled = false
        list.windowAlignment = BaseGridView.WINDOW_ALIGN_BOTH_EDGE
        list.focusScrollStrategy = BaseGridView.FOCUS_SCROLL_ALIGNED

        val bridge = ItemBridgeAdapter(channels)
        bridge.setAdapterListener(object : ItemBridgeAdapter.AdapterListener() {
            override fun onBind(viewHolder: ItemBridgeAdapter.ViewHolder) {
                val channel = viewHolder.item as Video
                val view = viewHolder.itemView
                view.isActivated = isSame(channel, shownChannel)
                view.setOnClickListener { onChannelClicked(channel) }
                view.setOnLongClickListener {
                    presenter.onVideoItemLongClicked(channel)
                    true
                }
            }
        })
        list.adapter = bridge
        list.setOnChildViewHolderSelectedListener(object : OnChildViewHolderSelectedListener() {
            override fun onChildViewHolderSelected(
                parent: RecyclerView?,
                child: RecyclerView.ViewHolder?,
                position: Int,
                subposition: Int,
            ) {
                onChannelSelected(position)
            }
        })
        setColumn(list)
    }

    override fun update(group: VideoGroup?) {
        group ?: return

        when (group.position) {
            COLUMN_UPLOADS -> {
                mGrid.update(group)
                return
            }
            COLUMN_CHANNELS -> Unit
            else -> return
        }

        when (group.action) {
            VideoGroup.ACTION_REPLACE -> {
                // The uploads depend on the channels
                channels.clear()
                mGrid.clear()
                shownChannel = null
            }
            VideoGroup.ACTION_REMOVE -> {
                channels.remove(group)
                return
            }
            VideoGroup.ACTION_SYNC -> {
                channels.sync(group)
                return
            }
        }

        if (group.isEmpty()) {
            return
        }

        val first = isEmpty()
        channels.add(group)

        restorePosition()

        if (first) {
            showColumn()
            // The uploads of the first channel, like the classic look
            selectedChannel = channelAt(maxOf(list.selectedPosition, 0))
            handler.post(loadSelectedTask)
        }
    }

    override fun clear() {
        handler.removeCallbacks(loadSelectedTask)
        channels.clear()
        shownChannel = null
        super.clear()
    }

    override fun isEmpty(): Boolean = channels.all.isEmpty()

    override fun getPosition(): Int = list.selectedPosition

    override fun setPosition(index: Int) {
        pendingPosition = index
        pendingItem = null
        restorePosition()
    }

    override fun selectItem(item: Video?) {
        pendingItem = item
        pendingPosition = -1
        restorePosition()
    }

    override fun focusContent(): Boolean = if (isEmpty()) mGrid.focusContent() else list.requestFocus()

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        handler.removeCallbacks(loadSelectedTask)
    }

    private fun restorePosition() {
        val item = pendingItem

        if (item != null) {
            val index = channels.indexOfAlt(item)
            if (index != -1) {
                list.selectedPosition = index
                pendingItem = null
            }
        } else if (pendingPosition in 0 until channels.size()) {
            list.selectedPosition = pendingPosition
            pendingPosition = -1
        }
    }

    private fun onChannelSelected(position: Int) {
        if (position < 0 || position >= channels.size() || !list.hasFocus()) {
            return
        }

        val channel = channelAt(position) ?: return

        selectedChannel = channel
        handler.removeCallbacks(loadSelectedTask)
        handler.postDelayed(loadSelectedTask, SELECT_DELAY_MS)

        if (position > channels.size() - ViewUtil.GRID_SCROLL_CONTINUE_NUM && TextUtils.isEmpty(filter)) {
            presenter.onScrollEnd(channelAt(channels.size() - 1))
        }
    }

    private fun onChannelClicked(channel: Video) {
        handler.removeCallbacks(loadSelectedTask)

        // Opens the channel with auto load, loads its uploads without
        if (!isAutoLoad()) {
            setShownChannel(channel)
        }

        presenter.onVideoItemClicked(channel)
    }

    private fun loadSelected() {
        val channel = selectedChannel

        if (channel == null || isSame(channel, shownChannel)) {
            return
        }

        // Loads the uploads with auto load, clears them without
        setShownChannel(if (isAutoLoad()) channel else null)
        presenter.onVideoItemSelected(channel)
    }

    override fun reloadShown() {
        val channel = shownChannel ?: return

        if (isAutoLoad()) {
            presenter.onVideoItemSelected(channel)
        } else {
            presenter.onVideoItemClicked(channel)
        }
    }

    private fun isAutoLoad(): Boolean = MainUIData.instance(context).isUploadsAutoLoadEnabled

    override fun focusColumn(): Boolean = !isEmpty() && list.requestFocus()

    private fun channelAt(position: Int): Video? {
        val item = if (position in 0 until channels.size()) channels[position] else null
        return item as? Video
    }

    private fun setShownChannel(channel: Video?) {
        shownChannel = channel

        for (i in 0 until list.childCount) {
            val child = list.getChildAt(i)
            val holder = list.getChildViewHolder(child)
            if (holder is ItemBridgeAdapter.ViewHolder && holder.item is Video) {
                child.isActivated = isSame(holder.item as Video, channel)
            }
        }
    }

    private companion object {
        private const val COLUMN_CHANNELS = 0
        private const val COLUMN_UPLOADS = 1

        /**
         * Fast scrolling through the channels doesn't load every one of them.
         */
        private const val SELECT_DELAY_MS = 300L

        private fun isSame(first: Video?, second: Video?): Boolean =
            first != null && second != null && first == second
    }
}
