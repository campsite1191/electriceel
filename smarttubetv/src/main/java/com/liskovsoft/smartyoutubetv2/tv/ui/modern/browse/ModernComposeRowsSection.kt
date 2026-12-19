package com.liskovsoft.smartyoutubetv2.tv.ui.modern.browse

import android.content.Context
import android.view.View
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.runtime.remember
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.compose.videoKeys
import java.util.IdentityHashMap
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup
import com.liskovsoft.smartyoutubetv2.common.app.presenters.interfaces.VideoGroupPresenter
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.adapter.VideoGroupObjectAdapter
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernText
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.compose.ModernMaterialTheme
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernTiles
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.compose.ModernCard
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.compose.ModernPalette
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.compose.rememberModernPalette
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.widgets.ModernVideoCard as LegacyCard
import com.liskovsoft.smartyoutubetv2.tv.util.RowContinuation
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
import kotlin.math.ceil

/**
 * One shelf of the rows section, as Compose renders it: an immutable snapshot of the adapter's videos.
 */
data class ComposeShelf(
    val key: Int,
    val title: String?,
    val shorts: Boolean,
    val videos: List<Video>,
    val adapter: VideoGroupObjectAdapter,
)

data class RowsState(
    val shelves: List<ComposeShelf> = emptyList(),
    val focusedShelf: Int = 0,
    val revision: Long = 0,
)

internal data class FocusRequest(val key: String, val generation: Long)

/**
 * The modern rows section (the home page and the other lists of shelves) in Jetpack Compose, with
 * its state in a StateFlow: ShelfListModel applies the VideoGroup actions, every change publishes
 * an immutable snapshot the content collects.
 */
