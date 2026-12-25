package com.campsite1191.cove.ui.playback

import android.annotation.SuppressLint
import android.content.Context
import android.os.Bundle
import android.text.TextUtils
import android.text.method.SingleLineTransformationMethod
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.ContextCompat
import androidx.core.content.res.getColorOrThrow
import androidx.core.view.isVisible
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.SURFACE_TYPE_SURFACE_VIEW
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import com.campsite1191.cove.R
import kotlinx.collections.immutable.toImmutableList
import com.campsite1191.cove.browse.adapter.VideoGroupObjectAdapter
import com.campsite1191.cove.browse.ui.video.GridHelper
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.di.AutoFrameRateHelperEntryPoint
import com.campsite1191.cove.playback.exoplayer.other.Media3StatsCollector
import com.campsite1191.cove.playback.models.controllers.VideoLoaderController
import com.campsite1191.cove.playback.ui.PlaybackController
import com.campsite1191.cove.playback.ui.glue.PlayerAdapter
import com.campsite1191.cove.playback.ui.other.Media3PlayerAdapter
import com.campsite1191.cove.playback.ui.other.VideoPlayerGlue
import com.campsite1191.cove.playback.ui.other.VideoPlayerGlue.OnActionClickedListener
import com.campsite1191.cove.presenter.dialogs.menu.VideoMenuPresenter
import com.campsite1191.cove.ui.mod.leanback.misc.SeekBar
import com.campsite1191.cove.ui.components.ColorScheme
import com.campsite1191.cove.ui.components.CoveTheme
import com.campsite1191.cove.ui.components.ExpressiveSpinnerView
import com.campsite1191.cove.ui.components.Spinner
import com.campsite1191.cove.ui.components.Theme
import com.campsite1191.cove.util.RowContinuation
import com.campsite1191.cove.util.Utils
import javax.inject.Inject
import kotlin.math.max
import kotlin.math.min


/**
 * Player with the Cove controls overlay. Playback logic is inherited unchanged.
 *
 * The suggestions are Compose rows over the video (see PlaybackSuggestions), not Leanback rows. The
 * controls are Compose too (times, seek bar with the storyboard preview, play/pause and the action
 * pills, see TransportRow): the Leanback host keeps only the transport row's non-control views
 * (seek mode, time labels and description), which the player glue is wired through.
 */
class ComposePlaybackController(context: Context) : PlaybackController(context) {
    private var videoMenuPresenterBacking: VideoMenuPresenter? = null
    var videoMenuPresenter: VideoMenuPresenter
        get() = requireNotNull(videoMenuPresenterBacking)
        set(value) { videoMenuPresenterBacking = value }
    private val styleProgress = ViewTreeObserver.OnGlobalLayoutListener { styleOverlay() }
    private var glue: CoveVideoPlayerGlue? = null
    private var shorts: ShortsOverlay? = null
    private var topBar: ComposeView? = null
    private var topBarState: PlayerTopBarState? = null
    private var cornerOverlayView: ViewGroup? = null
    private var cornerOverlayListener: View.OnLayoutChangeListener? = null
    private var surfaceCompose: ComposeView? = null
    private var surfaceState: VideoSurfaceState? = null
    private var activeVideoSurface: View? = null
    private var statsHudCompose: ComposeView? = null
    private val statsCollector: Media3StatsCollector by lazy {
        Media3StatsCollector(
            context = requireContext(),
            protocolProvider = { activeProtocol },
            videoRendererProvider = { videoRendererProp },
            afrHelperProvider = { AutoFrameRateHelperEntryPoint.from(requireContext()) }
        )
    }
    private var transportCompose: ComposeView? = null
    private var transportState: TransportState? = null
    private var seekPreview: SeekPreviewState? = null
    private val transportCallbacks: TransportCallbacks = TransportCallbacksImpl()
    private var video: Video? = null
    private var isShortsMode = false

    // Suggestions: the Compose host, its rows and the adapters behind them (the legacy Leanback rows
    // stay only in the base fragment's path)
    private var suggestionsCompose: ComposeView? = null
    private val suggestionsState = PlaybackSuggestionsState()
    private val suggestionsCallbacks = SuggestionsCallbacksImpl()
    private val suggestionRows = ArrayList<SuggestionRow>()
    private val suggestionAdapters = HashMap<Int, VideoGroupObjectAdapter>()
    private val suggestionContinuation = RowContinuation()
    private var suggestionsFocused = false
    private var focusedSuggestionRow = -1
    private var pendingSuggestionFocusVideo: Video? = null

    // The focus was asked for but hasn't landed yet: the row index is the suggestions' already
    private var isSuggestionsPending = false

    /**
     * The controls just appeared: the base row presenter moves the focus to the progress bar, the reference keeps it on play/pause.
     */
    private var focusPlayOnShow = false
    private val endFocusPlayOnShow: Runnable = { focusPlayOnShow = false }

    /**
     * After the Short's first frame, once its start is likely over: a start going on isn't fetched ahead of (see
     * VideoLoaderController#prefetchFocused)
     */
    private val prefetchNextShort: Runnable = { prefetchNextShort() }
    private val focusChanged = ViewTreeObserver.OnGlobalFocusChangeListener { oldFocus, newFocus -> onFocusChanged(oldFocus, newFocus) }

