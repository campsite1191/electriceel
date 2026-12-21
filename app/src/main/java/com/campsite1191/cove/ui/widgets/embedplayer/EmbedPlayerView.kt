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
import com.campsite1191.cove.media.mediaserviceinterfaces.data.EndScreenItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.InfoCardItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.VideoGroup
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.ChatReceiver
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.SeekBarSegment
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.PlaybackPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.views.PlaybackView
import com.campsite1191.cove.smartyoutubetv2.common.app.views.ViewManager
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.controller.ExoPlayerController
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other.CensoredWords.Range
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other.PlayerFactory
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.renderer.TvRenderersFactory
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.FormatItem
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.RestoreTrackSelector
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils
import java.io.InputStream
import kotlin.math.abs

/**
 * https://chatgpt.com/c/6806b729-1ab0-8010-94f0-56f6b71cdbfb
 */
class EmbedPlayerView : PlayerView, PlaybackView {
    private var exoPlayer: ExoPlayer? = null
    private var playerInitializer: PlayerFactory? = null
    private var exoPlayerController: ExoPlayerController? = null
    private var playbackPresenter: PlaybackPresenter? = null
    private var videoItem: Video? = null
    private var isMuted = false
    private val showViewRunnable = Runnable { showView() }
    private val stopPlaybackRunnable = Runnable { finish() }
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
    fun setFadeIn(durationMs: Long, @Nullable interpolator: TimeInterpolator?) {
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

    override fun setChannelIcons(iconUrls: List<String>?) {}

    override fun setSeekPreviewTitle(title: String?) {}

    override fun setNextTitle(nextVideo: Video?) {}

    override fun showSubtitles(show: Boolean) {}

    override fun loadStoryboard() {}

    override fun setTitle(title: String?) {}

    override fun showProgressBar(show: Boolean) {}

    override fun setSeekBarSegments(segments: List<SeekBarSegment>?) {}

    override fun setEndScreen(items: List<EndScreenItem>?) {
        // A card's preview: no end screen
    }

    override fun setInfoCard(item: InfoCardItem?) {
        // A card's preview: no info cards
    }

    override fun isInfoCardShown(): Boolean = false

    override fun updateEndingTime() {}

    override fun setCornerClocksAutoHide(autoHide: Boolean) {
        // A card's preview: no corner clocks
    }

    override fun setChatReceiver(chatReceiver: ChatReceiver?) {}

    override fun setVideo(item: Video?) {
        videoItem = item

        exoPlayerController?.setVideo(item)
    }

    override fun getVideo(): Video? = videoItem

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
        exoPlayerController!!.openSabr(formatInfo)
    }

    override fun refreshSabr(formatInfo: MediaItemFormatInfo): Boolean {
        return exoPlayerController != null && exoPlayerController!!.refreshSabr(formatInfo)
    }

    override fun openDash(formatInfo: MediaItemFormatInfo) {
        exoPlayerController!!.openDash(formatInfo)
    }

    override fun openDash(dashManifest: InputStream) {
        exoPlayerController!!.openDash(dashManifest)
    }

    override fun openDashUrl(dashManifestUrl: String) {
        exoPlayerController!!.openDashUrl(dashManifestUrl)
    }

    override fun openHlsUrl(hlsPlaylistUrl: String) {
        exoPlayerController!!.openHlsUrl(hlsPlaylistUrl)
    }

    override fun openUrlList(urlList: List<String>) {
        exoPlayerController!!.openUrlList(urlList)
    }

    override fun openMerged(formatInfo: MediaItemFormatInfo, hlsPlaylistUrl: String) {
        exoPlayerController!!.openMerged(formatInfo, hlsPlaylistUrl)
    }

    override fun openMerged(dashManifest: InputStream, hlsPlaylistUrl: String) {
        exoPlayerController!!.openMerged(dashManifest, hlsPlaylistUrl)
    }

    override fun getPositionMs(): Long = exoPlayerController!!.getPositionMs()

    override fun setPositionMs(positionMs: Long) {
        exoPlayerController!!.setPositionMs(positionMs)
    }

