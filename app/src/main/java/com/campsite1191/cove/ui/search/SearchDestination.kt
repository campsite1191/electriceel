package com.campsite1191.cove.ui.search

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import android.annotation.SuppressLint
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.KeyEvent
import android.view.View
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.campsite1191.cove.config.prefs.GeneralData
import com.campsite1191.cove.config.prefs.SearchData
import com.campsite1191.cove.di.BrowseEntryPoint
import com.campsite1191.cove.di.GeneralDataEntryPoint
import com.campsite1191.cove.di.SearchDataEntryPoint
import com.campsite1191.cove.di.SearchEntryPoint
import com.campsite1191.cove.manager.CrashRestorer
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.model.search.MediaServiceSearchTagProvider
import com.campsite1191.cove.model.search.SearchFilterSelection
import com.campsite1191.cove.model.search.vineyard.Tag
import com.campsite1191.cove.presenter.BrowsePresenter
import com.campsite1191.cove.presenter.SearchPresenter
import com.campsite1191.cove.ui.browse.ComposeRowsSection
import com.campsite1191.cove.ui.common.CoveHostActivity
import com.campsite1191.cove.ui.components.CoveTheme
import com.campsite1191.cove.ui.components.Rtl
import com.campsite1191.cove.ui.components.ShellController
import com.campsite1191.cove.ui.components.ShellHost
import com.campsite1191.cove.ui.components.ShellSection
import com.campsite1191.cove.ui.components.ShellState
import com.campsite1191.cove.ui.widgets.time.CornerClocksUpdater
import com.campsite1191.cove.ui.widgets.time.TitleClocks
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.view.SearchView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Imperative hooks of the Search destination for the screen hosting it: the results-shelf edge keys,
 * Back and the presenter reset when the destination ends.
 */
class SearchHandle internal constructor(
    private val keyDown: (Int) -> Boolean,
    private val backPressed: () -> Boolean,
    private val finish: () -> Unit
) {
    /**
     * @return true when the key was consumed by the results shelves (or moved focus out of them)
     */
    fun onKeyDown(keyCode: Int): Boolean = keyDown(keyCode)

    /**
     * @return true when Back was consumed (e.g. moved focus to the rail or stopped listening)
     */
    fun onBackPressed(): Boolean = backPressed()

    /**
     * Ends the search in the presenter: called when the destination leaves the graph; safe to call more
     * than once (the destination calls it on disposal too).
     */
    fun onFinish() = finish()
}

/**
 * Search destination: the search field, voice and filter controls in the shared TV shell, suggestions/history
 * and the search results shelves below. The View layer is Compose; the presenter stays the same.
 *
 * The destination holds the state of the screen, attaches the presenter view and mirrors the presenter's
 * lifecycle. The host gets a [SearchHandle] while it is composed for key/Back dispatch and the presenter
 * reset, and provides where to go when the screen finishes or a rail section is selected.
 */
@Composable
fun SearchDestination(
    onFinish: (() -> Unit)? = null,
    selectSection: ((Int) -> Unit)? = null,
    onHandleAvailable: (SearchHandle?) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val savedState = rememberSaveable { Bundle() }
    val hostContext = remember(context) { Utils.findActivity(context) ?: context }
    val host = remember(hostContext, savedState) {
        SearchViewHost(
            context = hostContext,
            presenter = SearchEntryPoint.from(hostContext),
            searchData = SearchDataEntryPoint.from(hostContext),
            browsePresenter = BrowseEntryPoint.from(hostContext),
            generalData = GeneralDataEntryPoint.from(hostContext),
            savedState = savedState
        )
    }
    host.finishAction = onFinish
    host.selectSectionAction = selectSection
    val currentOnHandleAvailable by rememberUpdatedState(onHandleAvailable)

    DisposableEffect(lifecycleOwner, host) {
        host.attach()
        currentOnHandleAvailable(host.handle)
        val observer = LifecycleEventObserver { _, event -> host.onLifecycleEvent(event) }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            currentOnHandleAvailable(null)
            host.dispose()
        }
    }

    val uiState by host.state.collectAsState()

    CoveTheme {
        SearchScreen(
            state = uiState,
            controller = host.controller,
            callbacks = host,
            results = host.results,
            shellState = host.shellState,
            shellController = host.shellController,
            shellHost = host,
            clock = { TitleClocks(host.clockUpdater, MaterialTheme.colorScheme.onSurface) }
        )
    }
}

