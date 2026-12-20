package com.campsite1191.cove.ui.modern.search

import android.content.Context
import android.os.Bundle
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import androidx.fragment.app.Fragment
import androidx.leanback.widget.SinglePresenterSelector
import com.campsite1191.cove.sharedutils.helpers.KeyHelpers
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.VideoGroup
import com.campsite1191.cove.smartyoutubetv2.common.app.models.search.MediaServiceSearchTagProvider
import com.campsite1191.cove.smartyoutubetv2.common.app.models.search.vineyard.Tag
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.SearchPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.views.SearchView
import com.campsite1191.cove.smartyoutubetv2.common.misc.CrashRestorer
import com.campsite1191.cove.smartyoutubetv2.common.prefs.SearchData
import com.campsite1191.cove.smartyoutubetv2.common.utils.TypingCorrection
import com.campsite1191.cove.R
import com.campsite1191.cove.presenter.CardHold
import com.campsite1191.cove.ui.common.LeanbackActivity
import com.campsite1191.cove.ui.modern.browse.ModernComposeRowsSection
import com.campsite1191.cove.ui.modern.common.ModernColorScheme
import com.campsite1191.cove.ui.modern.common.ModernSpinner
import com.campsite1191.cove.ui.modern.common.ModernTheme
import com.campsite1191.cove.ui.modern.widgets.ModernCardPresenter
import java.util.ArrayList
import java.util.List
import kotlin.math.max
import kotlin.math.min

/**
 * Search page: voice button and query field on top (typed with the system keyboard), suggestions, results below.
 */
