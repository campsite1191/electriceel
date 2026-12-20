package com.campsite1191.cove.ui.modern.browse

import android.content.Context
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewParent
import android.widget.FrameLayout
import android.widget.ProgressBar
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import androidx.compose.ui.platform.ComposeView
import androidx.fragment.app.Fragment
import androidx.leanback.widget.BaseGridView
import androidx.leanback.widget.HorizontalGridView
import androidx.leanback.widget.SinglePresenterSelector
import androidx.recyclerview.widget.RecyclerView
import com.campsite1191.cove.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.BrowseSection
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsGroup
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.VideoGroup
import com.campsite1191.cove.smartyoutubetv2.common.app.models.errors.ErrorFragmentData
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.BrowsePresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.PlaybackPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.SplashPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.SearchPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.YTSignInPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.AccountSelectionPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.QuickTogglePresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.settings.AccountSettingsPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.views.BrowseView
import com.campsite1191.cove.smartyoutubetv2.common.app.views.PlaybackView
import com.campsite1191.cove.smartyoutubetv2.common.app.views.ViewManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.CrashRestorer
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager.AccountChangeListener
import com.campsite1191.cove.smartyoutubetv2.common.prefs.AiSListFilterData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.ChannelGroupFilterData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.CollaborationsData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.GeneralData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.HideContentData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.MainUIData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.OldVideosData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.OpenedVideosData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.StreamedData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.WatchLaterData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.common.DataChangeBase.OnDataChange
import com.campsite1191.cove.smartyoutubetv2.common.utils.SimpleEditDialog
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils
import com.campsite1191.cove.R
import com.campsite1191.cove.presenter.CardHold
import com.campsite1191.cove.ui.modern.common.ModernColorScheme
import com.campsite1191.cove.ui.modern.common.ModernRtl
import com.campsite1191.cove.ui.modern.common.ModernSpinner
import com.campsite1191.cove.ui.modern.common.ModernStatePage
import com.campsite1191.cove.ui.modern.common.ModernTheme
import com.campsite1191.cove.ui.modern.compose.ModernShellController
import com.campsite1191.cove.ui.modern.compose.ModernShellHost
import com.campsite1191.cove.ui.modern.compose.ModernShellState
import com.campsite1191.cove.ui.modern.compose.ShellSection
import com.campsite1191.cove.ui.modern.compose.setModernBrowseShellContent
import com.campsite1191.cove.ui.modern.search.ModernVoiceSearch
import com.campsite1191.cove.ui.modern.widgets.ModernCardPresenter
import com.campsite1191.cove.ui.widgets.time.CornerClocksUpdater
import java.util.ArrayList
import kotlin.math.max
import kotlin.math.min

/**
 * Modern main screen: navigation rail, top search bar and the content of the selected section.
 */
class ModernBrowseFragment : Fragment(), BrowseView, ModernShellHost, AccountChangeListener {
    private val railModel = RailModel()
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var presenter: BrowsePresenter
    private lateinit var shellView: ComposeView
    private lateinit var shellController: ModernShellController
    private lateinit var shellState: ModernShellState
    private lateinit var content: FrameLayout
    private lateinit var clockUpdater: CornerClocksUpdater
    private var progress: View? = null
    private var section: ModernSection? = null
    private var errorView: View? = null
    /**
     * Page with a list showing the state of its shown item in place of the videos.
     */
    private var stateHost: ModernSideListView? = null
    private var accountPicker: ModernAccountPickerView? = null
    private lateinit var voice: ModernVoiceSearch
    private val updateAccount = Runnable { updateAccount() }
    // A field: the data classes hold their listeners weakly
    private val onQuickToggleChange = OnDataChange { updateQuickToggle() }
    private lateinit var cardPresenter: SinglePresenterSelector
    private lateinit var crashRestorer: CrashRestorer
    private var sectionId = -1
    private var focusOnContent = false
    private var isFragmentCreated = false
    private var isLoading = false
    private var pendingItemIndex = -1
    private var pendingItem: Video? = null
    private val onSectionSelected = Runnable { onSectionSelected() }

