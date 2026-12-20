package com.liskovsoft.smartyoutubetv2.tv.ui.playback

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.Build.VERSION
import android.os.Bundle
import android.os.SystemClock
import android.text.SpannableString
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ReplacementSpan
import android.util.Log
import android.util.SparseArray
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import androidx.leanback.app.RowsSupportFragment
import androidx.leanback.media.PlayerAdapter
import androidx.leanback.widget.ArrayObjectAdapter
import androidx.leanback.widget.ClassPresenterSelector
import androidx.leanback.widget.HeaderItem
import androidx.leanback.widget.ListRow
import androidx.leanback.widget.ListRowPresenter
import androidx.leanback.widget.ObjectAdapter
import androidx.leanback.widget.OnItemViewSelectedListener
import androidx.leanback.widget.Presenter
import androidx.leanback.widget.Row
import androidx.leanback.widget.RowPresenter
import androidx.leanback.widget.RowPresenter.ViewHolder
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.extractor.text.Subtitle
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.liskovsoft.googlecommon.common.helpers.YouTubeHelper
import com.liskovsoft.mediaserviceinterfaces.data.EndScreenItem
import com.liskovsoft.mediaserviceinterfaces.data.InfoCardItem
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.sharedutils.helpers.MessageHelpers
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager.PlayerUI
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.ChatReceiver
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.SeekBarSegment
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView
import com.liskovsoft.smartyoutubetv2.common.autoframerate.VideoFrameRateHint
import com.liskovsoft.smartyoutubetv2.common.diagnostics.PlayerCommands
import com.liskovsoft.smartyoutubetv2.common.diagnostics.Plays
import com.liskovsoft.smartyoutubetv2.common.diagnostics.VideoStart
import com.liskovsoft.smartyoutubetv2.common.diagnostics.VideoStarts
import com.liskovsoft.smartyoutubetv2.common.exoplayer.controller.ExoPlayerController
import com.liskovsoft.smartyoutubetv2.common.exoplayer.other.CensoredWords.Range
import com.liskovsoft.smartyoutubetv2.common.exoplayer.other.PlayerDiagnostics
import com.liskovsoft.smartyoutubetv2.common.exoplayer.other.PlayerFactory
import com.liskovsoft.smartyoutubetv2.common.exoplayer.other.SubtitleManager
import com.liskovsoft.smartyoutubetv2.common.exoplayer.renderer.TvRenderersFactory
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.FormatItem
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.RestoreTrackSelector
import com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerClockData
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerTweaksData
import com.liskovsoft.smartyoutubetv2.common.utils.CompactInfo
import com.liskovsoft.smartyoutubetv2.common.utils.Utils
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.adapter.VideoGroupObjectAdapter
import com.liskovsoft.smartyoutubetv2.tv.presenter.CardHold
import com.liskovsoft.smartyoutubetv2.tv.presenter.CustomListRowPresenter
import com.liskovsoft.smartyoutubetv2.tv.presenter.ShortsCardPresenter
import com.liskovsoft.smartyoutubetv2.tv.presenter.VideoCardPresenter
import com.liskovsoft.smartyoutubetv2.tv.presenter.base.LongClickPresenter
import com.liskovsoft.smartyoutubetv2.tv.presenter.base.OnItemLongPressedListener
import com.liskovsoft.smartyoutubetv2.tv.service.PlaybackMediaSessionService
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.GridFragmentHelper
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity
import com.liskovsoft.smartyoutubetv2.tv.ui.common.UriBackgroundManager
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.misc.ProgressBarManager
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks.PlaybackTransportRowPresenter
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.mod.SeekModePlaybackFragment
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.mod.surface.SurfacePlaybackFragmentGlueHost
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.other.Media3PlayerAdapter
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.other.VideoPlayerGlue
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.other.VideoPlayerGlue.OnActionClickedListener
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.previewtimebar.StoryboardSeekDataProvider
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.chat.LiveChatView
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.endscreen.EndScreenView
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.infocard.InfoCardView
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.startgraph.StartGraphView
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.time.CornerClocksUpdater
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.time.setCornerClocksContent
import com.liskovsoft.smartyoutubetv2.tv.util.RowContinuation
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil
import java.io.InputStream
import java.util.HashMap
import java.util.HashSet
import java.util.regex.Pattern

/**
 * Plays selected video, loads playlist and related videos, and delegates playback to
 * [VideoPlayerGlue].
 */
open class PlaybackFragment : SeekModePlaybackFragment(), PlaybackView {
    private companion object {
        private val TAG = PlaybackFragment::class.java.simpleName
        private const val SELECTED_VIDEO_ID = "SelectedVideoId"
        private const val SUGGESTIONS_START_INDEX = 1

        /**
         * A command of the media session this soon after a media key it was given came from that key (see #getMediaSessionSender)
         */
        private const val MEDIA_KEY_COMMAND_MS = 1_000L

        // The views segment of the line ("23M views", "No views")
        private val VIEWS_PART = Pattern.compile("(?i)^(no|[0-9][0-9.,]*[kmb]?)[\\s\\u00A0]+views?$")

        // Roboto's cap height: the height of the digits the metadata icons sit next to
        private const val META_CAP_HEIGHT_RATIO = 0.72f

        // The optical gap each side of a metadata glyph, as a share of its box: the placeholder is as
        // wide as the ink plus it, so the gap doesn't change with the glyph's ink width.
        private const val META_ICON_PADDING_RATIO = 0.1f

        // The box an icon's ink is measured in: 256 steps over the glyph's grid put an edge within
        // 1 / 256 of it, a tenth of a pixel at the line's size.
        private const val META_ICON_MEASURE_SIZE = 256

        // What a glyph fills of its box (see measureMetaIconInk), by drawable: drawn again for every span otherwise.
        private val META_ICON_INK = SparseArray<FloatArray>()
    }

    /**
     * Shown in place of the video's title (see #holdTitle), null for none
     */
    @Nullable
    private var heldTitle: String? = null

    private var playerGlue: VideoPlayerGlue? = null
    private var playerAdapter: Media3PlayerAdapter? = null
    private var player: ExoPlayer? = null

    /**
     * Why the player was last let go, while its video plays on (see Plays#onPlayerRemade), and when (elapsed realtime): null when it
     * was closed, or made again since
     */
    @Nullable
    private var releasedWhy: String? = null
    private var releasedAtMs: Long = 0
    private lateinit var playbackPresenter: PlaybackPresenter
    private var rowsAdapter: ArrayObjectAdapter? = null
    private lateinit var rowPresenter: CustomListRowPresenter
    private lateinit var cardPresenter: LongClickPresenter
    private lateinit var shortsPresenter: LongClickPresenter
    private var chaptersPresenter: LongClickPresenter? = null
    private lateinit var videoGroupAdapters: HashMap<Int, VideoGroupObjectAdapter>
    private val rowContinuation = RowContinuation()

    private lateinit var exoPlayerController: ExoPlayerController
    private lateinit var playerInitializer: PlayerFactory
    private var subtitleManager: SubtitleManager? = null

    /**
     * The player let go had shown subtitles (see showSubtitles): the one made after it shows them at once (see createPlayerObjects)
     */
    private var hadSubtitleManager = false
    private var playerDiagnostics: PlayerDiagnostics? = null
    private lateinit var backgroundManager: UriBackgroundManager
    private var rowsSupportFragment: RowsSupportFragment? = null
    private var isUIAnimationsEnabled = false

    /**
     * Whether the top right corner clocks of the video playing show and hide with the controls, by the clocks button (see
     * PlayerUIController). Null: as the setting (see PlayerClockData).
     */
    private var isCornerClocksAutoHide: Boolean? = null

    /**
     * The alpha the corner clocks were last set to (see updateCornerClocks), -1 for none yet: set at once, not faded
     */
    private var cornerClocksAlpha = -1f
    private var cornerClocksUpdater: CornerClocksUpdater? = null
    private var isEngineBlocked = false

    // The callback the media session service forwards to (see #createMediaSession), kept to be cleared with the player
    @Nullable
    private var mediaSessionCallback: MediaSession.Callback? = null

    /**
     * The media key the media session was last given, -1 for none, and when
     */
    private var mediaKeyCode = -1
    private var mediaKeyTimeMs: Long = 0
    private var isControlsShownPreviously: Boolean? = null
    private var pendingFocus: Video? = null
    private var selectedVideoId: String? = null
    private var endScreen: EndScreenView? = null
    private var hasEndScreen = false
    private var infoCard: InfoCardView? = null

    // Down handled by the cards: their up is too
    private val cardKeys = HashSet<Int>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(null) // trying to fix bug with presets

        if (getContext() == null) {
            throw IllegalStateException("Can't create PlaybackFragment: the context is null")
        }

        selectedVideoId = savedInstanceState?.getString(SELECTED_VIDEO_ID, null)
        videoGroupAdapters = HashMap()
        backgroundManager = getLeanbackActivity()!!.getBackgroundManager()
        backgroundManager.setBackgroundColor(ContextCompat.getColor(context!!, R.color.player_background))
        playerInitializer = PlayerFactory(context!!)

        playbackPresenter = PlaybackPresenter.instance(context!!)
        playbackPresenter.setView(this)
        exoPlayerController = ExoPlayerController(context!!, playbackPresenter)

        // Fix open previous video
        if (playbackPresenter.getVideo() != null) {
            selectedVideoId = null
        }

