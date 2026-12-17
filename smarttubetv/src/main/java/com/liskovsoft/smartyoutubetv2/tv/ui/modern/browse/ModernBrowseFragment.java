package com.liskovsoft.smartyoutubetv2.tv.ui.modern.browse;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.compose.ui.platform.ComposeView;
import androidx.core.content.ContextCompat;
import androidx.core.widget.TextViewCompat;
import androidx.fragment.app.Fragment;
import androidx.leanback.widget.BaseGridView;
import androidx.leanback.widget.HorizontalGridView;
import androidx.leanback.widget.SinglePresenterSelector;
import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.mediaserviceinterfaces.oauth.Account;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.errors.ErrorFragmentData;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SearchPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.YTSignInPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.AccountSelectionPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.QuickTogglePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.settings.AccountSettingsPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.settings.LanguageSettingsPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.BrowseView;
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView;
import com.liskovsoft.smartyoutubetv2.common.app.views.ViewManager;
import com.liskovsoft.smartyoutubetv2.common.misc.CrashRestorer;
import com.liskovsoft.smartyoutubetv2.common.misc.MediaServiceManager;
import com.liskovsoft.smartyoutubetv2.common.misc.MediaServiceManager.AccountChangeListener;
import com.liskovsoft.smartyoutubetv2.common.prefs.AiSListFilterData;
import com.liskovsoft.smartyoutubetv2.common.prefs.ChannelGroupFilterData;
import com.liskovsoft.smartyoutubetv2.common.prefs.CollaborationsData;
import com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData;
import com.liskovsoft.smartyoutubetv2.common.prefs.HideContentData;
import com.liskovsoft.smartyoutubetv2.common.prefs.OldVideosData;
import com.liskovsoft.smartyoutubetv2.common.prefs.OpenedVideosData;
import com.liskovsoft.smartyoutubetv2.common.prefs.StreamedData;
import com.liskovsoft.smartyoutubetv2.common.prefs.WatchLaterData;
import com.liskovsoft.smartyoutubetv2.common.prefs.common.DataChangeBase.OnDataChange;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SplashPresenter;
import com.liskovsoft.smartyoutubetv2.common.utils.SimpleEditDialog;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.presenter.CardHold;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernRtl;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernSpinner;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernStatePage;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernTheme;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.compose.ModernShellController;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.compose.ModernShellHost;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.compose.ModernShellKt;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.compose.ModernShellState;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.compose.ShellSection;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.search.ModernVoiceSearch;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.widgets.ModernCardPresenter;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.browse.NavigateTitleView;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.time.CornerClocksUpdater;

import java.util.ArrayList;
import java.util.List;

/**
 * Modern main screen: navigation rail, top search bar and the content of the selected section.
 */
public class ModernBrowseFragment extends Fragment implements BrowseView, ModernShellHost, AccountChangeListener {
    private static final int SECTION_SELECTED_DELAY_MS = 100;
    private final RailModel mRailModel = new RailModel();
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private BrowsePresenter mPresenter;
    private ComposeView mShellView;
    private ModernShellController mShellController;
    private ModernShellState mShellState;
    private FrameLayout mContent;
    private CornerClocksUpdater mClockUpdater;
    private View mProgress;
    private ModernSection mSection;
    private View mErrorView;
    /**
     * Page with a list showing the state of its shown item in place of the videos.
     */
    private ModernSideListView mStateHost;
    private ModernAccountPickerView mAccountPicker;
    private ModernVoiceSearch mVoice;
    private final Runnable mUpdateAccount = this::updateAccount;
    // A field: the data classes hold their listeners weakly
    private final OnDataChange mOnQuickToggleChange = this::updateQuickToggle;
    private SinglePresenterSelector mCardPresenter;
    private CrashRestorer mCrashRestorer;
    private int mSectionId = -1;
    private boolean mFocusOnContent;
    private boolean mIsFragmentCreated;
    private boolean mIsLoading;
    private int mPendingItemIndex = -1;
    private Video mPendingItem;
    private final Runnable mOnSectionSelected = this::onSectionSelected;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(null);

