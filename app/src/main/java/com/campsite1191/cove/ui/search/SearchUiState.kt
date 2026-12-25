package com.campsite1191.cove.ui.search

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.SoftwareKeyboardController
import com.campsite1191.cove.model.search.SearchFilterSelection
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * State of the Compose Search screen. One immutable snapshot for the whole screen: query, suggestions,
 * listening/loading/search state, active filter summary, the filter dialog and the one-shot request to
 * focus the results.
 */
@Immutable
data class SearchUiState(
    val query: String = "",
    val suggestions: ImmutableList<String> = persistentListOf(),
    val showSuggestions: Boolean = true,
    val isListening: Boolean = false,
    val isLoading: Boolean = false,
    val hasResults: Boolean = false,
    val hasSearched: Boolean = false,
    val searchFailed: Boolean = false,
    val filterActive: Boolean = false,
    val filterSummary: String? = null,
    val filterSelection: SearchFilterSelection = SearchFilterSelection(),
    val showFilterDialog: Boolean = false,
    val historyDialogQuery: String? = null,
    val typingCorrectionsDisabled: Boolean = true,
    val keyboardFixEnabled: Boolean = false,
    val focusResultsRequest: Long = 0L,
    val voiceState: VoiceState = VoiceState.Idle,
    val voiceRmsLevel: Float = 0f,
    val voiceError: VoiceError? = null
)

/**
 * Events of the Search screen UI back to its host.
 */
interface SearchScreenCallbacks {
    fun onQueryChanged(query: String)
    fun onSearchSubmitted()
    fun onClearQueryClicked() {}
    fun onVoiceClicked()
    fun onFiltersClicked()
    fun onFilterDialogDismissed()
    fun onFilterSelectionChanged(selection: SearchFilterSelection)
    fun onClearFiltersClicked()
    fun onSuggestionClicked(query: String)
    fun onSuggestionLongClicked(query: String)
    fun onHistoryDialogDismissed()
    fun onSearchHistoryEdit(query: String)
    fun onSearchHistoryRemoved(query: String)
    fun onSearchHistoryCleared()
    fun onFocusFieldRequested()
    fun onFocusRailRequested()
    fun onFocusResultsRequested()
    fun onKeyboardRequested()
}

/**
 * Focus/keyboard hooks of the Search screen. Requests made before the Compose tree is attached
 * (e.g. initial focus from the destination) are held and applied once it is.
 */
@Stable
class SearchScreenController {
    private enum class Target { FIELD, MIC, FILTER }

    private var field: FocusRequester? = null
    private var mic: FocusRequester? = null
    private var filter: FocusRequester? = null
    private var keyboard: SoftwareKeyboardController? = null
    private var attached = false
    private var windowFocused = false
    private var pendingFocus: Target? = null
    private var pendingKeyboard = false

    internal fun attach(
        field: FocusRequester,
        mic: FocusRequester,
        filter: FocusRequester,
        keyboard: SoftwareKeyboardController?
    ) {
        this.field = field
        this.mic = mic
        this.filter = filter
        this.keyboard = keyboard
        attached = true
    }

    internal fun detach() {
        attached = false
        field = null
        mic = null
        filter = null
        keyboard = null
    }

    internal fun updateWindowFocused(focused: Boolean) {
        windowFocused = focused
    }

    fun focusField() {
        request(Target.FIELD)
    }

    fun focusMic() {
        request(Target.MIC)
    }

    fun focusFilter() {
        request(Target.FILTER)
    }

    fun showKeyboard() {
        if (!attached || !windowFocused || keyboard == null) {
            pendingKeyboard = true
            return
        }

        keyboard?.show()
    }

    fun hideKeyboard() {
        pendingKeyboard = false
        keyboard?.hide()
    }

    internal fun hasPending(): Boolean = pendingFocus != null || pendingKeyboard

    internal fun flush() {
        val target = pendingFocus
        if (target != null) {
            pendingFocus = null
            request(target)
        }

        if (pendingKeyboard && attached && windowFocused && keyboard != null) {
            pendingKeyboard = false
            keyboard?.show()
        }
    }

    private fun request(target: Target) {
        if (!attached) {
            pendingFocus = target
            return
        }

        val requester = when (target) {
            Target.FIELD -> field
            Target.MIC -> mic
            Target.FILTER -> filter
        }

        val moved = requester != null && try {
            requester.requestFocus()
            true
        } catch (e: IllegalStateException) {
            // Not attached yet
            false
        }

        if (!moved) {
            pendingFocus = target
        }
    }
}
