package com.campsite1191.cove.ui.channel

import android.content.Context
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button as TvButton
import androidx.tv.material3.ButtonDefaults as TvButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon as TvIcon
import androidx.tv.material3.IconButton as TvIconButton
import androidx.tv.material3.IconButtonDefaults as TvIconButtonDefaults
import androidx.tv.material3.Text as TvText
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.transformations
import coil3.transform.CircleCropTransformation
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.manager.CrashRestorer
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.presenter.ChannelPresenter
import com.campsite1191.cove.presenter.dialogs.menu.VideoMenuPresenter
import com.campsite1191.cove.ui.browse.RowsView
import com.campsite1191.cove.ui.components.CoveTheme
import com.campsite1191.cove.ui.components.LocalIsOledScheme
import com.campsite1191.cove.ui.components.Spinner
import com.campsite1191.cove.ui.common.ScreenController
import com.campsite1191.cove.ui.components.Theme
import com.campsite1191.cove.ui.search.VoiceMic
import com.campsite1191.cove.ui.search.VoiceSearch
import com.campsite1191.cove.util.SimpleEditDialog
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.view.ChannelView
import kotlin.properties.Delegates


/**
 * Channel page: the channel's art in the background (none when it has none), the mic and the search box of the main screen
 * searching inside the channel, header with actions, shelves below. The page shows once its rows, its art, its avatar and the images
 * of its first cards are in, all at once: nothing pops in after it.
 */
