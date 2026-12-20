package com.liskovsoft.smartyoutubetv2.tv.ui.search.tags.vineyard

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.leanback.app.RowsSupportFragment
import androidx.leanback.widget.ArrayObjectAdapter
import androidx.leanback.widget.HeaderItem
import androidx.leanback.widget.ListRow
import androidx.leanback.widget.ObjectAdapter
import androidx.leanback.widget.RowPresenter.ViewHolder
import androidx.leanback.widget.SpeechRecognitionCallback
import com.liskovsoft.sharedutils.helpers.MessageHelpers
import com.liskovsoft.sharedutils.helpers.PermissionHelpers
import com.liskovsoft.smartyoutubetv2.common.app.models.search.SearchTagsProvider
import com.liskovsoft.smartyoutubetv2.common.app.models.search.vineyard.Tag
import com.liskovsoft.smartyoutubetv2.common.app.views.SearchView
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData
import com.liskovsoft.smartyoutubetv2.common.prefs.SearchData
import com.liskovsoft.smartyoutubetv2.common.utils.MicPermission
import com.liskovsoft.smartyoutubetv2.tv.adapter.vineyard.PaginationAdapter
import com.liskovsoft.smartyoutubetv2.tv.adapter.vineyard.TagAdapter
import com.liskovsoft.smartyoutubetv2.tv.presenter.CardHold
import com.liskovsoft.smartyoutubetv2.tv.presenter.CustomListRowPresenter
import com.liskovsoft.smartyoutubetv2.tv.presenter.base.OnItemLongPressedListener
import com.liskovsoft.smartyoutubetv2.tv.presenter.vineyard.TagPresenter
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.misc.ProgressBarManager
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.search.SearchSupportFragment
import net.gotev.speech.GoogleVoiceTypingDisabledException
import net.gotev.speech.Speech
import net.gotev.speech.SpeechDelegate
import net.gotev.speech.SpeechRecognitionNotAvailable
import net.gotev.speech.SpeechUtil
import java.util.ArrayList

