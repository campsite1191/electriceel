package com.campsite1191.cove.presenter

import android.content.Context
import android.util.Log
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.AccountsData
import com.campsite1191.cove.config.prefs.SearchData
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.di.PlaybackEntryPoint
import com.campsite1191.cove.manager.BrowseProcessor
import com.campsite1191.cove.manager.BrowseProcessorManager
import com.campsite1191.cove.manager.HiddenVideoResolver
import com.campsite1191.cove.manager.MediaServiceManager
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.model.search.MediaServiceSearchTagProvider
import com.campsite1191.cove.model.search.SearchFilterSelection
import com.campsite1191.cove.model.search.SearchFilterSummary
import com.campsite1191.cove.model.search.vineyard.Tag
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.presenter.dialogs.VideoActionPresenter
import com.campsite1191.cove.presenter.dialogs.menu.VideoMenuPresenter
import com.campsite1191.cove.presenter.dialogs.menu.VideoMenuPresenter.VideoMenuCallback
import com.campsite1191.cove.presenter.interfaces.VideoGroupPresenter
import com.campsite1191.cove.util.AppDialogUtil
import com.campsite1191.cove.util.SimpleEditDialog
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.coroutines.Coroutines.subscribe
import com.campsite1191.cove.view.SearchView
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Job

