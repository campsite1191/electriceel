package com.campsite1191.cove.ui.browse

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.res.getDrawableOrThrow
import androidx.recyclerview.widget.RecyclerView
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.ChannelGroupFilterData
import com.campsite1191.cove.config.prefs.CollaborationsData
import com.campsite1191.cove.config.prefs.GeneralData
import com.campsite1191.cove.config.prefs.HideContentData
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.config.prefs.OldVideosData
import com.campsite1191.cove.config.prefs.OpenedVideosData
import com.campsite1191.cove.config.prefs.StreamedData
import com.campsite1191.cove.config.prefs.WatchLaterData
import com.campsite1191.cove.config.prefs.common.DataChangeBase.OnDataChange
import com.campsite1191.cove.config.presenters.settings.AccountSettingsPresenter
import com.campsite1191.cove.di.AccountSelectionEntryPoint
import com.campsite1191.cove.di.PlaybackEntryPoint
import com.campsite1191.cove.manager.CrashRestorer
import com.campsite1191.cove.manager.MediaServiceManager
import com.campsite1191.cove.manager.MediaServiceManager.AccountChangeListener
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.model.BrowseSection
import com.campsite1191.cove.model.SettingsGroup
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.model.errors.ErrorData
import com.campsite1191.cove.presenter.BrowsePresenter
import com.campsite1191.cove.presenter.SearchPresenter
import com.campsite1191.cove.presenter.SplashPresenter
import com.campsite1191.cove.presenter.YTSignInPresenter
import com.campsite1191.cove.presenter.dialogs.QuickTogglePresenter
import com.campsite1191.cove.ui.components.ColorScheme
import com.campsite1191.cove.ui.components.CoveTheme
import com.campsite1191.cove.ui.components.Rtl
import com.campsite1191.cove.ui.components.Spinner
import com.campsite1191.cove.ui.components.StatePage
import com.campsite1191.cove.ui.common.ScreenController
import com.campsite1191.cove.ui.components.Theme
import com.campsite1191.cove.ui.components.ShellController
import com.campsite1191.cove.ui.components.ShellHost
import com.campsite1191.cove.ui.components.ShellSection
import com.campsite1191.cove.ui.components.ShellState
import com.campsite1191.cove.ui.components.ambientBackdropGlow
import com.campsite1191.cove.ui.components.setBrowseShellContent
import com.campsite1191.cove.ui.widgets.time.CornerClocksUpdater
import com.campsite1191.cove.util.SimpleEditDialog
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.view.BrowseView
import com.campsite1191.cove.view.PlaybackView
import com.campsite1191.cove.view.ViewManager
import kotlin.math.max
import kotlin.math.min
import kotlin.properties.Delegates


/**
 * Cove main screen: navigation rail, top search bar and the content of the selected section.
 */
