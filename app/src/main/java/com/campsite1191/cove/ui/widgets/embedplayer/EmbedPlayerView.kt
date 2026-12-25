package com.campsite1191.cove.ui.widgets.embedplayer

import android.animation.TimeInterpolator
import android.content.Context
import android.util.AttributeSet
import androidx.annotation.Nullable
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.extractor.text.Subtitle
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.campsite1191.cove.di.PlaybackEntryPoint
import com.campsite1191.cove.di.ViewManagerEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.EndScreenItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.InfoCardItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.playback.exoplayer.controller.ExoPlayerController
import com.campsite1191.cove.playback.exoplayer.other.CensoredWords.Range
import com.campsite1191.cove.playback.exoplayer.other.PlayerFactory
import com.campsite1191.cove.playback.exoplayer.renderer.TvRenderersFactory
import com.campsite1191.cove.playback.exoplayer.selector.FormatItem
import com.campsite1191.cove.playback.exoplayer.selector.RestoreTrackSelector
import com.campsite1191.cove.playback.models.ui.ChatReceiver
import com.campsite1191.cove.playback.models.ui.SeekBarSegment
import com.campsite1191.cove.presenter.PlaybackPresenter
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.view.PlaybackView
import java.io.InputStream
import kotlin.math.abs

/**
 * https://chatgpt.com/c/6806b729-1ab0-8010-94f0-56f6b71cdbfb
 */
