package com.liskovsoft.smartyoutubetv2.tv.ui.search.tags

import android.os.Bundle
import android.speech.SpeechRecognizer
import android.text.TextUtils
import android.util.Log
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import androidx.leanback.widget.ArrayObjectAdapter
import androidx.leanback.widget.HeaderItem
import androidx.leanback.widget.ListRow
import androidx.leanback.widget.ObjectAdapter
import androidx.leanback.widget.Presenter
import androidx.recyclerview.widget.RecyclerView
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup
import com.liskovsoft.smartyoutubetv2.common.app.models.search.MediaServiceSearchTagProvider
import com.liskovsoft.smartyoutubetv2.common.app.models.search.vineyard.Tag
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SearchPresenter
import com.liskovsoft.smartyoutubetv2.common.misc.CrashRestorer
import com.liskovsoft.smartyoutubetv2.common.misc.ShownVideoFilter
import com.liskovsoft.smartyoutubetv2.common.prefs.SearchData
import com.liskovsoft.smartyoutubetv2.tv.adapter.VideoGroupObjectAdapter
import com.liskovsoft.smartyoutubetv2.tv.presenter.ShortsCardPresenter
import com.liskovsoft.smartyoutubetv2.tv.presenter.VideoCardPresenter
import com.liskovsoft.smartyoutubetv2.tv.presenter.base.OnItemLongPressedListener
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.HiddenRows
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity
import com.liskovsoft.smartyoutubetv2.tv.ui.search.tags.vineyard.SearchTagsFragmentBase
import com.liskovsoft.smartyoutubetv2.tv.util.RowContinuation
import java.lang.ref.WeakReference
import java.util.HashMap

class SearchTagsFragment : SearchTagsFragmentBase() {
    private companion object {
        private val TAG = SearchTagsFragment::class.java.simpleName
    }

    private lateinit var searchPresenter: SearchPresenter
    private lateinit var searchGroupAdapters: HashMap<Int, VideoGroupObjectAdapter>

    // The row of each adapter of mSearchGroupAdapters, the hidden ones too
    private val searchRows = HashMap<Int, ListRow>()

    // As the rows of the sections: the ones that show no video now, to show again when the filters change (see ShownVideoFilter)
    private val hiddenRows = HiddenRows<Any>(object : HiddenRows.Rows<Any> {
        override fun size(): Int {
            return getResultsAdapter()?.size() ?: 0
        }

        override fun get(index: Int): Any {
            return getResultsAdapter().get(index)
        }

        override fun add(index: Int, row: Any) {
            (getResultsAdapter() as ArrayObjectAdapter).add(index, row)
        }

        override fun remove(index: Int) {
            detachAdapter(index)
        }
    })

    private val rowContinuation = RowContinuation()
    private var searchQuery: String? = null
    private var newQuery: String? = null
    private lateinit var cardPresenter: VideoCardPresenter
    private lateinit var shortsPresenter: ShortsCardPresenter
    private lateinit var searchData: SearchData
    private var isFragmentCreated = false
    private lateinit var crashRestorer: CrashRestorer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(null) // Real restore takes place in the presenter

        if (context == null) {
            throw IllegalStateException("Can't create SearchTagsFragment: the context is null")
        }

        crashRestorer = CrashRestorer(context, savedInstanceState)
        isFragmentCreated = true
        searchPresenter = SearchPresenter.instance(context)
        searchPresenter.setView(this)
        cardPresenter = VideoCardPresenter()
        shortsPresenter = ShortsCardPresenter()
        cardPresenter.enableImageHold(getImageHold())
        shortsPresenter.enableImageHold(getImageHold())
        searchGroupAdapters = HashMap()
        searchData = SearchData.instance(context)

