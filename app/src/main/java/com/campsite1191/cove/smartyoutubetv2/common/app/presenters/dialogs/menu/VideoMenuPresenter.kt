package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu

import android.content.Context
import android.util.Log
import com.campsite1191.cove.media.mediaserviceinterfaces.MediaItemService
import com.campsite1191.cove.media.mediaserviceinterfaces.data.FeedbackEndpoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.FeedbackReasons.FeedbackItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.media.mediaserviceinterfaces.data.PlaylistInfo
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.sharedutils.helpers.MessageHelpers
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.BrowseSection
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Playlist
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.VideoGroup
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.controllers.CommentsController
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.controllers.VideoStateController
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.manager.PlayerUI
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.service.VideoStateService
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.service.VideoStateService.State
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.BrowsePresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.ChannelPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.ChannelUploadsPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.PlaybackPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.AiSListReportPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.CollaboratorsPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.providers.ContextMenuManager
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.providers.ContextMenuProvider
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.settings.FilterExclusionSettingsPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.settings.KeywordFilterSettingsPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.views.ChannelUploadsView
import com.campsite1191.cove.smartyoutubetv2.common.app.views.PlaybackView
import com.campsite1191.cove.smartyoutubetv2.common.misc.BlockedChannelManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.CollaborationManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.KeywordFilter
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.NotInterestedManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.PlaylistOrderKeeper
import com.campsite1191.cove.smartyoutubetv2.common.misc.PlaylistSearch
import com.campsite1191.cove.smartyoutubetv2.common.misc.SubscriptionsManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.WatchLaterManager
import com.campsite1191.cove.smartyoutubetv2.common.prefs.BlockedChannelData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.GeneralData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.HiddenVideosData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.MainUIData
import com.campsite1191.cove.smartyoutubetv2.common.utils.AppDialogUtil
import com.campsite1191.cove.smartyoutubetv2.common.utils.ErrorMessages
import com.campsite1191.cove.smartyoutubetv2.common.utils.SimpleEditDialog
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import io.reactivex.Observable
import io.reactivex.disposables.Disposable
import java.lang.ref.WeakReference

class VideoMenuPresenter private constructor(context: Context) : BaseMenuPresenter(context) {
    private val mediaItemService: MediaItemService = YouTubeServiceManager.instance().getMediaItemService()
    private val dialogPresenter: AppDialogPresenter = AppDialogPresenter.instance(context)
    private val serviceManager: MediaServiceManager = MediaServiceManager.instance()
    private var notInterestedAction: Disposable? = null
    private var subscribeAction: Disposable? = null
    private var likeAction: Disposable? = null
    private var playlistsInfoAction: Disposable? = null
    private var video: Video? = null
    private var isNotInterestedButtonEnabled = false
    private var isNotRecommendChannelEnabled = false
    private var isBlockChannelEnabled = false
    private var isReportAiChannelEnabled = false
    private var isHideKeywordsEnabled = false
    private var isExcludeChannelFromHidingEnabled = false
    private var isRemoveFromHistoryButtonEnabled = false
    private var isHideButtonEnabled = false
    private var isOpenChannelButtonEnabled = false
    private var isOpenChannelUploadsButtonEnabled = false
    private var isSubscribeButtonEnabled = false
    private var isAddToWatchLaterButtonEnabled = false
    private var isLikeButtonEnabled = false
    private var isAddToPlaylistButtonEnabled = false
    private var isAddToRecentPlaylistButtonEnabled = false
    private var isReturnToBackgroundVideoEnabled = false
    private var isOpenPlaylistButtonEnabled = false
    private var isSearchPlaylistButtonEnabled = false
    private var isSearchHistoryButtonEnabled = false
    private var isSearchSubscriptionsButtonEnabled = false
    private var isSearchMyVideosButtonEnabled = false

    // The card is in the History section shown (see showMenu): not one of History's in the player
    private var isInHistorySection = false

    // The card is in the Subscriptions section shown: not one of a subscription group, of Notifications or in the player
    private var isInSubscriptionsSection = false

    // The card is in the Watch later section shown: not on the playlist screen or in the player
    private var isInWatchLaterSection = false

    // The card is in the My videos section shown: not in the player
    private var isInMyVideosSection = false
    private var isAddToPlaybackQueueButtonEnabled = false
    private var isPlayNextButtonEnabled = false
    private var isShowPlaybackQueueButtonEnabled = false
    private var isOpenDescriptionButtonEnabled = false
    private var isOpenCommentsButtonEnabled = false
    private var isPlayVideoButtonEnabled = false
    private var isRefreshSectionButtonEnabled = false
    private var isPlayVideoIncognitoButtonEnabled = false
    private var isPlayFromStartButtonEnabled = false
    private var isPlayAsRegularVideoButtonEnabled = false
    private var isPlaylistOrderButtonEnabled = false
    private var isMarkAsWatchedButtonEnabled = false
    private var callback: VideoMenuCallback? = null

    // MainUIData.MENU_VIDEOS until the card is known: read as the parent's constructor runs (see updateEnabledMenuItems)
    private var menu: Int = MainUIData.MENU_VIDEOS
    private var playlistInfos: List<PlaylistInfo>? = null
    private val menuMapping = HashMap<Long, MenuAction>()

    fun interface VideoMenuCallback {
        fun onItemAction(videoItem: Video, action: Int)

        companion object {
            @JvmField
            val ACTION_UNDEFINED = 0

            @JvmField
            val ACTION_UNSUBSCRIBE = 1

            @JvmField
            val ACTION_REMOVE = 2

            @JvmField
            val ACTION_REMOVE_FROM_PLAYLIST = 3

            @JvmField
            val ACTION_REMOVE_FROM_QUEUE = 4

            @JvmField
            val ACTION_ADD_TO_QUEUE = 5

            @JvmField
            val ACTION_PLAY_NEXT = 6

            @JvmField
            val ACTION_REMOVE_AUTHOR = 7

            @JvmField
            val ACTION_HIDE = 8 // hidden with Hide (see HiddenVideosData): it goes from where it's shown
        }
    }

    class MenuAction(private val action: Runnable, private val isAuthFlag: Boolean) {
        fun run() {
            action.run()
        }

        fun isAuth(): Boolean = isAuthFlag
    }

    init {
        initMenuMapping()
    }

    override fun getVideo(): Video? = video

    override fun getMenu(): Int = menu

    override fun getDialogPresenter(): AppDialogPresenter = dialogPresenter

    override fun getCallback(): VideoMenuCallback? = callback

    fun showMenu(video: Video?, callback: VideoMenuCallback?) {
        this.callback = callback
        showMenu(video)
    }

    fun showMenu(video: Video?) {
        if (video == null) {
            return
        }

        this.video = video
        videoHolder = WeakReference(video)

        val presenter = BrowsePresenter.instance(context)
        val inBrowse = presenter.inForeground()
        isInHistorySection = inBrowse && presenter.isHistorySection()
        isInSubscriptionsSection = inBrowse && presenter.isSubscriptionsSection()
        isInWatchLaterSection = inBrowse && presenter.isWatchLaterSection()
        isInMyVideosSection = inBrowse && presenter.isMyVideosSection()
        menu = getCardMenu(video, isInHistorySection, inBrowse && presenter.isPlaylistsSection())
        updateEnabledMenuItems()

        MediaServiceManager.instance().authCheck(
            { bootstrapPrepareAndShowDialogSigned() },
            { prepareAndShowDialogUnsigned() }
        )
    }

