package com.campsite1191.cove.ui.modern.search

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.fragment.app.Fragment
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.GeneralData
import com.campsite1191.cove.config.prefs.SearchData
import com.campsite1191.cove.manager.CrashRestorer
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.model.search.MediaServiceSearchTagProvider
import com.campsite1191.cove.model.search.SearchFilterSelection
import com.campsite1191.cove.model.search.vineyard.Tag
import com.campsite1191.cove.presenter.BrowsePresenter
import com.campsite1191.cove.presenter.SearchPresenter
import com.campsite1191.cove.ui.common.LeanbackActivity
import com.campsite1191.cove.ui.modern.browse.ComposeRowsSection
import com.campsite1191.cove.ui.modern.common.Rtl
import com.campsite1191.cove.ui.modern.compose.CoveTheme
import com.campsite1191.cove.ui.modern.compose.ShellController
import com.campsite1191.cove.ui.modern.compose.ShellHost
import com.campsite1191.cove.ui.modern.compose.ShellSection
import com.campsite1191.cove.ui.modern.compose.ShellState
import com.campsite1191.cove.ui.widgets.time.CornerClocksUpdater
import com.campsite1191.cove.ui.widgets.time.TitleClocks
import com.campsite1191.cove.view.SearchView
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.properties.Delegates

/**
 * Search page: the search field, voice and filter controls in the shared TV shell, suggestions/history
 * and the search results shelves below. The View layer is Compose; the presenter stays the same.
 */