    override fun onCreatePlayerGlue(
        context: Context,
        playerAdapter: PlayerAdapter,
        actionListener: OnActionClickedListener
    ): VideoPlayerGlue {
        glue = CoveVideoPlayerGlue(context, playerAdapter, actionListener)
        return requireNotNull(glue)
    }

    // Video surface: a Compose PlayerSurface (media3-ui-compose) instead of the SurfaceView added by SurfacePlaybackHost

    override fun isComposeSurface(): Boolean = true

    override fun onComposeSurfaceCreated(surfaceRoot: ViewGroup) {
        surfaceState = VideoSurfaceState().apply {
            onSurfaceViewChanged = { view ->
                if (activeVideoSurface !== view) {
                    activeVideoSurface = view
                    if (view != null) {
                        resendVideoFrameRateHint()
                    }
                }
            }
        }
        surfaceCompose = createVideoSurface(requireContext(), requireNotNull(surfaceState))
        surfaceRoot.addView(surfaceCompose, 0)
        syncSurfaceType()
    }

    override fun onComposeSurfaceTypeChanged() {
        syncSurfaceType()
    }

    /**
     * SurfaceView on the direct path (HDR/Dolby Vision), TextureView when the video is rotated,
     * flipped or the texture view setting asks for it: the choice SurfacePlaybackHost made by
     * swapping the surface view, now the surface type of the Compose PlayerSurface.
     */
    private fun syncSurfaceType() {
        val surfaceRoot = surfaceRootView
        val surfaceState = surfaceState

        if (surfaceState == null || surfaceRoot == null) {
            return
        }

        val texture = !isHdrPlayback() &&
            (
                playerTweaksDataValue.isTextureViewEnabled ||
                    surfaceRoot.rotation != 0f || surfaceRoot.scaleX < 0f
                )

        surfaceState.surfaceType = if (texture) SURFACE_TYPE_TEXTURE_VIEW else SURFACE_TYPE_SURFACE_VIEW
    }

    override val surfaceView: View? get() = activeVideoSurface ?: super.surfaceView

    override fun updateSurfaceVisible(visible: Boolean) {
        surfaceCompose?.visibility = if (visible) View.VISIBLE else View.INVISIBLE

        super.updateSurfaceVisible(visible)
    }

    override fun onPlayerCreated(player: ExoPlayer) {
        super.onPlayerCreated(player)

        surfaceState?.player = player
        transportState?.player = player
        statsCollector.onPlayerCreated(player)
    }

    override fun onPlayerReleased() {
        super.onPlayerReleased()

        surfaceState?.player = null
        transportState?.player = null
        statsCollector.onPlayerReleased()
        clearSuggestions()
    }

    override val statsHudVisible: Boolean
        get() = statsCollector.isHudEnabled

    override fun toggleStatsHud() {
        statsCollector.updateEnabled(!statsCollector.isHudEnabled)
    }

    override fun showControlsOverlay(runAnimation: Boolean) {
        val wasVisible = isControlsOverlayVisible()
        super.showControlsOverlay(runAnimation)
        updateSuggestionsVisibility()
        transportState?.isVisible = isControlsOverlayVisible() && !isShortsMode && !suggestionsFocused
        updateTopBar(
            if (isTopBarShown) 1f else 0f,
            resources.getInteger(R.integer.player_controls_fade_in_ms)
        )

        // Like the reference, the controls appear with the focus on play/pause (after the key that showed them has been
        // handled). Up is the exception: it goes to the progress bar (see dispatchNavigationKey)
        if (!wasVisible && !isShortsMode && view != null) {
            focusPlayOnShow = true
            view?.removeCallbacks(endFocusPlayOnShow)
            view?.postDelayed(endFocusPlayOnShow, FOCUS_PLAY_ON_SHOW_MS)
            // The transport takes the focus now: the release of the key that showed the controls must not reach a pill
            // (the move to play/pause is posted: focused now, that release would click the button)
            requestTransportFocus()
            view?.post { focusPlayPause() }
        }
    }

    override fun hideControlsOverlay(runAnimation: Boolean) {
        super.hideControlsOverlay(runAnimation)
        transportState?.isVisible = false
        updateTopBar(0f, resources.getInteger(R.integer.player_controls_fade_out_ms))
        suggestionsCompose?.visibility = View.GONE
        suggestionsFocused = false
        isSuggestionsPending = false
    }

    private fun onFocusChanged(oldFocus: View?, newFocus: View?) {
        // The seek bar: the View one, or the Compose row's (its host view gets the focus, the seek bar inside)
        val onProgress = newFocus != null && (
            newFocus.id == R.id.playback_progress ||
                isInside(newFocus, transportCompose)
            )

        if (onProgress && focusPlayOnShow) {
            focusPlayOnShow = false
            requireNotNull(newFocus).post { focusPlayPause() }
            return
        }
    }

    private fun focusPlayPause() {
        if (isSuggestionsShown()) {
            return
        }

        val transportState = transportState

        if (transportState != null) {
            requestTransportFocus()
            transportState.requestPlayPauseFocus()
            return
        }

        val playPause = findPlayPause(view)

        playPause?.requestFocus()
    }

    /**
     * Right away, before the controls are drawn: while they're hidden the progress bar usually has the focus already (the row
     * presenter gives it back when they fade out, see PlaybackTransportRowPresenter#onReappear), so nothing moves.
     */
    private fun focusProgress() {
        if (isSuggestionsShown()) {
            return
        }

        val transportState = transportState

        if (transportState != null) {
            requestTransportFocus()
            transportState.requestSeekFocus()
            return
        }

        val progress = view?.findViewById<View>(R.id.playback_progress)

        if (progress != null && !progress.hasFocus()) {
            progress.requestFocus()
        }
    }