    private fun bootstrapPrepareAndShowDialogSigned() {
        playlistInfos = null
        RxHelper.disposeActions(playlistsInfoAction)
        if (isAddToRecentPlaylistButtonEnabled()) {
            playlistsInfoAction = mediaItemService.getPlaylistsInfoObserve(video?.videoId)
                .subscribe(
                    { videoPlaylistInfos ->
                        playlistInfos = videoPlaylistInfos
                        prepareAndShowDialogSigned()
                    },
                    { error -> Log.e(TAG, String.format("Add to recent playlist error: %s", error?.message)) }
                )
        } else {
            prepareAndShowDialogSigned()
        }
    }

    private fun prepareAndShowDialogSigned() {
        if (context == null) {
            return
        }

        appendReturnToBackgroundVideoButton()

        for (menuItem in MainUIData.instance(context).getMenuItemsOrdered(menu)) {
            menuMapping[menuItem]?.run()
        }

        if (!dialogPresenter.isEmpty()) {
            val title = video?.title
            // No need to add author because: 1) This could be a channel card. 2) This info isn't so important.
            dialogPresenter.showDialog(title)
        }
    }

    private fun prepareAndShowDialogUnsigned() {
        if (context == null) {
            return
        }

        appendReturnToBackgroundVideoButton()

        for (menuItem in MainUIData.instance(context).getMenuItemsOrdered(menu)) {
            val menuAction = menuMapping[menuItem]
            if (menuAction != null && !menuAction.isAuth()) {
                menuAction.run()
            }
        }

        if (!dialogPresenter.isEmpty()) {
            val title = video?.title
            dialogPresenter.showDialog(title)
        }
    }

