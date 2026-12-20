package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import android.os.Build.VERSION;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.util.SparseArray;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ReplacementSpan;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.SurfaceView;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewStub;
import android.view.animation.AnimationUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.compose.ui.platform.ComposeView;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.leanback.media.PlayerAdapter;
import androidx.leanback.app.RowsSupportFragment;
import androidx.leanback.widget.ArrayObjectAdapter;
import androidx.leanback.widget.ClassPresenterSelector;
import androidx.leanback.widget.HeaderItem;
import androidx.leanback.widget.ListRow;
import androidx.leanback.widget.ListRowPresenter;
import androidx.leanback.widget.ObjectAdapter;
import androidx.leanback.widget.OnItemViewSelectedListener;
import androidx.leanback.widget.Presenter;
import androidx.leanback.widget.Row;
import androidx.leanback.widget.RowPresenter;
import androidx.leanback.widget.RowPresenter.ViewHolder;

import androidx.media3.common.C;
import com.liskovsoft.smartyoutubetv2.common.autoframerate.VideoFrameRateHint;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.common.MediaMetadata;
import androidx.media3.session.MediaSession;
import androidx.media3.session.SessionCommand;
import androidx.media3.session.SessionResult;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.liskovsoft.smartyoutubetv2.tv.service.PlaybackMediaSessionService;
import androidx.media3.extractor.text.Subtitle;
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector;
import androidx.media3.common.util.Util;
import com.liskovsoft.mediaserviceinterfaces.data.EndScreenItem;
import com.liskovsoft.mediaserviceinterfaces.data.InfoCardItem;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import android.util.Log;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager.PlayerUI;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.ChatReceiver;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.SeekBarSegment;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers.AutoFrameRateController;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView;
import com.liskovsoft.smartyoutubetv2.common.diagnostics.PlayerCommands;
import com.liskovsoft.smartyoutubetv2.common.diagnostics.Plays;
import com.liskovsoft.smartyoutubetv2.common.diagnostics.VideoStart;
import com.liskovsoft.smartyoutubetv2.common.diagnostics.VideoStarts;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.controller.ExoPlayerController;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.other.CensoredWords.Range;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.other.PlayerDiagnostics;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.other.PlayerFactory;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.other.SubtitleManager;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.FormatItem;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.renderer.TvRenderersFactory;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.RestoreTrackSelector;
import com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerClockData;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerTweaksData;
import com.liskovsoft.smartyoutubetv2.common.utils.CompactInfo;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.adapter.VideoGroupObjectAdapter;
import com.liskovsoft.smartyoutubetv2.tv.presenter.CardHold;
import com.liskovsoft.smartyoutubetv2.tv.presenter.CustomListRowPresenter;
import com.liskovsoft.smartyoutubetv2.tv.presenter.ShortsCardPresenter;
import com.liskovsoft.smartyoutubetv2.tv.presenter.VideoCardPresenter;
import com.liskovsoft.smartyoutubetv2.tv.presenter.base.LongClickPresenter;
import com.liskovsoft.smartyoutubetv2.tv.presenter.base.OnItemLongPressedListener;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.GridFragmentHelper;
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.common.UriBackgroundManager;
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.misc.ProgressBarManager;
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks.PlaybackTransportRowPresenter;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.mod.SeekModePlaybackFragment;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.mod.surface.SurfacePlaybackFragmentGlueHost;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.other.Media3PlayerAdapter;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.other.VideoPlayerGlue;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.other.VideoPlayerGlue.OnActionClickedListener;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.previewtimebar.StoryboardSeekDataProvider;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.chat.LiveChatView;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.endscreen.EndScreenView;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.infocard.InfoCardView;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.startgraph.StartGraphView;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.time.CornerClocksKt;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.time.CornerClocksUpdater;
import com.liskovsoft.smartyoutubetv2.tv.util.RowContinuation;
import com.liskovsoft.googlecommon.common.helpers.YouTubeHelper;

import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.Map;
import java.util.Set;

/**
 * Plays selected video, loads playlist and related videos, and delegates playback to
 * {@link VideoPlayerGlue}.
 */
public class PlaybackFragment extends SeekModePlaybackFragment implements PlaybackView {
    /**
     * Shown in place of the video's title (see #holdTitle), null for none
     */
    @Nullable
    private String mHeldTitle;
    private static final String TAG = PlaybackFragment.class.getSimpleName();
    private static final String SELECTED_VIDEO_ID = "SelectedVideoId";
    private static final int SUGGESTIONS_START_INDEX = 1;
    private VideoPlayerGlue mPlayerGlue;
    private Media3PlayerAdapter mPlayerAdapter;
    private ExoPlayer mPlayer;
    /**
     * Why the player was last let go, while its video plays on (see Plays#onPlayerRemade), and when (elapsed realtime): null when it
     * was closed, or made again since
     */
    @Nullable
    private String mReleasedWhy;
    private long mReleasedAtMs;
    private PlaybackPresenter mPlaybackPresenter;
    private ArrayObjectAdapter mRowsAdapter;
    private CustomListRowPresenter mRowPresenter;
    private LongClickPresenter mCardPresenter;
    private LongClickPresenter mShortsPresenter;
    private LongClickPresenter mChaptersPresenter;
    private Map<Integer, VideoGroupObjectAdapter> mVideoGroupAdapters;
    private final RowContinuation mRowContinuation = new RowContinuation();
    private ExoPlayerController mExoPlayerController;
    private PlayerFactory mPlayerInitializer;
    private SubtitleManager mSubtitleManager;
    /**
     * The player let go had shown subtitles (see showSubtitles): the one made after it shows them at once (see createPlayerObjects)
     */
    private boolean mHadSubtitleManager;
    private PlayerDiagnostics mPlayerDiagnostics;
    private UriBackgroundManager mBackgroundManager;
    private RowsSupportFragment mRowsSupportFragment;
    private boolean mIsUIAnimationsEnabled = false;
    /**
     * Whether the top right corner clocks of the video playing show and hide with the controls, by the clocks button (see
     * PlayerUIController). Null: as the setting (see PlayerClockData).
     */
    private Boolean mIsCornerClocksAutoHide;
    /**
     * The alpha the corner clocks were last set to (see updateCornerClocks), -1 for none yet: set at once, not faded
     */
    private float mCornerClocksAlpha = -1;
    private CornerClocksUpdater mCornerClocksUpdater;
    private boolean mIsEngineBlocked;
    // The callback the media session service forwards to (see #createMediaSession), kept to be cleared with the player
    @Nullable
    private MediaSession.Callback mMediaSessionCallback;
    /**
     * A command of the media session this soon after a media key it was given came from that key (see #getMediaSessionSender)
     */
    private static final long MEDIA_KEY_COMMAND_MS = 1_000;
    /**
     * The media key the media session was last given, -1 for none, and when
     */
    private int mMediaKeyCode = -1;
    private long mMediaKeyTimeMs;
    private Boolean mIsControlsShownPreviously;
    private Video mPendingFocus;
    private String mSelectedVideoId;
    private EndScreenView mEndScreen;
    private boolean mHasEndScreen;
    private InfoCardView mInfoCard;
    // Down handled by the cards: their up is too
    private final Set<Integer> mCardKeys = new HashSet<>();

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(null); // trying to fix bug with presets

        if (getContext() == null) {
            throw new IllegalStateException("Can't create PlaybackFragment: the context is null");
        }

        mSelectedVideoId = savedInstanceState != null ? savedInstanceState.getString(SELECTED_VIDEO_ID, null) : null;
        mVideoGroupAdapters = new HashMap<>();
        mBackgroundManager = getLeanbackActivity().getBackgroundManager();
        mBackgroundManager.setBackgroundColor(ContextCompat.getColor(getContext(), R.color.player_background));
        mPlayerInitializer = new PlayerFactory(getContext());

        mPlaybackPresenter = PlaybackPresenter.instance(getContext());
        mPlaybackPresenter.setView(this);
        mExoPlayerController = new ExoPlayerController(getContext(), mPlaybackPresenter);

        // Fix open previous video
        if (mPlaybackPresenter.getVideo() != null) {
            mSelectedVideoId = null;
        }

