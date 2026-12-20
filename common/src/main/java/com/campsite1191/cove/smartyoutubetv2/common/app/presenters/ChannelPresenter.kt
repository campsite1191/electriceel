package com.campsite1191.cove.smartyoutubetv2.common.app.presenters

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import com.campsite1191.cove.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.sharedutils.helpers.MessageHelpers
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.VideoGroup
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.CollaboratorsPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.VideoActionPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.VideoMenuPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.VideoMenuPresenter.VideoMenuCallback
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.interfaces.VideoGroupPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.views.ChannelView
import com.campsite1191.cove.smartyoutubetv2.common.misc.BrowseProcessorManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.ChannelUploadsResolver
import com.campsite1191.cove.smartyoutubetv2.common.misc.ChildModeManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.HiddenVideoResolver
import com.campsite1191.cove.smartyoutubetv2.common.misc.SubscriptionsManager
import com.campsite1191.cove.smartyoutubetv2.common.utils.LoadingManager
import io.reactivex.Observable
import io.reactivex.disposables.Disposable
import java.util.ArrayList

class ChannelPresenter(context: Context?) : BasePresenter<ChannelView>(context), VideoGroupPresenter {
    private val mBrowseProcessor: BrowseProcessorManager = BrowseProcessorManager(context) { video -> syncItem(video) }
    private var mChannelId: String? = null
    private val mPendingGroups: MutableList<List<MediaGroup>> = ArrayList()
    private var mUpdateAction: Disposable? = null
    private var mScrollAction: Disposable? = null

    // Loads a row's next page before it's needed. Apart, so it never holds up the one the user waits for.
    private var mPreloadAction: Disposable? = null
    private var mSortIdx = 0
    private var mChannel: Video? = null

    // Whether the account is subscribed to the channel: as its page has it, or as it was changed here. Null until then.
    private var mIsSubscribed: Boolean? = null

    // Not disposed with the page: leaving it doesn't take the change back
    private var mSubscribeAction: Disposable? = null

    private fun interface OnChannelId {
        fun onChannelId(channelId: String?)
    }

    interface OnUploadsRow {
        fun onUploadsRow(row: Observable<MediaGroup>)
    }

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

        val channelId = mChannelId
        if (channelId != null) {
            view!!.clear()
            updateRows(obtainChannelObservable(channelId))
        } else if (mPendingGroups.isNotEmpty()) {
            view!!.clear()
            for (group in mPendingGroups) {
                updateRows(group)
            }
            mPendingGroups.clear()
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
        mChannelId = null
        mPendingGroups.clear()
        disposeActions()
    }

    override fun onVideoItemSelected(item: Video) {
        // NOP
    }

    override fun onVideoItemClicked(item: Video) {
        VideoActionPresenter.instance(context).apply(item)
    }

    override fun onVideoItemLongClicked(item: Video) {
        VideoMenuPresenter.instance(context!!).showMenu(item) { videoItem, action ->
            if (action == VideoMenuCallback.ACTION_HIDE) {
                removeItem(videoItem)
            }
        }
    }

    override fun onScrollEnd(item: Video) {
        val group = item.getGroup() ?: run {
            Log.e(TAG, "Can't scroll. Video group is null.")
            return
        }

        Log.d(TAG, "onScrollEnd: Group title: " + group.getTitle())

        continueGroup(group)
    }

    override fun onScrollNearEnd(item: Video) {
        val group = item.getGroup()
        if (group == null) {
            Log.e(TAG, "Can't scroll. Video or its group is null.")
            return
        }

        continueGroup(group, false)
    }

    override fun hasPendingActions(): Boolean = RxHelper.isAnyActionRunning(mScrollAction, mUpdateAction)