    /**
     * The Compose focus request only moves within the Compose view: the view itself takes the Android focus first
     * (from the pills, which may have taken it while the transport was not focusable yet).
     */
    private fun requestTransportFocus() {
        val transportCompose = transportCompose

        if (transportCompose != null && !transportCompose.hasFocus()) {
            transportCompose.requestFocus()
        }
    }

    override val controlsBackgroundResId: Int get() = ColorScheme.drawable(requireContext(), R.attr.PlayerScrimControls, R.drawable.player_scrim_controls)

    override val suggestionsBackgroundResId: Int get() = ColorScheme.drawable(requireContext(), R.attr.PlayerScrimSuggestions, R.drawable.player_scrim_suggestions)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.viewTreeObserver.addOnGlobalLayoutListener(styleProgress)
        view.viewTreeObserver.addOnGlobalFocusChangeListener(focusChanged)

        if (view is ViewGroup) {
            createTopBar(view)
            createSuggestions(view)
            createStatsHud(view)
        }

        // The player's loading spinner looks like the rest of the interface
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                if (view.getChildAt(i) is ProgressBar) {
                    Spinner.apply(view.getChildAt(i) as ProgressBar)
                }
            }
        }
    }

    private fun createStatsHud(root: ViewGroup) {
        if (statsHudCompose != null) return
        val hud = ComposeView(requireContext()).apply {
            isFocusable = false
            isFocusableInTouchMode = false
            setContent {
                CoveTheme {
                    val snapshot by statsCollector.snapshot.collectAsState()
                    PlaybackStatsHud(stats = snapshot)
                }
            }
        }
        val params = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.START
        ).apply {
            val margin = (24f * resources.displayMetrics.density).toInt()
            setMargins(margin, margin, margin, margin)
        }
        root.addView(hud, params)
        statsHudCompose = hud
    }

    /**
     * The Compose top bar (title and metadata line) over the video, under the controls row: it takes the
     * place of the View description card (see styleDescription). The corner clock keeps its own view
     * over the scrim.
     */
    private fun createTopBar(root: ViewGroup) {
        if (topBar != null) {
            return
        }

        val state = PlayerTopBarState()
        topBarState = state
        val bar = ComposeView(requireContext())
        topBar = bar
        bar.id = R.id.player_top_bar
        bar.isFocusable = false
        bar.isFocusableInTouchMode = false
        bar.setPlayerTopBarContent(state)

        val params = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.TOP
        )
        val dock = root.indexOfChild(root.findViewById(R.id.playback_controls_dock))
        root.addView(bar, if (dock >= 0) dock else root.childCount, params)
        bar.alpha = 0f

        val cornerOverlay = root.findViewById<ViewGroup>(R.id.player_overlay_wrapper)
        if (cornerOverlay != null) {
            val gapPx = (16f * resources.displayMetrics.density).toInt()
            val syncInset = {
                var hasVisibleClock = false
                for (i in 0 until cornerOverlay.childCount) {
                    if (cornerOverlay.getChildAt(i).isVisible) {
                        hasVisibleClock = true
                        break
                    }
                }
                topBarState?.trailingInsetPx = if (hasVisibleClock && cornerOverlay.width > 0) {
                    cornerOverlay.width + gapPx
                } else {
                    0
                }
            }
            val listener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> syncInset() }
            cornerOverlay.addOnLayoutChangeListener(listener)
            cornerOverlayView = cornerOverlay
            cornerOverlayListener = listener
            syncInset()
        }

        updateTopBarContent()
    }

    /**
     * The title and the metadata line as the player glue holds them: one source for both the (hidden)
     * View card and this bar, held titles included.
     */
    private fun updateTopBarContent() {
        val topBarState = topBarState
        val glue = glue

        if (topBarState == null || glue == null) {
            return
        }

        val title = glue.title
        topBarState.title = title?.toString() ?: ""
        topBarState.subtitle = glue.subtitle
    }

    /**
     * The top bar shows with the controls row (row 0), and fades when the suggestions take its place,
     * as the View card did. Not in shorts: that screen has its own overlay.
     */
    private fun updateTopBar(alpha: Float, durationMs: Int) {
        val topBar = topBar ?: return

        if (topBar.alpha == alpha || alpha == topBar.getTag(R.id.action_group)) {
            return
        }

        topBar.setTag(R.id.action_group, alpha)
        topBar.animate().cancel()
        topBar.animate().alpha(alpha).setDuration(durationMs.toLong())
            .withEndAction { topBar.setTag(R.id.action_group, null) }
    }

    private val isTopBarShown: Boolean
        get() = isControlsOverlayVisible() && !isShortsMode && playerRowIndex == 0

    // Suggestions

    /**
     * The Compose suggestions host, over the lower part of the screen: the rows the Leanback host
     * drew, as Compose rows of the existing [com.campsite1191.cove.ui.components.VideoCard].
     */
    private fun createSuggestions(root: ViewGroup) {
        if (suggestionsCompose != null) {
            return
        }

        val compose = ComposeView(requireContext())
        compose.isFocusable = true
        compose.isFocusableInTouchMode = true
        compose.setPlaybackSuggestionsContent(suggestionsState, suggestionsCallbacks)

        val params = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
            Gravity.TOP
        )
        params.topMargin = resources.getDimensionPixelSize(R.dimen.player_suggestions_top)
        root.addView(compose, params)
        compose.visibility = View.GONE
        suggestionsCompose = compose
    }

    /**
     * One suggestions row of the Compose host: its title, the app-owned list of its cards, and the
     * size the cards are drawn at.
     */
    private class SuggestionRow(
        val title: String,
        val adapter: VideoGroupObjectAdapter,
        val cardWidthResId: Int,
        val thumbHeightResId: Int
    )

    private inner class SuggestionsCallbacksImpl : PlaybackSuggestionsCallbacks {
        override fun onItemClicked(video: Video) {
            playbackPresenter.onSuggestionItemClicked(video)
        }

        override fun onItemLongClicked(video: Video) {
            playbackPresenter.onSuggestionItemLongClicked(video)
        }

        override fun onItemFocused(row: Int, item: Int, video: Video) {
            focusedSuggestionRow = row
            isSuggestionsPending = false

            val adapter = suggestionRows.getOrNull(row)?.adapter
            val index = adapter?.indexOf(video) ?: -1
            if (adapter != null && index != -1) {
                when (suggestionContinuation.onItemSelected(adapter, index)) {
                    RowContinuation.END -> playbackPresenter.onScrollEnd(video)
                    RowContinuation.NEAR_END -> playbackPresenter.onScrollNearEnd(video)
                }
            }

            updateSuggestionBackground(video)
            showControlsRow(row)
        }

        override fun onSuggestionsFocusChanged(focused: Boolean) {
            if (suggestionsFocused == focused) {
                return
            }

            suggestionsFocused = focused
            if (focused) {
                isSuggestionsPending = false
            }

            updateSuggestionsVisibility()
            transportState?.isVisible = isControlsOverlayVisible() && !isShortsMode && !suggestionsFocused
            showControlsRow(playerRowIndex)

            // Back on the controls: their own background
            if (!focused) {
                updatePlayerBackground()
            }
        }
    }

    private fun publishSuggestions() {
        suggestionsState.rows = suggestionRows.map { row ->
            SuggestionRowModel(
                title = row.title,
                videos = row.adapter.all.toImmutableList(),
                cardWidthPx = resources.getDimensionPixelSize(row.cardWidthResId),
                thumbHeightPx = resources.getDimensionPixelSize(row.thumbHeightResId),
                textAreaPx = resources.getDimensionPixelSize(R.dimen.tile_text_area)
            )
        }.toImmutableList()
        suggestionsState.revision++

        focusPendingSuggestion()
    }

    private fun rowSizeResIds(group: VideoGroup): IntArray = if (group.isChapters()) {
        intArrayOf(R.dimen.player_chapter_width, R.dimen.player_chapter_thumb_height)
    } else {
        // Shorts are drawn as the other cards in the Cove skin
        intArrayOf(R.dimen.player_tile_width, R.dimen.player_tile_thumb_height)
    }

    private fun rowIndexOf(adapter: VideoGroupObjectAdapter): Int = suggestionRows.indexOfFirst { it.adapter === adapter }

    override fun updateSuggestions(group: VideoGroup) {
        if (group.isEmpty()) {
            return
        }

        val action = group.action

        if (action == VideoGroup.ACTION_SYNC) {
            suggestionAdapters[group.id]?.sync(group)
            publishSuggestions()
            return
        } else if (action == VideoGroup.ACTION_REPLACE) {
            suggestionAdapters[group.id]?.let { adapter ->
                adapter.clear()
                adapter.add(group)
                publishSuggestions()
            }
            return
        }

        val existingAdapter = GridHelper.findRelatedAdapter(suggestionAdapters, group) { }

        if (existingAdapter == null) {
            val adapter = VideoGroupObjectAdapter(group)
            val groupId = group.id
            suggestionAdapters[groupId] = adapter
            // Its last card hidden by a filter: the empty row goes, as after a removal
            adapter.updateOnFiltered {
                if (suggestionAdapters[groupId] !== adapter || !adapter.isEmpty()) {
                    return@updateOnFiltered
                }

                val index = rowIndexOf(adapter)
                if (index != -1) {
                    suggestionRows.removeAt(index)
                    suggestionAdapters.remove(groupId)
                    publishSuggestions()
                }
            }

            val size = rowSizeResIds(group)
            val row = SuggestionRow(group.title ?: "", adapter, size[0], size[1])
            val position = group.position

            if (position == -1 || position > suggestionRows.size) {
                suggestionRows.add(row)
            } else {
                suggestionRows.add(position, row)
            }
        } else {
            existingAdapter.add(group) // continue
        }

        publishSuggestions()
    }

    override fun removeSuggestions(group: VideoGroup) {
        val adapter = suggestionAdapters[group.id] ?: return
        adapter.remove(group)

        if (adapter.isEmpty()) {
            val index = rowIndexOf(adapter)
            if (index != -1) {
                suggestionRows.removeAt(index)
                suggestionAdapters.remove(group.id)
            }
        }

        publishSuggestions()
    }

    override fun getSuggestionsIndex(group: VideoGroup): Int {
        val adapter = suggestionAdapters[group.id] ?: return -1
        return rowIndexOf(adapter)
    }

    override fun getSuggestionsByIndex(rowIndex: Int): VideoGroup? {
        val row = suggestionRows.getOrNull(rowIndex) ?: return null
        return VideoGroup.from(ArrayList(row.adapter.all))
    }

    override fun focusSuggestedItem(index: Int) {
        val row = suggestionRows.firstOrNull() ?: return
        if (row.adapter.isEmpty()) {
            return
        }

        requestSuggestionsFocus(0, index.coerceIn(0, row.adapter.size() - 1))
    }

    override fun focusSuggestedItem(video: Video) {
        if (pendingSuggestionFocusVideo != null || video.group == null) {
            return
        }

        pendingSuggestionFocusVideo = video
        focusPendingSuggestion()
    }

    private fun focusPendingSuggestion() {
        val video = pendingSuggestionFocusVideo ?: return
        val group = video.group ?: run {
            pendingSuggestionFocusVideo = null
            return
        }
        val adapter = suggestionAdapters[group.id] ?: run {
            // Probably a leftover from the previous player instance
            pendingSuggestionFocusVideo = null
            return
        }
        val rowIndex = rowIndexOf(adapter)
        val itemIndex = adapter.indexOf(video)

        if (rowIndex != -1 && itemIndex != -1) {
            pendingSuggestionFocusVideo = null
            requestSuggestionsFocus(rowIndex, itemIndex)
        }
    }

    override fun resetSuggestedPosition() {
        updatePlayerRowIndex(0)
    }

    override fun clearSuggestions() {
        suggestionRows.clear()
        suggestionAdapters.clear()
        pendingSuggestionFocusVideo = null
        suggestionsFocused = false
        focusedSuggestionRow = -1
        isSuggestionsPending = false
        publishSuggestions()
    }

    override fun isSuggestionsEmpty(): Boolean = suggestionRows.isEmpty()

    override val playerRowIndex: Int get() = if (suggestionsFocused || isSuggestionsPending) 1 else 0

    override fun updatePlayerRowIndex(index: Int) {
        if (index == 0) {
            isSuggestionsPending = false
            if (isControlsOverlayVisible()) {
                requestControlsFocus()
            }
            showControlsRow(0)
        } else if (!isSuggestionsEmpty()) {
            requestSuggestionsFocus(0, 0)
        }
    }

    private fun requestSuggestionsFocus(row: Int, item: Int) {
        val compose = suggestionsCompose ?: return

        isSuggestionsPending = true
        suggestionsState.requestFocus(row, item)
        updateSuggestionsVisibility()

        // After the layout of the host it was just shown in: a view that was GONE has no bounds to take the focus in yet
        compose.post {
            if (compose.isVisible) {
                compose.requestFocus()
            }
        }
    }

    private fun requestControlsFocus() {
        val transportState = transportState

        if (transportState != null) {
            requestTransportFocus()
            transportState.requestPlayPauseFocus()
        } else {
            findPlayPause(view)?.requestFocus()
        }
    }

    /**
     * The Compose rows show only while the overlay does and the suggestions have the focus, as the
     * Leanback rows scrolled in and out.
     */
    private fun updateSuggestionsVisibility() {
        val compose = suggestionsCompose ?: return

        // GONE, not just transparent: the host must not take the focus (or a key) while the controls have it
        val shown = isControlsOverlayVisible() && !isShortsMode && playerRowIndex != 0
        compose.visibility = if (shown) View.VISIBLE else View.GONE
    }

    // Shorts

    override fun updateVideo(video: Video?) {
        super.updateVideo(video)
        this.video = video
        transportState?.isLive = video != null && video.isLive && !video.isLiveEnd
        transportState?.isBufferOnStreamsDisabled = playerTweaksDataValue.isBufferOnStreamsDisabled
        updateShortsMode()
        updateTopBarContent()
    }

    /**
     * The metadata of the video is in: the Compose seek preview gets the video and its duration
     * (the duration may still be 0 here, the seek bar inits it once it knows it).
     */
    override fun loadStoryboard() {
        seekPreview?.init(videoProp, durationMsValue)
    }

    override fun updateTitle(title: String?) {
        super.updateTitle(title)
        updateTopBarContent()
    }

    override fun holdTitle(title: String?) {
        super.holdTitle(title)
        updateTopBarContent()
    }

    override fun onRenderedFirstFrame() {
        super.onRenderedFirstFrame()

        if (isShortsMode) {
            Utils.postDelayed(prefetchNextShort, VideoLoaderController.FOCUS_PREFETCH_DWELL_MS)
        }
    }

    /**
     * Shorts are swiped quickly: the next one is loaded while the current one plays.
     */
    private fun prefetchNextShort() {
        val video = video ?: return
        val videos = video.group?.videos ?: return
        val index = videos.indexOf(video)

        if (index != -1 && index + 1 < videos.size) {
            VideoLoaderController.prefetchFocused(videos[index + 1])
        }
    }

    override fun updateChannelIcons(iconUrls: List<String>?) {
        super.updateChannelIcons(iconUrls)
        shorts?.updateChannelIcons(iconUrls)
    }

    override fun setButtonState(buttonId: Int, buttonState: Int) {
        super.setButtonState(buttonId, buttonState)
        val shorts = shorts
        if (shorts != null && isShortsMode) {
            shorts.refreshActions()
        }
    }

    /**
     * Arrow keys that behave like the reference:<br></br>
     * up shows the controls too (the base one only moves the focus), unless up is set to skip to the previous video. The
     * focus lands on the progress bar, the control up leads to, in one press (#166);<br></br>
     * down from the progress bar goes back to play/pause (not to the button that happens to be below the knob).<br></br>
     * Only the press: the release goes on to the player like any other. Its controller drops a press while the release of
     * the previous one is missing (see VideoPlayerGlue#isSingleKeyDown), and the release of the up that closes the controls
     * through the top edge comes once they're hidden: consumed here, the next OK only showed the controls again instead of
     * pausing (#78).
     * @return true if consumed
     */
    fun dispatchNavigationKey(event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN || isShortsMode || view == null) {
            return false
        }

        // From the next press on the user moves the focus: only the presenter's own move to the progress bar is taken back,
        // a quick up to the progress bar stays there (#166)
        focusPlayOnShow = false

        if (event.keyCode == KeyEvent.KEYCODE_DPAD_UP && !isControlsOverlayVisible() &&
            !playerTweaksDataValue.isQuickSkipVideosAltEnabled && !isDpadUpNextChapter()
        ) {
            notifyKey(event)
            // Not this class' showControlsOverlay: it moves the focus to play/pause, a frame later
            super.showControlsOverlay(true)
            focusProgress()
            return true
        }

        val focus = view?.findFocus()

        if (event.keyCode == KeyEvent.KEYCODE_DPAD_DOWN && focus != null && focus.id == R.id.playback_progress) {
            notifyKey(event)
            focusPlayPause()
            return true
        }

        // Down from the controls goes into the suggestions, as it did with the rows; up from their first row back
        if (event.keyCode == KeyEvent.KEYCODE_DPAD_DOWN && isControlsOverlayVisible() && !suggestionsFocused && !isSuggestionsEmpty()) {
            notifyKey(event)
            requestSuggestionsFocus(0, 0)
            return true
        }

        if (event.keyCode == KeyEvent.KEYCODE_DPAD_UP && suggestionsFocused && focusedSuggestionRow <= 0) {
            notifyKey(event)
            requestControlsFocus()
            return true
        }

        return false
    }

    /**
     * The player controller still sees the key (e.g. it restarts the controls auto hide timeout).
     */
    private fun notifyKey(event: KeyEvent) {
        glue?.onKey(view, event.keyCode, event)
    }

    /**
     * The shorts screen places the video itself: the gravity set around dialogs (fit the video next to a panel and back)
     * would move it out of its area.
     */
    override fun updateVideoGravity(gravity: Int) {
        if (isShortsMode) {
            return
        }

        super.updateVideoGravity(gravity)
    }

    /**
     * Shorts screen handles the keys itself (no controls overlay).
     * @return true if consumed
     */
    fun dispatchShortsKey(event: KeyEvent): Boolean {
        val shorts = shorts

        if (!isShortsMode || shorts == null) {
            return false
        }

        if (shorts.isPanelFocused()) {
            return shorts.onPanelKey(event)
        }

        if (event.keyCode == KeyEvent.KEYCODE_BACK) {
            return false
        }

        return shorts.onVideoKey(event)
    }

    @SuppressLint("RtlHardcoded") // The shorts layout is left to right in every language (see shorts_overlay)
    private fun updateShortsMode() {
        val video = video
        val shorts = video != null && (video.isShorts || video.belongsToShortsGroup())
        val root = view ?: return

        if (shorts && this.shorts == null) {
            createShortsOverlay(root as ViewGroup)
        }

        isShortsMode = shorts

        if (shorts) {
            transportState?.isVisible = false
            updateTopBar(0f, 0)
        }

        val surface = root.findViewById<View>(R.id.surface_root)
        if (surface != null && surface.layoutParams is FrameLayout.LayoutParams) {
            val params = surface.layoutParams as FrameLayout.LayoutParams
            if (shorts) {
                params.width = resources.getDimensionPixelSize(R.dimen.shorts_video_width)
                params.height = ViewGroup.LayoutParams.MATCH_PARENT
                // At the left in every language: the shorts overlay is laid out left to right around it
                params.gravity = Gravity.LEFT or Gravity.TOP
                params.leftMargin = resources.getDimensionPixelSize(R.dimen.shorts_video_left)
            } else {
                params.width = ViewGroup.LayoutParams.MATCH_PARENT
                params.height = ViewGroup.LayoutParams.MATCH_PARENT
                params.gravity = Gravity.CENTER
                params.leftMargin = 0
            }
            surface.layoutParams = params
        }

        centerProgressBar(root as ViewGroup, shorts)

        val overlay = this.shorts
        if (overlay != null) {
            overlay.visibility = if (shorts) View.VISIBLE else View.GONE
            if (shorts) {
                hideControlsOverlay(false)
                overlay.bind(requireNotNull(video))
                val left = resources.getDimensionPixelSize(R.dimen.shorts_video_left)
                // Before the first layout the root has no size yet
                val height = if (root.height > 0) root.height else resources.displayMetrics.heightPixels
                overlay.setVideoRect(left, 0, left + resources.getDimensionPixelSize(R.dimen.shorts_video_width), height)
            }
        }
    }

    /**
     * The loading spinner is centered on the screen: in shorts it follows the video area instead.
     */
    private fun centerProgressBar(root: ViewGroup, shorts: Boolean) {
        val videoCenter = resources.getDimensionPixelSize(R.dimen.shorts_video_left) +
            resources.getDimensionPixelSize(R.dimen.shorts_video_width) / 2
        val width = if (root.width > 0) root.width else resources.displayMetrics.widthPixels
        val shift = if (shorts) videoCenter - width / 2f else 0f

        for (i in 0 until root.childCount) {
            val child = root.getChildAt(i)
            if (child is ExpressiveSpinnerView || child is ProgressBar) {
                child.translationX = shift
            }
        }
    }

    private fun createShortsOverlay(root: ViewGroup) {
        val overlay = ShortsOverlay.inflate(root)
        shorts = overlay
        overlay.updateListener(object : ShortsOverlay.Listener {
            override fun onShortsAction(actionId: Int) {
                glue?.performAction(actionId)
            }

            override fun onShortsNext() {
                glue?.next()
            }

            override fun onShortsPrevious() {
                glue?.previous()
            }

            override fun onShortsTogglePlayback() {
                glue?.togglePlayback()
            }

            override fun onShortsMore() {
                video?.let { videoMenuPresenter.also { menu -> menu.context = context }.showMenu(it) }
            }

            override fun isShortsActionActive(actionId: Int): Boolean = glue?.isActionActive(actionId) == true

            override val shortsPositionMs: Long get() = positionMsValue

            override val shortsDurationMs: Long get() = durationMsValue

            override fun isShortsPlaying(): Boolean {
                // Not isPlaying(): false while the next short loads, the play icon is only for a pause
                return playWhenReady
            }
        })
        // Above the video, below nothing: the controls overlay is not used for shorts
        root.addView(overlay)
    }

    override fun onDestroyView() {
        view?.viewTreeObserver?.removeOnGlobalLayoutListener(styleProgress)
        view?.viewTreeObserver?.removeOnGlobalFocusChangeListener(focusChanged)
        view?.removeCallbacks(endFocusPlayOnShow)
        Utils.removeCallbacks(prefetchNextShort)
        cornerOverlayListener?.let { cornerOverlayView?.removeOnLayoutChangeListener(it) }
        cornerOverlayListener = null
        cornerOverlayView = null
        topBar = null
        topBarState = null
        surfaceCompose = null
        surfaceState = null
        activeVideoSurface = null
        statsHudCompose = null
        transportCompose = null
        transportState = null
        seekPreview = null
        suggestionsCompose = null
        super.onDestroyView()
    }

    private fun styleOverlay() {
        val root = view ?: return

        showControlsRow(0)
        styleDescription(root)
        styleProgress(root)
        styleTransport(root)
    }

    /**
     * The Compose transport row (times, seek bar, play/pause and the action pills) over the row's
     * bottom: it takes the place of the Leanback transport views, which stay in the layout (the
     * presenter binds them for seek mode and progress updates) but are hidden. The Leanback
     * controls bar itself is gone: the pills are the app-owned actions, drawn here.
     */
    private fun styleTransport(root: View) {
        if (transportCompose == null) {
            val view = root.findViewById<View>(R.id.transport_compose)

            if (view is ComposeView) {
                transportCompose = view
                val state = TransportState()
                transportState = state
                state.isLive = video?.let { it.isLive && !it.isLiveEnd } == true
                state.isBufferOnStreamsDisabled = playerTweaksDataValue.isBufferOnStreamsDisabled
                state.liveDurationProvider = { durationMsValue }
                // The storyboard preview the seek bar shows while scrubbing (the Leanback row's thumbs are gone)
                val preview = SeekPreviewState(requireContext())
                seekPreview = preview
                state.seekPreview = preview
                preview.init(video, durationMsValue)
                view.setTransportContent(state, transportCallbacks)

                val glue = glue
                if (glue != null) {
                    glue.transportState = state
                    val adapter = glue.playerAdapter

                    if (adapter is Media3PlayerAdapter) {
                        state.player = adapter.player
                    }
                }
            }
        }

        // Up from the Compose seek bar hides the overlay itself: the top edge (which clears its own focus to do it)
        // would loop with the focus search while the other transport views are hidden. First: while it can still
        // take the focus, hiding another view hands it over and it clears it back and forth.
        hideView(root, R.id.top_edge)
        hideView(root, R.id.time_info)
        hideView(root, R.id.playback_progress)
    }

    /**
     * What the Compose transport row asks: the same actions the leanback transport took.
     */
    private inner class TransportCallbacksImpl : TransportCallbacks {
        override fun onPlayPauseClicked() {
            glue?.togglePlayback()
        }

        override fun onSeekBy(deltaMs: Long) {
            if (transportState?.player == null) return
            val duration = durationMsValue
            var target = max(0L, positionMsValue + deltaMs)
            if (duration > 0L) {
                target = min(target, duration)
            }
            if (deltaMs < 0L && isRewindRefused(target)) {
                return
            }
            updatePositionMs(target)
            playbackPresenter.onSeekPositionChanged(target)
            playbackPresenter.onSeekUiChanged()
        }

        override fun onLiveClicked() {
            glue?.onLiveClicked()
        }

        override fun onFocusExit(forward: Boolean) {
            transportState?.requestPillFocus(forward)
        }

        override fun onPillClicked(pill: TransportPill) {
            glue?.onPlaybackActionClicked(pill.action)
        }

        override fun onPillLongClicked(pill: TransportPill): Boolean = glue?.onPlaybackActionLongClicked(pill.action) == true

        override fun onFocusSeek() {
            focusProgress()
        }

        override fun onTopEdgeFocused() {
            showOverlay(false)
        }
    }

    /**
     * Like the reference, controls and title make room for the suggestions.
     */
    private fun showControlsRow(selectedPosition: Int) {
        val root = view ?: return
        val rowIndex = if (suggestionsFocused || isSuggestionsPending) 1 else selectedPosition
        val alpha = if (rowIndex <= 0) 1f else 0f

        for (id in intArrayOf(R.id.controls_card, R.id.transport_row, R.id.transport_compose)) {
            val view = root.findViewById<View>(id)
            // Self-correcting (also called on layout): only start an animation when the target changes
            if (view != null && view.alpha != alpha && alpha != view.getTag(R.id.action_group)) {
                view.setTag(R.id.action_group, alpha)
                view.animate().cancel()
                view.animate().alpha(alpha).setDuration(Theme.ANIM_FAST_MS.toLong())
                    .withEndAction { view.setTag(R.id.action_group, null) }
            }
        }

        updateTopBar(
            if (isControlsOverlayVisible() && !isShortsMode && rowIndex <= 0) 1f else 0f,
            Theme.ANIM_FAST_MS
        )
    }

    /**
     * Title and metadata margins are recomputed by the description presenter on every bind.<br></br>
     * Runs after every layout, so it only sets values that stay set. Two of them didn't, and asked for a new layout on every
     * frame, video playing or not (#201):<br></br>
     * the title, the metadata line and the body share one LayoutParams (see MaxControlsVideoPlayerGlue.fixThumbOverlapping), so
     * the metadata line's top margin is the title's too: a second one for the title only changed it back and forth;<br></br>
     * the title's line spacing isn't touched: the title is a ResizingTextView, which restores its own spacing on every measure. On
     * one line the spacing changes nothing anyway (none after the last line).
     */
    private fun styleDescription(root: View) {
        val title = root.findViewById<View>(R.id.player_details_title)
        val subtitle = root.findViewById<View>(R.id.player_details_subtitle)

        // The Compose top bar shows the same lines: the View card stays for the description presenter's binds, never shown.
        // The whole container, after every layout: the bind makes its views (the image, the dock, the text views) visible
        // again, and it is GONE in the layout too, so none of them can draw.
        val card = root.findViewById<View>(R.id.controls_card)

        if (card != null && card.visibility != View.GONE) {
            card.visibility = View.GONE
        }

        // The title's top margin too (see above)
        if (subtitle != null) {
            setTopMargin(subtitle, resources.getDimensionPixelSize(R.dimen.player_meta_top))
        }

        // Title and metadata line (author, views, date and the SmartTube extras: likes, dislikes, comments, subscribers) on one
        // line each, as wide as the row leaves them (TransportRowLayout), the end cut with an ellipsis
        singleLine(title)
        singleLine(subtitle)
    }

    /**
     * The progress bar is created by the controls row presenter. Style it once it exists.
     */
    private fun styleProgress(root: View) {
        val view = root.findViewById<View>(R.id.playback_progress)

        if (view !is SeekBar || view.getTag(R.id.action_group) == true) {
            return
        }

        view.setTag(R.id.action_group, true)
        view.updateBarHeight(resources.getDimensionPixelSize(R.dimen.player_bar_height))
        view.updateActiveBarHeight(resources.getDimensionPixelSize(R.dimen.player_bar_active_height))
        view.updateActiveRadius(resources.getDimensionPixelSize(R.dimen.player_knob_radius))
        view.updateTrackColor(ContextCompat.getColor(requireContext(), R.color.white_30))
        // The played part in the color of the scheme (as the classic player), focused or not: the focus shows as the taller
        // bar and its knob
        val accent = ColorScheme.accent(requireContext())
        view.updateProgressColor(accent)
        // The knob stays white (the SeekBar default): accent on the accent segment would vanish
    }

    private companion object {
        private const val FOCUS_PLAY_ON_SHOW_MS = 1_000L

        private fun isInside(view: View, group: ViewGroup?): Boolean {
            if (group == null) {
                return false
            }

            var current: View? = view
            while (current != null) {
                if (current === group) {
                    return true
                }
                current = current.parent as? View
            }

            return false
        }

        private fun findPlayPause(view: View?): View? {
            if (view == null || view.visibility != View.VISIBLE) {
                return null
            }

            if (view.getTag(R.id.play_pause) == true) {
                return view
            }

            if (view is ViewGroup) {
                for (i in 0 until view.childCount) {
                    val result = findPlayPause(view.getChildAt(i))
                    if (result != null) {
                        return result
                    }
                }
            }

            return null
        }

        private fun hideView(root: View, id: Int) {
            val view = root.findViewById<View>(id)

            // Not GONE: the presenter restores some of them when the controls reappear (see PlaybackTransportRowPresenter)
            if (view != null && view.visibility != View.INVISIBLE) {
                // No focus first: hiding a focused view moves the focus, and the top edge clears it right back
                view.isFocusable = false
                view.visibility = View.INVISIBLE
            }
        }

        private fun singleLine(view: View?) {
            if (view is TextView && view.transformationMethod !is SingleLineTransformationMethod) {
                view.isSingleLine = true
                view.ellipsize = TextUtils.TruncateAt.END
            }
        }

        private fun setTopMargin(view: View, margin: Int) {
            if (view.layoutParams is ViewGroup.MarginLayoutParams) {
                val params = view.layoutParams as ViewGroup.MarginLayoutParams
                if (params.topMargin != margin) {
                    params.topMargin = margin
                    view.layoutParams = params
                }
            }
        }
    }
}