    override fun onCreate(@Nullable savedInstanceState: Bundle?) {
        super.onCreate(null)

        crashRestorer = CrashRestorer(context, savedInstanceState)
        isFragmentCreated = true
        presenter = BrowsePresenter.instance(context)
        presenter.view = this
        val cardPresenter = ModernCardPresenter()
        // As the classic screens: the cards bound together show together, with their images (see CardHold)
        cardPresenter.enableImageHold(CardHold())
        cardPresenter.setOnItemViewLongPressedListener { _, item ->
            if (item is Video) {
                presenter.onVideoItemLongClicked(item)
            }
        }
        this.cardPresenter = SinglePresenterSelector(cardPresenter)
    }

    @Nullable
    override fun onCreateView(
        @NonNull inflater: LayoutInflater,
        @Nullable container: ViewGroup?,
        @Nullable savedInstanceState: Bundle?
    ): View {
        val root = object : FrameLayout(requireContext()) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.action == KeyEvent.ACTION_DOWN && routeKey(event.keyCode)) {
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }

        val frame = inflater.inflate(R.layout.modern_browse, root, false)
        root.addView(frame)
        content = frame.findViewById(R.id.modern_browse_content)
        val topBar = frame.findViewById<View>(R.id.modern_browse_top_bar)
        topBar?.visibility = View.GONE
        progress = frame.findViewById(R.id.modern_browse_progress)
        ModernSpinner.apply(progress as ProgressBar)
        clockUpdater = CornerClocksUpdater(requireContext())

        shellState = ModernShellState()
        shellController = ModernShellController()
        shellView = ComposeView(requireContext())
        shellView.setModernBrowseShellContent(shellController, shellState, this, clockUpdater)
        root.addView(shellView, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        // The mic searches by voice, as the remote's voice button does. A device without speech recognition opens the search with
        // the keyboard instead (see ModernSearchFragment), e.g. a Fire TV, whose keyboard takes the remote's mic.
        // While History, Subscriptions, Watch later or My videos is shown, the mic and the box search inside it (#187, #196, #197), as they
        // search inside a playlist on its screen (see ModernChannelUploadsFragment): the same pixels, its results in place of its cards.
        // The remote's search button stays YouTube's. On the Channels page they filter its channels by name (see isChannelsSearch).
        voice = ModernVoiceSearch(requireContext(), object : ModernVoiceSearch.Callback {
            override fun onListening(listening: Boolean) {
                shellState.micListening = listening

                if (listening) {
                    shellState.searchText = getString(androidx.leanback.R.string.lb_search_bar_hint_speech)
                } else {
                    updateSearchBox()
                }
            }

            override fun onPartialResult(text: String) {
                shellState.searchText = text
            }

            override fun onResult(text: String) {
                if (TextUtils.isEmpty(text)) {
                    return
                }

                if (isChannelsSearch) {
                    filterChannels(text)
                } else if (isSectionSearch) {
                    presenter.searchSection(text)
                }
            }

            override fun onUnavailable() {
                // As the search screen: the keyboard, with its own voice input where it has one
                showSearchKeyboard()
            }
        })
        // The quick toggles are changed in the settings and in the panel of the button too
        OldVideosData.instance(context).setOnChange(onQuickToggleChange)
        HideContentData.instance(context).setOnChange(onQuickToggleChange)
        WatchLaterData.instance(context).setOnChange(onQuickToggleChange)
        AiSListFilterData.instance(context).setOnChange(onQuickToggleChange)
        StreamedData.instance(context).setOnChange(onQuickToggleChange)
        CollaborationsData.instance(context).setOnChange(onQuickToggleChange)
        // The watched quick toggle waits for a watched option, some of them are here
        ChannelGroupFilterData.instance(context).setOnChange(onQuickToggleChange)
        OpenedVideosData.instance(context).setOnChange(onQuickToggleChange)
        updateBadge()

        return root
    }

    override fun onViewCreated(@NonNull view: View, @Nullable savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        MediaServiceManager.instance().addAccountListener(this)
        updateAccount()

        presenter.onViewInitialized()

        crashRestorer.restoreHeader { idx, video ->
            selectSection(idx, true)
            selectSectionItem(video!!)
        }
        crashRestorer.restorePlayback()
    }

