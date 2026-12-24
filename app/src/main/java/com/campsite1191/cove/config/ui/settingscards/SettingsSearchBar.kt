package com.campsite1191.cove.config.ui.settingscards

import android.content.Context
import android.text.Editable
import android.text.Layout
import android.text.TextUtils
import android.text.TextWatcher
import android.util.Log
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.ListView
import android.widget.TextView
import androidx.core.util.Consumer
import androidx.core.view.isNotEmpty
import androidx.core.view.isVisible
import com.campsite1191.cove.R
import com.campsite1191.cove.config.settingssearch.SettingEntry
import com.campsite1191.cove.config.settingssearch.SettingsCatalog
import com.campsite1191.cove.config.settingssearch.SettingsSearch
import com.campsite1191.cove.config.settingssearch.SettingsSearchHistory
import com.campsite1191.cove.di.SettingsSearchHistoryEntryPoint
import com.campsite1191.cove.util.TypingCorrection
import com.campsite1191.cove.util.helpers.MessageHelpers

/**
 * The search bar of the settings screens, under their title: the settings whose name has the text are listed
 * under it as it's typed in (see SettingsSearch). One opens as its card would, its row focused (see SettingsCatalog.open): Back
 * comes back here, the text and the list as they were.<br/>
 * The list shows while the bar or the list has the focus. Back in the bar empties it.<br/>
 * The settings are listed again after the focus was elsewhere (a setting opened, a card): they may have changed.<br/>
 * The button at the end of the bar lists the texts searched before in its place (see SettingsSearchHistory): one picked is
 * searched again. A text is kept when it's searched with the keyboard's Search, or a setting it found is opened.
 */