class BrowseController(context: Context) :
    ScreenController(context),
    BrowseView,
    ShellHost,
    AccountChangeListener {
    private var mainUIDataBacking: MainUIData? = null
    var mainUIData: MainUIData
        get() = requireNotNull(mainUIDataBacking)
        set(value) { mainUIDataBacking = value }

    private var generalDataBacking: GeneralData? = null
    var generalData: GeneralData
        get() = requireNotNull(generalDataBacking)
        set(value) { generalDataBacking = value }

    private var searchPresenterBacking: SearchPresenter? = null
    var searchPresenter: SearchPresenter
        get() = requireNotNull(searchPresenterBacking)
        set(value) { searchPresenterBacking = value }

    private var splashPresenterBacking: SplashPresenter? = null
    var splashPresenter: SplashPresenter
        get() = requireNotNull(splashPresenterBacking)
        set(value) { splashPresenterBacking = value }

    private var mediaServiceManagerBacking: MediaServiceManager? = null
    var mediaServiceManager: MediaServiceManager
        get() = requireNotNull(mediaServiceManagerBacking)
        set(value) { mediaServiceManagerBacking = value }

    private val railModel = RailModel()
    private val handler = Handler.createAsync(Looper.getMainLooper())

    private var presenterBacking: BrowsePresenter? = null
    var presenter: BrowsePresenter
        get() = requireNotNull(presenterBacking)
        set(value) { presenterBacking = value }

    private var ytSignInPresenterBacking: YTSignInPresenter? = null
    var ytSignInPresenter: YTSignInPresenter
        get() = requireNotNull(ytSignInPresenterBacking)
        set(value) { ytSignInPresenterBacking = value }

    private var quickTogglePresenterBacking: QuickTogglePresenter? = null
    var quickTogglePresenter: QuickTogglePresenter
        get() = requireNotNull(quickTogglePresenterBacking)
        set(value) { quickTogglePresenterBacking = value }

    private var accountSettingsPresenterBacking: AccountSettingsPresenter? = null
    var accountSettingsPresenter: AccountSettingsPresenter
        get() = requireNotNull(accountSettingsPresenterBacking)
        set(value) { accountSettingsPresenterBacking = value }

    private var viewManagerBacking: ViewManager? = null
    var viewManager: ViewManager
        get() = requireNotNull(viewManagerBacking)
        set(value) { viewManagerBacking = value }

    private var channelGroupFilterDataBacking: ChannelGroupFilterData? = null
    var channelGroupFilterData: ChannelGroupFilterData
        get() = requireNotNull(channelGroupFilterDataBacking)
        set(value) { channelGroupFilterDataBacking = value }

    private var watchLaterDataBacking: WatchLaterData? = null
    var watchLaterData: WatchLaterData
        get() = requireNotNull(watchLaterDataBacking)
        set(value) { watchLaterDataBacking = value }

    private var collaborationsDataBacking: CollaborationsData? = null
    var collaborationsData: CollaborationsData
        get() = requireNotNull(collaborationsDataBacking)
        set(value) { collaborationsDataBacking = value }

    private var oldVideosDataBacking: OldVideosData? = null
    var oldVideosData: OldVideosData
        get() = requireNotNull(oldVideosDataBacking)
        set(value) { oldVideosDataBacking = value }

    private var openedVideosDataBacking: OpenedVideosData? = null
    var openedVideosData: OpenedVideosData
        get() = requireNotNull(openedVideosDataBacking)
        set(value) { openedVideosDataBacking = value }

    private var streamedDataBacking: StreamedData? = null
    var streamedData: StreamedData
        get() = requireNotNull(streamedDataBacking)
        set(value) { streamedDataBacking = value }

    private var hideContentDataBacking: HideContentData? = null
    var hideContentData: HideContentData
        get() = requireNotNull(hideContentDataBacking)
        set(value) { hideContentDataBacking = value }

    private var shellViewBacking: ComposeView? = null
    private var shellView: ComposeView
        get() = requireNotNull(shellViewBacking)
        set(value) { shellViewBacking = value }
    private var shellControllerBacking: ShellController? = null
    private var shellController: ShellController
        get() = requireNotNull(shellControllerBacking)
        set(value) { shellControllerBacking = value }
    private var shellStateBacking: ShellState? = null
    private var shellState: ShellState
        get() = requireNotNull(shellStateBacking)
        set(value) { shellStateBacking = value }
    private var content: FrameLayout by Delegates.notNull()
    private var clockUpdaterBacking: CornerClocksUpdater? = null
    private var clockUpdater: CornerClocksUpdater
        get() = requireNotNull(clockUpdaterBacking)
        set(value) { clockUpdaterBacking = value }
    private var progress: View? = null
    private var section: Section? = null
    private var errorView: View? = null

    /**
     * Page with a list showing the state of its shown item in place of the videos.
     */
    private var stateHost: SideListView? = null
    private var accountPicker: AccountPickerView? = null
    private val updateAccount: Runnable = { updateAccount() }

    // A field: the data classes hold their listeners weakly
    private val onQuickToggleChange = OnDataChange { updateQuickToggle() }
    private var crashRestorer: CrashRestorer by Delegates.notNull()
    private var sectionId = -1
    private var focusOnContent = false
    private var isFragmentCreated = false
    private var isLoading = false
    private var pendingItemIndex = -1
    private var pendingItem: Video? = null
    private val onSectionSelected: Runnable = { onSectionSelected() }

    override fun onCreate(savedInstanceState: Bundle?) {

        crashRestorer = CrashRestorer(context, savedInstanceState)
        isFragmentCreated = true
        presenter.view = this
    }

    override fun onCreateView(savedInstanceState: Bundle?): View {
        val root = object : FrameLayout(requireContext()) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.action == KeyEvent.ACTION_DOWN && routeKey(event.keyCode)) {
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }

        content = FrameLayout(requireContext()).apply {
            id = R.id.browse_content
            clipChildren = false
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT).apply {
                topMargin = resources.getDimensionPixelSize(R.dimen.first_shelf_y)
            }
        }
        root.addView(content)

        val res = resources
        val progressWrapper = FrameLayout(requireContext()).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT).apply {
                marginStart = res.getDimensionPixelSize(R.dimen.content_left)
                topMargin = res.getDimensionPixelSize(R.dimen.first_shelf_y)
                marginEnd = res.getDimensionPixelSize(R.dimen.grid_end_margin)
            }
        }
        val spinner = Spinner.createView(requireContext(), contained = false).apply {
            id = R.id.browse_progress
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.CENTER
            )
        }
        progress = spinner
        progressWrapper.addView(spinner)
        root.addView(progressWrapper)
        clockUpdater = CornerClocksUpdater(requireContext())

        shellState = ShellState()
        val ambientBackdrop = ComposeView(requireContext()).apply {
            isFocusable = false
            isFocusableInTouchMode = false
            setContent {
                CoveTheme {
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .ambientBackdropGlow(shellState.ambientColor)
                    )
                }
            }
        }
        root.addView(ambientBackdrop, 0, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        shellController = ShellController()
        shellView = ComposeView(requireContext())
        shellView.setBrowseShellContent(shellController, shellState, this, clockUpdater)
        root.addView(shellView, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        // The quick toggles are changed in the settings and in the panel of the button too
        oldVideosData.registerOnChange(onQuickToggleChange)
        hideContentData.registerOnChange(onQuickToggleChange)
        watchLaterData.registerOnChange(onQuickToggleChange)
        streamedData.registerOnChange(onQuickToggleChange)
        collaborationsData.registerOnChange(onQuickToggleChange)
        // The watched quick toggle waits for a watched option, some of them are here
        channelGroupFilterData.registerOnChange(onQuickToggleChange)
        openedVideosData.registerOnChange(onQuickToggleChange)
        updateBadge()
        rootView = root
        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {

        mediaServiceManager.addAccountListener(this)
        updateAccount()

        presenter.onViewInitialized()

        crashRestorer.restoreHeader { idx, video ->
            selectSection(idx, true)
            selectSectionItem(requireNotNull(video))
        }
        crashRestorer.restorePlayback()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        crashRestorer.persistHeaderIndex(outState, railModel.indexOf(sectionId))
        crashRestorer.persistVideo(outState, presenter.currentVideo)
    }

    override fun onResume() {

        if (!isFragmentCreated) {
            presenter.onViewResumed()
        }

        isFragmentCreated = false
        updateTopBar()
    }

    override fun onPause() {

        if (!isFragmentCreated) {
            presenter.onViewPaused()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()

        if ((clockUpdaterBacking != null)) {
            clockUpdater.updateEnabled(false)
        }
        mediaServiceManager.removeAccountListener(this)
        handler.removeCallbacksAndMessages(null)
    }

    override fun onDestroy() {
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

        if ((shellControllerBacking != null) && !shellController.isRailFocused() && railModel.size() > 0) {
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
        if (group != null && !isShown(group.section)) {
            return
        }

        restoreSection()
        val section = section

        if (section != null) {
            val wasEmpty = section.isEmpty()
            section.update(group)
            applyPendingSelection()

            // The first content fades in instead of popping (side list pages fade their parts themselves)
            if (wasEmpty && !section.isEmpty() && section !is SideListView) {
                fadeIn(section.view)
            }
        }
    }

    override fun updateSection(group: SettingsGroup) {
        if (group != null && !isShown(group.category)) {
            return
        }

        restoreSection()
        val section = section

        if (section is SettingsView) {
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

    override fun showError(data: ErrorData) {
        showErrorView(data)
    }

    override fun showProgressBar(show: Boolean) {
        handler.post {
            isLoading = show
            applyProgress()
        }
    }

    override fun isProgressBarShowing(): Boolean = isLoading

    override fun focusOnContent() {
        val errorView = errorView
        if (errorView != null) {
            StatePage.focus(errorView)
        } else {
            section?.focusContent()
        }
    }

    override fun isEmpty(): Boolean {
        val section = section
        return section == null || section.isEmpty()
    }

    override fun updateSectionSearchQuery(query: String?) {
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
        if (!(shellStateBacking != null) || context == null) {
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
     * The Channels page with its filter on (UI setting, like the field of the legacy look): the mic and the box filter its channels
     * by name (see ChannelsView), not YouTube
     */
    private val isChannelsSearch: Boolean
        get() = section is ChannelsView && mainUIData.isChannelsFilterEnabled

    /**
     * The keyboard of the search of the shown page: its channels, History, Subscriptions, Watch later or My videos
     */
    private fun showSearchKeyboard() {
        val section = section

        if (isChannelsSearch && section is ChannelsView) {
            // Empty: all the channels again
            SimpleEditDialog.showSearch(
                context,
                getString(com.campsite1191.cove.R.string.search_box_channels),
                section.filter,
                { text ->
                    filterChannels(text)
                    true
                },
                true
            )
            return
        }

        SimpleEditDialog.showSearch(
            context,
            getString(BrowsePresenter.getSectionSearchName(sectionId)),
            presenter.sectionSearchQuery,
            { query ->
                if (!TextUtils.isEmpty(query)) {
                    presenter.searchSection(query)
                }
                true
            }
        )
    }

    private fun filterChannels(text: String?) {
        if (isChannelsSearch) {
            (section as ChannelsView?)?.filter = text
            updateSearchBox()
        }
    }

    /**
     * The search group of the top bar. On the Channels page, while its filter is on: the mic and the box filtering the channels, whatever
     * the search button. Hidden on the pages that don't search, its space kept: their title stays where it is (see SideListView).
     */
    private fun updateSearchGroup() {
        if (!(shellStateBacking != null) || context == null) {
            return
        }

        val isChannelsSearch = isChannelsSearch
        val section = section
        val isShown = isChannelsSearch || !(section is SideListView || section is SettingsView)
        shellState.searchGroupVisible = isShown

        val search = isChannelsSearch || mainUIData.isTopButtonEnabled(MainUIData.TOP_BUTTON_SEARCH)
        shellState.searchEnabled = search
    }

    /**
     * The query whose results are shown in place of the cards of History, Subscriptions, Watch later or My videos, Search history, Search
     * subscriptions, Search Watch later or Search My videos before one while the box searches it. The channels' filter, Search channels
     * before one, while the box filters them. Search otherwise. Only the text changes: the box has its width.
     */
    private fun updateSearchBox() {
        if (!(shellStateBacking != null) || context == null) {
            return
        }

        if (isChannelsSearch) {
            val filter = (section as? ChannelsView)?.filter
            shellState.searchText = if (TextUtils.isEmpty(filter)) {
                getString(com.campsite1191.cove.R.string.search_box_channels)
            } else {
                requireNotNull(filter)
            }
            return
        }

        val isSectionSearch = isSectionSearch
        val query = if (isSectionSearch) presenter.sectionSearchQuery else null

        if (query != null) {
            shellState.searchText = query
        } else if (isSectionSearch) {
            shellState.searchText = getString(BrowsePresenter.getSectionSearchName(sectionId))
        } else {
            shellState.searchText = getString(com.campsite1191.cove.R.string.settings_search)
        }
    }

    override fun updateBadge() {
        val context = context ?: return

        if (!(shellStateBacking != null)) {
            return
        }

        // Started through a bridge app: its icon replaces the logo, like the classic title
        val bridgeIcon: Drawable? = Utils.getDrawable(context, splashPresenter.bridgePackageName, "app_icon")

        // Logo of the color scheme, none on the OLED schemes (like the legacy interface)
        val logoResId = ColorScheme.logo(context)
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
        mediaServiceManager.loadAccounts { accounts -> showAccountPicker(accounts) }
    }

    override fun onAccountLongClicked() {
        // The caller's context localizes the settings dialog (see BasePresenter.context)
        accountSettingsPresenter.also { it.context = requireContext() }.show()
    }

    override fun onExpandChanged(fraction: Float) {
        // Away from the rail: toward the end of the screen
        val shift = Rtl.towardEnd(content, resources.getDimensionPixelSize(R.dimen.rail_content_shift_expanded) * fraction)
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
            searchPresenter.startSearch(null)
        }
    }

    override fun onQuickToggleClicked() {
        quickTogglePresenter.onClick()
        updateQuickToggle()
    }

    override fun onBackgroundVideoClicked() {
        viewManager.startView(PlaybackView::class.java)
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

    fun onKeyDown(keyCode: Int): Boolean = routeKey(keyCode)

    private fun routeKey(keyCode: Int): Boolean {
        // The account picker covers the page: its keys stay in it (see AccountPickerView#focusSearch)
        if (accountPicker != null) {
            return false
        }

        if ((shellControllerBacking != null) && shellController.isRailFocused()) {
            if (keyCode == Rtl.endKey(content)) {
                focusOnContent()
                return true
            }

            return false
        }

        if (keyCode == Rtl.startKey(content) && isAtStartEdge) {
            val section = section
            if (section is SideListView && section.onStartEdge()) {
                return true
            }

            if ((shellControllerBacking != null)) {
                shellController.focusSelected(
                    if (sectionId != -1) {
                        sectionId
                    } else if (railModel.size() > 0) {
                        railModel.get(0).id
                    } else {
                        -1
                    }
                )
            }

            return true
        }

        if (keyCode == KeyEvent.KEYCODE_DPAD_UP && content.hasFocus() && isAtTopEdge) {
            // The first top-bar button takes the focus; pages without one keep it where it is
            if ((shellStateBacking != null) && shellState.searchGroupVisible &&
                (shellState.kindToggleVisible || shellState.quickToggleVisible || shellState.backgroundVideoTitle != null)
            ) {
                shellController.focusTopBar()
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

            if (section is ComposeRowsSection) {
                return section.isAtStartEdge()
            }

            if (section is GridView) {
                return section.isAtStartEdge()
            }

            val focused = view?.findFocus() ?: return false

            val startFocus = Rtl.startFocus(focused)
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

            if (section is ComposeRowsSection) {
                return section.isAtTopEdge()
            }

            if (section is GridView) {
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
    private fun isAtGridEdge(focused: View, direction: Int): Boolean? {
        var child: View = focused
        var parent: ViewParent? = focused.parent

        while (parent is View && parent !== content) {
            if (parent is RecyclerView) {
                val grid = parent
                val position = grid.getChildAdapterPosition(child)

                if (position != RecyclerView.NO_POSITION && grid.layoutManager != null) {
                    val horizontal = requireNotNull(grid.layoutManager).canScrollHorizontally()

                    if (direction == View.FOCUS_LEFT || direction == View.FOCUS_RIGHT) {
                        if (horizontal) {
                            return position == 0
                        }
                        if (!isSingleColumn(grid)) {
                            // The first column is at the start: the right in a right-to-left language
                            return if (Rtl.isRtl(grid)) child.left >= maxChildLeft(grid) else child.left <= minChildLeft(grid)
                        }
                    } else if (!horizontal) {
                        val first = requireNotNull(grid.layoutManager).findViewByPosition(0)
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
            val accountPicker = AccountPickerView.inflate(root)
            accountPicker.updateListener(object : AccountPickerView.Listener {
                override fun onAccountSelected(account: Account?) {
                    val selected = mediaServiceManager.selectedAccountValue
                    AccountSelectionEntryPoint.from(requireContext()).selectAccount(account)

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
                    // The caller's context localizes the settings dialog (see BasePresenter.context)
                    accountSettingsPresenter.also { it.context = requireContext() }.show()
                }

                override fun onAddAccount() {
                    hideAccountPicker()
                    ytSignInPresenter.also { it.context = context }.start()
                }
            })
            // Below the rail, like the reference
            root.addView(accountPicker, if ((shellViewBacking != null)) root.indexOfChild(shellView) else root.childCount)
            this.accountPicker = accountPicker
        }

        requireNotNull(accountPicker).updateAccounts(accounts)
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
        if ((shellStateBacking != null)) {
            shellState.selectedId = sectionId
            shellState.activeShelfTitle = null
        }
        removeErrorView()
        content.removeAllViews()
        this.section = createSection(section)

        val shown = this.section
        if (shown is ComposeRowsSection) {
            shown.onActiveShelfTitleChanged = { title ->
                if (this.section === shown && (shellStateBacking != null)) {
                    shellState.activeShelfTitle = title
                }
            }
            val state = shown.state.value
            shellState.activeShelfTitle = state.shelves.getOrNull(state.focusedShelf)?.title
        }
        if (shown != null) {
            content.addView(shown.view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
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
        val ownLoading = section is Section.LoadingHost
        progress.visibility = if (isLoading && !ownLoading) View.VISIBLE else View.GONE

        if (ownLoading) {
            (section as Section.LoadingHost).showLoading(isLoading)
        }
    }

    private fun isShown(section: BrowseSection?): Boolean = section == null || section.id == sectionId

    private fun onSectionSelected() {
        if (focusOnContent) {
            focusOnContent = false
            focusOnContent()
        }

        presenter.onSectionFocused(sectionId)
    }

    private fun createSection(section: BrowseSection): Section? {
        val context = requireContext()

        when (section.type) {
            BrowseSection.TYPE_ROW -> return ComposeRowsSection(context, presenter).apply {
                shelfHeaderInTopBar = true
                tileSizeScale = if (section.id == MediaGroup.TYPE_HOME) HOME_ROWS_TILE_SCALE else 1f
                onAmbientColorChanged = { color ->
                    if (shellStateBacking != null) {
                        shellState.ambientColor = color
                    }
                }
            }

            BrowseSection.TYPE_GRID -> {
                val grid = GridView(context, presenter)
                grid.updateMessage(section.message)
                grid.onAmbientColorChanged = { color ->
                    if (shellStateBacking != null) {
                        shellState.ambientColor = color
                    }
                }
                return grid
            }

            BrowseSection.TYPE_MULTI_GRID -> {
                return if (section.id == MediaGroup.TYPE_CHANNEL_UPLOADS) {
                    ChannelsView(context, section.title ?: "", presenter)
                } else {
                    GridView(context, presenter)
                }
            }

            BrowseSection.TYPE_SHORTS_GRID -> {
                val shorts = GridView(context, presenter)
                shorts.updateShorts(true)
                return shorts
            }

            BrowseSection.TYPE_SETTINGS_GRID -> return SettingsView(context, section.title ?: "")

            BrowseSection.TYPE_ERROR -> {
                handler.post { showErrorView(section.data as ErrorData?) }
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
            section.updatePosition(pendingItemIndex)
            pendingItemIndex = -1
        }

        val pendingItem = pendingItem
        if (pendingItem != null) {
            section.selectItem(pendingItem)
            this.pendingItem = null
        }
    }

    private fun showErrorView(data: ErrorData?) {
        val context = context ?: return

        if (data == null) {
            return
        }

        val hadFocus = content.hasFocus()
        removeErrorView()

        // Page with a list (channels): the state of the shown item takes the place of the videos only
        val section = section
        if (section is SideListView && section.isColumnShown()) {
            stateHost = section
            section.showState(StatePage.create(context, section, data, section::reloadShown))
            return
        }

        if (section != null) {
            section.view.visibility = View.GONE
        }

        errorView = StatePage.create(context, content, data) { presenter.refresh() }
        requireNotNull(errorView).alpha = 0f
        content.addView(errorView)
        requireNotNull(errorView).animate().alpha(1f).setDuration(Theme.ANIM_FADE_MS.toLong()).interpolator = Theme.fadeInterpolator()

        if (hadFocus) {
            StatePage.focus(requireNotNull(errorView))
        }
    }

    private fun restoreSection() {
        if (stateHost != null) {
            removeErrorView()
        }

        if (errorView != null) {
            removeErrorView()
            section?.view?.visibility = View.VISIBLE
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
        if (!(shellStateBacking != null) || context == null) {
            return
        }

        val mainUIData = this.mainUIData
        // The channels filter may have been switched in the settings
        updateSearchGroup()
        updateSearchBox()
        // As the legacy title bar: not in Child mode, the account is set by the parent
        shellState.accountVisible = !isChildMode && mainUIData.isTopButtonEnabled(MainUIData.TOP_BUTTON_BROWSE_ACCOUNTS)
        updateQuickToggle()

        val clockEnabled = generalData.isGlobalClockEnabled
        shellState.showClock = clockEnabled

        if ((clockUpdaterBacking != null)) {
            clockUpdater.showClock = clockEnabled
            clockUpdater.showDate = clockEnabled
            clockUpdater.updateEnabled(clockEnabled)
        }

        val playback = PlaybackEntryPoint.from(requireNotNull(context))
        val video = if (playback.isRunningInBackground()) playback.videoProp else null
        shellState.backgroundVideoTitle = video?.displayTitle()
    }

    private val isChildMode: Boolean
        get() = generalData.isChildModeEnabled

    /**
     * As the legacy title bar (see NavigateTitleView): shown while a filter has its quick toggle on, not in Child mode.
     * The same button and icon in all the states, the three lines of the quick toggles: with a single filter it toggles it, its state
     * read aloud; else it opens the panel with them all.
     */
    private fun updateQuickToggle() {
        if (!(shellStateBacking != null) || context == null) {
            return
        }

        val presenter = quickTogglePresenter
        val isShown = !isChildMode && presenter.isEnabled()
        shellState.quickToggleVisible = isShown

        if (!isShown) {
            return
        }

        val toggle = presenter.singleToggle
        shellState.quickToggleDescription = if (toggle == -1) {
            getString(com.campsite1191.cove.R.string.quick_toggles)
        } else {
            presenter.getState(toggle)
        }
    }

    private fun updateAccount() {
        val activity = this.activity
        if (shellStateBacking == null || activity == null || activity.isFinishing || activity.isDestroyed) {
            return
        }

        val current = mediaServiceManager.selectedAccountValue

        shellState.accountName = if (current != null) {
            current.name ?: current.email ?: ""
        } else {
            getString(com.campsite1191.cove.R.string.dialog_add_account)
        }
    }

    private fun updateRailModel() {
        if (!(shellStateBacking != null)) {
            return
        }

        val sections = ArrayList<ShellSection>()

        for (i in 0 until railModel.size()) {
            val section = railModel.get(i)
            sections.add(ShellSection(section.id, section.title ?: ""))
        }

        shellState.sections = sections
    }

    private companion object {
        private const val SECTION_SELECTED_DELAY_MS = 100L
        private const val HOME_ROWS_TILE_SCALE = 1.1f

        private fun isSingleColumn(grid: ViewGroup): Boolean = grid.childCount < 2 || minChildLeft(grid) == maxChildLeft(grid)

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
            view.animate().alpha(1f).setDuration(Theme.ANIM_FAST_MS.toLong()).interpolator = Theme.fadeInterpolator()
        }
    }
}
