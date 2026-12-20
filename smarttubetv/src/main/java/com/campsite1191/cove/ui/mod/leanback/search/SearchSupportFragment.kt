package com.campsite1191.cove.ui.mod.leanback.search

import android.content.Intent
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.Handler
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.CompletionInfo
import android.widget.FrameLayout
import androidx.fragment.app.Fragment
import androidx.leanback.R
import androidx.leanback.app.BrowseSupportFragment
import androidx.leanback.app.RowsSupportFragment
import androidx.leanback.widget.ObjectAdapter
import androidx.leanback.widget.ObjectAdapter.DataObserver
import androidx.leanback.widget.OnItemViewClickedListener
import androidx.leanback.widget.OnItemViewSelectedListener
import androidx.leanback.widget.Presenter
import androidx.leanback.widget.Row
import androidx.leanback.widget.RowPresenter
import androidx.leanback.widget.SearchBar
import androidx.leanback.widget.SearchEditText
import androidx.leanback.widget.SearchOrbView
import androidx.leanback.widget.SpeechOrbView
import androidx.leanback.widget.SpeechRecognitionCallback
import androidx.leanback.widget.VerticalGridView
import com.campsite1191.cove.BuildConfig
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.sharedutils.helpers.KeyHelpers
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.SearchPresenter
import com.campsite1191.cove.smartyoutubetv2.common.utils.MicPermission
import com.campsite1191.cove.smartyoutubetv2.common.utils.TypingCorrection

/**
 * A fragment to handle searches. An application will supply an implementation
 * of the [SearchResultProvider] interface to handle the search and return
 * an [ObjectAdapter] containing the results. The results are rendered
 * into a [RowsSupportFragment], in the same way that they are in a
 * [BrowseSupportFragment].
 *
 * A SpeechRecognizer object will be created for which your application will need to declare
 * android.permission.RECORD_AUDIO in AndroidManifest file. If app's target version is >= 23 and
 * the device version is >= 23, a permission dialog will show each time speech recognition needs it (see MicPermission).
 * [setSpeechRecognitionCallback] is deprecated.
 *
 * Speech recognition is automatically started when fragment is created, but
 * not when fragment is restored from an instance state.  Activity may manually
 * call [startRecognition], typically in onNewIntent().
 */
open class SearchSupportFragment : Fragment() {
    /**
     * Search API to be provided by the application.
     *
     * The query methods come from the Java [android.widget.SearchView.OnQueryTextListener], with
     * the same names and signatures Leanback had them as plain Java methods: its subclasses
     * override them with both nullable and non-null query strings (see SearchTagsFragmentBase and
     * SearchTagsFragment), which only Java's platform types allow.
     */
    interface SearchResultProvider : android.widget.SearchView.OnQueryTextListener {
        /**
         * Method invoked some time prior to the first call to onQueryTextChange to retrieve
         * an ObjectAdapter that will contain the results to future updates of the search query.
         *
         * As results are retrieved, the application should use the data set notification methods
         * on the ObjectAdapter to instruct the SearchSupportFragment to update the results.
         *
         * @return ObjectAdapter The result object adapter.
         */
        fun getResultsAdapter(): ObjectAdapter?
    }

    private val mHandler = Handler()

    private val mResultsChangedCallback = Runnable {
        if (DEBUG) Log.v(TAG, "results changed, new size " + mResultAdapter?.size())
        val rowsSupportFragment = mRowsSupportFragment
        val resultAdapter = mResultAdapter
        if (rowsSupportFragment != null && rowsSupportFragment.adapter !== resultAdapter) {
            if (!(rowsSupportFragment.adapter == null && resultAdapter?.size() == 0)) {
                rowsSupportFragment.adapter = resultAdapter
                rowsSupportFragment.setSelectedPosition(0)
            }
        }
        updateSearchBarVisibility()
        mStatus = mStatus or RESULTS_CHANGED
        if ((mStatus and QUERY_COMPLETE) != 0) {
            updateFocus()
        }
        updateSearchBarNextFocusId()
    }

    private val mAdapterObserver: DataObserver = object : DataObserver() {
        override fun onChanged() {
            // onChanged() may be called multiple times e.g. the provider add
            // rows to ArrayObjectAdapter one by one.
            mHandler.removeCallbacks(mResultsChangedCallback)
            mHandler.post(mResultsChangedCallback)
        }
    }