    override fun setResumePositionMs(positionMs: Long) {
        exoPlayerController!!.setResumePositionMs(positionMs)
    }

    override fun isRewindRefused(positionMs: Long): Boolean {
        return exoPlayerController != null && exoPlayerController!!.isRewindRefused(positionMs)
    }

    override fun getBufferedPositionMs(): Long = exoPlayerController!!.getBufferedPositionMs()

    override fun getDurationMs(): Long {
        var durationMs = exoPlayerController!!.getDurationMs()

        val liveDurationMs = videoItem?.getLiveDurationMs() ?: 0L

        if (durationMs > Video.MAX_LIVE_DURATION_MS && liveDurationMs != 0L) {
            durationMs = liveDurationMs
        }

        return durationMs
    }

    override fun setPlayWhenReady(play: Boolean) {
        exoPlayerController!!.setPlayWhenReady(play)
    }

    override fun getPlayWhenReady(): Boolean = exoPlayerController!!.getPlayWhenReady()

    override fun nextFrame() {
        // NOP: previews don't step frames
    }

    override fun isPlaying(): Boolean = exoPlayerController!!.isPlaying()

    override fun isLoading(): Boolean = exoPlayerController!!.isLoading()

    override fun getVideoFormats(): List<FormatItem> = exoPlayerController!!.getVideoFormats()

    override fun hasHiddenHdrFormats(): Boolean {
        // Made with the player (see initPlayer)
        return exoPlayerController != null && exoPlayerController!!.hasHiddenHdrFormats()
    }

    override fun getAudioFormats(): List<FormatItem> = exoPlayerController!!.getAudioFormats()

    override fun getSubtitleFormats(): List<FormatItem> = exoPlayerController!!.getSubtitleFormats()

    override fun setFormat(option: FormatItem) {
        // NOP. Use internal selection
    }

    override fun selectVideoByPolicy() {
        exoPlayerController?.selectVideoByPolicy()
    }

    override fun selectAudioByPolicy() {
        exoPlayerController?.selectAudioByPolicy()
    }

    override fun getVideoFormat(): FormatItem? = exoPlayerController!!.getVideoFormat()

    override fun getAudioFormat(): FormatItem? = exoPlayerController!!.getAudioFormat()

    override fun getSubtitleFormat(): FormatItem? = exoPlayerController!!.getSubtitleFormat()

    override fun isEngineInitialized(): Boolean = exoPlayer != null

    override fun restartEngine() {}

    override fun reloadPlayback() {}

    override fun blockEngine(block: Boolean) {}

    override fun isEngineBlocked(): Boolean = false

    override fun containsMedia(): Boolean {
        return exoPlayerController?.containsMedia() ?: false
    }

    override fun setSpeed(speed: Float) {
        exoPlayerController?.setSpeed(speed)
    }

    override fun getSpeed(): Float {
        return exoPlayerController?.getSpeed() ?: 1f
    }

    override fun setPitch(pitch: Float) {
        exoPlayerController?.setPitch(pitch)
    }

    override fun getPitch(): Float {
        return exoPlayerController?.getPitch() ?: 1f
    }

    override fun setVolume(volume: Float) {
        if (!isMuted && exoPlayerController != null) {
            exoPlayerController!!.setVolume(volume)
        }
    }

    override fun getVolume(): Float {
        return exoPlayerController?.getVolume() ?: 1f
    }

    override fun setMuteRanges(ranges: List<Range>?) {
        exoPlayerController?.setMuteRanges(ranges)
    }

    override fun setSecondSubtitles(subtitle: Subtitle?) {
        exoPlayerController?.setSecondSubtitles(subtitle)
    }

    override fun setZoomPercents(percents: Int) {}

    override fun getResizeMode(): Int = super.getResizeMode()

    override fun setAspectRatio(ratio: Float) {}

    override fun setRotationAngle(angle: Int) {}

    override fun setVideoFlipEnabled(enabled: Boolean) {}

    override fun setVideoGravity(gravity: Int) {}

    @Suppress("deprecation")
    protected fun finalize() {
        finish()
    }