abstract class SearchTagsFragmentBase : SearchSupportFragment(),
    SearchSupportFragment.SearchResultProvider, SearchView {
    private companion object {
        private val TAG = SearchTagsFragmentBase::class.java.simpleName
        private const val REQUEST_SPEECH = 0x00000010
    }

    private lateinit var searchTagsAdapter: TagAdapter
    //private ObjectAdapter mItemResultsAdapter;
    private lateinit var resultsAdapter: ArrayObjectAdapter // contains tags adapter and results adapter (see attachAdapter method)
    private lateinit var resultsPresenter: CustomListRowPresenter

    // Shared by the rows and their cards, so all bound together shows together
    private val imageHold = CardHold()
    private lateinit var tagsPresenter: TagPresenter

    private var stopping = false
    private var searchTagsProvider: SearchTagsProvider? = null
    private lateinit var progressBarManager: ProgressBarManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(null) // Real restore takes place in the presenter

        progressBarManager = ProgressBarManager()
        resultsPresenter = CustomListRowPresenter()
        resultsPresenter.enableImageHold(imageHold)
        resultsPresenter.enableChildRoundedCorners(getMainUIData().isUiTweakEnabled(MainUIData.UI_TWEAK_ROUNDED_CORNERS))
        resultsAdapter = ArrayObjectAdapter(resultsPresenter)
        tagsPresenter = TagPresenter()
        searchTagsAdapter = TagAdapter(requireContext(), tagsPresenter, "")
        setSearchResultProvider(this)
        setupListenersAndPermissions()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val root = super.onCreateView(inflater, container, savedInstanceState)!!

        progressBarManager.setRootView(root as ViewGroup)

        return root
    }

    override fun onStart() {
        super.onStart()
        stopping = false
    }

    override fun onStop() {
        super.onStop()
        stopping = true
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        when (requestCode) {
            REQUEST_SPEECH -> when (resultCode) {
                Activity.RESULT_OK -> setSearchQuery(data, true)
                Activity.RESULT_CANCELED -> Log.i(TAG, "Recognizer canceled")
            }
        }
    }

    /**
     * The hold of the rows, for the presenters of their cards (see VideoCardPresenter.enableImageHold)
     */
    protected fun getImageHold(): CardHold {
        return imageHold
    }

    override fun getResultsAdapter(): ObjectAdapter {
        return resultsAdapter
    }

    override fun showProgressBar(show: Boolean) {
        if (show) {
            progressBarManager.show()
        } else {
            progressBarManager.hide()
        }
    }

    protected abstract fun onItemViewSelected(item: Any?)

    protected abstract fun onItemViewClicked(item: Any?)

    protected fun setSearchTagsProvider(provider: SearchTagsProvider?) {
        searchTagsProvider = provider
    }

    protected fun setSearchTagsLongPressListener(listener: OnItemLongPressedListener?) {
        tagsPresenter.setOnItemViewLongPressedListener(listener)
    }

    fun isStopping(): Boolean {
        return stopping
    }

    fun hasResults(): Boolean {
        return resultsAdapter.size() > 0
    }

    @Suppress("DEPRECATION")
    private fun setupListenersAndPermissions() {
        setOnItemViewClickedListener { _, item, _, _ -> onItemViewClicked(item) }
        setOnItemViewSelectedListener { _, item, _, _ -> onItemViewSelected(item) }

        // All needed permissions acquired inside SearchBar component.
        // See: androidx.leanback.widget.SearchBar.startRecognition()
        //if (SpeechRecognizer.isRecognitionAvailable(getContext())) {
        //    PermissionHelpers.verifyMicPermissions(getContext());
        //}

        // NOTE: External recognizer makes voice search behave unexpectedly (broken by Google app updates).
        // You should avoid using it till there be a solution.

        when (getSearchData().getSpeechRecognizerType()) {
            SearchData.SPEECH_RECOGNIZER_SYSTEM -> {
                // Don't uncomment. Sometimes system recognizer works on lower api
                // Do nothing unless we have old api.
                // Internal recognizer needs API >= 23. See: androidx.leanback.widget.SearchBar.startRecognition()
                //if (Build.VERSION.SDK_INT < 23) {
                //    setSpeechRecognitionCallback(mDefaultCallback);
                //}
            }
            SearchData.SPEECH_RECOGNIZER_INTENT -> setSpeechRecognitionCallback(defaultCallback)
            SearchData.SPEECH_RECOGNIZER_GOTEV -> {
                Speech.init(context)
                setSpeechRecognitionCallback(gotevCallback)
            }
        }
    }

    override fun stopSpeechService() {
        // Note: Other services don't need to be stopped

        if (getSearchData().getSpeechRecognizerType() != SearchData.SPEECH_RECOGNIZER_GOTEV) {
            return
        }

        try {
            Speech.getInstance().stopListening()
        } catch (e: IllegalArgumentException) { // Speech service not registered/Android 4 (no such method)
            e.printStackTrace()
        } catch (e: NoSuchMethodError) { // Speech service not registered/Android 4 (no such method)
            e.printStackTrace()
        }
    }

    protected fun loadSearchTags(searchQuery: String?) {
        searchTaggedPosts(searchQuery)
    }

    private fun searchTaggedPosts(query: String?) {
        searchTagsAdapter.setTag(query)
        resultsAdapter.clear()
        searchTagsAdapter.clear()
        performTagSearch(searchTagsAdapter)
    }

    private fun performTagSearch(adapter: TagAdapter) {
        val provider = searchTagsProvider ?: return

        val query = adapter.getAdapterOptions().get(PaginationAdapter.KEY_TAG)
        provider.search(query) { results ->
            adapter.addAllItems(results)
            attachAdapter(0, adapter)
            // Same suggestions in the keyboard
            //displayCompletions(toCompletions(results));
        }
    }

    private fun toCompletions(results: List<Tag>?): List<String>? {
        var result: MutableList<String>? = null

        if (results != null) {
            result = ArrayList()

            for (tag in results) {
                val tagText = tag.tag
                if (tagText != null) {
                    result.add(tagText)
                }
            }
        }

        return result
    }

    /**
     * Disable scrolling on partially updated rows. This prevent controls from misbehaving.
     */
    protected fun freeze(freeze: Boolean) {
        // Disable scrolling on partially updated rows. This prevent controls from misbehaving.
        val rowsSupportFragment: RowsSupportFragment? = getRowsSupportFragment()
        if (rowsSupportFragment != null) {
            val vh: ViewHolder? = rowsSupportFragment.getRowViewHolder(rowsSupportFragment.getSelectedPosition())
            if (vh != null) {
                resultsPresenter.freeze(vh, freeze)
            }
        }
    }

    protected fun attachAdapter(index: Int, adapter: ObjectAdapter) {
        var position = index
        if (!containsAdapter(adapter)) {
            position = Math.min(position, resultsAdapter.size())
            resultsAdapter.add(position, ListRow(adapter))
        }
    }

    protected fun attachAdapter(index: Int, header: HeaderItem, adapter: ObjectAdapter) {
        var position = index
        if (!containsAdapter(adapter)) {
            position = Math.min(position, resultsAdapter.size())
            resultsAdapter.add(position, ListRow(header, adapter))
        }
    }

    protected fun detachAdapter(index: Int) {
        if (index < resultsAdapter.size()) {
            resultsAdapter.removeItems(index, 1)
        }
    }

    protected fun clearTags() {
        if (containsAdapter(searchTagsAdapter)) {
            detachAdapter(0)
        }
    }

    protected fun removeTag(tag: Tag) {
        if (containsAdapter(searchTagsAdapter)) {
            searchTagsAdapter.remove(tag)
            if (searchTagsAdapter.size() == 0) {
                detachAdapter(0)
            }
        }
    }

    protected fun containsAdapter(adapter: ObjectAdapter): Boolean {
        for (i in 0 until resultsAdapter.size()) {
            val row = resultsAdapter.get(i) as ListRow
            if (row.getAdapter() === adapter) {
                return true
            }
        }

        return false
    }

    private fun getMainUIData(): MainUIData {
        return MainUIData.instance(context)
    }

    private fun getSearchData(): SearchData {
        return SearchData.instance(context)
    }

    @Suppress("DEPRECATION")
    private val defaultCallback: SpeechRecognitionCallback = SpeechRecognitionCallback {
        if (isAdded) {
            if (PermissionHelpers.hasMicPermissions(context)) {
                MessageHelpers.showMessage(context, com.liskovsoft.smartyoutubetv2.common.R.string.disable_mic_permission)
            }

            try {
                startActivityForResult(getRecognizerIntent(), REQUEST_SPEECH)
            } catch (e: ActivityNotFoundException) {
                Log.e(TAG, "Cannot find activity for speech recognizer", e)
            } catch (e: NullPointerException) {
                Log.e(TAG, "Speech recognizer can't obtain applicationInfo", e)
            }
        } else {
            Log.e(TAG, "Can't perform search. Fragment is detached.")
        }
    }

    @Suppress("DEPRECATION")
    private val gotevCallback: SpeechRecognitionCallback = SpeechRecognitionCallback {
        if (isAdded) {
            if (!PermissionHelpers.hasMicPermissions(context)) {
                // Asked each time it's missing ("Ask every time" gives it for one visit), listening once it's given. The bar
                // stops recognizing as the screen comes back from the prompt (see SearchSupportFragment.onResume).
                MicPermission.run(activity, {
                    if (isAdded) {
                        startRecognition()
                    }
                })
                return@SpeechRecognitionCallback
            }

            try {
                Speech.getInstance().startListening(object : SpeechDelegate {
                    override fun onStartOfSpeech() {
                        Log.i(TAG, "speech recognition is now active")
                        showListening()
                    }

                    override fun onSpeechRmsChanged(value: Float) {
                        Log.d(TAG, "rms is now: $value")
                    }

                    override fun onSpeechPartialResults(results: List<String>) {
                        val str = StringBuilder()
                        for (res in results) {
                            str.append(res).append(" ")
                        }

                        val result = str.toString().trim()
                        Log.i(TAG, "partial result: $result")
                        setSearchQuery(result, true)

                        showNotListening()
                    }

                    override fun onSpeechResult(result: String) {
                        Log.i(TAG, "result: $result")
                        setSearchQuery(result, true)

                        showNotListening()
                    }
                })
            } catch (exc: SpeechRecognitionNotAvailable) {
                Log.e(TAG, "Speech recognition is not available on this device!")
                // You can prompt the user if he wants to install Google App to have
                // speech recognition, and then you can simply call:
                try {
                    SpeechUtil.redirectUserToGoogleAppOnPlayStore(context)
                } catch (e: ActivityNotFoundException) {
                    // NullPointerException: android.os.Parcel.readException (Parcel.java:1478)
                    e.printStackTrace()
                } catch (e: NullPointerException) {
                    // NullPointerException: android.os.Parcel.readException (Parcel.java:1478)
                    e.printStackTrace()
                }
            } catch (exc: GoogleVoiceTypingDisabledException) {
                Log.e(TAG, "Speech recognition is not available on this device!")
                // You can prompt the user if he wants to install Google App to have
                // speech recognition, and then you can simply call:
                try {
                    SpeechUtil.redirectUserToGoogleAppOnPlayStore(context)
                } catch (e: ActivityNotFoundException) {
                    // NullPointerException: android.os.Parcel.readException (Parcel.java:1478)
                    e.printStackTrace()
                } catch (e: NullPointerException) {
                    // NullPointerException: android.os.Parcel.readException (Parcel.java:1478)
                    e.printStackTrace()
                }
            }
        } else {
            Log.e(TAG, "Can't perform search. Fragment is detached.")
        }
    }
}
