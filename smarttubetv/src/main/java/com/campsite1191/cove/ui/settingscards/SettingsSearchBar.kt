package com.campsite1191.cove.ui.settingscards

import android.content.Context
import android.content.res.ColorStateList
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
import android.widget.ImageView
import android.widget.ListView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.util.Consumer
import androidx.core.widget.ImageViewCompat
import androidx.core.widget.TextViewCompat
import com.campsite1191.cove.R
import com.campsite1191.cove.sharedutils.helpers.MessageHelpers
import com.campsite1191.cove.smartyoutubetv2.common.settingssearch.SettingEntry
import com.campsite1191.cove.smartyoutubetv2.common.settingssearch.SettingsCatalog
import com.campsite1191.cove.smartyoutubetv2.common.settingssearch.SettingsSearch
import com.campsite1191.cove.smartyoutubetv2.common.settingssearch.SettingsSearchHistory
import com.campsite1191.cove.smartyoutubetv2.common.utils.TypingCorrection
import com.campsite1191.cove.ui.modern.common.ModernColorScheme
import java.util.ArrayList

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
    private val mTitleView: TextView,
    private val mRunWithPassword: Consumer<Runnable>
) {
    private val mContext: Context
    private val mRoot: View
    private val mContainer: View
    private val mField: EditText
    private val mEmptyView: TextView
    private val mResults: ListView
    private val mAdapter: ResultsAdapter
    private val mHistoryButton: View
    private val mHistoryAdapter: HistoryAdapter
    /**
     * Between the title's text and the bar under it
     */
    private val mTitleGap: Int

    /**
     * The list has the texts searched before, not the settings found: from the history button until the focus leaves both
     */
    private var mIsShowingHistory = false

    /**
     * The text of the settings found
     */
    private var mSearchedText = ""

    /**
     * The focus was out of the bar and the list since the settings were listed
     */
    private var mIsStale = true
    private var mCatalog: SettingsCatalog? = null

    init {
        mContext = root.context
        mRoot = root
        mContainer = root.findViewById(R.id.settings_search)
        mField = root.findViewById(R.id.settings_search_field)
        mEmptyView = root.findViewById(R.id.settings_search_empty)
        mResults = root.findViewById(R.id.settings_search_results)
        mAdapter = ResultsAdapter(mContext)
        mResults.adapter = mAdapter
        mHistoryButton = root.findViewById(R.id.settings_search_history_button)
        mHistoryAdapter = HistoryAdapter(mContext)
        mTitleGap = mContext.resources.getDimensionPixelSize(R.dimen.settings_search_title_gap)
    }

    private val mOnPreDraw = ViewTreeObserver.OnPreDrawListener {
        alignWithTitle()
        true
    }

    private val mOnFocusChange =
        ViewTreeObserver.OnGlobalFocusChangeListener { oldFocus, newFocus ->
            onFocusChange(oldFocus, newFocus)
        }

    /**
     * Removed by detach: the same field may get a bar again (see ModernSettingsView.onAttachedToWindow)
     */
    private val mOnTextChange: TextWatcher = object : TextWatcher {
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
            mField.requestFocus()
        }

        return true
    }

    fun detach() {
        mRoot.viewTreeObserver.removeOnPreDrawListener(mOnPreDraw)
        mRoot.viewTreeObserver.removeOnGlobalFocusChangeListener(mOnFocusChange)
        mField.removeTextChangedListener(mOnTextChange)
    }

    /**
     * The field and the history button in the colors of the light or the dark tone: the scheme's as the bar is attached, then
     * the one of a scheme previewed behind it (see ModernDialogPageView.applyTone). The dark ones are the layout's own
     * (settings_search_bar), as in the classic skin. The list under the bar is the same in both.
     *
     * @param tone a context whose theme is of that tone
     */
    fun applyTone(tone: Context, light: Boolean) {
        val background =
            if (light) R.drawable.settings_search_field_light else R.drawable.settings_search_field
        // None in the dark tone: the icons' own color (settings_search_icon)
        val iconTint: ColorStateList? =
            if (light) ColorStateList.valueOf(ModernColorScheme.iconInactive(tone)) else null

        mField.setTextColor(
            if (light) ModernColorScheme.textPrimary(tone)
            else ContextCompat.getColor(mContext, com.campsite1191.cove.smartyoutubetv2.common.R.color.white)
        )
        mField.setHintTextColor(
            ContextCompat.getColor(
                mContext,
                if (light) R.color.modern_on_light_50 else com.campsite1191.cove.smartyoutubetv2.common.R.color.white_50
            )
        )
        mField.setBackgroundResource(background)
        TextViewCompat.setCompoundDrawableTintList(mField, iconTint)
        mHistoryButton.setBackgroundResource(background)
        val historyButton = mHistoryButton
        if (historyButton is ImageView) {
            ImageViewCompat.setImageTintList(historyButton, iconTint)
        }
    }

    /**
     * Its other listeners are set, not added: a bar attached again replaces them
     */
    private fun setup() {
        mContainer.visibility = View.VISIBLE
        applyTone(mContext, ModernColorScheme.isLight(mContext))
        TypingCorrection.applySearchSetting(mField)
        mResults.nextFocusUpId = R.id.settings_search_field

        mField.addTextChangedListener(mOnTextChange)

        // The keyboard's Search or Enter: down to the settings found, the keyboard closed
        mField.setOnEditorActionListener { _, actionId, event ->
            val isEnterKey = event != null && event.keyCode == KeyEvent.KEYCODE_ENTER

            if (actionId != EditorInfo.IME_ACTION_SEARCH && actionId != EditorInfo.IME_ACTION_DONE && !isEnterKey) {
                return@setOnEditorActionListener false
            }

            if (event == null || event.action == KeyEvent.ACTION_DOWN) {
                hideKeyboard()
                addToHistory()

                if (mAdapter.count > 0) {
                    mResults.requestFocus()
                    mResults.setSelection(0)
                }
            }

            true
        }

        mField.setOnKeyListener { _, keyCode, event ->
            if (event.action != KeyEvent.ACTION_DOWN) {
                return@setOnKeyListener false
            }

            // Down to the settings found, when there are any (the cards otherwise)
            if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN && mResults.visibility == View.VISIBLE) {
                mResults.requestFocus()
                mResults.setSelection(0)
                return@setOnKeyListener true
            }

            // Back empties the bar first
            if (keyCode == KeyEvent.KEYCODE_BACK && mField.length() > 0) {
                mField.setText("")
                return@setOnKeyListener true
            }

            // Past the end of the text: the history button. Not left to the focus search: the Browse screen of the classic
            // skin takes that key to the cards.
            if (keyCode == getKeyToEnd() && mField.selectionEnd == mField.length()) {
                mHistoryButton.requestFocus()
                return@setOnKeyListener true
            }

            false
        }

        mResults.setOnKeyListener { _, keyCode, event ->
            // Where the list came from: the history from its button
            val above = if (mIsShowingHistory) mHistoryButton else mField

            // Back to the bar, the text kept
            if (keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_DOWN) {
                above.requestFocus()
                return@setOnKeyListener true
            }

            // Up from the first setting found: to the bar. The list keeps the key otherwise, and its next focus up isn't
            // followed in the Browse screen
            if (keyCode == KeyEvent.KEYCODE_DPAD_UP && mResults.selectedItemPosition <= 0) {
                if (event.action == KeyEvent.ACTION_DOWN) {
                    above.requestFocus()
                }

                return@setOnKeyListener true
            }

            false
        }

        mResults.setOnItemClickListener { _, _, position, _ ->
            if (mIsShowingHistory) {
                onHistoryClick(position)
            } else {
                open(mAdapter.getItem(position))
            }
        }

        mHistoryButton.setOnClickListener { showHistory() }
        mHistoryButton.setOnKeyListener { _, keyCode, event ->
            if (event.action != KeyEvent.ACTION_DOWN) {
                return@setOnKeyListener false
            }

            // Down to the texts searched, when there are any (the cards otherwise)
            if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN && mIsShowingHistory && mResults.visibility == View.VISIBLE) {
                mResults.requestFocus()
                mResults.setSelection(0)
                return@setOnKeyListener true
            }

            // Back closes the history: to the field
            if (keyCode == KeyEvent.KEYCODE_BACK && mIsShowingHistory) {
                mField.requestFocus()
                return@setOnKeyListener true
            }

            // Back to the field: the Browse screen of the classic skin takes that key to its sidebar
            if (keyCode == getKeyToStart()) {
                mField.requestFocus()
                return@setOnKeyListener true
            }

            false
        }
        // The row is marked only while the list has the focus: not while typing in the bar
        mResults.setSelector(android.R.color.transparent)
        mResults.setOnFocusChangeListener { _, hasFocus ->
            mResults.setSelector(
                if (hasFocus) R.drawable.settings_search_row_focused else android.R.color.transparent
            )
        }

        mRoot.viewTreeObserver.addOnPreDrawListener(mOnPreDraw)
        mRoot.viewTreeObserver.addOnGlobalFocusChangeListener(mOnFocusChange)

        // Attached again with text in the field: what it finds, in this bar's list
        if (mField.length() > 0) {
            search(mField.text.toString().trim())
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

        mAdapter.setEntries(found)
        mSearchedText = text
        // Typed in, or a text of the history picked
        showResults()
    }

    /**
     * The settings found in the list, where the history was
     */
    private fun showResults() {
        mIsShowingHistory = false

        if (mResults.adapter !== mAdapter) {
            mResults.adapter = mAdapter
        }

        mEmptyView.text =
            mContext.getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.find_setting_none, mSearchedText)
        fitList(mAdapter.count)
        updateResultsShown()
    }

    /**
     * The texts searched before in the list, the latest first, the focus on the first: the button's
     */
    private fun showHistory() {
        mIsShowingHistory = true
        mHistoryAdapter.setTexts(SettingsSearchHistory.instance(mContext).get())

        if (mResults.adapter !== mHistoryAdapter) {
            mResults.adapter = mHistoryAdapter
        }

        mEmptyView.setText(com.campsite1191.cove.smartyoutubetv2.common.R.string.settings_search_history_empty)
        fitList(mHistoryAdapter.count)
        updateResultsShown()

        if (mHistoryAdapter.count > 0) {
            mResults.requestFocus()
            mResults.setSelection(0)
        }
    }

    private fun onHistoryClick(position: Int) {
        if (mHistoryAdapter.isClearRow(position)) {
            SettingsSearchHistory.instance(mContext).clear()
            // The list goes: the focus stays with the button, which says there's none now
            mHistoryButton.requestFocus()
            showHistory()
            return
        }

        val text = mHistoryAdapter.getItem(position)

        if (text == null) {
            return
        }

        // Searched again, the latest now. As the keyboard's Search: to the settings found
        mField.setText(text)
        mField.setSelection(mField.length())
        addToHistory()

        if (mAdapter.count > 0) {
            mResults.requestFocus()
            mResults.setSelection(0)
        } else {
            mField.requestFocus()
        }
    }

    /**
     * Towards the end of the bar, where the history button is: right, left in a right-to-left language
     */
    private fun getKeyToEnd(): Int {
        return if (mContainer.layoutDirection == View.LAYOUT_DIRECTION_RTL) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
    }

    private fun getKeyToStart(): Int {
        return if (getKeyToEnd() == KeyEvent.KEYCODE_DPAD_RIGHT) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
    }

    private fun addToHistory() {
        SettingsSearchHistory.instance(mContext).add(mField.text.toString())
    }

    /**
     * Scrolls past a few rows, as high as its rows otherwise
     */
    private fun fitList(rows: Int) {
        val params = mResults.layoutParams
        params.height = if (rows > MAX_ROWS_SHOWN) {
            mContext.resources.getDimensionPixelSize(R.dimen.settings_search_results_height)
        } else {
            ViewGroup.LayoutParams.WRAP_CONTENT
        }
        mResults.layoutParams = params
    }

    /**
     * Listed on the first search, then kept while the focus stays in the bar and the list (see SettingsCatalog.get)
     */
    private fun getCatalog(): SettingsCatalog? {
        if (mIsStale) {
            SettingsCatalog.clearCache()
            mIsStale = false
        }

        try {
            mCatalog = SettingsCatalog.get(mContext)
        } catch (e: RuntimeException) {
            Log.e(TAG, "Can't list the settings: $e")
            mCatalog = null
        }

        return mCatalog
    }

    private fun open(entry: SettingEntry?) {
        if (entry == null) {
            return
        }

        mRunWithPassword.accept {
            addToHistory()

            if (!SettingsCatalog.open(mContext, entry)) {
                // The settings changed since they were listed
                mIsStale = true
                MessageHelpers.showMessage(
                    mContext,
                    com.campsite1191.cove.smartyoutubetv2.common.R.string.find_setting_gone
                )
                search(mField.text.toString().trim())
            }
        }
    }

    private fun onFocusChange(oldFocus: View?, newFocus: View?) {
        if (newFocus !== mField && newFocus !== mResults && newFocus !== mHistoryButton) {
            mIsStale = true
        }

        // Out of the history (its button and its list): the settings found are back in the list
        if (mIsShowingHistory && newFocus !== mResults && newFocus !== mHistoryButton) {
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
        val focused = mRoot.findFocus()
        val isShown: Boolean
        val rows: Int

        if (mIsShowingHistory) {
            isShown = focused === mHistoryButton || focused === mResults
            rows = mHistoryAdapter.count
        } else {
            isShown = mField.length() > 0 && (focused === mField || focused === mResults)
            rows = mAdapter.count
        }

        mResults.visibility = if (isShown && rows > 0) View.VISIBLE else View.GONE
        mEmptyView.visibility = if (isShown && rows == 0) View.VISIBLE else View.GONE
    }

    /**
     * The bar a gap under the title's text, starting where the text starts (its end in a right-to-left language): the title
     * moves and changes (see SettingsCardsLayout)
     */
    private fun alignWithTitle() {
        val titleLayout = mTitleView.layout

        if (titleLayout == null || titleLayout.lineCount == 0) {
            return
        }

        val translationY =
            (mTitleView.bottom - mTitleView.paddingBottom + mTitleGap - mContainer.top).toFloat()

        if (mContainer.translationY != translationY) {
            mContainer.translationY = translationY
        }

        // Where the text is drawn in the title: after its padding, at the start of the line in its language
        var textLeft = Float.MAX_VALUE
        var textRight = 0f

        for (i in 0 until titleLayout.lineCount) {
            textLeft = minOf(textLeft, titleLayout.getLineLeft(i))
            textRight = maxOf(textRight, titleLayout.getLineRight(i))
        }

        val titleLeft = mTitleView.left + mTitleView.compoundPaddingLeft - mTitleView.scrollX
        val isRtl = mContainer.layoutDirection == View.LAYOUT_DIRECTION_RTL
        val left = if (isRtl) Math.round(titleLeft + textRight) - mContainer.width else Math.round(titleLeft + textLeft)
        val translationX = (left - mContainer.left).toFloat()

        if (mContainer.translationX != translationX) {
            mContainer.translationX = translationX
        }
    }

    private fun hideKeyboard() {
        val manager = mContext.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager

        if (manager != null) {
            manager.hideSoftInputFromWindow(mField.windowToken, 0)
        }
    }

    /**
     * The texts searched before, the latest first, and the row that clears them last
     */
    private class HistoryAdapter(context: Context) : ArrayAdapter<String>(context, 0, ArrayList<String>()) {
        private val mInflater: LayoutInflater = LayoutInflater.from(context)
        private var mHasClearRow = false

        fun setTexts(texts: List<String>) {
            setNotifyOnChange(false)
            clear()
            addAll(texts)
            mHasClearRow = texts.isNotEmpty()

            if (mHasClearRow) {
                add(context.getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.clear_search_history))
            }

            notifyDataSetChanged()
        }

        fun isClearRow(position: Int): Boolean {
            return mHasClearRow && position == count - 1
        }

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view = convertView ?: mInflater.inflate(R.layout.settings_search_row, parent, false)
            view.findViewById<TextView>(R.id.settings_search_row_title).text = getItem(position)
            view.findViewById<View>(R.id.settings_search_row_where).visibility = View.GONE

            return view
        }
    }

    /**
     * The settings found: the name, and where it is
     */
    private class ResultsAdapter(context: Context) : ArrayAdapter<SettingEntry>(context, 0, ArrayList<SettingEntry>()) {
        private val mInflater: LayoutInflater = LayoutInflater.from(context)

        fun setEntries(entries: List<SettingEntry>) {
            setNotifyOnChange(false)
            clear()
            addAll(entries)
            notifyDataSetChanged()
        }

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view = convertView ?: mInflater.inflate(R.layout.settings_search_row, parent, false)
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
         * room for the bar under it (see SettingsCardsLayout, modern_settings_list_top_under_search).
         * @param runWithPassword runs a setting opened from the search, as a card
         */
        @JvmStatic
        fun attach(root: View, titleView: TextView, runWithPassword: Consumer<Runnable>): SettingsSearchBar {
            val bar = SettingsSearchBar(root, titleView, runWithPassword)
            bar.setup()
            // Before the first search
            SettingsCatalog.prefetch(bar.mContext)

            return bar
        }
    }
}
