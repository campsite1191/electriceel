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
import com.campsite1191.cove.media.mediaserviceinterfaces.data.SearchOptions
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.model.search.MediaServiceSearchTagProvider
import com.campsite1191.cove.model.search.SearchFilterSummary
import com.campsite1191.cove.model.search.vineyard.Tag
import com.campsite1191.cove.playback.models.ui.OptionItem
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
    private val mVideoActionPresenter: VideoActionPresenter,
    private val mMediaServiceManager: MediaServiceManager,
    private val mHiddenVideoResolver: HiddenVideoResolver,
    private val mVideoMenuPresenter: VideoMenuPresenter,
    browseProcessorManager: BrowseProcessorManager,
    private val mSearchData: SearchData,
    private val accountsData: AccountsData
) : BasePresenter<SearchView>(context),
    VideoGroupPresenter {
    private val mBrowseProcessor: BrowseProcessor = browseProcessorManager.create { video -> syncItem(video) }
    private var mScrollAction: Job? = null

    // Loads a row's next page before it's needed. Apart, so it never holds up the one the user waits for.
    private var mPreloadAction: Job? = null
    private var mLoadAction: Job? = null
    private var mSearchText: String? = null
    private var mIsVoice = false
    private var mStartPlay = false
    private var mUploadDateOptions = 0
    private var mDurationOptions = 0
    private var mTypeOptions = 0
    private var mFeatureOptions = 0
    private var mSortingOptions = 0
    private var mCurrentVideo: Video? = null

    /**
     * Opens the search screen elsewhere, e.g. the NavHost: the query and whether voice was asked.
     * Returns true when it did, false to start the activity.
     */
    var openHandler: ((String?, Boolean) -> Boolean)? = null

    override fun getSearchData(): SearchData = mSearchData

    /**
     * The cards shown again get their DeArrow and unlocalized titles too: the ones that have them aren't asked again
     */
    override fun onFiltersApplied(groups: List<VideoGroup>) {
        for (group in groups) {
            mBrowseProcessor.process(group)
        }
    }

    override fun onViewInitialized() {
        super.onViewInitialized()

        if (!accountsData.isPasswordAccepted()) {
            view!!.finishReally()
            return
        }

        view!!.setTagsProvider(MediaServiceSearchTagProvider(getSearchData().isSearchHistoryDisabled))
        // A new view of the same search (e.g. the skin switched) shows the filters still set
        view!!.setSearchOptionsActive(hasSearchOptions())

        startSearchInt()
    }

    override fun onViewDestroyed() {
        super.onViewDestroyed()
        disposeActions()
    }

    override fun onFinish() {
        super.onFinish()

        mSearchText = null
        mUploadDateOptions = 0
        mDurationOptions = 0
        mTypeOptions = 0
        mFeatureOptions = 0
        mSortingOptions = 0
        mIsVoice = false
    }

    override fun onVideoItemSelected(item: Video) {
        mCurrentVideo = item
    }

    override fun onVideoItemClicked(item: Video) {
        if (view == null) {
            return
        }

        mVideoActionPresenter.also { it.context = context }.apply(item)
    }

    override fun onVideoItemLongClicked(item: Video) {
        if (view == null) {
            return
        }

        mVideoMenuPresenter.also { it.context = context }.showMenu(item) { videoItem, action ->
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

        settingsPresenter.showDialog(context!!.getString(R.string.settings_search))
    }

    /**
     * The entry stays as it is: the edited text is searched as a tap on an entry searches, so it's added to the history as a new
     * search
     */
    private fun appendEditSearchTagButton(settingsPresenter: AppDialogPresenter, item: Tag) {
        settingsPresenter.appendSingleButton(
            UiOptionItem.from(context!!.getString(R.string.edit_search)) { _ ->
                settingsPresenter.closeDialog()
                SimpleEditDialog.showSearch(context, context!!.getString(R.string.edit_search), item.tag) { searchText ->
                    if (view != null) {
                        view!!.startSearch(searchText)
                    }

                    true
                }
            }
        )
    }

    private fun appendRemoveSearchTagButton(settingsPresenter: AppDialogPresenter, item: Tag) {
        settingsPresenter.appendSingleButton(
            UiOptionItem.from(context!!.getString(R.string.remove_from_search_history)) { _ ->
                mMediaServiceManager.removeSearchTag(item.tag)
                view!!.removeSearchTag(item)
                settingsPresenter.closeDialog()
            }
        )
    }

    private fun appendClearSearchHistoryButton(settingsPresenter: AppDialogPresenter) {
        settingsPresenter.appendSingleButton(
            UiOptionItem.from(context!!.getString(R.string.clear_search_history)) { _ ->
                val currentContext = context!!
                AppDialogUtil.showConfirmationDialog(
                    currentContext,
                    currentContext.getString(R.string.clear_search_history)
                ) {
                    mMediaServiceManager.clearSearchHistory()
                    view!!.clearSearchTags()
                    settingsPresenter.closeDialog()
                }
            }
        )
    }

    override fun hasPendingActions(): Boolean = Coroutines.isAnyActionRunning(mLoadAction, mScrollAction)

    fun onSearch(searchText: String?) {
        // Restore the search in case the view unloaded from the memory
        mSearchText = searchText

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
        view!!.showProgressBar(true)

        val contentService = getContentService()

        view!!.clearSearch()

        mLoadAction = mHiddenVideoResolver.resolveGroups(
            contentService.getSearchObserve(
                searchText,
                mUploadDateOptions or mDurationOptions or mTypeOptions or mFeatureOptions or mSortingOptions
            ),
            null
        )
            .subscribe(
                { mediaGroups ->
                    Log.d(TAG, String.format("Receiving results for '%s'", searchText))
                    for (mediaGroup in mediaGroups) {
                        val group = VideoGroup.from(mediaGroup)
                        startPlayFirstVideo(group)
                        view!!.updateSearch(group)
                        mBrowseProcessor.process(group)
                    }
                },
                { error ->
                    Log.e(TAG, String.format("loadSearchData error: %s", error.message))
                    if (view != null) {
                        view!!.showSearchError()
                        view!!.showProgressBar(false)
                    }
                },
                {
                    if (view != null) {
                        view!!.showProgressBar(false)
                    }
                }
            )
    }

    private fun continueGroup(group: VideoGroup) {
        continueGroup(group, true)
    }

    private fun continueGroup(group: VideoGroup, showLoading: Boolean) {
        if (Coroutines.isAnyActionRunning(if (showLoading) mScrollAction else mPreloadAction)) {
            return
        }

        if (view == null) {
            return
        }

        Log.d(TAG, "continueGroup: start continue group: " + group.title)

        if (showLoading) {
            view!!.showProgressBar(true)
        }

        val mediaGroup = group.mediaGroup

        val contentService = getContentService()

        val action = mHiddenVideoResolver.resolveGroup(contentService.continueGroupObserve(mediaGroup), group.section)
            .subscribe(
                { continueMediaGroup ->
                    val newGroup = VideoGroup.from(group, continueMediaGroup)
                    view!!.updateSearch(newGroup)
                    mBrowseProcessor.process(newGroup)
                },
                { error ->
                    Log.e(TAG, String.format("continueGroup error: %s", error.message))
                    if (showLoading && view != null) {
                        view!!.showProgressBar(false)
                    }
                },
                {
                    if (showLoading && view != null) {
                        view!!.showProgressBar(false)
                    }
                }
            )

        if (showLoading) {
            mScrollAction = action
        } else {
            mPreloadAction = action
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
        get() = mCurrentVideo

    private fun startSearch(searchText: String?, isVoice: Boolean, startPlay: Boolean) {
        mSearchText = searchText
        mIsVoice = isVoice
        mStartPlay = startPlay

        val handler = openHandler
        if (handler != null && handler.invoke(searchText, isVoice)) {
            return
        }

        getViewManager().startView(SearchView::class.java)
        startSearchInt()
    }

    private fun startSearchInt() {
        if (view == null) {
            return
        }

        if ((mIsVoice || getSearchData().isInstantVoiceSearchEnabled) && mSearchText == null) {
            view!!.startVoiceRecognition()
        } else {
            view!!.startSearch(mSearchText!!)
        }
    }

    fun onSearchSettingsClicked() {
        if (view == null) {
            return
        }

        showSettingsDialog()
    }

    fun disposeActions() {
        Coroutines.disposeActions(mLoadAction, mScrollAction, mPreloadAction)
        if (view != null) {
            view!!.showProgressBar(false)
        }
        if (getSearchData().isSearchHistoryDisabled) {
            mMediaServiceManager.clearSearchHistory()
        }
        mBrowseProcessor.dispose()
    }

    private fun showSettingsDialog() {
        val settingsPresenter = AppDialogEntryPoint.from(context)

        appendFilterByDateCategory(settingsPresenter)
        appendFilterByDurationCategory(settingsPresenter)
        appendFilterByTypeCategory(settingsPresenter)
        appendFilterByFeatureCategory(settingsPresenter)
        appendSortByCategory(settingsPresenter)

        settingsPresenter.showDialog(context!!.getString(R.string.settings_search))
    }

    private fun appendFilterByDateCategory(settingsPresenter: AppDialogPresenter) {
        val options: MutableList<OptionItem> = ArrayList()

        for (pair in arrayOf(
            intArrayOf(R.string.upload_date_any, 0),
            intArrayOf(R.string.upload_date_last_hour, SearchOptions.UPLOAD_DATE_LAST_HOUR),
            intArrayOf(R.string.upload_date_today, SearchOptions.UPLOAD_DATE_TODAY),
            intArrayOf(R.string.upload_date_this_week, SearchOptions.UPLOAD_DATE_THIS_WEEK),
            intArrayOf(R.string.upload_date_this_month, SearchOptions.UPLOAD_DATE_THIS_MONTH),
            intArrayOf(R.string.upload_date_this_year, SearchOptions.UPLOAD_DATE_THIS_YEAR)
        )) {
            options.add(
                UiOptionItem.from(
                    context!!.getString(pair[0]),
                    { _ ->
                        mUploadDateOptions = pair[1]
                        onSearchOptionsChanged()
                    },
                    mUploadDateOptions == pair[1]
                )
            )
        }

        settingsPresenter.appendRadioCategory(context!!.getString(R.string.upload_date), options)
    }

    private fun appendFilterByDurationCategory(settingsPresenter: AppDialogPresenter) {
        val options: MutableList<OptionItem> = ArrayList()

        for (pair in arrayOf(
            intArrayOf(R.string.video_duration_any, 0),
            intArrayOf(R.string.video_duration_under_4, SearchOptions.DURATION_UNDER_4),
            intArrayOf(R.string.video_duration_between_4_20, SearchOptions.DURATION_BETWEEN_4_20),
            intArrayOf(R.string.video_duration_over_20, SearchOptions.DURATION_OVER_20)
        )) {
            options.add(
                UiOptionItem.from(
                    context!!.getString(pair[0]),
                    { _ ->
                        mDurationOptions = pair[1]
                        onSearchOptionsChanged()
                    },
                    mDurationOptions == pair[1]
                )
            )
        }

        settingsPresenter.appendRadioCategory(context!!.getString(R.string.video_duration), options)
    }

    private fun appendFilterByTypeCategory(settingsPresenter: AppDialogPresenter) {
        val options: MutableList<OptionItem> = ArrayList()

        for (pair in arrayOf(
            intArrayOf(R.string.content_type_any, 0),
            intArrayOf(R.string.content_type_video, SearchOptions.TYPE_VIDEO),
            intArrayOf(R.string.content_type_channel, SearchOptions.TYPE_CHANNEL),
            intArrayOf(R.string.content_type_playlist, SearchOptions.TYPE_PLAYLIST),
            intArrayOf(R.string.content_type_movie, SearchOptions.TYPE_MOVIE)
        )) {
            options.add(
                UiOptionItem.from(
                    context!!.getString(pair[0]),
                    { _ ->
                        mTypeOptions = pair[1]
                        onSearchOptionsChanged()
                    },
                    mTypeOptions == pair[1]
                )
            )
        }

        settingsPresenter.appendRadioCategory(context!!.getString(R.string.content_type), options)
    }

    private fun appendFilterByFeatureCategory(settingsPresenter: AppDialogPresenter) {
        val options: MutableList<OptionItem> = ArrayList()

        for (pair in arrayOf(
            intArrayOf(R.string.video_feature_live, SearchOptions.FEATURE_LIVE),
            intArrayOf(R.string.video_feature_4k, SearchOptions.FEATURE_4K),
            intArrayOf(R.string.video_feature_hdr, SearchOptions.FEATURE_HDR)
        )) {
            options.add(
                UiOptionItem.from(
                    context!!.getString(pair[0]),
                    { optionItem ->
                        mFeatureOptions =
                            if (optionItem.isSelected()) mFeatureOptions or pair[1] else mFeatureOptions and pair[1].inv()
                        onSearchOptionsChanged()
                    },
                    (mFeatureOptions and pair[1]) == pair[1]
                )
            )
        }

        settingsPresenter.appendCheckedCategory(context!!.getString(R.string.video_features), options)
    }

    private fun appendSortByCategory(settingsPresenter: AppDialogPresenter) {
        val options: MutableList<OptionItem> = ArrayList()

        // No upload date or rating: YouTube ignores both since its January 2026 filter change (the results come in the
        // relevance order), and the results don't carry what a local sort would need (no rating; only an "N days ago"
        // in the UI language, for the first page loaded)
        for (pair in arrayOf(
            intArrayOf(R.string.sort_by_relevance, 0),
            intArrayOf(R.string.sort_by_views, SearchOptions.SORT_BY_VIEW_COUNT)
        )) {
            options.add(
                UiOptionItem.from(
                    context!!.getString(pair[0]),
                    { _ ->
                        mSortingOptions = pair[1]
                        onSearchOptionsChanged()
                    },
                    mSortingOptions == pair[1]
                )
            )
        }

        settingsPresenter.appendRadioCategory(context!!.getString(R.string.search_sorting), options)
    }

    private fun hasSearchOptions(): Boolean = (mUploadDateOptions or mDurationOptions or mTypeOptions or mFeatureOptions or mSortingOptions) != 0

    /**
     * The active filter and sort choices joined for the summary above the results, null when none is set.
     */
    fun getSearchOptionsSummary(): String? {
        val labels = SearchFilterSummary.labels(
            mUploadDateOptions or mDurationOptions or mTypeOptions or mFeatureOptions or mSortingOptions
        )
        val context = context ?: return null
        if (labels.isEmpty()) {
            return null
        }

        return labels.joinToString(" · ") { context.getString(it) }
    }

    private fun onSearchOptionsChanged() {
        if (view != null) {
            view!!.setSearchOptionsActive(hasSearchOptions())
        }

        loadSearchResult()
    }

    fun forceFinish() {
        view?.finishReally()
    }

    private fun startPlayFirstVideo(group: VideoGroup) {
        if (!mStartPlay || group.isEmpty()) {
            return
        }

        mStartPlay = false

        for (video in group.videos) {
            if (video.videoId != null) {
                PlaybackEntryPoint.from(context!!).openVideo(video)
                break
            }
        }
    }

    private fun loadSearchResult() {
        if (view == null) {
            return
        }

        val searchText = view!!.searchText

        if (!searchText.isEmpty()) {
            loadSearchResult(searchText)
        }
    }

    companion object {
        private const val TAG = "SearchPresenter"
    }
}
