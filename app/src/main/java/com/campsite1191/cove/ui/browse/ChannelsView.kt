package com.campsite1191.cove.ui.browse

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.transformations
import coil3.transform.CircleCropTransformation
import com.campsite1191.cove.R
import com.campsite1191.cove.browse.adapter.HeaderVideoGroupObjectAdapter
import com.campsite1191.cove.config.prefs.AiSListFilterData
import com.campsite1191.cove.di.AiSListFilterDataEntryPoint
import com.campsite1191.cove.di.MainUIDataEntryPoint
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.presenter.interfaces.VideoGroupPresenter
import com.campsite1191.cove.ui.components.CoveTheme
import com.campsite1191.cove.ui.components.videoKeys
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
data class ChannelsState(
    val channels: ImmutableList<Video> = persistentListOf(),
    val revision: Long = 0
)

internal data class ChannelFocusRequest(val index: Int, val generation: Long)
internal data class ChannelScrollRequest(val index: Int, val generation: Long)

/**
 * Channels: subscribed channels on the start side, uploads of the selected channel on the end side.
 *
 * Groups of the first column are the channels, groups of the second one the uploads.
 *
 * UI setting: a filter button in the top bar filters the channels by name, like the field of the classic look (see
 * BrowseController.isChannelsSearch).
 */