    /**
     * Whether the account is subscribed to the channel: as its page has it (or as it was changed here), before that as the item it
     * was opened from knows it (see VideoMenuPresenter.appendSubscribeButton)
     */
    val isSubscribed: Boolean
        get() {
            val channel = mChannel
            val isSubscribed = mIsSubscribed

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
        val channelId = getChannelId() ?: return

        val subscribe = !isSubscribed
        setSubscribed(subscribe)
        SubscriptionsManager.instance(context).onSubscriptionChanged(channelId, mChannel?.getAuthor(), subscribe)

        RxHelper.disposeActions(mSubscribeAction)
        mSubscribeAction = RxHelper.execute(
            if (subscribe) getMediaItemService().subscribeObserve(channelId) else getMediaItemService().unsubscribeObserve(channelId)
        )
    }

    private fun setSubscribed(subscribed: Boolean) {
        mIsSubscribed = subscribed

        // The channel's menu shows the same
        mChannel?.isSubscribed = subscribed
    }

    private fun disposeActions() {
        RxHelper.disposeActions(mUpdateAction, mScrollAction, mPreloadAction)
        getServiceManager().disposeActions()
        mSortIdx = 0
        mBrowseProcessor.dispose()
    }

    private fun updateRows(group: Observable<List<MediaGroup>>) {
        Log.d(TAG, "updateRows: Start loading...")

        disposeActions()

        view!!.showProgressBar(true)

        mUpdateAction = HiddenVideoResolver.resolveGroups(context, group, null)
            .subscribe(
                { groups -> updateRows(groups) },
                { error ->
                    Log.e(TAG, String.format("updateRows error: %s", error.message))
                    view!!.showProgressBar(false)
                },
                // Also with no rows at all (e.g. its page couldn't be read): the page shows, without the spinner
                {
                    if (view != null) {
                        view!!.showProgressBar(false)
                    }
                }
            )
    }

    fun obtainChannelObservable(channelId: String?): Observable<List<MediaGroup>> =
        getContentService().getChannelObserve(channelId)

    fun updateRows(mediaGroups: List<MediaGroup>) {
        if (view == null) { // starting from outside (e.g. MediaServiceManager)
            mChannelId = null
            mPendingGroups.add(mediaGroups)
            getViewManager().startView(ChannelView::class.java)
            return
        }

        // The view could be running in the background
        getViewManager().startView(ChannelView::class.java)

        for (mediaGroup in mediaGroups) {
            // Once: not over a change made meanwhile
            if (mIsSubscribed == null && mediaGroup.isChannelSubscribed != null) {
                setSubscribed(mediaGroup.isChannelSubscribed!!)
            }

            if (mediaGroup.mediaItems == null) {
                Log.e(TAG, "updateRowsHeader: MediaGroup is empty. Group Name: " + mediaGroup.title)
                continue
            }

            val group = VideoGroup.from(mediaGroup)
            view!!.update(group)
            mBrowseProcessor.process(group)
        }

        view!!.showProgressBar(false)
    }

    private fun continueGroup(group: VideoGroup) {
        continueGroup(group, true)
    }