    override fun onSaveInstanceState(@NonNull outState: Bundle) {
        super.onSaveInstanceState(outState)
        crashRestorer.persistHeaderIndex(outState, railModel.indexOf(sectionId))
        crashRestorer.persistVideo(outState, presenter.getCurrentVideo())
    }

    override fun onResume() {
        super.onResume()

        if (!isFragmentCreated) {
            presenter.onViewResumed()
        }

        isFragmentCreated = false
        updateTopBar()
    }

    override fun onPause() {
        super.onPause()

        if (this::voice.isInitialized) {
            voice.stop()
        }

        if (!isFragmentCreated) {
            presenter.onViewPaused()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()

        if (this::clockUpdater.isInitialized) {
            clockUpdater.setEnabled(false)
        }
        MediaServiceManager.instance().removeAccountListener(this)
        handler.removeCallbacksAndMessages(null)
    }

    override fun onDestroy() {
        super.onDestroy()
        // The activity of another skin may have taken its place already (see Skins)
        if (!presenter.isReplacedView(this)) {
            presenter.onViewDestroyed()
        }
    }

    /**
     * @return true if the back key was consumed
     */
    fun onBackPressed(): Boolean {
        if (accountPicker != null) {
            hideAccountPicker()
            return true
        }

        // The results of a search of History or Subscriptions close first, wherever the focus is (see BrowsePresenter.onBack)
        if (presenter.onBack()) {
            return true
        }

        if (this::shellController.isInitialized && !shellController.isRailFocused() && railModel.size() > 0) {
            shellController.focusSelected(if (sectionId != -1) sectionId else railModel.get(0).id)
            return true
        }

        return false
    }

    // BrowseView

    override fun addSection(index: Int, section: BrowseSection) {
        if (section == null) {
            return
        }

        val existing = railModel.indexOf(section.id)

        if (existing != -1 && (index == -1 || existing == index)) {
            return
        }

        railModel.add(index, section)
        updateRailModel()
    }

    override fun removeSection(section: BrowseSection) {
        if (section == null) {
            return
        }

        railModel.remove(section.id)
        updateRailModel()
    }

    override fun removeAllSections() {
        railModel.clear()
        updateRailModel()
    }

    override fun selectSection(index: Int, focusOnContent: Boolean) {
        if (index < 0 || railModel.size() == 0) {
            return
        }

        this.focusOnContent = focusOnContent
        val fixedIndex = if (index < railModel.size()) index else railModel.size() - 1
        showSection(railModel.get(fixedIndex))
    }

    override fun updateSection(group: VideoGroup) {
        // Fast scrolling in the rail: drop late results of a section that isn't shown anymore
        if (group != null && !isShown(group.getSection())) {
            return
        }

        restoreSection()
        val section = section

        if (section != null) {
            val wasEmpty = section.isEmpty()
            section.update(group)
            applyPendingSelection()

            // The first content fades in instead of popping (side list pages fade their parts themselves)
            if (wasEmpty && !section.isEmpty() && section !is ModernSideListView) {
                fadeIn(section.getView())
            }
        }
    }

    override fun updateSection(group: SettingsGroup) {
        if (group != null && !isShown(group.getCategory())) {
            return
        }

        restoreSection()
        val section = section

        if (section is ModernSettingsView) {
            section.update(group)
        }
    }

    override fun clearSection(section: BrowseSection) {
        val shown = this.section
        if (shown != null && isShown(section)) {
            shown.clear()
        }
    }

    override fun selectSectionItem(index: Int) {
        if (index < 0) {
            return
        }

        pendingItemIndex = index
        pendingItem = null
        applyPendingSelection()
    }

    override fun selectSectionItem(item: Video) {
        if (item == null) {
            return
        }

        pendingItem = item
        pendingItemIndex = -1
        applyPendingSelection()
    }

    override fun showError(data: ErrorFragmentData) {
        showErrorView(data)
    }

    override fun showProgressBar(show: Boolean) {
        handler.post {
            isLoading = show
            applyProgress()
        }
    }

    override fun isProgressBarShowing(): Boolean {
        return isLoading
    }

    override fun focusOnContent() {
        val errorView = errorView
        if (errorView != null) {
            ModernStatePage.focus(errorView)
        } else {
            section?.focusContent()
        }
    }

    override fun isEmpty(): Boolean {
        val section = section
        return section == null || section.isEmpty()
    }

    override fun setSectionSearchQuery(@Nullable query: String?) {
        updateSearchBox()
    }

    override fun recreateSection(section: BrowseSection) {
        // The page shown, made again for its type: it loads it (see showSection)
        if (section != null && section.id == sectionId) {
            showSection(section)
        }
    }

    /**
     * The kind of the grid of the page shown, its videos or its shorts, with its icon: OK shows the other (see BrowsePresenter.toggleKind).
     * Gone on the pages without one: the quick toggle after it sits next to the search box, spaced as the mic and the box.
     */
    override fun updateKindToggle() {
        if (!this::shellState.isInitialized || context == null) {
            return
        }

        shellState.kindToggleVisible = presenter.hasKindToggle(sectionId)
        shellState.kindToggleShorts = presenter.isShortsShown(sectionId)
    }

    /**
     * History, Subscriptions, Watch later or My videos is shown and can be searched: the mic and the box search inside it, not YouTube
     * (see BrowsePresenter.searchSection)
     */
    private val isSectionSearch: Boolean
        get() = presenter.isSearchable(sectionId)

    /**
     * The Channels page with its filter on (UI setting, like the field of the classic look): the mic and the box filter its channels
     * by name (see ModernChannelsView), not YouTube
     */
    private val isChannelsSearch: Boolean
        get() = section is ModernChannelsView && MainUIData.instance(context).isChannelsFilterEnabled

    /**
     * The keyboard of the search of the shown page: its channels, History, Subscriptions, Watch later or My videos
     */
    private fun showSearchKeyboard() {
        val section = section

        if (isChannelsSearch && section is ModernChannelsView) {
            // Empty: all the channels again
            SimpleEditDialog.showSearch(
                context, getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.search_box_channels),
                section.filter, { text ->
                    filterChannels(text)
                    true
                }, true
            )
            return
        }

        SimpleEditDialog.showSearch(
            context, getString(BrowsePresenter.getSectionSearchName(sectionId)),
            presenter.getSectionSearchQuery(), { query ->
                if (!TextUtils.isEmpty(query)) {
                    presenter.searchSection(query)
                }
                true
            }
        )
    }

