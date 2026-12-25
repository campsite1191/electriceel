package com.campsite1191.cove.playback.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.drawable.Drawable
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
import androidx.core.content.res.getColorOrThrow
import androidx.core.content.res.getDrawableOrThrow
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.graphics.withTranslation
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
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.GeneralData
import com.campsite1191.cove.config.prefs.PlayerClockData
import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.config.prefs.PlayerTweaksData
import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.data.EndScreenItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.InfoCardItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.media.service.PlaybackMediaSessionService
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.playback.autoframerate.VideoFrameRateHint
import com.campsite1191.cove.playback.exoplayer.controller.ExoPlayerController
import com.campsite1191.cove.playback.exoplayer.other.CensoredWords.Range
import com.campsite1191.cove.playback.exoplayer.other.PlayerFactory
import com.campsite1191.cove.playback.exoplayer.other.SubtitleManager
import com.campsite1191.cove.playback.exoplayer.renderer.TvRenderersFactory
import com.campsite1191.cove.playback.exoplayer.selector.FormatItem
import com.campsite1191.cove.playback.exoplayer.selector.RestoreTrackSelector
import com.campsite1191.cove.playback.models.manager.PlayerUI
import com.campsite1191.cove.playback.models.ui.ChatReceiver
import com.campsite1191.cove.playback.models.ui.SeekBarSegment
import com.campsite1191.cove.playback.ui.glue.PlayerAdapter
import com.campsite1191.cove.playback.ui.mod.SeekModePlaybackHost
import com.campsite1191.cove.playback.ui.mod.surface.SurfacePlaybackGlueHost
import com.campsite1191.cove.playback.ui.other.Media3PlayerAdapter
import com.campsite1191.cove.playback.ui.other.VideoPlayerGlue
import com.campsite1191.cove.playback.ui.other.VideoPlayerGlue.OnActionClickedListener
import com.campsite1191.cove.playback.ui.playerglue.tweaks.PlaybackTransportRowPresenter
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.presenter.PlaybackPresenter
import com.campsite1191.cove.ui.common.CoveHostActivity
import com.campsite1191.cove.ui.common.UriBackgroundManager
import com.campsite1191.cove.ui.mod.leanback.misc.ProgressBarManager
import com.campsite1191.cove.ui.widgets.chat.LiveChatView
import com.campsite1191.cove.ui.widgets.endscreen.EndScreenView
import com.campsite1191.cove.ui.widgets.infocard.InfoCardView
import com.campsite1191.cove.ui.widgets.time.CornerClocksUpdater
import com.campsite1191.cove.ui.widgets.time.setCornerClocksContent
import com.campsite1191.cove.util.CompactInfo
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.helpers.MessageHelpers
import com.campsite1191.cove.view.PlaybackView
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import java.io.InputStream
import javax.inject.Inject
import kotlin.properties.Delegates

/**
 * Plays selected video, loads playlist and related videos, and delegates playback to
 * [VideoPlayerGlue].
 */
