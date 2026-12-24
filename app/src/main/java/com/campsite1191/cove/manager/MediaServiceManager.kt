package com.campsite1191.cove.manager

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.campsite1191.cove.config.prefs.AccountsData
import com.campsite1191.cove.config.prefs.AppPrefs
import com.campsite1191.cove.config.prefs.GeneralData
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.di.ChannelEntryPoint
import com.campsite1191.cove.di.ChannelUploadsEntryPoint
import com.campsite1191.cove.di.ChildModeEntryPoint
import com.campsite1191.cove.di.GeneralDataEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.MainUIDataEntryPoint
import com.campsite1191.cove.di.MediaServiceEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.ContentService
import com.campsite1191.cove.media.mediaserviceinterfaces.MediaItemService
import com.campsite1191.cove.media.mediaserviceinterfaces.NotificationsService
import com.campsite1191.cove.media.mediaserviceinterfaces.SignInService
import com.campsite1191.cove.media.mediaserviceinterfaces.SignInService.OnAccountChange
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.media.mediaserviceinterfaces.data.NotificationState
import com.campsite1191.cove.media.mediaserviceinterfaces.data.PlaylistInfo
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.playback.models.service.VideoStateService
import com.campsite1191.cove.util.LoadingManager
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.coroutines.Coroutines.subscribe
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.helpers.MessageHelpers
import com.campsite1191.cove.util.prefs.GlobalPreferences
import dagger.Lazy
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