    /**
     * Runs when a new provider is set AND when the fragment view is created.
     */
    private val mSetSearchResultProvider = Runnable {
        val rowsSupportFragment = mRowsSupportFragment
        if (rowsSupportFragment == null) {
            // We'll retry once we have a rows fragment
            return@Runnable
        }
        // Retrieve the result adapter
        val provider = mProvider ?: return@Runnable
        val adapter = provider.getResultsAdapter()
        if (DEBUG) Log.v(TAG, "Got results adapter $adapter")
        if (adapter !== mResultAdapter) {
            val firstTime = mResultAdapter == null
            releaseAdapter()
            mResultAdapter = adapter
            if (adapter != null) {
                adapter.registerObserver(mAdapterObserver)
            }
            if (DEBUG) {
                Log.v(TAG, "mResultAdapter $adapter size " + (adapter?.size() ?: 0))
            }
            // delay the first time to avoid setting a empty result adapter
            // until we got first onChange() from the provider
            if (!(firstTime && (adapter == null || adapter.size() == 0))) {
                rowsSupportFragment.adapter = adapter
            }
            executePendingQuery()
        }
        updateSearchBarNextFocusId()

        if (DEBUG) {
            Log.v(
                TAG, "mAutoStartRecognition $mAutoStartRecognition" +
                    " mResultAdapter $mResultAdapter" +
                    " adapter " + rowsSupportFragment.adapter
            )
        }
        if (mAutoStartRecognition) {
            mHandler.removeCallbacks(mStartRecognitionRunnable)
            mHandler.postDelayed(mStartRecognitionRunnable, SPEECH_RECOGNITION_DELAY_MS)
        } else {
            updateFocus()
        }
    }

    private val mStartRecognitionRunnable = Runnable {
        mAutoStartRecognition = false
        startRecognitionInt()
    }

    private var mRowsSupportFragment: RowsSupportFragment? = null
    private var mSearchBar: SearchBar? = null
    private var mSearchTextEditor: SearchEditText? = null
    private var mSpeechOrbView: SpeechOrbView? = null
    private var mProvider: SearchResultProvider? = null
    private var mPendingQuery: String? = null
    private var mSearchOrbView: SearchOrbView? = null
    private var mSearchSettingsOrbView: SearchOrbView? = null

    private var mOnItemViewSelectedListener: OnItemViewSelectedListener? = null
    private var mOnItemViewClickedListener: OnItemViewClickedListener? = null
    private var mResultAdapter: ObjectAdapter? = null
    private var mSpeechRecognitionCallback: SpeechRecognitionCallback? = null

    private var mTitle: String? = null
    private var mBadgeDrawable: Drawable? = null
    private var mExternalQuery: ExternalQuery? = null
    private var mIsKeyboardAutoShowEnabled = false
    private var mIsKeyboardFixEnabled = false
    private var mIsTypingCorrectionDisabled = false

    private var mSpeechRecognizer: SpeechRecognizer? = null

    private var mStatus = 0
    private var mAutoStartRecognition = false // MOD: don't start search immediately

    private var mPendingStartRecognition = false