class ModernComposeRowsSection(
    context: Context,
    private val presenter: VideoGroupPresenter,
    cardPresenter: androidx.leanback.widget.PresenterSelector,
) : FrameLayout(context), ModernSection {
    private var scope = createScope()
    private var applyingModel = false
    private val model = ShelfListModel(cardPresenter, object : ShelfListModel.Listener {
        override fun onShelfInserted(position: Int) = publishFromModel()
        override fun onShelfRemoved(position: Int) = publishFromModel()
        override fun onShelvesCleared() = publishFromModel()
    })
    private val continuation = RowContinuation()
    private val _state = MutableStateFlow(RowsState())
    val state: StateFlow<RowsState> = _state.asStateFlow()
    internal val focusRequests = MutableStateFlow<FocusRequest?>(null)
    private var contentLeftPx by mutableStateOf(resources.getDimensionPixelSize(R.dimen.modern_content_left))
    private var enlargeShelf by mutableStateOf(true)
    private var pendingPosition = -1
    private var pendingFocusWhenReady = false
    private var focusGeneration = 0L
    private var focusedShelfIndex = 0
    private var focusedItemIndex = 0
    private val lastFocusedItemByShelf = mutableMapOf<Int, Int>()
    private val shelfIds = IdentityHashMap<Any, Int>()
    private var nextShelfId = 0

    init {
        val composeView = ComposeView(context)
        composeView.setContent { ModernMaterialTheme { ModernRowsContent(this) } }
        addView(composeView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    private fun createScope() = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun getView(): View = this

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
            setPosition(pendingPosition)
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
        lastFocusedItemByShelf.clear()
        _state.update { it.copy(focusedShelf = 0) }
    }

    override fun isEmpty(): Boolean = model.isEmpty()

    override fun getPosition(): Int = _state.value.focusedShelf

    override fun setPosition(index: Int) {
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
    fun setEnlargeFocusedShelf(enlarge: Boolean) {
        enlargeShelf = enlarge
    }

    fun setContentLeft(contentLeft: Int) {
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
        if (last != null) {
            when (continuation.onItemSelected(shelf.adapter, itemIndex)) {
                RowContinuation.END -> presenter.onScrollEnd(last)
                RowContinuation.NEAR_END -> presenter.onScrollNearEnd(last)
            }
        }
    }

    internal fun onCardClicked(video: Video) {
        presenter.onVideoItemClicked(video)
    }

    internal fun onCardLongClicked(video: Video) {
        presenter.onVideoItemLongClicked(video)
    }

    fun isAtStartEdge(): Boolean = focusedItemIndex == 0

    fun isAtTopEdge(): Boolean = focusedShelfIndex == 0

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
            val shelves = (0 until model.size()).map { index ->
                val shelf = model.get(index)
                ComposeShelf(
                    // By adapter identity, numbered once: an identity hash can collide, and a lazy key must be unique
                    key = shelfIds.getOrPut(shelf.adapter) { nextShelfId++ },
                    title = shelf.title,
                    shorts = shelf.isShorts,
                    videos = shelf.adapter.all.toList(),
                    adapter = shelf.adapter,
                )
            }

            _state.update { previous ->
                val focusedShelf = if (shelves.isEmpty()) 0 else previous.focusedShelf.coerceIn(0, shelves.lastIndex)
                previous.copy(
                    shelves = shelves,
                    focusedShelf = focusedShelf,
                    revision = previous.revision + 1,
                )
            }

            if (pendingFocusWhenReady && shelves.isNotEmpty()) {
                pendingFocusWhenReady = false
                focusContent()
            }
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!scope.isActive) {
            scope = createScope()
            publish()
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        scope.cancel()
    }
}

@Composable
private fun ModernRowsContent(section: ModernComposeRowsSection) {
    val state by section.state.collectAsState()
    val focusRequest by section.focusRequests.collectAsState()
    val palette = rememberModernPalette()
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val density = LocalDensity.current
    val shelfSpacing = with(density) { context.resources.getDimension(R.dimen.modern_shelf_spacing).toDp() }

    LaunchedEffect(state.focusedShelf, state.shelves.size) {
        if (state.shelves.isNotEmpty()) {
            val target = state.focusedShelf.coerceIn(0, state.shelves.lastIndex)
            listState.animateScrollToItem(target)
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(shelfSpacing),
    ) {
        itemsIndexed(
            items = state.shelves,
            // The adapter isn't Bundle-saveable: a lazy item's key is saved with its state (SaveableStateHolder)
            key = { _, shelf -> shelf.key },
        ) { index, shelf ->
            ShelfRow(
                section = section,
                shelf = shelf,
                shelfIndex = index,
                enlargeRow = index == state.focusedShelf && section.enlargeFocused,
                revision = state.revision,
                focusRequest = focusRequest,
                palette = palette,
            )
        }
    }
}

@Composable
private fun ShelfRow(
    section: ModernComposeRowsSection,
    shelf: ComposeShelf,
    shelfIndex: Int,
    enlargeRow: Boolean,
    revision: Long,
    focusRequest: FocusRequest?,
    palette: ModernPalette,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val resources = context.resources
    fun dimenDp(id: Int): Dp = with(density) { resources.getDimension(id).toDp() }
    val listState = rememberLazyListState()
    // Stable keys for the items: an index would hand one video's state to another when the shelf changes
    val keys = remember(shelf.videos) { videoKeys(shelf.videos) }
    var focusedItemIndex by remember { mutableStateOf(-1) }

    val contentLeft = with(density) { section.contentLeft.toDp() }
    val clipRoom = with(density) { resources.getDimensionPixelSize(R.dimen.modern_tile_clip_room).toDp() }
    val gap = with(density) { resources.getDimensionPixelSize(R.dimen.modern_tile_gap).toDp() }
    val topMargin = with(density) { dimenDp(R.dimen.modern_tile_top_margin) }
    val textAreaHeight = with(density) { dimenDp(R.dimen.modern_tile_text_area) }
    val kind = shelf.videos.firstOrNull()?.let { LegacyCard.kindOf(it) } ?: LegacyCard.KIND_VIDEO
    val ringRoom = if (kind == LegacyCard.KIND_TAB) {
        with(density) { ceil(resources.getDimension(R.dimen.modern_focus_ring_inset)).toDp() }
    } else {
        0.dp
    }
    val viewportStart = (contentLeft - clipRoom).coerceAtLeast(0.dp)

    LaunchedEffect(focusRequest?.key, shelf.key) {
        val request = focusRequest ?: return@LaunchedEffect
        val prefix = "${shelf.key}:"
        if (request.key.startsWith(prefix)) {
            val index = request.key.removePrefix(prefix).toIntOrNull() ?: return@LaunchedEffect
            if (index in shelf.videos.indices) {
                listState.scrollToItem(index)
            }
        }
    }

    LaunchedEffect(focusedItemIndex) {
        if (focusedItemIndex in shelf.videos.indices) {
            listState.animateScrollToItem(focusedItemIndex)
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        val title = shelf.title
        if (title != null) {
            Text(
                text = ModernText.sentenceCase(title) ?: "",
                style = MaterialTheme.typography.titleLarge,
                color = palette.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(
                        start = contentLeft,
                        top = dimenDp(R.dimen.modern_shelf_header_top),
                        bottom = dimenDp(R.dimen.modern_shelf_header_bottom),
                    )
                    .height(dimenDp(R.dimen.modern_shelf_header_line_height)),
            )
        }

        LazyRow(
            state = listState,
            contentPadding = PaddingValues(start = clipRoom, end = 0.dp, top = topMargin, bottom = ringRoom),
            horizontalArrangement = Arrangement.spacedBy(gap),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = viewportStart),
        ) {
            itemsIndexed(
                items = shelf.videos,
                key = { index, _ -> keys[index] },
            ) { itemIndex, video ->
                val kindOfVideo = LegacyCard.kindOf(video)
                val shorts = shelf.shorts
                val isChannel = kindOfVideo == LegacyCard.KIND_CHANNEL
                val isTab = kindOfVideo == LegacyCard.KIND_TAB
                val widthRes = when {
                    isChannel -> R.dimen.modern_channel_tile_size
                    isTab -> R.dimen.modern_tab_tile_width
                    shorts -> R.dimen.modern_shorts_tile_width
                    enlargeRow -> R.dimen.modern_tile_width_focused_row
                    else -> R.dimen.modern_tile_width_row
                }
                val heightRes = when {
                    isChannel -> R.dimen.modern_channel_tile_size
                    isTab -> R.dimen.modern_tab_tile_height
                    shorts -> R.dimen.modern_shorts_tile_height
                    enlargeRow -> R.dimen.modern_tile_thumb_height_focused_row
                    else -> R.dimen.modern_tile_thumb_height_row
                }
                val cardWidth = with(density) { ModernTiles.size(context, widthRes).toDp() }
                val thumbHeight = with(density) { ModernTiles.size(context, heightRes).toDp() }
                val requesterKey = "${shelf.key}:$itemIndex"
                val requester = remember(requesterKey) { FocusRequester() }
                val isTarget = focusRequest?.key == requesterKey

                LaunchedEffect(isTarget, requesterKey) {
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

                ModernCard(
                    video = video,
                    thumbWidth = cardWidth,
                    thumbHeight = thumbHeight,
                    textAreaHeight = if (isTab) 0.dp else textAreaHeight,
                    revision = revision,
                    onClick = { section.onCardClicked(video) },
                    onLongClick = { section.onCardLongClicked(video) },
                    onFocusChanged = { focused ->
                        if (focused) {
                            focusedItemIndex = itemIndex
                            section.onCardFocused(shelfIndex, shelf, itemIndex, video)
                        }
                    },
                    focusRequester = requester,
                )
            }
        }
    }
}