@Singleton
class MediaServiceManager @Inject constructor(
    @ApplicationContext context: Context,
    // Lazy: AppPrefs asks for this manager while being built, and WatchLaterData reads AppPrefs
    private val watchLaterManager: dagger.Lazy<WatchLaterManager>,
    private val hiddenVideoResolver: HiddenVideoResolver,
    private val playlistOrderKeeper: PlaylistOrderKeeper,
    private val groupFiller: GroupFiller,
    // Lazy: AppPrefs asks for this manager while being built, and GeneralData reads AppPrefs
    private val generalData: Lazy<GeneralData>,
    // Lazy: the state service reads AppPrefs, which asks for this manager while being built
    private val videoStateService: Lazy<VideoStateService>
) : OnAccountChange {
    private val itemService: MediaItemService
    private val contentService: ContentService
    private val signInService: SignInService
    private val notificationsService: NotificationsService
    private var metadataAction: Job? = null
    private var uploadsAction: Job? = null
    private var rowsAction: Job? = null
    private var subscribedChannelsAction: Job? = null
    private var formatInfoAction: Job? = null
    private var playlistGroupAction: Job? = null
    private var playlistInfosAction: Job? = null
    private var historyAction: Job? = null
    private val accountListeners: MutableList<AccountChangeListener> = CopyOnWriteArrayList()
    private var isPlaybackWarmedUp = false

    /**
     * By the first section's load, before its videos were shown (see #warmUpPlaybackOnLoad)
     */
    private var isPlaybackWarmUpStarted = false
    private var warmUpTimeMs: Long = 0

    fun interface OnMetadata {
        fun onMetadata(metadata: MediaItemMetadata)
    }

    fun interface OnMediaGroup {
        fun onMediaGroup(group: MediaGroup?)
    }

    fun interface OnMediaGroupList {
        fun onMediaGroupList(groupList: List<MediaGroup>)
    }

    fun interface OnFormatInfo {
        fun onFormatInfo(formatInfo: MediaItemFormatInfo)
    }

    fun interface OnAccountList {
        fun onAccountList(accountList: List<Account>?)
    }

    fun interface OnPlaylistInfos {
        fun onPlaylistInfos(playlistInfos: List<PlaylistInfo>?)
    }

    fun interface AccountChangeListener {
        fun onAccountChanged(account: Account?)
    }

    fun interface OnError {
        fun onError(error: Throwable?)
    }

    fun interface OnComplete {
        fun onComplete()
    }

    init {
        val service = YouTubeServiceManager.instance()
        itemService = service.getMediaItemService()
        contentService = service.getContentService()
        signInService = service.getSignInService()
        notificationsService = service.getNotificationsService()

        signInService.addOnAccountChange(this)
    }

    fun loadMetadata(mediaItem: MediaItem?, onMetadata: OnMetadata) {
        loadMetadata(mediaItem, onMetadata, null, null)
    }

    /**
     * NOTE: Load suggestions from MediaItem isn't robust. Because playlistId may be initialized from RemoteControlManager.
     */
    fun loadMetadata(mediaItem: MediaItem?, onMetadata: OnMetadata, onError: OnError?, onComplete: OnComplete?) {
        loadMetadata(Video.from(mediaItem), onMetadata, onError, onComplete)
    }

    fun loadMetadata(video: Video?, onMetadata: OnMetadata) {
        loadMetadata(video, onMetadata, null, null)
    }

    fun loadMetadata(video: Video?, onMetadata: OnMetadata, onError: OnError?, onComplete: OnComplete?) {
        if (video == null) {
            return
        }

        Coroutines.disposeActions(metadataAction)

        val observable: Flow<MediaItemMetadata>

        // NOTE: Load suggestions from mediaItem isn't robust. Because playlistId may be initialized from RemoteControlManager.
        // Video might be loaded from Channels section (has playlistParams)
        if (video.mediaItem != null) {
            // Use additional data like playlist id
            observable = itemService.getMetadataObserve(video.mediaItem)
        } else {
            // Simply load
            observable = itemService.getMetadataObserve(video.videoId, video.resolvedPlaylistId(), video.playlistIndex, video.playlistParams)
        }

        metadataAction = observable
            .subscribe(
                { metadata -> onMetadata.onMetadata(metadata) },
                { error ->
                    Log.e(TAG, String.format("loadMetadata error: %s", error.message))
                    onError?.onError(error)
                },
                { onComplete?.onComplete() }
            )
    }

    fun loadChannelUploads(item: Video?, onMediaGroup: OnMediaGroup) {
        if (item == null) {
            return
        }

        loadChannelUploads(item.mediaItem, onMediaGroup)
    }

    fun loadChannelUploads(item: MediaItem?, onMediaGroup: OnMediaGroup) {
        if (item == null) {
            return
        }

        Coroutines.disposeActions(uploadsAction)

        val observable = contentService.getGroupObserve(item)

        uploadsAction = observable
            .subscribe(
                { group -> onMediaGroup.onMediaGroup(group) },
                { error ->
                    onMediaGroup.onMediaGroup(null)
                    Log.e(TAG, String.format("loadChannelUploads error: %s", error.message))
                }
            )
    }

    fun loadSubscribedChannels(onMediaGroup: OnMediaGroup) {
        Coroutines.disposeActions(subscribedChannelsAction)

        val observable = contentService.getSubscribedChannelsByNewContentObserve()

        subscribedChannelsAction = observable
            .subscribe(
                { group -> onMediaGroup.onMediaGroup(group) },
                { error -> Log.e(TAG, String.format("loadSubscribedChannels error: %s", error.message)) }
            )
    }

    /**
     * @param isShown the rows are shown (see loadChannelPresenter): the page of a playlist with the Videos/Shorts toggle tells its shorts,
     *                which waits for YouTube's answers (see ContentService.markShortsObserve). Not for a look-up of the playlist's id.
     */
    private fun loadChannelRows(item: Video?, onMediaGroupList: OnMediaGroupList, onError: OnError?, onComplete: OnComplete?, isShown: Boolean) {
        if (item == null) {
            return
        }

        Coroutines.disposeActions(rowsAction)

        val channel = if (item.mediaItem != null) {
            contentService.getChannelObserve(item.mediaItem)
        } else {
            contentService.getChannelObserve(item.channelId)
        }
        // A playlist opened as a channel, e.g. a card of the Playlists section
        var observable = playlistOrderKeeper.beforeLoad(item.findPlaylistId(), channel)

        // A playlist with the Videos/Shorts toggle: its page tells its shorts as its next pages do (see ChannelUploadsPresenter.markShorts)
        if (isShown && PlaylistSearch.getSearchablePlaylistId(item) != null) {
            observable = observable.flatMapConcat { groups ->
                if (groups.isEmpty() || groups.get(0) == null) {
                    flowOf(groups)
                } else {
                    contentService.markShortsObserve(groups.get(0)).map { groups }
                }
            }
        }

        // The rows are built without sidebar section (see ChannelPresenter, ChannelUploadsPresenter)
        rowsAction = hiddenVideoResolver.resolveGroups(observable, null)
            .subscribe(
                { groups -> onMediaGroupList.onMediaGroupList(groups) },
                { error ->
                    Log.e(TAG, String.format("loadChannelRows error: %s", error.message))
                    onError?.onError(error)
                },
                { onComplete?.onComplete() }
            )
    }

    fun loadChannelPlaylist(item: Video?, callback: OnMediaGroup) {
        loadChannelRows(
            item,
            { mediaGroupList -> callback.onMediaGroup(mediaGroupList.get(0)) },
            null,
            null,
            false
        )
    }

    /**
     * Once per run and account, when the first section begins to load: what the formats of the run's first video wait for is got ready
     * meanwhile (see ServiceManager#warmUpPlayback), not once its videos are shown. On a slow device (a Realtek box) a new player's
     * load ran longer than the section's, and a video opened meanwhile was given up 15 s in. The videos shown then check the languages
     * that subtitles translate to (see #warmUpPlaybackIfNeeded).
     */
    fun warmUpPlaybackOnLoad() {
        if (isPlaybackWarmUpStarted || isPlaybackWarmedUp) {
            return
        }

        isPlaybackWarmUpStarted = true
        warmUpTimeMs = SystemClock.elapsedRealtime()
        YouTubeServiceManager.instance().warmUpPlayback(null)
    }

    /**
     * Once per run and account, as a link opens a video (see SplashPresenter): the warm-up starts as the link comes, not once the player
     * screen's fetch waits for it. A link that opens the app cold has no section load before it to start one (see warmUpPlaybackOnLoad).
     * 27P3799C: five cold links of 11-35 s on a 1.4 GB TV, "Warm-up: none ran before it", each start waiting 4.0-9.0 s for the TV poToken
     * made at the click, behind a player screen that took up to 5 s to come.
     */
    fun warmUpPlaybackForLink(videoId: String?) {
        if (isPlaybackWarmUpStarted || isPlaybackWarmedUp) {
            return
        }

        isPlaybackWarmUpStarted = true
        warmUpTimeMs = SystemClock.elapsedRealtime()
        YouTubeServiceManager.instance().warmUpPlayback(videoId)
    }

    /**
     * Once per run and account, when the first videos are shown: the first one opened needn't wait for what the formats of the run's first
     * video wait for (see ServiceManager#warmUpPlayback). With the one started by the section's load still running, only the video's
     * subtitle languages are checked.
     */
    fun warmUpPlaybackIfNeeded(group: VideoGroup?) {
        if (isPlaybackWarmedUp || group == null || group.isEmpty()) {
            return
        }

        // For the languages that subtitles translate to: a live stream may have none
        val video = group.videos?.firstOrNull { item -> item.videoId != null && !item.isLive && !item.isUpcoming }

        if (video == null) {
            return
        }

        isPlaybackWarmedUp = true
        warmUpTimeMs = SystemClock.elapsedRealtime()
        YouTubeServiceManager.instance().warmUpPlayback(video.videoId)
    }

    /**
     * Back after a long time (the poToken lives some hours, and is only made again by a fetch; the player's data is refreshed by a
     * fetch too): the next video needn't wait for them. As the browse screen or the player comes back (YBVDMEDF 15:36:02: a video opened
     * after 41 h waited 1.6 s for its TV poToken, made at the click). Not sooner than WARM_UP_AGAIN_MS after the last time: it may fail again, and the
     * poToken's runs on the main thread mostly.
     */
    fun warmUpPlaybackIfExpired() {
        val nowMs = SystemClock.elapsedRealtime()
        val service = YouTubeServiceManager.instance()

        if ((!isPlaybackWarmedUp && !isPlaybackWarmUpStarted) || nowMs - warmUpTimeMs < WARM_UP_AGAIN_MS ||
            (!service.isPoTokenToMake() && !service.isPlayerDataToRefresh())
        ) {
            // No warm-up now: one that expires soon (or BotGuard's cooldown is up) is made again in the background, as after a fetch (see
            // ServiceManager#refreshPoTokenIfDue), not by the next video's fetch. Not with a warm-up, which makes one itself.
            service.refreshPoTokenIfDue()
            return
        }

        warmUpTimeMs = nowMs
        YouTubeServiceManager.instance().warmUpPlayback(null)
    }

    fun loadFormatInfo(item: Video?, onFormatInfo: OnFormatInfo) {
        if (item == null) {
            return
        }

        Coroutines.disposeActions(formatInfoAction)

        val observable = getFormatInfoObserve(item.videoId)

        formatInfoAction = observable
            .subscribe(
                { formatInfo -> onFormatInfo.onFormatInfo(formatInfo) },
                { error -> Log.e(TAG, String.format("loadFormatInfo error: %s", error.message)) }
            )
    }

    fun loadPlaylists(item: Video?, onPlaylistGroup: OnMediaGroup) {
        if (item == null) {
            return
        }

        Coroutines.disposeActions(playlistGroupAction)

        val observable = contentService.getPlaylistsObserve()

        playlistGroupAction = observable
            .subscribe(
                { group -> onPlaylistGroup.onMediaGroup(group) },
                { error -> Log.e(TAG, String.format("loadPlaylists error: %s", error.message)) }
            )
    }

    fun getPlaylistInfos(onPlaylistInfos: OnPlaylistInfos) {
        Coroutines.disposeActions(playlistInfosAction)

        val observable = itemService.getPlaylistsInfoObserve(null)

        playlistInfosAction = observable
            .subscribe(
                { playlistInfos -> onPlaylistInfos.onPlaylistInfos(playlistInfos) },
                { error -> Log.e(TAG, String.format("getPlaylistInfos error: %s", error.message)) }
            )
    }

    fun loadAccounts(onAccountList: OnAccountList) {
        onAccountList.onAccountList(signInService.getAccounts())
    }

    fun authCheck(onSuccess: Runnable?, onError: Runnable?) {
        if (onSuccess == null && onError == null) {
            return
        }

        if (signInService.isSigned()) {
            onSuccess?.run()
        } else {
            onError?.run()
        }
    }

    fun disposeActions() {
        Coroutines.disposeActions(metadataAction, uploadsAction, rowsAction, subscribedChannelsAction)
    }

    /**
     * Most tiny ui has 8 cards in a row or 24 in grid.
     */
    fun shouldContinueGridGroup(context: Context?, group: VideoGroup?): Boolean = shouldContinueTheGroup(context, group, true)

    fun shouldContinueRowGroup(context: Context?, group: VideoGroup?): Boolean = shouldContinueTheGroup(context, group, false)

    /**
     * Most tiny ui has 8 cards in a row or 24 in grid.
     */
    fun shouldContinueTheGroup(context: Context?, group: VideoGroup?, isGrid: Boolean): Boolean = groupFiller.shouldContinue(group, getMinGroupSize(context, isGrid))

    /**
     * Emits the rows once the short ones have their next pages, so they are shown complete
     */
    fun fillRowGroups(context: Context?, groups: List<VideoGroup>, continuation: GroupFiller.Continuation): Flow<List<VideoGroup>> = groupFiller.fill(groups, getMinGroupSize(context, false), continuation)

    /**
     * The only place the account's history is resumed or paused: when the user picks it, never on launch or an account switch
     */
    fun applyHistoryState(context: Context?, historyState: Int) {
        generalData.get().historyState = historyState

        if (historyState == GeneralData.HISTORY_ENABLED || historyState == GeneralData.HISTORY_PAUSED) {
            Coroutines.runAsyncUser { contentService.enableHistory(historyState == GeneralData.HISTORY_ENABLED) }
        }
    }

    fun clearHistory(context: Context?, onFinish: Runnable?) {
        Coroutines.runAsyncUser(Runnable { contentService.clearHistory() }, onFinish)
        videoStateService.get().clear() // even for the logged users this needed too
    }

    fun clearSearchHistory() {
        Coroutines.runAsyncUser { contentService.clearSearchHistory() }
    }

    fun removeSearchTag(tag: String?) {
        Coroutines.runAsyncUser { contentService.removeSearchTag(tag) }
    }

    fun updateHistory(video: Video?, positionMs: Long) {
        if (video == null || Coroutines.isAnyActionRunning(historyAction)) {
            return
        }

        Coroutines.disposeActions(historyAction)

        val historyObservable: Flow<Unit>

        if (video.mediaItem != null) {
            historyObservable = itemService.updateHistoryPositionObserve(video.mediaItem, positionMs / 1_000f)
        } else { // video launched form ATV channels
            historyObservable = itemService.updateHistoryPositionObserve(video.videoId, positionMs / 1_000f)
        }

        historyAction = Coroutines.execute(
            historyObservable,
            onError = { _ -> setHistoryBroken(true) },
            onFinish = { setHistoryBroken(false) }
        )
    }

    fun hideNotification(item: Video?) {
        if (item != null && item.belongsToNotifications()) {
            Coroutines.execute(notificationsService.hideNotificationObserve(item.mediaItem))
        }
    }

    fun setNotificationState(state: NotificationState?, onError: OnError) {
        Coroutines.execute(notificationsService.setNotificationStateObserve(state), onError = { error -> onError.onError(error) })
    }

    fun addToWatchLaterPlaylist(video: Video?) {
        addRemoveFromWatchLaterPlaylist(video, true) { }
    }

    /**
     * YouTube removes the watched videos from Watch later, the ones it picks: every one with any of it watched
     */
    fun removeWatchedFromWatchLater(onSuccess: Runnable, onError: OnError) {
        Coroutines.execute(
            itemService.removeWatchedFromWatchLaterObserve(),
            onError = { error ->
                // YouTube might have removed them all the same, e.g. from a long list after the request timed out
                watchLaterManager.get().reload()
                onError.onError(error)
            },
            onFinish = {
                watchLaterManager.get().reload()
                onSuccess.run()
            }
        )
    }

    /**
     * @param onError the playlists or the edit failed (also logged)
     */
    fun addRemoveFromWatchLaterPlaylist(video: Video?, isAdd: Boolean, onError: OnError) {
        if (video == null || !signInService.isSigned()) {
            return
        }

        itemService.getPlaylistsInfoObserve(video.videoId)
            .subscribe(
                { videoPlaylistInfos ->
                    // The playlists are by title, so Watch later isn't the first one
                    val watchLater = videoPlaylistInfos?.firstOrNull { info ->
                        WatchLaterManager.WATCH_LATER_PLAYLIST_ID == info.playlistId
                    }

                    if (watchLater == null) {
                        Log.e(TAG, "Edit Watch later error: no Watch later")
                        return@subscribe
                    }

                    // BUG: YT not marked Watch later as selected
                    // if (watchLater.isSelected() == isAdd) {
                    //    return
                    // }

                    val editObserve: Flow<Unit> = if (isAdd) {
                        itemService.addToPlaylistObserve(watchLater.playlistId, video.videoId)
                    } else {
                        itemService.removeFromPlaylistObserve(watchLater.playlistId, video.videoId)
                    }

                    Coroutines.execute(
                        editObserve,
                        onError = { error ->
                            Log.e(TAG, String.format("Edit Watch later error: %s", error?.message))
                            onError.onError(error)
                        },
                        onFinish = {
                            watchLaterManager.get().onPlaylistEdited(watchLater.playlistId, video, isAdd)
                            playlistOrderKeeper.onPlaylistEdited(watchLater.playlistId, isAdd)
                        }
                    )
                },
                { error ->
                    Log.e(TAG, String.format("Get playlists error: %s", error.message))
                    onError.onError(error)
                }
            )
    }

    fun addAccountListener(listener: AccountChangeListener) {
        if (!accountListeners.contains(listener)) {
            if (listener is AccountsData ||
                listener is AppPrefs
            ) {
                accountListeners.add(0, listener) // data classes should be called before regular listeners
            } else {
                accountListeners.add(listener)
            }
        }
    }

    fun removeAccountListener(listener: AccountChangeListener) {
        accountListeners.remove(listener)
    }

    fun getSelectedAccount(): Account? = signInService.getSelectedAccount()

    fun getAccounts(): List<Account> = signInService.getAccounts()

    fun printAccountDebugInfo(): String = signInService.printDebugInfo()

    override fun onAccountChanged(account: Account?) {
        // Its poToken was reset with the account: made again when the account's videos are shown, not by the first one opened
        resetPlaybackWarmUp()

        for (listener in accountListeners) {
            listener.onAccountChanged(account)
        }
    }

    /**
     * The caches were cleared (see ViewManager#clearCaches), the poToken and the player's data with them: the warm-up runs again when
     * the sections load, not by the first video opened. Left and opened again in the same process, two starts made their poToken
     * themselves (EENAQFZF: 1419 ms of 3058, 961 ms of 2169), the warm-up held back by its last run minutes before (see
     * #warmUpPlaybackIfExpired).
     */
    fun onCachesCleared() {
        resetPlaybackWarmUp()
    }

    private fun resetPlaybackWarmUp() {
        isPlaybackWarmedUp = false
        isPlaybackWarmUpStarted = false
    }

    private fun setHistoryBroken(isBroken: Boolean) {
        videoStateService.get().setHistoryBroken(isBroken)
    }

    companion object {
        private val TAG = MediaServiceManager::class.java.simpleName
        private const val WARM_UP_AGAIN_MS = 10 * 60 * 1_000L
        private const val MIN_GRID_GROUP_SIZE = 13
        private const val MIN_ROW_GROUP_SIZE = 5
        private const val MIN_SCALED_GRID_GROUP_SIZE = 35
        private const val MIN_SCALED_ROW_GROUP_SIZE = 10

        /**
         * The formats of a video to play. In Child mode they're fetched without the account, so a video only a signed in adult may watch
         * (18+) isn't played (see ServiceManager#allowRestrictedVideos).
         */
        fun getFormatInfoObserve(videoId: String?): Flow<MediaItemFormatInfo> {
            val service = YouTubeServiceManager.instance()
            val context = GlobalPreferencesEntryPoint.context()

            service.allowRestrictedVideos(context == null || !GeneralDataEntryPoint.from(context).isChildModeEnabled)

            return service.getMediaItemService().getFormatInfoObserve(videoId)
        }

        /**
         * As [getFormatInfoObserve], for the video the player opens: fetched on a thread of its own, not after the tasks queued in
         * the pool (see Coroutines#fromCallableNow). Disposed, the fetch gives up once it gets the lock, not fetching (see FormatInfoWrapper).
         */
        fun getFormatInfoObserveNow(videoId: String?): Flow<MediaItemFormatInfo> {
            val service = YouTubeServiceManager.instance()
            val context = GlobalPreferencesEntryPoint.context()

            service.allowRestrictedVideos(context == null || !GeneralDataEntryPoint.from(context).isChildModeEnabled)
            val itemService = service.getMediaItemService()

            return Coroutines.fromCallableNow { itemService.getFormatInfo(videoId) }
        }

        /**
         * Selecting right presenter for the channel.<br></br>
         * Channels could be of two types: regular (usr channel) and playlist channel (contains single row, try search: 'Mon mix')
         */
        fun chooseChannelPresenter(context: Context?, item: Video) {
            if (item.hasVideo() || item.hasReloadPageKey()) { // a channel item from Channels section
                ChannelEntryPoint.from(context).openChannel(item)
                return
            }

            // Child mode keeps to the subscribed channels
            ChildModeEntryPoint.from(context).checkChannel(context, item.channelId) { loadChannelPresenter(context, item) }
        }

        private fun loadChannelPresenter(context: Context?, item: Video) {
            LoadingManager.showLoading(context, true)

            val atomicIndex = AtomicInteger(-1)

            MediaServiceEntryPoint.from(context).loadChannelRows(item, { groups ->
                LoadingManager.showLoading(context, false)

                if (groups == null || groups.isEmpty()) {
                    return@loadChannelRows
                }

                val firstGroup = groups.get(0)
                val type = firstGroup.type

                if (type == MediaGroup.TYPE_CHANNEL_UPLOADS) {
                    if (atomicIndex.incrementAndGet() == 0) {
                        ChannelUploadsEntryPoint.from(context!!).clear()
                        ChannelUploadsEntryPoint.from(context!!).setChannel(item)
                    }
                    // NOTE: Crashes RecycleView IndexOutOfBoundsException when doing add immediately after clear
                    Utils.postDelayed(Runnable { ChannelUploadsEntryPoint.from(context!!).update(firstGroup) }, 100L)
                } else if (type == MediaGroup.TYPE_CHANNEL) {
                    if (atomicIndex.incrementAndGet() == 0) {
                        ChannelEntryPoint.from(context).clear()
                        ChannelEntryPoint.from(context).setChannel(item)
                    }
                    // NOTE: Crashes RecycleView IndexOutOfBoundsException when doing add immediately after clear
                    Utils.postDelayed(Runnable { ChannelEntryPoint.from(context).updateRows(groups) }, 100L)
                } else {
                    MessageHelpers.showMessage(context, "Unknown type of channel")
                }
            }, { _ -> LoadingManager.showLoading(context, false) }, { LoadingManager.showLoading(context, false) }, true)
        }

        private fun getMinGroupSize(context: Context?, isGrid: Boolean): Int {
            val mainUIData = MainUIDataEntryPoint.from(context)

            val isScaledUIEnabled = mainUIData.uiScale < 0.8f || mainUIData.videoGridScale < 0.8f

            if (isScaledUIEnabled) {
                return if (isGrid) MIN_SCALED_GRID_GROUP_SIZE else MIN_SCALED_ROW_GROUP_SIZE
            }

            return if (isGrid) MIN_GRID_GROUP_SIZE else MIN_ROW_GROUP_SIZE
        }
    }
}