    // MOD: asked each time it's missing ("Ask every time" gives it for one visit), listening once it's given (see MicPermission)
    private var mPermissionListener: SearchBar.SearchBarPermissionListener =
        object : SearchBar.SearchBarPermissionListener {
            override fun requestAudioPermission() {
                val activity = activity
                if (activity != null) {
                    MicPermission.run(activity) {
                        if (isAdded) {
                            startRecognition()
                        }
                    }
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        if (mAutoStartRecognition) {
            mAutoStartRecognition = savedInstanceState == null
        }
        super.onCreate(savedInstanceState)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val root = inflater.inflate(R.layout.lb_search_fragment, container, false)

        val searchFrame = root.findViewById<FrameLayout>(R.id.lb_search_frame)
        val searchBar = searchFrame.findViewById<SearchBar>(R.id.lb_search_bar)
        mSearchBar = searchBar
        searchBar.setOnFocusChangeListener { _, _ ->
            Log.d(TAG, "search bar focused")
        }
        searchBar.setSearchBarListener(object : SearchBar.SearchBarListener {
            override fun onSearchQueryChange(query: String) {
                if (DEBUG) {
                    Log.v(
                        TAG, "onSearchQueryChange $query " +
                            (if (mProvider == null) "(null)" else mProvider.toString())
                    )
                }
                if (mProvider != null) {
                    retrieveResults(query)
                } else {
                    mPendingQuery = query
                }
            }

            override fun onSearchQuerySubmit(query: String) {
                if (DEBUG) Log.v(TAG, "onSearchQuerySubmit $query")
                submitQuery(query)
            }

            override fun onKeyboardDismiss(query: String) {
                if (DEBUG) Log.v(TAG, "onKeyboardDismiss $query")
                // MOD: don't focus on results row after hiding keyboard
                //queryComplete();
            }
        })
        searchBar.setSpeechRecognitionCallback(mSpeechRecognitionCallback)
        searchBar.setPermissionListener(mPermissionListener)
        applyExternalQuery()

        // MOD: inner search bar views for improved focus handling

        val searchTextEditor = searchBar.findViewById<SearchEditText>(R.id.lb_search_text_editor)
        mSearchTextEditor = searchTextEditor
        searchTextEditor.setSelectAllOnFocus(true) // Select all on focus (easy clear previous search)
        searchTextEditor.setOnFocusChangeListener { v, focused ->
            Log.d(TAG, "on search field focused")

            // User clicked on tag and tries to edit search query
            if (focused && !TextUtils.isEmpty(getSearchBarText())) {
                SearchPresenter.instance(v.context).disposeActions()
            }

            if (mIsKeyboardAutoShowEnabled && focused) {
                Helpers.showKeyboardAlt(v.context, v)
            }
        }
        searchTextEditor.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {
                // NOP
            }

            override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {
                // NOP
            }

            override fun afterTextChanged(s: Editable) {
                // NOP
            }
        })
        if (mIsKeyboardFixEnabled) {
            KeyHelpers.fixEnterKey(searchTextEditor)
        }
        if (mIsTypingCorrectionDisabled) {
            TypingCorrection.turnOff(searchTextEditor)
        }
        // BUGFIX: focus lost with keyboard???
        //mSearchTextEditor.setOnKeyboardDismissListener(this::focusOnSearchField);

        // MOD: commit search button
        val searchOrbView =
            searchBar.findViewById<SearchOrbView>(com.campsite1191.cove.R.id.lb_search_bar_search_orb)
        mSearchOrbView = searchOrbView
        searchOrbView.setOnFocusChangeListener { v, focused ->
            if (focused) {
                Helpers.hideKeyboard(context, v)
            }
        }
        searchOrbView.setOnOrbClickedListener { submitQuery(getSearchBarText()) }

        // MOD: search settings button
        val searchSettingsOrbView =
            searchBar.findViewById<SearchOrbView>(com.campsite1191.cove.R.id.search_settings_orb)
        mSearchSettingsOrbView = searchSettingsOrbView
        searchSettingsOrbView.setOnFocusChangeListener { v, focused ->
            if (focused) {
                Helpers.hideKeyboard(context, v)
            }
        }
        searchSettingsOrbView.setOnOrbClickedListener { onSearchSettingsClicked() }

        val speechOrbView = searchBar.findViewById<SpeechOrbView>(R.id.lb_search_bar_speech_orb)
        mSpeechOrbView = speechOrbView
        val previousListener = speechOrbView.onFocusChangeListener
        speechOrbView.setOnFocusChangeListener { v, focused ->
            if (!focused) {
                stopSpeechService()
            }

            // Fix: Enable edit field dynamic style: white/grey, listening/non listening
            previousListener?.onFocusChange(v, focused)
        }

        // End MOD

        readArguments(arguments)
        mBadgeDrawable?.let { setBadgeDrawable(it) }
        mTitle?.let { setTitle(it) }

        // Inject the RowsSupportFragment in the results container
        if (childFragmentManager.findFragmentById(R.id.lb_results_frame) == null) {
            val rowsSupportFragment = RowsSupportFragment()
            mRowsSupportFragment = rowsSupportFragment
            childFragmentManager.beginTransaction()
                .replace(R.id.lb_results_frame, rowsSupportFragment).commitAllowingStateLoss()
        } else {
            mRowsSupportFragment = childFragmentManager
                .findFragmentById(R.id.lb_results_frame) as RowsSupportFragment
        }
        mRowsSupportFragment!!.setOnItemViewSelectedListener(object : OnItemViewSelectedListener {
            override fun onItemSelected(
                itemViewHolder: Presenter.ViewHolder?,
                item: Any?,
                rowViewHolder: RowPresenter.ViewHolder?,
                row: Row?
            ) {
                if (DEBUG) {
                    val position = mRowsSupportFragment!!.selectedPosition
                    Log.v(TAG, "onItemSelected $position")
                }
                updateSearchBarVisibility()
                mOnItemViewSelectedListener?.onItemSelected(itemViewHolder, item, rowViewHolder, row)
            }
        })
        mRowsSupportFragment!!.setOnItemViewClickedListener(mOnItemViewClickedListener)
        mRowsSupportFragment!!.setExpand(true)
        if (mProvider != null) {
            onSetSearchResultProvider()
        }
        return root
    }

