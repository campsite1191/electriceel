package com.campsite1191.cove.presenter

import android.content.Context
import android.util.Log
import com.campsite1191.cove.R
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.di.ChildModeEntryPoint
import com.campsite1191.cove.di.HiddenVideoResolverEntryPoint
import com.campsite1191.cove.di.SubscriptionsEntryPoint
import com.campsite1191.cove.manager.BrowseProcessor
import com.campsite1191.cove.manager.BrowseProcessorManager
import com.campsite1191.cove.manager.ChannelUploadsResolver
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.presenter.dialogs.CollaboratorsPresenter
import com.campsite1191.cove.presenter.dialogs.VideoActionPresenter
import com.campsite1191.cove.presenter.dialogs.menu.VideoMenuPresenter
import com.campsite1191.cove.presenter.dialogs.menu.VideoMenuPresenter.VideoMenuCallback
import com.campsite1191.cove.presenter.interfaces.VideoGroupPresenter
import com.campsite1191.cove.util.LoadingManager
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.coroutines.Coroutines.subscribe
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.helpers.MessageHelpers
import com.campsite1191.cove.view.ChannelView
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow

@Singleton
class ChannelPresenter @Inject constructor(
    @ApplicationContext context: Context,
    private val videoActionPresenter: VideoActionPresenter,
    private val videoMenuPresenter: VideoMenuPresenter,
    private val collaboratorsPresenter: CollaboratorsPresenter,
    browseProcessorManager: BrowseProcessorManager
) : BasePresenter<ChannelView>(context),
    VideoGroupPresenter {
    private val browseProcessor: BrowseProcessor = browseProcessorManager.create { video -> syncItem(video) }
    private var channelIdValue: String? = null
    private val pendingGroups: MutableList<List<MediaGroup>> = ArrayList()
    private var updateAction: Job? = null
    private var scrollAction: Job? = null

    // Loads a row's next page before it's needed. Apart, so it never holds up the one the user waits for.
    private var preloadAction: Job? = null
    private var sortIdx = 0
    private var channelValue: Video? = null

    // Whether the account is subscribed to the channel: as its page has it, or as it was changed here. Null until then.
    private var isSubscribedValue: Boolean? = null

    // Not disposed with the page: leaving it doesn't take the change back
    private var subscribeAction: Job? = null

    /**
     * Opens the channel screen elsewhere, e.g. the NavHost: the channel id it shows.
     * Returns true when it did, false to start the activity.
     */
    var openHandler: ((String?) -> Boolean)? = null

    private fun interface OnChannelId {
        fun onChannelId(channelId: String?)
    }

    interface OnUploadsRow {
        fun onUploadsRow(row: Flow<MediaGroup>)
    }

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

        val channelId = channelIdValue
        if (channelId != null) {
            requireNotNull(view).clear()
            updateRows(obtainChannelObservable(channelId))
        } else if (pendingGroups.isNotEmpty()) {
            requireNotNull(view).clear()
            for (group in pendingGroups) {
                updateRows(group)
            }
            pendingGroups.clear()
        }
    }

    override fun onViewDestroyed() {
        super.onViewDestroyed()
        disposeActions()
    }

    override fun onFinish() {
        super.onFinish()

        // Destroy the cache only (!) when user pressed back (e.g. wants to explicitly kill the activity)
        // Otherwise keep the cache to easily restore in case activity is killed by the system.
        channelIdValue = null
        pendingGroups.clear()
        disposeActions()
    }

    override fun onVideoItemSelected(item: Video) {
        // NOP
    }

    override fun onVideoItemClicked(item: Video) {
        videoActionPresenter.also { it.context = context }.apply(item)
    }

    override fun onVideoItemLongClicked(item: Video) {
        videoMenuPresenter.also { it.context = context }.showMenu(item) { videoItem, action ->
            if (action == VideoMenuCallback.ACTION_HIDE) {
                removeItem(videoItem)
            }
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

    override fun hasPendingActions(): Boolean = Coroutines.isAnyActionRunning(scrollAction, updateAction)

    /**
     * Whether the account is subscribed to the channel: as its page has it (or as it was changed here), before that as the item it
     * was opened from knows it (see VideoMenuPresenter.appendSubscribeButton)
     */
    val isSubscribed: Boolean
        get() {
            val channel = channelValue
            val isSubscribed = isSubscribedValue

            if (isSubscribed == null) {
                return channel != null &&
                    (channel.isSubscribed || channel.belongsToSubscriptions() || channel.belongsToChannelUploads())
            }

            // The channel's menu changes it on the item (see VideoMenuPresenter.toggleSubscribe)
            return if (channel != null) channel.isSubscribed else isSubscribed
        }

    /**
     * Subscribes to the channel or unsubscribes from it (the subscribe button of the channel's page)
     */
    fun toggleSubscribe() {
        val channelId = channelIdProp ?: return

        val subscribe = !isSubscribed
        updateSubscribed(subscribe)
        SubscriptionsEntryPoint.from(context).onSubscriptionChanged(channelId, channelValue?.displayAuthor(), subscribe)

        Coroutines.disposeActions(subscribeAction)
        subscribeAction = Coroutines.execute(
            if (subscribe) mediaItemService.subscribeObserve(channelId) else mediaItemService.unsubscribeObserve(channelId)
        )
    }

    private fun updateSubscribed(subscribed: Boolean) {
        isSubscribedValue = subscribed

        // The channel's menu shows the same
        channelValue?.isSubscribed = subscribed
    }

    private fun disposeActions() {
        Coroutines.disposeActions(updateAction, scrollAction, preloadAction)
        serviceManager.disposeActions()
        sortIdx = 0
        browseProcessor.dispose()
    }

    private fun updateRows(group: Flow<List<MediaGroup>>) {
        Log.d(TAG, "updateRows: Start loading...")

        disposeActions()

        requireNotNull(view).showProgressBar(true)

        updateAction = HiddenVideoResolverEntryPoint.from(context).resolveGroups(group, null)
            .subscribe(
                { groups -> updateRows(groups) },
                { error ->
                    Log.e(TAG, String.format("updateRows error: %s", error.message))
                    requireNotNull(view).showProgressBar(false)
                },
                // Also with no rows at all (e.g. its page couldn't be read): the page shows, without the spinner
                {
                    if (view != null) {
                        requireNotNull(view).showProgressBar(false)
                    }
                }
            )
    }

    fun obtainChannelObservable(channelId: String?): Flow<List<MediaGroup>> = contentService.getChannelObserve(channelId)

    fun updateRows(mediaGroups: List<MediaGroup>) {
        if (view == null) { // starting from outside (e.g. MediaServiceManager)
            channelIdValue = null
            pendingGroups.add(mediaGroups)
            startChannelView(channelIdValue)
            return
        }

        // The view could be running in the background
        startChannelView(channelIdProp)

        for (mediaGroup in mediaGroups) {
            // Once: not over a change made meanwhile
            if (isSubscribedValue == null && mediaGroup.isChannelSubscribed != null) {
                updateSubscribed(requireNotNull(mediaGroup.isChannelSubscribed))
            }

            if (mediaGroup.mediaItems == null) {
                Log.e(TAG, "updateRowsHeader: MediaGroup is empty. Group Name: " + mediaGroup.title)
                continue
            }

            val group = VideoGroup.from(mediaGroup)
            requireNotNull(view).update(group)
            browseProcessor.process(group)
        }

        requireNotNull(view).showProgressBar(false)
    }

    private fun continueGroup(group: VideoGroup) {
        continueGroup(group, true)
    }

    private fun continueGroup(group: VideoGroup?, showLoading: Boolean) {
        val runningAction = if (showLoading) scrollAction else preloadAction
        val scrollInProgress = runningAction != null && !runningAction.isActive

        if (scrollInProgress) {
            return
        }

        if (view == null) {
            Log.e(TAG, "Can't continue group. The view is null.")
            return
        }

        if (group == null) {
            Log.e(TAG, "Can't continue group. The group is null.")
            return
        }

        Log.d(TAG, "continueGroup: start continue group: " + group.title)

        if (showLoading) {
            requireNotNull(view).showProgressBar(true)
        }

        val mediaGroup = group.mediaGroup

        val action = HiddenVideoResolverEntryPoint.from(context)
            .resolveGroup(contentService.continueGroupObserve(mediaGroup), group.section)
            .subscribe(
                { continueMediaGroup ->
                    val newGroup = VideoGroup.from(group, continueMediaGroup)
                    requireNotNull(view).update(newGroup)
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

    /**
     * Sort channel content: move Uploads on top.
     */
    private fun moveToTopIfNeeded(mediaGroups: MutableList<MediaGroup>) {
        moveToTop(mediaGroups, R.string.playlists_row_name)
        moveToTop(mediaGroups, R.string.popular_uploads_row_name)
        moveToTop(mediaGroups, R.string.uploads_row_name)
        moveToTop(mediaGroups, R.string.live_now_row_name)
    }

    private fun moveToTop(mediaGroups: MutableList<MediaGroup>, rowNameResId: Int) {
        if (rowNameResId <= 0) {
            return
        }

        val rowName = requireNotNull(context).getString(rowNameResId)

        val group = mediaGroups.filter { value -> rowName == value.title }
        mediaGroups.removeAll(group)

        if (group.isNotEmpty()) {
            mediaGroups.addAll(0, group)
        }
    }

    fun clear() {
        isSubscribedValue = null
        if (view != null) {
            requireNotNull(view).clear()
        }
        channelValue = null
        channelIdValue = null
    }

    private fun extractChannelId(item: Video?, callback: OnChannelId) {
        if (item != null) {
            val channelId = item.channelId
            if (channelId != null) {
                callback.onChannelId(channelId)
            } else if (item.videoId != null) {
                LoadingManager.showLoading(context, true)
                serviceManager.loadMetadata(
                    item,
                    { metadata ->
                        LoadingManager.showLoading(context, false)
                        callback.onChannelId(metadata.channelId)
                        item.channelId = metadata.channelId
                    },
                    { _ -> LoadingManager.showLoading(context, false) },
                    { LoadingManager.showLoading(context, false) }
                )
            } else if (item.belongsToChannelUploads()) {
                // A card of the Channels section: the channel's name alone, its uploads have other channels' collaborations too
                ChannelUploadsResolver.resolve(
                    context,
                    item,
                    object : ChannelUploadsResolver.Callback {
                        override fun onChannelId(channelId: String?) {
                            callback.onChannelId(channelId)
                        }

                        override fun onCollaborators(collaborators: List<Video>) {
                            // The channel picked is the one shown (see getChannel)
                            collaboratorsPresenter.also { it.context = context }.pickChannel(collaborators, requireNotNull(context).getString(R.string.open_channel)) { channel ->
                                AppDialogEntryPoint.from(context).closeDialog()
                                openChannel(channel)
                            }
                        }
                    }
                )
            }
        }
    }

    fun onSearchSettingsClicked() {
        val sorting = contentService.getChannelSortingOptionsObserve(channelIdProp)
        sorting.subscribe(
            { items ->
                val dialogPresenter = AppDialogEntryPoint.from(context)
                val options: MutableList<OptionItem> = ArrayList()
                var idx = 0
                for (group in items) {
                    val tempIdx = idx
                    options.add(
                        UiOptionItem.from(group.title) { _ ->
                            // dialogPresenter.closeDialog();
                            val continuation = contentService.continueGroupObserve(group)
                            continuation.subscribe { mediaGroup ->
                                if (view == null) {
                                    return@subscribe
                                }

                                val replace = VideoGroup.from(mediaGroup)
                                replace.id = 144
                                replace.position = 0
                                replace.action = VideoGroup.ACTION_REPLACE
                                requireNotNull(view).update(replace)
                                // getView().setPosition(1);
                                sortIdx = tempIdx
                            }
                        }
                    )
                    idx++
                }
                dialogPresenter.appendRadioCategory(requireNotNull(context).getString(R.string.search_sorting), options)
                dialogPresenter.showDialog()
            },
            { error -> Log.e(TAG, String.format("onSearchSettingsClicked error: %s", error.message)) }
        )
    }

    fun onSearchSubmit(query: String?): Boolean {
        val search = contentService.getChannelSearchObserve(channelIdProp, query)
        search.subscribe(
            { items ->
                if (view == null) {
                    return@subscribe
                }

                val update = VideoGroup.from(items)

                if (update.isEmpty()) {
                    MessageHelpers.showMessage(context, R.string.nothing_found)
                    return@subscribe
                }

                update.id = 112
                update.position = 0
                update.action = VideoGroup.ACTION_REPLACE
                requireNotNull(view).update(update)
                requireNotNull(view).updatePosition(1)
            },
            { error -> Log.e(TAG, String.format("onSearchSubmit error: %s", error.message)) }
        )

        return true
    }

    // public void openChannel(Video item) { ... }

    fun openChannel(item: Video?) {
        extractChannelId(item) { channelId ->
            if (channelId == null) {
                return@extractChannelId
            }

            // Kept only when it opens: the channel shown might be another (e.g. its search, see getChannelId)
            ChildModeEntryPoint.from(context).checkChannel(context, channelId) {
                channelValue = item
                openChannelInt(channelId)
            }
        }
    }

    fun openChannel(channelId: String?) {
        if (channelId == null) {
            return
        }

        // Child mode keeps to the subscribed channels
        ChildModeEntryPoint.from(context).checkChannel(context, channelId) {
            // By its id alone: not the item another channel was opened from before (its id, name and subscription, see getChannelId)
            channelValue = null
            openChannelInt(channelId)
        }
    }

    private fun openChannelInt(channelId: String) {
        disposeActions()

        channelIdValue = channelId
        isSubscribedValue = null

        if (view != null) {
            requireNotNull(view).clear()
            updateRows(obtainChannelObservable(channelId))
            // Fix double results. Prevent from doing the same in onViewInitialized()
            // mChannelId = null;
        }

        startChannelView(channelId)
    }

    /**
     * Shows the channel page: on the NavHost when it handles it, else in its activity.
     */
    private fun startChannelView(channelId: String?) {
        val handler = openHandler
        if (handler != null && handler.invoke(channelId)) {
            return
        }

        viewManager.startView(ChannelView::class.java)
    }

    val channelIdProp: String? get() = if (channelValue != null && requireNotNull(channelValue).channelId != null) requireNotNull(channelValue).channelId else channelIdValue

    fun updateChannelId(channelId: String?) {
        channelIdValue = channelId
    }

    val channelProp: Video? get() = channelValue

    fun updateChannel(channel: Video?) {
        channelValue = channel
    }

    companion object {
        private const val TAG = "ChannelPresenter"

        fun canOpenChannel(item: Video?): Boolean {
            if (item == null) {
                return false
            }

            return item.videoId != null || item.channelId != null || item.belongsToChannelUploads()
        }
    }
}