    private fun filterChannels(text: String?) {
        if (isChannelsSearch) {
            (section as ModernChannelsView?)?.filter = text
            updateSearchBox()
        }
    }

    /**
     * The search group of the top bar. On the Channels page, while its filter is on: the mic and the box filtering the channels, whatever
     * the search button. Hidden on the pages that don't search, its space kept: their title stays where it is (see ModernSideListView).
     */
    private fun updateSearchGroup() {
        if (!this::shellState.isInitialized || context == null) {
            return
        }

        val isChannelsSearch = isChannelsSearch
        val section = section
        val isShown = isChannelsSearch || !(section is ModernSideListView || section is ModernSettingsView)
        shellState.searchGroupVisible = isShown

        val search = isChannelsSearch || MainUIData.instance(context).isTopButtonEnabled(MainUIData.TOP_BUTTON_SEARCH)
        shellState.searchEnabled = search
    }

    /**
     * The query whose results are shown in place of the cards of History, Subscriptions, Watch later or My videos, Search history, Search
     * subscriptions, Search Watch later or Search My videos before one while the box searches it. The channels' filter, Search channels
     * before one, while the box filters them. Search otherwise. Only the text changes: the box has its width.
     */
    private fun updateSearchBox() {
        if (!this::shellState.isInitialized || context == null) {
            return
        }

        if (isChannelsSearch) {
            val filter = (section as? ModernChannelsView)?.filter
            shellState.searchText = if (TextUtils.isEmpty(filter)) {
                getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.search_box_channels)
            } else {
                filter!!
            }
            return
        }

        val isSectionSearch = isSectionSearch
        val query = if (isSectionSearch) presenter.getSectionSearchQuery() else null

