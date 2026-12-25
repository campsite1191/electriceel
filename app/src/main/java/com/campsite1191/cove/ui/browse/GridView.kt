package com.campsite1191.cove.ui.browse

import android.content.Context
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.unit.dp
import com.campsite1191.cove.R
import com.campsite1191.cove.browse.adapter.VideoGroupObjectAdapter
import com.campsite1191.cove.di.ShownVideoFilterEntryPoint
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.presenter.interfaces.VideoGroupPresenter
import com.campsite1191.cove.ui.components.Theme
import com.campsite1191.cove.ui.components.Tiles
import com.campsite1191.cove.ui.components.CoveTheme
import com.campsite1191.cove.ui.components.VideoCard
import com.campsite1191.cove.ui.components.videoKeys
import com.campsite1191.cove.ui.components.VideoCardKinds
import com.campsite1191.cove.util.ViewUtil
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Immutable
data class GridState(
    val videos: ImmutableList<Video> = persistentListOf(),
    val revision: Long = 0
)

internal data class GridFocusRequest(val index: Int, val generation: Long)
internal data class GridScrollRequest(val index: Int, val generation: Long)

/**
 * Grid section in Jetpack Compose: the groups' videos merged into one stream of tiles, wrapped in columns.
 * Supports the read-only grid and the host settings of the Cove grid (tile sizes, message, shorts and soft replace).
 */