        setupEventListeners()
        setKeyboardAutoShowEnabled(searchData.isKeyboardAutoShowEnabled())
        setKeyboardFixEnabled(searchData.isKeyboardFixEnabled())
        setTypingCorrectionDisabled(searchData.isTypingCorrectionDisabled())
    }

    private fun setupEventListeners() {
        val listener = ItemViewLongPressedListener()
        cardPresenter.setOnItemViewLongPressedListener(listener)
        shortsPresenter.setOnItemViewLongPressedListener(listener)
        setSearchTagsLongPressListener(listener)
    }

    override fun onSaveInstanceState(@NonNull outState: Bundle) {
        super.onSaveInstanceState(outState)

        // Called when the activity is paused
        crashRestorer.persistVideo(outState, searchPresenter.getCurrentVideo())
    }

    override fun onActivityCreated(@Nullable savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)

        searchPresenter.onViewInitialized()

        // Restore state after crash
        crashRestorer.restorePlayback()
    }

    override fun onDestroy() {
        super.onDestroy()
        // The activity of another skin may have taken its place already (see Skins)
        if (!searchPresenter.isReplacedView(this)) {
            searchPresenter.onViewDestroyed()
        }
    }

    override fun onResume() {
        super.onResume()

        if (!isFragmentCreated) {
            searchPresenter.onViewResumed()
        }

        isFragmentCreated = false
    }

    override fun updateSearch(group: VideoGroup) {
        if (isComputingLayout(group)) {
            return
        }

        freeze(true)

        update(group)

        freeze(false)
    }

    override fun clearSearch() {
        searchQuery = null

        for (adapter in searchGroupAdapters.values) {
            adapter.clear()
        }

        searchGroupAdapters.clear()
        searchRows.clear()
        hiddenRows.clear()

        val resultsAdapter = getResultsAdapter() ?: return

        val size = resultsAdapter.size()
        var index = 0

        for (i in 0 until size) {
            val row = resultsAdapter.get(index)
            if (row is ListRow && row.getAdapter() is VideoGroupObjectAdapter) {
                // Notify about changes (could help with search autofocus)
                detachAdapter(index)
            } else {
                index++
            }
        }
    }

    override fun clearSearchTags() {
        clearTags()
    }

    override fun removeSearchTag(tag: Tag) {
        removeTag(tag)
    }

    override fun setTagsProvider(provider: MediaServiceSearchTagProvider?) {
        setSearchTagsProvider(provider)
    }

    override fun startSearch(searchText: String?) {
        startSearch(searchText, false)
    }

    override fun getSearchText(): String? {
        return getSearchBarText()
    }

    override fun startVoiceRecognition() {
        startSearch(null, true)
    }

    override fun onQueryTextChange(newQuery: String?): Boolean {
        loadSearchTags(newQuery)

        // Commit on voice input.
        // Note, that voice detection is far from ideal and may results duplicate search loading.
        if (isVoiceQuery(newQuery)) {
            loadSearchResult(newQuery)
        }

        return true
    }

    override fun onQueryTextSubmit(query: String?): Boolean {
        loadSearchResult(query)
        return true
    }

    override fun focusOnResults() {
        if (searchData.isFocusOnResultsEnabled() && !TextUtils.isEmpty(newQuery)) {
            super.focusOnResults()
            val rowsSupportFragment = getRowsSupportFragment()
            if (rowsSupportFragment != null) {
                // Move selection to the videos (second row)
                rowsSupportFragment.setSelectedPosition(findResultsIndex())
            }
        }
    }

    /**
     * Usually, but not always: first row - tags, second row is video results
     */
    private fun findResultsIndex(): Int {
        val rows = getResultsAdapter()

        var index = -1

        for (i in 0 until rows.size()) {
            val row = rows.get(i)
            if (row is ListRow && row.getAdapter() is VideoGroupObjectAdapter) {
                index = i
                break
            }
        }

        return index
    }

    override fun onItemViewClicked(item: Any?) {
        if (item is Video) {
            searchPresenter.onVideoItemClicked(item)
        } else if (item is Tag) {
            startSearch(item.tag, false)
        }
    }

    override fun onItemViewSelected(item: Any?) {
        if (item is Video) {
            searchPresenter.onVideoItemSelected(item)
            checkScrollEnd(item)
        }
    }

    /**
     * Fix: voice search: autofocus on results (mNewQuery is null)
     */
    override fun submitQuery(query: String?) {
        newQuery = query
        super.submitQuery(query)
    }

    override fun onSearchSettingsClicked() {
        searchPresenter.onSearchSettingsClicked()
    }

    override fun setSearchOptionsActive(active: Boolean) {
        // The classic settings orb has no active look
    }

    private fun checkScrollEnd(item: Video) {
        val resultsAdapter = getItemResultsAdapter(item) ?: return

        val last = resultsAdapter.get(resultsAdapter.size() - 1) as Video
        val continuation = rowContinuation.onItemSelected(resultsAdapter, resultsAdapter.indexOf(item))

        if (continuation == RowContinuation.END) {
            searchPresenter.onScrollEnd(last)
        } else if (continuation == RowContinuation.NEAR_END) {
            searchPresenter.onScrollNearEnd(last)
        }
    }

    private fun getItemResultsAdapter(item: Video): VideoGroupObjectAdapter? {
        for (adapter in searchGroupAdapters.values) {
            val index = adapter.indexOf(item)

            if (index != -1) {
                return adapter
            }
        }

        return null
    }

    private fun startSearch(searchText: String?, enableRecognition: Boolean) {
        newQuery = null

        if (searchText != null) {
            setSearchQuery(searchText, true)
        } else {
            selectAllText()
            loadSearchTags("")
            // Show suggested videos on empty search
            loadSearchResult("")

            if (enableRecognition && isRecognitionAvailable()) {
                startRecognition()
            } else {
                focusOnSearchField()
            }
        }

        val rowsSupportFragment = getRowsSupportFragment()
        if (rowsSupportFragment != null) {
            // Move selection to the top
            rowsSupportFragment.setSelectedPosition(0)
        }
    }

    private fun isRecognitionAvailable(): Boolean {
        return try {
            SpeechRecognizer.isRecognitionAvailable(context!!)
        } catch (e: NullPointerException) {
            // Attempt to invoke virtual method 'android.content.pm.PackageManager android.content.Context.getPackageManager()' on a null object reference
            false
        }
    }

    private fun update(group: VideoGroup) {
        val action = group.getAction()

        if (action == VideoGroup.ACTION_REPLACE) {
            clearSearch()
        } else if (action == VideoGroup.ACTION_SYNC) {
            val adapter = searchGroupAdapters[group.getId()]
            if (adapter != null) {
                adapter.sync(group)
            }
            return
        } else if (action == VideoGroup.ACTION_REMOVE) {
            // Otherwise it's taken for the next page of the row and the video is added again
            val adapter = searchGroupAdapters[group.getId()]
            if (adapter != null) {
                adapter.remove(group)
            }
            // Hidden (e.g. its channel blocked): it goes with the filters, from the other rows and screens too, and shows again
            // when they change
            ShownVideoFilter.apply(context)
            return
        }

        // A row whose videos are all hidden is kept, to show when the filters change
        if (group.isEmpty() && !group.hasHiddenCards()) {
            return
        }

        val rowHeader = HeaderItem(group.getTitle())
        val mediaGroupId = group.getId() // Create unique int from category.

        val existingAdapter = searchGroupAdapters[mediaGroupId]

        if (existingAdapter == null) {
            val mediaGroupAdapter = VideoGroupObjectAdapter(group, if (group.isShorts()) shortsPresenter else cardPresenter)

            searchGroupAdapters[mediaGroupId] = mediaGroupAdapter

            val row = ListRow(rowHeader, mediaGroupAdapter)
            searchRows[mediaGroupId] = row
            // Its cards changed with the filters: no row without a video is left, and one that has some again shows
            mediaGroupAdapter.setOnFiltered {
                if (searchGroupAdapters[mediaGroupId] === mediaGroupAdapter) {
                    updateRowVisibility(searchRows[mediaGroupId])
                }
            }

            if (group.showsNoVideo()) {
                hiddenRows.addHidden(row, getResultsAdapter()?.size() ?: 0)
            } else if (getResultsAdapter() != null) {
                (getResultsAdapter() as ArrayObjectAdapter).add(row)
                hiddenRows.onShown(row)
            }
        } else {
            Log.d(TAG, String.format("Continue row %s %s", group.getTitle(), System.currentTimeMillis()))

            existingAdapter.add(group) // continue row

            // A hidden row that the page gave videos to show
            updateRowVisibility(findRow(existingAdapter))
        }
    }

    /**
     * Hides the row when it shows no video (see VideoGroupObjectAdapter.showsNoVideo), or shows it again in its place
     */
    private fun updateRowVisibility(row: ListRow?) {
        if (row == null || getResultsAdapter() == null) {
            return
        }

        val showsNoVideo = (row.getAdapter() as VideoGroupObjectAdapter).showsNoVideo()

        if (showsNoVideo && !hiddenRows.isHidden(row)) {
            hiddenRows.hide(row)
        } else if (!showsNoVideo && hiddenRows.isHidden(row)) {
            hiddenRows.show(row)
        }
    }

    private fun findRow(adapter: VideoGroupObjectAdapter): ListRow? {
        for (row in searchRows.values) {
            if (row.getAdapter() === adapter) {
                return row
            }
        }

        return null
    }

    private fun loadSearchResult(searchQuery: String?) {
        // Don't show suggested videos (empty query).
        // They are inaccurate and usually have problems with layout.
        if (!TextUtils.isEmpty(searchQuery) && searchQuery != this.searchQuery) {
            this.searchQuery = searchQuery
            searchPresenter.onSearch(searchQuery)
        }
    }

    /**
     * Check that previous query is null
     */
    private fun isVoiceQuery(newQuery: String?): Boolean {
        if (TextUtils.isEmpty(newQuery)) {
            this.newQuery = null
            return false
        }

        val isVoice = this.newQuery == null && newQuery!!.length > 1

        this.newQuery = newQuery

        return isVoice
    }

    private fun findPositionById(id: Int): Int {
        val resultsAdapter = getResultsAdapter()

        if (resultsAdapter != null) {
            val needed = searchGroupAdapters[id]
            for (i in 0 until resultsAdapter.size()) {
                val row = resultsAdapter.get(i)

                if (row is ListRow) {
                    // Could be one of those: TagAdapter, VideoGroupObjectAdapter
                    val adapter = row.getAdapter()
                    if (adapter === needed) {
                        return i
                    }
                }
            }
        }

        return -1
    }

    private fun isComputingLayout(group: VideoGroup): Boolean {
        val action = group.getAction()

        // Attempt to fix: IllegalStateException: Cannot call this method while RecyclerView is computing a layout or scrolling
        val rowsSupportFragment = getRowsSupportFragment()
        if (action == VideoGroup.ACTION_SYNC && rowsSupportFragment != null && rowsSupportFragment.getVerticalGridView() != null) {
            val position = findPositionById(group.getId())
            if (position != -1) {
                val viewHolder = rowsSupportFragment.getVerticalGridView().findViewHolderForAdapterPosition(position)
                if (viewHolder != null) {
                    val nestedRecyclerView = Helpers.getField(viewHolder, "mNestedRecyclerView")
                    if (nestedRecyclerView is WeakReference<*>) {
                        val recyclerView = nestedRecyclerView.get()
                        return recyclerView is RecyclerView && recyclerView.isComputingLayout
                    }
                }
            }
        }

        return false
    }

    fun onFinish() {
        searchPresenter.onFinish()
    }

    override fun finishReally() {
        val activity = activity as LeanbackActivity?

        if (activity != null) {
            activity.finishReally()
        }
    }

    private inner class ItemViewLongPressedListener : OnItemLongPressedListener {
        override fun onItemLongPressed(itemViewHolder: Presenter.ViewHolder?, item: Any?) {
            if (item is Video) {
                searchPresenter.onVideoItemLongClicked(item)
            } else if (item is Tag) {
                searchPresenter.onTagLongClicked(item)
                //startSearch(((Tag) item).tag, false);
            }
        }
    }
}