    private fun appendAddToWatchLaterButton() {
        val video = video ?: return

        if (!isAddToWatchLaterButtonEnabled || !video.hasVideo() || video.isPlaylistAsChannel()) {
            return
        }

        val manager = WatchLaterManager.instance(context)
        val isWatchLaterPlaylist = WatchLaterManager.isWatchLaterPlaylist(video.getGroup(), video)
        // A card of the playlist itself is in it, unless the list the app keeps says it went (e.g. removed from the player)
        val isInWatchLater = if (manager.isListKnown()) manager.isInWatchLater(video.videoId) else isWatchLaterPlaylist

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(
                requireContext().getString(if (isInWatchLater) R.string.remove_video_to_watch_later else R.string.add_video_to_watch_later)
            ) {
                // The card leaves the playlist at once, as with the other playlists (see addRemoveFromPlaylist)
                if (isInWatchLater && isWatchLaterPlaylist && callback != null) {
                    callback?.onItemAction(video, VideoMenuCallback.ACTION_REMOVE_FROM_PLAYLIST)
                }
                MediaServiceManager.instance().addRemoveFromWatchLaterPlaylist(
                    video, !isInWatchLater
                ) { error: Throwable? -> MessageHelpers.showLongMessage(context, ErrorMessages.describe(error)) }
                dialogPresenter.closeDialog()
            }
        )
    }

    private fun appendLikeButton() {
        val video = video ?: return

        if (!isLikeButtonEnabled || !video.hasVideo()) {
            return
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.like_remove_like)) {
                dialogPresenter.closeDialog()
                // The card doesn't know whether the video is liked: only its metadata does
                MessageHelpers.showMessage(context, R.string.wait_data_loading)
                serviceManager.loadMetadata(video, { metadata -> toggleLike(video, metadata) },
                    { error: Throwable? -> MessageHelpers.showLongMessage(context, ErrorMessages.describe(error)) }, null
                )
            }
        )
    }

    private fun toggleLike(video: Video, metadata: MediaItemMetadata) {
        val isLiked = metadata.likeStatus == MediaItemMetadata.LIKE_STATUS_LIKE
        val item: MediaItem = video.mediaItem ?: video.toMediaItem()

        RxHelper.disposeActions(likeAction)

        likeAction = RxHelper.execute(
            if (isLiked) mediaItemService.removeLikeObserve(item) else mediaItemService.setLikeObserve(item),
            { error: Throwable? -> MessageHelpers.showLongMessage(context, ErrorMessages.describe(error)) },
            { MessageHelpers.showMessage(context, if (isLiked) R.string.action_like_unset else R.string.action_like) }
        )
    }

    private fun appendAddToPlaylistButton() {
        val video = video ?: return

        if (!isAddToPlaylistButtonEnabled || !video.hasVideo() || video.isPlaylistAsChannel()) {
            return
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.dialog_add_to_playlist)) {
                AppDialogUtil.showAddToPlaylistDialog(requireContext(), video, callback)
            }
        )
    }

    private fun appendAddToRecentPlaylistButton() {
        if (!isAddToRecentPlaylistButtonEnabled()) {
            return
        }

        val playlistId = GeneralData.instance(context).getLastPlaylistId()
        val playlistTitle = GeneralData.instance(context).getLastPlaylistTitle()

        if (playlistId == null || playlistTitle == null) {
            return
        }

        appendSimpleAddToRecentPlaylistButton(playlistId, playlistTitle)
    }

    private fun isAddToRecentPlaylistButtonEnabled(): Boolean {
        val video = video
        return isAddToPlaylistButtonEnabled && isAddToRecentPlaylistButtonEnabled && video != null && video.hasVideo()
    }

    private fun appendSimpleAddToRecentPlaylistButton(playlistId: String, playlistTitle: String) {
        val playlistInfos = playlistInfos ?: return

        var isSelected = false
        for (playlistInfo in playlistInfos) {
            if (playlistInfo.playlistId == playlistId) {
                isSelected = playlistInfo.isSelected
                break
            }
        }
        val add = !isSelected
        dialogPresenter.appendSingleButton(
            UiOptionItem.from(
                requireContext().getString(
                    if (add) R.string.dialog_add_to else R.string.dialog_remove_from, playlistTitle
                )
            ) {
                addRemoveFromPlaylist(playlistId, playlistTitle, add)
            }
        )
    }

    private fun appendOpenChannelButton() {
        val video = video ?: return

        if (!isOpenChannelButtonEnabled) {
            return
        }

        // A special type of channels that work as playlist is opened with Open playlist (see appendOpenPlaylistButton)
        if (!ChannelPresenter.canOpenChannel(video) || video.isPlaylistAsChannel()) {
            return
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.open_channel)) {
                MediaServiceManager.chooseChannelPresenter(context, video)
                dialogPresenter.closeDialog()
            }
        )
    }

    private fun appendOpenPlaylistButton() {
        val video = video ?: return

        if (!isOpenPlaylistButtonEnabled) {
            return
        }

        // Special type of channels that work as playlist (e.g. the cards of the Playlists section): opened as a channel
        if (video.isPlaylistAsChannel() && ChannelPresenter.canOpenChannel(video)) {
            dialogPresenter.appendSingleButton(
                UiOptionItem.from(requireContext().getString(R.string.open_playlist)) {
                    MediaServiceManager.chooseChannelPresenter(context, video)
                    dialogPresenter.closeDialog()
                }
            )
            return
        }

        // Check view to allow open playlist in grid
        if (!video.hasPlaylist() ||
            (getViewManager().topView == ChannelUploadsView::class.java && video.belongsToSamePlaylistGroup())
        ) {
            return
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.open_playlist)) {
                ChannelUploadsPresenter.instance(context).openChannel(video)
            }
        )
    }

    /**
     * Of a card of a playlist that can be searched (see PlaylistSearch): where Open playlist opens it, and on its own screen. The
     * search box of the modern skin does the same on that screen; the classic skin has only this.<br></br>
     * A card of the Watch later section searches the section in place (#196), as its search box does (see
     * BrowsePresenter.searchSection), rather than opening Watch later on the playlist screen.
     */
    private fun appendSearchPlaylistButton() {
        val video = video ?: return

        if (!isSearchPlaylistButtonEnabled || PlaylistSearch.getSearchablePlaylistId(video) == null) {
            return
        }

        if (isInWatchLaterSection &&
            WatchLaterManager.WATCH_LATER_PLAYLIST_ID == PlaylistSearch.getSearchablePlaylistId(video) &&
            BrowsePresenter.instance(context).canSearchSection()
        ) {
            appendSearchSectionButton(true, R.string.search_in_playlist, R.string.search_box_watch_later)
            return
        }

        if (!(video.isPlaylistAsChannel() && ChannelPresenter.canOpenChannel(video)) && !video.hasPlaylist()) {
            return
        }

        val uploads = ChannelUploadsPresenter.instance(context)
        // The query of the results of its playlist shown, to change it. Not by the top view: this menu is on top.
        val query =
            if (PlaylistSearch.getSearchablePlaylistId(video) == PlaylistSearch.getSearchablePlaylistId(uploads.getChannel())) {
                uploads.searchQuery
            } else {
                null
            }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.search_in_playlist)) {
                dialogPresenter.closeDialog()
                SimpleEditDialog.showSearch(context, requireContext().getString(R.string.search_in_playlist), query) { newQuery ->
                    uploads.searchPlaylist(video, newQuery)
                    true
                }
            }
        )
    }

    /**
     * Of a card of the History section shown (#187): its videos and shorts whose title or channel has the words (see
     * BrowsePresenter.searchSection), in place of its cards. The mic and the search box of the modern skins do the same there, the
     * search button of the classic one too. Named as the search box: Search history (see BrowsePresenter.getSectionSearchName).
     */
    private fun appendSearchHistoryButton() {
        appendSearchSectionButton(isSearchHistoryButtonEnabled && isInHistorySection, R.string.search_box_history)
    }

    /**
     * Of a card of the Subscriptions section shown, as Search history is of History's
     */
    private fun appendSearchSubscriptionsButton() {
        appendSearchSectionButton(isSearchSubscriptionsButtonEnabled && isInSubscriptionsSection, R.string.search_box_subscriptions)
    }

    /**
     * Of a card of the My videos section shown (#197), as Search history is of History's
     */
    private fun appendSearchMyVideosButton() {
        appendSearchSectionButton(isSearchMyVideosButtonEnabled && isInMyVideosSection, R.string.search_box_my_videos)
    }

    private fun appendSearchSectionButton(isShown: Boolean, titleResId: Int) {
        appendSearchSectionButton(isShown, titleResId, titleResId)
    }

    /**
     * @param labelResId the button's text
     * @param titleResId the keyboard's
     */
    private fun appendSearchSectionButton(isShown: Boolean, labelResId: Int, titleResId: Int) {
        val browse = BrowsePresenter.instance(context)

        if (!isShown || !browse.canSearchSection()) {
            return
        }

        // The query of the results shown, to change it
        val query = browse.getSectionSearchQuery()
        val title = requireContext().getString(titleResId)

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(labelResId)) {
                dialogPresenter.closeDialog()
                SimpleEditDialog.showSearch(context, title, query) { newQuery ->
                    browse.searchSection(newQuery)
                    true
                }
            }
        )
    }

    private fun appendOpenChannelUploadsButton() {
        val video = video ?: return

        if (!isOpenChannelUploadsButtonEnabled) {
            return
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.open_channel_uploads)) {
                ChannelUploadsPresenter.instance(context).openChannel(video)
            }
        )
    }

    private fun appendNotInterestedButton() {
        val video = video ?: return
        val feedbackEndpoint = getFeedbackEndpoint()

        val isSubscriptionsFeed = isSubscriptionsFeedCard()

        // The own token of a card of Subscriptions or of a subscription group isn't "Not interested" (see getFeedbackEndpoint)
        if (video.mediaItem == null ||
            (feedbackEndpoint == null && (isSubscriptionsFeed || video.mediaItem?.feedbackToken == null))
        ) {
            return
        }

        if (!hasNotInterested(video, isSubscriptionsFeed) || !isNotInterestedButtonEnabled) {
            return
        }

        RxHelper.disposeActions(notInterestedAction)

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.not_interested)) {
                if (feedbackEndpoint == null) {
                    markAsNotInterested(video.mediaItem?.feedbackToken)
                } else {
                    notInterestedAction = mediaItemService.getFeedbackTokensObserve(feedbackEndpoint)
                        .subscribe(
                            { tokens ->
                                if (tokens.size == 2) {
                                    markAsNotInterested(tokens[0])
                                }
                            },
                            { error -> Log.e(TAG, String.format("Mark as 'not interested' error: %s", error?.message)) }
                        )
                }
            }
        )
    }

    private fun markAsNotInterested(feedbackToken: String?) {
        notInterestedAction = mediaItemService.getFeedbackReasonsObserve(feedbackToken)
            .subscribe(
                { reasons ->
                    removeFromSubscriptionsFeed()

                    val items = reasons.items
                    if (items != null) {
                        for (item in items) {
                            dialogPresenter.appendSingleButton(
                                UiOptionItem.from(item.title) {
                                    RxHelper.execute(mediaItemService.markAsNotInterestedObserve(item.token))
                                    removeSuggestedItemAndClose()
                                }
                            )
                        }
                        dialogPresenter.showDialog(reasons.title)
                    } else {
                        removeSuggestedItemAndClose()
                    }
                },
                { error -> Log.e(TAG, String.format("Mark as 'not interested' error: %s", error?.message)) }
            )
    }

    /**
     * Marked "Not interested" in Subscriptions: YouTube takes it out of the feed too, with the card's own feedback (YouTube's Hide).
     * In a subscription group it stays gone too, hidden as with Hide (see hideFromSubscriptionGroups).
     */
    private fun removeFromSubscriptionsFeed() {
        val video = video ?: return

        if (hideFromSubscriptionGroups(requireContext(), video)) {
            return
        }

        val mediaItem = video.mediaItem
        if (!video.belongsToSubscriptions() || mediaItem == null || mediaItem.feedbackToken == null) {
            return
        }

        RxHelper.execute(mediaItemService.markAsNotInterestedObserve(mediaItem.feedbackToken))
    }

    /**
     * A card of Subscriptions, of a subscription group or of their rows of Home
     */
    private fun isSubscriptionsFeedCard(): Boolean {
        val video = video
        return video != null && (video.belongsToSubscriptions() || video.belongsToSubscriptionGroup())
    }

    /**
     * The sections loaded like Home (e.g. Gaming) don't send the feedback, so their videos get the one of the Home context menu.
     * So do the videos of Subscriptions, whose own feedback is the removal from there (see removeFromSubscriptionsFeed), and of the
     * subscription groups, which are of the channels' playlists.
     * Not the playlists: their video id is the first video's, so the feedback would be about it.
     */
    private fun getFeedbackEndpoint(): FeedbackEndpoint? {
        val video = video ?: return null
        val mediaItem = video.mediaItem ?: return null

        val isHomeFeedback = video.hasVideo() && mediaItem.type == MediaItem.TYPE_VIDEO

        if (isSubscriptionsFeedCard()) {
            return if (isHomeFeedback) mediaItemService.getHomeFeedbackEndpoint(video.videoId) else null
        }

        if (mediaItem.feedbackEndpoint != null || mediaItem.feedbackToken != null || mediaItem.feedbackToken2 != null ||
            !video.belongsToHomeLikeSection() || !isHomeFeedback
        ) {
            return mediaItem.feedbackEndpoint
        }

        return mediaItemService.getHomeFeedbackEndpoint(video.videoId)
    }

    private fun removeSuggestedItemAndClose() {
        // Before the callback: the same video goes from the other rows too
        NotInterestedManager.instance().addVideo(video)

        val callback = callback
        if (callback != null) {
            callback.onItemAction(checkNotNull(video), VideoMenuCallback.ACTION_REMOVE)
        } else {
            MessageHelpers.showMessage(context, R.string.you_wont_see_this_video)
        }
        dialogPresenter.closeDialog()
    }

    private fun appendNotRecommendChannelButton() {
        val video = video ?: return
        val feedbackEndpoint = getFeedbackEndpoint()
        val mediaItem = video.mediaItem ?: return

        if (mediaItem.feedbackToken2 == null && feedbackEndpoint == null) {
            return
        }

        if ((!video.belongsToHomeLikeSection() && !video.belongsToShorts()) || !isNotRecommendChannelEnabled) {
            return
        }

        RxHelper.disposeActions(notInterestedAction)

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.not_recommend_channel)) {
                if (feedbackEndpoint == null) {
                    markAsNotRecommendChannel(video, mediaItem.feedbackToken2)
                } else {
                    notInterestedAction = mediaItemService.getFeedbackTokensObserve(feedbackEndpoint)
                        .subscribe(
                            { tokens ->
                                if (tokens.size == 2) {
                                    markAsNotRecommendChannel(video, tokens[1])
                                }
                            },
                            { error -> Log.e(TAG, String.format("Mark as 'not interested' error: %s", error?.message)) }
                        )
                }
            }
        )
    }

    private fun markAsNotRecommendChannel(video: Video, feedbackToken2: String?) {
        notInterestedAction = mediaItemService.markAsNotInterestedObserve(feedbackToken2)
            .subscribe(
                { },
                { error -> Log.e(TAG, String.format("Mark as 'not interested' error: %s", error?.message)) },
                {
                    // Before the callback: the channel's videos go from the other rows too
                    NotInterestedManager.instance().addChannel(video)

                    val callback = callback
                    if (callback != null) {
                        callback.onItemAction(video, VideoMenuCallback.ACTION_REMOVE)
                    } else {
                        MessageHelpers.showMessage(context, R.string.you_wont_see_this_video)
                    }
                }
            )
        dialogPresenter.closeDialog()
    }

    private fun appendBlockChannelButton() {
        val video = video ?: return

        if (video.isChapter || !isBlockChannelEnabled) {
            return
        }

        if (video.getAuthor() == null) {
            return
        }

        // A card that has the channel name alone (e.g. of Home) by the channel its video has
        val blockedChannelManager = BlockedChannelManager.instance(context)
        val isBlocked = blockedChannelManager.isBlocked(video)

        val buttonText = if (isBlocked) {
            requireContext().getString(R.string.dialog_unblock_channel)
        } else {
            requireContext().getString(R.string.dialog_block_channel)
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(buttonText) {
                // The menu may be shown for another video by the time a collaboration's channels are known
                val callback = callback

                if (isBlocked) {
                    blockedChannelManager.unblock(video)
                    onBlockChanged(video, callback, R.string.channel_unblocked)
                } else {
                    blockChannel(video, callback)
                }
            }
        )
    }

    /**
     * A collaboration's channel is picked first, among its channels (see CollaboratorsPresenter.pickChannel): the one picked is
     * blocked, not the uploader alone. A card tells its channels with its metadata only.
     */
    private fun blockChannel(video: Video, callback: VideoMenuCallback?) {
        if (video.hasCollaborators()) {
            pickChannelToBlock(video, video.collaborators, callback)
            return
        }

        if (!video.hasVideo() || !(video.isCollaboration || CollaborationManager.isCandidate(video.getAuthor()))) {
            blockVideoChannel(video, callback)
            return
        }

        MessageHelpers.showMessage(context, R.string.wait_data_loading)
        serviceManager.loadMetadata(video, { metadata ->
            val channels = Video.fromCollaborators(metadata.collaborators)

            if (channels.isEmpty()) {
                blockVideoChannel(video, callback) // one channel's, e.g. "Dan and Phil"
            } else {
                pickChannelToBlock(video, channels, callback)
            }
        }, { blockVideoChannel(video, callback) }, null) // as before the channels were picked
    }

    private fun blockVideoChannel(video: Video, callback: VideoMenuCallback?) {
        BlockedChannelManager.instance(context).block(video)
        onBlockChanged(video, callback, R.string.channel_blocked)
    }

    private fun pickChannelToBlock(video: Video, channels: List<Video>, callback: VideoMenuCallback?) {
        CollaboratorsPresenter.instance(context).pickChannel(
            channels,
            requireContext().getString(R.string.dialog_block_channel)
        ) { channel ->
            // By its id: the collaborations it's in go too (see BlockedChannelManager.isBlocked)
            BlockedChannelManager.instance(context).block(channel)
            onBlockChanged(video, callback, R.string.channel_blocked)
        }
    }

    private fun onBlockChanged(video: Video, callback: VideoMenuCallback?, messageResId: Int) {
        MessageHelpers.showMessage(context, messageResId)

        if (callback != null) {
            callback.onItemAction(video, VideoMenuCallback.ACTION_REMOVE)
        }
        dialogPresenter.closeDialog()
        showHideBlockedChannelsSection(BlockedChannelData.instance(context))
    }

    /**
     * To AiSList, with the video as the evidence (see AiSListReportPresenter)
     */
    private fun appendReportAiChannelButton() {
        val video = video ?: return

        if (video.isChapter || !video.hasVideo() || !isReportAiChannelEnabled) {
            return
        }

        val callback = callback

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.report_ai_channel)) {
                AiSListReportPresenter.instance(requireContext()).report(video) {
                    // Blocked too: the video goes now, as with Block the channel
                    callback?.onItemAction(video, VideoMenuCallback.ACTION_REMOVE)
                }
            }
        )
    }

    /**
     * The words of the title to hide the videos with (see KeywordFilter)
     */
    private fun appendHideKeywordsButton() {
        val video = video ?: return

        if (video.isChapter || !video.hasVideo() || !isHideKeywordsEnabled) {
            return
        }

        val words = KeywordFilter.getTitleWords(video.title)

        if (words.isEmpty()) {
            return
        }

        val callback = callback
        val title = requireContext().getString(R.string.keyword_filter_hide_words)

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(title) {
                KeywordFilterSettingsPresenter.instance(requireContext()).showWords(title, words) {
                    // Like Block channel: the video goes now, and so do the others with the word, on every screen (see ShownVideoFilter)
                    val group = video.getGroup()

                    if (callback != null && group != null && group.hasHiddenKeyword(video)) {
                        callback.onItemAction(video, VideoMenuCallback.ACTION_REMOVE)
                    }
                }
            }
        )
    }

    /**
     * The filters of Hide or mark content set to hide that the channel is excluded from: its videos are marked instead.
     * On any card of the channel: its hidden videos have none (see FilterExclusionSettingsPresenter).
     */
    private fun appendExcludeChannelFromHidingButton() {
        val video = video ?: return

        if (video.isChapter || video.isShow || !isExcludeChannelFromHidingEnabled) {
            return
        }

        // A video or a channel. A playlist card would give its own title as the channel.
        if (!video.hasVideo() && (!video.isChannel() || video.isPlaylistAsChannel())) {
            return
        }

        val channelId = video.channelId ?: return
        val channelName = video.getAuthor()

        if (channelName == null || FilterExclusionSettingsPresenter.getHidingFilters(requireContext()).isEmpty()) {
            return
        }

        val context = requireContext()
        val group = video.getGroup()
        // A section is loaded again, for the videos to show or go. Search and the channel pages have them on their next load.
        val onChanged = if (group != null && group.getSection() != null) {
            Runnable { BrowsePresenter.instance(context).refresh(false) }
        } else {
            null
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.exclude_channel_from_hiding)) {
                FilterExclusionSettingsPresenter.instance(requireContext()).show(channelId, channelName, onChanged)
            }
        )
    }

    private fun showHideBlockedChannelsSection(blockedChannelData: BlockedChannelData) {
        if (blockedChannelData.getChannelCount() == 1) { // show on add first channel
            BrowsePresenter.instance(context).enableSection(MediaGroup.TYPE_BLOCKED_CHANNELS, true)
        } else if (blockedChannelData.isEmpty) { // hide on remove all
            BrowsePresenter.instance(context).enableSection(MediaGroup.TYPE_BLOCKED_CHANNELS, false)
        }
    }

    private fun appendRemoveFromHistoryButton() {
        val video = video ?: return

        if (!video.belongsToHistory() || !isRemoveFromHistoryButtonEnabled) {
            return
        }

        RxHelper.disposeActions(notInterestedAction)

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.remove_from_history)) {
                val mediaItem = video.mediaItem

                if (mediaItem == null || mediaItem.feedbackToken == null) {
                    onRemoveFromHistoryDone()
                } else {
                    notInterestedAction = mediaItemService.markAsNotInterestedObserve(mediaItem.feedbackToken)
                        .subscribe(
                            { },
                            { error -> Log.e(TAG, String.format("Remove from history error: %s", error?.message)) },
                            { onRemoveFromHistoryDone() }
                        )
                }
                dialogPresenter.closeDialog()
            }
        )
    }

    private fun onRemoveFromHistoryDone() {
        val video = video ?: return

        val callback = callback
        if (callback != null) {
            callback.onItemAction(video, VideoMenuCallback.ACTION_REMOVE)
        } else {
            MessageHelpers.showMessage(context, R.string.removed_from_history)
        }
        VideoStateService.instance(context)?.removeByVideoId(video.videoId)
    }

    /**
     * The app's own, kept on the device (see HiddenVideosData): hidden from every section, shown again from the Unhide section.
     * There it's Unhide, whatever the menu has: that's what the section is for. Not in a playlist or on a channel page, which keep
     * it (see VideoGroup.getHiddenVideosSection(Video)).
     */
    private fun appendHideButton() {
        val video = video ?: return
        val group = video.getGroup() // read once: a weak reference

        if (group == null || !VideoGroup.isHideableCard(video)) {
            return
        }

        val data = HiddenVideosData.instance(context)

        if (video.belongsToHiddenVideos()) {
            dialogPresenter.appendSingleButton(
                UiOptionItem.from(requireContext().getString(R.string.unhide)) {
                    data.unhide(video.videoId)
                    callback?.onItemAction(video, VideoMenuCallback.ACTION_REMOVE)
                    dialogPresenter.closeDialog()
                }
            )
            return
        }

        val sectionId = group.getHiddenVideosSection(video)

        if (!isHideButtonEnabled || !HiddenVideosData.isSupportedSection(sectionId)) {
            return
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.hide_local)) {
                data.hide(sectionId, getHiddenVideosSectionTitle(group), video)
                callback?.onItemAction(video, VideoMenuCallback.ACTION_HIDE)
                dialogPresenter.closeDialog()
            }
        )
    }

    /**
     * For the row of the Unhide section of a pinned section (e.g. a channel) that's gone from the sidebar. The section's title, but
     * for the subscription groups, which are one row. Not BrowseSection.isDefault: the hash id of a pinned one can be negative.
     */
    private fun getHiddenVideosSectionTitle(group: VideoGroup): String? {
        val section: BrowseSection = group.getSection() ?: return null

        return if (!section.isChannelGroup()) section.getTitle() else null
    }

    private fun appendMarkAsWatchedButton() {
        val video = video ?: return

        if (!video.hasVideo() || !isMarkAsWatchedButtonEnabled) {
            return
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.mark_as_watched)) {
                MediaServiceManager.instance().updateHistory(video, video.getDurationMs())
                video.markFullyViewed()
                VideoStateService.instance(context)?.save(State(video, video.getDurationMs()))
                Playlist.instance().sync(video)
                dialogPresenter.closeDialog()
            }
        )
    }

    private fun appendOpenDescriptionButton() {
        val video = video ?: return

        if (!isOpenDescriptionButtonEnabled || video.videoId == null) {
            return
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.action_video_info)) {
                MessageHelpers.showMessage(context, R.string.wait_data_loading)
                serviceManager.loadMetadata(video, { metadata ->
                    val description = metadata.description
                    if (description != null) {
                        showLongTextDialog(description)
                    } else {
                        serviceManager.loadFormatInfo(video, { formatInfo ->
                            val newDescription = formatInfo.description
                            if (newDescription != null) {
                                showLongTextDialog(newDescription)
                            } else {
                                MessageHelpers.showMessage(context, R.string.description_not_found)
                            }
                        })
                    }
                })
            }
        )
    }

    private fun appendOpenCommentsButton() {
        val video = video ?: return

        if (!isOpenCommentsButtonEnabled || video.videoId == null || video.isLive || video.isUpcoming) {
            return
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.open_comments)) {
                MessageHelpers.showMessage(context, R.string.wait_data_loading)
                serviceManager.loadMetadata(video, { metadata ->
                    val controller = CommentsController(requireContext(), metadata)
                    controller.onButtonClicked(R.id.action_chat, PlayerUI.BUTTON_ON)
                })
            }
        )
    }

    private fun appendPlayVideoButton() {
        val video = video ?: return

        if (!isPlayVideoButtonEnabled || video.videoId == null) {
            return
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.play_video)) {
                PlaybackPresenter.instance(context).openVideo(video)
                dialogPresenter.closeDialog()
            }
        )
    }

    /**
     * Refresh section, as in the menu of a section of the sidebar (see SectionMenuPresenter): the section shown is loaded again.
     * Only for a card of that section, one of the browse view: search, a channel and the player have no section to refresh.
     */
    private fun appendRefreshSectionButton() {
        if (!isRefreshSectionButtonEnabled) {
            return
        }

        val presenter = BrowsePresenter.instance(context)

        if (!presenter.inForeground() || presenter.currentSection == null) {
            return
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.refresh_section)) {
                BrowsePresenter.instance(context).refresh()
                dialogPresenter.closeDialog()
            }
        )
    }

    private fun appendPlayVideoIncognitoButton() {
        val video = video ?: return

        if (!isPlayVideoIncognitoButtonEnabled || video.videoId == null) {
            return
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.play_video_incognito)) {
                video.incognito = true
                PlaybackPresenter.instance(context).openVideo(video)
                dialogPresenter.closeDialog()
            }
        )
    }

    private fun appendPlayFromStartButton() {
        val video = video ?: return

        if (!isPlayFromStartButtonEnabled || video.videoId == null) {
            return
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.play_from_start)) {
                VideoStateService.instance(context)?.save(State(video, 0))
                // The saved position isn't enough: a live stream drops it and opens at the live edge,
                // and the video already in the player saves its own position over it on open.
                video.pendingPosMs = VideoStateController.START_POSITION_MS
                PlaybackPresenter.instance(context).openVideo(video)
                dialogPresenter.closeDialog()
            }
        )
    }

    /**
     * A Short in the player of the other videos, not the one of the Shorts (issue #133). Only on a Short's card: any other is a regular
     * video already.
     */
    private fun appendPlayAsRegularVideoButton() {
        val video = video ?: return

        if (!isPlayAsRegularVideoButtonEnabled || video.videoId == null || !video.isShorts) {
            return
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.play_as_regular_video)) {
                PlaybackPresenter.instance(context).openVideo(asRegularVideo(video))
                dialogPresenter.closeDialog()
            }
        )
    }

    private fun showLongTextDialog(description: String) {
        val video = video ?: return

        dialogPresenter.appendLongTextCategory(video.title, UiOptionItem.from(description))
        dialogPresenter.showDialog(video.title)
    }

    private fun appendSubscribeButton() {
        if (!isSubscribeButtonEnabled) {
            return
        }

        val video = video ?: return

        if (video.isPlaylistAsChannel() || (!video.isChannel() && !video.hasVideo())) {
            return
        }

        // A playlist (e.g. one of the Playlists section) is opened as channel uploads too, and its videos are of any channel. Assumed
        // subscribed, the item offered Unsubscribe every time it was opened, whatever the last press had done.
        video.isSubscribed = video.isSubscribed || video.belongsToSubscriptions() ||
            (video.belongsToChannelUploads() && !video.hasPlaylist())

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(
                requireContext().getString(
                    if (video.isSynced || video.isSubscribed || (!getSignInService().isSigned() && video.channelId != null)) {
                        if (video.isSubscribed) R.string.unsubscribe_from_channel else R.string.subscribe_to_channel
                    } else {
                        R.string.subscribe_unsubscribe_from_channel
                    }
                )
            ) { toggleSubscribe() }
        )
    }

    private fun appendReturnToBackgroundVideoButton() {
        if (!isReturnToBackgroundVideoEnabled || !PlaybackPresenter.instance(context).isRunningInBackground()) {
            return
        }

        dialogPresenter.appendSingleButton(
            // Assume that the Playback view already blocked and remembered.
            UiOptionItem.from(requireContext().getString(R.string.return_to_background_video)) {
                getViewManager().startView(PlaybackView::class.java)
            }
        )
    }

    private fun appendAddToPlaybackQueueButton() {
        if (!isAddToPlaybackQueueButtonEnabled) {
            return
        }

        val video = video ?: return

        if (!video.hasVideo()) {
            return
        }

        val playlist = Playlist.instance()

        // Remain ability to reorder already added video (e.g. move to the top)
        val all = playlist.getAll()
        if (all.isNotEmpty() && video == all[all.size - 1]) {
            return
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.add_to_playback_queue)) {
                video.fromQueue = true
                video.isQueued = true
                playlist.add(video)
                callback?.onItemAction(video, VideoMenuCallback.ACTION_ADD_TO_QUEUE)

                closeDialog()
                MessageHelpers.showMessage(
                    context, String.format(
                        "%s: %s",
                        video.getAuthor(),
                        requireContext().getString(R.string.added_to_playback_queue)
                    )
                )
            }
        )
    }

    private fun appendRemoveFromPlaybackQueueButton() {
        if (!isAddToPlaybackQueueButtonEnabled) {
            return
        }

        val video = video ?: return

        if (!video.hasVideo()) {
            return
        }

        val playlist = Playlist.instance()

        if (!playlist.contains(video)) {
            return
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.remove_from_playback_queue)) {
                video.fromQueue = false
                video.isQueued = false
                playlist.remove(video)
                callback?.onItemAction(video, VideoMenuCallback.ACTION_REMOVE_FROM_QUEUE)

                closeDialog()
                MessageHelpers.showMessage(
                    context, String.format(
                        "%s: %s",
                        video.getAuthor(),
                        requireContext().getString(R.string.removed_from_playback_queue)
                    )
                )
            }
        )
    }

    private fun appendPlayNextButton() {
        if (!isPlayNextButtonEnabled) {
            return
        }

        val video = video ?: return

        if (!video.hasVideo()) {
            return
        }

        val playlist = Playlist.instance()

        if (Helpers.equals(playlist.getNext(), video)) {
            return
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.play_next)) {
                video.fromQueue = true
                video.isQueued = true
                playlist.next(video)
                callback?.onItemAction(video, VideoMenuCallback.ACTION_PLAY_NEXT)

                closeDialog()
                MessageHelpers.showMessage(
                    context, String.format(
                        "%s: %s",
                        video.getAuthor(),
                        requireContext().getString(R.string.play_next)
                    )
                )
            }
        )
    }

    private fun appendShowPlaybackQueueButton() {
        if (!isShowPlaybackQueueButtonEnabled) {
            return
        }

        val video = video ?: return

        if (!video.hasVideo()) {
            return
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.action_playback_queue)) {
                AppDialogUtil.showPlaybackQueueDialog(requireContext()) { video -> PlaybackPresenter.instance(context).openVideo(video) }
            }
        )
    }

    private fun appendPlaylistOrderButton() {
        if (!isPlaylistOrderButtonEnabled) {
            return
        }

        val presenter = BrowsePresenter.instance(context)
        val video = video ?: return

        if (!(presenter.isPlaylistsSection() && presenter.inForeground())) {
            return
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.playlist_order)) {
                AppDialogUtil.showPlaylistOrderDialog(requireContext(), video) { dialogPresenter.closeDialog() }
            }
        )
    }

    private fun addRemoveFromPlaylist(playlistId: String, playlistTitle: String, add: Boolean) {
        val video = video ?: return
        val context = requireContext()

        // Not disposed: an edit of another video may still be running
        if (add) {
            val editObserve = if (video.mediaItem != null) {
                mediaItemService.addToPlaylistObserve(playlistId, video.mediaItem)
            } else {
                mediaItemService.addToPlaylistObserve(playlistId, video.videoId)
            }
            // Handle error: Maximum playlist size exceeded (> 5000 items)
            RxHelper.execute(
                editObserve,
                { error: Throwable? -> MessageHelpers.showLongMessage(context, ErrorMessages.describe(error)) },
                {
                    WatchLaterManager.onPlaylistEdited(context, playlistId, video, true)
                    PlaylistOrderKeeper.onPlaylistEdited(context, playlistId, true)
                }
            )
            dialogPresenter.closeDialog()
            MessageHelpers.showMessage(context, context.getString(R.string.added_to, playlistTitle))
        } else {
            // Check that the current video belongs to the right section
            if (callback != null && Helpers.equals(video.playlistId, playlistId)) {
                callback?.onItemAction(video, VideoMenuCallback.ACTION_REMOVE_FROM_PLAYLIST)
            }
            val editObserve = mediaItemService.removeFromPlaylistObserve(playlistId, video.videoId)
            RxHelper.execute(
                editObserve,
                { error: Throwable? -> MessageHelpers.showLongMessage(context, ErrorMessages.describe(error)) },
                { WatchLaterManager.onPlaylistEdited(context, playlistId, video, false) }
            )
            dialogPresenter.closeDialog()
            MessageHelpers.showMessage(context, context.getString(R.string.removed_from, playlistTitle))
        }
    }

    private fun toggleSubscribe() {
        val video = video ?: return

        //mVideo.isSynced = true; // default to subscribe

        // Until synced we won't really know weather we subscribed to a channel.
        // Exclusion: channel item (can't be synced)
        // Note, regular items (from subscribed section etc) aren't contain channel id
        if (video.isSynced || video.isSubscribed || video.isChannel() ||
            (!getSignInService().isSigned() && video.channelId != null)
        ) {
            toggleSubscribe(video)
        } else {
            MessageHelpers.showMessage(context, R.string.wait_data_loading)

            serviceManager.loadMetadata(video, { metadata ->
                video.sync(metadata)
                toggleSubscribe(video)
            })
        }
    }

    private fun toggleSubscribe(video: Video) {
        RxHelper.disposeActions(subscribeAction)

        val observable: Observable<Void> =
            if (video.isSubscribed) {
                mediaItemService.unsubscribeObserve(video.channelId)
            } else {
                mediaItemService.subscribeObserve(video.channelId)
            }

        subscribeAction = RxHelper.execute(observable)

        video.isSubscribed = !video.isSubscribed
        SubscriptionsManager.instance(context).onSubscriptionChanged(video.channelId, video.getAuthor(), video.isSubscribed)

        if (!video.isSubscribed && callback != null) {
            callback?.onItemAction(video, VideoMenuCallback.ACTION_UNSUBSCRIBE)
        }

        MessageHelpers.showMessage(
            context,
            requireContext().getString(if (!video.isSubscribed) R.string.unsubscribed_from_channel else R.string.subscribed_to_channel)
        )
    }

    override fun updateEnabledMenuItems() {
        super.updateEnabledMenuItems()

        val mainUIData = MainUIData.instance(context)

        isOpenChannelUploadsButtonEnabled = true
        isReturnToBackgroundVideoEnabled = true
        isOpenPlaylistButtonEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_OPEN_PLAYLIST)
        isSearchPlaylistButtonEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_SEARCH_PLAYLIST)
        isSearchHistoryButtonEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_SEARCH_HISTORY)
        isSearchSubscriptionsButtonEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_SEARCH_SUBSCRIPTIONS)
        isSearchMyVideosButtonEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_SEARCH_MY_VIDEOS)
        isOpenChannelButtonEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_OPEN_CHANNEL)
        isAddToRecentPlaylistButtonEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_RECENT_PLAYLIST)
        isAddToPlaybackQueueButtonEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_ADD_TO_QUEUE)
        isPlayNextButtonEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_PLAY_NEXT)
        isAddToWatchLaterButtonEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_ADD_TO_WATCH_LATER)
        isLikeButtonEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_LIKE)
        isAddToPlaylistButtonEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_ADD_TO_PLAYLIST)
        isNotInterestedButtonEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_NOT_INTERESTED)
        isNotRecommendChannelEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_NOT_RECOMMEND_CHANNEL)
        isBlockChannelEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_BLOCK_CHANNEL)
        isReportAiChannelEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_REPORT_AI_CHANNEL)
        isHideKeywordsEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_HIDE_KEYWORDS)
        isExcludeChannelFromHidingEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_EXCLUDE_CHANNEL_FROM_HIDING)
        isRemoveFromHistoryButtonEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_REMOVE_FROM_HISTORY)
        isHideButtonEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_HIDE)
        isOpenDescriptionButtonEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_OPEN_DESCRIPTION)
        isPlayVideoButtonEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_PLAY_VIDEO)
        isRefreshSectionButtonEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_REFRESH_SECTION)
        isPlayVideoIncognitoButtonEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_PLAY_VIDEO_INCOGNITO)
        isPlayFromStartButtonEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_PLAY_FROM_START)
        isPlayAsRegularVideoButtonEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_PLAY_AS_REGULAR_VIDEO)
        isSubscribeButtonEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_SUBSCRIBE)
        isShowPlaybackQueueButtonEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_SHOW_QUEUE)
        isPlaylistOrderButtonEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_PLAYLIST_ORDER)
        isMarkAsWatchedButtonEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_MARK_AS_WATCHED)
        isOpenCommentsButtonEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_OPEN_COMMENTS)
    }

    private fun initMenuMapping() {
        menuMapping.clear()

        menuMapping[MainUIData.MENU_ITEM_PLAY_VIDEO] = MenuAction({ appendPlayVideoButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_REFRESH_SECTION] = MenuAction({ appendRefreshSectionButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_PLAY_VIDEO_INCOGNITO] = MenuAction({ appendPlayVideoIncognitoButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_PLAY_FROM_START] = MenuAction({ appendPlayFromStartButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_PLAY_AS_REGULAR_VIDEO] = MenuAction({ appendPlayAsRegularVideoButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_REMOVE_FROM_HISTORY] = MenuAction({ appendRemoveFromHistoryButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_RECENT_PLAYLIST] = MenuAction({ appendAddToRecentPlaylistButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_ADD_TO_WATCH_LATER] = MenuAction({ appendAddToWatchLaterButton() }, true)
        menuMapping[MainUIData.MENU_ITEM_LIKE] = MenuAction({ appendLikeButton() }, true)
        menuMapping[MainUIData.MENU_ITEM_ADD_TO_PLAYLIST] = MenuAction({ appendAddToPlaylistButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_CREATE_PLAYLIST] = MenuAction({ appendCreatePlaylistButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_CREATE_LOCAL_PLAYLIST] = MenuAction({ appendCreateLocalPlaylistButton() }, true)
        menuMapping[MainUIData.MENU_ITEM_RENAME_PLAYLIST] = MenuAction({ appendRenamePlaylistButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_COPY_PLAYLIST_TO_YOUTUBE] = MenuAction({ appendCopyPlaylistToYouTubeButton() }, true)
        menuMapping[MainUIData.MENU_ITEM_MERGE_PLAYLIST] = MenuAction({ appendMergePlaylistButton() }, true)
        menuMapping[MainUIData.MENU_ITEM_ADD_TO_NEW_PLAYLIST] = MenuAction({ appendAddToNewPlaylistButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_NOT_INTERESTED] = MenuAction({ appendNotInterestedButton() }, true)
        menuMapping[MainUIData.MENU_ITEM_NOT_RECOMMEND_CHANNEL] = MenuAction({ appendNotRecommendChannelButton() }, true)
        menuMapping[MainUIData.MENU_ITEM_HIDE] = MenuAction({ appendHideButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_BLOCK_CHANNEL] = MenuAction({ appendBlockChannelButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_REPORT_AI_CHANNEL] = MenuAction({ appendReportAiChannelButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_HIDE_KEYWORDS] = MenuAction({ appendHideKeywordsButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_EXCLUDE_CHANNEL_FROM_HIDING] = MenuAction({ appendExcludeChannelFromHidingButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_MARK_AS_WATCHED] = MenuAction({ appendMarkAsWatchedButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_PLAYLIST_ORDER] = MenuAction({ appendPlaylistOrderButton() }, true)
        menuMapping[MainUIData.MENU_ITEM_ADD_TO_QUEUE] =
            MenuAction({ appendAddToPlaybackQueueButton(); appendRemoveFromPlaybackQueueButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_PLAY_NEXT] = MenuAction({ appendPlayNextButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_SHOW_QUEUE] = MenuAction({ appendShowPlaybackQueueButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_OPEN_CHANNEL] = MenuAction({ appendOpenChannelButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_OPEN_PLAYLIST] = MenuAction({ appendOpenPlaylistButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_SEARCH_PLAYLIST] = MenuAction({ appendSearchPlaylistButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_SEARCH_HISTORY] = MenuAction({ appendSearchHistoryButton() }, true)
        menuMapping[MainUIData.MENU_ITEM_SEARCH_SUBSCRIPTIONS] = MenuAction({ appendSearchSubscriptionsButton() }, true)
        menuMapping[MainUIData.MENU_ITEM_SEARCH_MY_VIDEOS] = MenuAction({ appendSearchMyVideosButton() }, true)
        menuMapping[MainUIData.MENU_ITEM_SUBSCRIBE] = MenuAction({ appendSubscribeButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_PIN_TO_SIDEBAR] = MenuAction({ appendTogglePinVideoToSidebarButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_ADD_TO_HOME_ROWS] = MenuAction({ appendToggleHomeRowButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_SAVE_REMOVE_PLAYLIST] = MenuAction({ appendSaveRemovePlaylistButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_OPEN_DESCRIPTION] = MenuAction({ appendOpenDescriptionButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_SELECT_ACCOUNT] = MenuAction({ appendAccountSelectionButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_TOGGLE_HISTORY] = MenuAction({ appendToggleHistoryButton() }, true)
        menuMapping[MainUIData.MENU_ITEM_CLEAR_HISTORY] = MenuAction({ appendClearHistoryButton() }, true)
        menuMapping[MainUIData.MENU_ITEM_OPEN_COMMENTS] = MenuAction({ appendOpenCommentsButton() }, false)

        for (provider in ContextMenuManager(requireContext()).getProviders()) {
            if (provider.getMenuType() != ContextMenuProvider.MENU_TYPE_VIDEO) {
                continue
            }
            menuMapping[provider.id] = MenuAction({ appendContextMenuItem(provider) }, false)
        }
    }

    private fun appendContextMenuItem(provider: ContextMenuProvider) {
        val mainUIData = MainUIData.instance(requireContext())
        val video = getVideo()
        if (mainUIData.isMenuItemEnabled(menu, provider.id) && provider.isEnabled(video)) {
            dialogPresenter.appendSingleButton(
                UiOptionItem.from(requireContext().getString(provider.getTitleResId())) {
                    provider.onClicked(checkNotNull(video), getCallback())
                }
            )
        }
    }

    private fun requireContext(): Context = checkNotNull(context) { "No context" }

    companion object {
        private const val TAG = "VideoMenuPresenter"

        @JvmField
        var videoHolder: WeakReference<Video> = WeakReference(null)

        private var instance: VideoMenuPresenter? = null

        @JvmStatic
        fun instance(context: Context): VideoMenuPresenter {
            val current = instance ?: VideoMenuPresenter(context).also { instance = it }

            current.context = context

            return current
        }

        /**
         * The menu of the card (see MainUIData.MENU_VIDEOS...), by where it is. The section of the sidebar shown counts as where
         * when the browse view is on top: it's where the items of the History and the Playlists sections show up.
         * A subscription group is a part of the Subscriptions, as Notifications are.
         */
        @JvmStatic
        fun getCardMenu(video: Video, isHistorySection: Boolean, isPlaylistsSection: Boolean): Int {
            if (video.belongsToSubscriptions() || video.belongsToSubscriptionGroup() || video.belongsToNotifications()) {
                return MainUIData.MENU_SUBSCRIPTIONS
            }

            if (video.belongsToHistory() || isHistorySection) {
                return MainUIData.MENU_HISTORY
            }

            if (isPlaylistsSection) {
                return MainUIData.MENU_PLAYLISTS
            }

            return MainUIData.MENU_VIDEOS
        }

        /**
         * The cards of Home and the sections loaded like it, of Shorts and of Subscriptions. In Kids, only the videos of Recommended:
         * YouTube takes them out with the feedback of their Home context menu, which the service gives them, and keeps the videos of the
         * other sections of Kids (SmartTube #4459).
         */
        @JvmStatic
        fun hasNotInterested(video: Video, isSubscriptionsFeed: Boolean): Boolean {
            if (video.belongsToKids()) {
                return video.mediaItem?.feedbackEndpoint != null
            }

            return video.belongsToHomeLikeSection() || video.belongsToShorts() || isSubscriptionsFeed
        }

        /**
         * A subscription group is the uploads of its channels, which YouTube's feedback leaves as they are: the video is hidden from the
         * groups (their sections and their rows of Home, as one) the way Hide does it (see HiddenVideosData). Shown again from Unhide.
         * @return the video is a card of a subscription group
         */
        @JvmStatic
        fun hideFromSubscriptionGroups(context: Context, video: Video?): Boolean {
            val group = video?.getGroup() // read once: a weak reference

            if (group == null || !group.isChannelGroup()) {
                return false
            }

            // No title: the groups are one row of Unhide (see getHiddenVideosSectionTitle)
            HiddenVideosData.instance(context).hide(group.getHiddenVideosSection(), null, checkNotNull(video))

            return true
        }

        /**
         * The Short to play as a regular video: a copy without isShorts, which every Shorts behaviour of the player reads (the Shorts
         * screen, Loop Shorts, its group's next Short, the halved volume...). Not the card's own: its isShorts is the card's too (its
         * badge, the row of Shorts it makes, see VideoGroup.isShorts). Without the card's group (see Video.copy), it goes on as any video
         * opened on its own, with YouTube's next video.
         */
        @JvmStatic
        fun asRegularVideo(video: Video): Video {
            val result = video.copy()
            result.isShorts = false // copy() leaves it out, said all the same: it's what makes it regular
            return result
        }
    }
}