/**
 * State and callbacks of the Search destination. Extends [View] so the presenter finds the hosting
 * Activity through the view context, as it did with the screen classes before.
 */
@SuppressLint("ViewConstructor") // Created with the screen's presenters in code; never inflated from a layout.
private class SearchViewHost(
    context: Context,
    private val presenter: SearchPresenter,
    private val searchData: SearchData,
    private val browsePresenter: BrowsePresenter,
    private val generalData: GeneralData,
    private val savedState: Bundle
) : View(context), SearchView, SearchScreenCallbacks, ShellHost {
    private var tagsProvider: MediaServiceSearchTagProvider? = null
    private val crashRestorer = CrashRestorer(context, savedState)
    private val mutableState = MutableStateFlow(
        SearchUiState(
            typingCorrectionsDisabled = searchData.isTypingCorrectionDisabled,
            keyboardFixEnabled = searchData.isKeyboardFixEnabled
        )
    )
    val state: StateFlow<SearchUiState> get() = mutableState.asStateFlow()
    val controller = SearchScreenController()
    private val suggestionsHandler = Handler.createAsync(Looper.getMainLooper())
    private var suggestionsRunnable: Runnable? = null
    val results = ComposeRowsSection(context, presenter)
    val clockUpdater = CornerClocksUpdater(context)
    val shellState = ShellState()
    val shellController = ShellController()
    private val voice = VoiceSearch(
        context,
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

            override fun onStateChanged(state: VoiceState) {
                mutableState.update { it.copy(voiceState = state) }
            }

            override fun onRmsChanged(level: Float) {
                mutableState.update { it.copy(voiceRmsLevel = level) }
            }

            override fun onError(error: VoiceError) {
                mutableState.update { it.copy(voiceError = error) }
            }
        }
    )

    val handle = SearchHandle(
        keyDown = { keyCode -> onKeyDown(keyCode) },
        backPressed = { onBackPressed() },
        finish = { finish() }
    )

    private var query = ""
    private var searchedQuery: String? = null
    private var focusResultsPending = false
    private var isCreated = true
    private var isResumed = false
    private var isDisposed = false
    private var finishHandled = false

    /**
     * Voice asked for before the screen is in front (the mic of the top bar, instant voice search): it starts on resume
     */
    private var voicePending = false

    /** Where to go when the screen can't stay: the activity finishes, a destination pops. */
    var finishAction: (() -> Unit)? = null

    /** Where to go when a rail section is selected from Search; null falls back to Browse + finish. */
    var selectSectionAction: ((Int) -> Unit)? = null

    init {
        val clockEnabled = generalData.isGlobalClockEnabled
        clockUpdater.apply {
            showClock = clockEnabled
            showDate = clockEnabled
            updateEnabled(clockEnabled)
        }
        shellState.apply {
            searchActive = true
            searchGroupVisible = true
            searchEnabled = true
            accountVisible = false
            showClock = clockEnabled
            kindToggleVisible = false
            quickToggleVisible = false
        }
        updateShellSections()
    }

    /**
     * Attaches the view to the presenter and sets the initial focus. Called when the composition starts;
     * the Compose tree is attached by then.
     */
    fun attach() {
        presenter.view = this
        presenter.onViewInitialized()
        crashRestorer.restorePlayback()

        // Voice asked for meanwhile: the mic keeps the focus, the keyboard doesn't open over it (see startVoice)
        if (voicePending) {
            controller.focusMic()
        } else {
            focusFieldWithKeyboard()
        }
    }

    fun onLifecycleEvent(event: Lifecycle.Event) {
        when (event) {
            Lifecycle.Event.ON_RESUME -> onResume()
            Lifecycle.Event.ON_PAUSE -> onPause()
            Lifecycle.Event.ON_STOP -> persistCrashState()
            else -> Unit
        }
    }

    private fun onResume() {
        isResumed = true
        if (!isCreated) {
            presenter.onViewResumed()
        }
        isCreated = false
        updateShellChrome()

        if (voicePending) {
            voicePending = false
            startVoice()
        }
    }

    private fun onPause() {
        isResumed = false
        voice.stop()
        persistCrashState()
    }

    fun dispose() {
        if (isDisposed) {
            return
        }
        isDisposed = true
        isResumed = false
        voice.stop()
        suggestionsHandler.removeCallbacksAndMessages(null)
        suggestionsRunnable = null
        results.dispose()
        clockUpdater.updateEnabled(false)
        persistCrashState()
        finish()
        // The activity of another skin may have taken its place already (see Skins)
        if (!presenter.isReplacedView(this)) {
            presenter.onViewDestroyed()
        }
    }

    fun finish() {
        if (finishHandled) {
            return
        }
        finishHandled = true
        presenter.onFinish()
    }

    private fun persistCrashState() {
        crashRestorer.persistVideo(savedState, presenter.currentVideo)
    }

    // SearchView

    override fun updateSearch(group: VideoGroup) {
        if (isDisposed) {
            return
        }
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
        if (isDisposed) {
            return
        }
        results.clear()
        mutableState.update { it.copy(hasResults = false) }
    }

    override fun clearSearchTags() {
        mutableState.update { it.copy(suggestions = persistentListOf()) }
    }

    override fun removeSearchTag(tag: Tag) {
        val text = tag.tag ?: return
        mutableState.update { state -> state.copy(suggestions = state.suggestions.filterNot { it == text }.toImmutableList()) }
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
            (Utils.findActivity(context) as? CoveHostActivity)?.finishReally()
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
            mutableState.update { it.copy(voiceError = null) }
            applyQuery(query)
        }
    }

    override fun onClearQueryClicked() {
        mutableState.update { it.copy(voiceError = null) }
        applyQuery("")
        controller.focusField()
    }

    override fun onSearchSubmitted() {
        mutableState.update { it.copy(voiceError = null) }
        submit()
    }

    override fun onVoiceClicked() {
        mutableState.update { it.copy(voiceError = null) }
        if (voice.isListening) {
            voice.stop()
        } else {
            startVoiceRecognition()
        }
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
        if (isDisposed || !results.hasCardFocus) {
            return false
        }

        val isRtl = context.resources.configuration.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL
        val startKey = if (isRtl) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
        if (keyCode == startKey && results.isAtStartEdge()) {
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
            voice.stop()
            return true
        }

        if (!shellController.isRailFocused()) {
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

        suggestionsRunnable?.let(suggestionsHandler::removeCallbacks)
        val runnable: Runnable = {
            suggestionsRunnable = null
            tagsProvider.search(query) { results ->
                if (isDisposed || query != this.query) {
                    return@search
                }

                val suggestions = results?.mapNotNull { it.tag }?.filter { it.isNotEmpty() }?.distinct().orEmpty()
                mutableState.update { it.copy(suggestions = suggestions.toImmutableList()) }
            }
        }
        suggestionsRunnable = runnable
        suggestionsHandler.postDelayed(runnable, SUGGESTIONS_DEBOUNCE_MS)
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
        shellState.sections = browsePresenter.railSections.map { ShellSection(it.id, it.title ?: "") }.toImmutableList()
    }

    private fun updateShellChrome() {
        val enabled = generalData.isGlobalClockEnabled
        shellState.showClock = enabled
        clockUpdater.showClock = enabled
        clockUpdater.showDate = enabled
        clockUpdater.updateEnabled(enabled)
        updateShellSections()
    }

    private companion object {
        /** Suggestion typing pause before the network request; cancels while the user keeps typing. */
        const val SUGGESTIONS_DEBOUNCE_MS = 180L
    }
}