class GridView(
    private val context: Context,
    private val presenter: VideoGroupPresenter
) : Section {
    private var scope = createScope()
    private val adapter = VideoGroupObjectAdapter()
    private val resources = context.resources
    private val gapPx = resources.getDimensionPixelSize(R.dimen.tile_gap)
    private val textAreaPx = resources.getDimensionPixelSize(R.dimen.tile_text_area)
    private val gridEndMarginPx = resources.getDimensionPixelSize(R.dimen.grid_end_margin)
    private val contentLeftPx = resources.getDimensionPixelSize(R.dimen.content_left)
    private val availableWidthPx = resources.displayMetrics.widthPixels - contentLeftPx - gridEndMarginPx
    private var tileWidthPx = 0
    private var tileHeightPx = 0
    private var columns = 1

    private val _state = MutableStateFlow(GridState())
    val state: StateFlow<GridState> = _state.asStateFlow()
    internal val focusRequests = MutableStateFlow<GridFocusRequest?>(null)
    internal val scrollRequests = MutableStateFlow<GridScrollRequest?>(null)
    private var focusGeneration = 0L
    private var scrollGeneration = 0L
    private var pendingPosition = -1
    private var pendingItem: Video? = null
    private var pendingFocusWhenReady = false
    private var softReplace = false

    internal var selectedIndex by mutableIntStateOf(0)
        private set
    internal var onAmbientColorChanged: (androidx.compose.ui.graphics.Color) -> Unit = {}
    internal var onFocusStateChanged: ((Boolean) -> Unit)? = null
    private var gridFocused = false
    val hasGridFocus: Boolean get() = gridFocused
    var activeFilter: FeedFilter = FeedFilter.ALL
        set(value) {
            if (field != value) {
                field = value
                selectedIndex = 0
                publish()
            }
        }
    val hasVisibleContent: Boolean
        get() = _state.value.videos.isNotEmpty()
    internal var contentStartPx by mutableIntStateOf(contentLeftPx)
        private set
    internal var messageText by mutableStateOf<String?>(null)
        private set
    internal var shortsGrid by mutableStateOf(false)
        private set
    internal var channelGrid by mutableStateOf(false)
        private set
    internal var stale by mutableStateOf(false)
        private set

    init {
        fitTiles(
            Tiles.size(context, R.dimen.tile_width_row),
            Tiles.size(context, R.dimen.tile_thumb_height_row)
        )
        adapter.updateOnFiltered { publish() }
    }

    @Composable
    override fun Content() {
        DisposableEffect(this) {
            ensureActive()
            onDispose { dispose() }
        }
        GridContent(this)
    }

    internal fun ensureActive() {
        if (!scope.isActive) {
            scope = createScope()
            publish()
        }
    }

    override fun dispose() {
        scope.cancel()
        gridFocused = false
    }

    private fun createScope() = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private fun fitTiles(width: Int, thumbHeight: Int) {
        columns = Tiles.columns(availableWidthPx, width, gapPx)
        tileWidthPx = width
        tileHeightPx = thumbHeight
    }

    /**
     * Explains the section above its tiles (e.g. Blocked AI Channels), as the legacy grid does.
     */
    fun updateMessage(message: String?) {
        this.messageText = message
    }

    /**
     * Vertical tiles, more columns.
     */
    fun updateShorts(shorts: Boolean) {
        if (!shorts) {
            return
        }
        shortsGrid = true
        fitTiles(Tiles.shortsWidth(context), Tiles.shortsHeight(context))
    }

    /**
     * Width of the columns (tiles and the gaps between them).
     */
    val columnsWidth: Int get() = columns * tileWidthPx + (columns - 1) * gapPx

    /**
     * Start of the first column. Call before the first update.
     */
    fun updateContentLeft(contentLeft: Int) {
        contentStartPx = contentLeft
    }

    /**
     * A replace keeps the old tiles, dimmed, until the new ones arrive (see onLoadFinished).
     */
    fun updateSoftReplace(soft: Boolean) {
        softReplace = soft
    }

    override fun update(group: VideoGroup?) {
        if (group == null) {
            return
        }

        val action = group.action

        if (action == VideoGroup.ACTION_REPLACE) {
            if (softReplace && !isEmpty()) {
                markStale()
            } else {
                clear()
            }
        } else if (action == VideoGroup.ACTION_REMOVE) {
            adapter.remove(group)
            ShownVideoFilterEntryPoint.from(context).apply()
            publish()
            return
        } else if (action == VideoGroup.ACTION_REMOVE_AUTHOR) {
            adapter.removeAuthor(group)
            publish()
            return
        } else if (action == VideoGroup.ACTION_SYNC) {
            adapter.sync(group)
            publish()
            return
        }

        if (group.isEmpty() && !group.hasHiddenCards()) {
            return
        }

        if (stale) {
            stale = false
            adapter.clear()
            selectedIndex = 0
        }

        if (isEmpty()) {
            applyContentKind(group)
        }

        adapter.add(group)
        restorePosition()
        publish()
    }

    private fun applyContentKind(group: VideoGroup) {
        val first = group.videos?.firstOrNull() ?: return

        if (VideoCardKinds.kindOf(first) != VideoCardKinds.KIND_CHANNEL || channelGrid) {
            return
        }

        channelGrid = true
        fitTiles(
            Tiles.size(context, R.dimen.channel_tile_size),
            Tiles.size(context, R.dimen.channel_tile_size)
        )
    }

    /**
     * Loading ended: drop the old tiles if nothing replaced them.
     */
    fun onLoadFinished() {
        if (stale) {
            stale = false
            adapter.clear()
            publish()
        }
    }

    override fun clear() {
        stale = false
        adapter.clear()
        selectedIndex = 0
        pendingPosition = -1
        pendingItem = null
        focusRequests.value = null
        publish()
    }

    private fun markStale() {
        stale = true
    }

    override fun isEmpty(): Boolean = adapter.size() == 0

    override val positionValue: Int get() = selectedIndex

    override fun updatePosition(index: Int) {
        pendingPosition = index
        pendingItem = null
        restorePosition()
    }

    override fun selectItem(item: Video?) {
        pendingItem = item
        pendingPosition = -1
        restorePosition()
    }

    override fun focusContent(): Boolean {
        val visibleVideos = _state.value.videos
        if (visibleVideos.isEmpty()) {
            if (adapter.isEmpty()) {
                pendingFocusWhenReady = true
            }
            return false
        }

        val index = selectedIndex.coerceIn(0, visibleVideos.lastIndex)
        selectedIndex = index
        focusRequests.value = GridFocusRequest(index, ++focusGeneration)
        return true
    }

    fun isFocusInFirstRow(): Boolean = gridFocused && selectedIndex in 0 until columns

    override fun isAtStartEdge(): Boolean = columns > 0 && selectedIndex % columns == 0

    override fun isAtTopEdge(): Boolean = selectedIndex < columns

    private fun restorePosition() {
        val item = pendingItem
        if (item != null) {
            val index = adapter.indexOfAlt(item)
            if (index != -1) {
                selectedIndex = index
                pendingItem = null
                requestScroll(index)
                if (gridFocused) {
                    focusRequests.value = GridFocusRequest(index, ++focusGeneration)
                }
            }
        } else if (pendingPosition >= 0 && pendingPosition < adapter.size()) {
            selectedIndex = pendingPosition
            pendingPosition = -1
            requestScroll(selectedIndex)
            if (gridFocused) {
                focusRequests.value = GridFocusRequest(selectedIndex, ++focusGeneration)
            }
        }
    }

    private fun requestScroll(index: Int) {
        scrollRequests.value = GridScrollRequest(index, ++scrollGeneration)
    }

    internal fun onFocusRequestHandled(index: Int) {
        val request = focusRequests.value
        if (request != null && request.index == index) {
            focusRequests.value = null
        }
    }

    internal fun onCardFocusChanged(index: Int, focused: Boolean) {
        val wasFocused = gridFocused
        if (focused) {
            gridFocused = true
            if (!wasFocused) {
                onFocusStateChanged?.invoke(true)
            }
            selectedIndex = index
            val visibleVideos = _state.value.videos
            val video = visibleVideos.getOrNull(index) ?: return
            presenter.onVideoItemSelected(video)

            if (index >= visibleVideos.size - ViewUtil.GRID_SCROLL_CONTINUE_NUM && adapter.size() > 0) {
                val last = adapter.get(adapter.size() - 1) as? Video
                if (last != null) {
                    presenter.onScrollEnd(last)
                }
            }
        } else if (selectedIndex == index) {
            gridFocused = false
            if (wasFocused) {
                onFocusStateChanged?.invoke(false)
            }
        }
    }

    internal fun onCardClicked(video: Video) {
        presenter.onVideoItemClicked(video)
    }

    internal fun onCardLongClicked(video: Video) {
        presenter.onVideoItemLongClicked(video)
    }

    private fun publish() {
        if (!scope.isActive) {
            return
        }

        scope.launch {
            val filter = activeFilter
            val videos = if (filter == FeedFilter.ALL) {
                adapter.all.toImmutableList()
            } else {
                adapter.all.filter { filter.matches(it) }.toImmutableList()
            }
            _state.update { previous -> previous.copy(videos = videos, revision = previous.revision + 1) }

            if (selectedIndex >= videos.size && videos.isNotEmpty()) {
                selectedIndex = videos.lastIndex
            }

            if (pendingFocusWhenReady && videos.isNotEmpty()) {
                pendingFocusWhenReady = false
                focusContent()
            }
        }
    }

    internal fun columnCount(): Int = columns
    internal fun tileWidth(): Int = tileWidthPx
    internal fun tileHeight(): Int = tileHeightPx
    internal fun textAreaHeight(): Int = textAreaPx
}

