package com.campsite1191.cove.ui.components

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultAllocator
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.extractor.text.Subtitle
import com.campsite1191.cove.media.mediaserviceinterfaces.data.EndScreenItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.playback.exoplayer.controller.ExoPlayerController
import com.campsite1191.cove.playback.exoplayer.other.CensoredWords.Range
import com.campsite1191.cove.playback.exoplayer.renderer.TvRenderersFactory
import com.campsite1191.cove.playback.exoplayer.selector.FormatItem
import com.campsite1191.cove.playback.exoplayer.selector.RestoreTrackSelector
import com.campsite1191.cove.playback.models.ui.ChatReceiver
import com.campsite1191.cove.playback.models.ui.SeekBarSegment
import com.campsite1191.cove.presenter.PlaybackPresenter
import com.campsite1191.cove.view.PlaybackView
import com.campsite1191.cove.view.ViewManager
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Pooled single-instance preview player for focused [VideoCard] tiles.
 * Replaces per-card [EmbedPlayerView] allocations with one lazily created [ExoPlayer],
 * a 12 MB / 2.5–6s [DefaultLoadControl], conditional audio focus, and a 15s idle teardown.
 */
@Singleton
class CardPreviewController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val playbackPresenterLazy: dagger.Lazy<PlaybackPresenter>,
    private val viewManagerLazy: dagger.Lazy<ViewManager>
) : PlaybackView {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _activePlayer = MutableStateFlow<ExoPlayer?>(null)
    val activePlayer: StateFlow<ExoPlayer?> = _activePlayer.asStateFlow()

    private val _activeVideoId = MutableStateFlow<String?>(null)
    val activeVideoId: StateFlow<String?> = _activeVideoId.asStateFlow()

    private var exoPlayer: ExoPlayer? = null
    private var exoPlayerController: ExoPlayerController? = null
    private var videoItem: Video? = null
    private var isMuted = true
    private var percentWatched = 0f
    private var idleReleaseJob: Job? = null
    private var mutedTimeoutJob: Job? = null

    fun canOpen(): Boolean {
        val presenter = playbackPresenterLazy.get()
        val view = presenter.view
        return view == null || view === this ||
            (!presenter.isEngineInitialized() && viewManagerLazy.get().topView != PlaybackView::class.java)
    }

    fun startPreview(video: Video, muted: Boolean) {
        val videoId = video.videoId ?: return
        idleReleaseJob?.cancel()
        idleReleaseJob = null
        mutedTimeoutJob?.cancel()
        mutedTimeoutJob = null

        if (!canOpen()) {
            return
        }

        val presenter = playbackPresenterLazy.get()
        isMuted = muted
        percentWatched = video.percentWatched

        val player = ensurePlayer(presenter)
        stopCurrentMedia(player)
        player.playWhenReady = true

        presenter.view = this
        val controller = exoPlayerController
        controller?.updateEmbed(true)
        controller?.selectFormat(FormatItem.VIDEO_SD_AVC_30)
        controller?.selectFormat(FormatItem.SUBTITLE_NONE)
        applyAudioState(player, controller, muted)

        _activeVideoId.value = videoId
        _activePlayer.value = player
        presenter.onNewVideo(video)

        if (muted) {
            mutedTimeoutJob = scope.launch {
                delay(MUTED_BANDWIDTH_CAP_MS)
                stopPreview(videoId)
            }
        }
    }

    fun stopPreview(videoId: String? = null) {
        if (videoId != null && _activeVideoId.value != videoId) {
            return
        }
        mutedTimeoutJob?.cancel()
        mutedTimeoutJob = null

        val currentVideo = videoItem
        _activeVideoId.value = null
        exoPlayer?.let { stopCurrentMedia(it) }
        syncPositionIfNeeded(currentVideo)

        idleReleaseJob?.cancel()
        idleReleaseJob = scope.launch {
            delay(IDLE_RELEASE_DELAY_MS)
            releaseNow()
        }
    }

    fun releaseNow() {
        idleReleaseJob?.cancel()
        idleReleaseJob = null
        mutedTimeoutJob?.cancel()
        mutedTimeoutJob = null

        val currentVideo = videoItem
        _activeVideoId.value = null
        _activePlayer.value = null

        val player = exoPlayer
        if (player != null) {
            val presenter = playbackPresenterLazy.get()
            if (presenter.view == null || presenter.view === this) {
                presenter.onEngineReleased()
            }
            exoPlayerController?.updateOnVideoLoaded(null)
            exoPlayerController?.release()
            exoPlayerController = null
            player.release()
            exoPlayer = null
            syncPositionIfNeeded(currentVideo)
        }
        videoItem = null
    }

    private fun ensurePlayer(presenter: PlaybackPresenter): ExoPlayer {
        val existing = exoPlayer
        if (existing != null) {
            return existing
        }

        presenter.view = this
        val controller = ExoPlayerController(context, presenter)
        exoPlayerController = controller
        controller.updateEmbed(true)
        presenter.onViewInitialized()

        val trackSelector: DefaultTrackSelector = RestoreTrackSelector(context)
        controller.updateTrackSelector(trackSelector)

        val renderersFactory = TvRenderersFactory(context)
        val loadControl = DefaultLoadControl.Builder()
            .setAllocator(DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE))
            .setBufferDurationsMs(2_500, 6_000, 1_000, 2_000)
            .setTargetBufferBytes(PREVIEW_TARGET_BUFFER_BYTES)
            .setPrioritizeTimeOverSizeThresholds(false)
            .build()

        val player = ExoPlayer.Builder(context)
            .setRenderersFactory(renderersFactory)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .setBandwidthMeter(DefaultBandwidthMeter.getSingletonInstance(context))
            .setWakeMode(C.WAKE_MODE_NONE)
            .setUsePlatformDiagnostics(false)
            .setVideoChangeFrameRateStrategy(C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF)
            .build()
        player.playWhenReady = true
        exoPlayer = player

        controller.updatePlayer(player)
        controller.updateVideoRenderer(renderersFactory.videoRendererProp)
        controller.selectFormat(FormatItem.VIDEO_SD_AVC_30)
        controller.selectFormat(FormatItem.SUBTITLE_NONE)
        presenter.onEngineInitialized()

        return player
    }

    private fun stopCurrentMedia(player: ExoPlayer) {
        player.playWhenReady = false
        player.stop()
        player.clearMediaItems()
    }

    private fun applyAudioState(player: ExoPlayer, controller: ExoPlayerController?, muted: Boolean) {
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        try {
            player.setAudioAttributes(attrs, !muted)
        } catch (_: SecurityException) {
        }
        controller?.updateVolume(if (muted) 0f else 1f)
    }

    private fun syncPositionIfNeeded(video: Video?) {
        if (video == null || isMuted) return
        if (abs(percentWatched - video.percentWatched) > 20f) {
            viewManagerLazy.get().topPresenter?.syncItem(video)
        }
    }

    // PlaybackView implementation (embed mode)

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
    override fun updateEndScreen(items: List<EndScreenItem>?) {}
    override fun updateEndingTime() {}
    override fun updateCornerClocksAutoHide(autoHide: Boolean) {}
    override fun updateChatReceiver(chatReceiver: ChatReceiver?) {}

    override fun updateVideo(item: Video?) {
        videoItem = item
        exoPlayerController?.updateVideo(item)
    }

    override val videoProp: Video? get() = videoItem

    override fun finish() {
        releaseNow()
    }

    override fun finishReally() {
        releaseNow()
    }

    override fun showBackground(url: String?) {}
    override fun showBackgroundColor(colorResId: Int) {}
    override fun resetPlayerState() {}
    override fun isEmbed(): Boolean = true
    override fun isEmbedMuted(): Boolean = isMuted

    override fun openSabr(formatInfo: MediaItemFormatInfo) {
        exoPlayerController?.openSabr(formatInfo)
    }

    override fun refreshSabr(formatInfo: MediaItemFormatInfo): Boolean =
        exoPlayerController?.refreshSabr(formatInfo) == true

    override fun openDash(formatInfo: MediaItemFormatInfo) {
        exoPlayerController?.openDash(formatInfo)
    }

    override fun openDash(dashManifest: InputStream) {
        exoPlayerController?.openDash(dashManifest)
    }

    override fun openDashUrl(dashManifestUrl: String) {
        exoPlayerController?.openDashUrl(dashManifestUrl)
    }

    override fun openHlsUrl(hlsPlaylistUrl: String) {
        exoPlayerController?.openHlsUrl(hlsPlaylistUrl)
    }

    override fun openUrlList(urlList: List<String>) {
        exoPlayerController?.openUrlList(urlList)
    }

    override fun openMerged(formatInfo: MediaItemFormatInfo, hlsPlaylistUrl: String) {
        exoPlayerController?.openMerged(formatInfo, hlsPlaylistUrl)
    }

    override fun openMerged(dashManifest: InputStream, hlsPlaylistUrl: String) {
        exoPlayerController?.openMerged(dashManifest, hlsPlaylistUrl)
    }

    override val positionMsValue: Long get() = exoPlayerController?.positionMsValue ?: 0L
    override fun updatePositionMs(positionMs: Long) {
        exoPlayerController?.updatePositionMs(positionMs)
    }
    override fun updateResumePositionMs(positionMs: Long) {
        exoPlayerController?.updateResumePositionMs(positionMs)
    }
    override fun isRewindRefused(positionMs: Long): Boolean =
        exoPlayerController?.isRewindRefused(positionMs) == true
    override val bufferedPositionMs: Long get() = exoPlayerController?.bufferedPositionMs ?: 0L
    override val durationMsValue: Long get() {
        var durationMs = exoPlayerController?.durationMsValue ?: 0L
        val liveDurationMs = videoItem?.liveDurationMs ?: 0L
        if (durationMs > Video.MAX_LIVE_DURATION_MS && liveDurationMs != 0L) {
            durationMs = liveDurationMs
        }
        return durationMs
    }

    override fun updatePlayWhenReady(play: Boolean) {
        exoPlayerController?.updatePlayWhenReady(play)
    }
    override val playWhenReady: Boolean get() = exoPlayerController?.playWhenReady == true
    override fun nextFrame() {}
    override fun isPlaying(): Boolean = exoPlayerController?.isPlaying() == true
    override fun isLoading(): Boolean = exoPlayerController?.isLoading() == true
    override val videoFormats: List<FormatItem> get() = exoPlayerController?.videoFormats.orEmpty()
    override fun hasHiddenHdrFormats(): Boolean = exoPlayerController?.hasHiddenHdrFormats() == true
    override val audioFormats: List<FormatItem> get() = exoPlayerController?.audioFormats.orEmpty()
    override val subtitleFormats: List<FormatItem> get() = exoPlayerController?.subtitleFormats.orEmpty()
    override fun applyFormat(option: FormatItem) {}
    override fun selectVideoByPolicy() {
        exoPlayerController?.selectVideoByPolicy()
    }
    override fun selectAudioByPolicy() {
        exoPlayerController?.selectAudioByPolicy()
    }
    override val videoFormatValue: FormatItem? get() = exoPlayerController?.videoFormatValue
    override val audioFormat: FormatItem? get() = exoPlayerController?.audioFormat
    override val subtitleFormat: FormatItem? get() = exoPlayerController?.subtitleFormat
    override fun isEngineInitialized(): Boolean = exoPlayer != null
    override fun restartEngine() {}
    override fun reloadPlayback() {}
    override fun blockEngine(block: Boolean) {}
    override fun isEngineBlocked(): Boolean = false
    override fun containsMedia(): Boolean = exoPlayerController?.containsMedia() == true
    override fun updateSpeed(speed: Float) {
        exoPlayerController?.updateSpeed(speed)
    }
    override val speedValue: Float get() = exoPlayerController?.speedValue ?: 1f
    override fun updatePitch(pitch: Float) {
        exoPlayerController?.updatePitch(pitch)
    }
    override val pitchValue: Float get() = exoPlayerController?.pitchValue ?: 1f
    override fun updateVolume(volume: Float) {
        if (!isMuted) {
            exoPlayerController?.updateVolume(volume)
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
    override fun resizeMode(): Int = 0
    override fun updateResizeMode(mode: Int) {}
    override fun updateAspectRatio(ratio: Float) {}
    override fun updateRotationAngle(angle: Int) {}
    override fun updateVideoFlipEnabled(enabled: Boolean) {}
    override fun updateVideoGravity(gravity: Int) {}

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface CardPreviewControllerEntryPoint {
        fun controller(): CardPreviewController
    }

    companion object {
        private const val PREVIEW_TARGET_BUFFER_BYTES = 12 * 1024 * 1024
        private const val IDLE_RELEASE_DELAY_MS = 15_000L
        private const val MUTED_BANDWIDTH_CAP_MS = 5 * 60 * 1_000L

        fun from(context: Context): CardPreviewController =
            EntryPointAccessors.fromApplication(context.applicationContext, CardPreviewControllerEntryPoint::class.java)
                .controller()
    }
}
