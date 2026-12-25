@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class
)

package com.campsite1191.cove.ui.browse

import android.content.Context
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.campsite1191.cove.R
import com.campsite1191.cove.browse.adapter.VideoGroupObjectAdapter
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.presenter.interfaces.VideoGroupPresenter
import com.campsite1191.cove.ui.components.Tiles
import com.campsite1191.cove.ui.components.sentenceCase
import com.campsite1191.cove.ui.components.CoveTheme
import com.campsite1191.cove.ui.components.VideoCard
import com.campsite1191.cove.ui.components.videoKeys
import com.campsite1191.cove.ui.components.VideoCardKinds
import com.campsite1191.cove.util.RowContinuation
import java.util.IdentityHashMap
import kotlin.math.ceil
import kotlin.math.roundToInt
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

/**
 * One shelf of the rows section, as Compose renders it: an immutable snapshot of the adapter's videos.
 */
@Immutable
data class ComposeShelf(
    val key: Int,
    val title: String?,
    val shorts: Boolean,
    val videos: ImmutableList<Video>
)

@Immutable
data class RowsState(
    val shelves: ImmutableList<ComposeShelf> = persistentListOf(),
    val focusedShelf: Int = 0,
    val revision: Long = 0
)

internal data class FocusRequest(val key: String, val generation: Long)

private val NoOpBringIntoViewSpec = object : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = 0f
}

/**
 * The Cove rows section (the home page and the other lists of shelves) in Jetpack Compose, with
 * its state in a StateFlow: ShelfListModel applies the VideoGroup actions, every change publishes
 * an immutable snapshot the content collects.
 */