class EmbedPlayerView :
    PlayerView,
    PlaybackView {
    private var exoPlayer: ExoPlayer? = null
    private var playerInitializer: PlayerFactory? = null
    private var exoPlayerController: ExoPlayerController? = null
    private var playbackPresenter: PlaybackPresenter? = null
    private var videoItem: Video? = null
    private var isMuted = false
    private val showViewRunnable: Runnable = { showView() }
    private val stopPlaybackRunnable: Runnable = { finish() }
    private var previewQuality = 0
    private var percentWatched = 0f
    private var fadeInMs = 0L
    private var fadeInInterpolator: TimeInterpolator? = null

    constructor(context: Context) : super(context) {
        hideView()
    }

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs) {
        hideView()
    }

    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr) {
        hideView()
    }

    private fun hideView() {
        animate().cancel()
        alpha = 0f
    }

    private fun showView() {
        if (fadeInMs > 0) {
            animate().alpha(1f).setDuration(fadeInMs).setInterpolator(fadeInInterpolator)
        } else {
            alpha = 1f
        }
    }

    /**
     * The preview fades in when it shows (see onVideoLoaded), not at once
     */
    fun setFadeIn(durationMs: Long, interpolator: TimeInterpolator?) {
        fadeInMs = durationMs
        fadeInInterpolator = interpolator
    }

    /**
     * Fades the preview out and keeps it from showing while it's being stopped
     */
    fun fadeOut(durationMs: Long) {
        Utils.removeCallbacks(showViewRunnable)
        animate().alpha(0f).setDuration(durationMs)
    }

    override fun updateSuggestions(group: VideoGroup) {}

    override fun removeSuggestions(group: VideoGroup) {}

    override fun getSuggestionsIndex(group: VideoGroup): Int = 0

    override fun getSuggestionsByIndex(index: Int): VideoGroup? = null

    override fun focusSuggestedItem(index: Int) {}

    override fun focusSuggestedItem(video: Video) {}

    override fun resetSuggestedPosition() {}

    override fun isSuggestionsEmpty(): Boolean = false

    override fun clearSuggestions() {}

    override fun showOverlay(show: Boolean) {}

    override fun isOverlayShown(): Boolean = false

    override fun showSuggestions(show: Boolean) {}

    override fun isSuggestionsShown(): Boolean = false

    override fun showControls(show: Boolean) {}

    override fun isControlsShown(): Boolean = false

    override fun getButtonState(buttonId: Int): Int = -1

    override fun setButtonState(buttonId: Int, buttonState: Int) {}

    override fun updateChannelIcons(iconUrls: List<String>?) {}

    override fun applySeekPreviewTitle(title: String?) {}

    override fun updateNextTitle(nextVideo: Video?) {}

    override fun showSubtitles(show: Boolean) {}

    override fun loadStoryboard() {}

    override fun updateTitle(title: String?) {}

    override fun showProgressBar(show: Boolean) {}

    override fun updateSeekBarSegments(segments: List<SeekBarSegment>?) {}

    override fun updateEndScreen(items: List<EndScreenItem>?) {
        // A card's preview: no end screen
    }

    override fun updateInfoCard(item: InfoCardItem?) {
        // A card's preview: no info cards
    }

    override fun isInfoCardShown(): Boolean = false

    override fun updateEndingTime() {}

    override fun updateCornerClocksAutoHide(autoHide: Boolean) {
        // A card's preview: no corner clocks
    }

    override fun updateChatReceiver(chatReceiver: ChatReceiver?) {}

    override fun updateVideo(item: Video?) {
        videoItem = item

        exoPlayerController?.updateVideo(item)
    }

    override val videoProp: Video? get() = videoItem

    override fun finish() {
        destroyPlayerObjects()
    }

    override fun finishReally() {
        finish()
    }

    override fun showBackground(url: String?) {}

    override fun showBackgroundColor(colorResId: Int) {}

    override fun resetPlayerState() {}

    override fun isEmbed(): Boolean = true

    override fun isEmbedMuted(): Boolean = isMuted

    override fun openSabr(formatInfo: MediaItemFormatInfo) {
        requireNotNull(exoPlayerController).openSabr(formatInfo)
    }

    override fun refreshSabr(formatInfo: MediaItemFormatInfo): Boolean = exoPlayerController != null && requireNotNull(exoPlayerController).refreshSabr(formatInfo)

    override fun openDash(formatInfo: MediaItemFormatInfo) {
        requireNotNull(exoPlayerController).openDash(formatInfo)
    }

    override fun openDash(dashManifest: InputStream) {
        requireNotNull(exoPlayerController).openDash(dashManifest)
    }

    override fun openDashUrl(dashManifestUrl: String) {
        requireNotNull(exoPlayerController).openDashUrl(dashManifestUrl)
    }

    override fun openHlsUrl(hlsPlaylistUrl: String) {
        requireNotNull(exoPlayerController).openHlsUrl(hlsPlaylistUrl)
    }

    override fun openUrlList(urlList: List<String>) {
        requireNotNull(exoPlayerController).openUrlList(urlList)
    }

    override fun openMerged(formatInfo: MediaItemFormatInfo, hlsPlaylistUrl: String) {
        requireNotNull(exoPlayerController).openMerged(formatInfo, hlsPlaylistUrl)
    }

    override fun openMerged(dashManifest: InputStream, hlsPlaylistUrl: String) {
        requireNotNull(exoPlayerController).openMerged(dashManifest, hlsPlaylistUrl)
    }

    override val positionMsValue: Long get() = requireNotNull(exoPlayerController).positionMsValue

    override fun updatePositionMs(positionMs: Long) {
        requireNotNull(exoPlayerController).updatePositionMs(positionMs)
    }

    override fun updateResumePositionMs(positionMs: Long) {
        requireNotNull(exoPlayerController).updateResumePositionMs(positionMs)
    }

    override fun isRewindRefused(positionMs: Long): Boolean = exoPlayerController != null && requireNotNull(exoPlayerController).isRewindRefused(positionMs)

    override val bufferedPositionMs: Long get() = requireNotNull(exoPlayerController).bufferedPositionMs

    override val durationMsValue: Long get() {
        var durationMs = requireNotNull(exoPlayerController).durationMsValue

        val liveDurationMs = videoItem?.liveDurationMs ?: 0L

        if (durationMs > Video.MAX_LIVE_DURATION_MS && liveDurationMs != 0L) {
            durationMs = liveDurationMs
        }

        return durationMs
    }

    override fun updatePlayWhenReady(play: Boolean) {
        requireNotNull(exoPlayerController).updatePlayWhenReady(play)
    }

    override val playWhenReady: Boolean get() = requireNotNull(exoPlayerController).playWhenReady

    override fun nextFrame() {
        // NOP: previews don't step frames
    }

    override fun isPlaying(): Boolean = requireNotNull(exoPlayerController).isPlaying()

    override fun isLoading(): Boolean = requireNotNull(exoPlayerController).isLoading()

    override val videoFormats: List<FormatItem> get() = requireNotNull(exoPlayerController).videoFormats

    override fun hasHiddenHdrFormats(): Boolean {
        // Made with the player (see initPlayer)
        return exoPlayerController != null && requireNotNull(exoPlayerController).hasHiddenHdrFormats()
    }

    override val audioFormats: List<FormatItem> get() = requireNotNull(exoPlayerController).audioFormats

    override val subtitleFormats: List<FormatItem> get() = requireNotNull(exoPlayerController).subtitleFormats

    override fun applyFormat(option: FormatItem) {
        // NOP. Use internal selection
    }

    override fun selectVideoByPolicy() {
        exoPlayerController?.selectVideoByPolicy()
    }

    override fun selectAudioByPolicy() {
        exoPlayerController?.selectAudioByPolicy()
    }

    override val videoFormatValue: FormatItem? get() = requireNotNull(exoPlayerController).videoFormatValue

    override val audioFormat: FormatItem? get() = requireNotNull(exoPlayerController).audioFormat

    override val subtitleFormat: FormatItem? get() = requireNotNull(exoPlayerController).subtitleFormat

    override fun isEngineInitialized(): Boolean = exoPlayer != null

    override fun restartEngine() {}

    override fun reloadPlayback() {}

    override fun blockEngine(block: Boolean) {}

    override fun isEngineBlocked(): Boolean = false

    override fun containsMedia(): Boolean = exoPlayerController?.containsMedia() ?: false

    override fun updateSpeed(speed: Float) {
        exoPlayerController?.updateSpeed(speed)
    }

    override val speedValue: Float get() = exoPlayerController?.speedValue ?: 1f

    override fun updatePitch(pitch: Float) {
        exoPlayerController?.updatePitch(pitch)
    }

    override val pitchValue: Float get() = exoPlayerController?.pitchValue ?: 1f

    override fun updateVolume(volume: Float) {
        if (!isMuted && exoPlayerController != null) {
            requireNotNull(exoPlayerController).updateVolume(volume)
        }
    }

    override val volumeValue: Float get() = exoPlayerController?.volumeValue ?: 1f

    override fun updateMuteRanges(ranges: List<Range>?) {
        exoPlayerController?.updateMuteRanges(ranges)
    }

    override fun updateSecondSubtitles(subtitle: Subtitle?) {
        exoPlayerController?.updateSecondSubtitles(subtitle)
    }

    override fun updateZoomPercents(percents: Int) {}

    override fun resizeMode(): Int = super.getResizeMode()


    override fun updateResizeMode(mode: Int) {
        super.setResizeMode(mode)
    }

    override fun updateAspectRatio(ratio: Float) {}

    override fun updateRotationAngle(angle: Int) {}

    override fun updateVideoFlipEnabled(enabled: Boolean) {}

    override fun updateVideoGravity(gravity: Int) {}

    @Suppress("deprecation")
    protected fun finalize() {
        finish()
    }

    fun updateQuality(quality: Int) {
        previewQuality = quality
    }

    fun openVideo(videoId: String) {
        openVideo(Video.from(videoId))
    }

    fun openVideo(video: Video?) {
        if (video == null) {
            return
        }

        val presenter = playbackPresenter ?: PlaybackEntryPoint.from(context).also { playbackPresenter = it }

        if (canOpen(context)) {
            initPlayer()
            createPlayerObjects()
            presenter.onNewVideo(video)
            percentWatched = video.percentWatched
        }
    }

    private fun initPlayer() {
        if (isEngineInitialized()) {
            requireNotNull(playbackPresenter).view = this
            return
        }

        playerInitializer = PlayerFactory(context)
        requireNotNull(playbackPresenter).view = this
        val controller = ExoPlayerController(context, requireNotNull(playbackPresenter))
        exoPlayerController = controller
        controller.updateEmbed(true)
        controller.updateOnVideoLoaded { onVideoLoaded() }
        requireNotNull(playbackPresenter).onViewInitialized() // init all controllers

        updateResizeMode(AspectRatioFrameLayout.RESIZE_MODE_ZOOM) // Fix unfilled borders
    }

    private fun createPlayerObjects() {
        if (isEngineInitialized()) {
            setPlayer(exoPlayer)
            return
        }

        // Use default or pass your bandwidthMeter here: bandwidthMeter = new DefaultBandwidthMeter.Builder(getContext()).build()
        val trackSelector: DefaultTrackSelector = RestoreTrackSelector(context)
        requireNotNull(exoPlayerController).updateTrackSelector(trackSelector)

        val renderersFactory = TvRenderersFactory(context)
        val player = requireNotNull(playerInitializer).createPlayer(context, renderersFactory, trackSelector)
        exoPlayer = player
        player.setPlayWhenReady(true)
        // mPlayer.setRepeatMode(Player.REPEAT_MODE_ONE);

        requireNotNull(exoPlayerController).updatePlayer(player)
        // Its frames as counted: a tunneled decoder that doesn't report each one isn't a frozen picture (see isRenderedCountKnown)
        requireNotNull(exoPlayerController).updateVideoRenderer(renderersFactory.videoRendererProp)
        requireNotNull(exoPlayerController).selectFormat(
            if (previewQuality == QUALITY_LOW) FormatItem.VIDEO_SUB_SD_AVC_30 else FormatItem.VIDEO_SD_AVC_30
        )
        // Don't use subs! Not efficient. High cpu load. Cause input lags.
        requireNotNull(exoPlayerController).selectFormat(FormatItem.SUBTITLE_NONE)
        if (isMuted) {
            requireNotNull(exoPlayerController).updateVolume(0f)
        }

        setPlayer(player)

        requireNotNull(playbackPresenter).onEngineInitialized() // start playback
    }

    private fun destroyPlayerObjects() {
        if (isEngineInitialized()) {
            Utils.removeCallbacks(showViewRunnable)
            Utils.removeCallbacks(stopPlaybackRunnable)
            // Don't replace main player!
            val presenter = requireNotNull(playbackPresenter)
            if (presenter.view == null || presenter.view === this) {
                presenter.onEngineReleased()
            }
            requireNotNull(playerInitializer).release()
            requireNotNull(exoPlayerController).updateOnVideoLoaded(null)
            // Fix access calls when player isn't initialized
            requireNotNull(exoPlayerController).release()
            exoPlayer = null
            setPlayer(null)
            hideView()
            syncPositionIfNeeded()
        }
    }

    private fun syncPositionIfNeeded() {
        val video = videoItem ?: return

        if (!isMuted && isPositionChanged()) {
            val presenter: BasePresenter<*>? = ViewManagerEntryPoint.from(context).topPresenter
            if (presenter != null) {
                presenter.syncItem(video)
            }
        }
    }

    private fun isPositionChanged(): Boolean {
        val video = videoItem ?: return false
        return abs(percentWatched - video.percentWatched) > 20
    }

    private fun onVideoLoaded() {
        // Fix the screen becomes black for a moment
        Utils.postDelayed(showViewRunnable, 1_000)
        if (isMuted) { // Save bandwidth if the previews are muted
            Utils.postDelayed(stopPlaybackRunnable, 5 * 60 * 1_000L)
        }
    }

    fun updateMute(mute: Boolean) {
        isMuted = mute

        exoPlayerController?.updateVolume(if (mute) 0f else 1f)
    }

    companion object {
        fun canOpen(context: Context): Boolean {
            val presenter = PlaybackEntryPoint.from(context)
            val view = presenter.view
            // Fix Android TV 12 playing on Home (top view check)
            return view == null || view is EmbedPlayerView ||
                (!presenter.isEngineInitialized() && ViewManagerEntryPoint.from(context).topView != PlaybackView::class.java)
        }

        const val QUALITY_LOW = 0
        const val QUALITY_NORMAL = 1
    }
}