    private fun resultsAvailable() {
        if ((mStatus and QUERY_COMPLETE) != 0) {
            focusOnResults()
        }
        updateSearchBarNextFocusId()
    }

    override fun onStart() {
        super.onStart()

        val list: VerticalGridView = mRowsSupportFragment!!.verticalGridView!!
        val containerListAlignTop =
            resources.getDimensionPixelSize(R.dimen.lb_search_browse_rows_align_top)
        list.setItemAlignmentOffset(0)
        list.setItemAlignmentOffsetPercent(VerticalGridView.ITEM_ALIGN_OFFSET_PERCENT_DISABLED)
        list.setWindowAlignmentOffset(containerListAlignTop)
        list.setWindowAlignmentOffsetPercent(VerticalGridView.WINDOW_ALIGN_OFFSET_PERCENT_DISABLED)
        list.setWindowAlignment(VerticalGridView.WINDOW_ALIGN_NO_EDGE)
        // VerticalGridView should not be focusable (see b/26894680 for details).
        list.setFocusable(false)
        list.setFocusableInTouchMode(false)
        // MOD: disable scroll
        //list.setFocusScrollStrategy(VerticalGridView.FOCUS_SCROLL_ITEM);
    }

    override fun onResume() {
        super.onResume()
        if (mSpeechRecognitionCallback == null && mSpeechRecognizer == null) {
            val speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
            mSpeechRecognizer = speechRecognizer
            mSearchBar!!.setSpeechRecognizer(speechRecognizer)
        }
        if (mPendingStartRecognition) {
            mPendingStartRecognition = false
            // MOD: remove focus from other fields when doing voice search
            mSpeechOrbView!!.requestFocus()
            startRecognitionInt()
        } else {
            // Ensure search bar state consistency when using external recognizer
            mSearchBar!!.stopRecognition()
        }
    }

    override fun onPause() {
        releaseRecognizer()
        super.onPause()
    }

    override fun onDestroy() {
        releaseAdapter()
        super.onDestroy()
    }

    /**
     * Returns RowsSupportFragment that shows result rows. RowsSupportFragment is initialized after
     * SearchSupportFragment.onCreateView().
     *
     * @return RowsSupportFragment that shows result rows.
     */
    fun getRowsSupportFragment(): RowsSupportFragment? {
        return mRowsSupportFragment
    }

    /**
     * NOTE: fix Service not registered: android.speech.SpeechRecognizer$Connection
     * Leanback version 1.0.0
     */
    private fun releaseRecognizer() {
        try {
            if (mSpeechRecognizer != null) {
                mSearchBar!!.setSpeechRecognizer(null)
                mSpeechRecognizer!!.destroy()
                mSpeechRecognizer = null
            }
        } catch (e: IllegalArgumentException) {
            e.printStackTrace()
            Log.e(TAG, e.message ?: e.toString())
        }
    }

    /**
     * NOTE: Activity should be resumed in order to recognize the voice
     * Because SpeechRecognizer added to SearchBar after resume. See: [SearchSupportFragment.onResume]
     * Starts speech recognition.  Typical use case is that
     * activity receives onNewIntent() call when user clicks a MIC button.
     * Note that SearchSupportFragment automatically starts speech recognition
     * at first time created, there is no need to call startRecognition()
     * when fragment is created.
     */
    fun startRecognition() {
        if (isResumed) {
            startRecognitionInt()
        } else {
            mPendingStartRecognition = true
        }
    }

    private fun startRecognitionInt() {
        try {
            mSearchBar!!.startRecognition()
        } catch (e: SecurityException) {
            // Not allowed to bind to service Intent
            e.printStackTrace()
        }
    }

