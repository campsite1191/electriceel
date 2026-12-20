package com.campsite1191.cove.smartyoutubetv2.common.app.presenters

import android.annotation.SuppressLint
import android.content.Context
import android.os.SystemClock
import android.text.TextUtils
import android.util.Log
import androidx.annotation.Nullable
import com.campsite1191.cove.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.sharedutils.helpers.MessageHelpers
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SimpleMediaItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.VideoGroup
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.VideoActionPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.VideoMenuPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.VideoMenuPresenter.VideoMenuCallback
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.interfaces.VideoGroupPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.views.ChannelUploadsView
import com.campsite1191.cove.smartyoutubetv2.common.misc.BrowseProcessorManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.HiddenVideoResolver
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager.OnComplete
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager.OnError
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager.OnMediaGroup
import com.campsite1191.cove.smartyoutubetv2.common.misc.PlaylistOrderKeeper
import com.campsite1191.cove.smartyoutubetv2.common.misc.PlaylistSearch
import com.campsite1191.cove.smartyoutubetv2.common.utils.ErrorMessages
import io.reactivex.Observable
import io.reactivex.android.schedulers.AndroidSchedulers
import io.reactivex.disposables.Disposable
import io.reactivex.schedulers.Schedulers
import java.util.ArrayList
import java.util.HashSet

class ChannelUploadsPresenter(context: Context?) : BasePresenter<ChannelUploadsView>(context), VideoGroupPresenter {
    private val mBrowseProcessor: BrowseProcessorManager = BrowseProcessorManager(context) { video -> syncItem(video) }
    private var mUpdateAction: Disposable? = null
    private var mScrollAction: Disposable? = null
    private var mChannel: Video? = null
    private var mPendingGroup: MediaGroup? = null
    private var mBaseGroup: VideoGroup? = null

    // Search inside the playlist (see PlaylistSearch). The playlist is read whole once, for each search while it's open.
    private var mSearchAction: Disposable? = null
    private var mSearchPlaylistId: String? = null
    private var mPlaylistVideos: Observable<PlaylistSearch.Videos>? = null
    private var mLoadedVideos: PlaylistSearch.Videos? = null

    // The query whose results are shown, null while the playlist is
    private var mSearchQuery: String? = null

    // The card selected in the playlist before the results took its place
    private var mPlaylistPosition = -1

    // The playlists that show their shorts, not their videos (see toggleKind): each one's kind kept while the app runs
    private val mShortsPlaylists: MutableSet<String> = HashSet()

    // Search in playlist of a card of another screen (see searchPlaylist): run once its playlist is open here
    private var mPendingQuery: String? = null
    private var mPendingQueryPlaylistId: String? = null
    private var mPendingQueryTimeMs = 0L

    // Reads a playlist whole (see ContentService.getPlaylistVideosObserve). Replaced in tests.
    @JvmField
    var mPlaylistReader: PlaylistReader = PlaylistReader { playlistId -> getContentService().getPlaylistVideosObserve(playlistId) }

    // Holds the found videos until what hides some of them after a lookup is known (see HiddenVideoResolver). Replaced in tests.
    @JvmField
    var mHiddenResolver: HiddenResolver =
        HiddenResolver { context, found -> HiddenVideoResolver.resolveGroup(context, found, null) }

    fun interface PlaylistReader {
        fun read(playlistId: String): Observable<MediaGroup>
    }

    fun interface HiddenResolver {
        fun resolve(context: Context?, found: Observable<MediaGroup>): Observable<MediaGroup>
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

        refresh()
    }

    override fun onViewDestroyed() {
        super.onViewDestroyed()
        disposeActions()
        RxHelper.disposeActions(mSearchAction)
    }

    override fun onFinish() {
        super.onFinish()

        // Destroy the cache only (!) when user pressed back (e.g. wants to explicitly kill the activity)
        // Otherwise keep the cache to easily restore in case activity is killed by the system.
        disposeActions()
        mChannel = null
        mPendingGroup = null
        mBaseGroup = null
        resetSearch()
        mPendingQuery = null
        mPendingQueryPlaylistId = null
    }

    override fun onVideoItemSelected(item: Video) {
        // NOP
    }

    override fun onVideoItemClicked(item: Video) {
        VideoActionPresenter.instance(context).apply(item)
    }