    fun setQuality(quality: Int) {
        previewQuality = quality
    }

    fun openVideo(videoId: String) {
        openVideo(Video.from(videoId))
    }

    fun openVideo(@Nullable video: Video?) {
        if (video == null) {
            return
        }

        val presenter = playbackPresenter ?: PlaybackPresenter.instance(context).also { playbackPresenter = it }

        if (canOpen(context)) {
            initPlayer()
            createPlayerObjects()
            presenter.onNewVideo(video)
            percentWatched = video.percentWatched
        }
    }

    private fun initPlayer() {
        if (isEngineInitialized()) {
            playbackPresenter!!.view = this
            return
        }

        playerInitializer = PlayerFactory(context)
        playbackPresenter!!.view = this
        val controller = ExoPlayerController(context, playbackPresenter!!)
        exoPlayerController = controller
        controller.setEmbed(true)
        controller.setOnVideoLoaded { onVideoLoaded() }
        playbackPresenter!!.onViewInitialized() // init all controllers

        setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_ZOOM) // Fix unfilled borders
    }

    private fun createPlayerObjects() {
        if (isEngineInitialized()) {
            setPlayer(exoPlayer)
            return
        }

        // Use default or pass your bandwidthMeter here: bandwidthMeter = new DefaultBandwidthMeter.Builder(getContext()).build()
        val trackSelector: DefaultTrackSelector = RestoreTrackSelector(context)
        exoPlayerController!!.setTrackSelector(trackSelector)

        val renderersFactory = TvRenderersFactory(context)
        val player = playerInitializer!!.createPlayer(context, renderersFactory, trackSelector)
        exoPlayer = player
        player.setPlayWhenReady(true)
        //mPlayer.setRepeatMode(Player.REPEAT_MODE_ONE);

        exoPlayerController!!.setPlayer(player)
        // Its frames as counted: a tunneled decoder that doesn't report each one isn't a frozen picture (see isRenderedCountKnown)
        exoPlayerController!!.setVideoRenderer(renderersFactory.getVideoRenderer())
        exoPlayerController!!.selectFormat(
            if (previewQuality == QUALITY_LOW) FormatItem.VIDEO_SUB_SD_AVC_30 else FormatItem.VIDEO_SD_AVC_30
        )
        // Don't use subs! Not efficient. High cpu load. Cause input lags.
        exoPlayerController!!.selectFormat(FormatItem.SUBTITLE_NONE)
        if (isMuted) {
            exoPlayerController!!.setVolume(0f)
        }

        setPlayer(player)

        playbackPresenter!!.onEngineInitialized() // start playback
    }

    private fun destroyPlayerObjects() {
        if (isEngineInitialized()) {
            Utils.removeCallbacks(showViewRunnable)
            Utils.removeCallbacks(stopPlaybackRunnable)
            // Don't replace main player!
            val presenter = playbackPresenter!!
            if (presenter.view == null || presenter.view === this) {
                presenter.onEngineReleased()
            }
            playerInitializer!!.release()
            exoPlayerController!!.setOnVideoLoaded(null)
            // Fix access calls when player isn't initialized
            exoPlayerController!!.release()
            exoPlayer = null
            setPlayer(null)
            hideView()
            syncPositionIfNeeded()
        }
    }

    private fun syncPositionIfNeeded() {
        val video = videoItem ?: return

        if (!isMuted && isPositionChanged()) {
            val presenter: BasePresenter<*>? = ViewManager.instance(context).topPresenter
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

    fun setMute(mute: Boolean) {
        isMuted = mute

        exoPlayerController?.setVolume(if (mute) 0f else 1f)
    }

    companion object {
        @JvmStatic
        fun canOpen(context: Context): Boolean {
            val presenter = PlaybackPresenter.instance(context)
            val view = presenter.view
            // Fix Android TV 12 playing on Home (top view check)
            return view == null || view is EmbedPlayerView ||
                (!presenter.isEngineInitialized() && ViewManager.instance(context).topView != PlaybackView::class.java)
        }

        const val QUALITY_LOW = 0
        const val QUALITY_NORMAL = 1
    }
}