    /**
     * Sets the search provider that is responsible for returning results for the
     * search query.
     */
    fun setSearchResultProvider(searchResultProvider: SearchResultProvider?) {
        if (mProvider !== searchResultProvider) {
            mProvider = searchResultProvider
            onSetSearchResultProvider()
        }
    }

    /**
     * Sets an item selection listener for the results.
     *
     * @param listener The item selection listener to be invoked when an item in
     * the search results is selected.
     */
    fun setOnItemViewSelectedListener(listener: OnItemViewSelectedListener?) {
        mOnItemViewSelectedListener = listener
    }

    /**
     * Sets an item clicked listener for the results.
     *
     * @param listener The item clicked listener to be invoked when an item in
     * the search results is clicked.
     */
    fun setOnItemViewClickedListener(listener: OnItemViewClickedListener?) {
        if (listener !== mOnItemViewClickedListener) {
            mOnItemViewClickedListener = listener
            mRowsSupportFragment?.setOnItemViewClickedListener(mOnItemViewClickedListener)
        }
    }

    /**
     * Sets the title string to be be shown in an empty search bar. The title
     * may be placed in a call-to-action, such as "Search <i>title</i>" or
     * "Speak to search <i>title</i>".
     */
    fun setTitle(title: String?) {
        mTitle = title
        mSearchBar?.setTitle(title)
    }

    /**
     * Returns the title set in the search bar.
     */
    fun getTitle(): String? {
        return mSearchBar?.title
    }

    /**
     * Sets the badge drawable that will be shown inside the search bar next to
     * the title.
     */
    fun setBadgeDrawable(drawable: Drawable?) {
        mBadgeDrawable = drawable
        mSearchBar?.setBadgeDrawable(drawable)
    }

    /**
     * Returns the badge drawable in the search bar.
     */
    fun getBadgeDrawable(): Drawable? {
        return mSearchBar?.badgeDrawable
    }

    /**
     * Sets background color of not-listening state search orb.
     *
     * @param colors SearchOrbView.Colors.
     */
    fun setSearchAffordanceColors(colors: SearchOrbView.Colors?) {
        mSearchBar?.setSearchAffordanceColors(colors)
    }

    /**
     * Sets background color of listening state search orb.
     *
     * @param colors SearchOrbView.Colors.
     */
    fun setSearchAffordanceColorsInListening(colors: SearchOrbView.Colors?) {
        mSearchBar?.setSearchAffordanceColorsInListening(colors)
    }

    /**
     * Displays the completions shown by the IME. An application may provide
     * a list of query completions that the system will show in the IME.
     *
     * @param completions A list of completions to show in the IME. Setting to
     * null or empty will clear the list.
     */
    fun displayCompletions(completions: List<String>?) {
        mSearchBar!!.displayCompletions(completions)
    }

    /**
     * Displays the completions shown by the IME. An application may provide
     * a list of query completions that the system will show in the IME.
     *
     * @param completions A list of completions to show in the IME. Setting to
     * null or empty will clear the list.
     */
    fun displayCompletions(completions: Array<CompletionInfo>?) {
        mSearchBar!!.displayCompletions(completions)
    }

    /**
     * Sets this callback to have the fragment pass speech recognition requests
     * to the activity rather than using a SpeechRecognizer object.
     */
    @Deprecated("Launching voice recognition activity is no longer supported. App should declare android.permission.RECORD_AUDIO in AndroidManifest file.")
    fun setSpeechRecognitionCallback(callback: SpeechRecognitionCallback?) {
        mSpeechRecognitionCallback = callback
        mSearchBar?.setSpeechRecognitionCallback(callback)
        if (callback != null) {
            releaseRecognizer()
        }
    }

    /**
     * Sets the text of the search query and optionally submits the query. Either
     * [SearchResultProvider.onQueryTextChange] or
     * [SearchResultProvider.onQueryTextSubmit] will be
     * called on the provider if it is set.
     *
     * @param query The search query to set.
     * @param submit Whether to submit the query.
     */
    fun setSearchQuery(query: String?, submit: Boolean) {
        if (DEBUG) Log.v(TAG, "setSearchQuery $query submit $submit")
        if (query == null) {
            return
        }
        mExternalQuery = ExternalQuery(query, submit)
        applyExternalQuery()
        if (mAutoStartRecognition) {
            mAutoStartRecognition = false
            mHandler.removeCallbacks(mStartRecognitionRunnable)
        }
    }