        if (query != null) {
            shellState.searchText = query
        } else if (isSectionSearch) {
            shellState.searchText = getString(BrowsePresenter.getSectionSearchName(sectionId))
        } else {
            shellState.searchText = getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.settings_search)
        }
    }

    override fun updateBadge() {
        val context = context ?: return

        if (!this::shellState.isInitialized) {
            return
        }

        // Started through a bridge app: its icon replaces the logo, like the classic title
        val splashPresenter = SplashPresenter.instance(context)
        val bridgeIcon: Drawable? = Utils.getDrawable(context, splashPresenter.getBridgePackageName(), "app_icon")

        // Logo of the color scheme, none on the OLED schemes (like the classic interface)
        val logoResId = ModernColorScheme.logo(context)
        shellState.logoResId = if (bridgeIcon != null) 0 else logoResId
    }

    // Rail

    override fun onSectionFocused(sectionId: Int) {
        val index = railModel.indexOf(sectionId)

        if (index != -1) {
            showSection(railModel.get(index))
        }
    }

    override fun onSectionClicked(sectionId: Int) {
        if (sectionId != this.sectionId) {
            focusOnContent = true
            onSectionFocused(sectionId)
        } else {
            presenter.onSectionFocused(sectionId)
            focusOnContent()
        }
    }

    override fun onSectionLongPressed(sectionId: Int) {
        presenter.onSectionLongPressed(sectionId)
    }

    override fun onAccountClicked() {
        MediaServiceManager.instance().loadAccounts { accounts -> showAccountPicker(accounts) }
    }

    override fun onAccountLongClicked() {
        AccountSettingsPresenter.instance(requireContext()).show()
    }

    override fun onExpandChanged(fraction: Float) {
        // Away from the rail: toward the end of the screen
        val shift = ModernRtl.towardEnd(content, resources.getDimensionPixelSize(R.dimen.modern_rail_content_shift_expanded) * fraction)
        content.translationX = shift
        // Spinner and page states are centered in the page body: they follow the content too
        progress?.translationX = shift
    }

    override fun onFocusContent() {
        focusOnContent()
    }

    override fun onSearchClicked() {
        if (isChannelsSearch || isSectionSearch) {
            showSearchKeyboard()
        } else {
            SearchPresenter.instance(context).startSearch(null)
        }
    }

    override fun onMicClicked() {
        if (isChannelsSearch || isSectionSearch) {
            voice.start()
        } else {
            SearchPresenter.instance(context).startVoice()
        }
    }

    override fun onQuickToggleClicked() {
        QuickTogglePresenter.instance(requireContext()).onClick()
        updateQuickToggle()
    }

    override fun onBackgroundVideoClicked() {
        ViewManager.instance(context).startView(PlaybackView::class.java)
    }

    override fun onKindToggleClicked() {
        presenter.toggleKind(sectionId)
    }

    override fun onAccountChanged(account: Account?) {
        // give a time to engine to fetch an updated icon url. The fragment's handler: the activity can be gone by then
        // (another account can bring another skin, see Skins)
        handler.removeCallbacks(updateAccount)
        handler.postDelayed(updateAccount, 1_000)
    }

    // Internal

    private fun routeKey(keyCode: Int): Boolean {
        // The account picker covers the page: its keys stay in it (see ModernAccountPickerView#focusSearch)
        if (accountPicker != null) {
            return false
        }

        if (this::shellController.isInitialized && shellController.isRailFocused()) {
            if (keyCode == ModernRtl.endKey(content)) {
                focusOnContent()
                return true
            }

            return false
        }

        if (keyCode == ModernRtl.startKey(content) && isAtStartEdge) {
            val section = section
            if (section is ModernSideListView && section.onStartEdge()) {
                return true
            }

            if (this::shellController.isInitialized) {
                shellController.focusSelected(if (sectionId != -1) sectionId else if (railModel.size() > 0) railModel.get(0).id else -1)
            }

            return true
        }

        if (keyCode == KeyEvent.KEYCODE_DPAD_UP && content.hasFocus() && isAtTopEdge) {
            // Pages without the top bar (or with the search button off) keep the focus where it is
            if (this::shellState.isInitialized && shellState.searchGroupVisible && shellState.searchEnabled) {
                shellController.focusSearch()
            }
            return true
        }

        return false
    }

    /**
     * The start key (Left, Right in a right-to-left language) from the first column (or from the top bar) enters the rail.
     */
    private val isAtStartEdge: Boolean
        get() {
            val section = section

            if (section is ModernComposeRowsSection) {
                return section.isAtStartEdge()
            }

            if (section is ModernGridView) {
                return section.isAtStartEdge()
            }

            val focused = view?.findFocus() ?: return false

            val startFocus = ModernRtl.startFocus(focused)
            val gridEdge = isAtGridEdge(focused, startFocus)

            if (gridEdge != null) {
                return gridEdge
            }

            val next = focused.focusSearch(startFocus)
            return next == null || next === focused || isInside(next, shellView)
        }

    /**
     * Up from the first shelf (or grid row) reaches the search bar.
     */
    private val isAtTopEdge: Boolean
        get() {
            val section = section

            if (section is ModernComposeRowsSection) {
                return section.isAtTopEdge()
            }

            if (section is ModernGridView) {
                return section.isAtTopEdge()
            }

            val focused = view?.findFocus() ?: return false

            val gridEdge = isAtGridEdge(focused, View.FOCUS_UP)

            if (gridEdge != null) {
                return gridEdge
            }

            val next = focused.focusSearch(View.FOCUS_UP)
            return next == null || next === focused || !isInside(next, content)
        }

    /**
     * Edge check by item position, not by geometry: while a row scrolls (or with tiles partially
     * outside the screen) a geometric focus search may wrongly hit the rail or the top bar.
     * @return null when the focus isn't inside a grid
     */
    @Nullable
    private fun isAtGridEdge(focused: View, direction: Int): Boolean? {
        var child: View = focused
        var parent: ViewParent? = focused.parent

        while (parent is View && parent !== content) {
            if (parent is BaseGridView) {
                val grid = parent
                val position = grid.getChildAdapterPosition(child)

                if (position != RecyclerView.NO_POSITION && grid.layoutManager != null) {
                    val horizontal = grid is HorizontalGridView

                    if (direction == View.FOCUS_LEFT || direction == View.FOCUS_RIGHT) {
                        if (horizontal) {
                            return position == 0
                        }
                        if (!isSingleColumn(grid)) {
                            // The first column is at the start: the right in a right-to-left language
                            return if (ModernRtl.isRtl(grid)) child.left >= maxChildLeft(grid) else child.left <= minChildLeft(grid)
                        }
                    } else if (!horizontal) {
                        val first = grid.layoutManager!!.findViewByPosition(0)
                        return first != null && first.top == child.top
                    }
                }
            }

            child = parent as View
            parent = parent.parent
        }

        return null
    }

    private fun showAccountPicker(accounts: List<Account>?) {
        if (view == null) {
            return
        }

        if (accountPicker == null) {
            val root = view as ViewGroup
            val accountPicker = ModernAccountPickerView.inflate(root)
            accountPicker.setListener(object : ModernAccountPickerView.Listener {
                override fun onAccountSelected(@Nullable account: Account?) {
                    val selected = MediaServiceManager.instance().getSelectedAccount()
                    AccountSelectionPresenter.instance(requireContext()).selectAccount(account)

                    // The top of the sidebar, not the section shown before
                    if (!Helpers.equals(account, selected)) {
                        // The new account's sidebar is its own
                        presenter.selectTopSection()
                    } else if (railModel.size() > 0 && railModel.get(0).id != sectionId) {
                        // The same account: as a click in the rail, the section left keeps its position (shown again,
                        // the top would load again)
                        selectSection(0, true)
                    }

                    hideAccountPicker()
                }

                override fun onAccountSettings() {
                    AccountSettingsPresenter.instance(requireContext()).show()
                }

                override fun onAddAccount() {
                    hideAccountPicker()
                    YTSignInPresenter.instance(context).start()
                }
            })
            // Below the rail, like the reference
            root.addView(accountPicker, if (this::shellView.isInitialized) root.indexOfChild(shellView) else root.childCount)
            this.accountPicker = accountPicker
        }

        accountPicker!!.setAccounts(accounts)
    }

    private fun hideAccountPicker() {
        val accountPicker = accountPicker
        if (accountPicker != null) {
            (accountPicker.parent as ViewGroup).removeView(accountPicker)
            this.accountPicker = null
            focusOnContent()
        }
    }

    private fun showSection(section: BrowseSection) {
        val context = requireContext()
        val accountPicker = accountPicker
        if (accountPicker != null) {
            (accountPicker.parent as ViewGroup).removeView(accountPicker)
            this.accountPicker = null
        }

        sectionId = section.id
        if (this::shellState.isInitialized) {
            shellState.selectedId = sectionId
        }
        // The box of another section isn't the one of History, Subscriptions or the channels: a search listening ends
        if (this::voice.isInitialized) {
            voice.stop()
        }

        removeErrorView()
        content.removeAllViews()
        this.section = createSection(section)

        val shown = this.section
        if (shown != null) {
            content.addView(shown.getView(), FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }

        // Named after the page shown (e.g. Search, Search history or Search channels), with its Videos/Shorts toggle. The clock and the
        // logo stay
        updateSearchBox()
        updateSearchGroup()
        updateKindToggle()

        applyProgress()

        handler.removeCallbacks(onSectionSelected)
        handler.postDelayed(onSectionSelected, SECTION_SELECTED_DELAY_MS)
    }

    /**
     * Pages with a side list show the spinner over their grid only, not over the list.
     */
    private fun applyProgress() {
        val progress = progress ?: return
        val section = section
        val ownLoading = section is ModernSection.LoadingHost
        progress.visibility = if (isLoading && !ownLoading) View.VISIBLE else View.GONE

        if (ownLoading) {
            (section as ModernSection.LoadingHost).showLoading(isLoading)
        }
    }

    private fun isShown(@Nullable section: BrowseSection?): Boolean {
        return section == null || section.id == sectionId
    }

    private fun onSectionSelected() {
        if (focusOnContent) {
            focusOnContent = false
            focusOnContent()
        }

        presenter.onSectionFocused(sectionId)
    }

    private fun createSection(section: BrowseSection): ModernSection? {
        val context = requireContext()

        when (section.getType()) {
            BrowseSection.TYPE_ROW -> return ModernComposeRowsSection(context, presenter, cardPresenter)
            BrowseSection.TYPE_GRID -> {
                val grid = ModernGridView(context, presenter, cardPresenter)
                grid.setMessage(section.getMessage())
                return grid
            }
            BrowseSection.TYPE_MULTI_GRID -> {
                return if (section.id == MediaGroup.TYPE_CHANNEL_UPLOADS) {
                    ModernChannelsView(context, section.getTitle() ?: "", presenter, cardPresenter)
                } else {
                    ModernGridView(context, presenter, cardPresenter)
                }
            }
            BrowseSection.TYPE_SHORTS_GRID -> {
                val shorts = ModernGridView(context, presenter, cardPresenter)
                shorts.setShorts(true)
                return shorts
            }
            BrowseSection.TYPE_SETTINGS_GRID -> return ModernSettingsView(context, section.getTitle() ?: "")
            BrowseSection.TYPE_ERROR -> {
                handler.post { showErrorView(section.getData() as ErrorFragmentData?) }
                return null
            }
        }

        return null
    }

    private fun applyPendingSelection() {
        val section = section
        if (section == null || section.isEmpty()) {
            return
        }

        if (pendingItemIndex != -1) {
            section.setPosition(pendingItemIndex)
            pendingItemIndex = -1
        }

        val pendingItem = pendingItem
        if (pendingItem != null) {
            section.selectItem(pendingItem)
            this.pendingItem = null
        }
    }

    private fun showErrorView(data: ErrorFragmentData?) {
        val context = context ?: return

        if (data == null) {
            return
        }

        val hadFocus = content.hasFocus()
        removeErrorView()

        // Page with a list (channels): the state of the shown item takes the place of the videos only
        val section = section
        if (section is ModernSideListView && section.isColumnShown()) {
            stateHost = section
            section.showState(ModernStatePage.create(context, section, data, section::reloadShown))
            return
        }

        if (section != null) {
            section.getView().visibility = View.GONE
        }

        errorView = ModernStatePage.create(context, content, data) { presenter.refresh() }
        errorView!!.alpha = 0f
        content.addView(errorView)
        errorView!!.animate().alpha(1f).setDuration(ModernTheme.ANIM_FADE_MS.toLong()).interpolator = ModernTheme.fadeInterpolator()

        if (hadFocus) {
            ModernStatePage.focus(errorView!!)
        }
    }

    private fun restoreSection() {
        if (stateHost != null) {
            removeErrorView()
        }

        if (errorView != null) {
            removeErrorView()
            section?.getView()?.visibility = View.VISIBLE
        }
    }

    private fun removeErrorView() {
        val stateHost = stateHost
        if (stateHost != null) {
            stateHost.clearState()
            this.stateHost = null
        }

        val errorView = errorView
        if (errorView != null) {
            content.removeView(errorView)
            this.errorView = null
        }
    }

    private fun updateTopBar() {
        if (!this::shellState.isInitialized || context == null) {
            return
        }

        val mainUIData = MainUIData.instance(context)
        // The channels filter may have been switched in the settings
        updateSearchGroup()
        updateSearchBox()
        // As the classic title bar: not in Child mode, the account is set by the parent
        shellState.accountVisible = !isChildMode && mainUIData.isTopButtonEnabled(MainUIData.TOP_BUTTON_BROWSE_ACCOUNTS)
        updateQuickToggle()

        val clockEnabled = GeneralData.instance(context).isGlobalClockEnabled
        shellState.showClock = clockEnabled

        if (this::clockUpdater.isInitialized) {
            clockUpdater.showClock = clockEnabled
            clockUpdater.showDate = clockEnabled
            clockUpdater.setEnabled(clockEnabled)
        }

        val playback = PlaybackPresenter.instance(context)
        val video = if (playback.isRunningInBackground()) playback.getVideo() else null
        shellState.backgroundVideoTitle = video?.getTitle()
    }

    private val isChildMode: Boolean
        get() = GeneralData.instance(context).isChildModeEnabled

    /**
     * As the classic title bar (see NavigateTitleView): shown while a filter has its quick toggle on, not in Child mode.
     * The same button and icon in all the states, the three lines of the quick toggles: with a single filter it toggles it, its state
     * read aloud; else it opens the panel with them all.
     */
    private fun updateQuickToggle() {
        if (!this::shellState.isInitialized || context == null) {
            return
        }

        val presenter = QuickTogglePresenter.instance(requireContext())
        val isShown = !isChildMode && presenter.isEnabled()
        shellState.quickToggleVisible = isShown

        if (!isShown) {
            return
        }

        val toggle = presenter.getSingleToggle()
        shellState.quickToggleDescription = if (toggle == -1) {
            getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.quick_toggles)
        } else {
            presenter.getState(toggle)
        }
    }

    private fun updateAccount() {
        val activity = activity
        if (!this::shellState.isInitialized || activity == null || activity.isFinishing || activity.isDestroyed) {
            return
        }

        val current = MediaServiceManager.instance().getSelectedAccount()

        shellState.accountName = if (current != null) current.name ?: current.email ?: ""
        else getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.dialog_add_account)
    }

    private fun updateRailModel() {
        if (!this::shellState.isInitialized) {
            return
        }

        val sections = ArrayList<ShellSection>()

        for (i in 0 until railModel.size()) {
            val section = railModel.get(i)
            sections.add(ShellSection(section.id, section.getTitle() ?: ""))
        }

        shellState.sections = sections
    }

    private companion object {
        private const val SECTION_SELECTED_DELAY_MS = 100L

        private fun isSingleColumn(grid: ViewGroup): Boolean {
            return grid.childCount < 2 || minChildLeft(grid) == maxChildLeft(grid)
        }

        private fun minChildLeft(grid: ViewGroup): Int {
            var left = Int.MAX_VALUE
            for (i in 0 until grid.childCount) {
                left = min(left, grid.getChildAt(i).left)
            }
            return left
        }

        private fun maxChildLeft(grid: ViewGroup): Int {
            var left = Int.MIN_VALUE
            for (i in 0 until grid.childCount) {
                left = max(left, grid.getChildAt(i).left)
            }
            return left
        }

        private fun isInside(view: View?, parent: View): Boolean {
            var current: View? = view

            while (current != null) {
                if (current === parent) {
                    return true
                }
                current = current.parent as? View
            }

            return false
        }

        private fun fadeIn(view: View) {
            view.animate().cancel()
            view.alpha = 0f
            view.animate().alpha(1f).setDuration(ModernTheme.ANIM_FAST_MS.toLong()).interpolator = ModernTheme.fadeInterpolator()
        }
    }
}