open class PlaybackController(context: Context) :
    SeekModePlaybackHost(context),
    PlaybackView {
    private companion object {
        private val TAG = PlaybackController::class.java.simpleName
        private const val SELECTED_VIDEO_ID = "SelectedVideoId"

        // The views segment of the line ("23M views", "No views")
        private val VIEWS_PART = Regex("(?i)^(no|[0-9][0-9.,]*[kmb]?)[\\s\\u00A0]+views?$")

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

            val bitmap = createBitmap(META_ICON_MEASURE_SIZE, META_ICON_MEASURE_SIZE, Bitmap.Config.ALPHA_8)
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
                bottom / META_ICON_MEASURE_SIZE.toFloat()
            )
            META_ICON_INK.put(resId, ink)

            return ink
        }
    }

    /**
     * Shown in place of the video's title (see #holdTitle), null for none
     */
    private var heldTitle: String? = null

    private var playerGlue: VideoPlayerGlue? = null
    private var playerAdapter: Media3PlayerAdapter? = null
    private var player: ExoPlayer? = null

    private var playbackPresenterBacking: PlaybackPresenter? = null
    var playbackPresenter: PlaybackPresenter
        get() = requireNotNull(playbackPresenterBacking)
        set(value) { playbackPresenterBacking = value }

    private var appDialogPresenterBacking: AppDialogPresenter? = null
    var appDialogPresenter: AppDialogPresenter
        get() = requireNotNull(appDialogPresenterBacking)
        set(value) { appDialogPresenterBacking = value }

    private var playerDataValueBacking: PlayerData? = null
    var playerDataValue: PlayerData
        get() = requireNotNull(playerDataValueBacking)
        set(value) { playerDataValueBacking = value }

    private var generalDataBacking: GeneralData? = null
    var generalData: GeneralData
        get() = requireNotNull(generalDataBacking)
        set(value) { generalDataBacking = value }

    private var playerTweaksDataValueBacking: PlayerTweaksData? = null
    var playerTweaksDataValue: PlayerTweaksData
        get() = requireNotNull(playerTweaksDataValueBacking)
        set(value) { playerTweaksDataValueBacking = value }

    private var playerClockDataBacking: PlayerClockData? = null
    var playerClockData: PlayerClockData
        get() = requireNotNull(playerClockDataBacking)
        set(value) { playerClockDataBacking = value }


    private var exoPlayerControllerBacking: ExoPlayerController? = null
    private var exoPlayerController: ExoPlayerController
        get() = requireNotNull(exoPlayerControllerBacking)
        set(value) { exoPlayerControllerBacking = value }
    private var playerInitializer: PlayerFactory by Delegates.notNull()
    private var subtitleManager: SubtitleManager? = null

    /**
     * The player let go had shown subtitles (see showSubtitles): the one made after it shows them at once (see createPlayerObjects)
     */
    private var hadSubtitleManager = false
    private var backgroundManager: UriBackgroundManager by Delegates.notNull()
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
    private var mediaSessionCallback: MediaSession.Callback? = null

    /**
     * The media key the media session was last given, -1 for none, and when
     */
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

        if (context == null) {
            throw IllegalStateException("Can't create PlaybackController: the context is null")
        }

        selectedVideoId = savedInstanceState?.getString(SELECTED_VIDEO_ID, null)
        backgroundManager = requireNotNull(leanbackActivity).backgroundManagerValue
        backgroundManager.updateBackgroundColor(ContextCompat.getColor(requireContext(), R.color.player_background))
        playerInitializer = PlayerFactory(requireContext())

        playbackPresenter.view = this
        exoPlayerController = ExoPlayerController(requireContext(), playbackPresenter)

        // Fix open previous video
        if (playbackPresenter.videoProp != null) {
            selectedVideoId = null
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)

        playbackPresenter.onViewInitialized()

        val selectedVideoId = selectedVideoId
        if (selectedVideoId != null) {
            playbackPresenter.openVideo(selectedVideoId)
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val root = requireNotNull(super.onCreateView(inflater, container, savedInstanceState))
        // A new corner, at full alpha
        cornerClocksAlpha = -1f

        // We should use internal progress manager because it's used in many places like Exo engine etc.
        // ProgressBar.setRootView already called at this moment.
        ProgressBarManager.setup(progressBarManagerValue, root as ViewGroup)

        endScreen = root.findViewById(R.id.end_screen)
        requireNotNull(endScreen).updateFrameView(root.findViewById(R.id.surface_root))
        requireNotNull(endScreen).updateListener { item -> playbackPresenter.onEndScreenItemClicked(item) }

        infoCard = root.findViewById(R.id.info_card)
        requireNotNull(infoCard).updateFrameView(root.findViewById(R.id.surface_root))
        requireNotNull(infoCard).updateCornerView(root.findViewById(R.id.player_overlay_wrapper))
        requireNotNull(infoCard).updateListener { item -> playbackPresenter.onInfoCardClicked(item) }

        return root
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        // Store position in case activity is crashed
        outState.putString(SELECTED_VIDEO_ID, videoProp?.videoId)
    }

    /**
     * Update background depending what's shown: controls or suggestions
     */
    protected fun updatePlayerBackground() {
        if (isOverlayShown()) {
            updateOverlayBackgroundResource(if (isSuggestionsShown()) suggestionsBackgroundResId else controlsBackgroundResId)
        }
    }

    protected open val controlsBackgroundResId: Int get() = R.drawable.player_background_controls

    protected open val suggestionsBackgroundResId: Int get() = R.drawable.player_background_suggestions

    // NOTE: depending of SDK version Start/Stop may be called with delay (SDK_INT > 23) or not called at all (PIP/Dialogs)!

    /**
     * Not called when using PIP or Dialogs on API >= 24
     */
    override fun onStart() {
        super.onStart()

        // Fix controls pop-up on Activity start/resume.
        // Should be called on earlier stage.
        hideControlsOverlay(true)

        initializePlayer()
    }

    /**
     * Not called when using PIP or Dialogs on API >= 24
     */
    override fun onStop() {
        super.onStop()

        maybeReleasePlayer()
    }

    override fun onResume() {
        super.onResume()

        if (player == null) {
            initializePlayer()
        }

        // NOTE: don't move this into another place! Multiple components rely on it.
        playbackPresenter.onViewResumed()

        showHideWidgets(true) // PIP mode fix
        blockEngine(false) // reset bg mode
        // PlayerFactory.enableAudioFocus(mPlayer, true); // Restore focus after PIP
    }

    override fun onPause() {
        super.onPause()

        // NOTE: don't move this into another place! Multiple components rely on it.
        playbackPresenter.onViewPaused()

        showHideWidgets(false) // PIP mode fix
        // PlayerFactory.enableAudioFocus(mPlayer, false); // Disable focus in PIP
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
        val view = view
        if (view != null && !isOverlayShown()) {
            view.requestFocus() // fix mouse DPAD emulation on API 28+
        }

        if (event.action == MotionEvent.ACTION_DOWN) {
            tickle() // show Player UI
        }

        playbackPresenter.onKeyDown(-1) // reset ui timer
    }

    fun onFinish() {
        maybeReleasePlayer()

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

        if (hasEndScreen && requireNotNull(endScreen).isActive()) {
            handled = requireNotNull(endScreen).onActiveKeyDown(event)
        } else if (hasInfoCard && requireNotNull(infoCard).isActive()) {
            handled = requireNotNull(infoCard).onActiveKeyDown(event)
        } else {
            // The end screen's cards before a teaser: they're what's left of the video
            handled = keyCode == KeyEvent.KEYCODE_DPAD_UP && !isControlsOverlayVisible() && !isDpadUpRemapped() &&
                ((hasEndScreen && requireNotNull(endScreen).enter()) || (hasInfoCard && requireNotNull(infoCard).enter()))
        }

        if (handled) {
            cardKeys.add(keyCode)
        }

        return handled
    }

    private fun isDpadUpRemapped(): Boolean {
        val action = generalData.dpadUpDownAction

        return action == GeneralData.ACTION_SPEED_UP_DOWN || action == GeneralData.ACTION_VOLUME_UP_DOWN ||
            playerTweaksData.isQuickSkipVideosAltEnabled || isDpadUpNextChapter()
    }

    /**
     * Up skips to the next chapter: the player controller has it (see PlayerUIController#handleUpSkip)
     */
    protected open fun isDpadUpNextChapter(): Boolean {
        val video = videoProp

        return playerTweaksData.isQuickSkipChaptersEnabled && video != null && !video.belongsToShortsGroup()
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

    protected open val playerRowIndex: Int get() = 0

    protected open fun updatePlayerRowIndex(index: Int) {
    }

    /**
     * A suggestion got the focus: the background follows it (the legacy rows and the Compose ones, see
     * ComposePlaybackController).
     */
    protected fun updateSuggestionBackground(item: Video) {
        backgroundManager.updateBackgroundFrom(item)
    }

    override fun restartEngine() {
        if (isDestroyed) {
            Log.e(TAG, "Can't restart engine. Seems that player activity is being destroyed.")
            return
        }

        releasePlayer()
        // Improve memory usage??? Player may hangs on a second after close
        // Runtime.getRuntime().gc();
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
     */
    fun maybeReleasePlayer() {
        if (isEngineBlocked()) {
            Log.d(TAG, "releasePlayer: Playback activity is blocked. Exiting...")
            return
        }

        releasePlayer()
    }

    private fun releasePlayer() {
        if (player != null) {
            Log.d(TAG, "releasePlayer: Start releasing player engine...")
            playbackPresenter.onEngineReleased()
            destroyPlayerObjects()
        }
    }

    private fun initializePlayer() {
        if (player != null) {
            Log.d(TAG, "Skip player initialization.")
            return
        }

        createPlayerObjects()

        playbackPresenter.view = this // replaced by the embed player?
        playbackPresenter.onEngineInitialized()
    }

    private fun destroyPlayerObjects() {
        playerAdapter?.release() // its listener and position ticker
        playerAdapter = null
        // pollution exo SegmentBase.SegmentTimelineElement 3 million allocation and grown after the player reinstantiation
        updatePlaybackRow(null)
        updateOnActionClickedListener(null)
        updateHostCallback(null)
        updatePlaybackSeekUiClient(null)
        updatePlaybackRowPresenter(null)
        updateOnKeyInterceptListener(null)
        val mediaSessionCallback = mediaSessionCallback
        if (mediaSessionCallback != null) {
            // The session itself lives in the service (see PlaybackMediaSessionService): only the callback is this fragment's
            PlaybackMediaSessionService.clearCallback(mediaSessionCallback)
            this.mediaSessionCallback = null
        }
        val playerGlue = playerGlue
        if (playerGlue != null) {
            (playerGlue.playbackRowPresenter as PlaybackTransportRowPresenter).updateOnActionClickedListener(null)
            playerGlue.getPlayerAdapter().onDetachedFromHost()
            playerGlue.updateHost(null)
            this.playerGlue = null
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

        // createDebugManager();

        createMediaSession()

        initializeGlobalClock()

        initializeGlobalEndingTime()

        initializeCornerClocks()

        initializePixelRatio()
    }

    private fun createPlayer() {
        // Use default or pass your bandwidthMeter here: bandwidthMeter = new DefaultBandwidthMeter.Builder(context).build()
        val trackSelector: DefaultTrackSelector = RestoreTrackSelector(requireContext())
        exoPlayerController.updateTrackSelector(trackSelector)

        val renderersFactory = TvRenderersFactory(requireContext())
        val newPlayer = playerInitializer.createPlayer(requireContext(), renderersFactory, trackSelector)
        player = newPlayer
        // The video is decoded onto the SurfaceView (or TextureView) of the playback layout: Media3 follows its
        // holder's lifecycle itself (surface made, changed, destroyed)
        val videoSurface = surfaceView
        if (videoSurface is SurfaceView) {
            newPlayer.setVideoSurfaceView(videoSurface)
        } else if (videoSurface is TextureView) {
            newPlayer.setVideoTextureView(videoSurface)
        }
        newPlayer.addListener(object : Player.Listener {
            override fun onRenderedFirstFrame() {
                this@PlaybackController.onRenderedFirstFrame()
            }
        })

        exoPlayerController.updatePlayer(newPlayer)
        exoPlayerController.updateVideoRenderer(renderersFactory.videoRendererProp)
        renderersFactory.sentenceSubtitles.updatePlayer(newPlayer)
        exoPlayerController.updateSentenceSubtitles(renderersFactory.sentenceSubtitles)

        onPlayerCreated(newPlayer)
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
    private fun refuseRewind(positionMs: Long): Boolean {
        if (!(exoPlayerControllerBacking != null) || !exoPlayerController.isRewindRefused(positionMs)) {
            return false
        }

        MessageHelpers.showMessage(context, com.campsite1191.cove.R.string.msg_live_no_rewind)

        return true
    }

    private fun createPlayerGlue() {
        // Its callbacks come from the player's events, and only the position is ticked while playing (see Media3PlayerAdapter):
        // Media3's adapter polls every UPDATE_DELAY_MS for the whole playback.
        val playerAdapter = Media3PlayerAdapter(requireNotNull(player))
        this.playerAdapter = playerAdapter
        // Its plays, pauses and seeks are told and a rewind past a live stream's start refused by the glue itself (see
        // PlaybackBaseControlGlue): the adapter has no control dispatcher to tell them by.

        val playerActionListener: OnActionClickedListener = PlayerActionListener()
        playerGlue = onCreatePlayerGlue(requireContext(), playerAdapter, playerActionListener) // NOTE: possible context memory leak
        requireNotNull(playerGlue).updateSeekRefuser { positionMs -> refuseRewind(positionMs) }
        requireNotNull(playerGlue).updateHost(SurfacePlaybackGlueHost(this))
        requireNotNull(playerGlue).updateSeekEnabled(true)
        requireNotNull(playerGlue).updateControlsOverlayAutoHideEnabled(false) // don't show controls on some player events like play/pause/end
        hideControlsOverlay(true) // fix player ui not synced correctly

        isUIAnimationsEnabled = playerTweaksData.isUIAnimationsEnabled

        exoPlayerController.updatePlayerView(playerGlue)
    }

    protected open fun onCreatePlayerGlue(context: Context, playerAdapter: PlayerAdapter, actionListener: OnActionClickedListener): VideoPlayerGlue = VideoPlayerGlue(context, playerAdapter, actionListener)

    private fun createSubtitleManager() {
        val view = view ?: return
        val player = player ?: return

        if (subtitleManager == null) {
            subtitleManager = SubtitleManager(view.findViewById(R.id.leanback_subtitles))

            // subs renderer: Media3 has no text component to add an output to, the player's cue events are forwarded instead
            player.addListener(object : Player.Listener {
                override fun onCues(cueGroup: CueGroup) {
                    requireNotNull(subtitleManager).onCues(cueGroup)
                }
            })
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()

        cornerClocksUpdater?.updateEnabled(false)
    }

    private fun initializeGlobalClock() {
        val view = view ?: return

        val clocks: ComposeView? = view.findViewById(R.id.player_corner_clocks)

        if (clocks == null) {
            return
        }

        if (cornerClocksUpdater == null) {
            cornerClocksUpdater = CornerClocksUpdater(requireContext())
            clocks.setCornerClocksContent(requireNotNull(cornerClocksUpdater))
        }

        requireNotNull(cornerClocksUpdater).showClock = isCornerClockEnabled()
        updateCornerClocksUpdater()
    }

    /** A skin can keep the corner clock on whatever the setting says (see ComposePlaybackController). */
    protected open fun isCornerClockEnabled(): Boolean = playerData.isGlobalClockEnabled

    /** A skin can keep the ending time on whatever the setting says (see ComposePlaybackController). */
    protected open fun isCornerEndingTimeEnabled(): Boolean = playerData.isGlobalEndingTimeEnabled

    private fun initializeGlobalEndingTime() {
        val cornerClocksUpdater = cornerClocksUpdater ?: return

        cornerClocksUpdater.showEnding = isCornerEndingTimeEnabled()
        updateCornerClocksUpdater()
    }

    private fun updateCornerClocksUpdater() {
        val cornerClocksUpdater = cornerClocksUpdater
        if (cornerClocksUpdater != null) {
            cornerClocksUpdater.updateEnabled(cornerClocksUpdater.showClock || cornerClocksUpdater.showEnding)
        }
    }

    private fun initializeCornerClocks() {
        cornerClocksAlpha = -1f
        updateCornerClocks()
        // A new glue (e.g. an engine restart) starts with its button off: the video's state goes on
        setButtonState(com.campsite1191.cove.R.id.action_clocks, if (isCornerClocksAutoHide()) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
    }

    private fun isCornerClocksAutoHide(): Boolean {
        val autoHide = isCornerClocksAutoHide
        if (autoHide != null) {
            return autoHide
        }

        return playerClockData.isAutoHideEnabled
    }

    /**
     * The top right corner clocks (see initializeGlobalClock) show and hide with the controls when they auto-hide (see
     * PlayerClockData, and the clocks button for the video playing). By the alpha of the corner, not its visibility: what goes
     * below them, the quality info of the Cove controls (see ComposePlaybackController.placeAdditionalInfo) and the info card (see
     * InfoCardView), stays where it is.
     */
    private fun updateCornerClocks() {
        val root = view
        val corner: View? = root?.findViewById(R.id.player_overlay_wrapper)

        val context = context
        if (corner == null || context == null) {
            return
        }

        val shown = isControlsOverlayVisible() || !isCornerClocksAutoHide()
        val alpha = if (shown) 1f else 0f

        // Called many times with the controls (see showControlsOverlay)
        if (alpha == cornerClocksAlpha) {
            return
        }

        // As the controls: no fade when the fragment isn't resumed (see PlaybackHost.showControlsOverlay)
        val fade = cornerClocksAlpha != -1f && isUIAnimationsEnabled && isResumed
        cornerClocksAlpha = alpha
        corner.animate().cancel()

        if (fade) {
            val durationMs = resources.getInteger(
                if (shown) {
                    R.integer.player_controls_fade_in_ms
                } else {
                    R.integer.player_controls_fade_out_ms
                }
            )
            corner.animate().alpha(alpha).setDuration(durationMs.toLong())
                .setInterpolator(
                    AnimationUtils.loadInterpolator(
                        context,
                        if (shown) {
                            R.interpolator.emphasized_decelerate
                        } else {
                            R.interpolator.emphasized_accelerate
                        }
                    )
                )
                .start()
        } else {
            corner.setAlpha(alpha)
        }
    }

    override fun updateCornerClocksAutoHide(autoHide: Boolean) {
        isCornerClocksAutoHide = autoHide
        updateCornerClocks()
    }

    private fun initializePixelRatio() {
        updatePixelRatio(playerTweaksData.pixelRatio)
    }

    private fun createMediaSession() {
        if (context == null) {
            return
        }

        // NOTE: No way to disable only a notifications. We need to disable the media session instead: with no session, the
        // system shows none and routes no media keys to this player. Media3's session has no setActive to merely deactivate it.
        if (playerTweaksData.isPlaybackNotificationsDisabled) {
            return
        }

        // The session lives in the service (see PlaybackMediaSessionService): system controls connect there even while
        // this fragment is stopped. Started here, while in the foreground.
        val appContext = requireContext().applicationContext
        appContext.startService(Intent(appContext, PlaybackMediaSessionService::class.java))

        val callback = object : MediaSession.Callback {
            // Next and previous are the app's queue, not the player's timeline's (a single item): taken here.
            // A play or pause in the AFR window is refused (see below).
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
                    if (System.currentTimeMillis() - playerData.afrSwitchTimeMs < 5_000) {
                        return 0
                    }
                }

                // A seek's target isn't told to this callback, so neither its refusal nor its telling can be by position.
                return command
            }

            // A media key given to the session: Play/Pause in a dialog (see togglePlayInDialog).
            override fun onMediaButtonEvent(session: MediaSession, controller: MediaSession.ControllerInfo, mediaButtonIntent: Intent): Boolean {
                var event: KeyEvent? = null

                event = mediaButtonIntent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)

                return event != null && togglePlayInDialog(session.player, event)
            }

            // The custom layout's Next/Previous buttons (see PlaybackMediaSessionService): the app's queue, as the
            // seek-to-next/previous commands above are taken.
            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                command: SessionCommand,
                args: Bundle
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
        PlaybackMediaSessionService.updateCallback(callback)
        PlaybackMediaSessionService.updatePlayer(requireNotNull(player))

        updateMediaSessionMetadata()
    }

    /**
     * The video's title and artwork for the media session's notifications and media controls: on the MediaItem of the source (see
     * PlayerMediaSourceFactory), which the session reads.
     */
    private fun updateMediaSessionMetadata() {
        val video = videoProp

        if (!(exoPlayerControllerBacking != null) || player == null || video == null) {
            return
        }

        val builder = MediaMetadata.Builder()
            .setTitle(video.titleFull)
            .setDisplayTitle(video.titleFull)
            .setArtist(video.displayAuthor())
            .setAlbumTitle(video.secondTitleFull)

        if (video.preferredImageUrl() != null) {
            builder.setArtworkUri(android.net.Uri.parse(video.preferredImageUrl()))
        }

        requireNotNull(player).setPlaylistMetadata(builder.build())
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

        val context = context

        if (context == null || player.playbackState == Player.STATE_ENDED || !appDialogPresenter.also { it.context = context }.isDialogShown()) {
            return false
        }

        // Its release is taken too, as the press was
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            player.playWhenReady = !player.playWhenReady
        }

        return true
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

        override fun onKeyDown(keyCode: Int): Boolean = playbackPresenter.onKeyDown(keyCode)

        override fun onSeekUiChanged() {
            playbackPresenter.onSeekUiChanged()
        }
    }

    // Begin Ui events

    override fun updateVideo(video: Video?) {
        exoPlayerController.updateVideo(video)

        val playerGlue = playerGlue
        if (playerGlue != null && video != null) {
            // Preserve player formatting. A title held (see #holdTitle) stays.
            playerGlue.updateTitle(heldTitle ?: getVideoTitle(video))
            playerGlue.updateSubtitle(if (video.secondTitleFull != null) createSubtitle(video) else "...")
            playerGlue.updateVideo(video)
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
            if (video.isShorts) CompactInfo.compact(getShortInfo(video)) else withViewsIcon(video, video.secondTitleFull)

        val context = context
        if (context != null && video.isLive) {
            result = TextUtils.concat(
                result,
                " ",
                Video.TERTIARY_TEXT_DELIM,
                " ",
                Utils.color(
                    context.getString(com.campsite1191.cove.R.string.badge_live),
                    ContextCompat.getColor(context, com.campsite1191.cove.R.color.red)
                )
            )
        }

        if (context != null && video.likeCount != null) {
            result = TextUtils.concat(result, " ", Video.TERTIARY_TEXT_DELIM, " ", metaIcon(R.drawable.ic_thumb_up), " ", video.likeCount)
        }

        if (context != null && video.dislikeCount != null) {
            result = TextUtils.concat(result, " ", Video.TERTIARY_TEXT_DELIM, " ", metaIcon(R.drawable.ic_thumb_down), " ", video.dislikeCount)
        }

        // Always, unlike the likes and dislikes (Show likes/dislikes count). Before the subscribers: the Cove player cuts
        // the end of a line too long to fit. Kept in one piece where the count has a space (e.g. "1,1 тыс.").
        val commentCount = video.commentCount
        if (context != null && commentCount != null) {
            result = TextUtils.concat(
                result,
                " ",
                Video.TERTIARY_TEXT_DELIM,
                " ",
                metaIcon(R.drawable.ic_chat),
                " ",
                commentCount.replace(" ", Helpers.NON_BREAKING_SPACE)
            )
        }

        // A collaboration's would be the uploader's alone: each channel's is in the Collaborators panel (see CollaboratorsPresenter)
        val subscriberCount = video.subscriberCount
        if (context != null && subscriberCount != null && !video.hasCollaborators()) {
            result = TextUtils.concat(
                result,
                " ",
                Video.TERTIARY_TEXT_DELIM,
                " ",
                metaIcon(R.drawable.ic_group),
                " ",
                subscriberCount.replace(Regex("(?i)[\\s\\u00A0]+subscribers?$"), "").replace(" ", Helpers.NON_BREAKING_SPACE)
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
        if (full == null || context == null) {
            return full
        }

        val parts = full.toString().split(" " + Video.TERTIARY_TEXT_DELIM + " ")
        val segments = ArrayList<CharSequence>()

        for (part in parts) {
            val bare = CompactInfo.withoutDatePrefix(part)
            if (VIEWS_PART.matches(bare)) {
                segments.add(TextUtils.concat(metaIcon(R.drawable.ic_play_arrow), " ", bare.replace(Regex("(?i)[\\s\\u00A0]+views?$"), "")))
            } else if (CompactInfo.hasAge(bare)) {
                // The date alone, as the full age: the channel and the other segments are left as they are
                segments.add(requireNotNull(CompactInfo.fullAge(bare)))
            } else if (video.isVerified && isChannelSegment(bare, video)) {
                segments.add(TextUtils.concat(bare, " ", metaIcon(R.drawable.ic_check_circle_filled)))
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
        val author = video.displayAuthor()

        return author != null && Helpers.equals(part, author)
    }

    /**
     * The icons of the metadata line (views, subscribers, like, dislike, comments): the same vectors as the
     * action buttons, tinted as its text. Sized so the glyph's ink is as tall as the digits and placed with
     * its ink on the cap-height band above the baseline, so it sits next to the text like a character.
     */
    private fun metaIcon(resId: Int): CharSequence {
        var drawable = ContextCompat.getDrawable(requireContext(), resId) ?: return ""

        drawable = drawable.mutate()
        DrawableCompat.setTint(drawable, ContextCompat.getColor(requireContext(), R.color.player_meta_text))

        val result = SpannableString(" ")
        result.setSpan(
            MetaIconSpan(resId, drawable, measureMetaIconInk(resId, drawable)),
            0,
            result.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )

        return result
    }

    /**
     * A metadata glyph of the line (see metaIcon): the icon resource and the ink of its glyph in the
     * box. A Compose renderer of the same line (see PlayerTopBar) draws it as the span does.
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
    ) : ReplacementSpan(),
        MetaIcon {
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
            canvas: Canvas,
            text: CharSequence?,
            start: Int,
            end: Int,
            x: Float,
            top: Int,
            y: Int,
            bottom: Int,
            paint: Paint
        ) {
            canvas.withTranslation(x + padding - inkLeft * size, y - inkBottom * size) {
                drawable.draw(this)
            }
        }
    }

    /**
     * The card's line when it tells the age: the player's has the day alone (e.g. "Published on Oct 7, 2026")
     */
    private fun getShortInfo(video: Video): CharSequence? = if (CompactInfo.hasAge(video.secondTitle)) video.secondTitle else video.secondTitleFull

    private fun createNextTitle(video: Video?): CharSequence? {
        var result: CharSequence? = null

        if (video != null) {
            result = YouTubeHelper.createInfo(video.displayTitle(), video.displayAuthor())
        }

        return result
    }

    /**
     * The video's metadata is in. The seek preview is the Compose transport's now: the Cove
     * player inits it here (see ComposePlaybackController), and no Leanback seek provider is wired.
     */
    override fun loadStoryboard() {
        // NOP
    }

    override fun updateTitle(title: String?) {
        playerGlue?.updateTitle(title)
        updateMediaSessionMetadata()
    }

    override fun holdTitle(title: String?) {
        heldTitle = title
        val video = videoProp

        if (playerGlue == null) {
            return
        }

        if (title != null) {
            requireNotNull(playerGlue).updateTitle(title)
        } else if (video != null) {
            requireNotNull(playerGlue).updateTitle(getVideoTitle(video))
        }
    }

    private fun getVideoTitle(video: Video): String = video.titleFull ?: "..."

    override fun showProgressBar(show: Boolean) {
        // Fix interrupted progress (by suggestions, etc). The video player can handle these states correctly.
        if (exoPlayerController.isLoading() || exoPlayerController.isBuffering()) {
            return
        }

        if (show) {
            progressBarManagerValue.show()
        } else {
            progressBarManagerValue.hide()
        }
    }

    override fun updateSeekBarSegments(segments: List<SeekBarSegment>?) {
        playerGlue?.updateSeekBarSegments(segments)
    }

    override fun updateEndScreen(items: List<EndScreenItem>?) {
        val endScreen = endScreen ?: return

        hasEndScreen = !items.isNullOrEmpty()
        endScreen.updateItems(items)
        updateCards(isControlsOverlayVisible())
    }

    override fun updateInfoCard(item: InfoCardItem?) {
        val infoCard = infoCard ?: return

        infoCard.updateItem(item)
        updateCards(isControlsOverlayVisible())
    }

    override fun isInfoCardShown(): Boolean {
        val infoCard = infoCard
        return infoCard != null && infoCard.hasCard() && infoCard.isShown
    }

    override fun updateEndingTime() {
        cornerClocksUpdater?.update()
    }

    override fun updateChatReceiver(chatReceiver: ChatReceiver?) {
        val view = view
        if (view != null) {
            val liveChat: LiveChatView = view.findViewById(R.id.live_chat)
            liveChat.updateChatReceiver(chatReceiver)
        }
    }

    // End Ui events

    // Begin Engine Events

    override fun openSabr(formatInfo: MediaItemFormatInfo) {
        exoPlayerController.openSabr(formatInfo)
    }

    override fun refreshSabr(formatInfo: MediaItemFormatInfo): Boolean = (exoPlayerControllerBacking != null) && exoPlayerController.refreshSabr(formatInfo)

    override fun openDash(formatInfo: MediaItemFormatInfo) {
        exoPlayerController.openDash(formatInfo)
    }

    override fun updateVideoFrameRateHint(hint: VideoFrameRateHint?) {
        if ((exoPlayerControllerBacking != null)) {
            exoPlayerController.updateVideoFrameRateHint(hint)
        }
    }

    override fun openDash(dashManifest: InputStream) {
        exoPlayerController.openDash(dashManifest)
    }

    override fun openDashUrl(dashManifestUrl: String) {
        exoPlayerController.openDashUrl(dashManifestUrl)
    }

    override fun openHlsUrl(hlsPlaylistUrl: String) {
        exoPlayerController.openHlsUrl(hlsPlaylistUrl)
    }

    override fun openUrlList(urlList: List<String>) {
        exoPlayerController.openUrlList(urlList)
    }

    override fun openMerged(formatInfo: MediaItemFormatInfo, hlsPlaylistUrl: String) {
        exoPlayerController.openMerged(formatInfo, hlsPlaylistUrl)
    }

    override fun openMerged(dashManifest: InputStream, hlsPlaylistUrl: String) {
        exoPlayerController.openMerged(dashManifest, hlsPlaylistUrl)
    }

    override val positionMsValue: Long get() = exoPlayerController.positionMsValue

    override fun updatePositionMs(positionMs: Long) {
        exoPlayerController.updatePositionMs(positionMs)
    }

    override fun updateResumePositionMs(positionMs: Long) {
        exoPlayerController.updateResumePositionMs(positionMs)
    }

    override fun isRewindRefused(positionMs: Long): Boolean = (exoPlayerControllerBacking != null) && exoPlayerController.isRewindRefused(positionMs)

    override val bufferedPositionMs: Long get() = exoPlayerController.bufferedPositionMs

    override val durationMsValue: Long get() {
        var durationMs = exoPlayerController.durationMsValue

        val liveDurationMs: Long = if (videoProp != null) requireNotNull(videoProp).liveDurationMs else 0L

        if (durationMs > Video.MAX_LIVE_DURATION_MS && liveDurationMs != 0L) {
            durationMs = liveDurationMs
        }

        return durationMs
    }

    override fun updatePlayWhenReady(play: Boolean) {
        exoPlayerController.updatePlayWhenReady(play)
    }

    override val playWhenReady: Boolean get() = exoPlayerController.playWhenReady

    override fun nextFrame() {
        exoPlayerController.nextFrame()
    }

    override fun isPlaying(): Boolean = exoPlayerController.isPlaying()

    override fun isLoading(): Boolean = exoPlayerController.isLoading()

    override val videoFormats: List<FormatItem> get() = exoPlayerController.videoFormats

    override fun hasHiddenHdrFormats(): Boolean = exoPlayerController.hasHiddenHdrFormats()

    override val audioFormats: List<FormatItem> get() = exoPlayerController.audioFormats

    override val subtitleFormats: List<FormatItem> get() = exoPlayerController.subtitleFormats

    override fun applyFormat(formatItem: FormatItem) {
        // No video track (audio only): its last frame doesn't stay on the screen
        if (formatItem.type == FormatItem.TYPE_VIDEO) {
            updateSurfaceVisible(!formatItem.isDefault)
        }

        // Android 4.4 fix for format selection dialog (player destroyed when dialog is focused)
        exoPlayerController.selectFormat(formatItem)
    }

    override fun selectVideoByPolicy() {
        updateSurfaceVisible(true)
        exoPlayerController.selectVideoByPolicy()
    }

    override fun selectAudioByPolicy() {
        exoPlayerController.selectAudioByPolicy()
    }

    override val videoFormatValue: FormatItem? get() = exoPlayerController.videoFormatValue

    override val audioFormat: FormatItem? get() = exoPlayerController.audioFormat

    override val subtitleFormat: FormatItem? get() = exoPlayerController.subtitleFormat

    override fun isEngineInitialized(): Boolean = player != null

    override fun blockEngine(block: Boolean) {
        isEngineBlocked = block
    }

    override fun isEngineBlocked(): Boolean = isEngineBlocked

    override fun containsMedia(): Boolean = exoPlayerController.containsMedia()

    override val speedValue: Float get() = exoPlayerController.speedValue

    override fun updateSpeed(speed: Float) {
        exoPlayerController.updateSpeed(speed)
        // NOTE: Real speed isn't changed immediately, so use supplied speed data
        setButtonState(com.campsite1191.cove.R.id.action_video_speed, if (speed != 1.0f) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
    }

    override val pitchValue: Float get() = exoPlayerController.pitchValue

    override fun updatePitch(pitch: Float) {
        exoPlayerController.updatePitch(pitch)
    }

    override val volumeValue: Float get() = exoPlayerController.volumeValue

    override fun updateVolume(volume: Float) {
        exoPlayerController.updateVolume(volume)
    }

    override fun updateMuteRanges(ranges: List<Range>?) {
        exoPlayerController.updateMuteRanges(ranges)
    }

    override fun updateSecondSubtitles(subtitle: Subtitle?) {
        exoPlayerController.updateSecondSubtitles(subtitle)
    }

    override fun resizeMode(): Int = resize

    override fun updateResizeMode(mode: Int) {
        updateResize(mode)
    }

    override fun updateZoomPercents(percents: Int) {
        updateZoom(percents)
    }

    override fun updateAspectRatio(ratio: Float) {
        updateAspect(ratio)
    }

    override fun updateRotationAngle(angle: Int) {
        updateRotation(angle)
    }

    override fun updateVideoFlipEnabled(enabled: Boolean) {
        updateFlipEnabled(enabled)
    }

    override fun updateVideoGravity(gravity: Int) {
        updateGravity(gravity)
    }

    // End Engine Events

    override fun onDestroy() {
        super.onDestroy()

        Log.d(TAG, "Destroying PlaybackController...")

        // Fix situations when engine didn't properly destroyed.
        // E.g. after closing dialogs.
        releasePlayer()

        if (playbackPresenter.view === this) {
            playbackPresenter.onViewDestroyed()
        }
    }

    override val videoProp: Video? get() {
        if (!(exoPlayerControllerBacking != null)) {
            return null
        }

        return exoPlayerController.videoProp
    }

    override fun finish() {
        val action = finishAction
        if (action != null) {
            action()
        } else {
            leanbackActivity?.finish()
        }
    }

    /**
     * Force finish (PIP etc)
     */
    override fun finishReally() {
        val action = finishAction
        if (action != null) {
            action()
        } else {
            leanbackActivity?.finishReally()
        }
    }

    override fun isOverlayShown(): Boolean = isControlsOverlayVisible()

    override fun isSuggestionsShown(): Boolean = isControlsOverlayVisible() && playerRowIndex != 0

    override fun isControlsShown(): Boolean = isControlsOverlayVisible() && playerRowIndex == 0

    override fun isSeekUiShown(): Boolean = isControlsShown() && playerGlue != null && requireNotNull(playerGlue).isSeekUiShown()

    override fun showControlsOverlay(runAnimation: Boolean) {
        super.showControlsOverlay(isUIAnimationsEnabled)
        updateCards(true)
        updateCornerClocks()

        // Do throttle. Called so many times. Rely on boxing because initial state is unknown.
        if (isControlsShownPreviously != null && requireNotNull(isControlsShownPreviously)) {
            return
        }

        updatePlayerBackground()

        playerGlue?.updateControlsVisibility(true)

        playbackPresenter.onControlsShown(true)

        isControlsShownPreviously = true
    }

    override fun hideControlsOverlay(runAnimation: Boolean) {
        super.hideControlsOverlay(isUIAnimationsEnabled)
        updateCards(false)
        updateCornerClocks()

        // Do throttle. Called so many times. Rely on boxing because initial state is unknown.
        if (isControlsShownPreviously != null && !requireNotNull(isControlsShownPreviously)) {
            return
        }

        playerGlue?.updateControlsVisibility(false)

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
            updatePlayerRowIndex(1)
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

        updatePlayerRowIndex(0)
    }

    override fun getButtonState(buttonId: Int): Int {
        if (playerGlue == null) {
            return -1
        }

        return requireNotNull(playerGlue).getButtonState(buttonId)
    }

    override fun setButtonState(buttonId: Int, buttonState: Int) {
        playerGlue?.setButtonState(buttonId, buttonState)
    }

    override fun updateChannelIcons(iconUrls: List<String>?) {
        playerGlue?.updateChannelIcons(iconUrls)
    }

    override fun applySeekPreviewTitle(title: String?) {
        playerGlue?.applySeekPreviewTitle(title) // seeking ui
        // NOTE: setBody re-renders ui on change
        // mPlayerGlue.setBody(title); // full ui
    }

    override fun updateNextTitle(nextVideo: Video?) {
        playerGlue?.updateNextTitle(createNextTitle(nextVideo))
    }

    override fun showSubtitles(show: Boolean) {
        createSubtitleManager()
        subtitleManager?.show(show)
    }

    override fun updateSuggestions(group: VideoGroup) {
        // The Cove skin draws the suggestions in Compose (see ComposePlaybackController)
    }

    override fun removeSuggestions(group: VideoGroup) {
        // NOP
    }

    override fun getSuggestionsIndex(group: VideoGroup): Int = -1

    override fun getSuggestionsByIndex(rowIndex: Int): VideoGroup? = null

    override fun focusSuggestedItem(index: Int) {
        // NOP
    }

    override fun focusSuggestedItem(video: Video) {
        // NOP
    }

    override fun resetSuggestedPosition() {
        updatePlayerRowIndex(0)
    }

    override fun clearSuggestions() {
        // NOP
    }

    override fun isSuggestionsEmpty(): Boolean = true

    /* End PlayerController */

    private val leanbackActivity: CoveHostActivity? get() = activity as CoveHostActivity?

    /** Set by the Compose destination: finishing the screen pops the playback route instead of the activity. */
    var finishAction: (() -> Unit)? = null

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
        updateChatReceiver(null)
        updateSeekBarSegments(null)
        applySeekPreviewTitle(null)

        // A teaser kept while it's picked (see InfoCardView#setItem) isn't the next video's
        infoCard?.exit()
    }

    override fun isEmbed(): Boolean = false

    override fun isEmbedMuted(): Boolean = false

    /**
     * PIP mode fix
     */
    private fun showHideWidgets(show: Boolean) {
        val root = view

        if (root != null) {
            val overlay: View? = root.findViewById(R.id.player_overlay_wrapper)

            if (overlay != null) {
                overlay.setVisibility(if (show) View.VISIBLE else View.GONE)
            }

            val liveChat: View? = root.findViewById(R.id.live_chat_wrapper)

            if (liveChat != null) {
                liveChat.setVisibility(if (show) View.VISIBLE else View.GONE)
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
        val hideUiSeeking = !show && playerGlue != null && requireNotNull(playerGlue).isSeeking()
        return showUiInPip || hideUiSeeking
    }

    private val playerData: PlayerData get() = playerDataValue

    private val playerTweaksData: PlayerTweaksData get() = playerTweaksDataValue
}