@Composable
private fun GridContent(section: GridView) {
    val state by section.state.collectAsState()
    val focusRequest by section.focusRequests.collectAsState()
    val scrollRequest by section.scrollRequests.collectAsState()
    val density = LocalDensity.current
    val resources = LocalResources.current
    val gridState = rememberLazyGridState()
    fun dimenDp(id: Int) = with(density) { resources.getDimension(id).toDp() }

    val columns = section.columnCount()
    val tileWidthPx = section.tileWidth()
    val tileHeightPx = section.tileHeight()
    val gapPx = resources.getDimensionPixelSize(R.dimen.tile_gap)
    val textAreaDp = with(density) { section.textAreaHeight().toDp() }
    val topMarginDp = dimenDp(R.dimen.tile_top_margin)
    val shelfSpacingDp = dimenDp(R.dimen.shelf_spacing)
    val message = section.messageText
    val stale = section.stale
    val gridAlpha by animateFloatAsState(
        targetValue = if (stale) 0.5f else 1f,
        animationSpec = tween(Theme.ANIM_FAST_MS, easing = LinearEasing),
        label = "gridStale"
    )

    LaunchedEffect(scrollRequest) {
        val request = scrollRequest ?: return@LaunchedEffect
        if (request.index in state.videos.indices) {
            gridState.scrollToItem(request.index)
        }
    }

    val selectedRowStart = if (columns > 0 && state.videos.isNotEmpty()) {
        (section.selectedIndex.coerceIn(0, state.videos.lastIndex) / columns) * columns
    } else {
        -1
    }

    LaunchedEffect(selectedRowStart, columns, state.videos.size) {
        if (selectedRowStart !in state.videos.indices) {
            return@LaunchedEffect
        }
        // Another item of the row shown: nothing to scroll
        if (gridState.layoutInfo.visibleItemsInfo.any { it.index == selectedRowStart }) {
            return@LaunchedEffect
        }
        gridState.animateScrollToItem(selectedRowStart)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = gridAlpha }
    ) {
        val parentWidthPx = with(density) { maxWidth.roundToPx() }
        val endPaddingPx = (parentWidthPx - section.contentStartPx - (columns * tileWidthPx + (columns - 1).coerceAtLeast(0) * gapPx)).coerceAtLeast(0)
        val startDp = with(density) { section.contentStartPx.toDp() }
        val endDp = with(density) { endPaddingPx.toDp() }

        Column(modifier = Modifier.fillMaxSize()) {
            if (!message.isNullOrEmpty()) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = startDp, end = dimenDp(R.dimen.grid_end_margin), top = topMarginDp)
                )
            }

            // Stable keys for the items: an index would hand one video's state to another when the grid changes
            // One snapshot for the keys and the items: the state can change while the grid composes, and
            // a key lambda left from another frame would index past its keys (IndexOutOfBoundsException)
            val videos = state.videos
            if (section.activeFilter != FeedFilter.ALL && videos.isEmpty() && !section.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = resources.getString(R.string.browse_filter_empty, section.activeFilter.label.lowercase()),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val keys = remember(videos) { videoKeys(videos) }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    state = gridState,
                    contentPadding = PaddingValues(start = startDp, end = endDp, top = maxOf(topMarginDp, 12.dp), bottom = 32.dp),
                    horizontalArrangement = Arrangement.spacedBy(with(density) { gapPx.toDp() }),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(
                        count = videos.size,
                        key = { index -> keys[index] }
                    ) { index ->
                        val video = videos[index]
                        val requester = remember(index) { FocusRequester() }
                        val isTarget = focusRequest?.index == index

                        LaunchedEffect(isTarget, index, focusRequest?.generation) {
                            if (!isTarget) {
                                return@LaunchedEffect
                            }
                            repeat(15) {
                                try {
                                    requester.requestFocus()
                                    section.onFocusRequestHandled(index)
                                    return@LaunchedEffect
                                } catch (e: IllegalStateException) {
                                    withFrameNanos { }
                                }
                            }
                        }

                        VideoCard(
                            video = video,
                            thumbWidth = with(density) { section.tileWidth().toDp() },
                            thumbHeight = with(density) { section.tileHeight().toDp() },
                            textAreaHeight = textAreaDp,
                            revision = state.revision,
                            onClick = { section.onCardClicked(video) },
                            onLongClick = { section.onCardLongClicked(video) },
                            onFocusChanged = { focused -> section.onCardFocusChanged(index, focused) },
                            focusRequester = requester,
                            onDominantColor = section.onAmbientColorChanged
                        )
                    }
                }
            }
        }
    }
}