class ComposeRowsSection(
    private val context: Context,
    private val presenter: VideoGroupPresenter
) : Section {
    private val resources = context.resources
    private var scope = createScope()
    private var applyingModel = false
    private val model = ShelfListModel(object : ShelfListModel.Listener {
        override fun onShelfInserted(position: Int) = publishFromModel()
        override fun onShelfRemoved(position: Int) = publishFromModel()
        override fun onShelvesCleared() = publishFromModel()
        override fun onShelfChanged() = publishFromModel()
    })
    private val continuation = RowContinuation()
    private val _state = MutableStateFlow(RowsState())
    val state: StateFlow<RowsState> = _state.asStateFlow()
    internal val focusRequests = MutableStateFlow<FocusRequest?>(null)
    internal var shelfHeaderInTopBar = false
    internal var onActiveShelfTitleChanged: (String?) -> Unit = {}
    internal var onAmbientColorChanged: (androidx.compose.ui.graphics.Color) -> Unit = {}
    internal var tileSizeScale = 1f
    private var contentLeftPx by mutableIntStateOf(resources.getDimensionPixelSize(R.dimen.content_left))
    private var enlargeShelf by mutableStateOf(false)
    private var pendingPosition = -1
    private var pendingFocusWhenReady = false
    private var focusGeneration = 0L
    private var focusedShelfIndex = 0
    private var visibleShelfIndex = 0
    private var focusedItemIndex = 0
    private var focusedCardKey: String? = null
    private val lastFocusedItemByShelf = mutableMapOf<Int, Int>()
    var activeFilter: FeedFilter = FeedFilter.ALL
        set(value) {
            if (field != value) {
                field = value
                publish()
            }
        }
    val hasVisibleContent: Boolean
        get() = _state.value.shelves.isNotEmpty()
    private val shelfIds = IdentityHashMap<Any, Int>()
    private val adaptersByShelfKey = HashMap<Int, VideoGroupObjectAdapter>()
    private var nextShelfId = 0

    /** A card of the rendered rows currently has the focus (including the direct-Compose Search host). */
    val hasCardFocus: Boolean
        get() = focusedCardKey != null

    private fun createScope() = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Composable
    override fun Content() {
        DisposableEffect(this) {
            ensureActive()
            onDispose { dispose() }
        }
        RowsContent(this)
    }

    internal fun ensureActive() {
        if (!scope.isActive) {
            scope = createScope()
            publish()
        }
    }

    internal fun scaleTileSize(pixels: Int): Int = (pixels * tileSizeScale).roundToInt()

    override fun update(group: VideoGroup?) {
        if (group == null) {
            return
        }

        applyingModel = true
        try {
            model.apply(group)
        } finally {
            applyingModel = false
        }
        publish()

        if (pendingPosition != -1 && pendingPosition < model.size()) {
            updatePosition(pendingPosition)
        }
    }

    override fun clear() {
        applyingModel = true
        try {
            model.clear()
        } finally {
            applyingModel = false
        }
        publish()
        focusedShelfIndex = 0
        focusedItemIndex = 0
        focusedCardKey = null
        lastFocusedItemByShelf.clear()
        adaptersByShelfKey.clear()
        _state.update { it.copy(focusedShelf = 0) }
    }

    /**
     * Releases the publishing scope of a section rendered directly in another Compose host.
     */
    override fun dispose() {
        scope.cancel()
        focusedCardKey = null
    }

    override fun isEmpty(): Boolean = model.isEmpty()

    override val positionValue: Int get() = _state.value.focusedShelf

    override fun updatePosition(index: Int) {
        if (index < 0) {
            return
        }

        if (index < model.size()) {
            pendingPosition = -1
            focusedShelfIndex = index
            _state.update { it.copy(focusedShelf = index) }
        } else {
            pendingPosition = index
        }
    }

    override fun selectItem(item: Video?) = Unit

    override fun focusContent(): Boolean {
        val current = _state.value

        if (current.shelves.isEmpty()) {
            pendingFocusWhenReady = true
            return false
        }

        val shelfIndex = current.focusedShelf.coerceIn(0, current.shelves.lastIndex)
        val shelf = current.shelves[shelfIndex]
        val rememberedItem = lastFocusedItemByShelf[shelf.key] ?: 0
        val itemIndex = rememberedItem.coerceIn(0, (shelf.videos.size - 1).coerceAtLeast(0))
        val key = "${shelf.key}:$itemIndex"
        focusRequests.value = FocusRequest(key, ++focusGeneration)
        return true
    }

    /**
     * Pages without the navigation rail keep the same tile size in every shelf.
     */
    fun updateEnlargeFocusedShelf(enlarge: Boolean) {
        enlargeShelf = enlarge
    }

    fun updateContentLeft(contentLeft: Int) {
        contentLeftPx = contentLeft
    }

    fun runWhenSettled(action: Runnable) {
        action.run()
    }

    internal val contentLeft: Int get() = contentLeftPx
    internal val enlargeFocused: Boolean get() = enlargeShelf

    internal fun onFocusRequestHandled(key: String) {
        val request = focusRequests.value
        if (request != null && request.key == key) {
            focusRequests.value = null
        }
    }

    internal fun onCardFocused(shelfIndex: Int, shelf: ComposeShelf, itemIndex: Int, video: Video) {
        focusedShelfIndex = shelfIndex
        focusedItemIndex = itemIndex
        lastFocusedItemByShelf[shelf.key] = itemIndex

        if (_state.value.focusedShelf != shelfIndex) {
            _state.update { it.copy(focusedShelf = shelfIndex) }
        }

        val request = focusRequests.value
        if (request != null && request.key == "${shelf.key}:$itemIndex") {
            focusRequests.value = null
        }

        presenter.onVideoItemSelected(video)

        val last = shelf.videos.lastOrNull()
        val adapter = adaptersByShelfKey[shelf.key]
        if (last != null && adapter != null) {
            when (continuation.onItemSelected(adapter, itemIndex)) {
                RowContinuation.END -> presenter.onScrollEnd(last)
                RowContinuation.NEAR_END -> presenter.onScrollNearEnd(last)
            }
        }
    }

    internal fun onCardFocusChanged(key: String, focused: Boolean) {
        if (focused) {
            focusedCardKey = key
        } else if (focusedCardKey == key) {
            focusedCardKey = null
        }
    }

    internal fun onCardClicked(video: Video) {
        presenter.onVideoItemClicked(video)
    }

    internal fun onCardLongClicked(video: Video) {
        presenter.onVideoItemLongClicked(video)
    }

    override fun isAtStartEdge(): Boolean = focusedItemIndex == 0

    override fun isAtTopEdge(): Boolean = focusedShelfIndex == 0

    fun isAtBottomEdge(): Boolean = focusedShelfIndex >= _state.value.shelves.lastIndex

    /**
     * Moves the focus one shelf up or down, keeping the remembered item of the target shelf
     * (or the same column on a shelf not visited yet), scrolling the rows to show it.
     */
    fun focusAdjacentShelf(delta: Int): Boolean {
        val shelves = _state.value.shelves
        if (shelves.isEmpty()) {
            return false
        }

        val targetIndex = focusedShelfIndex.coerceIn(0, shelves.lastIndex) + delta
        val shelf = shelves.getOrNull(targetIndex) ?: return false
        if (shelf.videos.isEmpty()) {
            return false
        }

        val remembered = lastFocusedItemByShelf[shelf.key]
        val itemIndex = (remembered ?: focusedItemIndex).coerceIn(0, shelf.videos.lastIndex)
        focusedShelfIndex = targetIndex
        focusedItemIndex = itemIndex
        _state.update { it.copy(focusedShelf = targetIndex) }
        focusRequests.value = FocusRequest("${shelf.key}:$itemIndex", ++focusGeneration)
        return true
    }

    /**
     * Moves focus horizontally within [shelfIndex] without letting 2D focus search escape to an adjacent shelf.
     */
    fun focusItemInShelf(shelfIndex: Int, itemIndex: Int): Boolean {
        val shelves = _state.value.shelves
        val shelf = shelves.getOrNull(shelfIndex) ?: return false
        if (shelf.videos.isEmpty()) {
            return false
        }

        val targetItem = itemIndex.coerceIn(0, shelf.videos.lastIndex)
        focusedShelfIndex = shelfIndex
        focusedItemIndex = targetItem
        lastFocusedItemByShelf[shelf.key] = targetItem
        if (_state.value.focusedShelf != shelfIndex) {
            _state.update { it.copy(focusedShelf = shelfIndex) }
        }
        focusRequests.value = FocusRequest("${shelf.key}:$targetItem", ++focusGeneration)
        return true
    }

    internal fun onVisibleShelfChanged(index: Int) {
        visibleShelfIndex = index.coerceAtLeast(0)
        notifyActiveShelfTitleChanged()
    }

    private fun notifyActiveShelfTitleChanged() {
        val state = _state.value
        val index = visibleShelfIndex.coerceIn(0, state.shelves.lastIndex.coerceAtLeast(0))
        onActiveShelfTitleChanged(state.shelves.getOrNull(index)?.title)
    }

    private fun publishFromModel() {
        if (!applyingModel) {
            publish()
        }
    }

    private fun publish() {
        if (!scope.isActive) {
            return
        }

        scope.launch {
            val nextAdapters = HashMap<Int, VideoGroupObjectAdapter>(model.size())
            val filter = activeFilter
            val shelves = (0 until model.size()).mapNotNull { index ->
                val shelf = model.get(index)
                val filteredVideos = if (filter == FeedFilter.ALL) {
                    shelf.adapter.all
                } else {
                    shelf.adapter.all.filter { filter.matches(it) }
                }
                if (filter != FeedFilter.ALL && filteredVideos.isEmpty()) {
                    return@mapNotNull null
                }
                // By adapter identity, numbered once: an identity hash can collide, and a lazy key must be unique
                val shelfKey = shelfIds.getOrPut(shelf.adapter) { nextShelfId++ }
                nextAdapters[shelfKey] = shelf.adapter
                ComposeShelf(
                    key = shelfKey,
                    title = shelf.title,
                    shorts = shelf.isShorts,
                    videos = filteredVideos.toImmutableList()
                )
            }.toImmutableList()
            adaptersByShelfKey.clear()
            adaptersByShelfKey.putAll(nextAdapters)

            _state.update { previous ->
                val focusedShelf = if (shelves.isEmpty()) 0 else previous.focusedShelf.coerceIn(0, shelves.lastIndex)
                previous.copy(
                    shelves = shelves,
                    focusedShelf = focusedShelf,
                    revision = previous.revision + 1
                )
            }
            notifyActiveShelfTitleChanged()

            if (pendingFocusWhenReady && shelves.isNotEmpty()) {
                pendingFocusWhenReady = false
                focusContent()
            }
        }
    }
}