        initPresenters()
        setupEventListeners()
    }

    override fun onActivityCreated(@Nullable savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)

        playbackPresenter.onViewInitialized()

        val selectedVideoId = selectedVideoId
        if (selectedVideoId != null) {
            playbackPresenter.openVideo(selectedVideoId)
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val root = super.onCreateView(inflater, container, savedInstanceState)!!
        // A new corner, at full alpha
        cornerClocksAlpha = -1f

        // We should use internal progress manager because it's used in many places like Exo engine etc.
        // ProgressBar.setRootView already called at this moment.
        ProgressBarManager.setup(getProgressBarManager(), root as ViewGroup)

        endScreen = root.findViewById(R.id.end_screen)
        endScreen!!.setFrameView(root.findViewById(R.id.surface_root))
        endScreen!!.setListener { item -> playbackPresenter.onEndScreenItemClicked(item) }

        infoCard = root.findViewById(R.id.info_card)
        infoCard!!.setFrameView(root.findViewById(R.id.surface_root))
        infoCard!!.setCornerView(root.findViewById(R.id.player_overlay_wrapper))
        infoCard!!.setListener { item -> playbackPresenter.onInfoCardClicked(item) }

        return root
    }

    override fun onSaveInstanceState(@NonNull outState: Bundle) {
        super.onSaveInstanceState(outState)

        // Store position in case activity is crashed
        outState.putString(SELECTED_VIDEO_ID, getVideo()?.videoId)
    }

    /**
     * Update background depending what's shown: controls or suggestions
     */
    private fun updatePlayerBackground() {
        if (isOverlayShown()) {
            setBackgroundResource(if (isSuggestionsShown()) getSuggestionsBackgroundResId() else getControlsBackgroundResId())
        }
    }

    protected open fun getControlsBackgroundResId(): Int {
        return R.drawable.player_background_controls
    }

    protected open fun getSuggestionsBackgroundResId(): Int {
        return R.drawable.player_background_suggestions
    }

    // NOTE: depending of SDK version Start/Stop may be called with delay (SDK_INT > 23) or not called at all (PIP/Dialogs)!

    /**
     * Not called when using PIP or Dialogs on API >= 24
     */
    override fun onStart() {
        super.onStart()

        // Fix controls pop-up on Activity start/resume.
        // Should be called on earlier stage.
        hideControlsOverlay(true)

        if (Util.SDK_INT > 23) {
            initializePlayer()
        }
    }

    /**
     * Not called when using PIP or Dialogs on API >= 24
     */
    override fun onStop() {
        super.onStop()

        if (Util.SDK_INT > 23) {
            maybeReleasePlayer(Plays.REMADE_SCREEN_STOPPED)
        }
    }

    override fun onResume() {
        super.onResume()

        if (Util.SDK_INT <= 23 || player == null) {
            initializePlayer()
        }

        // NOTE: don't move this into another place! Multiple components rely on it.
        playbackPresenter.onViewResumed()

        showHideWidgets(true) // PIP mode fix
        blockEngine(false) // reset bg mode
        //PlayerFactory.enableAudioFocus(mPlayer, true); // Restore focus after PIP
    }

    override fun onPause() {
        super.onPause()

        // NOTE: don't move this into another place! Multiple components rely on it.
        playbackPresenter.onViewPaused()

        if (Util.SDK_INT <= 23) {
            maybeReleasePlayer(Plays.REMADE_SCREEN_PAUSED)
        }

        showHideWidgets(false) // PIP mode fix
        //PlayerFactory.enableAudioFocus(mPlayer, false); // Disable focus in PIP
    }

    fun onDispatchKeyEvent(event: KeyEvent) {
        // NOP
    }

    fun onDispatchTouchEvent(event: MotionEvent) {
        applyTickle(event)
    }

    fun onDispatchGenericMotionEvent(event: MotionEvent) {
        applyTickle(event)
    }

    private fun applyTickle(event: MotionEvent) {
        val view = getView()
        if (view != null && !isOverlayShown()) {
            view.requestFocus() // fix mouse DPAD emulation on API 28+
        }

        if (event.action == MotionEvent.ACTION_DOWN) {
            tickle() // show Player UI
        }

        playbackPresenter.onKeyDown(-1) // reset ui timer
    }

    fun onFinish() {
        if (Util.SDK_INT > 23) {
            maybeReleasePlayer(null)
        }

        playbackPresenter.onFinish()
    }

    /**
     * Keys of the cards over the video, before the player's: up while the end screen's cards or an info card's teaser show and the
     * controls don't moves the focus to them, to the end screen's when both show (unless up is set to change the speed or the volume, or
     * to skip videos). Then they get the arrows, OK and back until they're left (see EndScreenView, InfoCardView); other keys (e.g.
     * play/pause) still go to the player.
     *
     * @return true if consumed
     */
    fun dispatchCardKey(event: KeyEvent): Boolean {
        val keyCode = event.keyCode

        if (event.action == KeyEvent.ACTION_UP) {
            return cardKeys.remove(keyCode)
        }

        if (event.action != KeyEvent.ACTION_DOWN) {
            return false
        }

        // A press whose up went to another screen (e.g. OK opened a channel): this one's up is the player's
        if (event.repeatCount == 0) {
            cardKeys.remove(keyCode)
        }

        val hasEndScreen = endScreen?.hasCards() ?: false
        val hasInfoCard = infoCard?.hasCard() ?: false

        if (!hasEndScreen && !hasInfoCard) {
            return false
        }

        val handled: Boolean

        if (hasEndScreen && endScreen!!.isActive()) {
            handled = endScreen!!.onActiveKeyDown(event)
        } else if (hasInfoCard && infoCard!!.isActive()) {
            handled = infoCard!!.onActiveKeyDown(event)
        } else {
            // The end screen's cards before a teaser: they're what's left of the video
            handled = keyCode == KeyEvent.KEYCODE_DPAD_UP && !isControlsOverlayVisible() && !isDpadUpRemapped() &&
                ((hasEndScreen && endScreen!!.enter()) || (hasInfoCard && infoCard!!.enter()))
        }

        if (handled) {
            cardKeys.add(keyCode)
        }

        return handled
    }

    private fun isDpadUpRemapped(): Boolean {
        val action = GeneralData.instance(context).getDpadUpDownAction()

        return action == GeneralData.ACTION_SPEED_UP_DOWN || action == GeneralData.ACTION_VOLUME_UP_DOWN ||
            getPlayerTweaksData().isQuickSkipVideosAltEnabled() || isDpadUpNextChapter()
    }

    /**
     * Up skips to the next chapter: the player controller has it (see PlayerUIController#handleUpSkip)
     */
    protected open fun isDpadUpNextChapter(): Boolean {
        val video = getVideo()

        return getPlayerTweaksData().isQuickSkipChaptersEnabled() && video != null && !video.belongsToShortsGroup()
    }

    /**
     * The cards show over the video, not over the controls or in PIP
     */
    private fun updateCards(isControlsVisible: Boolean) {
        showCards(!isControlsVisible)
    }

    /**
     * The end screen's cards (when it has some) and an info card's teaser (when there's one: its view is empty otherwise)
     */
    private fun showCards(show: Boolean) {
        val endScreen = endScreen
        if (endScreen != null) {
            val showEndScreen = show && hasEndScreen

            if (!showEndScreen) {
                endScreen.exit()
            }

            endScreen.setVisibility(if (showEndScreen) View.VISIBLE else View.INVISIBLE)
        }

        val infoCard = infoCard
        if (infoCard != null) {
            if (!show) {
                infoCard.exit()
            }

            infoCard.setVisibility(if (show) View.VISIBLE else View.INVISIBLE)
        }
    }

    override fun onSeekPositionChanged(positionMs: Long) {
        playbackPresenter.onSeekPositionChanged(positionMs)
    }

    fun skipToNext() {
        playerGlue?.next()
    }

    fun skipToPrevious() {
        playerGlue?.previous()
    }

    fun rewind() {
        playerGlue?.rewind()
    }

    fun fastForward() {
        playerGlue?.fastForward()
    }

    private fun getPlayerRowIndex(): Int {
        var selectedPosition = 0

        val gridView = rowsSupportFragment?.getVerticalGridView()
        if (gridView != null) {
            selectedPosition = gridView.getSelectedPosition()
        }

        return selectedPosition
    }

    private fun setPlayerRowIndex(index: Int) {
        rowsSupportFragment?.getVerticalGridView()?.setSelectedPosition(index)
    }

    override fun restartEngine() {
        if (isDetached || getContext() == null) {
            Log.e(TAG, "Can't restart engine. Seems that player activity is being destroyed.")
            return
        }

        releasePlayer(Plays.REMADE_ENGINE_RESTART)
        // A start's restart tells its release apart from the player built after it
        VideoStarts.onEngineReleaseEnded()
        // Improve memory usage??? Player may hangs on a second after close
        //Runtime.getRuntime().gc();
        initializePlayer()
    }

    override fun reloadPlayback() {
        if (player != null) {
            playbackPresenter.onEngineReleased()
            playbackPresenter.onEngineInitialized()
        }
    }

    /**
     * Internal method. Intended for enclosed Activity.
     *
     * @param why let go (see Plays#onPlayerRemade), null when the player is closed
     */
    fun maybeReleasePlayer(@Nullable why: String?) {
        if (isEngineBlocked()) {
            Log.d(TAG, "releasePlayer: Playback activity is blocked. Exiting...")
            return
        }

        releasePlayer(why)
    }

    /**
     * @param why let go (see Plays#onPlayerRemade), null when the player is closed
     */
    private fun releasePlayer(@Nullable why: String?) {
        if (player != null) {
            Log.d(TAG, "releasePlayer: Start releasing player engine...")
            releasedWhy = why
            releasedAtMs = SystemClock.elapsedRealtime()
            playbackPresenter.onEngineReleased()
            destroyPlayerObjects()
        }
    }

    private fun initializePlayer() {
        if (player != null) {
            Log.d(TAG, "Skip player initialization.")
            return
        }

        // Made again while its video plays: why it was let go, kept with the play (QNXHB8CA: three in a play, none told why)
        val releasedWhy = releasedWhy
        if (releasedWhy != null) {
            Plays.onPlayerRemade(releasedWhy, SystemClock.elapsedRealtime() - releasedAtMs)
            this.releasedWhy = null
        }

        createPlayerObjects()

        playbackPresenter.setView(this) // replaced by the embed player?
        playbackPresenter.onEngineInitialized()
    }

    private fun destroyPlayerObjects() {
        playerAdapter?.release() // its listener and position ticker
        playerAdapter = null
        setAdapter(null) // PlayerGlue->Media3PlayerAdapter->Context memory leak fix
        rowsAdapter?.clear()
        rowsAdapter = null
        // pollution exo SegmentBase.SegmentTimelineElement 3 million allocation and grown after the player reinstantiation
        setPlaybackRow(null)
        setOnPlaybackItemViewClickedListener(null)
        setHostCallback(null)
        setPlaybackSeekUiClient(null)
        setPlaybackRowPresenter(null)
        setOnKeyInterceptListener(null)
        val rowsSupportFragment = rowsSupportFragment
        val gridView = rowsSupportFragment?.getVerticalGridView()
        if (gridView != null) {
            gridView.setAdapter(null)
            rowsSupportFragment.getBridgeAdapter().clear()
            rowsSupportFragment.getBridgeAdapter().getPresenterMapper().clear()
            this.rowsSupportFragment = null
        }
        val mediaSessionCallback = mediaSessionCallback
        if (mediaSessionCallback != null) {
            // The session itself lives in the service (see PlaybackMediaSessionService): only the callback is this fragment's
            PlaybackMediaSessionService.clearCallback(mediaSessionCallback)
            this.mediaSessionCallback = null
        }
        val playerGlue = playerGlue
        if (playerGlue != null) {
            (playerGlue.getPlaybackRowPresenter() as PlaybackTransportRowPresenter).setOnActionLongClickedListener(null)
            (playerGlue.getPlaybackRowPresenter() as PlaybackTransportRowPresenter).setOnActionClickedListener(null)
            playerGlue.getPlayerAdapter().onDetachedFromHost()
            playerGlue.setHost(null)
            this.playerGlue = null
        }
        val playerDiagnostics = playerDiagnostics
        if (playerDiagnostics != null) {
            playerDiagnostics.show(false)
            this.playerDiagnostics = null
        }
        playerInitializer.release()
        onPlayerReleased()
        // Fix access calls when player isn't initialized
        exoPlayerController.release()
        player = null
        hadSubtitleManager = subtitleManager != null
        subtitleManager = null
    }

    private fun createPlayerObjects() {
        // NOTE: position matters!

        createPlayer()

        createPlayerGlue()

        // Made when subtitles are first shown (see showSubtitles), which a restart of the engine doesn't do: onViewResumed doesn't
        // come, and the subtitles stayed gone until a dialog closed
        if (hadSubtitleManager) {
            createSubtitleManager()
        }

        //createDebugManager();

        createMediaSession()

        initializePlayerRows()

        initializeGlobalClock()

        initializeGlobalEndingTime()

        initializeCornerClocks()

        initializePixelRatio()
    }

    private fun createPlayer() {
        // Use default or pass your bandwidthMeter here: bandwidthMeter = new DefaultBandwidthMeter.Builder(getContext()).build()
        val trackSelector: DefaultTrackSelector = RestoreTrackSelector(context!!)
        exoPlayerController.setTrackSelector(trackSelector)

        val renderersFactory = TvRenderersFactory(context!!)
        player = playerInitializer.createPlayer(context, renderersFactory, trackSelector)
        // The video is decoded onto the SurfaceView (or TextureView) of the playback layout: Media3 follows its
        // holder's lifecycle itself (surface made, changed, destroyed)
        val videoSurface = getSurfaceView()
        if (videoSurface is SurfaceView) {
            player!!.setVideoSurfaceView(videoSurface)
        } else if (videoSurface is TextureView) {
            player!!.setVideoTextureView(videoSurface)
        }
        player!!.addListener(object : Player.Listener {
            override fun onRenderedFirstFrame() {
                this@PlaybackFragment.onRenderedFirstFrame()
            }
        })

        exoPlayerController.setPlayer(player)
        exoPlayerController.setVideoRenderer(renderersFactory.getVideoRenderer())
        renderersFactory.getSentenceSubtitles().setPlayer(player)
        exoPlayerController.setSentenceSubtitles(renderersFactory.getSentenceSubtitles())

        onPlayerCreated(player!!)
    }

    /**
     * The player was made (or remade, see #restartEngine): skins that host their own surface or
     * controls hook here.
     */
    protected open fun onPlayerCreated(player: ExoPlayer) {
    }

    /**
     * The player is about to be let go: the counterpart of [onPlayerCreated].
     */
    protected open fun onPlayerReleased() {
    }

    /**
     * The video surface shows the first frame of the current source: the last frame of the video before is no longer under the cover
     * (see #resetPlayerState)
     */
    protected open fun onRenderedFirstFrame() {
        backgroundManager.uncoverSurface()
    }

    /**
     * The user's seek, by the player's controls, a key of the remote or the media session: back on a live stream that can't be
     * rewound (see ExoPlayerController#isRewindRefused) it isn't made, and the user is told why nothing moved. A rewind of a "Station"
     * held its picture for 3.8 s and played on from the live edge, with nothing said (upstream SmartTube #6597).
     *
     * @return whether it was refused
     */
    private fun refuseRewind(source: String, positionMs: Long): Boolean {
        if (!::exoPlayerController.isInitialized || !exoPlayerController.isRewindRefused(positionMs)) {
            return false
        }

        PlayerCommands.onSeekRefused(source, positionMs)
        MessageHelpers.showMessage(getContext(), com.liskovsoft.smartyoutubetv2.common.R.string.msg_live_no_rewind)

        return true
    }

    private fun createPlayerGlue() {
        // Its callbacks come from the player's events, and only the position is ticked while playing (see Media3PlayerAdapter):
        // Media3's LeanbackPlayerAdapter polls every UPDATE_DELAY_MS for the whole playback.
        val playerAdapter = Media3PlayerAdapter(player!!)
        this.playerAdapter = playerAdapter
        // Its plays, pauses and seeks are told and a rewind past a live stream's start refused by the glue itself (see
        // PlaybackBaseControlGlue): the adapter has no control dispatcher to tell them by.

        val playerActionListener: OnActionClickedListener = PlayerActionListener()
        playerGlue = onCreatePlayerGlue(context!!, playerAdapter, playerActionListener) // NOTE: possible context memory leak
        playerGlue!!.setSeekRefuser { positionMs -> refuseRewind(PlayerCommands.SOURCE_APP, positionMs) }
        playerGlue!!.setHost(SurfacePlaybackFragmentGlueHost(this))
        playerGlue!!.setSeekEnabled(true)
        playerGlue!!.setControlsOverlayAutoHideEnabled(false) // don't show controls on some player events like play/pause/end
        StoryboardSeekDataProvider.setSeekProvider(playerGlue!!)
        hideControlsOverlay(true) // fix player ui not synced correctly

        isUIAnimationsEnabled = getPlayerTweaksData().isUIAnimationsEnabled()

        exoPlayerController.setPlayerView(playerGlue)
    }

    protected open fun onCreatePlayerGlue(context: Context, playerAdapter: PlayerAdapter, actionListener: OnActionClickedListener): VideoPlayerGlue {
        return VideoPlayerGlue(context, playerAdapter, actionListener)
    }

    private fun createSubtitleManager() {
        val view = getView() ?: return
        val player = player ?: return

        if (subtitleManager == null) {
            subtitleManager = SubtitleManager(view.findViewById(R.id.leanback_subtitles))

            // subs renderer: Media3 has no text component to add an output to, the player's cue events are forwarded instead
            player.addListener(object : Player.Listener {
                override fun onCues(cueGroup: CueGroup) {
                    subtitleManager!!.onCues(cueGroup)
                }
            })
        }
    }

    private fun createDebugManager() {
        val view = getView() ?: return

        if (playerDiagnostics == null) {
            playerDiagnostics = PlayerDiagnostics(view.findViewById(R.id.debug_view_group), player, playerInitializer)
            playerDiagnostics!!.setVideoRenderer(exoPlayerController.getVideoRenderer())
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()

        cornerClocksUpdater?.setEnabled(false)
    }

    private fun initializeGlobalClock() {
        val view = getView() ?: return

        val clocks: ComposeView? = view.findViewById(R.id.player_corner_clocks)

        if (clocks == null) {
            return
        }

        if (cornerClocksUpdater == null) {
            cornerClocksUpdater = CornerClocksUpdater(context!!)
            clocks.setCornerClocksContent(cornerClocksUpdater!!)
        }

        cornerClocksUpdater!!.showClock = isCornerClockEnabled()
        updateCornerClocksUpdater()
    }

    /** A skin can keep the corner clock on whatever the setting says (see ModernPlaybackFragment). */
    protected open fun isCornerClockEnabled(): Boolean {
        return getPlayerData().isGlobalClockEnabled()
    }

    /** A skin can keep the ending time on whatever the setting says (see ModernPlaybackFragment). */
    protected open fun isCornerEndingTimeEnabled(): Boolean {
        return getPlayerData().isGlobalEndingTimeEnabled()
    }

    private fun initializeGlobalEndingTime() {
        val cornerClocksUpdater = cornerClocksUpdater ?: return

        cornerClocksUpdater.showEnding = isCornerEndingTimeEnabled()
        updateCornerClocksUpdater()
    }

    private fun updateCornerClocksUpdater() {
        val cornerClocksUpdater = cornerClocksUpdater
        if (cornerClocksUpdater != null) {
            cornerClocksUpdater.setEnabled(cornerClocksUpdater.showClock || cornerClocksUpdater.showEnding)
        }
    }

    private fun initializeCornerClocks() {
        cornerClocksAlpha = -1f
        updateCornerClocks()
        // A new glue (e.g. an engine restart) starts with its button off: the video's state goes on
        setButtonState(com.liskovsoft.smartyoutubetv2.common.R.id.action_clocks, if (isCornerClocksAutoHide()) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
    }

    private fun isCornerClocksAutoHide(): Boolean {
        val autoHide = isCornerClocksAutoHide
        if (autoHide != null) {
            return autoHide
        }

        val context = getContext() ?: return false
        return PlayerClockData.instance(context).isAutoHideEnabled()
    }

    /**
     * The top right corner clocks (see initializeGlobalClock) show and hide with the controls when they auto-hide (see
     * PlayerClockData, and the clocks button for the video playing). By the alpha of the corner, not its visibility: what goes
     * below them, the quality info of the modern controls (see ModernPlaybackFragment.placeAdditionalInfo) and the info card (see
     * InfoCardView), stays where it is.
     */
    private fun updateCornerClocks() {
        val root = getView()
        val corner: View? = root?.findViewById(R.id.player_overlay_wrapper)

        val context = getContext()
        if (corner == null || context == null) {
            return
        }

        val shown = isControlsOverlayVisible() || !isCornerClocksAutoHide()
        val alpha = if (shown) 1f else 0f

        // Called many times with the controls (see showControlsOverlay)
        if (alpha == cornerClocksAlpha) {
            return
        }

        // As the controls: no fade when the fragment isn't resumed (see PlaybackSupportFragment.showControlsOverlay)
        val fade = cornerClocksAlpha != -1f && isUIAnimationsEnabled && isResumed
        cornerClocksAlpha = alpha
        corner.animate().cancel()

        if (fade) {
            val durationMs = resources.getInteger(
                if (shown) androidx.leanback.R.integer.lb_playback_controls_fade_in_ms
                else androidx.leanback.R.integer.lb_playback_controls_fade_out_ms
            )
            corner.animate().alpha(alpha).setDuration(durationMs.toLong())
                .setInterpolator(
                    AnimationUtils.loadInterpolator(
                        context,
                        if (shown) com.google.android.material.R.interpolator.m3_sys_motion_easing_emphasized_decelerate
                        else com.google.android.material.R.interpolator.m3_sys_motion_easing_emphasized_accelerate
                    )
                )
                .start()
        } else {
            corner.setAlpha(alpha)
        }
    }

    override fun setCornerClocksAutoHide(autoHide: Boolean) {
        isCornerClocksAutoHide = autoHide
        updateCornerClocks()
    }

    private fun initializePixelRatio() {
        setPixelRatio(getPlayerTweaksData().getPixelRatio())
    }

    private fun createMediaSession() {
        if (VERSION.SDK_INT <= 19 || getContext() == null) {
            // Fix Android 4.4 bug: java.lang.IllegalArgumentException: MediaButtonReceiver component may not be null
            return
        }

        // NOTE: No way to disable only a notifications. We need to disable the media session instead: with no session, the
        // system shows none and routes no media keys to this player. Media3's session has no setActive to merely deactivate it.
        if (getPlayerTweaksData().isPlaybackNotificationsDisabled()) {
            return
        }

        // The session lives in the service (see PlaybackMediaSessionService): system controls connect there even while
        // this fragment is stopped. Started here, while in the foreground.
        val appContext = context!!.applicationContext
        appContext.startService(Intent(appContext, PlaybackMediaSessionService::class.java))

        val callback = object : MediaSession.Callback {
            // Next and previous are the app's queue, not the player's timeline's (a single item): taken here.
            // A play or pause in the AFR window is refused (see below), the rest told for a failure (see PlayerCommands).
            override fun onPlayerCommandRequest(session: MediaSession, controller: MediaSession.ControllerInfo, command: Int): Int {
                if (command == Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM) {
                    playbackPresenter.onNextClicked()
                    return 0
                } else if (command == Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM) {
                    playbackPresenter.onPreviousClicked()
                    return 0
                }

                val player = session.player

                if (command == Player.COMMAND_PLAY_PAUSE) {
                    // Fix exoplayer pause when switching AFR. The code seems buggy.
                    // It's tied to activity state transitioning because window has different mode.
                    // NOTE: may be a problems with background playback or bluetooth button events
                    if (System.currentTimeMillis() - getPlayerData().getAfrSwitchTimeMs() < 5_000) {
                        return 0
                    }

                    // E.g. a Bluetooth speaker's play (AVRCP), for a failure and for the video's play (see PlayerCommands), with what
                    // told the session
                    val targetPlayWhenReady = !player.playWhenReady

                    if (player.playWhenReady != targetPlayWhenReady) {
                        PlayerCommands.onPlayWhenReady(
                            targetPlayWhenReady, PlayerCommands.SOURCE_MEDIA_SESSION, getMediaSessionSender(),
                            player.currentPosition
                        )
                    }
                }

                // A seek's target isn't told to this callback, so neither its refusal nor its telling can be by position.
                return command
            }

            // A media key given to the session: the command it makes of it comes right after (see getMediaSessionSender). Handled as
            // before, but Play/Pause in a dialog (see togglePlayInDialog).
            override fun onMediaButtonEvent(session: MediaSession, controller: MediaSession.ControllerInfo, mediaButtonIntent: Intent): Boolean {
                var event: KeyEvent? = null

                event = mediaButtonIntent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)

                // Its press is what the session makes a command of: its release, told here too, would name the next command after it
                if (event != null && event.action == KeyEvent.ACTION_DOWN) {
                    mediaKeyCode = event.keyCode
                    mediaKeyTimeMs = SystemClock.elapsedRealtime()
                }

                return event != null && togglePlayInDialog(session.player, event)
            }

            // The custom layout's Next/Previous buttons (see PlaybackMediaSessionService): the app's queue, as the
            // seek-to-next/previous commands above are taken.
            override fun onCustomCommand(
                session: MediaSession, controller: MediaSession.ControllerInfo,
                command: SessionCommand, args: Bundle
            ): ListenableFuture<SessionResult> {
                if (PlaybackMediaSessionService.COMMAND_NEXT == command) {
                    playbackPresenter.onNextClicked()
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                } else if (PlaybackMediaSessionService.COMMAND_PREVIOUS == command) {
                    playbackPresenter.onPreviousClicked()
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }

                return super.onCustomCommand(session, controller, command, args)
            }
        }

        mediaSessionCallback = callback
        PlaybackMediaSessionService.setCallback(callback)
        PlaybackMediaSessionService.setPlayer(player!!)

        updateMediaSessionMetadata()
    }

    /**
     * The video's title and artwork for the media session's notifications and media controls: on the MediaItem of the source (see
     * PlayerMediaSourceFactory), which the session reads.
     */
    private fun updateMediaSessionMetadata() {
        val video = getVideo()

        if (!::exoPlayerController.isInitialized || player == null || video == null) {
            return
        }

        val builder = MediaMetadata.Builder()
            .setTitle(video.getTitleFull())
            .setDisplayTitle(video.getTitleFull())
            .setArtist(video.getAuthor())
            .setAlbumTitle(video.getSecondTitleFull())

        if (video.getCardImageUrl() != null) {
            builder.setArtworkUri(android.net.Uri.parse(video.getCardImageUrl()))
        }

        player!!.setPlaylistMetadata(builder.build())
    }

    /**
     * The Play/Pause key while a dialog is in front of the player (comments, the quality settings, add to playlist…): it reaches the
     * media session, which takes two quick presses as "next" (the framework does from Android 8.1, MediaSessionCompat before), so the
     * video was skipped. There each press plays or pauses. Elsewhere (in the background, picture-in-picture, a headset) two presses
     * still skip, and an ended video is left to the session's play, which starts it again from its start.
     *
     * @return the key is taken
     */
    private fun togglePlayInDialog(player: Player, event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE && event.keyCode != KeyEvent.KEYCODE_HEADSETHOOK) {
            return false
        }

        val context = getContext()

        if (context == null || player.playbackState == Player.STATE_ENDED || !AppDialogPresenter.instance(context).isDialogShown()) {
            return false
        }

        // Its release is taken too, as the press was
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            val targetPlayWhenReady = !player.playWhenReady
            PlayerCommands.onPlayWhenReady(
                targetPlayWhenReady, PlayerCommands.SOURCE_MEDIA_SESSION, getMediaSessionSender(),
                player.currentPosition
            )
            player.playWhenReady = targetPlayWhenReady
        }

        return true
    }

    /**
     * What told the media session the command it's giving now, in one of its callbacks: the package of the app that did ("android"
     * for the system, e.g. HDMI-CEC pausing the sessions when the device stops being the active source), then the media key when it
     * came as one, e.g. "android KEYCODE_MEDIA_PAUSE". Null when not known. Six pauses came from the media session about every 64.5 s
     * with nothing to say from what (QYZPW0FN).
     */
    @Nullable
    private fun getMediaSessionSender(): String? {
        var sender: String? = null

        try {
            val session = PlaybackMediaSessionService.getSessionInstance()
            val info = session?.getControllerForCurrentRequest()
            sender = info?.getPackageName()
        } catch (e: RuntimeException) {
            // Not in a callback of the session: nobody to name
        }

        if (mediaKeyCode != -1 && SystemClock.elapsedRealtime() - mediaKeyTimeMs <= MEDIA_KEY_COMMAND_MS) {
            val key = KeyEvent.keyCodeToString(mediaKeyCode)
            sender = if (sender != null) "$sender $key" else key
        }

        // Its command is this one: the next isn't the key's
        mediaKeyCode = -1

        return sender
    }

    private fun initializePlayerRows() {
        rowsSupportFragment = childFragmentManager.findFragmentById(
            R.id.playback_controls_dock
        ) as RowsSupportFragment?

        /*
         * To add a new row to the mPlayerAdapter and not lose the controls row that is provided by the
         * glue, we need to compose a new row with the controls row and our related videos row.
         *
         * We start by creating a new {@link ClassPresenterSelector}. Then add the controls row from
         * the media player glue, then add the related videos row.
         */
        val presenterSelector = ClassPresenterSelector()
        presenterSelector.addClassPresenter(
            playerGlue!!.getControlsRow().javaClass, playerGlue!!.getPlaybackRowPresenter()
        )
        presenterSelector.addClassPresenter(ListRow::class.java, rowPresenter)

        rowsAdapter = ArrayObjectAdapter(presenterSelector)

        // player controls row
        rowsAdapter!!.add(playerGlue!!.getControlsRow())

        setAdapter(rowsAdapter)
    }

    private fun initPresenters() {
        // Shared by the rows and their cards, so all bound together shows together
        val imageHold = CardHold()
        rowPresenter = object : CustomListRowPresenter(getRowFocusZoomFactor(), isRowFocusDimmerEnabled()) {
            override fun createRowViewHolder(parent: ViewGroup): RowPresenter.ViewHolder {
                val holder = super.createRowViewHolder(parent)
                onRowViewHolderCreated(holder)
                return holder
            }

            override fun onBindRowViewHolder(holder: RowPresenter.ViewHolder, item: Any?) {
                super.onBindRowViewHolder(holder, item)

                focusPendingSuggestedItem(holder)
            }

            override fun onRowViewSelected(holder: RowPresenter.ViewHolder, selected: Boolean) {
                super.onRowViewSelected(holder, selected)

                updatePlayerBackground()

                // Don't select the pending item here because multiple items will be focused.
                //if (selected) {
                //    focusPendingSuggestedItem();
                //}
            }
        }
        rowPresenter.enableImageHold(imageHold)
        rowPresenter.enableChildRoundedCorners(getMainUIData().isUiTweakEnabled(MainUIData.UI_TWEAK_ROUNDED_CORNERS))
        onRowPresenterCreated(rowPresenter)

        cardPresenter = onCreateCardPresenter(imageHold)
        shortsPresenter = onCreateShortsPresenter(imageHold)
        chaptersPresenter = onCreateChaptersPresenter(imageHold)
    }

    protected open fun getRowFocusZoomFactor(): Int {
        return ViewUtil.FOCUS_ZOOM_FACTOR
    }

    protected open fun isRowFocusDimmerEnabled(): Boolean {
        return ViewUtil.FOCUS_DIMMER_ENABLED
    }

    /**
     * Called once the suggestions row presenter is created, before any row is bound.
     */
    protected open fun onRowPresenterCreated(presenter: ListRowPresenter) {
        // NOP
    }

    /**
     * Called for every suggestions row view holder.
     */
    protected open fun onRowViewHolderCreated(holder: RowPresenter.ViewHolder) {
        // NOP
    }

    /**
     * @param imageHold shared by the rows and their cards, so all bound together shows together (see CardHold)
     */
    protected open fun onCreateCardPresenter(imageHold: CardHold): LongClickPresenter {
        val presenter = VideoCardPresenter()
        presenter.enableImageHold(imageHold)
        return presenter
    }

    protected open fun onCreateShortsPresenter(imageHold: CardHold): LongClickPresenter {
        val presenter = ShortsCardPresenter()
        presenter.enableImageHold(imageHold)
        return presenter
    }

    /**
     * Presenter of the chapters row. Null to use the card presenter.
     */
    protected open fun onCreateChaptersPresenter(imageHold: CardHold): LongClickPresenter? {
        return null
    }

    private fun setupEventListeners() {
        setOnItemViewClickedListener(ItemViewClickedListener())
        setOnItemViewSelectedListener(ItemViewSelectedListener())
        cardPresenter.setOnItemViewLongPressedListener(ItemViewLongPressedListener())
        shortsPresenter.setOnItemViewLongPressedListener(ItemViewLongPressedListener())
        chaptersPresenter?.setOnItemViewLongPressedListener(ItemViewLongPressedListener())
    }

    private inner class ItemViewLongPressedListener : OnItemLongPressedListener {
        override fun onItemLongPressed(itemViewHolder: Presenter.ViewHolder?, item: Any?) {
            if (item is Video) {
                playbackPresenter.onSuggestionItemLongClicked(item)
            }
        }
    }

    private inner class ItemViewClickedListener : androidx.leanback.widget.OnItemViewClickedListener {
        override fun onItemClicked(
            itemViewHolder: Presenter.ViewHolder?,
            item: Any?,
            rowViewHolder: RowPresenter.ViewHolder?,
            row: Row?
        ) {
            if (item is Video) {
                playbackPresenter.onSuggestionItemClicked(item)
            }
        }
    }

    private inner class ItemViewSelectedListener : OnItemViewSelectedListener {
        override fun onItemSelected(
            itemViewHolder: Presenter.ViewHolder?,
            item: Any?,
            rowViewHolder: RowPresenter.ViewHolder?,
            row: Row?
        ) {
            if (item is Video) {
                backgroundManager.setBackgroundFrom(item)

                checkScrollEnd(item)
            }
        }

        private fun checkScrollEnd(item: Video) {
            for (adapter in videoGroupAdapters.values) {
                val index = adapter.indexOf(item)

                if (index != -1) {
                    val continuation = rowContinuation.onItemSelected(adapter, index)
                    if (continuation == RowContinuation.END) {
                        playbackPresenter.onScrollEnd(item)
                    } else if (continuation == RowContinuation.NEAR_END) {
                        playbackPresenter.onScrollNearEnd(item)
                    }
                    break
                }
            }
        }
    }

    private inner class PlayerActionListener : OnActionClickedListener {
        override fun onPrevious() {
            playbackPresenter.onPreviousClicked()
        }

        override fun onNext() {
            playbackPresenter.onNextClicked()
        }

        override fun onLive() {
            playbackPresenter.onLiveClicked()
        }

        override fun onPlay() {
            playbackPresenter.onPlayClicked()
        }

        override fun onPause() {
            playbackPresenter.onPauseClicked()
        }

        override fun onAction(actionId: Int, actionIndex: Int) {
            playbackPresenter.onButtonClicked(actionId, actionIndex)
        }

        override fun onLongAction(actionId: Int, actionIndex: Int) {
            playbackPresenter.onButtonLongClicked(actionId, actionIndex)
        }

        override fun onTopEdgeFocused() {
            showOverlay(false)
        }

        override fun onKeyDown(keyCode: Int): Boolean {
            return playbackPresenter.onKeyDown(keyCode)
        }

        override fun onSeekUiChanged() {
            playbackPresenter.onSeekUiChanged()
        }
    }

    // Begin Ui events

    override fun setVideo(video: Video?) {
        exoPlayerController.setVideo(video)

        val playerGlue = playerGlue
        if (playerGlue != null && video != null) {
            // Preserve player formatting. A title held (see #holdTitle) stays.
            playerGlue.setTitle(heldTitle ?: getVideoTitle(video))
            playerGlue.setSubtitle(if (video.getSecondTitleFull() != null) createSubtitle(video) else "...")
            playerGlue.setVideo(video)
        }

        updateMediaSessionMetadata()
    }

    override fun showBackground(url: String?) {
        backgroundManager.showBackground(url)
    }

    override fun showBackgroundColor(colorResId: Int) {
        backgroundManager.showBackgroundColor(colorResId)
    }

    private fun createSubtitle(video: Video): CharSequence? {
        var result: CharSequence? =
            if (video.isShorts) CompactInfo.compact(getShortInfo(video)) else withViewsIcon(video, video.getSecondTitleFull())

        val context = getContext()
        if (context != null && video.isLive) {
            result = TextUtils.concat(
                result, " ", Video.TERTIARY_TEXT_DELIM, " ",
                Utils.color(
                    context.getString(com.liskovsoft.smartyoutubetv2.common.R.string.badge_live),
                    ContextCompat.getColor(context, com.liskovsoft.smartyoutubetv2.common.R.color.red)
                )
            )
        }

        if (context != null && video.likeCount != null) {
            result = TextUtils.concat(result, " ", Video.TERTIARY_TEXT_DELIM, " ", metaIcon(R.drawable.modern_ic_thumb_up), " ", video.likeCount)
        }

        if (context != null && video.dislikeCount != null) {
            result = TextUtils.concat(result, " ", Video.TERTIARY_TEXT_DELIM, " ", metaIcon(R.drawable.modern_ic_thumb_down), " ", video.dislikeCount)
        }

        // Always, unlike the likes and dislikes (Show likes/dislikes count). Before the subscribers: the modern player cuts
        // the end of a line too long to fit. Kept in one piece where the count has a space (e.g. "1,1 тыс.").
        if (context != null && video.commentCount != null) {
            result = TextUtils.concat(
                result, " ", Video.TERTIARY_TEXT_DELIM, " ", metaIcon(R.drawable.modern_ic_chat), " ",
                video.commentCount.replace(" ", Helpers.NON_BREAKING_SPACE)
            )
        }

        // A collaboration's would be the uploader's alone: each channel's is in the Collaborators panel (see CollaboratorsPresenter)
        if (context != null && video.subscriberCount != null && !video.hasCollaborators()) {
            result = TextUtils.concat(
                result, " ", Video.TERTIARY_TEXT_DELIM, " ", metaIcon(R.drawable.modern_ic_group), " ",
                video.subscriberCount.replace(Regex("(?i)[\\s\\u00A0]+subscribers?$"), "").replace(" ", Helpers.NON_BREAKING_SPACE)
            )
        }

        return result
    }

    /**
     * The full metadata line (not a short's, whose segments are compacted differently): the date as
     * the age YouTube shows ("Nov 10, 2014" becomes "1y"), the views behind their play icon and the
     * verified check after the channel's name.
     */
    private fun withViewsIcon(video: Video, full: CharSequence?): CharSequence? {
        if (full == null || getContext() == null) {
            return full
        }

        val parts = full.toString().split(" " + Video.TERTIARY_TEXT_DELIM + " ")
        val segments = ArrayList<CharSequence>()

        for (part in parts) {
            val bare = CompactInfo.withoutDatePrefix(part)
            if (VIEWS_PART.matcher(bare).matches()) {
                segments.add(TextUtils.concat(metaIcon(R.drawable.modern_ic_play_arrow), " ", bare.replace(Regex("(?i)[\\s\\u00A0]+views?$"), "")))
            } else if (CompactInfo.hasAge(bare)) {
                // The date alone, as the full age: the channel and the other segments are left as they are
                segments.add(CompactInfo.fullAge(bare))
            } else if (video.isVerified && isChannelSegment(bare, video)) {
                segments.add(TextUtils.concat(bare, " ", metaIcon(R.drawable.modern_ic_check_circle_filled)))
            } else {
                segments.add(bare)
            }
        }

        val joined = ArrayList<CharSequence>(Math.max(segments.size * 2 - 1, 0))

        for (i in segments.indices) {
            joined.add(segments[i])

            if (i + 1 < segments.size) {
                joined.add(" " + Video.TERTIARY_TEXT_DELIM + " ")
            }
        }

        return TextUtils.concat(*joined.toTypedArray())
    }

    /**
     * The channel of the line: its author as the line shows it (the channel comes first, see YouTubeHelper.createInfo).
     */
    private fun isChannelSegment(part: String, video: Video): Boolean {
        val author = video.getAuthor()

        return author != null && Helpers.equals(part, author)
    }

    /**
     * The ink of a glyph in its box: left, top, right and bottom as shares of it. The drawable's own
     * viewport isn't readable from it, and the bounds of its path data include the control points of
     * curves the ink doesn't reach, so it is drawn once into a small alpha bitmap and scanned. Material
     * symbols fill 62-93% of their grid, each differently, so one box size made thumbs and chat a third
     * taller than the digits.
     */
    private fun measureMetaIconInk(resId: Int, drawable: Drawable): FloatArray {
        var ink = META_ICON_INK[resId]

        if (ink != null) {
            return ink
        }

        val bitmap = Bitmap.createBitmap(META_ICON_MEASURE_SIZE, META_ICON_MEASURE_SIZE, Bitmap.Config.ALPHA_8)
        val canvas = Canvas(bitmap)
        val oldBounds = Rect(drawable.bounds)

        drawable.setBounds(0, 0, META_ICON_MEASURE_SIZE, META_ICON_MEASURE_SIZE)
        drawable.draw(canvas)
        drawable.setBounds(oldBounds)

        val pixels = IntArray(META_ICON_MEASURE_SIZE * META_ICON_MEASURE_SIZE)
        bitmap.getPixels(pixels, 0, META_ICON_MEASURE_SIZE, 0, 0, META_ICON_MEASURE_SIZE, META_ICON_MEASURE_SIZE)

        var left = META_ICON_MEASURE_SIZE
        var top = META_ICON_MEASURE_SIZE
        var right = 0
        var bottom = 0

        for (y in 0 until META_ICON_MEASURE_SIZE) {
            for (x in 0 until META_ICON_MEASURE_SIZE) {
                // Half-covered pixels on: the edge is the middle of the last one, within half a step
                if ((pixels[y * META_ICON_MEASURE_SIZE + x] ushr 24) >= 128) {
                    left = Math.min(left, x)
                    top = Math.min(top, y)
                    right = Math.max(right, x + 1)
                    bottom = Math.max(bottom, y + 1)
                }
            }
        }

        ink = floatArrayOf(
            left / META_ICON_MEASURE_SIZE.toFloat(),
            top / META_ICON_MEASURE_SIZE.toFloat(),
            right / META_ICON_MEASURE_SIZE.toFloat(),
            bottom / META_ICON_MEASURE_SIZE.toFloat(),
        )
        META_ICON_INK.put(resId, ink)

        return ink
    }

    /**
     * The icons of the metadata line (views, subscribers, like, dislike, comments): the same vectors as the
     * action buttons, tinted as its text. Sized so the glyph's ink is as tall as the digits and placed with
     * its ink on the cap-height band above the baseline, so it sits next to the text like a character.
     */
    private fun metaIcon(resId: Int): CharSequence {
        var drawable = ContextCompat.getDrawable(context!!, resId) ?: return ""

        drawable = drawable.mutate()
        DrawableCompat.setTint(drawable, ContextCompat.getColor(context!!, R.color.modern_player_meta_text))

        val result = SpannableString(" ")
        result.setSpan(
            MetaIconSpan(resId, drawable, measureMetaIconInk(resId, drawable)), 0, result.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )

        return result
    }

    /**
     * A metadata glyph of the line (see metaIcon): the icon resource and the ink of its glyph in the
     * box. A Compose renderer of the same line (see ModernPlayerTopBar) draws it as the span does.
     */
    interface MetaIcon {
        val iconResId: Int
        val inkLeft: Float
        val inkTop: Float
        val inkRight: Float
        val inkBottom: Float
    }

    /**
     * A metadata glyph drawn beside the text: the ink of the glyph takes the cap height of the
     * surrounding text and sits on the baseline, in a placeholder as wide as the ink plus one
     * optical padding each side.
     */
    private class MetaIconSpan(
        iconResId: Int,
        private val drawable: Drawable,
        inkBounds: FloatArray
    ) : ReplacementSpan(), MetaIcon {
        override val iconResId: Int = iconResId
        override val inkLeft: Float = inkBounds[0]
        override val inkTop: Float = inkBounds[1]
        override val inkRight: Float = inkBounds[2]
        override val inkBottom: Float = inkBounds[3]
        private var size = 0
        private var width = 0
        private var padding = 0

        override fun getSize(paint: Paint, text: CharSequence?, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int {
            val inkHeight = paint.textSize * META_CAP_HEIGHT_RATIO
            size = Math.round(inkHeight / (inkBottom - inkTop))
            padding = Math.round(size * META_ICON_PADDING_RATIO)
            width = Math.round(size * (inkRight - inkLeft)) + 2 * padding
            drawable.setBounds(0, 0, size, size)
            return width
        }

        override fun draw(
            canvas: Canvas, text: CharSequence?, start: Int, end: Int, x: Float,
            top: Int, y: Int, bottom: Int, paint: Paint
        ) {
            canvas.save()
            canvas.translate(x + padding - inkLeft * size, y - inkBottom * size)
            drawable.draw(canvas)
            canvas.restore()
        }
    }

    /**
     * The card's line when it tells the age: the player's has the day alone (e.g. "Published on Oct 7, 2026")
     */
    private fun getShortInfo(video: Video): CharSequence {
        return if (CompactInfo.hasAge(video.getSecondTitle())) video.getSecondTitle() else video.getSecondTitleFull()
    }

    private fun createNextTitle(video: Video?): CharSequence? {
        var result: CharSequence? = null

        if (video != null) {
            result = YouTubeHelper.createInfo(video.getTitle(), video.getAuthor())
        }

        return result
    }

    override fun loadStoryboard() {
        val seekProvider = playerGlue?.getSeekProvider()
        if (seekProvider is StoryboardSeekDataProvider) {
            (seekProvider as StoryboardSeekDataProvider).init(getVideo(), exoPlayerController.getDurationMs())
        }
    }

    override fun setTitle(title: String?) {
        playerGlue?.setTitle(title)
        updateMediaSessionMetadata()
    }

    override fun holdTitle(@Nullable title: String?) {
        heldTitle = title
        val video = getVideo()

        if (playerGlue == null) {
            return
        }

        if (title != null) {
            playerGlue!!.setTitle(title)
        } else if (video != null) {
            playerGlue!!.setTitle(getVideoTitle(video))
        }
    }

    private fun getVideoTitle(video: Video): String {
        return video.getTitleFull() ?: "..."
    }

    override fun showProgressBar(show: Boolean) {
        if (getProgressBarManager() == null) {
            return
        }

        // Fix interrupted progress (by suggestions, etc). The video player can handle these states correctly.
        if (exoPlayerController.isLoading() || exoPlayerController.isBuffering()) {
            return
        }

        if (show) {
            getProgressBarManager().show()
        } else {
            getProgressBarManager().hide()
        }
    }

    override fun setSeekBarSegments(segments: List<SeekBarSegment>?) {
        playerGlue?.setSeekBarSegments(segments)
    }

    override fun setEndScreen(@Nullable items: List<EndScreenItem>?) {
        val endScreen = endScreen ?: return

        hasEndScreen = !items.isNullOrEmpty()
        endScreen.setItems(items)
        updateCards(isControlsOverlayVisible())
    }

    override fun setInfoCard(@Nullable item: InfoCardItem?) {
        val infoCard = infoCard ?: return

        infoCard.setItem(item)
        updateCards(isControlsOverlayVisible())
    }

    override fun isInfoCardShown(): Boolean {
        val infoCard = infoCard
        return infoCard != null && infoCard.hasCard() && infoCard.isShown
    }

    override fun updateEndingTime() {
        cornerClocksUpdater?.update()
    }

    override fun setChatReceiver(chatReceiver: ChatReceiver?) {
        val view = getView()
        if (view != null) {
            val liveChat: LiveChatView = view.findViewById(R.id.live_chat)
            liveChat.setChatReceiver(chatReceiver)
        }
    }

    // End Ui events

    // Begin Engine Events

    override fun openSabr(formatInfo: MediaItemFormatInfo?) {
        exoPlayerController.openSabr(formatInfo)
    }

    override fun refreshSabr(formatInfo: MediaItemFormatInfo?): Boolean {
        return ::exoPlayerController.isInitialized && exoPlayerController.refreshSabr(formatInfo)
    }

    override fun openDash(formatInfo: MediaItemFormatInfo?) {
        exoPlayerController.openDash(formatInfo)
    }

    override fun setVideoFrameRateHint(@Nullable hint: VideoFrameRateHint?) {
        if (::exoPlayerController.isInitialized) {
            exoPlayerController.setVideoFrameRateHint(hint)
        }
    }

    override fun openDash(dashManifest: InputStream?) {
        exoPlayerController.openDash(dashManifest)
    }

    override fun openDashUrl(dashManifestUrl: String?) {
        exoPlayerController.openDashUrl(dashManifestUrl)
    }

    override fun openHlsUrl(hlsPlaylistUrl: String?) {
        exoPlayerController.openHlsUrl(hlsPlaylistUrl)
    }

    override fun openUrlList(urlList: List<String>?) {
        exoPlayerController.openUrlList(urlList)
    }

    override fun openMerged(formatInfo: MediaItemFormatInfo?, hlsPlaylistUrl: String?) {
        exoPlayerController.openMerged(formatInfo, hlsPlaylistUrl)
    }

    override fun openMerged(dashManifest: InputStream?, hlsPlaylistUrl: String?) {
        exoPlayerController.openMerged(dashManifest, hlsPlaylistUrl)
    }

    override fun getPositionMs(): Long {
        return exoPlayerController.getPositionMs()
    }

    override fun setPositionMs(positionMs: Long) {
        exoPlayerController.setPositionMs(positionMs)
    }

    override fun setResumePositionMs(positionMs: Long) {
        exoPlayerController.setResumePositionMs(positionMs)
    }

    override fun isRewindRefused(positionMs: Long): Boolean {
        return ::exoPlayerController.isInitialized && exoPlayerController.isRewindRefused(positionMs)
    }

    override fun getBufferedPositionMs(): Long {
        return exoPlayerController.getBufferedPositionMs()
    }

    override fun getDurationMs(): Long {
        var durationMs = exoPlayerController.getDurationMs()

        val liveDurationMs: Long = if (getVideo() != null) getVideo()!!.getLiveDurationMs() else 0L

        if (durationMs > Video.MAX_LIVE_DURATION_MS && liveDurationMs != 0L) {
            durationMs = liveDurationMs
        }

        return durationMs
    }

    override fun setPlayWhenReady(play: Boolean) {
        exoPlayerController.setPlayWhenReady(play)
    }

    override fun getPlayWhenReady(): Boolean {
        return exoPlayerController.getPlayWhenReady()
    }

    override fun nextFrame() {
        exoPlayerController.nextFrame()
    }

    override fun isPlaying(): Boolean {
        return exoPlayerController.isPlaying()
    }

    override fun isLoading(): Boolean {
        return exoPlayerController.isLoading()
    }

    override fun getVideoFormats(): List<FormatItem>? {
        return exoPlayerController.getVideoFormats()
    }

    override fun hasHiddenHdrFormats(): Boolean {
        return exoPlayerController.hasHiddenHdrFormats()
    }

    override fun getAudioFormats(): List<FormatItem>? {
        return exoPlayerController.getAudioFormats()
    }

    override fun getSubtitleFormats(): List<FormatItem>? {
        return exoPlayerController.getSubtitleFormats()
    }

    override fun setFormat(formatItem: FormatItem?) {
        // No video track (audio only): its last frame doesn't stay on the screen
        if (formatItem != null && formatItem.getType() == FormatItem.TYPE_VIDEO) {
            setSurfaceVisible(!formatItem.isDefault())
        }

        // Android 4.4 fix for format selection dialog (player destroyed when dialog is focused)
        exoPlayerController.selectFormat(formatItem)
    }

    override fun selectVideoByPolicy() {
        setSurfaceVisible(true)
        exoPlayerController.selectVideoByPolicy()
    }

    override fun selectAudioByPolicy() {
        exoPlayerController.selectAudioByPolicy()
    }

    override fun getVideoFormat(): FormatItem? {
        return exoPlayerController.getVideoFormat()
    }

    override fun getAudioFormat(): FormatItem? {
        return exoPlayerController.getAudioFormat()
    }

    override fun getSubtitleFormat(): FormatItem? {
        return exoPlayerController.getSubtitleFormat()
    }

    override fun isEngineInitialized(): Boolean {
        return player != null
    }

    override fun blockEngine(block: Boolean) {
        isEngineBlocked = block
    }

    override fun isEngineBlocked(): Boolean {
        return isEngineBlocked
    }

    override fun containsMedia(): Boolean {
        return exoPlayerController.containsMedia()
    }

    override fun getSpeed(): Float {
        return exoPlayerController.getSpeed()
    }

    override fun setSpeed(speed: Float) {
        exoPlayerController.setSpeed(speed)
        // NOTE: Real speed isn't changed immediately, so use supplied speed data
        setButtonState(com.liskovsoft.smartyoutubetv2.common.R.id.action_video_speed, if (speed != 1.0f) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
    }

    override fun getPitch(): Float {
        return exoPlayerController.getPitch()
    }

    override fun setPitch(pitch: Float) {
        exoPlayerController.setPitch(pitch)
    }

    override fun getVolume(): Float {
        return exoPlayerController.getVolume()
    }

    override fun setVolume(volume: Float) {
        exoPlayerController.setVolume(volume)
    }

    override fun setMuteRanges(ranges: List<Range>?) {
        exoPlayerController.setMuteRanges(ranges)
    }

    override fun setSecondSubtitles(@Nullable subtitle: Subtitle?) {
        exoPlayerController.setSecondSubtitles(subtitle)
    }

    override fun getResizeMode(): Int {
        return getResize()
    }

    override fun setResizeMode(mode: Int) {
        setResize(mode)
    }

    override fun setZoomPercents(percents: Int) {
        setZoom(percents)
    }

    override fun setAspectRatio(ratio: Float) {
        setAspect(ratio)
    }

    override fun setRotationAngle(angle: Int) {
        setRotation(angle)
    }

    override fun setVideoFlipEnabled(enabled: Boolean) {
        setFlipEnabled(enabled)
    }

    override fun setVideoGravity(gravity: Int) {
        setGravity(gravity)
    }

    // End Engine Events

    override fun onDestroy() {
        super.onDestroy()

        Log.d(TAG, "Destroying PlaybackFragment...")

        // Fix situations when engine didn't properly destroyed.
        // E.g. after closing dialogs.
        releasePlayer(null)

        if (playbackPresenter.getView() === this) {
            playbackPresenter.onViewDestroyed()
        }
    }

    override fun getVideo(): Video? {
        if (!::exoPlayerController.isInitialized) {
            return null
        }

        return exoPlayerController.getVideo()
    }

    override fun finish() {
        val activity = getLeanbackActivity()

        if (activity != null) {
            activity.finish()
        }
    }

    /**
     * Force finish (PIP etc)
     */
    override fun finishReally() {
        val activity = getLeanbackActivity()

        if (activity != null) {
            activity.finishReally()
        }
    }

    override fun isOverlayShown(): Boolean {
        return isControlsOverlayVisible()
    }

    override fun isSuggestionsShown(): Boolean {
        return isControlsOverlayVisible() && getPlayerRowIndex() != 0
    }

    override fun isControlsShown(): Boolean {
        return isControlsOverlayVisible() && getPlayerRowIndex() == 0
    }

    override fun isSeekUiShown(): Boolean {
        return isControlsShown() && playerGlue != null && playerGlue!!.isSeekUiShown()
    }

    override fun showControlsOverlay(runAnimation: Boolean) {
        super.showControlsOverlay(isUIAnimationsEnabled)
        updateCards(true)
        updateCornerClocks()

        // Do throttle. Called so many times. Rely on boxing because initial state is unknown.
        if (isControlsShownPreviously != null && isControlsShownPreviously!!) {
            return
        }

        updatePlayerBackground()

        playerGlue?.setControlsVisibility(true)

        playbackPresenter.onControlsShown(true)

        isControlsShownPreviously = true
    }

    override fun hideControlsOverlay(runAnimation: Boolean) {
        super.hideControlsOverlay(isUIAnimationsEnabled)
        updateCards(false)
        updateCornerClocks()

        // Do throttle. Called so many times. Rely on boxing because initial state is unknown.
        if (isControlsShownPreviously != null && !isControlsShownPreviously!!) {
            return
        }

        playerGlue?.setControlsVisibility(false)

        playbackPresenter.onControlsShown(false)

        isControlsShownPreviously = false
    }

    /**
     * Show controls or suggestions: depending what has been shown last.
     */
    override fun showOverlay(show: Boolean) {
        if (forbidShowOverlay(show)) {
            return
        }

        if (show) {
            showControlsOverlay(true)
        } else {
            hideControlsOverlay(true)
        }
    }

    override fun showSuggestions(show: Boolean) {
        if (forbidShowOverlay(show)) {
            return
        }

        showOverlay(show)

        if (show && !isSuggestionsShown() && !isSuggestionsEmpty()) {
            setPlayerRowIndex(1)
        }
    }

    /**
     * The same as [showOverlay] but scrolls from suggestions to controls if needed.
     */
    override fun showControls(show: Boolean) {
        if (forbidShowOverlay(show)) {
            return
        }

        showOverlay(show)

        setPlayerRowIndex(0)
    }

    override fun getButtonState(buttonId: Int): Int {
        if (playerGlue == null) {
            return -1
        }

        return playerGlue!!.getButtonState(buttonId)
    }

    override fun setButtonState(buttonId: Int, buttonState: Int) {
        playerGlue?.setButtonState(buttonId, buttonState)
    }

    override fun setChannelIcons(iconUrls: List<String>?) {
        playerGlue?.setChannelIcons(iconUrls)
    }

    override fun setSeekPreviewTitle(title: String?) {
        playerGlue?.setSeekPreviewTitle(title) // seeking ui
        // NOTE: setBody re-renders ui on change
        //mPlayerGlue.setBody(title); // full ui
    }

    override fun setNextTitle(nextVideo: Video?) {
        playerGlue?.setNextTitle(createNextTitle(nextVideo))
    }

    override fun showDebugInfo(show: Boolean) {
        createDebugManager()
        playerDiagnostics?.show(show)
    }

    override fun showStartGraph(@Nullable start: VideoStart?) {
        val graph: StartGraphView? = getView()?.findViewById(R.id.start_graph_view)

        if (graph != null) {
            graph.setStart(start)
        }
    }

    override fun showSubtitles(show: Boolean) {
        createSubtitleManager()
        subtitleManager?.show(show)
    }

    fun isDebugInfoShown(): Boolean {
        createDebugManager()
        return playerDiagnostics != null && playerDiagnostics!!.isShown
    }

    override fun updateSuggestions(group: VideoGroup?) {
        val rowsAdapter = rowsAdapter
        if (rowsAdapter == null) {
            Log.e(TAG, "Related videos row not initialized yet.")
            return
        }

        if (group == null || group.isEmpty()) {
            Log.e(TAG, "Suggestions row is empty!")
            return
        }

        if (group.getAction() == VideoGroup.ACTION_SYNC) {
            val adapter = videoGroupAdapters[group.getId()]
            if (adapter != null) {
                adapter.sync(group)
            }
            return
        } else if (group.getAction() == VideoGroup.ACTION_REPLACE) {
            val adapter = videoGroupAdapters[group.getId()]
            if (adapter != null) {
                adapter.clear()
                adapter.add(group)
                return
            }
        }

        val existingAdapter = GridFragmentHelper.findRelatedAdapter(videoGroupAdapters, group) { frozen -> freeze(frozen) }

        if (existingAdapter == null) {
            val rowHeader = HeaderItem(group.getTitle())
            val videoGroupId = group.getId() // Create unique int from category.

            val presenter: LongClickPresenter =
                if (group.isShorts()) shortsPresenter
                else if (group.isChapters() && chaptersPresenter != null) chaptersPresenter!!
                else cardPresenter
            val videoGroupAdapter = VideoGroupObjectAdapter(group, presenter)

            videoGroupAdapters[videoGroupId] = videoGroupAdapter
            // Its last card hidden by the filters (e.g. a channel blocked): no empty row is left, as after a removal (see
            // removeSuggestions). The suggestions of the next video come with their rows. Not another row with its id.
            videoGroupAdapter.setOnFiltered {
                if (rowsAdapter == null || videoGroupAdapters[videoGroupId] !== videoGroupAdapter || !videoGroupAdapter.isEmpty()) {
                    return@setOnFiltered
                }

                val index = getRowAdapterIndex(videoGroupAdapter)

                if (index != -1) {
                    videoGroupAdapters.remove(videoGroupId)
                    rowsAdapter.removeItems(index, 1)
                }
            }

            val row = ListRow(rowHeader, videoGroupAdapter)

            val newPosition = group.getPosition() + SUGGESTIONS_START_INDEX
            if (group.getPosition() == -1 || newPosition > rowsAdapter.size()) {
                rowsAdapter.add(row)
            } else {
                rowsAdapter.add(newPosition, row)
            }
        } else {
            Log.d(TAG, String.format("Continue row %s %s", group.getTitle(), System.currentTimeMillis()))

            freeze(true)

            existingAdapter.add(group) // continue

            freeze(false)
        }
    }

    override fun removeSuggestions(group: VideoGroup?) {
        if (group == null) {
            return
        }

        val adapter = videoGroupAdapters[group.getId()]

        if (adapter != null) {
            adapter.remove(group)

            if (adapter.isEmpty()) {
                val position = getSuggestionsIndex(group)
                if (position != -1) {
                    videoGroupAdapters.remove(group.getId())
                    rowsAdapter!!.removeItems(position + SUGGESTIONS_START_INDEX, 1)
                }
            }
        }
    }

    override fun getSuggestionsIndex(group: VideoGroup): Int {
        val rowsAdapter = rowsAdapter
        if (rowsAdapter == null) {
            Log.e(TAG, "Related videos row not initialized yet.")
            return -1
        }

        val existingAdapter = videoGroupAdapters[group.getId()]

        val index = getRowAdapterIndex(existingAdapter)

        return if (index != -1) index - SUGGESTIONS_START_INDEX else -1
    }

    private fun getRowAdapterIndex(adapter: VideoGroupObjectAdapter?): Int {
        var index = -1

        val rowsAdapter = rowsAdapter ?: return index

        for (i in 0 until rowsAdapter.size()) {
            val row = rowsAdapter.get(i)

            if (row is ListRow) {
                val current = row.getAdapter()

                if (current === adapter) {
                    index = rowsAdapter.indexOf(row)
                    break
                }
            }
        }

        return index
    }

    override fun getSuggestionsByIndex(rowIndex: Int): VideoGroup? {
        val video = getVideo()
        if (video == null || !video.hasVideo()) {
            return null
        }

        // NOTE: skip first row. It's PlaybackControlsRow
        val realIndex = rowIndex + SUGGESTIONS_START_INDEX
        val row = if (rowsAdapter != null && rowsAdapter!!.size() > realIndex) rowsAdapter!!.get(realIndex) else null

        var result: VideoGroup? = null

        if (row is ListRow) {
            val adapter = row.getAdapter() as VideoGroupObjectAdapter
            result = VideoGroup.from(adapter.getAll())
        }

        return result
    }

    override fun focusSuggestedItem(index: Int) {
        val rowsSupportFragment = rowsSupportFragment
        if (rowsSupportFragment != null) {
            val vh = rowsSupportFragment.getRowViewHolder(SUGGESTIONS_START_INDEX)
            // Skip PlaybackRowPresenter.ViewHolder
            if (vh is ListRowPresenter.ViewHolder) {
                vh.gridView.setSelectedPosition(index)
            }
        }
    }

    override fun focusSuggestedItem(video: Video?) {
        if (pendingFocus != null || video == null || video.getGroup() == null) {
            return
        }

        pendingFocus = video

        focusPendingSuggestedItem(null)
    }

    private fun focusPendingSuggestedItem(holder: ViewHolder?) {
        val pendingFocus = pendingFocus
        val rowsSupportFragment = rowsSupportFragment
        if (pendingFocus == null || pendingFocus.getGroup() == null || rowsSupportFragment == null) {
            return
        }

        val existingAdapter = videoGroupAdapters[pendingFocus.getGroup().getId()]

        if (existingAdapter == null) {
            this.pendingFocus = null // probably a leftover from the previous player instance
            return
        }

        val rowViewHolder: ViewHolder?

        val row = holder?.getRow()

        if (row is ListRow && row.getAdapter() === existingAdapter) {
            rowViewHolder = holder
        } else {
            val rowIndex = getRowAdapterIndex(existingAdapter)
            rowViewHolder = rowsSupportFragment.getRowViewHolder(rowIndex)
        }

        // Skip PlaybackRowPresenter.ViewHolder
        if (rowViewHolder is ListRowPresenter.ViewHolder) {
            val index = existingAdapter.indexOf(pendingFocus)
            rowViewHolder.gridView.setSelectedPosition(index)
            this.pendingFocus = null
        }
    }

    override fun resetSuggestedPosition() {
        setPlayerRowIndex(0)
    }

    override fun clearSuggestions() {
        val rowsAdapter = rowsAdapter
        if (rowsAdapter != null && rowsAdapter.size() > 1) {
            rowsAdapter.removeItems(SUGGESTIONS_START_INDEX, rowsAdapter.size() - 1)
        }

        videoGroupAdapters.clear()
        pendingFocus = null
    }

    override fun isSuggestionsEmpty(): Boolean {
        // Ignore first row. It's player controls row.
        return rowsAdapter == null || rowsAdapter!!.size() <= SUGGESTIONS_START_INDEX
    }

    /**
     * Disable scrolling on partially updated rows. This prevent controls from misbehaving.
     */
    private fun freeze(freeze: Boolean) {
        // Disable scrolling on partially updated rows. This prevent controls from misbehaving.
        val rowsSupportFragment = rowsSupportFragment
        if (rowsSupportFragment != null) {
            val vh = rowsSupportFragment.getRowViewHolder(rowsSupportFragment.getSelectedPosition())
            // Skip PlaybackRowPresenter.ViewHolder
            if (vh is ListRowPresenter.ViewHolder) {
                rowPresenter.freeze(vh, freeze)
            }
        }
    }

    /* End PlayerController */

    private fun getLeanbackActivity(): LeanbackActivity? {
        return getActivity() as LeanbackActivity?
    }

    /**
     * Simply recreates exoplayer objects (silently) if prev track (current from this perspective) isn't empty<br></br>
     * Fixes video artifacts when switching to the next video.<br></br>
     * Also could help with memory leaks(??)<br></br>
     * Without this also you'll have problems with track quality switching(??).
     */
    override fun resetPlayerState() {
        exoPlayerController.resetPlayerState()
        // Hide last frame of the previous video
        showBackgroundColor(R.color.player_background)
        setChatReceiver(null)
        setSeekBarSegments(null)
        setSeekPreviewTitle(null)

        // A teaser kept while it's picked (see InfoCardView#setItem) isn't the next video's
        infoCard?.exit()
    }

    override fun isEmbed(): Boolean {
        return false
    }

    override fun isEmbedMuted(): Boolean {
        return false
    }

    /**
     * PIP mode fix
     */
    private fun showHideWidgets(show: Boolean) {
        val root = getView()

        if (root != null) {
            val overlay: View? = root.findViewById(R.id.player_overlay_wrapper)

            if (overlay != null) {
                overlay.setVisibility(if (show) View.VISIBLE else View.GONE)
            }

            val liveChat: View? = root.findViewById(R.id.live_chat_wrapper)

            if (liveChat != null) {
                liveChat.setVisibility(if (show) View.VISIBLE else View.GONE)
            }

            if (!show) {
                // Shown again by the bug button
                showStartGraph(null)
            }
        }

        if (show) {
            updateCards(isControlsOverlayVisible())
        } else {
            showCards(false)
        }
    }

    /**
     * UI couldn't be properly displayed in PIP mode<br></br>
     * Also UI may auto hide if user holds seek (< or > buttons).
     */
    private fun forbidShowOverlay(show: Boolean): Boolean {
        val showUiInPip = false
        val hideUiSeeking = !show && playerGlue != null && playerGlue!!.isSeeking()
        return showUiInPip || hideUiSeeking
    }

    private fun getMainUIData(): MainUIData {
        return MainUIData.instance(context)
    }

    private fun getPlayerData(): PlayerData {
        return PlayerData.instance(context)
    }

    private fun getPlayerTweaksData(): PlayerTweaksData {
        return PlayerTweaksData.instance(context)
    }
}
