package com.campsite1191.cove.ui.browse

import kotlinx.collections.immutable.toImmutableList
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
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
import com.campsite1191.cove.ui.components.StatePage
import com.campsite1191.cove.ui.components.StatePageModel
import com.campsite1191.cove.ui.common.ScreenController
import com.campsite1191.cove.ui.components.ShellController
import com.campsite1191.cove.ui.components.ShellHost
import com.campsite1191.cove.ui.components.ShellSection
import com.campsite1191.cove.ui.components.ShellState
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

    val shellController = ShellController()
    val shellState = ShellState()
    val clockUpdater = CornerClocksUpdater(hostContext)

    var currentSection by mutableStateOf<Section?>(null)
        private set
    internal var errorState by mutableStateOf<StatePageModel?>(null)
        private set
    var showGlobalLoading by mutableStateOf(false)
        private set
    var accountPickerAccounts by mutableStateOf<List<Account>?>(null)
        private set
    var accountPickerFocusGen by mutableIntStateOf(0)
        private set
    var contentHasFocus by mutableStateOf(false)
    var activeFeedFilter by mutableStateOf(FeedFilter.ALL)
    val showFeedFilterBar: Boolean
        get() = errorState == null &&
            (sectionId == MediaGroup.TYPE_HOME || sectionId == MediaGroup.TYPE_SUBSCRIPTIONS) &&
            (currentSection is ComposeRowsSection || currentSection is GridView)
    var filterBarFocused by mutableStateOf(false)
    var focusedFilterChipIndex by mutableIntStateOf(0)
    var sectionHasFocus by mutableStateOf(false)
    val filterChipRequesters = List(FeedFilter.entries.size) { FocusRequester() }

    private var section: Section?
        get() = currentSection
        set(value) { currentSection = value }

    /**
     * Page with a list showing the state of its shown item in place of the videos.
     */
    private var stateHost: SideListView? = null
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
    }

    fun onStartUi() {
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

    override fun onDestroy() {
        super.onDestroy()
        clockUpdater.updateEnabled(false)
        mediaServiceManager.removeAccountListener(this)
        handler.removeCallbacksAndMessages(null)
        currentSection?.dispose()
        // The activity of another skin may have taken its place already (see Skins)
        if (!presenter.isReplacedView(this)) {
            presenter.onViewDestroyed()
        }
    }

    /**
     * @return true if the back key was consumed
     */
    fun onBackPressed(): Boolean {
        if (accountPickerAccounts != null) {
            hideAccountPicker()
            return true
        }

        if (activeFeedFilter != FeedFilter.ALL) {
            selectFeedFilter(FeedFilter.ALL)
            return true
        }

        // The results of a search of History or Subscriptions close first, wherever the focus is (see BrowsePresenter.onBack)
        if (presenter.onBack()) {
            return true
        }

        if (!shellController.isRailFocused() && railModel.size() > 0) {
            shellController.focusSelected(if (sectionId != -1) sectionId else railModel.get(0).id)
            return true
        }

        return false
    }

    // BrowseView

    override fun addSection(index: Int, section: BrowseSection) {
        val existing = railModel.indexOf(section.id)

        if (existing != -1 && (index == -1 || existing == index)) {
            return
        }

        railModel.add(index, section)
        updateRailModel()
    }

    override fun removeSection(category: BrowseSection) {
        railModel.remove(category.id)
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
        if (!isShown(group.section)) {
            return
        }

        restoreSection()
        val section = section

        if (section != null) {
            val wasEmpty = section.isEmpty()
            section.update(group)
            applyPendingSelection()
        }
    }

    override fun updateSection(group: SettingsGroup) {
        if (!isShown(group.category)) {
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
        val errorState = errorState
        if (errorState != null) {
            StatePage.focus(errorState)
        } else {
            section?.focusContent()
        }
    }

    override fun isEmpty(): Boolean {
        val section = section
        return section == null || section.isEmpty()
    }

    override fun recreateSection(section: BrowseSection) {
        // The page shown, made again for its type: it loads it (see showSection)
        if (section.id == sectionId) {
            showSection(section)
        }
    }

    /**
     * The kind of the grid of the page shown, its videos or its shorts, with its icon: OK shows the other (see BrowsePresenter.toggleKind).
     * Gone on the pages without one: on the others it's the first button of the top bar.
     */
    override fun updateKindToggle() {
        shellState.kindToggleVisible = presenter.hasKindToggle(sectionId)
        shellState.kindToggleShorts = presenter.isShortsShown(sectionId)
    }

    /**
     * The Channels page with its filter on (UI setting): its top-bar button filters the channels by name (see ChannelsView).
     */
    private val isChannelsSearch: Boolean
        get() = section is ChannelsView && mainUIData.isChannelsFilterEnabled

    private fun showChannelsFilterKeyboard() {
        val section = section as? ChannelsView ?: return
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
    }

    private fun filterChannels(text: String?) {
        if (isChannelsSearch) {
            (section as? ChannelsView?)?.filter = text
            updateSearchGroup()
        }
    }

    /**
     * The top bar's title group. On the Channels page, while its filter is on, the filter button sits with it, highlighted while
     * a filter is applied. The Search rail entry opens the Search page and follows its own UI setting.
     */
    private fun updateSearchGroup() {
        val isChannelsSearch = isChannelsSearch
        val section = section
        shellState.searchGroupVisible = isChannelsSearch || !(section is SideListView || section is SettingsView)
        shellState.channelsFilterVisible = isChannelsSearch
        shellState.channelsFilterActive = isChannelsSearch && !(section as? ChannelsView)?.filter.isNullOrEmpty()
        // While the filter is on, the top bar shows the title and the filter button: don't repeat it in the page
        (section as? SideListView)?.showTitle = !isChannelsSearch
        shellState.searchEnabled = mainUIData.isTopButtonEnabled(MainUIData.TOP_BUTTON_SEARCH)
    }

    override fun updateBadge() = Unit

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

    override fun onExpandChanged(fraction: Float) = Unit

    override fun onFocusContent() {
        focusOnContent()
    }

    override fun onTopBarDown() {
        if (showFeedFilterBar && focusFilterBar()) {
            return
        }
        focusOnContent()
    }

    fun selectFeedFilter(filter: FeedFilter) {
        activeFeedFilter = filter
        when (val sec = currentSection) {
            is ComposeRowsSection -> sec.activeFilter = filter
            is GridView -> sec.activeFilter = filter
        }
    }

    fun focusFilterBar(): Boolean {
        val requester = filterChipRequesters.getOrNull(activeFeedFilter.ordinal) ?: return false
        return try {
            requester.requestFocus()
            true
        } catch (_: IllegalStateException) {
            false
        }
    }

    override fun onSearchClicked() {
        searchPresenter.startSearch(null)
    }

    override fun onChannelsFilterClicked() {
        showChannelsFilterKeyboard()
    }

    override fun onQuickToggleClicked() {
        quickTogglePresenter.onClick()
        updateQuickToggle()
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
        if (accountPickerAccounts != null) {
            return false
        }

        val isRtl = hostContext.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
        val startKey = if (isRtl) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
        val endKey = if (isRtl) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT

        if (shellController.isRailFocused()) {
            if (keyCode == endKey) {
                focusOnContent()
                return true
            }

            return false
        }

        if (filterBarFocused) {
            return when (keyCode) {
                startKey -> {
                    if (focusedFilterChipIndex == 0) {
                        shellController.focusSelected(
                            if (sectionId != -1) {
                                sectionId
                            } else if (railModel.size() > 0) {
                                railModel.get(0).id
                            } else {
                                -1
                            }
                        )
                        true
                    } else {
                        false
                    }
                }

                KeyEvent.KEYCODE_DPAD_UP -> {
                    if (shellState.searchGroupVisible &&
                        (shellState.kindToggleVisible || shellState.channelsFilterVisible || shellState.quickToggleVisible)
                    ) {
                        shellController.focusTopBar()
                    }
                    true
                }

                KeyEvent.KEYCODE_DPAD_DOWN -> {
                    val hasVisible = when (val sec = section) {
                        is ComposeRowsSection -> sec.hasVisibleContent
                        is GridView -> sec.hasVisibleContent
                        else -> !isEmpty()
                    }
                    if (hasVisible) {
                        focusOnContent()
                    }
                    true
                }

                else -> false
            }
        }

        if (keyCode == startKey && isAtStartEdge) {
            val section = section
            if (section is SideListView && section.onStartEdge()) {
                return true
            }

            shellController.focusSelected(
                if (sectionId != -1) {
                    sectionId
                } else if (railModel.size() > 0) {
                    railModel.get(0).id
                } else {
                    -1
                }
            )

            return true
        }

        if (keyCode == KeyEvent.KEYCODE_DPAD_UP && sectionHasFocus && isAtTopEdge) {
            if (showFeedFilterBar && focusFilterBar()) {
                return true
            }
            // The first top-bar button takes the focus; pages without one keep it where it is
            if (shellState.searchGroupVisible &&
                (shellState.kindToggleVisible || shellState.channelsFilterVisible || shellState.quickToggleVisible)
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
        get() = errorState != null || (currentSection?.isAtStartEdge() ?: true)

    /**
     * Up from the first shelf (or grid row) reaches the search bar.
     */
    private val isAtTopEdge: Boolean
        get() = errorState != null || (currentSection?.isAtTopEdge() ?: false)

    private fun showAccountPicker(accounts: List<Account>?) {
        accountPickerAccounts = accounts.orEmpty()
        accountPickerFocusGen++
    }

    fun onAccountSelected(account: Account?) {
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

    fun onAccountSettings() {
        // The caller's context localizes the settings dialog (see BasePresenter.context)
        accountSettingsPresenter.also { it.context = requireContext() }.show()
    }

    fun onAddAccount() {
        hideAccountPicker()
        ytSignInPresenter.also { it.context = context }.start()
    }

    private fun hideAccountPicker() {
        if (accountPickerAccounts != null) {
            accountPickerAccounts = null
            focusOnContent()
        }
    }

    private fun showSection(section: BrowseSection) {
        accountPickerAccounts = null
        activeFeedFilter = FeedFilter.ALL
        filterBarFocused = false
        focusedFilterChipIndex = 0

        sectionId = section.id
        shellState.selectedId = sectionId
        shellState.activeShelfTitle = null
        removeErrorView()
        this.section?.dispose()
        this.section = createSection(section)

        val shown = this.section
        if (shown is ComposeRowsSection) {
            shown.onActiveShelfTitleChanged = { title ->
                if (this.section === shown) {
                    shellState.activeShelfTitle = title
                }
            }
            val state = shown.state.value
            shellState.activeShelfTitle = state.shelves.getOrNull(state.focusedShelf)?.title
        }

        // The clock and the logo stay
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
        val section = section
        val ownLoading = section is Section.LoadingHost
        showGlobalLoading = isLoading && !ownLoading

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
                    shellState.ambientColor = color
                }
            }

            BrowseSection.TYPE_GRID -> {
                val grid = GridView(context, presenter)
                grid.updateMessage(section.message)
                grid.onAmbientColorChanged = { color ->
                    shellState.ambientColor = color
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
        if (data == null) {
            return
        }

        val hadFocus = contentHasFocus
        removeErrorView()

        // Page with a list (channels): the state of the shown item takes the place of the videos only
        val section = section
        if (section is SideListView && section.isColumnShown()) {
            stateHost = section
            section.showState(StatePage.create(context, data, section::reloadShown))
            return
        }

        val created = StatePage.create(context, data) { presenter.refresh() }
        errorState = created

        if (hadFocus) {
            StatePage.focus(created)
        }
    }

    private fun restoreSection() {
        if (stateHost != null) {
            removeErrorView()
        }

        if (errorState != null) {
            removeErrorView()
        }
    }

    private fun removeErrorView() {
        val stateHost = stateHost
        if (stateHost != null) {
            stateHost.clearState()
            this.stateHost = null
        }

        errorState = null
    }

    private fun updateTopBar() {
        val mainUIData = this.mainUIData
        // The channels filter may have been switched in the settings
        updateSearchGroup()
        // As the legacy title bar: not in Child mode, the account is set by the parent
        shellState.accountVisible = !isChildMode && mainUIData.isTopButtonEnabled(MainUIData.TOP_BUTTON_BROWSE_ACCOUNTS)
        updateQuickToggle()

        val clockEnabled = generalData.isGlobalClockEnabled
        shellState.showClock = clockEnabled

        clockUpdater.showClock = clockEnabled
        clockUpdater.showDate = clockEnabled
        clockUpdater.updateEnabled(clockEnabled)
    }

    private val isChildMode: Boolean
        get() = generalData.isChildModeEnabled

    /**
     * As the legacy title bar (see NavigateTitleView): shown while a filter has its quick toggle on, not in Child mode.
     * The same button and icon in all the states, the three lines of the quick toggles: with a single filter it toggles it, its state
     * read aloud; else it opens the panel with them all.
     */
    private fun updateQuickToggle() {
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
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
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
        val sections = ArrayList<ShellSection>()

        for (i in 0 until railModel.size()) {
            val section = railModel.get(i)
            sections.add(ShellSection(section.id, section.title ?: ""))
        }

        shellState.sections = sections.toImmutableList()
    }

    private companion object {
        private const val SECTION_SELECTED_DELAY_MS = 100L
        private const val HOME_ROWS_TILE_SCALE = 1.1f
    }
}