@AndroidEntryPoint
class SearchFragment :
    Fragment(),
    SearchView,
    SearchScreenCallbacks,
    ShellHost {
    @JvmField @Inject var presenterBacking: SearchPresenter? = null
    private val presenter: SearchPresenter get() = requireNotNull(presenterBacking)

    @JvmField @Inject var searchDataBacking: SearchData? = null
    private val searchData: SearchData get() = requireNotNull(searchDataBacking)

    @JvmField @Inject var browsePresenterBacking: BrowsePresenter? = null
    private val browsePresenter: BrowsePresenter get() = requireNotNull(browsePresenterBacking)

    @JvmField @Inject var generalDataBacking: GeneralData? = null
    private val generalData: GeneralData get() = requireNotNull(generalDataBacking)

    private var tagsProvider: MediaServiceSearchTagProvider? = null
    private var crashRestorer: CrashRestorer by Delegates.notNull()
    private var resultsBacking: ComposeRowsSection? = null
    private var results: ComposeRowsSection
        get() = requireNotNull(resultsBacking)
        set(value) { resultsBacking = value }
    private var voiceBacking: VoiceSearch? = null
    private var voice: VoiceSearch
        get() = requireNotNull(voiceBacking)
        set(value) { voiceBacking = value }
    private var shellStateBacking: ShellState? = null
    private var shellState: ShellState
        get() = requireNotNull(shellStateBacking)
        set(value) { shellStateBacking = value }
    private var shellControllerBacking: ShellController? = null
    private var shellController: ShellController
        get() = requireNotNull(shellControllerBacking)
        set(value) { shellControllerBacking = value }
    private var clockUpdaterBacking: CornerClocksUpdater? = null
    private var clockUpdater: CornerClocksUpdater
        get() = requireNotNull(clockUpdaterBacking)
        set(value) { clockUpdaterBacking = value }

    private val mutableState = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> get() = mutableState.asStateFlow()
    private val controller = SearchScreenController()
    private val handler = Handler.createAsync(Looper.getMainLooper())
    private var suggestionsRunnable: Runnable? = null

    private var query = ""
    private var searchedQuery: String? = null
    private var focusResultsPending = false
    private var isFragmentCreated = false

    /**
     * Voice asked for before the screen is in front (the mic of the top bar, instant voice search): it starts on resume
     */
    private var voicePending = false

    /** Where to go when the screen can't stay: the activity finishes, a destination pops. */
    var finishAction: (() -> Unit)? = null

    /** Where to go when a rail section is selected from Search; null falls back to Browse + finish. */
    var selectSectionAction: ((Int) -> Unit)? = null

    override fun onCreate(@Nullable savedInstanceState: Bundle?) {
        super.onCreate(null)
        crashRestorer = CrashRestorer(context, savedInstanceState)
        isFragmentCreated = true
        presenter.view = this
    }

    @Nullable
    override fun onCreateView(
        @NonNull inflater: LayoutInflater,
        @Nullable container: ViewGroup?,
        @Nullable savedInstanceState: Bundle?
    ): View {
        mutableState.value = SearchUiState(
            typingCorrectionsDisabled = searchData.isTypingCorrectionDisabled,
            keyboardFixEnabled = searchData.isKeyboardFixEnabled
        )
        query = ""
        searchedQuery = null
        focusResultsPending = false
        voicePending = false

        results = ComposeRowsSection(requireContext(), presenter, createView = false)

        voice = VoiceSearch(
            requireContext(),
            object : VoiceSearch.Callback {
                override fun onListening(listening: Boolean) {
                    mutableState.update { it.copy(isListening = listening) }
                    if (listening) {
                        controller.focusMic()
                    }
                }

                override fun onPartialResult(text: String) {
                    applyQuery(text)
                }

                override fun onResult(text: String) {
                    startSearch(text)
                }

                override fun onUnavailable() {
                    focusFieldWithKeyboard()
                }
            }
        )

        val clockEnabled = generalData.isGlobalClockEnabled
        clockUpdater = CornerClocksUpdater(requireContext()).apply {
            showClock = clockEnabled
            showDate = clockEnabled
            updateEnabled(clockEnabled)
        }
        shellState = ShellState().apply {
            searchActive = true
            searchGroupVisible = true
            searchEnabled = true
            accountVisible = false
            showClock = clockEnabled
            logoResId = 0
            kindToggleVisible = false
            quickToggleVisible = false
            backgroundVideoTitle = null
        }
        shellController = ShellController()
        updateShellSections()

        return ComposeView(requireContext()).apply {
            setContent {
                val uiState by state.collectAsState()

                CoveTheme {
                    SearchScreen(
                        state = uiState,
                        controller = controller,
                        callbacks = this@SearchFragment,
                        results = results,
                        shellState = shellState,
                        shellController = shellController,
                        shellHost = this@SearchFragment,
                        clock = { TitleClocks(clockUpdater, MaterialTheme.colorScheme.onSurface) }
                    )
                }
            }
        }
    }

    override fun onViewCreated(@NonNull view: View, @Nullable savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        presenter.onViewInitialized()
        crashRestorer.restorePlayback()

        // Voice asked for meanwhile: the mic keeps the focus, the keyboard doesn't open over it (see startVoice)
        if (voicePending) {
            controller.focusMic()
        } else {
            focusFieldWithKeyboard()
        }
    }

    override fun onResume() {
        super.onResume()
        if (!isFragmentCreated) {
            presenter.onViewResumed()
        }
        isFragmentCreated = false
        updateShellChrome()

        if (voicePending) {
            voicePending = false
            startVoice()
        }
    }

    override fun onPause() {
        super.onPause()
        if ((voiceBacking != null)) voice.stop()
    }

    override fun onSaveInstanceState(@NonNull outState: Bundle) {
        super.onSaveInstanceState(outState)
        crashRestorer.persistVideo(outState, presenter.currentVideo)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        handler.removeCallbacksAndMessages(null)
        suggestionsRunnable = null
        if ((resultsBacking != null)) {
            results.dispose()
        }
        if ((clockUpdaterBacking != null)) {
            clockUpdater.updateEnabled(false)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        // The activity of another skin may have taken its place already (see Skins)
        if (!presenter.isReplacedView(this)) {
            presenter.onViewDestroyed()
        }
    }

    fun onFinish() {
        presenter.onFinish()
    }

    // SearchView

    override fun updateSearch(group: VideoGroup) {
        results.update(group)
        val hasResults = !results.isEmpty()
        mutableState.update { it.copy(hasResults = hasResults) }

        // Search setting: the results take the focus once they arrive
        if (focusResultsPending && hasResults) {
            focusResultsPending = false
            if (searchData.isFocusOnResultsEnabled) {
                mutableState.update { it.copy(focusResultsRequest = it.focusResultsRequest + 1L) }
            }
        }
    }

    override fun clearSearch() {
        results.clear()
        mutableState.update { it.copy(hasResults = false) }
    }

    override fun clearSearchTags() {
        mutableState.update { it.copy(suggestions = emptyList()) }
    }

    override fun removeSearchTag(tag: Tag) {
        val text = tag.tag ?: return
        mutableState.update { state -> state.copy(suggestions = state.suggestions.filterNot { it == text }) }
    }

    override fun updateTagsProvider(provider: MediaServiceSearchTagProvider) {
        tagsProvider = provider
        loadSuggestions(query)
    }

    override fun showProgressBar(show: Boolean) {
        mutableState.update { it.copy(isLoading = show) }
    }

    override fun startSearch(searchText: String?) {
        startSearchOrFocus(searchText)
    }

    override val searchText: String
        get() = query

    override fun startVoiceRecognition() {
        // The recognizer and the permission prompt need the screen in front
        if (isResumed) {
            startVoice()
        } else {
            voicePending = true
        }
    }

    override fun finishReally() {
        val finishAction = finishAction
        if (finishAction != null) {
            finishAction()
        } else {
            (activity as? LeanbackActivity)?.finishReally()
        }
    }

    override fun updateSearchOptionsActive(active: Boolean) {
        val summary = if (active) presenter.searchOptionsSummary else null
        mutableState.update { it.copy(filterActive = active, filterSummary = summary) }

        // A filter change reruns the current query; show those results even if the field had unsent edits.
        if (!TextUtils.isEmpty(query)) {
            searchedQuery = query
            mutableState.update { it.copy(showSuggestions = false, hasSearched = true, searchFailed = false) }
        }
    }

    override fun showSearchError() {
        mutableState.update { it.copy(searchFailed = true) }
    }

    // SearchScreenCallbacks

    override fun onQueryChanged(query: String) {
        if (this.query != query) {
            applyQuery(query)
        }
    }

    override fun onSearchSubmitted() {
        submit()
    }

    override fun onVoiceClicked() {
        startVoiceRecognition()
    }

    override fun onFiltersClicked() {
        mutableState.update {
            it.copy(
                showFilterDialog = true,
                filterSelection = presenter.searchFilterSelection
            )
        }
    }

    override fun onFilterDialogDismissed() {
        mutableState.update { it.copy(showFilterDialog = false) }
    }

    override fun onFilterSelectionChanged(selection: SearchFilterSelection) {
        mutableState.update { it.copy(filterSelection = selection) }
        presenter.updateSearchFilterSelection(selection)
    }

    override fun onClearFiltersClicked() {
        onFilterSelectionChanged(SearchFilterSelection())
    }

    override fun onSuggestionClicked(query: String) {
        startSearchOrFocus(query)
    }

    override fun onSuggestionLongClicked(query: String) {
        mutableState.update { it.copy(historyDialogQuery = query) }
    }

    override fun onHistoryDialogDismissed() {
        mutableState.update { it.copy(historyDialogQuery = null) }
    }

    override fun onSearchHistoryEdit(query: String) {
        mutableState.update { it.copy(historyDialogQuery = null) }
        startSearchOrFocus(query)
    }

    override fun onSearchHistoryRemoved(query: String) {
        mutableState.update { it.copy(historyDialogQuery = null) }
        presenter.removeSearchTag(query)
        controller.focusField()
    }

    override fun onSearchHistoryCleared() {
        mutableState.update { it.copy(historyDialogQuery = null) }
        presenter.clearSearchHistory()
        controller.focusField()
    }

    override fun onFocusFieldRequested() {
        controller.focusField()
    }

    override fun onFocusRailRequested() {
        shellController.focusSearch()
    }

    override fun onFocusResultsRequested() {
        results.focusContent()
    }

    override fun onKeyboardRequested() {
        controller.focusField()
        controller.showKeyboard()
    }

    // ShellHost

    override fun onSectionFocused(sectionId: Int) = Unit

    override fun onSectionClicked(sectionId: Int) {
        val action = selectSectionAction
        if (action != null) {
            action(sectionId)
        } else {
            browsePresenter.selectSection(sectionId)
            finishReally()
        }
    }

    override fun onSectionLongPressed(sectionId: Int) = Unit
    override fun onAccountClicked() = Unit
    override fun onAccountLongClicked() = Unit

    override fun onSearchClicked() {
        controller.focusField()
    }

    override fun onQuickToggleClicked() = Unit
    override fun onBackgroundVideoClicked() = Unit
    override fun onKindToggleClicked() = Unit
    override fun onExpandChanged(fraction: Float) = Unit

    override fun onFocusContent() {
        controller.focusField()
    }

    override fun onSearchFieldFocusRequested() {
        controller.focusField()
    }

    /**
     * D-pad edges of the results shelves (rendered directly in the Search Compose tree), handled before the
     * focus tree can consume them: left at the first card reaches the rail, up at the first shelf
     * returns to the search field.
     */
    fun onKeyDown(keyCode: Int): Boolean {
        if (!(resultsBacking != null) || !results.hasCardFocus) {
            return false
        }

        if (keyCode == Rtl.startKey(results) && results.isAtStartEdge()) {
            shellController.focusSearch()
            return true
        }

        if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
            if (results.isAtTopEdge()) {
                controller.focusField()
                return true
            }

            if (results.focusAdjacentShelf(-1)) {
                return true
            }
        }

        if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (results.focusAdjacentShelf(1) || results.isAtBottomEdge()) {
                return true
            }
        }

        return false
    }

    /**
     * Back on Search: like Browse, the first Back moves the focus to the rail (the Search entry stays
     * selected); once there, Back leaves Search. Listening cancels first.
     */
    fun onBackPressed(): Boolean {
        if (mutableState.value.isListening) {
            if ((voiceBacking != null)) {
                voice.stop()
            }
            return true
        }

        if ((shellControllerBacking != null) && !shellController.isRailFocused()) {
            shellController.focusSearch()
            return true
        }

        return false
    }

    // Internal

    private fun startSearchOrFocus(searchText: String?) {
        if (searchText != null) {
            applyQuery(searchText)
            submit()
        } else {
            applyQuery("")
            controller.focusField()
        }
    }

    private fun applyQuery(query: String) {
        this.query = query
        mutableState.update { it.copy(query = query, showSuggestions = true, searchFailed = false) }
        loadSuggestions(query)
    }

    private fun submit() {
        controller.hideKeyboard()
        controller.focusField()

        val retry = query == searchedQuery && mutableState.value.searchFailed
        if (!TextUtils.isEmpty(query) && (query != searchedQuery || retry)) {
            searchedQuery = query
            focusResultsPending = true
            mutableState.update { it.copy(showSuggestions = false, hasSearched = true, searchFailed = false) }
            presenter.onSearch(query)
        } else if (!TextUtils.isEmpty(query) && query == searchedQuery) {
            mutableState.update { it.copy(showSuggestions = false) }
        }
    }

    private fun loadSuggestions(query: String) {
        val tagsProvider = tagsProvider ?: return

        suggestionsRunnable?.let(handler::removeCallbacks)
        val runnable: Runnable = {
            suggestionsRunnable = null
            tagsProvider.search(query) { results ->
                if (context == null || query != this.query) {
                    return@search
                }

                val suggestions = results?.mapNotNull { it.tag }?.filter { it.isNotEmpty() }?.distinct().orEmpty()
                mutableState.update { it.copy(suggestions = suggestions) }
            }
        }
        suggestionsRunnable = runnable
        handler.postDelayed(runnable, SUGGESTIONS_DEBOUNCE_MS)
    }

    private fun focusFieldWithKeyboard() {
        controller.focusField()
        if (searchData.isKeyboardAutoShowEnabled) {
            controller.showKeyboard()
        }
    }

    /**
     * Listening on the mic: the keyboard of the search setting "Show keyboard automatically" doesn't open over it
     */
    private fun startVoice() {
        controller.hideKeyboard()
        controller.focusMic()
        voice.start()
    }

    private fun updateShellSections() {
        if (!(shellStateBacking != null)) {
            return
        }

        shellState.sections = browsePresenter.railSections.map { ShellSection(it.id, it.title ?: "") }
    }

    private fun updateShellChrome() {
        if (!(shellStateBacking != null)) {
            return
        }

        val enabled = generalData.isGlobalClockEnabled
        shellState.showClock = enabled
        if ((clockUpdaterBacking != null)) {
            clockUpdater.showClock = enabled
            clockUpdater.showDate = enabled
            clockUpdater.updateEnabled(enabled)
        }
        updateShellSections()
    }

    private companion object {
        /** Suggestion typing pause before the network request; cancels while the user keeps typing. */
        const val SUGGESTIONS_DEBOUNCE_MS = 180L
    }
}