class ModernSearchFragment : Fragment(), SearchView {
    private lateinit var presenter: SearchPresenter
    private var tagsProvider: MediaServiceSearchTagProvider? = null
    private lateinit var crashRestorer: CrashRestorer
    private lateinit var page: View
    private lateinit var field: EditText
    private lateinit var suggestionsView: LinearLayout
    /**
     * The previous searches or suggestions loaded for the query, shown as far as they fit (see showSuggestions)
     */
    private var tags: MutableList<Tag>? = null
    private lateinit var results: ModernComposeRowsSection
    private var progress: View? = null
    private var query = ""
    private var searchedQuery: String? = null
    private lateinit var voice: ModernVoiceSearch
    private lateinit var mic: View
    private lateinit var voiceMic: ModernVoiceMic
    private lateinit var filters: View
    private var focusResultsPending = false
    private var isFragmentCreated = false
    /**
     * Voice asked for before the screen is in front (the mic of the top bar, instant voice search): it starts on resume
     */
    private var voicePending = false
    private val focusListener = ViewTreeObserver.OnGlobalFocusChangeListener { _, newFocus -> onFocusMoved(newFocus) }
    /**
     * Search setting "Show keyboard automatically": the keyboard is shown once the window has the focus
     */
    private var showKeyboardPending = false
    private val windowFocusListener = ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
        if (hasFocus && showKeyboardPending) {
            showKeyboardPending = false
            requestKeyboard()
        }
    }

    override fun onCreate(@Nullable savedInstanceState: Bundle?) {
        super.onCreate(null)
        crashRestorer = CrashRestorer(context, savedInstanceState)
        isFragmentCreated = true
        presenter = SearchPresenter.instance(context)
        presenter.view = this
    }

    @Nullable
    override fun onCreateView(
        @NonNull inflater: LayoutInflater,
        @Nullable container: ViewGroup?,
        @Nullable savedInstanceState: Bundle?
    ): View {
        val root = inflater.inflate(R.layout.modern_search, container, false)
        page = root.findViewById(R.id.modern_search_page)
        field = root.findViewById(R.id.modern_search_field)
        suggestionsView = root.findViewById(R.id.modern_search_suggestions)
        progress = root.findViewById(R.id.modern_search_progress)
        ModernSpinner.apply(progress as ProgressBar)

        val cardPresenter = ModernCardPresenter()
        // As the classic screens: the cards bound together show together, with their images (see CardHold)
        cardPresenter.enableImageHold(CardHold())
        cardPresenter.setOnItemViewLongPressedListener { _, item ->
            if (item is Video) {
                presenter.onVideoItemLongClicked(item)
            }
        }
        results = ModernComposeRowsSection(requireContext(), presenter, SinglePresenterSelector(cardPresenter))
        (root.findViewById<FrameLayout>(R.id.modern_search_results)).addView(results)
        updateResultsFocusability()

        mic = root.findViewById(R.id.modern_search_mic)
        voiceMic = ModernVoiceMic(root.findViewById(R.id.modern_search_mic))
        mic.setOnClickListener { startVoiceRecognition() }
        // As the classic search bar's settings orb: the filters and the sort order. Same look as the mic, activated (the
        // accent) while any is set.
        filters = root.findViewById(R.id.modern_search_filters)
        filters.background = ModernColorScheme.toggleBackground(requireContext())
        filters.setOnClickListener { presenter.onSearchSettingsClicked() }
        voice = ModernVoiceSearch(requireContext(), object : ModernVoiceSearch.Callback {
            override fun onListening(listening: Boolean) {
                voiceMic.setListening(listening)
                field.setHint(if (listening) androidx.leanback.R.string.lb_search_bar_hint_speech else com.campsite1191.cove.smartyoutubetv2.common.R.string.settings_search)
            }

            override fun onPartialResult(text: String) {
                field.setText(text)
            }

            override fun onResult(text: String) {
                startSearch(text)
            }

            override fun onUnavailable() {
                // Also when the screen opens for voice: the keyboard waits for the window's focus, dropped before (see focusField)
                field.requestFocus()

                if (field.hasWindowFocus()) {
                    requestKeyboard()
                } else {
                    showKeyboardPending = true
                }
            }
        })
        setupSystemInput()

        return root
    }

    override fun onViewCreated(@NonNull view: View, @Nullable savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.viewTreeObserver.addOnGlobalFocusChangeListener(focusListener)
        view.viewTreeObserver.addOnWindowFocusChangeListener(windowFocusListener)
        presenter.onViewInitialized()
        crashRestorer.restorePlayback()

        // Voice asked for meanwhile: the mic keeps the focus, the keyboard doesn't open over it (see startVoiceRecognition)
        if (voicePending) {
            mic.requestFocus()
        } else {
            focusField()
        }
    }

    override fun onPause() {
        super.onPause()
        if (this::voice.isInitialized) voice.stop()
    }

    override fun onSaveInstanceState(@NonNull outState: Bundle) {
        super.onSaveInstanceState(outState)
        crashRestorer.persistVideo(outState, presenter.currentVideo)
    }

    override fun onResume() {
        super.onResume()
        if (!isFragmentCreated) {
            presenter.onViewResumed()
        }
        isFragmentCreated = false

        if (voicePending) {
            voicePending = false
            startVoice()
        }
    }

    override fun onDestroyView() {
        view?.viewTreeObserver?.removeOnGlobalFocusChangeListener(focusListener)
        view?.viewTreeObserver?.removeOnWindowFocusChangeListener(windowFocusListener)
        super.onDestroyView()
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
        updateResultsFocusability()
        fitSuggestions()

        // Search setting: the results take the focus once they arrive
        if (focusResultsPending && !results.isEmpty()) {
            focusResultsPending = false
            if (SearchData.instance(context).isFocusOnResultsEnabled) {
                results.post { results.focusContent() }
            }
        }
    }

    override fun clearSearch() {
        searchedQuery = null
        results.clear()
        updateResultsFocusability()
        fitSuggestions()
    }

    /**
     * Down from the suggestions doesn't land on an empty results area (the page would scroll to nothing).
     */
    private fun updateResultsFocusability() {
        results.descendantFocusability = if (results.isEmpty()) ViewGroup.FOCUS_BLOCK_DESCENDANTS else ViewGroup.FOCUS_AFTER_DESCENDANTS
    }

    override fun clearSearchTags() {
        tags = null
        suggestionsView.removeAllViews()
    }

    override fun removeSearchTag(tag: Tag) {
        for (i in 0 until suggestionsView.childCount) {
            val child = suggestionsView.getChildAt(i)
            if (child.tag === tag) {
                suggestionsView.removeViewAt(i)
                break
            }
        }

        // The next one, hidden so far, takes the freed row
        if (tags != null && tags!!.remove(tag) && suggestionsView.childCount < min(tags!!.size, maxSuggestions)) {
            addSuggestion(tags!![suggestionsView.childCount])
        }
    }

    override fun setTagsProvider(provider: MediaServiceSearchTagProvider) {
        tagsProvider = provider
        loadSuggestions(query)
    }

    override fun showProgressBar(show: Boolean) {
        progress?.visibility = if (show) View.VISIBLE else View.GONE
    }

    override fun startSearch(searchText: String) {
        startSearchOrFocus(searchText)
    }

    private fun startSearchOrFocus(searchText: String?) {
        if (searchText != null) {
            setQuery(searchText)
            submit()
        } else {
            setQuery("")
            focusField()
        }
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

    /**
     * Listening on the mic: the keyboard of the search setting "Show keyboard automatically" doesn't open over it
     */
    private fun startVoice() {
        showKeyboardPending = false
        mic.requestFocus()
        voice.start()
    }

    override fun finishReally() {
        (activity as? LeanbackActivity)?.finishReally()
    }

    override fun setSearchOptionsActive(active: Boolean) {
        if (this::filters.isInitialized) {
            filters.isActivated = active
        }
    }

    // Internal

    private fun setQuery(query: String?) {
        this.query = query ?: ""

        if (!TextUtils.equals(field.text, this.query)) {
            field.setText(this.query)
            field.setSelection(this.query.length)
        }

        loadSuggestions(this.query)
    }

    private fun submit() {
        hideSystemKeyboard()

        if (!TextUtils.isEmpty(query) && query != searchedQuery) {
            searchedQuery = query
            focusResultsPending = true
            presenter.onSearch(query)
        }
    }

    private fun loadSuggestions(query: String) {
        val tagsProvider = tagsProvider ?: return

        tagsProvider.search(query) { results ->
            if (context == null || !TextUtils.equals(query, this.query)) {
                return@search
            }

            tags = results?.let { ArrayList(it) }
            showSuggestions()
        }
    }

    /**
     * As many as fit: down to the bottom of the screen, or to the results when there are some below
     */
    private fun showSuggestions() {
        suggestionsView.removeAllViews()
        val tags = tags ?: return
        val max = maxSuggestions

        for (tag in tags) {
            if (suggestionsView.childCount == max) {
                break
            }
            addSuggestion(tag)
        }
    }

    /**
     * Whole rows only, the last one ends before the bottom edge of the screen (or the top of the results)
     */
    private val maxSuggestions: Int
        get() {
            val rowHeight = resources.getDimensionPixelSize(R.dimen.modern_search_suggestion_height)
            val top = resources.getDimensionPixelSize(R.dimen.modern_search_panel_top)
            val bottom: Int

            if (!results.isEmpty()) {
                bottom = resources.getDimensionPixelSize(R.dimen.modern_search_results_top)
            } else {
                bottom = if (this::page.isInitialized && page.height > 0) page.height else resources.displayMetrics.heightPixels
            }

            return max(1, (bottom - top) / rowHeight)
        }

    /**
     * The results came or went: the suggestions take the room left
     */
    private fun fitSuggestions() {
        if (tags != null && suggestionsView.childCount != min(tags!!.size, maxSuggestions)) {
            showSuggestions()
        }
    }

    private fun addSuggestion(tag: Tag) {
        val item = LayoutInflater.from(context).inflate(R.layout.modern_search_suggestion, suggestionsView, false)
        (item.findViewById<TextView>(R.id.modern_suggestion_text)).text = tag.tag
        item.tag = tag
        item.setOnClickListener { startSearchOrFocus(tag.tag) }
        item.setOnLongClickListener {
            presenter.onTagLongClicked(tag)
            true
        }
        suggestionsView.addView(item)
    }

    private fun setupSystemInput() {
        // Search setting, as the classic search: no suggestions or corrections from the keyboard
        TypingCorrection.applySearchSetting(field)

        if (SearchData.instance(context).isKeyboardFixEnabled) {
            // Search setting, as the classic search: OK doesn't open the keyboard (G20s and other remotes)
            KeyHelpers.fixEnterKey(field)
        }

        field.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {
            }

            override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {
            }

            override fun afterTextChanged(s: Editable) {
                if (!TextUtils.equals(s, query)) {
                    setQuery(s.toString())
                }
            }
        })
        field.setOnEditorActionListener { _, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH || (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER)) {
                submit()
                true
            } else {
                false
            }
        }
    }

    /**
     * The field takes the focus. With the search setting "Show keyboard automatically", the keyboard opens too: once the
     * window has the focus (shown before, the request is dropped, and the activity's soft input mode hides the keyboard
     * when its window gets the focus), posted after the field gets its input connection.
     */
    private fun focusField() {
        field.requestFocus()

        if (SearchData.instance(context).isKeyboardAutoShowEnabled) {
            if (field.hasWindowFocus()) {
                requestKeyboard()
            } else {
                showKeyboardPending = true
            }
        }
    }

    private fun requestKeyboard() {
        field.post {
            if (isAdded && field.hasFocus()) {
                showSystemKeyboard()
            }
        }
    }

    private fun showSystemKeyboard() {
        field.requestFocus()
        val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager?
        imm?.showSoftInput(field, 0)
    }

    private fun hideSystemKeyboard() {
        val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager?
        if (imm != null && field.hasFocus()) {
            imm.hideSoftInputFromWindow(field.windowToken, 0)
        }
    }

    /**
     * Results scroll up to the top of the page when focused, like the other sections.
     */
    private fun onFocusMoved(focused: View?) {
        if (!this::page.isInitialized || focused == null) {
            return
        }

        val target = if (isInside(focused, results)) {
            resources.getDimension(R.dimen.modern_first_shelf_y) - resources.getDimension(R.dimen.modern_search_results_top)
        } else {
            0f
        }

        if (page.translationY != target) {
            page.animate().translationY(target).setDuration(ModernTheme.ANIM_SCROLL_MS.toLong()).interpolator = ModernTheme.scrollInterpolator()

            // Query panel makes room for the results
            val alpha = if (target == 0f) 1f else 0f
            for (view in arrayOf<View>(suggestionsView, field.parent as View)) {
                view.animate().alpha(alpha).setDuration(ModernTheme.ANIM_FAST_MS.toLong())
            }
        }
    }

    private companion object {
        private fun isInside(view: View, parent: View): Boolean {
            var current: View? = view
            while (current != null) {
                if (current == parent) {
                    return true
                }
                current = current.parent as? View
            }
            return false
        }
    }
}