    override fun onVideoItemLongClicked(item: Video) {
        VideoMenuPresenter.instance(context!!).showMenu(item) { videoItem, action ->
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
        if (mSearchQuery != null) {
            return
        }

        val group = item.getGroup()

        if (group == null) {
            Log.e(TAG, "Can't scroll. VideoGroup is null.")
            return
        }

        Log.d(TAG, "onScrollEnd: Group title: " + group.getTitle())

        val scrollInProgress = mScrollAction != null && !mScrollAction!!.isDisposed

        if (!scrollInProgress) {
            continueGroup(group)
        }
    }

    override fun hasPendingActions(): Boolean = RxHelper.isAnyActionRunning(mScrollAction, mUpdateAction)

    fun openChannel(item: Video?) {
        // Working with uploads or playlists
        if (item == null || (!item.hasNestedItems() && !item.hasPlaylist())) {
            return
        }

        clear()

        mChannel = item
        // The search box of this playlist, not of the one shown before
        updateSearchState()

        getViewManager().startView(ChannelUploadsView::class.java)

        if (view != null) {
            update(item)
        }
    }

    fun obtainGroup(item: Video?, callback: OnMediaGroup) {
        obtainGroup(item, callback, null, null)
    }

    fun obtainGroup(item: Video?, callback: OnMediaGroup, onError: OnError?, onComplete: OnComplete?) {
        if (item != null && item.mediaItem != null) {
            obtainGroup(item.mediaItem!!, callback, onError, onComplete)
        }
    }

    fun obtainUploadsObservable(item: Video?): Observable<MediaGroup>? {
        if (item == null) {
            return null
        }

        if (item.mediaItem == null) {
            item.mediaItem = SimpleMediaItem.from(item)
        }

        disposeActions()

        val uploads: Observable<MediaGroup> = if (item.hasNestedItems() || item.isChannel()) {
            getContentService().getGroupObserve(item.mediaItem ?: SimpleMediaItem.from(item))
        } else if (item.hasReloadPageKey()) {
            getContentService().getGroupObserve(item.getReloadPageKey())
        } else {
            getMediaItemService().getMetadataObserve(item.videoId, item.playlistId, 0, item.playlistParams)
                .flatMap { mediaItemMetadata -> Observable.just(findPlaylistRow(mediaItemMetadata)) }
        }

        // A playlist, e.g. a pinned one or one opened with Open playlist (a card of the Playlists section: see MediaServiceManager.loadChannelRows)
        return PlaylistOrderKeeper.beforeLoad(context, item.findPlaylistId(), uploads)
    }

    fun getChannel(): Video? = mChannel

    fun setChannel(channel: Video?) {
        mChannel = channel
        // The search box of this playlist, not of the one shown before
        updateSearchState()
    }

    private fun disposeActions() {
        RxHelper.disposeActions(mUpdateAction, mScrollAction)
        MediaServiceManager.instance().disposeActions()
        mBrowseProcessor.dispose()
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

        Log.d(TAG, "continueGroup: start continue group: " + group.getTitle())

        view!!.showProgressBar(true)

        val mediaGroup = group.getMediaGroup()

        val continuation = HiddenVideoResolver.resolveGroup(
            context, markShorts(getContentService().continueGroupObserve(mediaGroup))!!, group.getSection()
        )

        mScrollAction = continuation
            .subscribe(
                { continueMediaGroup ->
                    val newGroup = VideoGroup.from(group, continueMediaGroup)
                    view!!.update(newGroup)
                    mBrowseProcessor.process(newGroup)
                },
                { error ->
                    Log.e(TAG, String.format("continueGroup error: %s", error.message))
                    if (view != null) {
                        view!!.showProgressBar(false)
                    }
                },
                {
                    if (view != null) {
                        view!!.showProgressBar(false)
                    }

                    continueGroupIfShort(group)
                }
            )
    }

    private fun update(item: Video) {
        // Liked music fix - not all videos displayed. The behavior with other playlists is buggy.
        if (Helpers.equals(item.playlistId, Video.PLAYLIST_LIKED_MUSIC)) {
            update(item.getGroup())
        } else {
            update(obtainUploadsObservable(item))
        }
    }

    private fun update(group: Observable<MediaGroup>?) {
        Log.d(TAG, "update: Start loading a group...")

        disposeActions()

        view!!.showProgressBar(true)

        // The uploads group has no sidebar section (see update(MediaGroup))
        mUpdateAction = HiddenVideoResolver.resolveGroup(context, markShorts(group)!!, null)
            .subscribe(
                { mediaGroup -> update(mediaGroup) },
                { error ->
                    Log.e(TAG, String.format("update error: %s", error.message))
                    view!!.showProgressBar(false)
                },
                { view!!.showProgressBar(false) }
            )
    }

    fun update(mediaGroup: MediaGroup?) {
        // The view could be running in the background
        getViewManager().startView(ChannelUploadsView::class.java)

        if (view == null) { // starting from outside (e.g. MediaServiceManager)
            mPendingGroup = mediaGroup // start loading from this group
            return
        }

        val shownGroup = mBaseGroup
        mBaseGroup = if (shownGroup != null) VideoGroup.from(shownGroup, mediaGroup) else VideoGroup.from(mediaGroup)
        val baseGroup = mBaseGroup!!
        // Of the kind the playlist shows (see toggleKind): its first page filtered once it's made, the next ones as they're added
        if (baseGroup.setKind(getKind())) {
            baseGroup.refilter(null)
        }
        if (mChannel != null && TextUtils.isEmpty(baseGroup.getTitle())) {
            baseGroup.setTitle(mChannel!!.getTitle())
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
        if (mSearchQuery != null) {
            return
        }

        view!!.update(group)
        mBrowseProcessor.process(group)

        // Hide loading as long as first group received
        if (!group.isEmpty()) {
            view!!.showProgressBar(false)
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

        mUpdateAction = obtainUploadsObservable(Video.from(mediaItem))!!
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
            val mediaItems = group!!.mediaItems
            if (mediaItems != null && mediaItems.isNotEmpty()) {
                return group
            }
        }

        return null
    }

    fun clear() {
        disposeActions()
        if (view != null) {
            view!!.clear()
        }
        mChannel = null
        mPendingGroup = null
        mBaseGroup = null
        // Another playlist is opened: a search reads its own videos. Not the pending search: it's of the playlist being opened.
        resetSearch()
    }

    fun refresh() {
        if (view == null) {
            return
        }

        // A new view (e.g. after the activity was killed) shows the playlist, not the results the old one had
        RxHelper.disposeActions(mSearchAction)
        mSearchQuery = null
        mPlaylistPosition = -1
        updateSearchState()

        if (mPendingGroup != null) {
            view!!.clear()
            update(mPendingGroup)
        } else if (mChannel != null) {
            view!!.clear()
            update(mChannel!!)
        }
    }

    /**
     * A playlist that can be searched is shown (see PlaylistSearch.getSearchablePlaylistId)
     */
    fun canSearch(): Boolean = PlaylistSearch.getSearchablePlaylistId(mChannel) != null

    /**
     * The playlist shown has the Videos/Shorts toggle of Watch later (#196): a playlist that can be searched (see canSearch), not the
     * uploads of a channel or a mix
     */
    fun hasKindToggle(): Boolean = canSearch()

    /**
     * The pages of a playlist with the Videos/Shorts toggle (see hasKindToggle) tell their shorts as the grids of Watch later do: the
     * ones nothing marks too, as YouTube serves them (see ContentService.markShortsObserve). Not the others: they show both kinds.
     */
    private fun markShorts(pages: Observable<MediaGroup>?): Observable<MediaGroup>? {
        if (pages == null || !hasKindToggle()) {
            return pages
        }

        return pages.concatMap { page -> getContentService().markShortsObserve(page) }
    }

    /**
     * The playlist shown shows its shorts, not its videos (see toggleKind). Its videos at first, each playlist's kind kept while the
     * app runs.
     */
    fun isShortsShown(): Boolean {
        val playlistId = PlaylistSearch.getSearchablePlaylistId(mChannel)

        return playlistId != null && mShortsPlaylists.contains(playlistId)
    }

    /**
     * The Videos/Shorts toggle of the playlist shown (see hasKindToggle): its cards of the other kind, of the pages read so far
     * without reading them again, the shorts as the Shorts section shows them, then its next pages while the grid has few. The results
     * of a search go: the next search looks in the kind shown.
     */
    fun toggleKind() {
        val playlistId = PlaylistSearch.getSearchablePlaylistId(mChannel)

        if (playlistId == null || view == null) {
            return
        }

        if (!mShortsPlaylists.remove(playlistId)) {
            mShortsPlaylists.add(playlistId)
        }

        RxHelper.disposeActions(mSearchAction)
        mSearchQuery = null
        mPlaylistPosition = -1
        // The grid of the kind, the search box without a query
        updateSearchState()

        // Not shown yet: its first page comes of the kind (see update(MediaGroup))
        val baseGroup = mBaseGroup ?: return

        if (baseGroup.setKind(getKind())) {
            baseGroup.refilter(null)
        }

        baseGroup.setAction(VideoGroup.ACTION_REPLACE)
        view!!.update(baseGroup)
        baseGroup.setAction(VideoGroup.ACTION_APPEND)
        view!!.setPosition(0)
        mBrowseProcessor.process(baseGroup)
        continueGroupIfShort(baseGroup)
    }

    /**
     * The kind the playlist shows (see toggleKind), or null without the toggle: both
     */
    @Nullable
    private fun getKind(): Boolean? = if (hasKindToggle()) isShortsShown() else null

    /**
     * The videos of the kind the playlist shows (see getKind), all of them without the toggle
     */
    private fun filterKind(videos: List<Video>): List<Video> {
        val kind = getKind() ?: return videos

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
        val lastPage = group?.getMediaGroup()

        if (getKind() != null && view != null && mSearchQuery == null && lastPage != null && lastPage.nextPageKey != null &&
            MediaServiceManager.instance().shouldContinueTheGroup(context, group, true)
        ) {
            continueGroup(group)
        }
    }

    /**
     * The query whose results are shown, null while the playlist is
     */
    val searchQuery: String?
        get() = mSearchQuery

    /**
     * Search inside the playlist shown: its videos whose title or channel has each word of the query (see PlaylistSearch), in place
     * of its cards. The playlist is read whole for the first search, the next ones search it at once.
     */
    fun onSearchSubmit(query: String?) {
        val playlistId = PlaylistSearch.getSearchablePlaylistId(mChannel)
        val queryWords = PlaylistSearch.getQueryWords(query)

        if (playlistId == null || queryWords.isEmpty() || view == null) {
            return
        }

        RxHelper.disposeActions(mSearchAction)
        view!!.showProgressBar(true)

        mSearchAction = getPlaylistVideos(playlistId)
            .concatMap { playlist ->
                // Of the kind the playlist shows (see toggleKind)
                val found = filterKind(playlist.find(queryWords))
                val group = PlaylistSearch.toMediaGroup(found, MediaGroup.TYPE_CHANNEL_UPLOADS)
                // What hides some of them after a lookup is known before the results are made (see VideoGroup.add)
                mHiddenResolver.resolve(context, Observable.just(group))
                    .map { Found(playlist, found) }
            }
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe(
                { found -> showResults(query, found) },
                { error ->
                    Log.e(TAG, String.format("onSearchSubmit error: %s", error.message))
                    // Read again by the next search
                    mPlaylistVideos = null
                    mSearchPlaylistId = null

                    if (view != null) {
                        view!!.showProgressBar(false)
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

        if (view != null && getViewManager().topView == ChannelUploadsView::class.java &&
            playlistId == PlaylistSearch.getSearchablePlaylistId(mChannel)
        ) {
            onSearchSubmit(query)
            return
        }

        mPendingQuery = query
        mPendingQueryPlaylistId = playlistId
        mPendingQueryTimeMs = SystemClock.elapsedRealtime()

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
        if (mSearchQuery == null) {
            // A search still running ends with the screen
            RxHelper.disposeActions(mSearchAction)
            return false
        }

        closeSearch()

        return true
    }

    private fun closeSearch() {
        RxHelper.disposeActions(mSearchAction)
        mSearchQuery = null
        val position = mPlaylistPosition
        mPlaylistPosition = -1

        if (view == null) {
            return
        }

        view!!.setSearchQuery(null)
        view!!.showProgressBar(false)

        val baseGroup = mBaseGroup
        if (baseGroup != null && !baseGroup.isEmpty()) {
            // Its cards as they were, also the ones its next pages added: no reading again
            baseGroup.setAction(VideoGroup.ACTION_REPLACE)
            view!!.update(baseGroup)
            baseGroup.setAction(VideoGroup.ACTION_APPEND)
            view!!.setPosition(position)
        } else {
            // Not shown yet when the results came
            refresh()
        }
    }

    private fun showResults(query: String?, found: Found) {
        if (view == null) {
            return
        }

        view!!.showProgressBar(false)

        val results = VideoGroup.from(null as MediaGroup?)
        results.setType(MediaGroup.TYPE_CHANNEL_UPLOADS)
        results.setTitle(found.playlist.getGroup().getTitle())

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
            video.setGroup(found.playlist.getGroup())
        }

        if (mSearchQuery == null) {
            mPlaylistPosition = view!!.position
        }

        mSearchQuery = query
        // The playlist's loads: their cards would go after the results
        RxHelper.disposeActions(mUpdateAction, mScrollAction)
        results.setAction(VideoGroup.ACTION_REPLACE)
        view!!.update(results)
        view!!.setSearchQuery(query)
        mBrowseProcessor.process(results)
    }

    /**
     * The playlist read whole, once while it's open: a search typed while it's read waits for the same read
     */
    private fun getPlaylistVideos(playlistId: String): Observable<PlaylistSearch.Videos> {
        if (mPlaylistVideos == null || playlistId != mSearchPlaylistId) {
            // The title of its cards' group, as the playlist's (see update(MediaGroup))
            val title = if (mBaseGroup != null && !TextUtils.isEmpty(mBaseGroup!!.getTitle())) {
                mBaseGroup!!.getTitle()
            } else {
                mChannel?.getTitle()
            }
            mSearchPlaylistId = playlistId
            mLoadedVideos = null
            mPlaylistVideos = mPlaylistReader.read(playlistId)
                // Thousands of videos: matched off the main thread
                .observeOn(Schedulers.computation())
                .map { playlist ->
                    PlaylistSearch.Videos(playlist, if (!TextUtils.isEmpty(playlist.title)) playlist.title else title)
                }
                .observeOn(AndroidSchedulers.mainThread())
                .doOnNext { videos ->
                    // Of the playlist still open (see onVideoRemoved)
                    if (playlistId == mSearchPlaylistId) {
                        mLoadedVideos = videos
                    }
                }
                .cache()
        }

        return mPlaylistVideos!!
    }

    /**
     * Taken out of the playlist (e.g. Remove from playlist): out of what a search finds, and of the playlist the results close to
     */
    private fun onVideoRemoved(video: Video?) {
        if (video == null) {
            return
        }

        if (mSearchQuery != null && mBaseGroup != null) {
            mBaseGroup!!.remove(video)
        }

        mLoadedVideos?.remove(video.videoId)
    }

    private fun runPendingSearch() {
        val query = mPendingQuery
        val playlistId = mPendingQueryPlaylistId
        mPendingQuery = null
        mPendingQueryPlaylistId = null

        // Of the playlist opened for it, not of another one opened since, nor of an opening long after
        if (query != null && playlistId != null && playlistId == PlaylistSearch.getSearchablePlaylistId(mChannel) &&
            SystemClock.elapsedRealtime() - mPendingQueryTimeMs <= PENDING_SEARCH_MAX_MS
        ) {
            onSearchSubmit(query)
        }
    }

    private fun updateSearchState() {
        if (view != null) {
            view!!.setSearchEnabled(canSearch())
            view!!.setSearchQuery(mSearchQuery)
            view!!.setKind(hasKindToggle(), isShortsShown())
        }
    }

    private fun resetSearch() {
        RxHelper.disposeActions(mSearchAction)
        mSearchPlaylistId = null
        mPlaylistVideos = null
        mLoadedVideos = null
        mSearchQuery = null
        mPlaylistPosition = -1

        if (view != null) {
            view!!.setSearchQuery(null)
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

        @SuppressLint("StaticFieldLeak")
        private var sInstance: ChannelUploadsPresenter? = null

        @JvmStatic
        fun instance(context: Context?): ChannelUploadsPresenter {
            val current = sInstance ?: ChannelUploadsPresenter(context).also { sInstance = it }

            current.context = context

            return current
        }
    }
}