    /**
     * Sets the text of the search query based on the [RecognizerIntent.EXTRA_RESULTS] in
     * the given intent, and optionally submit the query.  If more than one result is present
     * in the results list, the first will be used.
     *
     * @param intent Intent received from a speech recognition service.
     * @param submit Whether to submit the query.
     */
    fun setSearchQuery(intent: Intent?, submit: Boolean) {
        val matches = intent?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        if (!matches.isNullOrEmpty()) {
            setSearchQuery(matches[0], submit)
        }
    }

    /**
     * Returns an intent that can be used to request speech recognition.
     * Built from the base [RecognizerIntent.ACTION_RECOGNIZE_SPEECH] plus
     * extras:
     *
     *  * [RecognizerIntent.EXTRA_LANGUAGE_MODEL] set to [RecognizerIntent.LANGUAGE_MODEL_FREE_FORM]
     *  * [RecognizerIntent.EXTRA_PARTIAL_RESULTS] set to true
     *  * [RecognizerIntent.EXTRA_PROMPT] set to the search bar hint text
     *
     * For handling the intent returned from the service, see
     * [setSearchQuery].
     */
    fun getRecognizerIntent(): Intent {
        val recognizerIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        recognizerIntent.putExtra(
            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
        )
        recognizerIntent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        val searchBar = mSearchBar
        if (searchBar != null && searchBar.hint != null) {
            recognizerIntent.putExtra(RecognizerIntent.EXTRA_PROMPT, searchBar.hint)
        }
        recognizerIntent.putExtra(EXTRA_LEANBACK_BADGE_PRESENT, mBadgeDrawable != null)
        return recognizerIntent
    }

    open fun onSearchSettingsClicked() {
        // NOP
    }

    fun focusOnSearchField() {
        mSearchTextEditor!!.requestFocus() // MOD: focus on search field
    }

    protected fun getSearchBarText(): String {
        return mSearchTextEditor!!.text.toString()
    }

    /**
     * Select rows container after query submit
     * May helps with "hide kbd on back properly"
     */
    protected open fun focusOnResults() {
        val rowsSupportFragment = mRowsSupportFragment
        val verticalGridView = rowsSupportFragment?.verticalGridView
        val resultAdapter = mResultAdapter
        if (rowsSupportFragment == null || verticalGridView == null || resultAdapter == null || resultAdapter.size() == 0) {
            return
        }

        // MOD: hide kbd on back properly
        if (verticalGridView.requestFocus()) {
            mStatus = mStatus and RESULTS_CHANGED.inv()
        }
    }

    protected fun selectAllText() {
        mSearchTextEditor?.selectAll()
    }

    protected fun setKeyboardAutoShowEnabled(enable: Boolean) {
        // Show/Hide kbd on activity first launch
        activity?.window?.setSoftInputMode(
            if (enable) WindowManager.LayoutParams.SOFT_INPUT_STATE_UNSPECIFIED
            else WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN
        )
        mIsKeyboardAutoShowEnabled = enable
    }

    protected fun setKeyboardFixEnabled(enable: Boolean) {
        mIsKeyboardFixEnabled = enable
    }

    protected fun setTypingCorrectionDisabled(disable: Boolean) {
        mIsTypingCorrectionDisabled = disable
    }

    protected fun showListening() {
        mSpeechOrbView?.showListening()
    }

    protected fun showNotListening() {
        mSpeechOrbView?.showNotListening()

        //if (mSearchTextEditor != null) {
        //    // Hide "Speak to search" when not listening
        //    mSearchTextEditor.setHint("");
        //}
    }

    private fun onSetSearchResultProvider() {
        mHandler.removeCallbacks(mSetSearchResultProvider)
        mHandler.post(mSetSearchResultProvider)
    }

    private fun retrieveResults(searchQuery: String) {
        if (DEBUG) Log.v(TAG, "retrieveResults $searchQuery")
        if (mProvider!!.onQueryTextChange(searchQuery)) {
            mStatus = mStatus and QUERY_COMPLETE.inv()
        }
    }

    protected open fun submitQuery(query: String?) {
        if (query == null) {
            return
        }

        queryComplete()
        mProvider?.onQueryTextSubmit(query)
    }

    private fun queryComplete() {
        if (DEBUG) Log.v(TAG, "queryComplete")
        mStatus = mStatus or QUERY_COMPLETE
        focusOnResults()
    }