@SuppressLint("ViewConstructor") // created from code with its presenter, never inflated from a layout
class ChannelsView(
    context: Context,
    title: String,
    private val presenter: VideoGroupPresenter
) : SideListView(context, title, presenter) {
    // The presenter is only the adapter's: the channels are drawn in Compose (see ChannelRow)
    private val channels = HeaderVideoGroupObjectAdapter()
    private val handler = Handler.createAsync(Looper.getMainLooper())
    private var scope = createScope()
    private val _state = MutableStateFlow(ChannelsState())
    internal val state: StateFlow<ChannelsState> = _state.asStateFlow()
    internal val focusRequests = MutableStateFlow<ChannelFocusRequest?>(null)
    internal val scrollRequests = MutableStateFlow<ChannelScrollRequest?>(null)
    private var focusGeneration = 0L
    private var scrollGeneration = 0L
    private var selectedChannel: Video? = null
    private var shownChannel by mutableStateOf<Video?>(null)
    private var pendingPosition = -1
    private var pendingItem: Video? = null
    private val loadSelectedTask: Runnable = { loadSelected() }

    internal var selectedIndex by mutableIntStateOf(0)
    private var listFocused = false

    /**
     * The text the channels are filtered by, null or empty while they're all shown. Only the channels whose name has the text
     * (empty: all of them). The first of them is selected and its uploads load, as the first channel's do: the list takes the
     * focus on it.
     */
    var filter: String? = null
        set(text) {
            field = text
            channels.filter(text)
            publish()

            if (channels.size() > 0) {
                selectedIndex = 0
                requestScroll(0)
                if (listFocused) {
                    focusRequests.value = ChannelFocusRequest(0, ++focusGeneration)
                }
                selectedChannel = channelAt(0)
                handler.removeCallbacks(loadSelectedTask)
                handler.postDelayed(loadSelectedTask, SELECT_DELAY_MS)
            }
        }

    init {
        channels.updateOnFiltered { publish() }
    }

    @Composable
    override fun ColumnContent() {
        DisposableEffect(this) {
            ensureActive()
            onDispose { }
        }
        ChannelsContent(this)
    }

    private fun ensureActive() {
        if (!scope.isActive) {
            scope = createScope()
            publish()
        }
    }

    override fun update(group: VideoGroup?) {
        group ?: return

        when (group.position) {
            COLUMN_UPLOADS -> {
                grid.update(group)
                return
            }

            COLUMN_CHANNELS -> Unit

            else -> return
        }

        when (group.action) {
            VideoGroup.ACTION_REPLACE -> {
                // The uploads depend on the channels
                channels.clear()
                grid.clear()
                updateShownChannel(null)
                publish()
            }

            VideoGroup.ACTION_REMOVE -> {
                channels.remove(group)
                publish()
                return
            }

            VideoGroup.ACTION_SYNC -> {
                channels.sync(group)
                publish()
                return
            }
        }

        if (group.isEmpty()) {
            return
        }

        val first = isEmpty()
        channels.add(group)

        restorePosition()
        publish()

        if (first) {
            showColumn()
            // The uploads of the first channel, like the legacy look
            selectedChannel = channelAt(maxOf(selectedIndex, 0))
            handler.post(loadSelectedTask)
        }
    }

    override fun clear() {
        handler.removeCallbacks(loadSelectedTask)
        channels.clear()
        updateShownChannel(null)
        selectedIndex = 0
        pendingPosition = -1
        pendingItem = null
        focusRequests.value = null
        super.clear()
        publish()
    }

    override fun isEmpty(): Boolean = channels.all.isEmpty()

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
        if (isEmpty()) {
            return grid.focusContent()
        }

        return requestListFocus()
    }

    override fun focusColumn(): Boolean = !isEmpty() && requestListFocus()

    private fun requestListFocus(): Boolean {
        val index = selectedIndex.coerceIn(0, channels.size() - 1)
        selectedIndex = index
        focusRequests.value = ChannelFocusRequest(index, ++focusGeneration)
        return true
    }

    override fun dispose() {
        super.dispose()
        handler.removeCallbacks(loadSelectedTask)
        scope.cancel()
    }

    private fun restorePosition() {
        val item = pendingItem

        if (item != null) {
            val index = channels.indexOfAlt(item)
            if (index != -1) {
                selectedIndex = index
                pendingItem = null
                requestScroll(index)
                if (listFocused) {
                    focusRequests.value = ChannelFocusRequest(index, ++focusGeneration)
                }
            }
        } else if (pendingPosition in 0 until channels.size()) {
            selectedIndex = pendingPosition
            pendingPosition = -1
            requestScroll(selectedIndex)
            if (listFocused) {
                focusRequests.value = ChannelFocusRequest(selectedIndex, ++focusGeneration)
            }
        }
    }

    private fun requestScroll(index: Int) {
        scrollRequests.value = ChannelScrollRequest(index, ++scrollGeneration)
    }

    internal fun onFocusRequestHandled(index: Int) {
        val request = focusRequests.value
        if (request != null && request.index == index) {
            focusRequests.value = null
        }
    }

    /**
     * A channel item gained or lost the focus: the selected channel follows it, and its uploads load after a short delay.
     */
    internal fun onChannelFocusChanged(index: Int, focused: Boolean) {
        if (!focused) {
            if (selectedIndex == index) {
                listFocused = false
            }
            return
        }

        listFocused = true
        selectedIndex = index

        val channel = channelAt(index) ?: return

        selectedChannel = channel
        handler.removeCallbacks(loadSelectedTask)
        handler.postDelayed(loadSelectedTask, SELECT_DELAY_MS)

        if (index > channels.size() - ViewUtil.GRID_SCROLL_CONTINUE_NUM && TextUtils.isEmpty(filter)) {
            presenter.onScrollEnd(channelAt(channels.size() - 1) ?: return)
        }
    }

    internal fun onChannelClicked(channel: Video) {
        handler.removeCallbacks(loadSelectedTask)

        // Opens the channel with auto load, loads its uploads without
        if (!isAutoLoad()) {
            updateShownChannel(channel)
        }

        presenter.onVideoItemClicked(channel)
    }

    internal fun onChannelLongClicked(channel: Video) {
        presenter.onVideoItemLongClicked(channel)
    }

    internal fun isShownChannel(channel: Video): Boolean = isSame(channel, shownChannel)

    private fun loadSelected() {
        val channel = selectedChannel

        if (channel == null || isSame(channel, shownChannel)) {
            return
        }

        // Loads the uploads with auto load, clears them without
        updateShownChannel(if (isAutoLoad()) channel else null)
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

    private fun isAutoLoad(): Boolean = MainUIDataEntryPoint.from(context).isUploadsAutoLoadEnabled

    private fun channelAt(position: Int): Video? {
        val item = if (position in 0 until channels.size()) channels[position] else null
        return item as? Video
    }

    private fun updateShownChannel(channel: Video?) {
        shownChannel = channel
    }

    private fun publish() {
        if (!scope.isActive) {
            return
        }

        scope.launch {
            val items = channels.all.toImmutableList()
            _state.update { previous -> previous.copy(channels = items, revision = previous.revision + 1) }

            if (selectedIndex >= items.size && items.isNotEmpty()) {
                selectedIndex = items.lastIndex
            }
        }
    }

    private fun createScope() = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private companion object {
        private const val COLUMN_CHANNELS = 0
        private const val COLUMN_UPLOADS = 1

        /**
         * Fast scrolling through the channels doesn't load every one of them.
         */
        private const val SELECT_DELAY_MS = 300L

        private fun isSame(first: Video?, second: Video?): Boolean = first != null && second != null && first == second
    }
}