    private fun continueGroup(group: VideoGroup?, showLoading: Boolean) {
        val runningAction = if (showLoading) mScrollAction else mPreloadAction
        val scrollInProgress = runningAction != null && !runningAction.isDisposed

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

        Log.d(TAG, "continueGroup: start continue group: " + group.getTitle())

        if (showLoading) {
            view!!.showProgressBar(true)
        }

        val mediaGroup = group.getMediaGroup()

        val action = HiddenVideoResolver.resolveGroup(context, getContentService().continueGroupObserve(mediaGroup), group.getSection())
            .subscribe(
                { continueMediaGroup ->
                    val newGroup = VideoGroup.from(group, continueMediaGroup)
                    view!!.update(newGroup)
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

        val rowName = context!!.getString(rowNameResId)

        val group = Helpers.removeIf(mediaGroups) { value -> rowName == value.title }

        if (group != null) {
            mediaGroups.addAll(0, group)
        }
    }

    fun clear() {
        mIsSubscribed = null
        if (view != null) {
            view!!.clear()
        }
        mChannel = null
        mChannelId = null
    }

    private fun extractChannelId(item: Video?, callback: OnChannelId) {
        if (item != null) {
            val channelId = item.channelId
            if (channelId != null) {
                callback.onChannelId(channelId)
            } else if (item.videoId != null) {
                LoadingManager.showLoading(context, true)
                getServiceManager().loadMetadata(item,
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
                ChannelUploadsResolver.resolve(context, item, object : ChannelUploadsResolver.Callback {
                    override fun onChannelId(channelId: String?) {
                        callback.onChannelId(channelId)
                    }

                    override fun onCollaborators(collaborators: List<Video>) {
                        // The channel picked is the one shown (see getChannel)
                        CollaboratorsPresenter.instance(context).pickChannel(collaborators, context!!.getString(R.string.open_channel)) { channel ->
                            AppDialogPresenter.instance(context).closeDialog()
                            openChannel(channel)
                        }
                    }
                })
            }
        }
    }

    fun onSearchSettingsClicked() {
        val sorting = getContentService().getChannelSortingOptionsObserve(getChannelId())
        sorting.subscribe(
            { items ->
                val dialogPresenter = AppDialogPresenter.instance(context)
                val options: MutableList<OptionItem> = ArrayList()
                var idx = 0
                for (group in items) {
                    val tempIdx = idx
                    options.add(
                        UiOptionItem.from(group.title) { _ ->
                            //dialogPresenter.closeDialog();
                            val continuation = getContentService().continueGroupObserve(group)
                            continuation.subscribe { mediaGroup ->
                                if (view == null) {
                                    return@subscribe
                                }

                                val replace = VideoGroup.from(mediaGroup)
                                replace.setId(144)
                                replace.setPosition(0)
                                replace.setAction(VideoGroup.ACTION_REPLACE)
                                view!!.update(replace)
                                //getView().setPosition(1);
                                mSortIdx = tempIdx
                            }
                        }
                    )
                    idx++
                }
                dialogPresenter.appendRadioCategory(context!!.getString(R.string.search_sorting), options)
                dialogPresenter.showDialog()
            },
            { error -> Log.e(TAG, String.format("onSearchSettingsClicked error: %s", error.message)) }
        )
    }

    fun onSearchSubmit(query: String?): Boolean {
        val search = getContentService().getChannelSearchObserve(getChannelId(), query)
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

                update.setId(112)
                update.setPosition(0)
                update.setAction(VideoGroup.ACTION_REPLACE)
                view!!.update(update)
                view!!.setPosition(1)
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
            ChildModeManager.instance(context).checkChannel(context, channelId) {
                mChannel = item
                openChannelInt(channelId)
            }
        }
    }

    fun openChannel(channelId: String?) {
        if (channelId == null) {
            return
        }

        // Child mode keeps to the subscribed channels
        ChildModeManager.instance(context).checkChannel(context, channelId) {
            // By its id alone: not the item another channel was opened from before (its id, name and subscription, see getChannelId)
            mChannel = null
            openChannelInt(channelId)
        }
    }

    private fun openChannelInt(channelId: String) {
        disposeActions()

        mChannelId = channelId
        mIsSubscribed = null

        if (view != null) {
            view!!.clear()
            updateRows(obtainChannelObservable(channelId))
            // Fix double results. Prevent from doing the same in onViewInitialized()
            //mChannelId = null;
        }

        getViewManager().startView(ChannelView::class.java)
    }

    fun getChannelId(): String? =
        if (mChannel != null && mChannel!!.channelId != null) mChannel!!.channelId else mChannelId

    fun setChannelId(channelId: String?) {
        mChannelId = channelId
    }

    fun getChannel(): Video? = mChannel

    fun setChannel(channel: Video?) {
        mChannel = channel
    }

    companion object {
        private const val TAG = "ChannelPresenter"

        @SuppressLint("StaticFieldLeak")
        private var sInstance: ChannelPresenter? = null

        @JvmStatic
        fun instance(context: Context?): ChannelPresenter {
            val current = sInstance ?: ChannelPresenter(context).also { sInstance = it }

            current.context = context

            return current
        }

        @JvmStatic
        fun canOpenChannel(item: Video?): Boolean {
            if (item == null) {
                return false
            }

            return item.videoId != null || item.channelId != null || item.belongsToChannelUploads()
        }
    }
}