        mCrashRestorer = new CrashRestorer(getContext(), savedInstanceState);
        mIsFragmentCreated = true;
        mPresenter = BrowsePresenter.instance(getContext());
        mPresenter.setView(this);
        ModernCardPresenter cardPresenter = new ModernCardPresenter();
        // As the classic screens: the cards bound together show together, with their images (see CardHold)
        cardPresenter.enableImageHold(new CardHold());
        cardPresenter.setOnItemViewLongPressedListener((viewHolder, item) -> {
            if (item instanceof Video) {
                mPresenter.onVideoItemLongClicked((Video) item);
            }
        });
        mCardPresenter = new SinglePresenterSelector(cardPresenter);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        FrameLayout root = new FrameLayout(requireContext()) {
            @Override
            public boolean dispatchKeyEvent(KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN && routeKey(event.getKeyCode())) {
                    return true;
                }
                return super.dispatchKeyEvent(event);
            }
        };

        View frame = inflater.inflate(R.layout.modern_browse, root, false);
        root.addView(frame);
        mContent = frame.findViewById(R.id.modern_browse_content);
        View topBar = frame.findViewById(R.id.modern_browse_top_bar);
        if (topBar != null) {
            topBar.setVisibility(View.GONE);
        }
        mProgress = frame.findViewById(R.id.modern_browse_progress);
        ModernSpinner.apply((ProgressBar) mProgress);
        mClockUpdater = new CornerClocksUpdater(requireContext());

        mShellState = new ModernShellState();
        mShellController = new ModernShellController();
        mShellView = new ComposeView(requireContext());
        ModernShellKt.setModernBrowseShellContent(mShellView, mShellController, mShellState, this, mClockUpdater);
        root.addView(mShellView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // The mic searches by voice, as the remote's voice button does. A device without speech recognition opens the search with
        // the keyboard instead (see ModernSearchFragment), e.g. a Fire TV, whose keyboard takes the remote's mic.
        // While History, Subscriptions, Watch later or My videos is shown, the mic and the box search inside it (#187, #196, #197), as they
        // search inside a playlist on its screen (see ModernChannelUploadsFragment): the same pixels, its results in place of its cards.
        // The remote's search button stays YouTube's. On the Channels page they filter its channels by name (see isChannelsSearch).
        mVoice = new ModernVoiceSearch(requireContext(), new ModernVoiceSearch.Callback() {
            @Override
            public void onListening(boolean listening) {
                mShellState.setMicListening(listening);

                if (listening) {
                    mShellState.setSearchText(getString(R.string.lb_search_bar_hint_speech));
                } else {
                    updateSearchBox();
                }
            }

            @Override
            public void onPartialResult(String text) {
                mShellState.setSearchText(text);
            }

            @Override
            public void onResult(String text) {
                if (TextUtils.isEmpty(text)) {
                    return;
                }

                if (isChannelsSearch()) {
                    filterChannels(text);
                } else if (isSectionSearch()) {
                    mPresenter.searchSection(text);
                }
            }

            @Override
            public void onUnavailable() {
                // As the search screen: the keyboard, with its own voice input where it has one
                showSearchKeyboard();
            }
        });
        // The quick toggles are changed in the settings and in the panel of the button too
        OldVideosData.instance(getContext()).setOnChange(mOnQuickToggleChange);
        HideContentData.instance(getContext()).setOnChange(mOnQuickToggleChange);
        WatchLaterData.instance(getContext()).setOnChange(mOnQuickToggleChange);
        AiSListFilterData.instance(getContext()).setOnChange(mOnQuickToggleChange);
        StreamedData.instance(getContext()).setOnChange(mOnQuickToggleChange);
        CollaborationsData.instance(getContext()).setOnChange(mOnQuickToggleChange);
        // The watched quick toggle waits for a watched option, some of them are here
        ChannelGroupFilterData.instance(getContext()).setOnChange(mOnQuickToggleChange);
        OpenedVideosData.instance(getContext()).setOnChange(mOnQuickToggleChange);
        updateBadge();

        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        MediaServiceManager.instance().addAccountListener(this);
        updateAccount();

        mPresenter.onViewInitialized();

        mCrashRestorer.restoreHeader((idx, video) -> {
            selectSection(idx, true);
            selectSectionItem(video);
        });
        mCrashRestorer.restorePlayback();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        mCrashRestorer.persistHeaderIndex(outState, mRailModel.indexOf(mSectionId));
        mCrashRestorer.persistVideo(outState, mPresenter.getCurrentVideo());
    }

    @Override
    public void onResume() {
        super.onResume();

        if (!mIsFragmentCreated) {
            mPresenter.onViewResumed();
        }

        mIsFragmentCreated = false;
        updateTopBar();
    }

    @Override
    public void onPause() {
        super.onPause();

        if (mVoice != null) {
            mVoice.stop();
        }

        if (!mIsFragmentCreated) {
            mPresenter.onViewPaused();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();

        if (mClockUpdater != null) {
            mClockUpdater.setEnabled(false);
        }
        MediaServiceManager.instance().removeAccountListener(this);
        mHandler.removeCallbacksAndMessages(null);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        // The activity of another skin may have taken its place already (see Skins)
        if (!mPresenter.isReplacedView(this)) {
            mPresenter.onViewDestroyed();
        }
    }

    /**
     * @return true if the back key was consumed
     */
    public boolean onBackPressed() {
        if (mAccountPicker != null) {
            hideAccountPicker();
            return true;
        }

        // The results of a search of History or Subscriptions close first, wherever the focus is (see BrowsePresenter.onBack)
        if (mPresenter.onBack()) {
            return true;
        }

        if (mShellController != null && !mShellController.isRailFocused() && mRailModel.size() > 0) {
            mShellController.focusSelected(mSectionId != -1 ? mSectionId : mRailModel.get(0).getId());
            return true;
        }

        return false;
    }

    // BrowseView

    @Override
    public void addSection(int index, BrowseSection section) {
        if (section == null) {
            return;
        }

        int existing = mRailModel.indexOf(section.getId());

        if (existing != -1 && (index == -1 || existing == index)) {
            return;
        }

        mRailModel.add(index, section);
        updateRailModel();
    }

    @Override
    public void removeSection(BrowseSection section) {
        if (section == null) {
            return;
        }

        mRailModel.remove(section.getId());
        updateRailModel();
    }

    @Override
    public void removeAllSections() {
        mRailModel.clear();
        updateRailModel();
    }

    @Override
    public void selectSection(int index, boolean focusOnContent) {
        if (index < 0 || mRailModel.size() == 0) {
            return;
        }

        mFocusOnContent = focusOnContent;
        int fixedIndex = index < mRailModel.size() ? index : mRailModel.size() - 1;
        showSection(mRailModel.get(fixedIndex));
    }

    @Override
    public void updateSection(VideoGroup group) {
        // Fast scrolling in the rail: drop late results of a section that isn't shown anymore
        if (group != null && !isShown(group.getSection())) {
            return;
        }

        restoreSection();

        if (mSection != null) {
            boolean wasEmpty = mSection.isEmpty();
            mSection.update(group);
            applyPendingSelection();

            // The first content fades in instead of popping (side list pages fade their parts themselves)
            if (wasEmpty && !mSection.isEmpty() && !(mSection instanceof ModernSideListView)) {
                fadeIn(mSection.getView());
            }
        }
    }

    @Override
    public void updateSection(SettingsGroup group) {
        if (group != null && !isShown(group.getCategory())) {
            return;
        }

        restoreSection();

        if (mSection instanceof ModernSettingsView) {
            ((ModernSettingsView) mSection).update(group);
        }
    }

    @Override
    public void clearSection(BrowseSection section) {
        if (mSection != null && isShown(section)) {
            mSection.clear();
        }
    }

    @Override
    public void selectSectionItem(int index) {
        if (index < 0) {
            return;
        }

        mPendingItemIndex = index;
        mPendingItem = null;
        applyPendingSelection();
    }

    @Override
    public void selectSectionItem(Video item) {
        if (item == null) {
            return;
        }

        mPendingItem = item;
        mPendingItemIndex = -1;
        applyPendingSelection();
    }

    @Override
    public void showError(ErrorFragmentData data) {
        showErrorView(data);
    }

    @Override
    public void showProgressBar(boolean show) {
        mHandler.post(() -> {
            mIsLoading = show;
            applyProgress();
        });
    }

    @Override
    public boolean isProgressBarShowing() {
        return mIsLoading;
    }

    @Override
    public void focusOnContent() {
        if (mErrorView != null) {
            ModernStatePage.focus(mErrorView);
        } else if (mSection != null) {
            mSection.focusContent();
        }
    }

    @Override
    public boolean isEmpty() {
        return mSection == null || mSection.isEmpty();
    }

    @Override
    public void setSectionSearchQuery(@Nullable String query) {
        updateSearchBox();
    }

    @Override
    public void recreateSection(BrowseSection section) {
        // The page shown, made again for its type: it loads it (see showSection)
        if (section != null && section.getId() == mSectionId) {
            showSection(section);
        }
    }

    /**
     * The kind of the grid of the page shown, its videos or its shorts, with its icon: OK shows the other (see BrowsePresenter.toggleKind).
     * Gone on the pages without one: the quick toggle after it sits next to the search box, spaced as the mic and the box.
     */
    @Override
    public void updateKindToggle() {
        if (mShellState == null || getContext() == null) {
            return;
        }

        mShellState.setKindToggleVisible(mPresenter.hasKindToggle(mSectionId));
        mShellState.setKindToggleShorts(mPresenter.isShortsShown(mSectionId));
    }

    /**
     * History, Subscriptions, Watch later or My videos is shown and can be searched: the mic and the box search inside it, not YouTube
     * (see BrowsePresenter.searchSection)
     */
    private boolean isSectionSearch() {
        return mPresenter.isSearchable(mSectionId);
    }

    /**
     * The Channels page with its filter on (UI setting, like the field of the classic look): the mic and the box filter its channels
     * by name (see ModernChannelsView), not YouTube
     */
    private boolean isChannelsSearch() {
        return mSection instanceof ModernChannelsView && MainUIData.instance(getContext()).isChannelsFilterEnabled();
    }

    /**
     * The keyboard of the search of the shown page: its channels, History, Subscriptions, Watch later or My videos
     */
    private void showSearchKeyboard() {
        if (isChannelsSearch()) {
            // Empty: all the channels again
            SimpleEditDialog.showSearch(getContext(), getString(R.string.search_box_channels),
                    ((ModernChannelsView) mSection).getFilter(), text -> {
                        filterChannels(text);
                        return true;
                    }, true);
            return;
        }

        SimpleEditDialog.showSearch(getContext(), getString(BrowsePresenter.getSectionSearchName(mSectionId)),
                mPresenter.getSectionSearchQuery(), query -> {
                    if (!TextUtils.isEmpty(query)) {
                        mPresenter.searchSection(query);
                    }
                    return true;
                });
    }

    private void filterChannels(String text) {
        if (isChannelsSearch()) {
            ((ModernChannelsView) mSection).setFilter(text);
            updateSearchBox();
        }
    }

    /**
     * The search group of the top bar. On the Channels page, while its filter is on: the mic and the box filtering the channels, whatever
     * the search button. Hidden on the pages that don't search, its space kept: their title stays where it is (see ModernSideListView).
     */
    private void updateSearchGroup() {
        if (mShellState == null || getContext() == null) {
            return;
        }

        boolean isChannelsSearch = isChannelsSearch();
        boolean isShown = isChannelsSearch || !(mSection instanceof ModernSideListView || mSection instanceof ModernSettingsView);
        mShellState.setSearchGroupVisible(isShown);

        boolean search = isChannelsSearch || MainUIData.instance(getContext()).isTopButtonEnabled(MainUIData.TOP_BUTTON_SEARCH);
        mShellState.setSearchEnabled(search);
    }

    /**
     * The query whose results are shown in place of the cards of History, Subscriptions, Watch later or My videos, Search history, Search
     * subscriptions, Search Watch later or Search My videos before one while the box searches it. The channels' filter, Search channels
     * before one, while the box filters them. Search otherwise. Only the text changes: the box has its width.
     */
    private void updateSearchBox() {
        if (mShellState == null || getContext() == null) {
            return;
        }

        if (isChannelsSearch()) {
            String filter = ((ModernChannelsView) mSection).getFilter();
            mShellState.setSearchText(TextUtils.isEmpty(filter) ? getString(R.string.search_box_channels) : filter);
            return;
        }

        boolean isSectionSearch = isSectionSearch();
        String query = isSectionSearch ? mPresenter.getSectionSearchQuery() : null;

        if (query != null) {
            mShellState.setSearchText(query);
        } else if (isSectionSearch) {
            mShellState.setSearchText(getString(BrowsePresenter.getSectionSearchName(mSectionId)));
        } else {
            mShellState.setSearchText(getString(R.string.settings_search));
        }
    }

    @Override
    public void updateBadge() {
        if (getContext() == null || mShellState == null) {
            return;
        }

        // Started through a bridge app: its icon replaces the logo, like the classic title
        SplashPresenter splashPresenter = SplashPresenter.instance(getContext());
        Drawable bridgeIcon = Utils.getDrawable(getContext(), splashPresenter.getBridgePackageName(), "app_icon");

        // Logo of the color scheme, none on the OLED schemes (like the classic interface)
        int logoResId = ModernColorScheme.logo(getContext());
        mShellState.setLogoResId(bridgeIcon != null ? 0 : logoResId);
    }

    // Rail

    @Override
    public void onSectionFocused(int sectionId) {
        int index = mRailModel.indexOf(sectionId);

        if (index != -1) {
            showSection(mRailModel.get(index));
        }
    }

    @Override
    public void onSectionClicked(int sectionId) {
        if (sectionId != mSectionId) {
            mFocusOnContent = true;
            onSectionFocused(sectionId);
        } else {
            mPresenter.onSectionFocused(sectionId);
            focusOnContent();
        }
    }

    @Override
    public void onSectionLongPressed(int sectionId) {
        mPresenter.onSectionLongPressed(sectionId);
    }

    @Override
    public void onAccountClicked() {
        MediaServiceManager.instance().loadAccounts(this::showAccountPicker);
    }

    @Override
    public void onAccountLongClicked() {
        AccountSettingsPresenter.instance(getContext()).show();
    }

    @Override
    public void onExpandChanged(float fraction) {
        // Away from the rail: toward the end of the screen
        float shift = ModernRtl.towardEnd(mContent, getResources().getDimensionPixelSize(R.dimen.modern_rail_content_shift_expanded) * fraction);
        mContent.setTranslationX(shift);
        // Spinner and page states are centered in the page body: they follow the content too
        mProgress.setTranslationX(shift);
    }

    @Override
    public void onFocusContent() {
        focusOnContent();
    }

    @Override
    public void onSearchClicked() {
        if (isChannelsSearch() || isSectionSearch()) {
            showSearchKeyboard();
        } else {
            SearchPresenter.instance(getContext()).startSearch(null);
        }
    }

    @Override
    public void onMicClicked() {
        if (isChannelsSearch() || isSectionSearch()) {
            mVoice.start();
        } else {
            SearchPresenter.instance(getContext()).startVoice();
        }
    }

    @Override
    public void onLanguageClicked() {
        LanguageSettingsPresenter.instance(getContext()).show();
    }

    @Override
    public void onQuickToggleClicked() {
        QuickTogglePresenter.instance(getContext()).onClick();
        updateQuickToggle();
    }

    @Override
    public void onBackgroundVideoClicked() {
        ViewManager.instance(getContext()).startView(PlaybackView.class);
    }

    @Override
    public void onKindToggleClicked() {
        mPresenter.toggleKind(mSectionId);
    }

    @Override
    public void onAccountChanged(Account account) {
        // give a time to engine to fetch an updated icon url. The fragment's handler: the activity can be gone by then
        // (another account can bring another skin, see Skins)
        mHandler.removeCallbacks(mUpdateAccount);
        mHandler.postDelayed(mUpdateAccount, 1_000);
    }

    // Internal

    private boolean routeKey(int keyCode) {
        // The account picker covers the page: its keys stay in it (see ModernAccountPickerView#focusSearch)
        if (mAccountPicker != null) {
            return false;
        }

        if (mShellController != null && mShellController.isRailFocused()) {
            if (keyCode == ModernRtl.endKey(mContent)) {
                focusOnContent();
                return true;
            }

            return false;
        }

        if (keyCode == ModernRtl.startKey(mContent) && isAtStartEdge()) {
            if (mSection instanceof ModernSideListView && ((ModernSideListView) mSection).onStartEdge()) {
                return true;
            }

            if (mShellController != null) {
                mShellController.focusSelected(mSectionId != -1 ? mSectionId : (mRailModel.size() > 0 ? mRailModel.get(0).getId() : -1));
            }

            return true;
        }

        if (keyCode == KeyEvent.KEYCODE_DPAD_UP && mContent.hasFocus() && isAtTopEdge()) {
            // Pages without the top bar (or with the search button off) keep the focus where it is
            if (mShellState != null && mShellState.getSearchGroupVisible() && mShellState.getSearchEnabled()) {
                mShellController.focusSearch();
            }
            return true;
        }

        return false;
    }

    /**
     * The start key (Left, Right in a right-to-left language) from the first column (or from the top bar) enters the rail.
     */
    private boolean isAtStartEdge() {
        if (mSection instanceof ModernComposeRowsSection) {
            return ((ModernComposeRowsSection) mSection).isAtStartEdge();
        }

        if (mSection instanceof ModernGridView) {
            return ((ModernGridView) mSection).isAtStartEdge();
        }

        View focused = getView() != null ? getView().findFocus() : null;

        if (focused == null) {
            return false;
        }

        int startFocus = ModernRtl.startFocus(focused);
        Boolean gridEdge = isAtGridEdge(focused, startFocus);

        if (gridEdge != null) {
            return gridEdge;
        }

        View next = focused.focusSearch(startFocus);
        return next == null || next == focused || isInside(next, mShellView);
    }

    /**
     * Up from the first shelf (or grid row) reaches the search bar.
     */
    private boolean isAtTopEdge() {
        if (mSection instanceof ModernComposeRowsSection) {
            return ((ModernComposeRowsSection) mSection).isAtTopEdge();
        }

        if (mSection instanceof ModernGridView) {
            return ((ModernGridView) mSection).isAtTopEdge();
        }

        View focused = getView() != null ? getView().findFocus() : null;

        if (focused == null) {
            return false;
        }

        Boolean gridEdge = isAtGridEdge(focused, View.FOCUS_UP);

        if (gridEdge != null) {
            return gridEdge;
        }

        View next = focused.focusSearch(View.FOCUS_UP);
        return next == null || next == focused || !isInside(next, mContent);
    }

    /**
     * Edge check by item position, not by geometry: while a row scrolls (or with tiles partially
     * outside the screen) a geometric focus search may wrongly hit the rail or the top bar.
     * @return null when the focus isn't inside a grid
     */
    @Nullable
    private Boolean isAtGridEdge(View focused, int direction) {
        View child = focused;
        ViewParent parent = focused.getParent();

        while (parent instanceof View && parent != mContent) {
            if (parent instanceof BaseGridView) {
                BaseGridView grid = (BaseGridView) parent;
                int position = grid.getChildAdapterPosition(child);

                if (position != RecyclerView.NO_POSITION && grid.getLayoutManager() != null) {
                    boolean horizontal = grid instanceof HorizontalGridView;

                    if (direction == View.FOCUS_LEFT || direction == View.FOCUS_RIGHT) {
                        if (horizontal) {
                            return position == 0;
                        }
                        if (!isSingleColumn(grid)) {
                            // The first column is at the start: the right in a right-to-left language
                            return ModernRtl.isRtl(grid) ? child.getLeft() >= maxChildLeft(grid) : child.getLeft() <= minChildLeft(grid);
                        }
                    } else if (!horizontal) {
                        View first = grid.getLayoutManager().findViewByPosition(0);
                        return first != null && first.getTop() == child.getTop();
                    }
                }
            }

            child = (View) parent;
            parent = parent.getParent();
        }

        return null;
    }

    private static boolean isSingleColumn(ViewGroup grid) {
        return grid.getChildCount() < 2 || minChildLeft(grid) == maxChildLeft(grid);
    }

    private static int minChildLeft(ViewGroup grid) {
        int left = Integer.MAX_VALUE;
        for (int i = 0; i < grid.getChildCount(); i++) {
            left = Math.min(left, grid.getChildAt(i).getLeft());
        }
        return left;
    }

    private static int maxChildLeft(ViewGroup grid) {
        int left = Integer.MIN_VALUE;
        for (int i = 0; i < grid.getChildCount(); i++) {
            left = Math.max(left, grid.getChildAt(i).getLeft());
        }
        return left;
    }

    private static boolean isInside(View view, View parent) {
        View current = view;

        while (current != null) {
            if (current == parent) {
                return true;
            }
            current = current.getParent() instanceof View ? (View) current.getParent() : null;
        }

        return false;
    }

    private void showAccountPicker(List<Account> accounts) {
        if (getView() == null) {
            return;
        }

        if (mAccountPicker == null) {
            ViewGroup root = (ViewGroup) getView();
            mAccountPicker = ModernAccountPickerView.inflate(root);
            mAccountPicker.setListener(new ModernAccountPickerView.Listener() {
                @Override
                public void onAccountSelected(@Nullable Account account) {
                    Account selected = MediaServiceManager.instance().getSelectedAccount();
                    AccountSelectionPresenter.instance(getContext()).selectAccount(account);

                    // The top of the sidebar, not the section shown before
                    if (!Helpers.equals(account, selected)) {
                        // The new account's sidebar is its own
                        mPresenter.selectTopSection();
                    } else if (mRailModel.size() > 0 && mRailModel.get(0).getId() != mSectionId) {
                        // The same account: as a click in the rail, the section left keeps its position (shown again,
                        // the top would load again)
                        selectSection(0, true);
                    }

                    hideAccountPicker();
                }

                @Override
                public void onAccountSettings() {
                    AccountSettingsPresenter.instance(getContext()).show();
                }

                @Override
                public void onAddAccount() {
                    hideAccountPicker();
                    YTSignInPresenter.instance(getContext()).start();
                }
            });
            // Below the rail, like the reference
            root.addView(mAccountPicker, mShellView != null ? root.indexOfChild(mShellView) : root.getChildCount());
        }

        mAccountPicker.setAccounts(accounts);
    }

    private void hideAccountPicker() {
        if (mAccountPicker != null) {
            ((ViewGroup) mAccountPicker.getParent()).removeView(mAccountPicker);
            mAccountPicker = null;
            focusOnContent();
        }
    }

    private void showSection(BrowseSection section) {
        if (mAccountPicker != null) {
            ((ViewGroup) mAccountPicker.getParent()).removeView(mAccountPicker);
            mAccountPicker = null;
        }

        mSectionId = section.getId();
        if (mShellState != null) {
            mShellState.setSelectedId(mSectionId);
        }
        // The box of another section isn't the one of History, Subscriptions or the channels: a search listening ends
        if (mVoice != null) {
            mVoice.stop();
        }

        removeErrorView();
        mContent.removeAllViews();
        mSection = createSection(section);

        if (mSection != null) {
            mContent.addView(mSection.getView(), new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        // Named after the page shown (e.g. Search, Search history or Search channels), with its Videos/Shorts toggle. The clock and the
        // logo stay
        updateSearchBox();
        updateSearchGroup();
        updateKindToggle();

        applyProgress();

        mHandler.removeCallbacks(mOnSectionSelected);
        mHandler.postDelayed(mOnSectionSelected, SECTION_SELECTED_DELAY_MS);
    }

    /**
     * Pages with a side list show the spinner over their grid only, not over the list.
     */
    private void applyProgress() {
        if (mProgress == null) {
            return;
        }

        boolean ownLoading = mSection instanceof ModernSection.LoadingHost;
        mProgress.setVisibility(mIsLoading && !ownLoading ? View.VISIBLE : View.GONE);

        if (ownLoading) {
            ((ModernSection.LoadingHost) mSection).showLoading(mIsLoading);
        }
    }

    private boolean isShown(@Nullable BrowseSection section) {
        return section == null || section.getId() == mSectionId;
    }

    private void onSectionSelected() {
        if (mFocusOnContent) {
            mFocusOnContent = false;
            focusOnContent();
        }

        mPresenter.onSectionFocused(mSectionId);
    }

    private ModernSection createSection(BrowseSection section) {
        Context context = requireContext();

        switch (section.getType()) {
            case BrowseSection.TYPE_ROW:
                return new ModernComposeRowsSection(context, mPresenter, mCardPresenter);
            case BrowseSection.TYPE_GRID:
                ModernGridView grid = new ModernGridView(context, mPresenter, mCardPresenter);
                grid.setMessage(section.getMessage());
                return grid;
            case BrowseSection.TYPE_MULTI_GRID:
                if (section.getId() == MediaGroup.TYPE_CHANNEL_UPLOADS) {
                    return new ModernChannelsView(context, section.getTitle(), mPresenter, mCardPresenter);
                }
                return new ModernGridView(context, mPresenter, mCardPresenter);
            case BrowseSection.TYPE_SHORTS_GRID:
                ModernGridView shorts = new ModernGridView(context, mPresenter, mCardPresenter);
                shorts.setShorts(true);
                return shorts;
            case BrowseSection.TYPE_SETTINGS_GRID:
                return new ModernSettingsView(context, section.getTitle());
            case BrowseSection.TYPE_ERROR:
                mHandler.post(() -> showErrorView((ErrorFragmentData) section.getData()));
                return null;
        }

        return null;
    }

    private void applyPendingSelection() {
        if (mSection == null || mSection.isEmpty()) {
            return;
        }

        if (mPendingItemIndex != -1) {
            mSection.setPosition(mPendingItemIndex);
            mPendingItemIndex = -1;
        }

        if (mPendingItem != null) {
            mSection.selectItem(mPendingItem);
            mPendingItem = null;
        }
    }

    private void showErrorView(ErrorFragmentData data) {
        if (data == null || getContext() == null) {
            return;
        }

        boolean hadFocus = mContent.hasFocus();
        removeErrorView();

        // Page with a list (channels): the state of the shown item takes the place of the videos only
        if (mSection instanceof ModernSideListView && ((ModernSideListView) mSection).isColumnShown()) {
            mStateHost = (ModernSideListView) mSection;
            mStateHost.showState(ModernStatePage.create(getContext(), mStateHost, data, mStateHost::reloadShown));
            return;
        }

        if (mSection != null) {
            mSection.getView().setVisibility(View.GONE);
        }

        mErrorView = ModernStatePage.create(getContext(), mContent, data, () -> mPresenter.refresh());
        mErrorView.setAlpha(0);
        mContent.addView(mErrorView);
        mErrorView.animate().alpha(1).setDuration(ModernTheme.ANIM_FADE_MS).setInterpolator(ModernTheme.fadeInterpolator());

        if (hadFocus) {
            ModernStatePage.focus(mErrorView);
        }
    }

    private static void fadeIn(View view) {
        view.animate().cancel();
        view.setAlpha(0f);
        view.animate().alpha(1f).setDuration(ModernTheme.ANIM_FAST_MS).setInterpolator(ModernTheme.fadeInterpolator());
    }

    private void restoreSection() {
        if (mStateHost != null) {
            removeErrorView();
        }

        if (mErrorView != null) {
            removeErrorView();
            if (mSection != null) {
                mSection.getView().setVisibility(View.VISIBLE);
            }
        }
    }

    private void removeErrorView() {
        if (mStateHost != null) {
            mStateHost.clearState();
            mStateHost = null;
        }

        if (mErrorView != null) {
            mContent.removeView(mErrorView);
            mErrorView = null;
        }
    }

    /**
     * Same options as the classic title bar: top buttons (search, language, account),
     * the global clock and the way back to a video playing in the background.
     */
    private int resolveModernTextPrimary(final View view) {
        final var out = new TypedValue();

        return view.getContext().getTheme().resolveAttribute(R.attr.modernTextPrimary, out, true)
                ? out.data : android.graphics.Color.WHITE;
    }

    private void updateTopBar() {
        if (mShellState == null || getContext() == null) {
            return;
        }

        MainUIData mainUIData = MainUIData.instance(getContext());
        // The channels filter may have been switched in the settings
        updateSearchGroup();
        updateSearchBox();
        mShellState.setLanguageVisible(mainUIData.isTopButtonEnabled(MainUIData.TOP_BUTTON_CHANGE_LANGUAGE));
        // As the classic title bar: not in Child mode, the account is set by the parent
        mShellState.setAccountVisible(!isChildMode() && mainUIData.isTopButtonEnabled(MainUIData.TOP_BUTTON_BROWSE_ACCOUNTS));
        updateQuickToggle();

        boolean clockEnabled = GeneralData.instance(getContext()).isGlobalClockEnabled();
        mShellState.setShowClock(clockEnabled);

        if (mClockUpdater != null) {
            mClockUpdater.setShowClock(clockEnabled);
            mClockUpdater.setShowDate(clockEnabled);
            mClockUpdater.setEnabled(clockEnabled);
        }

        PlaybackPresenter playback = PlaybackPresenter.instance(getContext());
        Video video = playback.isRunningInBackground() ? playback.getVideo() : null;
        mShellState.setBackgroundVideoTitle(video != null ? video.getTitle() : null);
    }

    private boolean isChildMode() {
        return GeneralData.instance(getContext()).isChildModeEnabled();
    }

    /**
     * As the classic title bar (see NavigateTitleView): shown while a filter has its quick toggle on, not in Child mode.
     * The same button and icon in all the states, the three lines of the quick toggles: with a single filter it toggles it, its state
     * read aloud; else it opens the panel with them all.
     */
    private void updateQuickToggle() {
        if (mShellState == null || getContext() == null) {
            return;
        }

        QuickTogglePresenter presenter = QuickTogglePresenter.instance(getContext());
        boolean isShown = !isChildMode() && presenter.isEnabled();
        mShellState.setQuickToggleVisible(isShown);

        if (!isShown) {
            return;
        }

        int toggle = presenter.getSingleToggle();
        mShellState.setQuickToggleDescription(toggle == -1 ? getString(R.string.quick_toggles) : presenter.getState(toggle));
    }

    private void updateAccount() {
        if (mShellState == null || getActivity() == null || getActivity().isFinishing() || getActivity().isDestroyed()) {
            return;
        }

        Account current = MediaServiceManager.instance().getSelectedAccount();

        if (current != null) {
            mShellState.setAccountName(current.getName() != null ? current.getName() : current.getEmail());
        } else {
            mShellState.setAccountName(getString(R.string.dialog_add_account));
        }
    }

    private void updateRailModel() {
        if (mShellState == null) {
            return;
        }

        List<ShellSection> sections = new ArrayList<>();

        for (int i = 0; i < mRailModel.size(); i++) {
            BrowseSection section = mRailModel.get(i);
            sections.add(new ShellSection(section.getId(), section.getTitle() != null ? section.getTitle() : ""));
        }

        mShellState.setSections(sections);
    }
}