class SettingsSearchBar private constructor(
    root: View,
    private val searchTitleView: TextView,
    private val runWithPasswordAction: Consumer<Runnable>
) {
    private val context: Context
    private val rootView: View
    private val container: View
    private val searchField: EditText
    private val emptyView: TextView
    private val results: ListView
    private val resultsAdapter: ResultsAdapter
    private val historyButton: View
    private val historyAdapter: HistoryAdapter
    private val searchHistory: SettingsSearchHistory

    /**
     * Between the title's text and the bar under it
     */
    private val titleGap: Int

    /**
     * The list has the texts searched before, not the settings found: from the history button until the focus leaves both
     */
    private var isShowingHistory = false

    /**
     * The text of the settings found
     */
    private var searchedText = ""

    /**
     * The focus was out of the bar and the list since the settings were listed
     */
    private var isStale = true
    private var settingsCatalog: SettingsCatalog? = null

    init {
        context = root.context
        rootView = root
        container = root.findViewById(R.id.settings_search)
        searchField = root.findViewById(R.id.settings_search_field)
        emptyView = root.findViewById(R.id.settings_search_empty)
        results = root.findViewById(R.id.settings_search_results)
        resultsAdapter = ResultsAdapter(context)
        results.adapter = resultsAdapter
        historyButton = root.findViewById(R.id.settings_search_history_button)
        historyAdapter = HistoryAdapter(context)
        searchHistory = SettingsSearchHistoryEntryPoint.from(context)
        titleGap = context.resources.getDimensionPixelSize(R.dimen.settings_search_title_gap)
    }

    private val onPreDraw = ViewTreeObserver.OnPreDrawListener {
        alignWithTitle()
        true
    }

    private val focusChangeListener =
        ViewTreeObserver.OnGlobalFocusChangeListener { oldFocus, newFocus ->
            onFocusChange(oldFocus, newFocus)
        }

    /**
     * Removed by detach: the same field may get a bar again (see SettingsView.onAttachedToWindow)
     */
    private val textChangeListener: TextWatcher = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
        }

        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
        }

        override fun afterTextChanged(s: Editable?) {
            search(s.toString().trim())
        }
    }

    /**
     * A key of the grid of cards under the bar: Up from the first row comes to the bar
     *
     * @return taken
     */
    fun onGridKey(event: KeyEvent, isFirstRow: Boolean): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_DPAD_UP || !isFirstRow) {
            return false
        }

        // The key comes down and up: move once, swallow both
        if (event.action == KeyEvent.ACTION_DOWN) {
            searchField.requestFocus()
        }

        return true
    }

    fun detach() {
        rootView.viewTreeObserver.removeOnPreDrawListener(onPreDraw)
        rootView.viewTreeObserver.removeOnGlobalFocusChangeListener(focusChangeListener)
        searchField.removeTextChangedListener(textChangeListener)
    }

    /**
     * Its other listeners are set, not added: a bar attached again replaces them
     */
    private fun setup() {
        container.visibility = View.VISIBLE
        TypingCorrection.applySearchSetting(searchField)
        results.nextFocusUpId = R.id.settings_search_field

        searchField.addTextChangedListener(textChangeListener)

        // The keyboard's Search or Enter: down to the settings found, the keyboard closed
        searchField.setOnEditorActionListener { _, actionId, event ->
            val isEnterKey = event != null && event.keyCode == KeyEvent.KEYCODE_ENTER

            if (actionId != EditorInfo.IME_ACTION_SEARCH && actionId != EditorInfo.IME_ACTION_DONE && !isEnterKey) {
                return@setOnEditorActionListener false
            }

            if (event == null || event.action == KeyEvent.ACTION_DOWN) {
                hideKeyboard()
                addToHistory()

                if (resultsAdapter.count > 0) {
                    results.requestFocus()
                    results.setSelection(0)
                }
            }

            true
        }

        searchField.setOnKeyListener { _, keyCode, event ->
            if (event.action != KeyEvent.ACTION_DOWN) {
                return@setOnKeyListener false
            }

            // Down to the settings found, when there are any (the cards otherwise)
            if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN && results.isVisible) {
                results.requestFocus()
                results.setSelection(0)
                return@setOnKeyListener true
            }

            // Back empties the bar first
            if (keyCode == KeyEvent.KEYCODE_BACK && searchField.length() > 0) {
                searchField.setText("")
                return@setOnKeyListener true
            }

            // Past the end of the text: the history button. Not left to the focus search: the Browse screen of the classic
            // skin takes that key to the cards.
            if (keyCode == getKeyToEnd() && searchField.selectionEnd == searchField.length()) {
                historyButton.requestFocus()
                return@setOnKeyListener true
            }

            false
        }

        results.setOnKeyListener { _, keyCode, event ->
            // Where the list came from: the history from its button
            val above = if (isShowingHistory) historyButton else searchField

            // Back to the bar, the text kept
            if (keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_DOWN) {
                above.requestFocus()
                return@setOnKeyListener true
            }

            // Up from the first setting found: to the bar. The list keeps the key otherwise, and its next focus up isn't
            // followed in the Browse screen
            if (keyCode == KeyEvent.KEYCODE_DPAD_UP && results.selectedItemPosition <= 0) {
                if (event.action == KeyEvent.ACTION_DOWN) {
                    above.requestFocus()
                }

                return@setOnKeyListener true
            }

            false
        }

        results.setOnItemClickListener { _, _, position, _ ->
            if (isShowingHistory) {
                onHistoryClick(position)
            } else {
                open(resultsAdapter.getItem(position))
            }
        }

        historyButton.setOnClickListener { showHistory() }
        historyButton.setOnKeyListener { _, keyCode, event ->
            if (event.action != KeyEvent.ACTION_DOWN) {
                return@setOnKeyListener false
            }

            // Down to the texts searched, when there are any (the cards otherwise)
            if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN && isShowingHistory && results.isVisible) {
                results.requestFocus()
                results.setSelection(0)
                return@setOnKeyListener true
            }

            // Back closes the history: to the field
            if (keyCode == KeyEvent.KEYCODE_BACK && isShowingHistory) {
                searchField.requestFocus()
                return@setOnKeyListener true
            }

            // Back to the field: the Browse screen of the classic skin takes that key to its sidebar
            if (keyCode == getKeyToStart()) {
                searchField.requestFocus()
                return@setOnKeyListener true
            }

            false
        }
        // The row is marked only while the list has the focus: not while typing in the bar
        results.setSelector(android.R.color.transparent)
        results.setOnFocusChangeListener { _, hasFocus ->
            results.setSelector(
                if (hasFocus) R.drawable.settings_search_row_focused else android.R.color.transparent
            )
        }

        rootView.viewTreeObserver.addOnPreDrawListener(onPreDraw)
        rootView.viewTreeObserver.addOnGlobalFocusChangeListener(focusChangeListener)

        // Attached again with text in the field: what it finds, in this bar's list
        if (searchField.length() > 0) {
            search(searchField.text.toString().trim())
        }
    }

    private fun search(text: String) {
        var found: List<SettingEntry> = ArrayList()

        if (text.isNotEmpty()) {
            val catalog = getCatalog()

            if (catalog != null) {
                found = SettingsSearch.find(catalog.entries, text, MAX_MATCHES)
            }
        }

        resultsAdapter.setEntries(found)
        searchedText = text
        // Typed in, or a text of the history picked
        showResults()
    }

    /**
     * The settings found in the list, where the history was
     */
    private fun showResults() {
        isShowingHistory = false

        if (results.adapter !== resultsAdapter) {
            results.adapter = resultsAdapter
        }

        emptyView.text =
            context.getString(com.campsite1191.cove.R.string.find_setting_none, searchedText)
        fitList(resultsAdapter.count)
        updateResultsShown()
    }

    /**
     * The texts searched before in the list, the latest first, the focus on the first: the button's
     */
    private fun showHistory() {
        isShowingHistory = true
        historyAdapter.setTexts(searchHistory.get())

        if (results.adapter !== historyAdapter) {
            results.adapter = historyAdapter
        }

        emptyView.setText(com.campsite1191.cove.R.string.settings_search_history_empty)
        fitList(historyAdapter.count)
        updateResultsShown()

        if (historyAdapter.count > 0) {
            results.requestFocus()
            results.setSelection(0)
        }
    }

    private fun onHistoryClick(position: Int) {
        if (historyAdapter.isClearRow(position)) {
            searchHistory.clear()
            // The list goes: the focus stays with the button, which says there's none now
            historyButton.requestFocus()
            showHistory()
            return
        }

        val text = historyAdapter.getItem(position)

        if (text == null) {
            return
        }

        // Searched again, the latest now. As the keyboard's Search: to the settings found
        searchField.setText(text)
        searchField.setSelection(searchField.length())
        addToHistory()

        if (resultsAdapter.count > 0) {
            results.requestFocus()
            results.setSelection(0)
        } else {
            searchField.requestFocus()
        }
    }

    /**
     * Towards the end of the bar, where the history button is: right, left in a right-to-left language
     */
    private fun getKeyToEnd(): Int = if (container.layoutDirection == View.LAYOUT_DIRECTION_RTL) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT

    private fun getKeyToStart(): Int = if (getKeyToEnd() == KeyEvent.KEYCODE_DPAD_RIGHT) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT

    private fun addToHistory() {
        searchHistory.add(searchField.text.toString())
    }

    /**
     * Scrolls past a few rows, as high as its rows otherwise
     */
    private fun fitList(rows: Int) {
        val params = results.layoutParams
        params.height = if (rows > MAX_ROWS_SHOWN) {
            context.resources.getDimensionPixelSize(R.dimen.settings_search_results_height)
        } else {
            ViewGroup.LayoutParams.WRAP_CONTENT
        }
        results.layoutParams = params
    }

    /**
     * Listed on the first search, then kept while the focus stays in the bar and the list (see SettingsCatalog.get)
     */
    private fun getCatalog(): SettingsCatalog? {
        if (isStale) {
            SettingsCatalog.clearCache()
            isStale = false
        }

        try {
            settingsCatalog = SettingsCatalog.get(context)
        } catch (e: RuntimeException) {
            Log.e(TAG, "Can't list the settings: $e")
            settingsCatalog = null
        }

        return settingsCatalog
    }

    private fun open(entry: SettingEntry?) {
        if (entry == null) {
            return
        }

        runWithPasswordAction.accept {
            addToHistory()

            if (!SettingsCatalog.open(context, entry)) {
                // The settings changed since they were listed
                isStale = true
                MessageHelpers.showMessage(
                    context,
                    com.campsite1191.cove.R.string.find_setting_gone
                )
                search(searchField.text.toString().trim())
            }
        }
    }

    private fun onFocusChange(oldFocus: View?, newFocus: View?) {
        if (newFocus !== searchField && newFocus !== results && newFocus !== historyButton) {
            isStale = true
        }

        // Out of the history (its button and its list): the settings found are back in the list
        if (isShowingHistory && newFocus !== results && newFocus !== historyButton) {
            showResults()
            return
        }

        updateResultsShown()
    }

    /**
     * The settings found, or that there are none, while the bar or the list has the focus and there's text. The history, or
     * that there's none, while its button or the list has the focus.
     */
    private fun updateResultsShown() {
        val focused = rootView.findFocus()
        val isShown: Boolean
        val rows: Int

        if (isShowingHistory) {
            isShown = focused === historyButton || focused === results
            rows = historyAdapter.count
        } else {
            isShown = searchField.length() > 0 && (focused === searchField || focused === results)
            rows = resultsAdapter.count
        }

        results.visibility = if (isShown && rows > 0) View.VISIBLE else View.GONE
        emptyView.visibility = if (isShown && rows == 0) View.VISIBLE else View.GONE
    }

    /**
     * The bar a gap under the title's text, starting where the text starts (its end in a right-to-left language): the title
     * moves and changes (see SettingsCardsLayout)
     */
    private fun alignWithTitle() {
        val titleLayout = searchTitleView.layout

        if (titleLayout == null || titleLayout.lineCount == 0) {
            return
        }

        val translationY =
            (searchTitleView.bottom - searchTitleView.paddingBottom + titleGap - container.top).toFloat()

        if (container.translationY != translationY) {
            container.translationY = translationY
        }

        // Where the text is drawn in the title: after its padding, at the start of the line in its language
        var textLeft = Float.MAX_VALUE
        var textRight = 0f

        for (i in 0 until titleLayout.lineCount) {
            textLeft = minOf(textLeft, titleLayout.getLineLeft(i))
            textRight = maxOf(textRight, titleLayout.getLineRight(i))
        }

        val titleLeft = searchTitleView.left + searchTitleView.compoundPaddingLeft - searchTitleView.scrollX
        val isRtl = container.layoutDirection == View.LAYOUT_DIRECTION_RTL
        val left = if (isRtl) Math.round(titleLeft + textRight) - container.width else Math.round(titleLeft + textLeft)
        val translationX = (left - container.left).toFloat()

        if (container.translationX != translationX) {
            container.translationX = translationX
        }
    }

    private fun hideKeyboard() {
        val manager = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager

        if (manager != null) {
            manager.hideSoftInputFromWindow(searchField.windowToken, 0)
        }
    }

    /**
     * The texts searched before, the latest first, and the row that clears them last
     */
    private class HistoryAdapter(context: Context) : ArrayAdapter<String>(context, 0, ArrayList<String>()) {
        private val inflater: LayoutInflater = LayoutInflater.from(context)
        private var hasClearRow = false

        fun setTexts(texts: List<String>) {
            setNotifyOnChange(false)
            clear()
            addAll(texts)
            hasClearRow = texts.isNotEmpty()

            if (hasClearRow) {
                add(context.getString(com.campsite1191.cove.R.string.clear_search_history))
            }

            notifyDataSetChanged()
        }

        fun isClearRow(position: Int): Boolean = hasClearRow && position == count - 1

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view = convertView ?: inflater.inflate(R.layout.settings_search_row, parent, false)
            view.findViewById<TextView>(R.id.settings_search_row_title).text = getItem(position)
            view.findViewById<View>(R.id.settings_search_row_where).visibility = View.GONE

            return view
        }
    }

    /**
     * The settings found: the name, and where it is
     */
    private class ResultsAdapter(context: Context) : ArrayAdapter<SettingEntry>(context, 0, ArrayList<SettingEntry>()) {
        private val inflater: LayoutInflater = LayoutInflater.from(context)

        fun setEntries(entries: List<SettingEntry>) {
            setNotifyOnChange(false)
            clear()
            addAll(entries)
            notifyDataSetChanged()
        }

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view = convertView ?: inflater.inflate(R.layout.settings_search_row, parent, false)
            val entry = getItem(position)

            if (entry != null) {
                view.findViewById<TextView>(R.id.settings_search_row_title).text = entry.title
                val where = view.findViewById<TextView>(R.id.settings_search_row_where)
                where.text = TextUtils.join(" › ", entry.path)
                where.visibility = if (entry.path.isEmpty()) View.GONE else View.VISIBLE
            }

            return view
        }
    }

    companion object {
        private val TAG = SettingsSearchBar::class.java.simpleName
        private const val MAX_MATCHES = 50

        /**
         * More rows than this: the list is as high as settings_search_results_height, and scrolls
         */
        private const val MAX_ROWS_SHOWN = 5

        /**
         * Shows the bar until [detach]
         *
         * @param root a view with the bar in it (settings_search_bar): the classic cards (settings_cards), the modern settings page
         * @param titleView the title the bar sits under, where its text starts, in the same parent as the bar. The screen leaves
         * room for the bar under it (see SettingsCardsLayout, settings_list_top_under_search).
         * @param runWithPassword runs a setting opened from the search, as a card
         */
        fun attach(root: View, titleView: TextView, runWithPassword: Consumer<Runnable>): SettingsSearchBar {
            val bar = SettingsSearchBar(root, titleView, runWithPassword)
            bar.setup()
            // Before the first search
            SettingsCatalog.prefetch(bar.context)

            return bar
        }
    }
}
