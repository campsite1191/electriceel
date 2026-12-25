package com.campsite1191.cove.presenter

import android.content.Context
import android.os.SystemClock
import android.text.TextUtils
import android.util.Log
import androidx.annotation.Nullable
import com.campsite1191.cove.R
import com.campsite1191.cove.manager.BrowseProcessor
import com.campsite1191.cove.manager.BrowseProcessorManager
import com.campsite1191.cove.manager.HiddenVideoResolver
import com.campsite1191.cove.manager.MediaServiceManager
import com.campsite1191.cove.manager.MediaServiceManager.OnComplete
import com.campsite1191.cove.manager.MediaServiceManager.OnError
import com.campsite1191.cove.manager.MediaServiceManager.OnMediaGroup
import com.campsite1191.cove.manager.PlaylistOrderKeeper
import com.campsite1191.cove.manager.PlaylistSearch
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.model.SimpleMediaItem
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.presenter.dialogs.VideoActionPresenter
import com.campsite1191.cove.presenter.dialogs.menu.VideoMenuPresenter
import com.campsite1191.cove.presenter.dialogs.menu.VideoMenuPresenter.VideoMenuCallback
import com.campsite1191.cove.presenter.interfaces.VideoGroupPresenter
import com.campsite1191.cove.util.ErrorMessages
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.coroutines.Coroutines.cacheIn
import com.campsite1191.cove.util.coroutines.Coroutines.subscribe
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.helpers.MessageHelpers
import com.campsite1191.cove.view.ChannelUploadsView
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

