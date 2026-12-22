package com.campsite1191.cove.playback.models

import com.campsite1191.cove.di.PlayerTweaksDataEntryPoint

import com.campsite1191.cove.di.GeneralDataEntryPoint

import com.campsite1191.cove.di.PlayerDataEntryPoint

import android.app.Activity
import android.content.Context
import android.view.Gravity
import androidx.annotation.Nullable
import com.campsite1191.cove.media.mediaserviceinterfaces.CommentsService
import com.campsite1191.cove.media.mediaserviceinterfaces.ContentService
import com.campsite1191.cove.media.mediaserviceinterfaces.MediaItemService
import com.campsite1191.cove.media.mediaserviceinterfaces.NotificationsService
import com.campsite1191.cove.media.mediaserviceinterfaces.SignInService
import com.campsite1191.cove.media.mediaserviceinterfaces.data.EndScreenItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.InfoCardItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.R
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.models.listener.PlayerEventListener
import com.campsite1191.cove.playback.models.service.VideoStateService
import com.campsite1191.cove.di.VideoStateServiceEntryPoint
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.presenter.PlaybackPresenter
import com.campsite1191.cove.presenter.SearchPresenter
import com.campsite1191.cove.di.PlaybackEntryPoint
import com.campsite1191.cove.di.SearchEntryPoint
import com.campsite1191.cove.view.PlaybackView
import com.campsite1191.cove.view.ViewManager
import com.campsite1191.cove.di.ViewManagerEntryPoint
import com.campsite1191.cove.playback.exoplayer.selector.FormatItem
import com.campsite1191.cove.manager.MediaServiceManager
import com.campsite1191.cove.manager.MusicAutoplayManager
import com.campsite1191.cove.di.MediaServiceEntryPoint
import com.campsite1191.cove.di.MusicAutoplayManagerEntryPoint
import com.campsite1191.cove.config.prefs.GeneralData
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.config.prefs.PlayerTweaksData
import com.campsite1191.cove.config.prefs.SearchData
import com.campsite1191.cove.di.SearchDataEntryPoint
import com.campsite1191.cove.config.prefs.SponsorBlockData
import com.campsite1191.cove.util.helpers.MessageHelpers
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.di.MainUIDataEntryPoint
import com.campsite1191.cove.di.SponsorBlockDataEntryPoint

abstract class BasePlayerController : PlayerEventListener {
    private var mMainController: PlaybackPresenter? = null
    private var mContext: Context? = null
    private val mFitVideoStart = Runnable {
        val settingsPresenter = getAppDialogPresenter()
        val player = getPlayer()
        if (player == null || settingsPresenter.isOverlay() || getPlayerTweaksData().isDontResizeVideoToFitDialogEnabled()) {
            return@Runnable
        }
        player.showControls(false)
        player.setVideoGravity(
            if (settingsPresenter.isComments() && getPlayerTweaksData().isCommentsPlacedLeft)
                Gravity.END or Gravity.CENTER_VERTICAL
            else
                Gravity.START or Gravity.CENTER_VERTICAL
        )
    }
    private val mFitVideoFinish = Runnable {
        val player = getPlayer()
        if (player == null || getPlayerTweaksData().isDontResizeVideoToFitDialogEnabled()) {
            return@Runnable
        }
        player.setVideoGravity(Gravity.CENTER)
    }

    open fun setMainController(mainController: PlaybackPresenter?) {
        mMainController = mainController
    }

    protected open fun getMainController(): PlayerEventListener? = mMainController

    protected open fun <T : PlayerEventListener> getController(clazz: Class<T>): T? =
        mMainController?.getController(clazz)

    @Nullable
    open fun getPlayer(): PlaybackView? = mMainController?.getPlayer()

    @Nullable
    open fun getVideo(): Video? = mMainController?.getVideo()

    protected open fun setAltContext(context: Context?) {
        mContext = context
    }

    open fun getContext(): Context? = mMainController?.context ?: mContext

    open fun getActivity(): Activity? = mMainController?.activity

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
        val player = getPlayer()
        if (player == null || !player.isRewindRefused(positionMs)) {
            return false
        }

        MessageHelpers.showMessage(getContext(), R.string.msg_live_no_rewind)

        return true
    }

    protected open fun getPlayerData(): PlayerData = PlayerDataEntryPoint.from(getContext())

    protected open fun getGeneralData(): GeneralData = GeneralDataEntryPoint.from(getContext())

    protected open fun getMediaServiceData(): MediaServiceData = MediaServiceData.instance()

    protected open fun getPlayerTweaksData(): PlayerTweaksData = PlayerTweaksDataEntryPoint.from(getContext())

    protected open fun getStateService(): VideoStateService = VideoStateServiceEntryPoint.from(getContext()!!)

    protected open fun getSponsorBlockData(): SponsorBlockData = SponsorBlockDataEntryPoint.from(getContext())

    protected open fun getSearchData(): SearchData = SearchDataEntryPoint.from(getContext())

    protected open fun getMainUIData(): MainUIData = MainUIDataEntryPoint.from(getContext())

    protected open fun getServiceManager(): MediaServiceManager = MediaServiceEntryPoint.from(getContext())

    protected open fun getMusicAutoplayManager(): MusicAutoplayManager = MusicAutoplayManagerEntryPoint.from(getContext())

    protected open fun getViewManager(): ViewManager = ViewManagerEntryPoint.from(getContext()!!)

    protected open fun getAppDialogPresenter(): AppDialogPresenter = AppDialogEntryPoint.from(getContext())

    protected open fun getCommentsService(): CommentsService = YouTubeServiceManager.instance().getCommentsService()

    protected open fun getContentService(): ContentService = YouTubeServiceManager.instance().getContentService()

    protected open fun getSignInService(): SignInService = YouTubeServiceManager.instance().getSignInService()

    protected open fun getNotificationsService(): NotificationsService = YouTubeServiceManager.instance().getNotificationsService()

    protected open fun getMediaItemService(): MediaItemService = YouTubeServiceManager.instance().getMediaItemService()

    protected open fun getSearchPresenter(): SearchPresenter = SearchEntryPoint.from(getContext()!!)

    protected open fun getPlaybackPresenter(): PlaybackPresenter = PlaybackEntryPoint.from(getContext()!!)

    protected open fun isEmbedPlayer(): Boolean = getPlayer()?.isEmbed() ?: false

    /**
     * See PlayerManager#isEmbedMuted
     */
    protected open fun isEmbedMuted(): Boolean = getPlayer()?.isEmbedMuted() ?: false

    protected open fun fitVideoIntoDialog() {
        if (getPlayer() == null) {
            return
        }

        val settingsPresenter = getAppDialogPresenter()

        settingsPresenter.setOnStart(mFitVideoStart)

        settingsPresenter.setOnFinish(mFitVideoFinish)
    }
}
