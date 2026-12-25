package com.campsite1191.cove.playback.models

import android.app.Activity
import android.content.Context
import android.view.Gravity
import androidx.annotation.Nullable
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.GeneralData
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.config.prefs.PlayerTweaksData
import com.campsite1191.cove.config.prefs.SearchData
import com.campsite1191.cove.config.prefs.SponsorBlockData
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.di.GeneralDataEntryPoint
import com.campsite1191.cove.di.MainUIDataEntryPoint
import com.campsite1191.cove.di.MediaServiceEntryPoint
import com.campsite1191.cove.di.MusicAutoplayManagerEntryPoint
import com.campsite1191.cove.di.PlaybackEntryPoint
import com.campsite1191.cove.di.PlayerDataEntryPoint
import com.campsite1191.cove.di.PlayerTweaksDataEntryPoint
import com.campsite1191.cove.di.SearchDataEntryPoint
import com.campsite1191.cove.di.SearchEntryPoint
import com.campsite1191.cove.di.SponsorBlockDataEntryPoint
import com.campsite1191.cove.di.VideoStateServiceEntryPoint
import com.campsite1191.cove.di.ViewManagerEntryPoint
import com.campsite1191.cove.manager.MediaServiceManager
import com.campsite1191.cove.manager.MusicAutoplayManager
import com.campsite1191.cove.media.mediaserviceinterfaces.CommentsService
import com.campsite1191.cove.media.mediaserviceinterfaces.ContentService
import com.campsite1191.cove.media.mediaserviceinterfaces.MediaItemService
import com.campsite1191.cove.media.mediaserviceinterfaces.NotificationsService
import com.campsite1191.cove.media.mediaserviceinterfaces.SignInService
import com.campsite1191.cove.media.mediaserviceinterfaces.data.EndScreenItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.InfoCardItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.exoplayer.selector.FormatItem
import com.campsite1191.cove.playback.models.listener.PlayerEventListener
import com.campsite1191.cove.playback.models.service.VideoStateService
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.presenter.PlaybackPresenter
import com.campsite1191.cove.presenter.SearchPresenter
import com.campsite1191.cove.util.helpers.MessageHelpers
import com.campsite1191.cove.view.PlaybackView
import com.campsite1191.cove.view.ViewManager

abstract class BasePlayerController : PlayerEventListener {
    private var mainControllerValue: PlaybackPresenter? = null
    private var context: Context? = null
    private val fitVideoStart: Runnable = fitVideoStart@{
        val settingsPresenter = appDialogPresenter
        val player = playerProp
        if (player == null || settingsPresenter.isOverlay() || playerTweaksData.isDontResizeVideoToFitDialogEnabled) {
            return@fitVideoStart
        }
        player.showControls(false)
        player.updateVideoGravity(
            if (settingsPresenter.isComments() && playerTweaksData.isCommentsPlacedLeft) {
                Gravity.END or Gravity.CENTER_VERTICAL
            } else {
                Gravity.START or Gravity.CENTER_VERTICAL
            }
        )
    }
    private val fitVideoFinish: Runnable = fitVideoFinish@{
        val player = playerProp
        if (player == null || playerTweaksData.isDontResizeVideoToFitDialogEnabled) {
            return@fitVideoFinish
        }
        player.updateVideoGravity(Gravity.CENTER)
    }

    open fun updateMainController(mainController: PlaybackPresenter?) {
        mainControllerValue = mainController
    }

    protected open val mainController: PlayerEventListener? get() = mainControllerValue

    protected open fun <T : PlayerEventListener> getController(clazz: Class<T>): T? = mainControllerValue?.getController(clazz)

    open val playerProp: PlaybackView? get() = mainControllerValue?.playerProp

    open val videoProp: Video? get() = mainControllerValue?.videoProp

    protected open fun updateAltContext(context: Context?) {
        this.context = context
    }

    open val contextValue: Context? get() = mainControllerValue?.context ?: context

    open val activity: Activity? get() = mainControllerValue?.activity

    override fun onInit() {
        // NOP
    }

    override fun onNewVideo(item: Video?) {
        // NOP
    }

    override fun onSuggestionItemClicked(item: Video?) {
        // NOP
    }

    override fun onEndScreenItemClicked(item: EndScreenItem?) {
        // NOP
    }

    override fun onInfoCardClicked(item: InfoCardItem?) {
        // NOP
    }

    override fun onSuggestionItemLongClicked(item: Video?) {
        // NOP
    }

    override fun onScrollEnd(item: Video?) {
        // NOP
    }

    override fun onScrollNearEnd(item: Video?) {
        // NOP
    }

    override fun onPreviousClicked(): Boolean {
        // NOP
        return false
    }

    override fun onNextClicked(): Boolean {
        // NOP
        return false
    }

    override fun onViewCreated() {
        // NOP
    }

    override fun onViewDestroyed() {
        // NOP
    }

    override fun onViewPaused() {
        // NOP
    }

