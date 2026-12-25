package com.campsite1191.cove.presenter

import android.app.Activity
import android.content.Context
import com.campsite1191.cove.manager.HiddenVideoResolver
import com.campsite1191.cove.manager.MediaServiceManager
import com.campsite1191.cove.media.googlecommon.common.helpers.ServiceHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.data.EndScreenItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.InfoCardItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.model.Playlist
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.exoplayer.selector.FormatItem
import com.campsite1191.cove.playback.models.BasePlayerController
import com.campsite1191.cove.playback.models.controllers.AutoFrameRateController
import com.campsite1191.cove.playback.models.controllers.CensoredWordsController
import com.campsite1191.cove.playback.models.controllers.ChatController
import com.campsite1191.cove.playback.models.controllers.CommentsController
import com.campsite1191.cove.playback.models.controllers.EndScreenController
import com.campsite1191.cove.playback.models.controllers.ErrorFixerController
import com.campsite1191.cove.playback.models.controllers.HQDialogController
import com.campsite1191.cove.playback.models.controllers.InfoCardController
import com.campsite1191.cove.playback.models.controllers.PlayerUIController
import com.campsite1191.cove.playback.models.controllers.SecondSubtitlesController
import com.campsite1191.cove.playback.models.controllers.SponsorBlockController
import com.campsite1191.cove.playback.models.controllers.SubtitlesLookupController
import com.campsite1191.cove.playback.models.controllers.SuggestionsController
import com.campsite1191.cove.playback.models.controllers.VideoLoaderController
import com.campsite1191.cove.playback.models.controllers.VideoStateController
import com.campsite1191.cove.playback.models.listener.PlayerEventListener
import com.campsite1191.cove.playback.models.listener.ViewEventListener
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.presenter.dialogs.menu.VideoMenuPresenter
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.Utils.ChainProcessor
import com.campsite1191.cove.util.Utils.Processor
import com.campsite1191.cove.view.PlaybackView
import dagger.hilt.android.qualifiers.ApplicationContext
import java.lang.ref.WeakReference
import java.util.concurrent.CopyOnWriteArrayList
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlaybackPresenter @Inject constructor(
    @ApplicationContext context: Context,
    private val mediaServiceManager: MediaServiceManager,
    private val hiddenVideoResolver: HiddenVideoResolver
) : BasePresenter<PlaybackView>(context),
    PlayerEventListener {
    private val eventListeners: MutableList<PlayerEventListener> =
        object : CopyOnWriteArrayList<PlayerEventListener>() {
            override fun add(listener: PlayerEventListener): Boolean {
                (listener as BasePlayerController).updateMainController(this@PlaybackPresenter)

                return super.add(listener)
            }
        }
    private var videoValue: WeakReference<Video?>? = null

    // Fix for using destroyed view
    private var playerValue: WeakReference<PlaybackView?> = WeakReference(null)
    private var isEmbedPlayerStarted = false

    init {
        // NOTE: position matters!!!
        eventListeners.add(VideoStateController())
        eventListeners.add(SuggestionsController(hiddenVideoResolver))
        eventListeners.add(VideoLoaderController())
        eventListeners.add(ErrorFixerController())
        eventListeners.add(PlayerUIController())
        eventListeners.add(SponsorBlockController())
        eventListeners.add(CensoredWordsController())
        eventListeners.add(EndScreenController())
        eventListeners.add(SubtitlesLookupController())
        eventListeners.add(SecondSubtitlesController())
        eventListeners.add(InfoCardController())
        eventListeners.add(AutoFrameRateController())
        eventListeners.add(HQDialogController())
        eventListeners.add(ChatController())
        eventListeners.add(CommentsController())
    }

    override fun onViewInitialized() {
        super.onViewInitialized()

        initControllers()
    }

    private fun initControllers() {
        // Re-init after app exit
        process(PlayerEventListener::onInit)
    }

    fun openVideo(videoId: String?) {
        openVideo(videoId, false, -1, false)
    }

    /**
     * Opens video item from splash view
     */
    fun openVideo(videoId: String?, finishOnEnded: Boolean, timeMs: Long, incognito: Boolean) {
        if (videoId == null) {
            return
        }

        val video = requireNotNull(Video.from(videoId))
        video.finishOnEnded = finishOnEnded
        video.pendingPosMs = timeMs
        video.incognito = incognito
        openVideo(video)
    }

    fun openVideo(video: Video?) {
        if (video == null) {
            return
        }

        // While its player screen comes up and its formats are fetched, not on the main thread once they're there
        Utils.warmUpNetworkEngine(context)

        val view = view
        if (view != null && view.isEmbed()) { // switching from the embed player to the fullscreen one
            // The embed player doesn't disposed properly
            // NOTE: don't release after init check because this depends on timings
            view.finishReally()
            this.view = null
            // getController(VideoStateController.class).saveState();
        }

        onNewVideo(video)

        viewManager.startView(PlaybackView::class.java)
        isEmbedPlayerStarted = false
    }

    val videoProp: Video? get() = videoValue?.get()

    fun isRunningInBackground(): Boolean {
        val view = view
        val context = context

        return view != null &&
            view.isEngineBlocked() &&
            // view.getBackgroundMode() != PlayerEngine.BACKGROUND_MODE_DEFAULT &&
            view.isEngineInitialized() &&
            !viewManager.isPlayerInForeground() &&
            context is Activity && Utils.checkActivity(context) // Check that activity is not in Finishing state
    }

    fun isOverlayShown(): Boolean = view != null && requireNotNull(view).isOverlayShown()

    fun isPlaying(): Boolean = view != null && requireNotNull(view).isPlaying()

    fun isEngineBlocked(): Boolean = view != null && requireNotNull(view).isEngineBlocked()

    fun isEngineInitialized(): Boolean = view != null && requireNotNull(view).isEngineInitialized()

    // public int getBackgroundMode() {
    //    return getView() != null ? getView().getBackgroundMode() : -1;
    // }

    fun forceFinish() {
        view?.finishReally()
    }

    fun updatePosition(timeCode: String?) {
        updatePosition(ServiceHelper.timeTextToMillis(timeCode))
    }

    fun updatePosition(positionMs: Long) {
        // Check that the user isn't open context menu on suggestion item
        // if (Utils.isPlayerInForeground(getContext()) && getView() != null && !getView().getController().isSuggestionsShown()) {
        val view = view
        if (viewManager.isPlayerInForeground() && view != null) {
            view.updatePositionMs(positionMs)
            view.updatePlayWhenReady(true)
            view.showOverlay(false)
        } else {
            val video = VideoMenuPresenter.videoHolder.get()
            if (video != null) {
                video.pendingPosMs = positionMs
                openVideo(video)
            }
        }
    }

    // Controller methods

    override var view: PlaybackView?
        get() = super.view
        set(value) {
            super.view = value
            playerValue = WeakReference(value)

            // Fix playing the previous video when switching between embed and fullscreen players.
            // E.g. when the user pressed back on the Channel content screen
            if (value != null && value.videoProp != null && isEmbedPlayerStarted) {
                videoValue = WeakReference(value.videoProp)
                Playlist.instance.add(value.videoProp) // don't show queue
            }
        }

    val playerProp: PlaybackView? get() = playerValue.get() // return view even if the one is destroyed

    val activity: Activity?
        get() = context as? Activity

    @Suppress("UNCHECKED_CAST")
    fun <T : PlayerEventListener> getController(clazz: Class<T>): T? {
        for (listener in eventListeners) {
            if (clazz.isInstance(listener)) {
                return listener as T
            }
        }

        return null
    }

    // Core events

    override fun onNewVideo(video: Video?) {
        process { listener -> listener.onNewVideo(video) }
        videoValue = WeakReference(video)
        isEmbedPlayerStarted = true
    }

    override fun onFinish() {
        process(PlayerEventListener::onFinish)
    }

    override fun onInit() {
        // NOP. Internal event.
    }

    override fun onMetadata(metadata: MediaItemMetadata?) {
        process { listener -> listener.onMetadata(metadata) }
    }

    // End core events

    // Helpers

    private fun chainProcess(processor: ChainProcessor<PlayerEventListener>): Boolean = Utils.chainProcess(eventListeners, processor)

    private fun process(processor: Processor<PlayerEventListener>) {
        Utils.process(eventListeners, processor)
    }

    // End Helpers

    // Common events

    override fun onViewCreated() {
        process(ViewEventListener::onViewCreated)
    }

    override fun onViewDestroyed() {
        process(ViewEventListener::onViewDestroyed)
    }

    override fun onViewPaused() {
        super.onViewPaused()

        process(ViewEventListener::onViewPaused)
    }

    override fun onViewResumed() {
        super.onViewResumed()

        process(ViewEventListener::onViewResumed)
        // Back after a long time, the next video needn't wait for the poToken or the player's data (see
        // MediaServiceManager#warmUpPlaybackIfExpired), as from the browse screen
        mediaServiceManager.warmUpPlaybackIfExpired()
    }

    // End common events

    // Start engine events

    override fun onSourceChanged(item: Video?) {
        process { listener -> listener.onSourceChanged(item) }
    }

    override fun onEngineInitialized() {
        tickleManager.addListener(this)

        process(PlayerEventListener::onEngineInitialized)
    }

    override fun onEngineReleased() {
        tickleManager.removeListener(this)

        process(PlayerEventListener::onEngineReleased)
    }

    override fun onEngineError(type: Int, rendererIndex: Int, error: Throwable?) {
        process { listener -> listener.onEngineError(type, rendererIndex, error) }
    }

    override fun onStreamsRefreshed(formatInfo: MediaItemFormatInfo?) {
        process { listener -> listener.onStreamsRefreshed(formatInfo) }
    }

    override fun onPlay() {
        process(PlayerEventListener::onPlay)
    }

    override fun onPause() {
        process(PlayerEventListener::onPause)
    }

    override fun onPlayClicked() {
        process(PlayerEventListener::onPlayClicked)
    }

    override fun onPauseClicked() {
        process(PlayerEventListener::onPauseClicked)
    }

    override fun onSeekEnd() {
        process(PlayerEventListener::onSeekEnd)
    }

    override fun onSeekPositionChanged(positionMs: Long) {
        process { listener -> listener.onSeekPositionChanged(positionMs) }
    }

    override fun onSpeedChanged(speed: Float) {
        process { listener -> listener.onSpeedChanged(speed) }
    }

    override fun onPlayEnd() {
        process(PlayerEventListener::onPlayEnd)
    }

    override fun onBuffering() {
        process(PlayerEventListener::onBuffering)
    }

    override fun onKeyDown(keyCode: Int): Boolean = chainProcess { listener -> listener.onKeyDown(keyCode) }

    override fun onVideoLoaded(item: Video?) {
        process { listener -> listener.onVideoLoaded(item) }
    }

    override fun onTickle() {
        process(PlayerEventListener::onTickle)
    }

    // End engine events

    // Start UI events

    override fun onSuggestionItemClicked(item: Video?) {
        process { listener -> listener.onSuggestionItemClicked(item) }
    }

    override fun onEndScreenItemClicked(item: EndScreenItem?) {
        process { listener -> listener.onEndScreenItemClicked(item) }
    }

    override fun onInfoCardClicked(item: InfoCardItem?) {
        process { listener -> listener.onInfoCardClicked(item) }
    }

    override fun onSuggestionItemLongClicked(item: Video?) {
        process { listener -> listener.onSuggestionItemLongClicked(item) }
    }

    override fun onScrollEnd(item: Video?) {
        process { listener -> listener.onScrollEnd(item) }
    }

    override fun onScrollNearEnd(item: Video?) {
        process { listener -> listener.onScrollNearEnd(item) }
    }

    override fun onPreviousClicked(): Boolean = chainProcess(PlayerEventListener::onPreviousClicked)

    override fun onNextClicked(): Boolean = chainProcess(PlayerEventListener::onNextClicked)

    override fun onLiveClicked() {
        process(PlayerEventListener::onLiveClicked)
    }

    override fun onTrackSelected(track: FormatItem?) {
        process { listener -> listener.onTrackSelected(track) }
    }

    override fun onControlsShown(shown: Boolean) {
        process { listener -> listener.onControlsShown(shown) }
    }

    override fun onSeekUiChanged() {
        process(PlayerEventListener::onSeekUiChanged)
    }

    override fun onTrackChanged(track: FormatItem?) {
        process { listener -> listener.onTrackChanged(track) }
    }

    override fun onButtonClicked(buttonId: Int, buttonState: Int) {
        process { listener -> listener.onButtonClicked(buttonId, buttonState) }
    }

    override fun onButtonLongClicked(buttonId: Int, buttonState: Int) {
        process { listener -> listener.onButtonLongClicked(buttonId, buttonState) }
    }

    // End UI events
}