class ChannelController(context: Context) :
    ScreenController(context),
    ChannelView {
    private var mainUIDataBacking: MainUIData? = null
    var mainUIData: MainUIData
        get() = requireNotNull(mainUIDataBacking)
        set(value) { mainUIDataBacking = value }

    private var presenterBacking: ChannelPresenter? = null
    var presenter: ChannelPresenter
        get() = requireNotNull(presenterBacking)
        set(value) { presenterBacking = value }

    private var videoMenuPresenterBacking: VideoMenuPresenter? = null
    var videoMenuPresenter: VideoMenuPresenter
        get() = requireNotNull(videoMenuPresenterBacking)
        set(value) { videoMenuPresenterBacking = value }
    private var crashRestorer: CrashRestorer by Delegates.notNull()
    private var pageBacking: View? = null
    private var page: View
        get() = requireNotNull(pageBacking)
        set(value) { pageBacking = value }
    private var rowsBacking: RowsView? = null
    private var rows: RowsView
        get() = requireNotNull(rowsBacking)
        set(value) { rowsBacking = value }
    private var progress: View? = null
    private var voiceBacking: VoiceSearch? = null
    private var voice: VoiceSearch
        get() = requireNotNull(voiceBacking)
        set(value) { voiceBacking = value }
    private var firstVideo: Video? = null
    private var artUrl: String? = null
    private var avatarUrl: String? = null

    private var uiArtUrl by mutableStateOf<String?>(null)
    private var uiAvatarUrl by mutableStateOf<String?>(null)
    private var uiName by mutableStateOf<String?>(null)
    private var uiInfo by mutableStateOf<String?>(null)
    private var uiSubscribed by mutableStateOf(false)
    private var uiSearchVisible by mutableStateOf(false)
    private var uiListening by mutableStateOf(false)
    private var uiSearchText by mutableStateOf("")
    private var uiInRows by mutableStateOf(false)
    private var uiPageVisible by mutableStateOf(true)
    private var uiActionFocusGen by mutableIntStateOf(0)

    // What the page waits for, so it shows complete at once (see showPageIfLoaded): its rows, its art, its avatar, the images of its
    // first cards
    private var isLoading = false
    private var isArtLoading = false
    private var isAvatarLoading = false
    private var isCardsLoading = false
    private var isPageShown = true

    // The art is in: it shows with the page (see showPage)
    private var hasArt = false

    // The page the waits are for, not one of a channel opened before (see clear)
    private var pageId = 0
    private var cardsWait: ViewTreeObserver.OnPreDrawListener? = null
    private var isFragmentCreated = false
    private val focusListener = ViewTreeObserver.OnGlobalFocusChangeListener { _, newFocus -> onFocusMoved(newFocus) }

    override fun onCreate(savedInstanceState: Bundle?) {
        crashRestorer = CrashRestorer(context, savedInstanceState)
        isFragmentCreated = true
        presenter.view = this
    }

    override fun onCreateView(savedInstanceState: Bundle?): View {
        val res = resources
        val root = FrameLayout(context).apply { clipChildren = false }
        uiSearchVisible = mainUIData.isChannelSearchBarEnabled
        uiSearchText = context.getString(R.string.settings_search)

        val backdropCompose = ComposeView(context).apply {
            isFocusable = false
            isFocusableInTouchMode = false
            setContent {
                CoveTheme {
                    ChannelBackdrop(
                        artUrl = uiArtUrl,
                        inRows = uiInRows,
                        pageVisible = uiPageVisible,
                        onArtFinished = { hasArt ->
                            if (isArtLoading) {
                                isArtLoading = false
                                this@ChannelController.hasArt = hasArt
                                showPageIfLoaded()
                            }
                        }
                    )
                }
            }
        }
        root.addView(backdropCompose, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        val page = FrameLayout(context).apply {
            id = R.id.channel_page
            clipChildren = false
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        this.page = page

        val rowsContainer = FrameLayout(context).apply {
            id = R.id.channel_rows
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, res.getDimensionPixelSize(R.dimen.channel_rows_height)).apply {
                topMargin = res.getDimensionPixelSize(R.dimen.channel_rows_top)
            }
        }
        rows = RowsView(requireContext(), presenter)
        rows.updateContentLeft(res.getDimensionPixelSize(R.dimen.channel_left))
        rows.updateEnlargeFocusedShelf(false)
        rowsContainer.addView(rows)
        page.addView(rowsContainer)

        val headerCompose = ComposeView(context).apply {
            setContent {
                CoveTheme {
                    ChannelChromeOverlay(
                        name = uiName,
                        info = uiInfo,
                        avatarUrl = uiAvatarUrl,
                        subscribed = uiSubscribed,
                        searchVisible = uiSearchVisible,
                        listening = uiListening,
                        searchText = uiSearchText,
                        inRows = uiInRows,
                        pageVisible = uiPageVisible,
                        actionFocusGen = uiActionFocusGen,
                        onAvatarFinished = {
                            if (isAvatarLoading) {
                                isAvatarLoading = false
                                showPageIfLoaded()
                            }
                        },
                        onPlay = { firstVideo?.let { presenter.onVideoItemClicked(it) } },
                        onToggleSubscribe = {
                            presenter.toggleSubscribe()
                            updateSubscribeButton()
                        },
                        onLongSubscribe = {
                            presenter.channelProp?.let { videoMenuPresenter.also { menu -> menu.context = context }.showMenu(it) }
                        },
                        onSort = { presenter.onSearchSettingsClicked() },
                        onSearchClick = { showSearchKeyboard() },
                        onVoiceClick = { voice.start() },
                        onDownToRows = { rows.focusContent() }
                    )
                }
            }
        }
        page.addView(headerCompose, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        root.addView(page)

        voice = VoiceSearch(
            requireContext(),
            object : VoiceSearch.Callback {
                override fun onListening(listening: Boolean) {
                    uiListening = listening
                    uiSearchText = context.getString(if (listening) R.string.search_speak_now else R.string.settings_search)
                }

                override fun onPartialResult(text: String) {
                    uiSearchText = text
                }

                override fun onResult(text: String) {
                    if (!TextUtils.isEmpty(text)) {
                        presenter.onSearchSubmit(text)
                    }
                }

                override fun onUnavailable() {
                    showSearchKeyboard()
                }
            }
        )

        val spinner = Spinner.createView(context, contained = false).apply {
            id = R.id.channel_progress
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        }
        progress = spinner
        root.addView(spinner)
        rootView = root
        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        view.viewTreeObserver.addOnGlobalFocusChangeListener(focusListener)
        presenter.onViewInitialized()
        crashRestorer.restoreHeader { idx, _ -> updatePosition(idx) }
        crashRestorer.restorePlayback()
        updateHeader()
        updateSubscribeButton()
    }

    override fun onPause() {
        if ((voiceBacking != null)) voice.stop()
    }

    override fun onSaveInstanceState( outState: Bundle) {
        crashRestorer.persistHeaderIndex(outState, rows.positionValue)
    }

    override fun onResume() {
        if (!isFragmentCreated) {
            presenter.onViewResumed()
        }
        isFragmentCreated = false
        // Back from the channel's menu, which subscribes too
        updateSubscribeButton()
    }

    override fun onDestroyView() {
        view?.viewTreeObserver?.removeOnGlobalFocusChangeListener(focusListener)
    }

    override fun onDestroy() {
        // The activity of another skin may have taken its place already (see Skins)
        if (!presenter.isReplacedView(this)) {
            presenter.onViewDestroyed()
        }
    }

    fun onFinish() {
        presenter.onFinish()
    }

    // ChannelView

    override fun update(videoGroup: VideoGroup) {
        rows.update(videoGroup)

        if (firstVideo == null && !videoGroup.isEmpty) {
            firstVideo = videoGroup.get(0)
        }

        // The art comes on the rows of the channel's page, not on their next pages or the rows of its search and sorting
        if (artUrl == null && videoGroup.mediaGroup != null) {
            artUrl = requireNotNull(videoGroup.mediaGroup).channelBannerUrl

            if (artUrl != null) {
                loadArt(requireNotNull(artUrl))
            }
        }

        updateHeader()
        // Subscribed as the page has it, once it's loaded (see ChannelPresenter.isSubscribed)
        updateSubscribeButton()
    }

    override fun updatePosition(index: Int) {
        rows.updatePosition(index)
    }

    override fun showProgressBar(show: Boolean) {
        isLoading = show

        // The rows are in (or failed): their first cards are bound in the next layout, the page waits for their images
        if (!show && isCardsLoading) {
            waitForCards()
        }

        showPageIfLoaded()
    }

    override fun clear() {
        firstVideo = null
        pageId++
        artUrl = null
        avatarUrl = null
        hasArt = false
        isArtLoading = false
        isAvatarLoading = false
        isCardsLoading = true
        cardsWait = null
        rows.clear()
        uiArtUrl = null
        uiAvatarUrl = null
        // Till all of it is in (see showPageIfLoaded)
        showPage(false)
        updateSubscribeButton()
    }

    // Internal

    /**
     * The page shows once all of it is in, at once: nothing pops in after it. No time limit: an image
     * that failed for good (Coil's timeouts) is left out.
     */
    private fun showPageIfLoaded() {
        if (!isLoading && !isArtLoading && !isAvatarLoading && !isCardsLoading) {
            showPage(true)
        } else {
            updateProgressBar()
        }
    }

    /**
     * Hidden while it loads: transparent, so it keeps its place and its focus. The spinner meanwhile.
     */
    private fun showPage(show: Boolean) {
        if (!(pageBacking != null)) {
            return
        }

        isPageShown = show
        uiPageVisible = show
        page.alpha = if (show) 1f else 0f
        updateProgressBar()
    }

    private fun updateProgressBar() {
        progress?.visibility = if (isLoading || !isPageShown) View.VISIBLE else View.GONE
    }

    /**
     * The cards of the first rows, bound in the layout after the rows came: waits for them, then the shelves in place
     */
    private fun waitForCards() {
        if (cardsWait != null) {
            return
        }

        val waitPageId = pageId
        cardsWait = object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                rows.viewTreeObserver.removeOnPreDrawListener(this)

                if (cardsWait === this) {
                    cardsWait = null
                }

                // The shelves in place: the ones just inserted fade in
                rows.runWhenSettled {
                    // Not the cards of a channel opened before (see clear)
                    if (waitPageId == this@ChannelController.pageId && isCardsLoading) {
                        isCardsLoading = false
                        showPageIfLoaded()
                    }
                }

                return true
            }
        }
        rows.viewTreeObserver.addOnPreDrawListener(cardsWait)
        // A frame even when nothing else changes (e.g. no rows came): the spinner animates without one, and the hidden page isn't
        // drawn, so a layout rather than an invalidate
        rows.requestLayout()
    }

    private fun loadArt(url: String) {
        isArtLoading = true
        uiArtUrl = url
    }

    /**
     * Once per channel: the header is updated with each row
     */
    private fun loadAvatar(url: String?) {
        if (url == null || url == avatarUrl) {
            return
        }

        avatarUrl = url
        isAvatarLoading = true
        uiAvatarUrl = url
    }

    private fun updateSubscribeButton() {
        uiSubscribed = presenter.isSubscribed
    }

    private fun showSearchKeyboard() {
        SimpleEditDialog.showSearch(context, getString(com.campsite1191.cove.R.string.settings_search), null) { query ->
            if (!TextUtils.isEmpty(query)) {
                presenter.onSearchSubmit(query)
            }
            true
        }
    }

    private fun updateHeader() {
        val channel = presenter.channelProp

        if (channel == null) {
            val id = presenter.channelIdProp
            uiName = if (Helpers.startsWith(id, "@")) id else null
            uiInfo = null
            return
        }

        uiName = (channel.displayAuthor() ?: channel.displayTitle())?.toString()
        uiInfo = channel.subscriberCount?.takeIf { it.isNotEmpty() }

        loadAvatar(channel.preferredImageUrl())
    }

    /**
     * Up from the first shelf goes back to the header actions (the shelves don't let the focus out by themselves).
     * @return true if consumed
     */
    fun onUpKey(): Boolean {
        if (rowsBacking == null || !rows.view.hasFocus() || rows.positionValue > 0) {
            return false
        }

        uiActionFocusGen++
        return true
    }

    /**
     * Shelves scroll the page up and the header fades out, like the reference.
     */
    private fun onFocusMoved(focused: View?) {
        if (pageBacking == null || focused == null) {
            return
        }

        val inRows = isInside(focused, rows)
        uiInRows = inRows
        val target = if (inRows) resources.getDimension(R.dimen.channel_rows_focused_top) - resources.getDimension(R.dimen.channel_rows_top) else 0f

        if (page.translationY != target) {
            page.animate().translationY(target).setDuration(Theme.ANIM_SCROLL_MS.toLong()).interpolator = Theme.scrollInterpolator()
        }
    }

    private companion object {
        private fun isInside(view: View, parent: View): Boolean {
            var current: View? = view
            while (current != null) {
                if (current == parent) {
                    return true
                }
                current = current.parent as? View
            }
            return false
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ChannelBackdrop(
    artUrl: String?,
    inRows: Boolean,
    pageVisible: Boolean,
    onArtFinished: (Boolean) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme
    val isOled = LocalIsOledScheme.current
    val artAlpha by animateFloatAsState(
        targetValue = if (!pageVisible) 0f else if (inRows) 0.35f else 1f,
        animationSpec = motionScheme.slowEffectsSpec(),
        label = "channelArtAlpha"
    )

    if (!artUrl.isNullOrEmpty()) {
        Box(Modifier.fillMaxSize()) {
            AsyncImage(
                model = ImageRequest.Builder(androidx.compose.ui.platform.LocalContext.current)
                    .data(artUrl)
                    .listener(
                        onSuccess = { _, _ -> onArtFinished(true) },
                        onError = { _, _ -> onArtFinished(false) }
                    )
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = artAlpha }
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.42f to (if (isOled) Color.Black else colorScheme.background).copy(alpha = 0.65f),
                            0.78f to (if (isOled) Color.Black else colorScheme.background)
                        )
                    )
            )
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, ExperimentalTvMaterial3Api::class)
@Composable
private fun ChannelChromeOverlay(
    name: String?,
    info: String?,
    avatarUrl: String?,
    subscribed: Boolean,
    searchVisible: Boolean,
    listening: Boolean,
    searchText: String,
    inRows: Boolean,
    pageVisible: Boolean,
    actionFocusGen: Int,
    onAvatarFinished: () -> Unit,
    onPlay: () -> Unit,
    onToggleSubscribe: () -> Unit,
    onLongSubscribe: () -> Unit,
    onSort: () -> Unit,
    onSearchClick: () -> Unit,
    onVoiceClick: () -> Unit,
    onDownToRows: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val density = LocalDensity.current
    val resources = LocalResources.current
    val colorScheme = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme
    val playRequester = remember { FocusRequester() }

    val headerAlpha by animateFloatAsState(
        targetValue = if (!pageVisible || inRows) 0f else 1f,
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "channelHeaderAlpha"
    )

    androidx.compose.runtime.LaunchedEffect(actionFocusGen) {
        if (actionFocusGen > 0) {
            try {
                playRequester.requestFocus()
            } catch (_: IllegalStateException) {
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (searchVisible) {
            val topPad = with(density) { resources.getDimension(R.dimen.topbar_top).toDp() }
            val startPad = with(density) { resources.getDimension(R.dimen.content_left).toDp() }
            val transition = rememberInfiniteTransition(label = "channelVoicePulse")
            val phase by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = VoiceMic.THROB_MS.toInt(), easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "channelVoicePhase"
            )
            val pulseScale = if (listening) VoiceMic.scaleAt(phase) else 1f

            Row(
                modifier = Modifier
                    .padding(start = startPad, top = topPad)
                    .graphicsLayer { alpha = if (pageVisible) 1f else 0f },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                TvIconButton(
                    onClick = onVoiceClick,
                    modifier = Modifier
                        .size(36.dp)
                        .graphicsLayer {
                            scaleX = pulseScale
                            scaleY = pulseScale
                        },
                    shape = TvIconButtonDefaults.shape(shape = CircleShape),
                    colors = TvIconButtonDefaults.colors(
                        containerColor = if (listening) colorScheme.primary else colorScheme.surfaceContainerHigh,
                        contentColor = if (listening) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
                        focusedContainerColor = if (listening) colorScheme.primary else colorScheme.inverseSurface,
                        focusedContentColor = if (listening) colorScheme.onPrimary else colorScheme.inverseOnSurface
                    ),
                    scale = TvIconButtonDefaults.scale(focusedScale = 1.06f)
                ) {
                    TvIcon(
                        painter = painterResource(R.drawable.ic_mic),
                        contentDescription = stringResource(R.string.search_by_voice),
                        modifier = Modifier.size(18.dp)
                    )
                }

                TvButton(
                    onClick = onSearchClick,
                    modifier = Modifier
                        .width(315.dp)
                        .height(36.dp),
                    shape = TvButtonDefaults.shape(shape = CircleShape),
                    colors = TvButtonDefaults.colors(
                        containerColor = colorScheme.surfaceContainerHigh,
                        contentColor = colorScheme.onSurfaceVariant,
                        focusedContainerColor = colorScheme.inverseSurface,
                        focusedContentColor = colorScheme.inverseOnSurface
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp)
                ) {
                    TvText(
                        text = searchText,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .padding(
                    start = with(density) { resources.getDimension(R.dimen.channel_left).toDp() },
                    top = with(density) { resources.getDimension(R.dimen.channel_header_top).toDp() }
                )
                .graphicsLayer { alpha = headerAlpha }
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(avatarUrl)
                        .transformations(CircleCropTransformation())
                        .listener(
                            onSuccess = { _, _ -> onAvatarFinished() },
                            onError = { _, _ -> onAvatarFinished() }
                        )
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, colorScheme.outlineVariant, CircleShape)
                        .background(colorScheme.surfaceContainerHigh)
                )
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(
                        text = name.orEmpty(),
                        style = MaterialTheme.typography.headlineMediumEmphasized,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!info.isNullOrEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            shape = CircleShape,
                            color = colorScheme.surfaceContainerHigh,
                            contentColor = colorScheme.onSurfaceVariant
                        ) {
                            Text(
                                text = info,
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TvButton(
                    onClick = onPlay,
                    modifier = Modifier
                        .heightIn(min = 42.dp)
                        .focusRequester(playRequester)
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown) {
                                onDownToRows()
                                true
                            } else {
                                false
                            }
                        },
                    shape = TvButtonDefaults.shape(shape = CircleShape),
                    colors = TvButtonDefaults.colors(
                        containerColor = colorScheme.primary,
                        contentColor = colorScheme.onPrimary,
                        focusedContainerColor = colorScheme.inverseSurface,
                        focusedContentColor = colorScheme.inverseOnSurface
                    ),
                    scale = TvButtonDefaults.scale(focusedScale = 1.05f),
                    contentPadding = PaddingValues(horizontal = 20.dp)
                ) {
                    TvIcon(
                        painter = painterResource(R.drawable.ic_play_arrow_filled),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    TvText(
                        text = stringResource(R.string.play_video),
                        style = MaterialTheme.typography.labelLargeEmphasized
                    )
                }

                var subFocused by remember { mutableStateOf(false) }
                val subContainer by animateColorAsState(
                    targetValue = if (subscribed) colorScheme.primaryContainer else colorScheme.surfaceContainerHigh,
                    animationSpec = motionScheme.fastEffectsSpec(),
                    label = "channelSubBg"
                )
                val subContent by animateColorAsState(
                    targetValue = if (subscribed) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                    animationSpec = motionScheme.fastEffectsSpec(),
                    label = "channelSubFg"
                )
                val subLabel = stringResource(
                    when {
                        !subscribed -> R.string.action_subscribe
                        subFocused -> R.string.action_unsubscribe
                        else -> R.string.subscribed_to_channel
                    }
                )
                TvButton(
                    onClick = onToggleSubscribe,
                    onLongClick = onLongSubscribe,
                    modifier = Modifier
                        .heightIn(min = 42.dp)
                        .animateContentSize(motionScheme.fastSpatialSpec())
                        .onFocusChanged { subFocused = it.isFocused }
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown) {
                                onDownToRows()
                                true
                            } else {
                                false
                            }
                        },
                    shape = TvButtonDefaults.shape(shape = CircleShape),
                    colors = TvButtonDefaults.colors(
                        containerColor = subContainer,
                        contentColor = subContent,
                        focusedContainerColor = colorScheme.inverseSurface,
                        focusedContentColor = colorScheme.inverseOnSurface
                    ),
                    scale = TvButtonDefaults.scale(focusedScale = 1.05f),
                    contentPadding = PaddingValues(horizontal = 20.dp)
                ) {
                    TvIcon(
                        painter = painterResource(if (subscribed) R.drawable.ic_notifications_filled else R.drawable.ic_notifications),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    TvText(
                        text = subLabel,
                        style = MaterialTheme.typography.labelLargeEmphasized
                    )
                }

                if (searchVisible) {
                    TvButton(
                        onClick = onSort,
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .onPreviewKeyEvent { event ->
                                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown) {
                                    onDownToRows()
                                    true
                                } else {
                                    false
                                }
                            },
                        shape = TvButtonDefaults.shape(shape = CircleShape),
                        colors = TvButtonDefaults.colors(
                            containerColor = colorScheme.surfaceContainerHigh,
                            contentColor = colorScheme.onSurface,
                            focusedContainerColor = colorScheme.inverseSurface,
                            focusedContentColor = colorScheme.inverseOnSurface
                        ),
                        scale = TvButtonDefaults.scale(focusedScale = 1.05f),
                        contentPadding = PaddingValues(horizontal = 20.dp)
                    ) {
                        TvIcon(
                            painter = painterResource(R.drawable.ic_swap_vert),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        TvText(
                            text = stringResource(R.string.search_sorting),
                            style = MaterialTheme.typography.labelLargeEmphasized
                        )
                    }
                }
            }
        }
    }
}