@Composable
internal fun RowsContent(section: ComposeRowsSection) {
    val state by section.state.collectAsState()
    val focusRequest by section.focusRequests.collectAsState()
    val listState = rememberLazyListState()
    val resources = LocalResources.current
    val density = LocalDensity.current
    val shelfSpacing = with(density) { resources.getDimension(R.dimen.shelf_spacing).toDp() }
    val defaultBringIntoViewSpec = LocalBringIntoViewSpec.current

    LaunchedEffect(state.focusedShelf, state.shelves.isNotEmpty()) {
        if (state.shelves.isNotEmpty()) {
            val target = state.focusedShelf.coerceIn(0, state.shelves.lastIndex)
            if (listState.firstVisibleItemIndex != target || listState.firstVisibleItemScrollOffset != 0) {
                listState.animateScrollToItem(target)
            }
        }
    }

    LaunchedEffect(state.focusedShelf, state.shelves) {
        section.onVisibleShelfChanged(state.focusedShelf)
    }

    CompositionLocalProvider(LocalBringIntoViewSpec provides NoOpBringIntoViewSpec) {
        if (section.activeFilter != FeedFilter.ALL && state.shelves.isEmpty() && !section.isEmpty()) {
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
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(bottom = 32.dp),
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(shelfSpacing)
            ) {
                itemsIndexed(
                    items = state.shelves,
                    // The adapter isn't Bundle-saveable: a lazy item's key is saved with its state (SaveableStateHolder)
                    key = { _, shelf -> shelf.key }
                ) { index, shelf ->
                    CompositionLocalProvider(LocalBringIntoViewSpec provides defaultBringIntoViewSpec) {
                        ShelfRow(
                            section = section,
                            shelf = shelf,
                            shelfIndex = index,
                            enlargeRow = index == state.focusedShelf && section.enlargeFocused,
                            hideShelfHeader = section.shelfHeaderInTopBar && (index == 0 || index == state.focusedShelf),
                            revision = state.revision,
                            focusRequest = focusRequest
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShelfRow(
    section: ComposeRowsSection,
    shelf: ComposeShelf,
    shelfIndex: Int,
    enlargeRow: Boolean,
    hideShelfHeader: Boolean,
    revision: Long,
    focusRequest: FocusRequest?
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val resources = LocalResources.current
    fun dimenDp(id: Int): Dp = with(density) { resources.getDimension(id).toDp() }
    val listState = rememberLazyListState()
    // Stable keys for the items: an index would hand one video's state to another when the shelf changes
    // One snapshot for the keys and the items (see GridView)
    val shelfVideos = shelf.videos
    val keys = remember(shelfVideos) { videoKeys(shelfVideos) }
    var focusedItemIndex by remember { mutableIntStateOf(-1) }

    val contentLeft = with(density) { section.contentLeft.toDp() }
    val clipRoom = maxOf(with(density) { resources.getDimensionPixelSize(R.dimen.tile_clip_room).toDp() }, 12.dp)
    val gap = with(density) { resources.getDimensionPixelSize(R.dimen.tile_gap).toDp() }
    val topMargin = maxOf(with(density) { dimenDp(R.dimen.tile_top_margin) }, 12.dp)
    val textAreaHeight = with(density) { dimenDp(R.dimen.tile_text_area) }
    val shorts = shelf.shorts

    fun thumbnailHeightResource(video: Video): Int {
        val itemKind = VideoCardKinds.kindOf(video)
        return when {
            itemKind == VideoCardKinds.KIND_CHANNEL -> R.dimen.channel_tile_size
            itemKind == VideoCardKinds.KIND_TAB -> R.dimen.tab_tile_height
            shorts -> R.dimen.shorts_tile_height
            enlargeRow -> R.dimen.tile_thumb_height_focused_row
            else -> R.dimen.tile_thumb_height_row
        }
    }

    val thumbnailSlotHeight = remember(context, shelfVideos, shorts, enlargeRow, section.tileSizeScale, density) {
        shelfVideos.maxOfOrNull { video ->
            with(density) { section.scaleTileSize(Tiles.size(context, thumbnailHeightResource(video))).toDp() }
        } ?: 0.dp
    }
    val kind = shelf.videos.firstOrNull()?.let { VideoCardKinds.kindOf(it) } ?: VideoCardKinds.KIND_VIDEO
    val ringRoom = if (kind == VideoCardKinds.KIND_TAB) {
        with(density) { ceil(resources.getDimension(R.dimen.focus_ring_inset)).toDp() }
    } else {
        0.dp
    }
    val viewportStart = (contentLeft - clipRoom).coerceAtLeast(0.dp)

    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val startKey = if (isRtl) Key.DirectionRight else Key.DirectionLeft
    val endKey = if (isRtl) Key.DirectionLeft else Key.DirectionRight

    LaunchedEffect(focusRequest?.key, focusRequest?.generation, shelf.key) {
        val request = focusRequest ?: return@LaunchedEffect
        val prefix = "${shelf.key}:"
        if (request.key.startsWith(prefix)) {
            val index = request.key.removePrefix(prefix).toIntOrNull() ?: return@LaunchedEffect
            if (index in shelf.videos.indices) {
                listState.animateScrollToItem(index)
            }
        }
    }

    LaunchedEffect(focusedItemIndex) {
        if (focusedItemIndex in shelf.videos.indices && listState.firstVisibleItemIndex != focusedItemIndex) {
            listState.animateScrollToItem(focusedItemIndex)
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        val title = shelf.title
        if (title != null && !hideShelfHeader) {
            Text(
                text = title.sentenceCase() ?: "",
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(
                        start = contentLeft,
                        end = dimenDp(R.dimen.grid_end_margin),
                        top = dimenDp(R.dimen.shelf_header_top),
                        bottom = dimenDp(R.dimen.shelf_header_bottom)
                    )
            )
        }

        LazyRow(
            state = listState,
            contentPadding = PaddingValues(start = clipRoom, end = dimenDp(R.dimen.grid_end_margin), top = topMargin, bottom = maxOf(ringRoom, 12.dp)),
            horizontalArrangement = Arrangement.spacedBy(gap),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = viewportStart)
        ) {
            itemsIndexed(
                items = shelfVideos,
                key = { index, _ -> keys[index] }
            ) { itemIndex, video ->
                val kindOfVideo = VideoCardKinds.kindOf(video)
                val isChannel = kindOfVideo == VideoCardKinds.KIND_CHANNEL
                val isTab = kindOfVideo == VideoCardKinds.KIND_TAB
                val widthRes = when {
                    isChannel -> R.dimen.channel_tile_size
                    isTab -> R.dimen.tab_tile_width
                    shorts -> R.dimen.shorts_tile_width
                    enlargeRow -> R.dimen.tile_width_focused_row
                    else -> R.dimen.tile_width_row
                }
                val heightRes = thumbnailHeightResource(video)
                val cardWidth = with(density) { section.scaleTileSize(Tiles.size(context, widthRes)).toDp() }
                val thumbHeight = with(density) { section.scaleTileSize(Tiles.size(context, heightRes)).toDp() }
                val requesterKey = "${shelf.key}:$itemIndex"
                val requester = remember(requesterKey) { FocusRequester() }
                val isTarget = focusRequest?.key == requesterKey

                LaunchedEffect(isTarget, requesterKey, focusRequest?.generation) {
                    if (!isTarget) {
                        return@LaunchedEffect
                    }

                    repeat(15) {
                        try {
                            requester.requestFocus()
                            section.onFocusRequestHandled(requesterKey)
                            return@LaunchedEffect
                        } catch (e: IllegalStateException) {
                            withFrameNanos { }
                        }
                    }
                }

                VideoCard(
                    video = video,
                    thumbWidth = cardWidth,
                    thumbHeight = thumbHeight,
                    thumbnailSlotHeight = thumbnailSlotHeight,
                    textAreaHeight = if (isTab) 0.dp else textAreaHeight,
                    revision = revision,
                    modifier = Modifier.onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) {
                            return@onPreviewKeyEvent false
                        }
                        when (event.key) {
                            endKey -> {
                                if (itemIndex < shelfVideos.lastIndex) {
                                    section.focusItemInShelf(shelfIndex, itemIndex + 1)
                                }
                                true
                            }
                            startKey -> {
                                if (itemIndex > 0) {
                                    section.focusItemInShelf(shelfIndex, itemIndex - 1)
                                    true
                                } else {
                                    false
                                }
                            }
                            Key.DirectionUp -> {
                                if (shelfIndex > 0) {
                                    section.focusAdjacentShelf(-1)
                                    true
                                } else {
                                    false
                                }
                            }
                            Key.DirectionDown -> {
                                if (shelfIndex < section.state.value.shelves.lastIndex) {
                                    section.focusAdjacentShelf(1)
                                }
                                true
                            }
                            else -> false
                        }
                    },
                    onClick = { section.onCardClicked(video) },
                    onLongClick = { section.onCardLongClicked(video) },
                    scaleOnFocus = true,
                    onFocusChanged = { focused ->
                        section.onCardFocusChanged(requesterKey, focused)
                        if (focused) {
                            focusedItemIndex = itemIndex
                            section.onCardFocused(shelfIndex, shelf, itemIndex, video)
                        }
                    },
                    focusRequester = requester,
                    onDominantColor = section.onAmbientColorChanged
                )
            }
        }
    }
}
