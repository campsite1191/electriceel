package com.campsite1191.cove.smartyoutubetv2.common.app.presenters;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;

import com.campsite1191.cove.mediaserviceinterfaces.data.EndScreenItem;
import com.campsite1191.cove.mediaserviceinterfaces.data.InfoCardItem;
import com.campsite1191.cove.mediaserviceinterfaces.data.MediaItemFormatInfo;
import com.campsite1191.cove.mediaserviceinterfaces.data.MediaItemMetadata;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Playlist;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.BasePlayerController;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.controllers.AutoFrameRateController;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.controllers.CensoredWordsController;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.controllers.EndScreenController;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.controllers.SecondSubtitlesController;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.controllers.SubtitlesLookupController;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.controllers.InfoCardController;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.controllers.ChatController;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.controllers.CommentsController;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.controllers.ErrorFixerController;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.controllers.SponsorBlockController;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.controllers.HQDialogController;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.controllers.PlayerUIController;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.controllers.SuggestionsController;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.controllers.VideoLoaderController;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.controllers.VideoStateController;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.listener.PlayerEventListener;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.listener.ViewEventListener;
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter;
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.VideoMenuPresenter;
import com.campsite1191.cove.smartyoutubetv2.common.app.views.PlaybackView;
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.FormatItem;
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager;
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils;
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils.ChainProcessor;
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils.Processor;
import com.campsite1191.cove.googlecommon.common.helpers.ServiceHelper;