@Singleton
class ChannelUploadsPresenter @Inject constructor(
    @ApplicationContext context: Context,
    private val videoActionPresenter: VideoActionPresenter,
    private val mediaServiceManager: MediaServiceManager,
    private val hiddenVideoResolver: HiddenVideoResolver,
    private val playlistOrderKeeper: PlaylistOrderKeeper,
    private val videoMenuPresenter: VideoMenuPresenter,
    browseProcessorManager: BrowseProcessorManager
) : BasePresenter<ChannelUploadsView>(context),
    VideoGroupPresenter {
    private val browseProcessor: BrowseProcessor = browseProcessorManager.create { video -> syncItem(video) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var updateAction: Job? = null
    private var scrollAction: Job? = null
    private var channelValue: Video? = null
    private var pendingGroup: MediaGroup? = null
    private var baseGroupValue: VideoGroup? = null

    // Search inside the playlist (see PlaylistSearch). The playlist is read whole once, for each search while it's open.
    private var searchAction: Job? = null
    private var searchPlaylistId: String? = null
    private var playlistVideos: Flow<PlaylistSearch.Videos>? = null
    private var loadedVideos: PlaylistSearch.Videos? = null

    // The query whose results are shown, null while the playlist is
    private var searchQueryValue: String? = null

    // The card selected in the playlist before the results took its place
    private var playlistPosition = -1

    // The playlists that show their shorts, not their videos (see toggleKind): each one's kind kept while the app runs
    private val shortsPlaylists: MutableSet<String> = HashSet()

    // Search in playlist of a card of another screen (see searchPlaylist): run once its playlist is open here
    private var pendingQuery: String? = null
    private var pendingQueryPlaylistId: String? = null
    private var pendingQueryTimeMs = 0L

    /**
     * Opens the uploads screen elsewhere, e.g. the NavHost: the channel id and the playlist id it shows.
     * Returns true when it did, false to start the activity.
     */
    var openHandler: ((String?, String?) -> Boolean)? = null

    // Reads a playlist whole (see ContentService.getPlaylistVideosObserve). Replaced in tests.
    var playlistReader: PlaylistReader = PlaylistReader { playlistId -> contentService.getPlaylistVideosObserve(playlistId) }

    // Holds the found videos until what hides some of them after a lookup is known (see HiddenVideoResolver). Replaced in tests.
    var hiddenResolver: HiddenResolver =
        HiddenResolver { _, found -> hiddenVideoResolver.resolveGroup(found, null) }

    fun interface PlaylistReader {
        fun read(playlistId: String): Flow<MediaGroup>
    }

    fun interface HiddenResolver {
        fun resolve(context: Context?, found: Flow<MediaGroup>): Flow<MediaGroup>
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

        refresh()
    }

    override fun onViewDestroyed() {
        super.onViewDestroyed()
        disposeActions()
        Coroutines.disposeActions(searchAction)
    }

    override fun onFinish() {
        super.onFinish()

        // Destroy the cache only (!) when user pressed back (e.g. wants to explicitly kill the activity)
        // Otherwise keep the cache to easily restore in case activity is killed by the system.
        disposeActions()
        channelValue = null
        pendingGroup = null
        baseGroupValue = null
        resetSearch()
        pendingQuery = null
        pendingQueryPlaylistId = null
    }

    override fun onVideoItemSelected(item: Video) {
        // NOP
    }

    override fun onVideoItemClicked(item: Video) {
        videoActionPresenter.also { it.context = context }.apply(item)
    }

    override fun onVideoItemLongClicked(item: Video) {
        videoMenuPresenter.also { it.context = context }.showMenu(item) { videoItem, action ->
            if (action == VideoMenuCallback.ACTION_REMOVE_FROM_PLAYLIST || action == VideoMenuCallback.ACTION_HIDE) {
                removeItem(videoItem)
                onVideoRemoved(videoItem)
            } else if (action == VideoMenuCallback.ACTION_UNSUBSCRIBE) {
                MessageHelpers.showMessage(context, R.string.unsubscribed_from_channel)
            }
        }
    }

    override fun onScrollEnd(item: Video) {
        // The results of a search are all there: the playlist was read whole
        if (searchQueryValue != null) {
            return
        }

        val group = item.group

        if (group == null) {
            Log.e(TAG, "Can't scroll. VideoGroup is null.")
            return
        }

        Log.d(TAG, "onScrollEnd: Group title: " + group.title)

        val scrollInProgress = scrollAction != null && !requireNotNull(scrollAction).isActive

        if (!scrollInProgress) {
            continueGroup(group)
        }
    }

    override fun hasPendingActions(): Boolean = Coroutines.isAnyActionRunning(scrollAction, updateAction)

    fun openChannel(item: Video?) {
        // Working with uploads or playlists
        if (item == null || (!item.hasNestedItems() && !item.hasPlaylist())) {
            return
        }

        clear()

        channelValue = item
        // The search box of this playlist, not of the one shown before
        updateSearchState()

        startUploadsView()

        if (view != null) {
            update(item)
        }
    }

    fun obtainGroup(item: Video?, callback: OnMediaGroup) {
        obtainGroup(item, callback, null, null)
    }

    fun obtainGroup(item: Video?, callback: OnMediaGroup, onError: OnError?, onComplete: OnComplete?) {
        if (item != null && item.mediaItem != null) {
            obtainGroup(requireNotNull(item.mediaItem), callback, onError, onComplete)
        }
    }

    fun obtainUploadsObservable(item: Video?): Flow<MediaGroup>? {
        if (item == null) {
            return null
        }

        if (item.mediaItem == null) {
            item.mediaItem = SimpleMediaItem.from(item)
        }

        disposeActions()

        val uploads: Flow<MediaGroup> = if (item.hasNestedItems() || item.isChannel()) {
            contentService.getGroupObserve(item.mediaItem ?: SimpleMediaItem.from(item))
        } else if (item.hasReloadPageKey()) {
            contentService.getGroupObserve(item.resolvedReloadPageKey())
        } else {
            mediaItemService.getMetadataObserve(item.videoId, item.playlistId, 0, item.playlistParams)
                .flatMapConcat { mediaItemMetadata ->
                    findPlaylistRow(mediaItemMetadata)?.let { flowOf(it) } ?: emptyFlow()
                }
        }

        // A playlist, e.g. a pinned one or one opened with Open playlist (a card of the Playlists section: see MediaServiceManager.loadChannelRows)
        return playlistOrderKeeper.beforeLoad(item.findPlaylistId(), uploads)
    }

    val channelProp: Video? get() = channelValue

    fun updateChannel(channel: Video?) {
        channelValue = channel
        // The search box of this playlist, not of the one shown before
        updateSearchState()
    }

    /**
     * The uploads screen the route names: its channel and playlist ids. The item the presenter has is kept as
     * it is; after the process was killed, the screen reads the playlist again from them.
     */
    fun setChannelIds(channelId: String?, playlistId: String?) {
        if (channelValue != null || (channelId == null && playlistId == null)) {
            return
        }

        channelValue = Video().apply {
            this.channelId = channelId
            this.playlistId = playlistId
        }
    }

    /**
     * Shows the uploads screen: on the NavHost when it handles it, else in its activity.
     */
    private fun startUploadsView() {
        val channel = channelValue
        val handler = openHandler
        if (handler != null && handler.invoke(channel?.channelId, channel?.findPlaylistId())) {
            return
        }

        viewManager.startView(ChannelUploadsView::class.java)
    }

    private fun disposeActions() {
        Coroutines.disposeActions(updateAction, scrollAction)
        mediaServiceManager.disposeActions()
        browseProcessor.dispose()
    }

    private fun continueGroup(group: VideoGroup?) {
        disposeActions()

        if (view == null) {
            Log.e(TAG, "Can't continue group. The view is null.")
            return
        }

        if (group == null) {
            Log.e(TAG, "Can't continue group. The group is null.")
            return
        }

        Log.d(TAG, "continueGroup: start continue group: " + group.title)

        requireNotNull(view).showProgressBar(true)

        val mediaGroup = group.mediaGroup

        val continuation = hiddenVideoResolver.resolveGroup(
            requireNotNull(markShorts(contentService.continueGroupObserve(mediaGroup))),
            group.section
        )

        scrollAction = continuation
            .subscribe(
                { continueMediaGroup ->
                    val newGroup = VideoGroup.from(group, continueMediaGroup)
                    requireNotNull(view).update(newGroup)
                    browseProcessor.process(newGroup)
                },
                { error ->
                    Log.e(TAG, String.format("continueGroup error: %s", error.message))
                    if (view != null) {
                        requireNotNull(view).showProgressBar(false)
                    }
                },
                {
                    if (view != null) {
                        requireNotNull(view).showProgressBar(false)
                    }

                    continueGroupIfShort(group)
                }
            )
    }

    private fun update(item: Video) {
        // Liked music fix - not all videos displayed. The behavior with other playlists is buggy.
        if (Helpers.equals(item.playlistId, Video.PLAYLIST_LIKED_MUSIC)) {
            update(item.group)
        } else {
            update(obtainUploadsObservable(item))
        }
    }

    private fun update(group: Flow<MediaGroup>?) {
        Log.d(TAG, "update: Start loading a group...")

        disposeActions()

        requireNotNull(view).showProgressBar(true)

        // The uploads group has no sidebar section (see update(MediaGroup))
        updateAction = hiddenVideoResolver.resolveGroup(requireNotNull(markShorts(group)), null)
            .subscribe(
                { mediaGroup -> update(mediaGroup) },
                { error ->
                    Log.e(TAG, String.format("update error: %s", error.message))
                    requireNotNull(view).showProgressBar(false)
                },
                { requireNotNull(view).showProgressBar(false) }
            )
    }

    fun update(mediaGroup: MediaGroup?) {
        // The view could be running in the background
        startUploadsView()

        if (view == null) { // starting from outside (e.g. MediaServiceManager)
            pendingGroup = mediaGroup // start loading from this group
            return
        }

        val shownGroup = baseGroupValue
        baseGroupValue = if (shownGroup != null) VideoGroup.from(shownGroup, mediaGroup) else VideoGroup.from(mediaGroup)
        val baseGroup = requireNotNull(baseGroupValue)
        // Of the kind the playlist shows (see toggleKind): its first page filtered once it's made, the next ones as they're added
        if (baseGroup.changeKind(kindValue)) {
            baseGroup.refilter(null)
        }
        if (channelValue != null && TextUtils.isEmpty(baseGroup.title)) {
            baseGroup.title = requireNotNull(channelValue).displayTitle()
        }
        update(baseGroup)
    }

    private fun update(group: VideoGroup?) {
        disposeActions()

        if (view == null || group == null) {
            return
        }

        updateSearchState()

        // The results of a search are shown: the playlist is kept for when they close (see closeSearch)
        if (searchQueryValue != null) {
            return
        }

        requireNotNull(view).update(group)
        browseProcessor.process(group)

        // Hide loading as long as first group received
        if (!group.isEmpty()) {
            requireNotNull(view).showProgressBar(false)
            continueGroupIfShort(group)
        } else if (group.hasHiddenVideos()) {
            // Each of its videos is hidden (e.g. a channel's members-only ones): its next page, if it has one, else the loading ends.
            // This load was let go above, its end doesn't hide the loading.
            continueGroup(group)
        }

        runPendingSearch()
    }

    private fun obtainGroup(mediaItem: MediaItem, callback: OnMediaGroup, onError: OnError?, onComplete: OnComplete?) {
        Log.d(TAG, "obtainGroup: Start loading group...")

        disposeActions()

        updateAction = requireNotNull(obtainUploadsObservable(Video.from(mediaItem)))
            .subscribe(
                { group -> callback.onMediaGroup(group) },
                { error ->
                    Log.e(TAG, String.format("obtainGroup error: %s", error.message))
                    if (onError != null) {
                        onError.onError(error)
                    }
                },
                {
                    if (onComplete != null) {
                        onComplete.onComplete()
                    }
                }
            )
    }

    /**
     * Playlist usually is the first row with media items.
     *
     * NOTE: before playlist may be the video description row
     */
    private fun findPlaylistRow(mediaItemMetadata: MediaItemMetadata?): MediaGroup? {
        val suggestions = mediaItemMetadata?.suggestions ?: return null

        for (group in suggestions) {
            val mediaItems = requireNotNull(group).mediaItems
            if (mediaItems != null && mediaItems.isNotEmpty()) {
                return group
            }
        }

        return null
    }

    fun clear() {
        disposeActions()
        if (view != null) {
            requireNotNull(view).clear()
        }
        channelValue = null
        pendingGroup = null
        baseGroupValue = null
        // Another playlist is opened: a search reads its own videos. Not the pending search: it's of the playlist being opened.
        resetSearch()
    }

    fun refresh() {
        if (view == null) {
            return
        }

        // A new view (e.g. after the activity was killed) shows the playlist, not the results the old one had
        Coroutines.disposeActions(searchAction)
        searchQueryValue = null
        playlistPosition = -1
        updateSearchState()

        if (pendingGroup != null) {
            requireNotNull(view).clear()
            update(pendingGroup)
        } else if (channelValue != null) {
            requireNotNull(view).clear()
            update(requireNotNull(channelValue))
        }
    }

    /**
     * A playlist that can be searched is shown (see PlaylistSearch.getSearchablePlaylistId)
     */
    fun canSearch(): Boolean = PlaylistSearch.getSearchablePlaylistId(channelValue) != null

    /**
     * The playlist shown has the Videos/Shorts toggle of Watch later (#196): a playlist that can be searched (see canSearch), not the
     * uploads of a channel or a mix
     */
    fun hasKindToggle(): Boolean = canSearch()

    /**
     * The pages of a playlist with the Videos/Shorts toggle (see hasKindToggle) tell their shorts as the grids of Watch later do: the
     * ones nothing marks too, as YouTube serves them (see ContentService.markShortsObserve). Not the others: they show both kinds.
     */
    private fun markShorts(pages: Flow<MediaGroup>?): Flow<MediaGroup>? {
        if (pages == null || !hasKindToggle()) {
            return pages
        }

        return pages.flatMapConcat { page -> contentService.markShortsObserve(page) }
    }

    /**
     * The playlist shown shows its shorts, not its videos (see toggleKind). Its videos at first, each playlist's kind kept while the
     * app runs.
     */
    fun isShortsShown(): Boolean {
        val playlistId = PlaylistSearch.getSearchablePlaylistId(channelValue)

        return playlistId != null && shortsPlaylists.contains(playlistId)
    }

    /**
     * The Videos/Shorts toggle of the playlist shown (see hasKindToggle): its cards of the other kind, of the pages read so far
     * without reading them again, the shorts as the Shorts section shows them, then its next pages while the grid has few. The results
     * of a search go: the next search looks in the kind shown.
     */
    fun toggleKind() {
        val playlistId = PlaylistSearch.getSearchablePlaylistId(channelValue)

        if (playlistId == null || view == null) {
            return
        }

        if (!shortsPlaylists.remove(playlistId)) {
            shortsPlaylists.add(playlistId)
        }

        Coroutines.disposeActions(searchAction)
        searchQueryValue = null
        playlistPosition = -1
        // The grid of the kind, the search box without a query
        updateSearchState()

        // Not shown yet: its first page comes of the kind (see update(MediaGroup))
        val baseGroup = baseGroupValue ?: return

        if (baseGroup.changeKind(kindValue)) {
            baseGroup.refilter(null)
        }

        baseGroup.action = VideoGroup.ACTION_REPLACE
        requireNotNull(view).update(baseGroup)
        baseGroup.action = VideoGroup.ACTION_APPEND
        requireNotNull(view).updatePosition(0)
        browseProcessor.process(baseGroup)
        continueGroupIfShort(baseGroup)
    }

    /**
     * The kind the playlist shows (see toggleKind), or null without the toggle: both
     */
    @get:Nullable
    private val kindValue: Boolean? get() = if (hasKindToggle()) isShortsShown() else null

    /**
     * The videos of the kind the playlist shows (see getKind), all of them without the toggle
     */
    private fun filterKind(videos: List<Video>): List<Video> {
        val kind = kindValue ?: return videos

        val result: MutableList<Video> = ArrayList()

        for (video in videos) {
            if (video.isShorts == kind) {
                result.add(video)
            }
        }

        return result
    }

    /**
     * A playlist that shows one kind fills its grid: its next pages while it has few cards of that kind, a few pages at most (see
     * MediaServiceManager.shouldContinueTheGroup). Scrolling to its end reads on. Not past its last page.
     */
    private fun continueGroupIfShort(group: VideoGroup?) {
        val lastPage = group?.mediaGroup

        if (kindValue != null && view != null && searchQueryValue == null && lastPage != null && lastPage.nextPageKey != null &&
            mediaServiceManager.shouldContinueTheGroup(context, group, true)
        ) {
            continueGroup(group)
        }
    }

    /**
     * The query whose results are shown, null while the playlist is
     */
    val searchQuery: String?
        get() = searchQueryValue

    /**
     * Search inside the playlist shown: its videos whose title or channel has each word of the query (see PlaylistSearch), in place
     * of its cards. The playlist is read whole for the first search, the next ones search it at once.
     */
    fun onSearchSubmit(query: String?) {
        val playlistId = PlaylistSearch.getSearchablePlaylistId(channelValue)
        val queryWords = PlaylistSearch.getQueryWords(query)

        if (playlistId == null || queryWords.isEmpty() || view == null) {
            return
        }

        Coroutines.disposeActions(searchAction)
        requireNotNull(view).showProgressBar(true)

        searchAction = getPlaylistVideos(playlistId)
            .flatMapConcat { playlist ->
                // Of the kind the playlist shows (see toggleKind)
                val found = filterKind(playlist.find(queryWords))
                val group = PlaylistSearch.toMediaGroup(found, MediaGroup.TYPE_CHANNEL_UPLOADS)
                // What hides some of them after a lookup is known before the results are made (see VideoGroup.add)
                hiddenResolver.resolve(context, flowOf(group))
                    .map { Found(playlist, found) }
            }
            .subscribe(
                { found -> showResults(query, found) },
                { error ->
                    Log.e(TAG, String.format("onSearchSubmit error: %s", error.message))
                    // Read again by the next search
                    playlistVideos = null
                    searchPlaylistId = null

                    if (view != null) {
                        requireNotNull(view).showProgressBar(false)
                    }

                    MessageHelpers.showLongMessage(context, ErrorMessages.describe(error))
                }
            )
    }

    /**
     * Search in playlist of a card's menu: inside the playlist shown here, else inside the card's playlist, opened as Open playlist
     * opens it and searched once it's open
     */
    fun searchPlaylist(video: Video?, query: String?) {
        val playlistId = PlaylistSearch.getSearchablePlaylistId(video)

        if (playlistId == null || PlaylistSearch.getQueryWords(query).isEmpty()) {
            return
        }

        if (view != null && viewManager.topView == ChannelUploadsView::class.java &&
            playlistId == PlaylistSearch.getSearchablePlaylistId(channelValue)
        ) {
            onSearchSubmit(query)
            return
        }

        pendingQuery = query
        pendingQueryPlaylistId = playlistId
        pendingQueryTimeMs = SystemClock.elapsedRealtime()

        // As Open playlist (see VideoMenuPresenter.appendOpenPlaylistButton)
        if (video != null && video.isPlaylistAsChannel() && ChannelPresenter.canOpenChannel(video)) {
            MediaServiceManager.chooseChannelPresenter(context, video)
        } else {
            openChannel(video)
        }
    }

    /**
     * Back while the results of a search are shown: the playlist again, on the card selected before
     * @return true when they were
     */
    fun onBack(): Boolean {
        if (searchQueryValue == null) {
            // A search still running ends with the screen
            Coroutines.disposeActions(searchAction)
            return false
        }

        closeSearch()

        return true
    }

    private fun closeSearch() {
        Coroutines.disposeActions(searchAction)
        searchQueryValue = null
        val position = playlistPosition
        playlistPosition = -1

        if (view == null) {
            return
        }

        requireNotNull(view).updateSearchQuery(null)
        requireNotNull(view).showProgressBar(false)

        val baseGroup = baseGroupValue
        if (baseGroup != null && !baseGroup.isEmpty()) {
            // Its cards as they were, also the ones its next pages added: no reading again
            baseGroup.action = VideoGroup.ACTION_REPLACE
            requireNotNull(view).update(baseGroup)
            baseGroup.action = VideoGroup.ACTION_APPEND
            requireNotNull(view).updatePosition(position)
        } else {
            // Not shown yet when the results came
            refresh()
        }
    }

    private fun showResults(query: String?, found: Found) {
        if (view == null) {
            return
        }

        requireNotNull(view).showProgressBar(false)

        val results = VideoGroup.from(null as MediaGroup?)
        results.type = MediaGroup.TYPE_CHANNEL_UPLOADS
        results.title = found.playlist.groupValue.title

        for (video in found.videos) {
            // Left out when it's hidden, as on the playlist's cards (see VideoGroup.add)
            results.add(results.videos.size, video)
        }

        if (results.isEmpty()) {
            MessageHelpers.showMessage(context, R.string.nothing_found)
            return
        }

        // Playback goes on through the playlist, not through the results (see PlaylistSearch.Videos)
        for (video in results.videos) {
            video.group = found.playlist.groupValue
        }

        if (searchQueryValue == null) {
            playlistPosition = requireNotNull(view).position
        }

        searchQueryValue = query
        // The playlist's loads: their cards would go after the results
        Coroutines.disposeActions(updateAction, scrollAction)
        results.action = VideoGroup.ACTION_REPLACE
        requireNotNull(view).update(results)
        requireNotNull(view).updateSearchQuery(query)
        browseProcessor.process(results)
    }

    /**
     * The playlist read whole, once while it's open: a search typed while it's read waits for the same read
     */
    private fun getPlaylistVideos(playlistId: String): Flow<PlaylistSearch.Videos> {
        if (playlistVideos == null || playlistId != searchPlaylistId) {
            // The title of its cards' group, as the playlist's (see update(MediaGroup))
            val title = if (baseGroupValue != null && !TextUtils.isEmpty(requireNotNull(baseGroupValue).title)) {
                requireNotNull(baseGroupValue).title
            } else {
                channelValue?.displayTitle()
            }
            searchPlaylistId = playlistId
            loadedVideos = null
            playlistVideos = playlistReader.read(playlistId)
                // Thousands of videos: matched off the main thread
                .map { playlist ->
                    PlaylistSearch.Videos(playlist, if (!TextUtils.isEmpty(playlist.title)) playlist.title else title)
                }
                .flowOn(Dispatchers.Default)
                .onEach { videos ->
                    // Of the playlist still open (see onVideoRemoved)
                    if (playlistId == searchPlaylistId) {
                        loadedVideos = videos
                    }
                }
                .cacheIn(scope)
        }

        return requireNotNull(playlistVideos)
    }

    /**
     * Taken out of the playlist (e.g. Remove from playlist): out of what a search finds, and of the playlist the results close to
     */
    private fun onVideoRemoved(video: Video?) {
        if (video == null) {
            return
        }

        if (searchQueryValue != null && baseGroupValue != null) {
            requireNotNull(baseGroupValue).remove(video)
        }

        loadedVideos?.remove(video.videoId)
    }

    private fun runPendingSearch() {
        val query = pendingQuery
        val playlistId = pendingQueryPlaylistId
        pendingQuery = null
        pendingQueryPlaylistId = null

        // Of the playlist opened for it, not of another one opened since, nor of an opening long after
        if (query != null && playlistId != null && playlistId == PlaylistSearch.getSearchablePlaylistId(channelValue) &&
            SystemClock.elapsedRealtime() - pendingQueryTimeMs <= PENDING_SEARCH_MAX_MS
        ) {
            onSearchSubmit(query)
        }
    }

    private fun updateSearchState() {
        if (view != null) {
            requireNotNull(view).updateSearchEnabled(canSearch())
            requireNotNull(view).updateSearchQuery(searchQueryValue)
            requireNotNull(view).setKind(hasKindToggle(), isShortsShown())
        }
    }

    private fun resetSearch() {
        Coroutines.disposeActions(searchAction)
        searchPlaylistId = null
        playlistVideos = null
        loadedVideos = null
        searchQueryValue = null
        playlistPosition = -1

        if (view != null) {
            requireNotNull(view).updateSearchQuery(null)
        }
    }

    /**
     * The videos a search found, of the playlist read whole
     */
    private class Found(val playlist: PlaylistSearch.Videos, val videos: List<Video>)

    companion object {
        private const val TAG = "ChannelUploadsPresenter"

        // A search of another screen waits this long for its playlist to open (see searchPlaylist): an open that failed (e.g. no network)
        // never runs it on a later opening of the playlist
        private const val PENDING_SEARCH_MAX_MS = 60_000L
    }
}