        initPresenters();
        setupEventListeners();
    }

    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);

        mPlaybackPresenter.onViewInitialized();

        if (mSelectedVideoId != null) {
            mPlaybackPresenter.openVideo(mSelectedVideoId);
        }
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View root = super.onCreateView(inflater, container, savedInstanceState);
        // A new corner, at full alpha
        mCornerClocksAlpha = -1;

        // We should use internal progress manager because it's used in many places like Exo engine etc.
        // ProgressBar.setRootView already called at this moment.
        ProgressBarManager.setup(getProgressBarManager(), (ViewGroup) root);

        mEndScreen = root.findViewById(R.id.end_screen);
        mEndScreen.setFrameView(root.findViewById(R.id.surface_root));
        mEndScreen.setListener(item -> mPlaybackPresenter.onEndScreenItemClicked(item));

        mInfoCard = root.findViewById(R.id.info_card);
        mInfoCard.setFrameView(root.findViewById(R.id.surface_root));
        mInfoCard.setCornerView(root.findViewById(R.id.player_overlay_wrapper));
        mInfoCard.setListener(item -> mPlaybackPresenter.onInfoCardClicked(item));

        return root;
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);

        // Store position in case activity is crashed
        outState.putString(SELECTED_VIDEO_ID, getVideo() != null ? getVideo().videoId : null);
    }

    /**
     * Update background depending what's shown: controls or suggestions
     */
    private void updatePlayerBackground() {
        if (isOverlayShown()) {
            setBackgroundResource(isSuggestionsShown() ? getSuggestionsBackgroundResId() : getControlsBackgroundResId());
        }
    }

    protected int getControlsBackgroundResId() {
        return R.drawable.player_background_controls;
    }

    protected int getSuggestionsBackgroundResId() {
        return R.drawable.player_background_suggestions;
    }

    // NOTE: depending of SDK version Start/Stop may be called with delay (SDK_INT > 23) or not called at all (PIP/Dialogs)!

    /**
     * Not called when using PIP or Dialogs on API >= 24
     */
    @Override
    public void onStart() {
        super.onStart();

        // Fix controls pop-up on Activity start/resume.
        // Should be called on earlier stage.
        hideControlsOverlay(true);

        if (Util.SDK_INT > 23) {
            initializePlayer();
        }
    }

    /**
     * Not called when using PIP or Dialogs on API >= 24
     */
    @Override
    public void onStop() {
        super.onStop();

        if (Util.SDK_INT > 23) {
            maybeReleasePlayer(Plays.REMADE_SCREEN_STOPPED);
        }
    }

    @Override
    public void onResume() {
        super.onResume();

        if ((Util.SDK_INT <= 23 || mPlayer == null)) {
            initializePlayer();
        }

        // NOTE: don't move this into another place! Multiple components rely on it.
        mPlaybackPresenter.onViewResumed();

        showHideWidgets(true); // PIP mode fix
        blockEngine(false); // reset bg mode
        //PlayerFactory.enableAudioFocus(mPlayer, true); // Restore focus after PIP
    }

    @Override
    public void onPause() {
        super.onPause();

        // NOTE: don't move this into another place! Multiple components rely on it.
        mPlaybackPresenter.onViewPaused();

        if (Util.SDK_INT <= 23) {
            maybeReleasePlayer(Plays.REMADE_SCREEN_PAUSED);
        }

        showHideWidgets(false); // PIP mode fix
        //PlayerFactory.enableAudioFocus(mPlayer, false); // Disable focus in PIP
    }

    public void onDispatchKeyEvent(KeyEvent event) {
        // NOP
    }

    public void onDispatchTouchEvent(MotionEvent event) {
        applyTickle(event);
    }

    public void onDispatchGenericMotionEvent(MotionEvent event) {
        applyTickle(event);
    }

    private void applyTickle(MotionEvent event) {
        if (getView() != null && !isOverlayShown()) {
            getView().requestFocus(); // fix mouse DPAD emulation on API 28+
        }

        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            tickle(); // show Player UI
        }

        mPlaybackPresenter.onKeyDown(-1); // reset ui timer
    }

    public void onFinish() {
        if (Util.SDK_INT > 23) {
            maybeReleasePlayer(null);
        }

        mPlaybackPresenter.onFinish();
    }


    /**
     * Keys of the cards over the video, before the player's: up while the end screen's cards or an info card's teaser show and the
     * controls don't moves the focus to them, to the end screen's when both show (unless up is set to change the speed or the volume, or
     * to skip videos). Then they get the arrows, OK and back until they're left (see EndScreenView, InfoCardView); other keys (e.g.
     * play/pause) still go to the player.
     *
     * @return true if consumed
     */
    public boolean dispatchCardKey(KeyEvent event) {
        int keyCode = event.getKeyCode();

        if (event.getAction() == KeyEvent.ACTION_UP) {
            return mCardKeys.remove(keyCode);
        }

        if (event.getAction() != KeyEvent.ACTION_DOWN) {
            return false;
        }

        // A press whose up went to another screen (e.g. OK opened a channel): this one's up is the player's
        if (event.getRepeatCount() == 0) {
            mCardKeys.remove(keyCode);
        }

        boolean hasEndScreen = mEndScreen != null && mEndScreen.hasCards();
        boolean hasInfoCard = mInfoCard != null && mInfoCard.hasCard();

        if (!hasEndScreen && !hasInfoCard) {
            return false;
        }

        boolean handled;

        if (hasEndScreen && mEndScreen.isActive()) {
            handled = mEndScreen.onActiveKeyDown(event);
        } else if (hasInfoCard && mInfoCard.isActive()) {
            handled = mInfoCard.onActiveKeyDown(event);
        } else {
            // The end screen's cards before a teaser: they're what's left of the video
            handled = keyCode == KeyEvent.KEYCODE_DPAD_UP && !isControlsOverlayVisible() && !isDpadUpRemapped()
                    && ((hasEndScreen && mEndScreen.enter()) || (hasInfoCard && mInfoCard.enter()));
        }

        if (handled) {
            mCardKeys.add(keyCode);
        }

        return handled;
    }

    private boolean isDpadUpRemapped() {
        int action = GeneralData.instance(getContext()).getDpadUpDownAction();

        return action == GeneralData.ACTION_SPEED_UP_DOWN || action == GeneralData.ACTION_VOLUME_UP_DOWN
                || getPlayerTweaksData().isQuickSkipVideosAltEnabled() || isDpadUpNextChapter();
    }

    /**
     * Up skips to the next chapter: the player controller has it (see PlayerUIController#handleUpSkip)
     */
    protected boolean isDpadUpNextChapter() {
        Video video = getVideo();

        return getPlayerTweaksData().isQuickSkipChaptersEnabled() && video != null && !video.belongsToShortsGroup();
    }

    /**
     * The cards show over the video, not over the controls or in PIP
     */
    private void updateCards(boolean isControlsVisible) {
        showCards(!isControlsVisible);
    }

    /**
     * The end screen's cards (when it has some) and an info card's teaser (when there's one: its view is empty otherwise)
     */
    private void showCards(boolean show) {
        if (mEndScreen != null) {
            boolean showEndScreen = show && mHasEndScreen;

            if (!showEndScreen) {
                mEndScreen.exit();
            }

            mEndScreen.setVisibility(showEndScreen ? View.VISIBLE : View.INVISIBLE);
        }

        if (mInfoCard != null) {
            if (!show) {
                mInfoCard.exit();
            }

            mInfoCard.setVisibility(show ? View.VISIBLE : View.INVISIBLE);
        }
    }

    @Override
    protected void onSeekPositionChanged(long positionMs) {
        mPlaybackPresenter.onSeekPositionChanged(positionMs);
    }

    public void skipToNext() {
        if (mPlayerGlue != null) {
            mPlayerGlue.next();
        }
    }

    public void skipToPrevious() {
        if (mPlayerGlue != null) {
            mPlayerGlue.previous();
        }
    }

    public void rewind() {
        if (mPlayerGlue != null) {
            mPlayerGlue.rewind();
        }
    }

    public void fastForward() {
        if (mPlayerGlue != null) {
            mPlayerGlue.fastForward();
        }
    }

    private int getPlayerRowIndex() {
        int selectedPosition = 0;

        if (mRowsSupportFragment != null && mRowsSupportFragment.getVerticalGridView() != null) {
            selectedPosition = mRowsSupportFragment.getVerticalGridView().getSelectedPosition();
        }

        return selectedPosition;
    }

    private void setPlayerRowIndex(int index) {
        if (mRowsSupportFragment != null && mRowsSupportFragment.getVerticalGridView() != null) {
            mRowsSupportFragment.getVerticalGridView().setSelectedPosition(index);
        }
    }

    @Override
    public void restartEngine() {
        if (isDetached() || getContext() == null) {
            Log.e(TAG, "Can't restart engine. Seems that player activity is being destroyed.");
            return;
        }

        releasePlayer(Plays.REMADE_ENGINE_RESTART);
        // A start's restart tells its release apart from the player built after it
        VideoStarts.onEngineReleaseEnded();
        // Improve memory usage??? Player may hangs on a second after close
        //Runtime.getRuntime().gc();
        initializePlayer();
    }

    @Override
    public void reloadPlayback() {
        if (mPlayer != null) {
            mPlaybackPresenter.onEngineReleased();
            mPlaybackPresenter.onEngineInitialized();
        }
    }

    /**
     * Internal method. Intended for enclosed Activity.
     */
    /**
     * @param why let go (see Plays#onPlayerRemade), null when the player is closed
     */
    public void maybeReleasePlayer(@Nullable String why) {
        if (isEngineBlocked()) {
            Log.d(TAG, "releasePlayer: Playback activity is blocked. Exiting...");
            return;
        }

        releasePlayer(why);
    }

    /**
     * @param why let go (see Plays#onPlayerRemade), null when the player is closed
     */
    private void releasePlayer(@Nullable String why) {
        if (mPlayer != null) {
            Log.d(TAG, "releasePlayer: Start releasing player engine...");
            mReleasedWhy = why;
            mReleasedAtMs = SystemClock.elapsedRealtime();
            mPlaybackPresenter.onEngineReleased();
            destroyPlayerObjects();
        }
    }

    private void initializePlayer() {
        if (mPlayer != null) {
            Log.d(TAG, "Skip player initialization.");
            return;
        }

        // Made again while its video plays: why it was let go, kept with the play (QNXHB8CA: three in a play, none told why)
        if (mReleasedWhy != null) {
            Plays.onPlayerRemade(mReleasedWhy, SystemClock.elapsedRealtime() - mReleasedAtMs);
            mReleasedWhy = null;
        }

        createPlayerObjects();

        mPlaybackPresenter.setView(this); // replaced by the embed player?
        mPlaybackPresenter.onEngineInitialized();
    }

    private void destroyPlayerObjects() {
        if (mPlayerAdapter != null) {
            mPlayerAdapter.release(); // its listener and position ticker
            mPlayerAdapter = null;
        }
        setAdapter(null); // PlayerGlue->Media3PlayerAdapter->Context memory leak fix
        if (mRowsAdapter != null) {
            mRowsAdapter.clear();
            mRowsAdapter = null;
        }
        // pollution exo SegmentBase.SegmentTimelineElement 3 million allocation and grown after the player reinstantiation
        setPlaybackRow(null);
        setOnPlaybackItemViewClickedListener(null);
        setHostCallback(null);
        setPlaybackSeekUiClient(null);
        setPlaybackRowPresenter(null);
        setOnKeyInterceptListener(null);
        if (mRowsSupportFragment != null && mRowsSupportFragment.getVerticalGridView() != null) {
            mRowsSupportFragment.getVerticalGridView().setAdapter(null);
            mRowsSupportFragment.getBridgeAdapter().clear();
            mRowsSupportFragment.getBridgeAdapter().getPresenterMapper().clear();
            mRowsSupportFragment = null;
        }
        if (mMediaSessionCallback != null) {
            // The session itself lives in the service (see PlaybackMediaSessionService): only the callback is this fragment's
            PlaybackMediaSessionService.clearCallback(mMediaSessionCallback);
            mMediaSessionCallback = null;
        }
        if (mPlayerGlue != null) {
            ((PlaybackTransportRowPresenter) mPlayerGlue.getPlaybackRowPresenter()).setOnActionLongClickedListener(null);
            ((PlaybackTransportRowPresenter) mPlayerGlue.getPlaybackRowPresenter()).setOnActionClickedListener(null);
            mPlayerGlue.getPlayerAdapter().onDetachedFromHost();
            mPlayerGlue.setHost(null);
            mPlayerGlue = null;
        }
        if (mPlayerDiagnostics != null) {
            mPlayerDiagnostics.show(false);
            mPlayerDiagnostics = null;
        }
        mPlayerInitializer.release();
        onPlayerReleased();
        // Fix access calls when player isn't initialized
        mExoPlayerController.release();
        mPlayer = null;
        mHadSubtitleManager = mSubtitleManager != null;
        mSubtitleManager = null;
    }

    private void createPlayerObjects() {
        // NOTE: position matters!

        createPlayer();

        createPlayerGlue();

        // Made when subtitles are first shown (see showSubtitles), which a restart of the engine doesn't do: onViewResumed doesn't
        // come, and the subtitles stayed gone until a dialog closed
        if (mHadSubtitleManager) {
            createSubtitleManager();
        }

        //createDebugManager();

        createMediaSession();

        initializePlayerRows();

        initializeGlobalClock();

        initializeGlobalEndingTime();

        initializeCornerClocks();

        initializePixelRatio();
    }

    private void createPlayer() {
        // Use default or pass your bandwidthMeter here: bandwidthMeter = new DefaultBandwidthMeter.Builder(getContext()).build()
        DefaultTrackSelector trackSelector = new RestoreTrackSelector(getContext());
        mExoPlayerController.setTrackSelector(trackSelector);

        TvRenderersFactory renderersFactory = new TvRenderersFactory(getContext());
        mPlayer = mPlayerInitializer.createPlayer(getContext(), renderersFactory, trackSelector);
        // The video is decoded onto the SurfaceView (or TextureView) of the playback layout: Media3 follows its
        // holder's lifecycle itself (surface made, changed, destroyed)
        View videoSurface = getSurfaceView();
        if (videoSurface instanceof SurfaceView) {
            mPlayer.setVideoSurfaceView((SurfaceView) videoSurface);
        } else if (videoSurface instanceof TextureView) {
            mPlayer.setVideoTextureView((TextureView) videoSurface);
        }
        mPlayer.addListener(new Player.Listener() {
            @Override
            public void onRenderedFirstFrame() {
                PlaybackFragment.this.onRenderedFirstFrame();
            }
        });

        mExoPlayerController.setPlayer(mPlayer);
        mExoPlayerController.setVideoRenderer(renderersFactory.getVideoRenderer());
        renderersFactory.getSentenceSubtitles().setPlayer(mPlayer);
        mExoPlayerController.setSentenceSubtitles(renderersFactory.getSentenceSubtitles());

        onPlayerCreated(mPlayer);
    }

    /**
     * The player was made (or remade, see #restartEngine): skins that host their own surface or
     * controls hook here.
     */
    protected void onPlayerCreated(ExoPlayer player) {
    }

    /**
     * The player is about to be let go: the counterpart of {@link #onPlayerCreated}.
     */
    protected void onPlayerReleased() {
    }

    /**
     * The video surface shows the first frame of the current source: the last frame of the video before is no longer under the cover
     * (see #resetPlayerState)
     */
    protected void onRenderedFirstFrame() {
        if (mBackgroundManager != null) {
            mBackgroundManager.uncoverSurface();
        }
    }

    /**
     * The user's seek, by the player's controls, a key of the remote or the media session: back on a live stream that can't be
     * rewound (see ExoPlayerController#isRewindRefused) it isn't made, and the user is told why nothing moved. A rewind of a "Station"
     * held its picture for 3.8 s and played on from the live edge, with nothing said (upstream SmartTube #6597).
     *
     * @return whether it was refused
     */
    private boolean refuseRewind(String source, long positionMs) {
        if (mExoPlayerController == null || !mExoPlayerController.isRewindRefused(positionMs)) {
            return false;
        }

        PlayerCommands.onSeekRefused(source, positionMs);
        MessageHelpers.showMessage(getContext(), com.liskovsoft.smartyoutubetv2.common.R.string.msg_live_no_rewind);

        return true;
    }

    private void createPlayerGlue() {
        // Its callbacks come from the player's events, and only the position is ticked while playing (see Media3PlayerAdapter):
        // Media3's LeanbackPlayerAdapter polls every UPDATE_DELAY_MS for the whole playback.
        Media3PlayerAdapter playerAdapter = new Media3PlayerAdapter(mPlayer);
        mPlayerAdapter = playerAdapter;
        // Its plays, pauses and seeks are told and a rewind past a live stream's start refused by the glue itself (see
        // PlaybackBaseControlGlue): the adapter has no control dispatcher to tell them by.

        OnActionClickedListener playerActionListener = new PlayerActionListener();
        mPlayerGlue = onCreatePlayerGlue(getContext(), playerAdapter, playerActionListener); // NOTE: possible context memory leak
        mPlayerGlue.setSeekRefuser(positionMs -> refuseRewind(PlayerCommands.SOURCE_APP, positionMs));
        mPlayerGlue.setHost(new SurfacePlaybackFragmentGlueHost(this));
        mPlayerGlue.setSeekEnabled(true);
        mPlayerGlue.setControlsOverlayAutoHideEnabled(false); // don't show controls on some player events like play/pause/end
        StoryboardSeekDataProvider.setSeekProvider(mPlayerGlue);
        hideControlsOverlay(true); // fix player ui not synced correctly

        mIsUIAnimationsEnabled = getPlayerTweaksData().isUIAnimationsEnabled();

        mExoPlayerController.setPlayerView(mPlayerGlue);
    }

    protected VideoPlayerGlue onCreatePlayerGlue(Context context, PlayerAdapter playerAdapter, OnActionClickedListener actionListener) {
        return new VideoPlayerGlue(context, playerAdapter, actionListener);
    }

    private void createSubtitleManager() {
        if (getView() == null || mPlayer == null) {
            return;
        }

        if (mSubtitleManager == null) {
            mSubtitleManager = new SubtitleManager(getView().findViewById(R.id.leanback_subtitles));

            // subs renderer: Media3 has no text component to add an output to, the player's cue events are forwarded instead
            mPlayer.addListener(new Player.Listener() {
                @Override
                public void onCues(androidx.media3.common.text.CueGroup cueGroup) {
                    mSubtitleManager.onCues(cueGroup);
                }
            });
        }
    }

    private void createDebugManager() {
        if (getView() == null) {
            return;
        }

        if (mPlayerDiagnostics == null) {
            mPlayerDiagnostics = new PlayerDiagnostics(getView().findViewById(R.id.debug_view_group), mPlayer, mPlayerInitializer);
            mPlayerDiagnostics.setVideoRenderer(mExoPlayerController.getVideoRenderer());
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();

        if (mCornerClocksUpdater != null) {
            mCornerClocksUpdater.setEnabled(false);
        }
    }

    private void initializeGlobalClock() {
        if (getView() == null) {
            return;
        }

        ComposeView clocks = getView().findViewById(R.id.player_corner_clocks);

        if (clocks == null) {
            return;
        }

        if (mCornerClocksUpdater == null) {
            mCornerClocksUpdater = new CornerClocksUpdater(getContext());
            CornerClocksKt.setCornerClocksContent(clocks, mCornerClocksUpdater);
        }

        mCornerClocksUpdater.setShowClock(isCornerClockEnabled());
        updateCornerClocksUpdater();
    }

    /** A skin can keep the corner clock on whatever the setting says (see ModernPlaybackFragment). */
    protected boolean isCornerClockEnabled() {
        return getPlayerData().isGlobalClockEnabled();
    }

    /** A skin can keep the ending time on whatever the setting says (see ModernPlaybackFragment). */
    protected boolean isCornerEndingTimeEnabled() {
        return getPlayerData().isGlobalEndingTimeEnabled();
    }

    private void initializeGlobalEndingTime() {
        if (mCornerClocksUpdater == null) {
            return;
        }

        mCornerClocksUpdater.setShowEnding(isCornerEndingTimeEnabled());
        updateCornerClocksUpdater();
    }

    private void updateCornerClocksUpdater() {
        if (mCornerClocksUpdater != null) {
            mCornerClocksUpdater.setEnabled(mCornerClocksUpdater.getShowClock()
                    || mCornerClocksUpdater.getShowEnding());
        }
    }

    private void initializeCornerClocks() {
        mCornerClocksAlpha = -1;
        updateCornerClocks();
        // A new glue (e.g. an engine restart) starts with its button off: the video's state goes on
        setButtonState(com.liskovsoft.smartyoutubetv2.common.R.id.action_clocks, isCornerClocksAutoHide() ? PlayerUI.BUTTON_ON : PlayerUI.BUTTON_OFF);
    }

    private boolean isCornerClocksAutoHide() {
        if (mIsCornerClocksAutoHide != null) {
            return mIsCornerClocksAutoHide;
        }

        return getContext() != null && PlayerClockData.instance(getContext()).isAutoHideEnabled();
    }

    /**
     * The top right corner clocks (see initializeGlobalClock) show and hide with the controls when they auto-hide (see
     * PlayerClockData, and the clocks button for the video playing). By the alpha of the corner, not its visibility: what goes
     * below them, the quality info of the modern controls (see ModernPlaybackFragment.placeAdditionalInfo) and the info card (see
     * InfoCardView), stays where it is.
     */
    private void updateCornerClocks() {
        View root = getView();
        View corner = root != null ? root.findViewById(R.id.player_overlay_wrapper) : null;

        if (corner == null || getContext() == null) {
            return;
        }

        boolean shown = isControlsOverlayVisible() || !isCornerClocksAutoHide();
        float alpha = shown ? 1 : 0;

        // Called many times with the controls (see showControlsOverlay)
        if (alpha == mCornerClocksAlpha) {
            return;
        }

        // As the controls: no fade when the fragment isn't resumed (see PlaybackSupportFragment.showControlsOverlay)
        boolean fade = mCornerClocksAlpha != -1 && mIsUIAnimationsEnabled && isResumed();
        mCornerClocksAlpha = alpha;
        corner.animate().cancel();

        if (fade) {
            int durationMs = getResources().getInteger(shown
                    ? androidx.leanback.R.integer.lb_playback_controls_fade_in_ms : androidx.leanback.R.integer.lb_playback_controls_fade_out_ms);
            corner.animate().alpha(alpha).setDuration(durationMs)
                    .setInterpolator(AnimationUtils.loadInterpolator(getContext(), shown
                            ? com.google.android.material.R.interpolator.m3_sys_motion_easing_emphasized_decelerate
                            : com.google.android.material.R.interpolator.m3_sys_motion_easing_emphasized_accelerate))
                    .start();
        } else {
            corner.setAlpha(alpha);
        }
    }

    @Override
    public void setCornerClocksAutoHide(boolean autoHide) {
        mIsCornerClocksAutoHide = autoHide;
        updateCornerClocks();
    }

    private void initializePixelRatio() {
        setPixelRatio(getPlayerTweaksData().getPixelRatio());
    }

    private void createMediaSession() {
        if (VERSION.SDK_INT <= 19 || getContext() == null) {
            // Fix Android 4.4 bug: java.lang.IllegalArgumentException: MediaButtonReceiver component may not be null
            return;
        }

        // NOTE: No way to disable only a notifications. We need to disable the media session instead: with no session, the
        // system shows none and routes no media keys to this player. Media3's session has no setActive to merely deactivate it.
        if (getPlayerTweaksData().isPlaybackNotificationsDisabled()) {
            return;
        }

        // The session lives in the service (see PlaybackMediaSessionService): system controls connect there even while
        // this fragment is stopped. Started here, while in the foreground.
        Context appContext = getContext().getApplicationContext();
        appContext.startService(new Intent(appContext, PlaybackMediaSessionService.class));

        mMediaSessionCallback = new MediaSession.Callback() {
                    // Next and previous are the app's queue, not the player's timeline's (a single item): taken here.
                    // A play or pause in the AFR window is refused (see below), the rest told for a failure (see PlayerCommands).
                    @Override
                    public int onPlayerCommandRequest(MediaSession session, MediaSession.ControllerInfo controller, int command) {
                        if (command == Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM) {
                            mPlaybackPresenter.onNextClicked();
                            return 0;
                        } else if (command == Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM) {
                            mPlaybackPresenter.onPreviousClicked();
                            return 0;
                        }

                        Player player = session.getPlayer();

                        if (command == Player.COMMAND_PLAY_PAUSE) {
                            // Fix exoplayer pause when switching AFR. The code seems buggy.
                            // It's tied to activity state transitioning because window has different mode.
                            // NOTE: may be a problems with background playback or bluetooth button events
                            if (System.currentTimeMillis() - getPlayerData().getAfrSwitchTimeMs() < 5_000) {
                                return 0;
                            }

                            // E.g. a Bluetooth speaker's play (AVRCP), for a failure and for the video's play (see PlayerCommands), with what
                            // told the session
                            boolean targetPlayWhenReady = !player.getPlayWhenReady();

                            if (player.getPlayWhenReady() != targetPlayWhenReady) {
                                PlayerCommands.onPlayWhenReady(targetPlayWhenReady, PlayerCommands.SOURCE_MEDIA_SESSION, getMediaSessionSender(),
                                        player.getCurrentPosition());
                            }
                        }

                        // A seek's target isn't told to this callback, so neither its refusal nor its telling can be by position.
                        return command;
                    }

                    // A media key given to the session: the command it makes of it comes right after (see getMediaSessionSender). Handled as
                    // before, but Play/Pause in a dialog (see togglePlayInDialog).
                    @Override
                    public boolean onMediaButtonEvent(MediaSession session, MediaSession.ControllerInfo controller, Intent mediaButtonIntent) {
                        KeyEvent event = null;

                        if (mediaButtonIntent != null) {
                            event = mediaButtonIntent.getParcelableExtra(Intent.EXTRA_KEY_EVENT);
                        }

                        // Its press is what the session makes a command of: its release, told here too, would name the next command after it
                        if (event != null && event.getAction() == KeyEvent.ACTION_DOWN) {
                            mMediaKeyCode = event.getKeyCode();
                            mMediaKeyTimeMs = SystemClock.elapsedRealtime();
                        }

                        return event != null && togglePlayInDialog(session.getPlayer(), event);
                    }

                    // The custom layout's Next/Previous buttons (see PlaybackMediaSessionService): the app's queue, as the
                    // seek-to-next/previous commands above are taken.
                    @Override
                    public ListenableFuture<SessionResult> onCustomCommand(MediaSession session, MediaSession.ControllerInfo controller,
                                                                           SessionCommand command, Bundle args) {
                        if (PlaybackMediaSessionService.COMMAND_NEXT.equals(command)) {
                            mPlaybackPresenter.onNextClicked();
                            return Futures.immediateFuture(new SessionResult(SessionResult.RESULT_SUCCESS));
                        } else if (PlaybackMediaSessionService.COMMAND_PREVIOUS.equals(command)) {
                            mPlaybackPresenter.onPreviousClicked();
                            return Futures.immediateFuture(new SessionResult(SessionResult.RESULT_SUCCESS));
                        }

                        return MediaSession.Callback.super.onCustomCommand(session, controller, command, args);
                    }
                };

        PlaybackMediaSessionService.setCallback(mMediaSessionCallback);
        PlaybackMediaSessionService.setPlayer(mPlayer);

        updateMediaSessionMetadata();
    }

    /**
     * The video's title and artwork for the media session's notifications and media controls: on the MediaItem of the source (see
     * PlayerMediaSourceFactory), which the session reads.
     */
    private void updateMediaSessionMetadata() {
        Video video = getVideo();

        if (mExoPlayerController == null || mPlayer == null || video == null) {
            return;
        }

        MediaMetadata.Builder builder = new MediaMetadata.Builder()
                .setTitle(video.getTitleFull())
                .setDisplayTitle(video.getTitleFull())
                .setArtist(video.getAuthor())
                .setAlbumTitle(video.getSecondTitleFull());

        if (video.getCardImageUrl() != null) {
            builder.setArtworkUri(android.net.Uri.parse(video.getCardImageUrl()));
        }

        mPlayer.setPlaylistMetadata(builder.build());
    }

    /**
     * The Play/Pause key while a dialog is in front of the player (comments, the quality settings, add to playlist…): it reaches the
     * media session, which takes two quick presses as "next" (the framework does from Android 8.1, MediaSessionCompat before), so the
     * video was skipped. There each press plays or pauses. Elsewhere (in the background, picture-in-picture, a headset) two presses
     * still skip, and an ended video is left to the session's play, which starts it again from its start.
     *
     * @return the key is taken
     */
    private boolean togglePlayInDialog(Player player, KeyEvent event) {
        if (event.getKeyCode() != KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE && event.getKeyCode() != KeyEvent.KEYCODE_HEADSETHOOK) {
            return false;
        }

        Context context = getContext();

        if (context == null || player.getPlaybackState() == Player.STATE_ENDED || !AppDialogPresenter.instance(context).isDialogShown()) {
            return false;
        }

        // Its release is taken too, as the press was
        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
            boolean targetPlayWhenReady = !player.getPlayWhenReady();
            PlayerCommands.onPlayWhenReady(targetPlayWhenReady, PlayerCommands.SOURCE_MEDIA_SESSION, getMediaSessionSender(),
                    player.getCurrentPosition());
            player.setPlayWhenReady(targetPlayWhenReady);
        }

        return true;
    }

    /**
     * What told the media session the command it's giving now, in one of its callbacks: the package of the app that did ("android"
     * for the system, e.g. HDMI-CEC pausing the sessions when the device stops being the active source), then the media key when it
     * came as one, e.g. "android KEYCODE_MEDIA_PAUSE". Null when not known. Six pauses came from the media session about every 64.5 s
     * with nothing to say from what (QYZPW0FN).
     */
    @Nullable
    private String getMediaSessionSender() {
        String sender = null;

        try {
            MediaSession session = PlaybackMediaSessionService.getSessionInstance();
            MediaSession.ControllerInfo info = session != null ? session.getControllerForCurrentRequest() : null;
            sender = info != null ? info.getPackageName() : null;
        } catch (RuntimeException e) {
            // Not in a callback of the session: nobody to name
        }

        if (mMediaKeyCode != -1 && SystemClock.elapsedRealtime() - mMediaKeyTimeMs <= MEDIA_KEY_COMMAND_MS) {
            String key = KeyEvent.keyCodeToString(mMediaKeyCode);
            sender = sender != null ? sender + " " + key : key;
        }

        // Its command is this one: the next isn't the key's
        mMediaKeyCode = -1;

        return sender;
    }

    private void initializePlayerRows() {
        mRowsSupportFragment = (RowsSupportFragment) getChildFragmentManager().findFragmentById(
                R.id.playback_controls_dock);

        /*
         * To add a new row to the mPlayerAdapter and not lose the controls row that is provided by the
         * glue, we need to compose a new row with the controls row and our related videos row.
         *
         * We start by creating a new {@link ClassPresenterSelector}. Then add the controls row from
         * the media player glue, then add the related videos row.
         */
        ClassPresenterSelector presenterSelector = new ClassPresenterSelector();
        presenterSelector.addClassPresenter(
                mPlayerGlue.getControlsRow().getClass(), mPlayerGlue.getPlaybackRowPresenter());
        presenterSelector.addClassPresenter(ListRow.class, mRowPresenter);

        mRowsAdapter = new ArrayObjectAdapter(presenterSelector);

        // player controls row
        mRowsAdapter.add(mPlayerGlue.getControlsRow());

        setAdapter(mRowsAdapter);
    }

    private void initPresenters() {
        // Shared by the rows and their cards, so all bound together shows together
        CardHold imageHold = new CardHold();
        mRowPresenter = new CustomListRowPresenter(getRowFocusZoomFactor(), isRowFocusDimmerEnabled()) {
            @Override
            protected RowPresenter.ViewHolder createRowViewHolder(ViewGroup parent) {
                RowPresenter.ViewHolder holder = super.createRowViewHolder(parent);
                onRowViewHolderCreated(holder);
                return holder;
            }

            @Override
            protected void onBindRowViewHolder(RowPresenter.ViewHolder holder, Object item) {
                super.onBindRowViewHolder(holder, item);

                focusPendingSuggestedItem(holder);
            }

            @Override
            protected void onRowViewSelected(RowPresenter.ViewHolder holder, boolean selected) {
                super.onRowViewSelected(holder, selected);

                updatePlayerBackground();

                // Don't select the pending item here because multiple items will be focused.
                //if (selected) {
                //    focusPendingSuggestedItem();
                //}
            }
        };
        mRowPresenter.enableImageHold(imageHold);
        mRowPresenter.enableChildRoundedCorners(getMainUIData().isUiTweakEnabled(MainUIData.UI_TWEAK_ROUNDED_CORNERS));
        onRowPresenterCreated(mRowPresenter);

        mCardPresenter = onCreateCardPresenter(imageHold);
        mShortsPresenter = onCreateShortsPresenter(imageHold);
        mChaptersPresenter = onCreateChaptersPresenter(imageHold);
    }

    protected int getRowFocusZoomFactor() {
        return ViewUtil.FOCUS_ZOOM_FACTOR;
    }

    protected boolean isRowFocusDimmerEnabled() {
        return ViewUtil.FOCUS_DIMMER_ENABLED;
    }

    /**
     * Called once the suggestions row presenter is created, before any row is bound.
     */
    protected void onRowPresenterCreated(ListRowPresenter presenter) {
        // NOP
    }

    /**
     * Called for every suggestions row view holder.
     */
    protected void onRowViewHolderCreated(RowPresenter.ViewHolder holder) {
        // NOP
    }

    /**
     * @param imageHold shared by the rows and their cards, so all bound together shows together (see CardHold)
     */
    protected LongClickPresenter onCreateCardPresenter(CardHold imageHold) {
        VideoCardPresenter presenter = new VideoCardPresenter();
        presenter.enableImageHold(imageHold);
        return presenter;
    }

    protected LongClickPresenter onCreateShortsPresenter(CardHold imageHold) {
        ShortsCardPresenter presenter = new ShortsCardPresenter();
        presenter.enableImageHold(imageHold);
        return presenter;
    }

    /**
     * Presenter of the chapters row. Null to use the card presenter.
     */
    protected LongClickPresenter onCreateChaptersPresenter(CardHold imageHold) {
        return null;
    }

    private void setupEventListeners() {
        setOnItemViewClickedListener(new ItemViewClickedListener());
        setOnItemViewSelectedListener(new ItemViewSelectedListener());
        mCardPresenter.setOnItemViewLongPressedListener(new ItemViewLongPressedListener());
        mShortsPresenter.setOnItemViewLongPressedListener(new ItemViewLongPressedListener());
        if (mChaptersPresenter != null) {
            mChaptersPresenter.setOnItemViewLongPressedListener(new ItemViewLongPressedListener());
        }
    }

    private final class ItemViewLongPressedListener implements OnItemLongPressedListener {
        @Override
        public void onItemLongPressed(
                Presenter.ViewHolder itemViewHolder,
                Object item) {

            if (item instanceof Video) {
                mPlaybackPresenter.onSuggestionItemLongClicked((Video) item);
            }
        }
    }

    private final class ItemViewClickedListener implements androidx.leanback.widget.OnItemViewClickedListener {
        @Override
        public void onItemClicked(
                Presenter.ViewHolder itemViewHolder,
                Object item,
                RowPresenter.ViewHolder rowViewHolder,
                Row row) {

            if (item instanceof Video) {
                mPlaybackPresenter.onSuggestionItemClicked((Video) item);
            }
        }
    }

    private final class ItemViewSelectedListener implements OnItemViewSelectedListener {
        @Override
        public void onItemSelected(Presenter.ViewHolder itemViewHolder, Object item,
                                   RowPresenter.ViewHolder rowViewHolder, Row row) {
            if (item instanceof Video) {
                mBackgroundManager.setBackgroundFrom((Video) item);

                checkScrollEnd((Video)item);
            }
        }

        private void checkScrollEnd(Video item) {
            for (VideoGroupObjectAdapter adapter : mVideoGroupAdapters.values()) {
                int index = adapter.indexOf(item);

                if (index != -1) {
                    int continuation = mRowContinuation.onItemSelected(adapter, index);
                    if (continuation == RowContinuation.END) {
                        mPlaybackPresenter.onScrollEnd(item);
                    } else if (continuation == RowContinuation.NEAR_END) {
                        mPlaybackPresenter.onScrollNearEnd(item);
                    }
                    break;
                }
            }
        }
    }

    private class PlayerActionListener implements VideoPlayerGlue.OnActionClickedListener {
        @Override
        public void onPrevious() {
            mPlaybackPresenter.onPreviousClicked();
        }

        @Override
        public void onNext() {
            mPlaybackPresenter.onNextClicked();
        }

        @Override
        public void onLive() {
            mPlaybackPresenter.onLiveClicked();
        }

        @Override
        public void onPlay() {
            mPlaybackPresenter.onPlayClicked();
        }

        @Override
        public void onPause() {
            mPlaybackPresenter.onPauseClicked();
        }

        @Override
        public void onAction(int actionId, int actionIndex) {
            mPlaybackPresenter.onButtonClicked(actionId, actionIndex);
        }

        @Override
        public void onLongAction(int actionId, int actionIndex) {
            mPlaybackPresenter.onButtonLongClicked(actionId, actionIndex);
        }

        @Override
        public void onTopEdgeFocused() {
            showOverlay(false);
        }

        @Override
        public boolean onKeyDown(int keyCode) {
            return mPlaybackPresenter.onKeyDown(keyCode);
        }

        @Override
        public void onSeekUiChanged() {
            mPlaybackPresenter.onSeekUiChanged();
        }
    }

    // Begin Ui events

    @Override
    public void setVideo(Video video) {
        mExoPlayerController.setVideo(video);

        if (mPlayerGlue != null && video != null) {
            // Preserve player formatting. A title held (see #holdTitle) stays.
            mPlayerGlue.setTitle(mHeldTitle != null ? mHeldTitle : getVideoTitle(video));
            mPlayerGlue.setSubtitle(video.getSecondTitleFull() != null ? createSubtitle(video) : "...");
            mPlayerGlue.setVideo(video);
        }

        updateMediaSessionMetadata();
    }

    @Override
    public void showBackground(String url) {
        mBackgroundManager.showBackground(url);
    }

    @Override
    public void showBackgroundColor(int colorResId) {
        mBackgroundManager.showBackgroundColor(colorResId);
    }

    private CharSequence createSubtitle(Video video) {
        CharSequence result = video.isShorts ? CompactInfo.compact(getShortInfo(video)) : withViewsIcon(video, video.getSecondTitleFull());

        if (getContext() != null && video.isLive) {
            result = TextUtils.concat( result, " ", Video.TERTIARY_TEXT_DELIM, " ", Utils.color(getContext().getString(com.liskovsoft.smartyoutubetv2.common.R.string.badge_live), ContextCompat.getColor(getContext(), com.liskovsoft.smartyoutubetv2.common.R.color.red)));
        }

        if (getContext() != null && video.likeCount != null) {
            result = TextUtils.concat(result, " ", Video.TERTIARY_TEXT_DELIM, " ", metaIcon(R.drawable.modern_ic_thumb_up), " ", video.likeCount);
        }

        if (getContext() != null && video.dislikeCount != null) {
            result = TextUtils.concat(result, " ", Video.TERTIARY_TEXT_DELIM, " ", metaIcon(R.drawable.modern_ic_thumb_down), " ", video.dislikeCount);
        }

        // Always, unlike the likes and dislikes (Show likes/dislikes count). Before the subscribers: the modern player cuts
        // the end of a line too long to fit. Kept in one piece where the count has a space (e.g. "1,1 тыс.").
        if (getContext() != null && video.commentCount != null) {
            result = TextUtils.concat(result, " ", Video.TERTIARY_TEXT_DELIM, " ", metaIcon(R.drawable.modern_ic_chat), " ", video.commentCount.replace(" ", Helpers.NON_BREAKING_SPACE));
        }

        // A collaboration's would be the uploader's alone: each channel's is in the Collaborators panel (see CollaboratorsPresenter)
        if (getContext() != null && video.subscriberCount != null && !video.hasCollaborators()) {
            result = TextUtils.concat(result, " ", Video.TERTIARY_TEXT_DELIM, " ", metaIcon(R.drawable.modern_ic_group), " ", video.subscriberCount.replaceAll("(?i)[\\s\\u00A0]+subscribers?$", "").replace(" ", Helpers.NON_BREAKING_SPACE));
        }

        return result;
    }

    // The views segment of the line ("23M views", "No views")
    private static final Pattern VIEWS_PART = Pattern.compile("(?i)^(no|[0-9][0-9.,]*[kmb]?)[\\s\\u00A0]+views?$");

    /**
     * The full metadata line (not a short's, whose segments are compacted differently): the date as
     * the age YouTube shows ("Nov 10, 2014" becomes "1y"), the views behind their play icon and the
     * verified check after the channel's name.
     */
    private CharSequence withViewsIcon(Video video, CharSequence full) {
        if (full == null || getContext() == null) {
            return full;
        }

        String[] parts = full.toString().split(" " + Video.TERTIARY_TEXT_DELIM + " ", -1);
        List<CharSequence> segments = new ArrayList<>();

        for (String part : parts) {
            String bare = CompactInfo.withoutDatePrefix(part);
            if (VIEWS_PART.matcher(bare).matches()) {
                segments.add(TextUtils.concat(metaIcon(R.drawable.modern_ic_play_arrow), " ", bare.replaceAll("(?i)[\\s\\u00A0]+views?$", "")));
            } else if (CompactInfo.hasAge(bare)) {
                // The date alone, as the full age: the channel and the other segments are left as they are
                segments.add(CompactInfo.fullAge(bare));
            } else if (video.isVerified && isChannelSegment(bare, video)) {
                segments.add(TextUtils.concat(bare, " ", metaIcon(R.drawable.modern_ic_check_circle_filled)));
            } else {
                segments.add(bare);
            }
        }

        CharSequence[] joined = new CharSequence[Math.max(segments.size() * 2 - 1, 0)];

        for (int i = 0; i < segments.size(); i++) {
            joined[i * 2] = segments.get(i);

            if (i + 1 < segments.size()) {
                joined[i * 2 + 1] = " " + Video.TERTIARY_TEXT_DELIM + " ";
            }
        }

        return TextUtils.concat(joined);
    }

    /**
     * The channel of the line: its author as the line shows it (the channel comes first, see YouTubeHelper.createInfo).
     */
    private static boolean isChannelSegment(String part, Video video) {
        String author = video.getAuthor();

        return author != null && Helpers.equals(part, author);
    }

    // Roboto's cap height: the height of the digits the metadata icons sit next to
    private static final float META_CAP_HEIGHT_RATIO = 0.72f;

    // The optical gap each side of a metadata glyph, as a share of its box: the placeholder is as
    // wide as the ink plus it, so the gap doesn't change with the glyph's ink width.
    private static final float META_ICON_PADDING_RATIO = 0.1f;

    // The box an icon's ink is measured in: 256 steps over the glyph's grid put an edge within
    // 1 / 256 of it, a tenth of a pixel at the line's size.
    private static final int META_ICON_MEASURE_SIZE = 256;

    // What a glyph fills of its box (see measureMetaIconInk), by drawable: drawn again for every span otherwise.
    private static final SparseArray<float[]> META_ICON_INK = new SparseArray<>();

    /**
     * The ink of a glyph in its box: left, top, right and bottom as shares of it. The drawable's own
     * viewport isn't readable from it, and the bounds of its path data include the control points of
     * curves the ink doesn't reach, so it is drawn once into a small alpha bitmap and scanned. Material
     * symbols fill 62-93% of their grid, each differently, so one box size made thumbs and chat a third
     * taller than the digits.
     */
    private static float[] measureMetaIconInk(int resId, Drawable drawable) {
        float[] ink = META_ICON_INK.get(resId);

        if (ink != null) {
            return ink;
        }

        Bitmap bitmap = Bitmap.createBitmap(META_ICON_MEASURE_SIZE, META_ICON_MEASURE_SIZE, Bitmap.Config.ALPHA_8);
        Canvas canvas = new Canvas(bitmap);
        Rect oldBounds = new Rect(drawable.getBounds());

        drawable.setBounds(0, 0, META_ICON_MEASURE_SIZE, META_ICON_MEASURE_SIZE);
        drawable.draw(canvas);
        drawable.setBounds(oldBounds);

        int[] pixels = new int[META_ICON_MEASURE_SIZE * META_ICON_MEASURE_SIZE];
        bitmap.getPixels(pixels, 0, META_ICON_MEASURE_SIZE, 0, 0, META_ICON_MEASURE_SIZE, META_ICON_MEASURE_SIZE);

        int left = META_ICON_MEASURE_SIZE;
        int top = META_ICON_MEASURE_SIZE;
        int right = 0;
        int bottom = 0;

        for (int y = 0; y < META_ICON_MEASURE_SIZE; y++) {
            for (int x = 0; x < META_ICON_MEASURE_SIZE; x++) {
                // Half-covered pixels on: the edge is the middle of the last one, within half a step
                if ((pixels[y * META_ICON_MEASURE_SIZE + x] >>> 24) >= 128) {
                    left = Math.min(left, x);
                    top = Math.min(top, y);
                    right = Math.max(right, x + 1);
                    bottom = Math.max(bottom, y + 1);
                }
            }
        }

        ink = new float[] {
            left / (float) META_ICON_MEASURE_SIZE,
            top / (float) META_ICON_MEASURE_SIZE,
            right / (float) META_ICON_MEASURE_SIZE,
            bottom / (float) META_ICON_MEASURE_SIZE,
        };
        META_ICON_INK.put(resId, ink);

        return ink;
    }

    /**
     * The icons of the metadata line (views, subscribers, like, dislike, comments): the same vectors as the
     * action buttons, tinted as its text. Sized so the glyph's ink is as tall as the digits and placed with
     * its ink on the cap-height band above the baseline, so it sits next to the text like a character.
     */
    private CharSequence metaIcon(int resId) {
        Drawable drawable = ContextCompat.getDrawable(getContext(), resId);
        if (drawable == null) {
            return "";
        }

        drawable = drawable.mutate();
        DrawableCompat.setTint(drawable, ContextCompat.getColor(getContext(), R.color.modern_player_meta_text));

        SpannableString result = new SpannableString(" ");
        result.setSpan(new MetaIconSpan(resId, drawable, measureMetaIconInk(resId, drawable)), 0, result.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);

        return result;
    }

    /**
     * A metadata glyph of the line (see metaIcon): the icon resource and the ink of its glyph in the
     * box. A Compose renderer of the same line (see ModernPlayerTopBar) draws it as the span does.
     */
    public interface MetaIcon {
        int getIconResId();
        float getInkLeft();
        float getInkTop();
        float getInkRight();
        float getInkBottom();
    }

    /**
     * A metadata glyph drawn beside the text: the ink of the glyph takes the cap height of the
     * surrounding text and sits on the baseline, in a placeholder as wide as the ink plus one
     * optical padding each side.
     */
    private static final class MetaIconSpan extends ReplacementSpan implements MetaIcon {
        private final int mIconResId;
        private final Drawable mDrawable;
        private final float mInkLeft;
        private final float mInkTop;
        private final float mInkRight;
        private final float mInkBottom;
        private int mSize;
        private int mWidth;
        private int mPadding;

        MetaIconSpan(int iconResId, Drawable drawable, float[] inkBounds) {
            mIconResId = iconResId;
            mDrawable = drawable;
            mInkLeft = inkBounds[0];
            mInkTop = inkBounds[1];
            mInkRight = inkBounds[2];
            mInkBottom = inkBounds[3];
        }

        @Override
        public int getIconResId() {
            return mIconResId;
        }

        @Override
        public float getInkLeft() {
            return mInkLeft;
        }

        @Override
        public float getInkTop() {
            return mInkTop;
        }

        @Override
        public float getInkRight() {
            return mInkRight;
        }

        @Override
        public float getInkBottom() {
            return mInkBottom;
        }

        @Override
        public int getSize(@NonNull Paint paint, CharSequence text, int start, int end, @Nullable Paint.FontMetricsInt fm) {
            float inkHeight = paint.getTextSize() * META_CAP_HEIGHT_RATIO;
            mSize = Math.round(inkHeight / (mInkBottom - mInkTop));
            mPadding = Math.round(mSize * META_ICON_PADDING_RATIO);
            mWidth = Math.round(mSize * (mInkRight - mInkLeft)) + 2 * mPadding;
            mDrawable.setBounds(0, 0, mSize, mSize);
            return mWidth;
        }

        @Override
        public void draw(@NonNull Canvas canvas, CharSequence text, int start, int end, float x, int top, int y, int bottom, @NonNull Paint paint) {
            canvas.save();
            canvas.translate(x + mPadding - mInkLeft * mSize, y - mInkBottom * mSize);
            mDrawable.draw(canvas);
            canvas.restore();
        }
    }

    /**
     * The card's line when it tells the age: the player's has the day alone (e.g. "Published on Oct 7, 2026")
     */
    private static CharSequence getShortInfo(Video video) {
        return CompactInfo.hasAge(video.getSecondTitle()) ? video.getSecondTitle() : video.getSecondTitleFull();
    }

    private CharSequence createNextTitle(Video video) {
        CharSequence result = null;

        if (video != null) {
            result = YouTubeHelper.createInfo(video.getTitle(), video.getAuthor());
        }

        return result;
    }

    @Override
    public void loadStoryboard() {
        if (mPlayerGlue.getSeekProvider() instanceof StoryboardSeekDataProvider) {
            ((StoryboardSeekDataProvider) mPlayerGlue.getSeekProvider()).init(getVideo(), mExoPlayerController.getDurationMs());
        }
    }

    @Override
    public void setTitle(String title) {
        mPlayerGlue.setTitle(title);
        updateMediaSessionMetadata();
    }

    @Override
    public void holdTitle(@Nullable String title) {
        mHeldTitle = title;
        Video video = getVideo();

        if (mPlayerGlue == null) {
            return;
        }

        if (title != null) {
            mPlayerGlue.setTitle(title);
        } else if (video != null) {
            mPlayerGlue.setTitle(getVideoTitle(video));
        }
    }

    private static String getVideoTitle(Video video) {
        return video.getTitleFull() != null ? video.getTitleFull() : "...";
    }

    @Override
    public void showProgressBar(boolean show) {
        if (getProgressBarManager() == null) {
            return;
        }

        // Fix interrupted progress (by suggestions, etc). The video player can handle these states correctly.
        if (mExoPlayerController.isLoading() || mExoPlayerController.isBuffering()) {
            return;
        }

        if (show) {
            getProgressBarManager().show();
        } else {
            getProgressBarManager().hide();
        }
    }

    @Override
    public void setSeekBarSegments(List<SeekBarSegment> segments) {
        if (mPlayerGlue != null) {
            mPlayerGlue.setSeekBarSegments(segments);
        }
    }

    @Override
    public void setEndScreen(@Nullable List<EndScreenItem> items) {
        if (mEndScreen == null) {
            return;
        }

        mHasEndScreen = items != null && !items.isEmpty();
        mEndScreen.setItems(items);
        updateCards(isControlsOverlayVisible());
    }

    @Override
    public void setInfoCard(@Nullable InfoCardItem item) {
        if (mInfoCard == null) {
            return;
        }

        mInfoCard.setItem(item);
        updateCards(isControlsOverlayVisible());
    }

    @Override
    public boolean isInfoCardShown() {
        return mInfoCard != null && mInfoCard.hasCard() && mInfoCard.isShown();
    }

    @Override
    public void updateEndingTime() {
        if (mCornerClocksUpdater != null) {
            mCornerClocksUpdater.update();
        }
    }

    @Override
    public void setChatReceiver(ChatReceiver chatReceiver) {
        if (getView() != null) {
            LiveChatView liveChat = getView().findViewById(R.id.live_chat);
            liveChat.setChatReceiver(chatReceiver);
        }
    }

    // End Ui events

    // Begin Engine Events

    @Override
    public void openSabr(MediaItemFormatInfo formatInfo) {
        mExoPlayerController.openSabr(formatInfo);
    }

    @Override
    public boolean refreshSabr(MediaItemFormatInfo formatInfo) {
        return mExoPlayerController != null && mExoPlayerController.refreshSabr(formatInfo);
    }

    @Override
    public void openDash(MediaItemFormatInfo formatInfo) {
        mExoPlayerController.openDash(formatInfo);
    }

    @Override
    public void setVideoFrameRateHint(@Nullable VideoFrameRateHint hint) {
        if (mExoPlayerController != null) {
            mExoPlayerController.setVideoFrameRateHint(hint);
        }
    }

    @Override
    public void openDash(InputStream dashManifest) {
        mExoPlayerController.openDash(dashManifest);
    }

    @Override
    public void openDashUrl(String dashManifestUrl) {
        mExoPlayerController.openDashUrl(dashManifestUrl);
    }

    @Override
    public void openHlsUrl(String hlsPlaylistUrl) {
        mExoPlayerController.openHlsUrl(hlsPlaylistUrl);
    }

    @Override
    public void openUrlList(List<String> urlList) {
        mExoPlayerController.openUrlList(urlList);
    }

    @Override
    public void openMerged(MediaItemFormatInfo formatInfo, String hlsPlaylistUrl) {
        mExoPlayerController.openMerged(formatInfo, hlsPlaylistUrl);
    }

    @Override
    public void openMerged(InputStream dashManifest, String hlsPlaylistUrl) {
        mExoPlayerController.openMerged(dashManifest, hlsPlaylistUrl);
    }

    @Override
    public long getPositionMs() {
        return mExoPlayerController.getPositionMs();
    }

    @Override
    public void setPositionMs(long positionMs) {
        mExoPlayerController.setPositionMs(positionMs);
    }

    @Override
    public void setResumePositionMs(long positionMs) {
        mExoPlayerController.setResumePositionMs(positionMs);
    }

    @Override
    public boolean isRewindRefused(long positionMs) {
        return mExoPlayerController != null && mExoPlayerController.isRewindRefused(positionMs);
    }

    @Override
    public long getBufferedPositionMs() {
        return mExoPlayerController.getBufferedPositionMs();
    }

    @Override
    public long getDurationMs() {
        long durationMs = mExoPlayerController.getDurationMs();

        long liveDurationMs = getVideo() != null ? getVideo().getLiveDurationMs() : 0;

        if (durationMs > Video.MAX_LIVE_DURATION_MS && liveDurationMs != 0) {
            durationMs = liveDurationMs;
        }

        return durationMs;
    }

    @Override
    public void setPlayWhenReady(boolean play) {
        mExoPlayerController.setPlayWhenReady(play);
    }

    @Override
    public boolean getPlayWhenReady() {
        return mExoPlayerController.getPlayWhenReady();
    }

    @Override
    public void nextFrame() {
        mExoPlayerController.nextFrame();
    }

    @Override
    public boolean isPlaying() {
        return mExoPlayerController.isPlaying();
    }

    @Override
    public boolean isLoading() {
        return mExoPlayerController.isLoading();
    }

    @Override
    public List<FormatItem> getVideoFormats() {
        return mExoPlayerController.getVideoFormats();
    }

    @Override
    public boolean hasHiddenHdrFormats() {
        return mExoPlayerController.hasHiddenHdrFormats();
    }

    @Override
    public List<FormatItem> getAudioFormats() {
        return mExoPlayerController.getAudioFormats();
    }

    @Override
    public List<FormatItem> getSubtitleFormats() {
        return mExoPlayerController.getSubtitleFormats();
    }

    @Override
    public void setFormat(FormatItem formatItem) {
        // No video track (audio only): its last frame doesn't stay on the screen
        if (formatItem != null && formatItem.getType() == FormatItem.TYPE_VIDEO) {
            setSurfaceVisible(!formatItem.isDefault());
        }

        // Android 4.4 fix for format selection dialog (player destroyed when dialog is focused)
        mExoPlayerController.selectFormat(formatItem);
    }

    @Override
    public void selectVideoByPolicy() {
        setSurfaceVisible(true);
        mExoPlayerController.selectVideoByPolicy();
    }

    @Override
    public void selectAudioByPolicy() {
        mExoPlayerController.selectAudioByPolicy();
    }

    @Override
    public FormatItem getVideoFormat() {
        return mExoPlayerController.getVideoFormat();
    }

    @Override
    public FormatItem getAudioFormat() {
        return mExoPlayerController.getAudioFormat();
    }

    @Override
    public FormatItem getSubtitleFormat() {
        return mExoPlayerController.getSubtitleFormat();
    }

    @Override
    public boolean isEngineInitialized() {
        return mPlayer != null;
    }

    @Override
    public void blockEngine(boolean block) {
        mIsEngineBlocked = block;
    }

    @Override
    public boolean isEngineBlocked() {
        return mIsEngineBlocked;
    }

    @Override
    public boolean containsMedia() {
        return mExoPlayerController.containsMedia();
    }

    @Override
    public float getSpeed() {
        return mExoPlayerController.getSpeed();
    }

    @Override
    public void setSpeed(float speed) {
        mExoPlayerController.setSpeed(speed);
        // NOTE: Real speed isn't changed immediately, so use supplied speed data
        setButtonState(com.liskovsoft.smartyoutubetv2.common.R.id.action_video_speed, speed != 1.0f ? PlayerUI.BUTTON_ON : PlayerUI.BUTTON_OFF);
    }

    @Override
    public float getPitch() {
        return mExoPlayerController.getPitch();
    }

    @Override
    public void setPitch(float pitch) {
        mExoPlayerController.setPitch(pitch);
    }

    @Override
    public float getVolume() {
        return mExoPlayerController.getVolume();
    }

    @Override
    public void setVolume(float volume) {
        mExoPlayerController.setVolume(volume);
    }

    @Override
    public void setMuteRanges(List<Range> ranges) {
        mExoPlayerController.setMuteRanges(ranges);
    }

    @Override
    public void setSecondSubtitles(@Nullable Subtitle subtitle) {
        mExoPlayerController.setSecondSubtitles(subtitle);
    }

    @Override
    public int getResizeMode() {
        return getResize();
    }

    @Override
    public void setResizeMode(int mode) {
        setResize(mode);
    }

    @Override
    public void setZoomPercents(int percents) {
        setZoom(percents);
    }

    @Override
    public void setAspectRatio(float ratio) {
        setAspect(ratio);
    }

    @Override
    public void setRotationAngle(int angle) {
        setRotation(angle);
    }

    @Override
    public void setVideoFlipEnabled(boolean enabled) {
        setFlipEnabled(enabled);
    }

    @Override
    public void setVideoGravity(int gravity) {
        setGravity(gravity);
    }

    // End Engine Events

    @Override
    public void onDestroy() {
        super.onDestroy();

        Log.d(TAG, "Destroying PlaybackFragment...");

        // Fix situations when engine didn't properly destroyed.
        // E.g. after closing dialogs.
        releasePlayer(null);

        if (mPlaybackPresenter.getView() == this) {
            mPlaybackPresenter.onViewDestroyed();
        }
    }

    @Override
    public Video getVideo() {
        if (mExoPlayerController == null) {
            return null;
        }

        return mExoPlayerController.getVideo();
    }

    @Override
    public void finish() {
        LeanbackActivity activity = getLeanbackActivity();

        if (activity != null) {
            activity.finish();
        }
    }

    /**
     * Force finish (PIP etc)
     */
    @Override
    public void finishReally() {
        LeanbackActivity activity = getLeanbackActivity();

        if (activity != null) {
            activity.finishReally();
        }
    }

    @Override
    public boolean isOverlayShown() {
        return isControlsOverlayVisible();
    }

    @Override
    public boolean isSuggestionsShown() {
        return isControlsOverlayVisible() && getPlayerRowIndex() != 0;
    }

    @Override
    public boolean isControlsShown() {
        return isControlsOverlayVisible() && getPlayerRowIndex() == 0;
    }

    @Override
    public boolean isSeekUiShown() {
        return isControlsShown() && mPlayerGlue != null && mPlayerGlue.isSeekUiShown();
    }

    @Override
    public void showControlsOverlay(boolean runAnimation) {
        super.showControlsOverlay(mIsUIAnimationsEnabled);
        updateCards(true);
        updateCornerClocks();

        // Do throttle. Called so many times. Rely on boxing because initial state is unknown.
        if (mIsControlsShownPreviously != null && mIsControlsShownPreviously) {
            return;
        }

        updatePlayerBackground();

        if (mPlayerGlue != null) {
            mPlayerGlue.setControlsVisibility(true);
        }

        if (mPlaybackPresenter != null) {
            mPlaybackPresenter.onControlsShown(true);
        }

        mIsControlsShownPreviously = true;
    }

    @Override
    public void hideControlsOverlay(boolean runAnimation) {
        super.hideControlsOverlay(mIsUIAnimationsEnabled);
        updateCards(false);
        updateCornerClocks();

        // Do throttle. Called so many times. Rely on boxing because initial state is unknown.
        if (mIsControlsShownPreviously != null && !mIsControlsShownPreviously) {
            return;
        }

        if (mPlayerGlue != null) {
            mPlayerGlue.setControlsVisibility(false);
        }

        if (mPlaybackPresenter != null) {
            mPlaybackPresenter.onControlsShown(false);
        }

        mIsControlsShownPreviously = false;
    }

    /**
     * Show controls or suggestions: depending what has been shown last.
     */
    @Override
    public void showOverlay(boolean show) {
        if (forbidShowOverlay(show)) {
            return;
        }

        if (show) {
            showControlsOverlay(true);
        } else {
            hideControlsOverlay(true);
        }
    }

    @Override
    public void showSuggestions(boolean show) {
        if (forbidShowOverlay(show)) {
            return;
        }

        showOverlay(show);

        if (show && !isSuggestionsShown() && !isSuggestionsEmpty()) {
            setPlayerRowIndex(1);
        }
    }

    /**
     * The same as {@link #showOverlay(boolean)} but scrolls from suggestions to controls if needed.
     */
    @Override
    public void showControls(boolean show) {
        if (forbidShowOverlay(show)) {
            return;
        }

        showOverlay(show);

        setPlayerRowIndex(0);
    }

    @Override
    public int getButtonState(int buttonId) {
        if (mPlayerGlue == null) {
            return -1;
        }

        return mPlayerGlue.getButtonState(buttonId);
    }

    @Override
    public void setButtonState(int buttonId, int buttonState) {
        if (mPlayerGlue != null) {
            mPlayerGlue.setButtonState(buttonId, buttonState);
        }
    }

    @Override
    public void setChannelIcons(List<String> iconUrls) {
        if (mPlayerGlue != null) {
            mPlayerGlue.setChannelIcons(iconUrls);
        }
    }

    @Override
    public void setSeekPreviewTitle(String title) {
        if (mPlayerGlue != null) {
            mPlayerGlue.setSeekPreviewTitle(title); // seeking ui
            // NOTE: setBody re-renders ui on change
            //mPlayerGlue.setBody(title); // full ui
        }
    }

    @Override
    public void setNextTitle(Video nextVideo) {
        if (mPlayerGlue != null) {
            mPlayerGlue.setNextTitle(createNextTitle(nextVideo));
        }
    }

    @Override
    public void showDebugInfo(boolean show) {
        createDebugManager();
        if (mPlayerDiagnostics != null) {
            mPlayerDiagnostics.show(show);
        }
    }

    @Override
    public void showStartGraph(@Nullable VideoStart start) {
        StartGraphView graph = getView() != null ? getView().findViewById(R.id.start_graph_view) : null;

        if (graph != null) {
            graph.setStart(start);
        }
    }

    @Override
    public void showSubtitles(boolean show) {
        createSubtitleManager();
        if (mSubtitleManager != null) {
            mSubtitleManager.show(show);
        }
    }

    public boolean isDebugInfoShown() {
        createDebugManager();
        return mPlayerDiagnostics != null && mPlayerDiagnostics.isShown();
    }

    @Override
    public void updateSuggestions(VideoGroup group) {
        if (mRowsAdapter == null) {
            Log.e(TAG, "Related videos row not initialized yet.");
            return;
        }

        if (group == null || group.isEmpty()) {
            Log.e(TAG, "Suggestions row is empty!");
            return;
        }

        if (group.getAction() == VideoGroup.ACTION_SYNC) {
            VideoGroupObjectAdapter adapter = mVideoGroupAdapters.get(group.getId());
            if (adapter != null) {
                adapter.sync(group);
            }
            return;
        } else if (group.getAction() == VideoGroup.ACTION_REPLACE) {
            VideoGroupObjectAdapter adapter = mVideoGroupAdapters.get(group.getId());
            if (adapter != null) {
                adapter.clear();
                adapter.add(group);
                return;
            }
        }

        VideoGroupObjectAdapter existingAdapter = GridFragmentHelper.findRelatedAdapter(mVideoGroupAdapters, group, this::freeze);

        if (existingAdapter == null) {
            HeaderItem rowHeader = new HeaderItem(group.getTitle());
            int videoGroupId = group.getId(); // Create unique int from category.

            LongClickPresenter presenter = group.isShorts() ? mShortsPresenter : group.isChapters() && mChaptersPresenter != null ? mChaptersPresenter : mCardPresenter;
            VideoGroupObjectAdapter videoGroupAdapter = new VideoGroupObjectAdapter(group, presenter);

            mVideoGroupAdapters.put(videoGroupId, videoGroupAdapter);
            // Its last card hidden by the filters (e.g. a channel blocked): no empty row is left, as after a removal (see
            // removeSuggestions). The suggestions of the next video come with their rows. Not another row with its id.
            videoGroupAdapter.setOnFiltered(() -> {
                if (mRowsAdapter == null || mVideoGroupAdapters.get(videoGroupId) != videoGroupAdapter || !videoGroupAdapter.isEmpty()) {
                    return;
                }

                int index = getRowAdapterIndex(videoGroupAdapter);

                if (index != -1) {
                    mVideoGroupAdapters.remove(videoGroupId);
                    mRowsAdapter.removeItems(index, 1);
                }
            });

            ListRow row = new ListRow(rowHeader, videoGroupAdapter);

            int newPosition = group.getPosition() + SUGGESTIONS_START_INDEX;
            if (group.getPosition() == -1 || newPosition > mRowsAdapter.size()) {
                mRowsAdapter.add(row);
            } else {
                mRowsAdapter.add(newPosition, row);
            }
        } else {
            Log.d(TAG, String.format("Continue row %s %s", group.getTitle(), System.currentTimeMillis()));

            freeze(true);

            existingAdapter.add(group); // continue

            freeze(false);
        }
    }

    @Override
    public void removeSuggestions(VideoGroup group) {
        if (group == null) {
            return;
        }

        VideoGroupObjectAdapter adapter = mVideoGroupAdapters.get(group.getId());

        if (adapter != null) {
            adapter.remove(group);

            if (adapter.isEmpty()) {
                int position = getSuggestionsIndex(group);
                if (position != -1) {
                    mVideoGroupAdapters.remove(group.getId());
                    mRowsAdapter.removeItems(position + SUGGESTIONS_START_INDEX, 1);
                }
            }
        }
    }

    @Override
    public int getSuggestionsIndex(VideoGroup group) {
        if (mRowsAdapter == null) {
            Log.e(TAG, "Related videos row not initialized yet.");
            return -1;
        }

        VideoGroupObjectAdapter existingAdapter = mVideoGroupAdapters.get(group.getId());

        int index = getRowAdapterIndex(existingAdapter);

        return index != -1 ? index - SUGGESTIONS_START_INDEX : -1;
    }

    private int getRowAdapterIndex(VideoGroupObjectAdapter adapter) {
        int index = -1;

        for (int i = 0; i < mRowsAdapter.size(); i++) {
            Object row = mRowsAdapter.get(i);

            if (row instanceof ListRow) {
                ObjectAdapter current = ((ListRow) row).getAdapter();

                if (current == adapter) {
                    index = mRowsAdapter.indexOf(row);
                    break;
                }
            }
        }

        return index;
    }

    @Override
    public VideoGroup getSuggestionsByIndex(int rowIndex) {
        if (getVideo() == null || !getVideo().hasVideo()) {
            return null;
        }

        // NOTE: skip first row. It's PlaybackControlsRow
        int realIndex = rowIndex + SUGGESTIONS_START_INDEX;
        Object row = mRowsAdapter != null && mRowsAdapter.size() > realIndex ? mRowsAdapter.get(realIndex) : null;

        VideoGroup result = null;

        if (row instanceof ListRow) {
            VideoGroupObjectAdapter adapter = (VideoGroupObjectAdapter) ((ListRow) row).getAdapter();
            result = VideoGroup.from(adapter.getAll());
        }

        return result;
    }

    @Override
    public void focusSuggestedItem(int index) {
        if (mRowsSupportFragment != null) {
            ViewHolder vh = mRowsSupportFragment.getRowViewHolder(SUGGESTIONS_START_INDEX);
            // Skip PlaybackRowPresenter.ViewHolder
            if (vh instanceof ListRowPresenter.ViewHolder) {
                ((ListRowPresenter.ViewHolder) vh).getGridView().setSelectedPosition(index);
            }
        }
    }

    @Override
    public void focusSuggestedItem(Video video) {
        if (mPendingFocus != null || video == null || video.getGroup() == null) {
            return;
        }

        mPendingFocus = video;

        focusPendingSuggestedItem(null);
    }

    private void focusPendingSuggestedItem(ViewHolder holder) {
        if (mPendingFocus == null || mPendingFocus.getGroup() == null || mRowsSupportFragment == null) {
            return;
        }

        VideoGroupObjectAdapter existingAdapter = mVideoGroupAdapters.get(mPendingFocus.getGroup().getId());

        if (existingAdapter == null) {
            mPendingFocus = null; // probably a leftover from the previous player instance
            return;
        }

        ViewHolder rowViewHolder;

        if (holder != null && holder.getRow() instanceof ListRow && ((ListRow) holder.getRow()).getAdapter() == existingAdapter) {
            rowViewHolder = holder;
        } else {
            int rowIndex = getRowAdapterIndex(existingAdapter);
            rowViewHolder = mRowsSupportFragment.getRowViewHolder(rowIndex);
        }

        // Skip PlaybackRowPresenter.ViewHolder
        if (rowViewHolder instanceof ListRowPresenter.ViewHolder) {
            int index = existingAdapter.indexOf(mPendingFocus);
            ((ListRowPresenter.ViewHolder) rowViewHolder).getGridView().setSelectedPosition(index);
            mPendingFocus = null;
        }
    }

    @Override
    public void resetSuggestedPosition() {
        setPlayerRowIndex(0);
    }

    @Override
    public void clearSuggestions() {
        if (mRowsAdapter != null && mRowsAdapter.size() > 1) {
            mRowsAdapter.removeItems(SUGGESTIONS_START_INDEX, mRowsAdapter.size() - 1);
        }

        mVideoGroupAdapters.clear();
        mPendingFocus = null;
    }

    @Override
    public boolean isSuggestionsEmpty() {
        // Ignore first row. It's player controls row.
        return mRowsAdapter == null || mRowsAdapter.size() <= SUGGESTIONS_START_INDEX;
    }

    /**
     * Disable scrolling on partially updated rows. This prevent controls from misbehaving.
     */
    private void freeze(boolean freeze) {
        // Disable scrolling on partially updated rows. This prevent controls from misbehaving.
        if (mRowPresenter != null && mRowsSupportFragment != null) {
            ViewHolder vh = mRowsSupportFragment.getRowViewHolder(mRowsSupportFragment.getSelectedPosition());
            // Skip PlaybackRowPresenter.ViewHolder
            if (vh instanceof ListRowPresenter.ViewHolder) {
                mRowPresenter.freeze(vh, freeze);
            }
        }
    }

    /* End PlayerController */

    private LeanbackActivity getLeanbackActivity() {
        return (LeanbackActivity) getActivity();
    }

    /**
     * Simply recreates exoplayer objects (silently) if prev track (current from this perspective) isn't empty<br/>
     * Fixes video artifacts when switching to the next video.<br/>
     * Also could help with memory leaks(??)<br/>
     * Without this also you'll have problems with track quality switching(??).
     */
    @Override
    public void resetPlayerState() {
        mExoPlayerController.resetPlayerState();
        // Hide last frame of the previous video
        showBackgroundColor(R.color.player_background);
        setChatReceiver(null);
        setSeekBarSegments(null);
        setSeekPreviewTitle(null);

        // A teaser kept while it's picked (see InfoCardView#setItem) isn't the next video's
        if (mInfoCard != null) {
            mInfoCard.exit();
        }
    }

    @Override
    public boolean isEmbed() {
        return false;
    }

    @Override
    public boolean isEmbedMuted() {
        return false;
    }

    /**
     * PIP mode fix
     */
    private void showHideWidgets(boolean show) {
        View root = getView();

        if (root != null) {
            View overlay = root.findViewById(R.id.player_overlay_wrapper);

            if (overlay != null) {
                overlay.setVisibility(show ? View.VISIBLE : View.GONE);
            }

            View liveChat = root.findViewById(R.id.live_chat_wrapper);

            if (liveChat != null) {
                liveChat.setVisibility(show ? View.VISIBLE : View.GONE);
            }

            if (!show) {
                // Shown again by the bug button
                showStartGraph(null);
            }
        }

        if (show) {
            updateCards(isControlsOverlayVisible());
        } else {
            showCards(false);
        }
    }

    /**
     * UI couldn't be properly displayed in PIP mode<br/>
     * Also UI may auto hide if user holds seek (< or > buttons).
     */
    private boolean forbidShowOverlay(boolean show) {
        boolean showUiInPip = false;
        boolean hideUiSeeking = !show && mPlayerGlue != null && mPlayerGlue.isSeeking();
        return showUiInPip || hideUiSeeking;
    }

    private MainUIData getMainUIData() {
        return MainUIData.instance(getContext());
    }

    private PlayerData getPlayerData() {
        return PlayerData.instance(getContext());
    }

    private PlayerTweaksData getPlayerTweaksData() {
        return PlayerTweaksData.instance(getContext());
    }
}