import java.lang.ref.WeakReference;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class PlaybackPresenter extends BasePresenter<PlaybackView> implements PlayerEventListener {
    private static final String TAG = PlaybackPresenter.class.getSimpleName();
    @SuppressLint("StaticFieldLeak")
    private static PlaybackPresenter sInstance;
    private final List<PlayerEventListener> mEventListeners = new CopyOnWriteArrayList<PlayerEventListener>() {
        @Override
        public boolean add(PlayerEventListener listener) {
            ((BasePlayerController) listener).setMainController(PlaybackPresenter.this);

            return super.add(listener);
        }
    };
    private WeakReference<Video> mVideo;
    // Fix for using destroyed view
    private WeakReference<PlaybackView> mPlayer = new WeakReference<>(null);
    private boolean mIsEmbedPlayerStarted;

    private PlaybackPresenter(Context context) {
        super(context);

        // NOTE: position matters!!!
        mEventListeners.add(new VideoStateController());
        mEventListeners.add(new SuggestionsController());
        mEventListeners.add(new VideoLoaderController());
        mEventListeners.add(new ErrorFixerController());
        mEventListeners.add(new PlayerUIController());
        mEventListeners.add(new SponsorBlockController());
        mEventListeners.add(new CensoredWordsController());
        mEventListeners.add(new EndScreenController());
        mEventListeners.add(new SubtitlesLookupController());
        mEventListeners.add(new SecondSubtitlesController());
        mEventListeners.add(new InfoCardController());
        mEventListeners.add(new AutoFrameRateController());
        mEventListeners.add(new HQDialogController());
        mEventListeners.add(new ChatController());
        mEventListeners.add(new CommentsController());
    }

    public static PlaybackPresenter instance(Context context) {
        if (sInstance == null) {
            sInstance = new PlaybackPresenter(context);
        }

        sInstance.setContext(context);

        return sInstance;
    }

    @Override
    public void onViewInitialized() {
        super.onViewInitialized();
        
        initControllers();
    }

    private void initControllers() {
        // Re-init after app exit
        process(PlayerEventListener::onInit);
    }

    public void openVideo(String videoId) {
        openVideo(videoId, false, -1, false);
    }

    /**
     * Opens video item from splash view
     */
    public void openVideo(String videoId, boolean finishOnEnded, long timeMs, boolean incognito) {
        if (videoId == null) {
            return;
        }

        Video video = Video.from(videoId);
        video.finishOnEnded = finishOnEnded;
        video.pendingPosMs = timeMs;
        video.incognito = incognito;
        openVideo(video);
    }

    public void openVideo(Video video) {
        if (video == null) {
            return;
        }

        // While its player screen comes up and its formats are fetched, not on the main thread once they're there
        Utils.warmUpNetworkEngine(getContext());

        if (getView() != null && getView().isEmbed()) { // switching from the embed player to the fullscreen one
            // The embed player doesn't disposed properly
            // NOTE: don't release after init check because this depends on timings
            getView().finishReally();
            setView(null);
            //getController(VideoStateController.class).saveState();
        }

        onNewVideo(video);

        getViewManager().startView(PlaybackView.class);
        mIsEmbedPlayerStarted = false;
    }

    public Video getVideo() {
        return mVideo != null ? mVideo.get() : null;
    }

    public boolean isRunningInBackground() {
        return getView() != null &&
                getView().isEngineBlocked() &&
                //getView().getBackgroundMode() != PlayerEngine.BACKGROUND_MODE_DEFAULT &&
                getView().isEngineInitialized() &&
                !getViewManager().isPlayerInForeground() &&
                getContext() instanceof Activity && Utils.checkActivity((Activity) getContext()); // Check that activity is not in Finishing state
    }

    public boolean isOverlayShown() {
        return getView() != null && getView().isOverlayShown();
    }

    public boolean isPlaying() {
        return getView() != null && getView().isPlaying();
    }

    public boolean isEngineBlocked() {
        return getView() != null && getView().isEngineBlocked();
    }

    public boolean isEngineInitialized() {
        return getView() != null && getView().isEngineInitialized();
    }

    //public int getBackgroundMode() {
    //    return getView() != null ? getView().getBackgroundMode() : -1;
    //}

    public void forceFinish() {
        if (getView() != null) {
            getView().finishReally();
        }
    }

    public void setPosition(String timeCode) {
        setPosition(ServiceHelper.timeTextToMillis(timeCode));
    }

    public void setPosition(long positionMs) {
        // Check that the user isn't open context menu on suggestion item
        // if (Utils.isPlayerInForeground(getContext()) && getView() != null && !getView().getController().isSuggestionsShown()) {
        if (getViewManager().isPlayerInForeground() && getView() != null) {
            getView().setPositionMs(positionMs);
            getView().setPlayWhenReady(true);
            getView().showOverlay(false);
        } else {
            Video video = VideoMenuPresenter.sVideoHolder.get();
            if (video != null) {
                video.pendingPosMs = positionMs;
                openVideo(video);
            }
        }
    }

    // Controller methods

    @Override
    public void setView(PlaybackView view) {
        super.setView(view);
        mPlayer = new WeakReference<>(view);

        // Fix playing the previous video when switching between embed and fullscreen players.
        // E.g. when the user pressed back on the Channel content screen
        if (view != null && view.getVideo() != null && mIsEmbedPlayerStarted) {
            mVideo = new WeakReference<>(view.getVideo());
            Playlist.instance().add(view.getVideo()); // don't show queue
        }
    }

    public PlaybackView getPlayer() {
        return mPlayer.get(); // return view even if the one is destroyed
    }

    public Activity getActivity() {
        return getContext() instanceof Activity ? (Activity) getContext() : null;
    }

    @SuppressWarnings("unchecked")
    public <T extends PlayerEventListener> T getController(Class<T> clazz) {
        for (PlayerEventListener listener : mEventListeners) {
            if (clazz.isInstance(listener)) {
                return (T) listener;
            }
        }

        return null;
    }

    // Core events

    @Override
    public void onNewVideo(Video video) {
        process(listener -> listener.onNewVideo(video));
        mVideo = new WeakReference<>(video);
        mIsEmbedPlayerStarted = true;
    }

    @Override
    public void onFinish() {
        process(PlayerEventListener::onFinish);
    }

    @Override
    public void onInit() {
        // NOP. Internal event.
    }

    @Override
    public void onMetadata(MediaItemMetadata metadata) {
        process(listener -> listener.onMetadata(metadata));
    }

    // End core events

    // Helpers

    private boolean chainProcess(ChainProcessor<PlayerEventListener> processor) {
        return Utils.chainProcess(mEventListeners, processor);
    }

    private void process(Processor<PlayerEventListener> processor) {
        Utils.process(mEventListeners, processor);
    }

    // End Helpers

    // Common events

    @Override
    public void onViewCreated() {
        process(ViewEventListener::onViewCreated);
    }

    @Override
    public void onViewDestroyed() {
        process(ViewEventListener::onViewDestroyed);
    }

    @Override
    public void onViewPaused() {
        super.onViewPaused();

        process(ViewEventListener::onViewPaused);
    }

    @Override
    public void onViewResumed() {
        super.onViewResumed();

        process(ViewEventListener::onViewResumed);
        // Back after a long time, the next video needn't wait for the poToken or the player's data (see
        // MediaServiceManager#warmUpPlaybackIfExpired), as from the browse screen
        MediaServiceManager.instance().warmUpPlaybackIfExpired();
    }

    // End common events

    // Start engine events

    @Override
    public void onSourceChanged(Video item) {
        process(listener -> listener.onSourceChanged(item));
    }

    @Override
    public void onEngineInitialized() {
        getTickleManager().addListener(this);

        process(PlayerEventListener::onEngineInitialized);
    }

    @Override
    public void onEngineReleased() {
        getTickleManager().removeListener(this);

        process(PlayerEventListener::onEngineReleased);
    }

    @Override
    public void onEngineError(int type, int rendererIndex, Throwable error) {
        process(listener -> listener.onEngineError(type, rendererIndex, error));
    }

    @Override
    public void onStreamsRefreshed(MediaItemFormatInfo formatInfo) {
        process(listener -> listener.onStreamsRefreshed(formatInfo));
    }

    @Override
    public void onPlay() {
        process(PlayerEventListener::onPlay);
    }

    @Override
    public void onPause() {
        process(PlayerEventListener::onPause);
    }

    @Override
    public void onPlayClicked() {
        process(PlayerEventListener::onPlayClicked);
    }

    @Override
    public void onPauseClicked() {
        process(PlayerEventListener::onPauseClicked);
    }

    @Override
    public void onSeekEnd() {
        process(PlayerEventListener::onSeekEnd);
    }

    @Override
    public void onSeekPositionChanged(long positionMs) {
        process(listener -> listener.onSeekPositionChanged(positionMs));
    }

    @Override
    public void onSpeedChanged(float speed) {
        process(listener -> listener.onSpeedChanged(speed));
    }

    @Override
    public void onPlayEnd() {
        process(PlayerEventListener::onPlayEnd);
    }

    @Override
    public void onBuffering() {
        process(PlayerEventListener::onBuffering);
    }

    @Override
    public boolean onKeyDown(int keyCode) {
        return chainProcess(listener -> listener.onKeyDown(keyCode));
    }

    @Override
    public void onVideoLoaded(Video item) {
        process(listener -> listener.onVideoLoaded(item));
    }

    @Override
    public void onTickle() {
        process(PlayerEventListener::onTickle);
    }

    // End engine events

    // Start UI events

    @Override
    public void onSuggestionItemClicked(Video item) {
        process(listener -> listener.onSuggestionItemClicked(item));
    }

    @Override
    public void onEndScreenItemClicked(EndScreenItem item) {
        process(listener -> listener.onEndScreenItemClicked(item));
    }

    @Override
    public void onInfoCardClicked(InfoCardItem item) {
        process(listener -> listener.onInfoCardClicked(item));
    }

    @Override
    public void onSuggestionItemLongClicked(Video item) {
        process(listener -> listener.onSuggestionItemLongClicked(item));
    }

    @Override
    public void onScrollEnd(Video item) {
        process(listener -> listener.onScrollEnd(item));
    }

    @Override
    public void onScrollNearEnd(Video item) {
        process(listener -> listener.onScrollNearEnd(item));
    }

    @Override
    public boolean onPreviousClicked() {
        return chainProcess(PlayerEventListener::onPreviousClicked);
    }

    @Override
    public boolean onNextClicked() {
        return chainProcess(PlayerEventListener::onNextClicked);
    }

    @Override
    public void onLiveClicked() {
        process(PlayerEventListener::onLiveClicked);
    }

    @Override
    public void onTrackSelected(FormatItem track) {
        process(listener -> listener.onTrackSelected(track));
    }

    @Override
    public void onControlsShown(boolean shown) {
        process(listener -> listener.onControlsShown(shown));
    }

    @Override
    public void onSeekUiChanged() {
        process(PlayerEventListener::onSeekUiChanged);
    }

    @Override
    public void onTrackChanged(FormatItem track) {
        process(listener -> listener.onTrackChanged(track));
    }

    @Override
    public void onButtonClicked(int buttonId, int buttonState) {
        process(listener -> listener.onButtonClicked(buttonId, buttonState));
    }

    @Override
    public void onButtonLongClicked(int buttonId, int buttonState) {
        process(listener -> listener.onButtonLongClicked(buttonId, buttonState));
    }

    // End UI events
}