    private fun updateSearchBarVisibility() {
        val position = mRowsSupportFragment?.selectedPosition ?: -1
        try {
            val resultAdapter = mResultAdapter
            mSearchBar!!.visibility =
                if (position <= 0 || resultAdapter == null || resultAdapter.size() == 0) View.VISIBLE
                else View.GONE
        } catch (e: NullPointerException) {
            // Fatal Exception: java.lang.NullPointerException
            // Attempt to invoke interface method 'void android.view.autofill.IAutoFillManager.addClient(android.view.autofill
            // .IAutoFillManagerClient, android.content.ComponentName, int, com.android.internal.os.IResultReceiver)' on a null object reference
            e.printStackTrace()
        }
    }

    private fun updateSearchBarNextFocusId() {
        val searchBar = mSearchBar ?: return
        val resultAdapter = mResultAdapter ?: return
        val verticalGridView = mRowsSupportFragment?.verticalGridView
        val viewId = if (resultAdapter.size() == 0 || verticalGridView == null) 0 else verticalGridView.id

        searchBar.setNextFocusDownId(viewId)
    }

    private fun updateFocus() {
        val resultAdapter = mResultAdapter
        val rowsSupportFragment = mRowsSupportFragment
        if (resultAdapter != null && resultAdapter.size() > 0 &&
            rowsSupportFragment != null && rowsSupportFragment.adapter === resultAdapter
        ) {
            focusOnResults()
        } else {
            // MOD: Comment to fix moving focus to voice button when activity started
            //mSearchBar.requestFocus();
        }
    }

    private fun releaseAdapter() {
        val resultAdapter = mResultAdapter
        if (resultAdapter != null) {
            resultAdapter.unregisterObserver(mAdapterObserver)
            mResultAdapter = null
        }
    }

    private fun executePendingQuery() {
        val pendingQuery = mPendingQuery
        if (pendingQuery != null && mResultAdapter != null) {
            mPendingQuery = null
            retrieveResults(pendingQuery)
        }
    }

    private fun applyExternalQuery() {
        val externalQuery = mExternalQuery ?: return
        val searchBar = mSearchBar ?: return
        searchBar.setSearchQuery(externalQuery.mQuery)
        if (externalQuery.mSubmit) {
            submitQuery(externalQuery.mQuery)
        }
        mExternalQuery = null
    }

    private fun readArguments(args: Bundle?) {
        if (null == args) {
            return
        }
        if (args.containsKey(ARG_QUERY)) {
            setSearchQuery(args.getString(ARG_QUERY))
        }

        if (args.containsKey(ARG_TITLE)) {
            setTitle(args.getString(ARG_TITLE))
        }
    }

    private fun setSearchQuery(query: String?) {
        mSearchBar!!.setSearchQuery(query)
    }

    protected open fun stopSpeechService() {
        // NOP
    }

    private class ExternalQuery(var mQuery: String?, var mSubmit: Boolean)

    companion object {
        private val TAG = SearchSupportFragment::class.java.simpleName
        private val DEBUG = BuildConfig.DEBUG

        private const val EXTRA_LEANBACK_BADGE_PRESENT = "LEANBACK_BADGE_PRESENT"
        private val ARG_PREFIX = SearchSupportFragment::class.java.canonicalName
        private val ARG_QUERY = "$ARG_PREFIX.query"
        private val ARG_TITLE = "$ARG_PREFIX.title"

        private const val SPEECH_RECOGNITION_DELAY_MS = 300L

        private const val RESULTS_CHANGED = 0x1
        private const val QUERY_COMPLETE = 0x2

        /**
         * @param args Bundle to use for the arguments, if null a new Bundle will be created.
         */
        @JvmStatic
        fun createArgs(args: Bundle?, query: String?): Bundle {
            return createArgs(args, query, null)
        }

        @JvmStatic
        fun createArgs(args: Bundle?, query: String?, title: String?): Bundle {
            val bundle = args ?: Bundle()
            bundle.putString(ARG_QUERY, query)
            bundle.putString(ARG_TITLE, title)
            return bundle
        }

        /**
         * Creates a search fragment with a given search query.
         *
         * You should only use this if you need to start the search fragment with a
         * pre-filled query.
         *
         * @param query The search query to begin with.
         * @return A new SearchSupportFragment.
         */
        @JvmStatic
        fun newInstance(query: String): SearchSupportFragment {
            val fragment = SearchSupportFragment()
            val args = createArgs(null, query)
            fragment.arguments = args
            return fragment
        }
    }
}