@Singleton
class SearchPresenter @Inject constructor(
    @ApplicationContext context: Context,
    private val videoActionPresenter: VideoActionPresenter,
    private val mediaServiceManager: MediaServiceManager,
    private val hiddenVideoResolver: HiddenVideoResolver,
    private val videoMenuPresenter: VideoMenuPresenter,
    browseProcessorManager: BrowseProcessorManager,
    private val searchDataValue: SearchData,
    private val accountsData: AccountsData
) : BasePresenter<SearchView>(context),
    VideoGroupPresenter {
    private val browseProcessor: BrowseProcessor = browseProcessorManager.create { video -> syncItem(video) }
    private var scrollAction: Job? = null

    // Loads a row's next page before it's needed. Apart, so it never holds up the one the user waits for.
    private var preloadAction: Job? = null
    private var loadAction: Job? = null
    private var searchTextValue: String? = null
    private var isVoiceValue = false
    private var startPlayValue = false
    private var filterSelection = SearchFilterSelection()
    private var currentVideoValue: Video? = null

    /**
     * Opens the search screen elsewhere, e.g. the NavHost: the query and whether voice was asked.
     * Returns true when it did, false to start the activity.
     */
    var openHandler: ((String?, Boolean) -> Boolean)? = null

    override val searchData: SearchData get() = searchDataValue

    /**
     * The cards shown again get their DeArrow and unlocalized titles too: the ones that have them aren't asked again
     */
    override fun onFiltersApplied(groups: List<VideoGroup>) {
        for (group in groups) {
            browseProcessor.process(group)
        }
    }

    override fun onViewInitialized() {
        super.onViewInitialized()

        if (!accountsData.isPasswordAccepted()) {
            requireNotNull(view).finishReally()
            return
        }

        requireNotNull(view).updateTagsProvider(MediaServiceSearchTagProvider(searchData.isSearchHistoryDisabled))
        // A new view of the same search (e.g. the skin switched) shows the filters still set
        requireNotNull(view).updateSearchOptionsActive(filterSelection.isActive)

        startSearchInt()
    }

    override fun onViewDestroyed() {
        super.onViewDestroyed()
        disposeActions()
    }

    override fun onFinish() {
        super.onFinish()

        searchTextValue = null
        filterSelection = SearchFilterSelection()
        isVoiceValue = false
    }

    override fun onVideoItemSelected(item: Video) {
        currentVideoValue = item
    }

    override fun onVideoItemClicked(item: Video) {
        if (view == null) {
            return
        }

        videoActionPresenter.also { it.context = context }.apply(item)
    }

    override fun onVideoItemLongClicked(item: Video) {
        if (view == null) {
            return
        }

        videoMenuPresenter.also { it.context = context }.showMenu(item) { videoItem, action ->
            // Removed too, as in Browse: e.g. its channel blocked, or a word of its title hidden
            if (action == VideoMenuCallback.ACTION_REMOVE || action == VideoMenuCallback.ACTION_HIDE) {
                removeItem(videoItem)
            }
        }
    }

    fun onTagLongClicked(item: Tag) {
        if (view == null) {
            return
        }

        val settingsPresenter = AppDialogEntryPoint.from(context)

        appendEditSearchTagButton(settingsPresenter, item)
        appendRemoveSearchTagButton(settingsPresenter, item)
        appendClearSearchHistoryButton(settingsPresenter)

        settingsPresenter.showDialog(requireNotNull(context).getString(R.string.settings_search))
    }

    /**
     * The entry stays as it is: the edited text is searched as a tap on an entry searches, so it's added to the history as a new
     * search
     */
    private fun appendEditSearchTagButton(settingsPresenter: AppDialogPresenter, item: Tag) {
        settingsPresenter.appendSingleButton(
            UiOptionItem.from(requireNotNull(context).getString(R.string.edit_search)) { _ ->
                settingsPresenter.closeDialog()
                SimpleEditDialog.showSearch(context, requireNotNull(context).getString(R.string.edit_search), item.tag) { searchText ->
                    if (view != null) {
                        requireNotNull(view).startSearch(searchText)
                    }

                    true
                }
            }
        )
    }

    private fun appendRemoveSearchTagButton(settingsPresenter: AppDialogPresenter, item: Tag) {
        settingsPresenter.appendSingleButton(
            UiOptionItem.from(requireNotNull(context).getString(R.string.remove_from_search_history)) { _ ->
                mediaServiceManager.removeSearchTag(item.tag)
                requireNotNull(view).removeSearchTag(item)
                settingsPresenter.closeDialog()
            }
        )
    }

    private fun appendClearSearchHistoryButton(settingsPresenter: AppDialogPresenter) {
        settingsPresenter.appendSingleButton(
            UiOptionItem.from(requireNotNull(context).getString(R.string.clear_search_history)) { _ ->
                val currentContext = requireNotNull(context)
                AppDialogUtil.showConfirmationDialog(
                    currentContext,
                    currentContext.getString(R.string.clear_search_history)
                ) {
                    mediaServiceManager.clearSearchHistory()
                    requireNotNull(view).clearSearchTags()
                    settingsPresenter.closeDialog()
                }
            }
        )
    }

    fun removeSearchTag(query: String) {
        mediaServiceManager.removeSearchTag(query)
        view?.removeSearchTag(Tag(query))
    }

    fun clearSearchHistory() {
        mediaServiceManager.clearSearchHistory()
        view?.clearSearchTags()
    }

    override fun hasPendingActions(): Boolean = Coroutines.isAnyActionRunning(loadAction, scrollAction)

    fun onSearch(searchText: String?) {
        // Restore the search in case the view unloaded from the memory
        searchTextValue = searchText

        if (view == null) {
            Log.e(TAG, "Search view has been unloaded from the memory. Low RAM?")
            startSearch(searchText)
            return
        }

        loadSearchResult(searchText)
    }

    private fun loadSearchResult(searchText: String?) {
        Log.d(TAG, String.format("Start search for '%s'", searchText))

        disposeActions()
        requireNotNull(view).showProgressBar(true)

        val contentService = contentService

        requireNotNull(view).clearSearch()

        loadAction = hiddenVideoResolver.resolveGroups(
            contentService.getSearchObserve(
                searchText,
                filterSelection.options
            ),
            null
        )
            .subscribe(
                { mediaGroups ->
                    Log.d(TAG, String.format("Receiving results for '%s'", searchText))
                    for (mediaGroup in mediaGroups) {
                        val group = VideoGroup.from(mediaGroup)
                        startPlayFirstVideo(group)
                        requireNotNull(view).updateSearch(group)
                        browseProcessor.process(group)
                    }
                },
                { error ->
                    Log.e(TAG, String.format("loadSearchData error: %s", error.message))
                    if (view != null) {
                        requireNotNull(view).showSearchError()
                        requireNotNull(view).showProgressBar(false)
                    }
                },
                {
                    if (view != null) {
                        requireNotNull(view).showProgressBar(false)
                    }
                }
            )
    }

    private fun continueGroup(group: VideoGroup) {
        continueGroup(group, true)
    }

    private fun continueGroup(group: VideoGroup, showLoading: Boolean) {
        if (Coroutines.isAnyActionRunning(if (showLoading) scrollAction else preloadAction)) {
            return
        }

        if (view == null) {
            return
        }

        Log.d(TAG, "continueGroup: start continue group: " + group.title)

        if (showLoading) {
            requireNotNull(view).showProgressBar(true)
        }

        val mediaGroup = group.mediaGroup

        val contentService = contentService

        val action = hiddenVideoResolver.resolveGroup(contentService.continueGroupObserve(mediaGroup), group.section)
            .subscribe(
                { continueMediaGroup ->
                    val newGroup = VideoGroup.from(group, continueMediaGroup)
                    requireNotNull(view).updateSearch(newGroup)
                    browseProcessor.process(newGroup)
                },
                { error ->
                    Log.e(TAG, String.format("continueGroup error: %s", error.message))
                    if (showLoading && view != null) {
                        requireNotNull(view).showProgressBar(false)
                    }
                },
                {
                    if (showLoading && view != null) {
                        requireNotNull(view).showProgressBar(false)
                    }
                }
            )

        if (showLoading) {
            scrollAction = action
        } else {
            preloadAction = action
        }
    }

    override fun onScrollEnd(item: Video) {
        val group = item.group ?: run {
            Log.e(TAG, "Can't scroll. Video group is null.")
            return
        }

        Log.d(TAG, "onScrollEnd: Group title: " + group.title)

        continueGroup(group)
    }

    override fun onScrollNearEnd(item: Video) {
        val group = item.group
        if (group == null) {
            Log.e(TAG, "Can't scroll. Video or its group is null.")
            return
        }

        continueGroup(group, false)
    }

    fun startVoice() {
        startSearch(null, true, false)
    }

    fun startSearch(searchText: String?) {
        startSearch(searchText, false, false)
    }

    fun startPlay(searchText: String?) {
        startSearch(searchText, false, true)
    }

    val currentVideo: Video?
        get() = currentVideoValue

    private fun startSearch(searchText: String?, isVoice: Boolean, startPlay: Boolean) {
        searchTextValue = searchText
        isVoiceValue = isVoice
        startPlayValue = startPlay

        val handler = openHandler
        if (handler != null && handler.invoke(searchText, isVoice)) {
            return
        }

        viewManager.startView(SearchView::class.java)
        startSearchInt()
    }

    private fun startSearchInt() {
        if (view == null) {
            return
        }

        if ((isVoiceValue || searchData.isInstantVoiceSearchEnabled) && searchTextValue == null) {
            requireNotNull(view).startVoiceRecognition()
        } else {
            requireNotNull(view).startSearch(searchTextValue)
        }
    }

    fun disposeActions() {
        Coroutines.disposeActions(loadAction, scrollAction, preloadAction)
        if (view != null) {
            requireNotNull(view).showProgressBar(false)
        }
        if (searchData.isSearchHistoryDisabled) {
            mediaServiceManager.clearSearchHistory()
        }
        browseProcessor.dispose()
    }

    /**
     * The filter and sort choices set now, shown by the Compose filter dialog.
     */
    val searchFilterSelection: SearchFilterSelection get() = filterSelection

    /**
     * Applies the choices of the filter dialog: reruns the current search when they changed.
     */
    fun updateSearchFilterSelection(selection: SearchFilterSelection) {
        if (selection == filterSelection) {
            return
        }

        filterSelection = selection
        onSearchOptionsChanged()
    }

    /**
     * The active filter and sort choices joined for the summary above the results, null when none is set.
     */
    val searchOptionsSummary: String? get() {
        val labels = SearchFilterSummary.labels(filterSelection.options)
        val context = context ?: return null
        if (labels.isEmpty()) {
            return null
        }

        return labels.joinToString(" · ") { context.getString(it) }
    }

    private fun onSearchOptionsChanged() {
        if (view != null) {
            requireNotNull(view).updateSearchOptionsActive(filterSelection.isActive)
        }

        loadSearchResult()
    }

    fun forceFinish() {
        view?.finishReally()
    }

    private fun startPlayFirstVideo(group: VideoGroup) {
        if (!startPlayValue || group.isEmpty()) {
            return
        }

        startPlayValue = false

        for (video in group.videos) {
            if (video.videoId != null) {
                PlaybackEntryPoint.from(requireNotNull(context)).openVideo(video)
                break
            }
        }
    }

    private fun loadSearchResult() {
        if (view == null) {
            return
        }

        val searchText = requireNotNull(view).searchText

        if (!searchText.isEmpty()) {
            loadSearchResult(searchText)
        }
    }

    companion object {
        private const val TAG = "SearchPresenter"
    }
}