    override fun onViewResumed() {
        // NOP
    }

    override fun onFinish() {
        // NOP
    }

    override fun onSourceChanged(item: Video?) {
        // NOP
    }

    override fun onVideoLoaded(item: Video?) {
        // NOP
    }

    override fun onEngineInitialized() {
        // NOP
    }

    override fun onEngineReleased() {
        // NOP
    }

    override fun onEngineError(type: Int, rendererIndex: Int, error: Throwable?) {
        // NOP
    }

    override fun onStreamsRefreshed(formatInfo: MediaItemFormatInfo?) {
        // NOP
    }

    override fun onPlay() {
        // NOP
    }

    override fun onPause() {
        // NOP
    }

    override fun onPlayClicked() {
        // NOP
    }

    override fun onPauseClicked() {
        // NOP
    }

    override fun onSeekEnd() {
        // NOP
    }

    override fun onSeekPositionChanged(positionMs: Long) {
        // NOP
    }

    override fun onSpeedChanged(speed: Float) {
        // NOP
    }

    override fun onPlayEnd() {
        // NOP
    }

    override fun onBuffering() {
        // NOP
    }

    override fun onControlsShown(shown: Boolean) {
        // NOP
    }

    override fun onKeyDown(keyCode: Int): Boolean {
        // NOP
        return false
    }

    override fun onTrackSelected(track: FormatItem?) {
        // NOP
    }

    override fun onTrackChanged(track: FormatItem?) {
        // NOP
    }

    override fun onButtonClicked(buttonId: Int, buttonState: Int) {
        // NOP
    }

    override fun onButtonLongClicked(buttonId: Int, buttonState: Int) {
        // NOP
    }

    override fun onTickle() {
        // NOP
    }

    override fun onMetadata(metadata: MediaItemMetadata?) {
        // NOP
    }

    /**
     * A seek the user asked for (e.g. a number key, Previous): back on a live stream that can't be rewound (see
     * PlayerEngine#isRewindRefused) it isn't to be made, and the user is told why nothing moved
     *
     * @return whether it's refused
     */
    protected open fun refuseRewind(positionMs: Long): Boolean {
        val player = playerProp
        if (player == null || !player.isRewindRefused(positionMs)) {
            return false
        }

        MessageHelpers.showMessage(contextValue, R.string.msg_live_no_rewind)

        return true
    }

    protected open val playerData: PlayerData get() = PlayerDataEntryPoint.from(contextValue)

    protected open val generalData: GeneralData get() = GeneralDataEntryPoint.from(contextValue)

    protected open val mediaServiceData: MediaServiceData get() = MediaServiceData.instance

    protected open val playerTweaksData: PlayerTweaksData get() = PlayerTweaksDataEntryPoint.from(contextValue)

    protected open val stateService: VideoStateService get() = VideoStateServiceEntryPoint.from(requireNotNull(contextValue))

    protected open val sponsorBlockData: SponsorBlockData get() = SponsorBlockDataEntryPoint.from(contextValue)

    protected open val searchData: SearchData get() = SearchDataEntryPoint.from(contextValue)

    protected open val mainUIData: MainUIData get() = MainUIDataEntryPoint.from(contextValue)

    protected open val serviceManager: MediaServiceManager get() = MediaServiceEntryPoint.from(contextValue)

    protected open val musicAutoplayManager: MusicAutoplayManager get() = MusicAutoplayManagerEntryPoint.from(contextValue)

    protected open val viewManager: ViewManager get() = ViewManagerEntryPoint.from(requireNotNull(contextValue))

    protected open val appDialogPresenter: AppDialogPresenter get() = AppDialogEntryPoint.from(contextValue)

    protected open val commentsService: CommentsService get() = YouTubeServiceManager.instance.commentsService

    protected open val contentService: ContentService get() = YouTubeServiceManager.instance.contentService

    protected open val signInService: SignInService get() = YouTubeServiceManager.instance.signInService

    protected open val notificationsService: NotificationsService get() = YouTubeServiceManager.instance.notificationsService

    protected open val mediaItemService: MediaItemService get() = YouTubeServiceManager.instance.mediaItemService

    protected open val searchPresenter: SearchPresenter get() = SearchEntryPoint.from(requireNotNull(contextValue))

    protected open val playbackPresenter: PlaybackPresenter get() = PlaybackEntryPoint.from(requireNotNull(contextValue))

    protected open fun isEmbedPlayer(): Boolean = playerProp?.isEmbed() ?: false

    /**
     * See PlayerManager#isEmbedMuted
     */
    protected open fun isEmbedMuted(): Boolean = playerProp?.isEmbedMuted() ?: false

    protected open fun fitVideoIntoDialog() {
        if (playerProp == null) {
            return
        }

        val settingsPresenter = appDialogPresenter

        settingsPresenter.updateOnStart(fitVideoStart)

        settingsPresenter.updateOnFinish(fitVideoFinish)
    }
}