@Composable
private fun ChannelsContent(section: ChannelsView) {
    val state by section.state.collectAsState()
    val focusRequest by section.focusRequests.collectAsState()
    val scrollRequest by section.scrollRequests.collectAsState()
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val resources = LocalResources.current

    fun dimenDp(id: Int): Dp = with(density) { resources.getDimension(id).toDp() }

    val itemHeight = dimenDp(R.dimen.subs_item_height)
    val itemPadding = dimenDp(R.dimen.search_suggestion_icon_start)
    val avatarSize = dimenDp(R.dimen.subs_avatar)

    // Stable keys: an index would hand one channel's state to another when the list changes
    // One snapshot for the keys and the items (see GridView)
    val channels = state.channels
    val keys = remember(channels) { videoKeys(channels) }

    LaunchedEffect(scrollRequest) {
        val request = scrollRequest ?: return@LaunchedEffect
        if (request.index in state.channels.indices) {
            listState.scrollToItem(request.index)
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize()
    ) {
        itemsIndexed(
            items = channels,
            key = { index, _ -> keys[index] }
        ) { index, channel ->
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

            ChannelRow(
                channel = channel,
                revision = state.revision,
                shown = section.isShownChannel(channel),
                height = itemHeight,
                padding = itemPadding,
                avatarSize = avatarSize,
                onClick = { section.onChannelClicked(channel) },
                onLongClick = { section.onChannelLongClicked(channel) },
                onFocusChanged = { focused -> section.onChannelFocusChanged(index, focused) },
                focusRequester = requester
            )
        }
    }
}

/**
 * One channel of the side list: round avatar and name, the focused pill or the shown channel's background.
 */
@OptIn(ExperimentalFoundationApi::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ChannelRow(
    channel: Video,
    revision: Long,
    shown: Boolean,
    height: Dp,
    padding: Dp,
    avatarSize: Dp,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    focusRequester: FocusRequester
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme
    var focused by remember { mutableStateOf(false) }
    val name = remember(channel.title, channel.aiMarkList, revision) { channelName(context, channel) }
    val background by animateColorAsState(
        targetValue = when {
            focused -> colorScheme.inverseSurface
            shown -> colorScheme.secondaryContainer
            else -> Color.Transparent
        },
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "channelRowBg"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            focused -> colorScheme.inverseOnSurface
            shown -> colorScheme.onSecondaryContainer
            else -> colorScheme.onSurface
        },
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "channelRowFg"
    )
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.02f else 1f,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "channelRowScale"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(background)
            .focusRequester(focusRequester)
            .onFocusChanged {
                focused = it.isFocused
                onFocusChanged(it.isFocused)
            }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = padding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(channel.preferredImageUrl())
                .transformations(CircleCropTransformation())
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(avatarSize)
                .clip(CircleShape)
        )
        Spacer(Modifier.width(padding))
        Text(
            text = name,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun channelName(context: Context, channel: Video): AnnotatedString = buildAnnotatedString {
    if (channel.aiMarkList != -1) {
        val markColor = AiSListFilterData.getMarkShade(
            AiSListFilterDataEntryPoint.from(context).getMarkColor(channel.aiMarkList),
            false
        )
        withStyle(SpanStyle(color = Color(markColor), fontWeight = FontWeight.Bold)) {
            append(context.getString(R.string.aislist_mark))
        }
        append(" ")
        append(Video.TERTIARY_TEXT_DELIM)
        append(" ")
    }

    append(channel.title ?: "")
}
