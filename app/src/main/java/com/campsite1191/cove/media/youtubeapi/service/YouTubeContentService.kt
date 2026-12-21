package com.campsite1191.cove.media.youtubeapi.service

import android.util.Log
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.ContentService
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.media.youtubeapi.actions.ActionsService
import com.campsite1191.cove.media.youtubeapi.actions.ActionsServiceWrapper
import com.campsite1191.cove.media.youtubeapi.browse.v1.BrowseService
import com.campsite1191.cove.media.youtubeapi.browse.v2.BrowseService2
import com.campsite1191.cove.media.youtubeapi.browse.v2.BrowseService2Wrapper
import com.campsite1191.cove.media.youtubeapi.browse.v2.HistoryShortsCache
import com.campsite1191.cove.media.youtubeapi.browse.v2.ShortsProbe
import com.campsite1191.cove.media.youtubeapi.channelfeed.ChannelFeedService
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup.BaseMediaGroup
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup.SearchContinuationMediaGroup
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup.SearchSectionMediaGroup
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup.SuggestionsGroup
import com.campsite1191.cove.media.youtubeapi.next.v2.WatchNextService
import com.campsite1191.cove.media.youtubeapi.next.v2.WatchNextServiceWrapper
import com.campsite1191.cove.media.youtubeapi.search.v1.SearchService
import com.campsite1191.cove.media.youtubeapi.search.v1.SearchServiceWrapper
import com.campsite1191.cove.media.youtubeapi.search.v2.SearchService2
import com.campsite1191.cove.media.youtubeapi.search.v2.SearchService2Wrapper
import com.campsite1191.cove.media.youtubeapi.service.data.YouTubeMediaGroup
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.media.youtubeapi.utils.UtilsService
import io.reactivex.Observable
import io.reactivex.ObservableEmitter
import java.util.Collections

internal class YouTubeContentService private constructor() : ContentService {
    companion object {
        private val TAG = YouTubeContentService::class.java.simpleName

        /**
         * Of a section's rows (Home, a channel, News): the pages of them read one after another as the section loads, about 4 rows each
         * (see emitGroupsPartial). The server says whether another follows: News, Music, Sports and Live ended at their second page
         * (signed out, 2026-12-14). One that never stopped saying so would be read for as long as the section stays open, behind the
         * player too, every page's rows kept.
         */
        const val MAX_SECTION_LIST_PAGES = 30

        private var sInstance: YouTubeContentService? = null

        @JvmStatic
        fun instance(): ContentService {
            if (sInstance == null) {
                sInstance = YouTubeContentService()
            }

            return sInstance!!
        }

        private fun getSignInService(): YouTubeSignInService = YouTubeSignInService.instance()

        private fun getActionsService(): ActionsService = ActionsServiceWrapper.instance()

        private fun getSearchService(): SearchService = SearchServiceWrapper.instance()

        private fun getSearchService2(): SearchService2 = SearchService2Wrapper

        private fun getBrowseService(): BrowseService = BrowseService.instance()

        private fun getBrowseService2(): BrowseService2 = BrowseService2Wrapper

        private fun getWatchNextService(): WatchNextService = WatchNextServiceWrapper

        private fun getMediaServiceData(): MediaServiceData? = MediaServiceData.instance()

        @Suppress("UNCHECKED_CAST")
        private fun List<MediaGroup?>?.asGroups(): List<MediaGroup>? = this as List<MediaGroup>?
    }

    init {
        Log.d(TAG, "Starting...")
    }

    override fun getSearch(searchText: String?): List<MediaGroup>? {
        checkSigned()

        return getSearchService2().getSearch(searchText)
    }

    override fun getSearch(searchText: String?, options: Int): List<MediaGroup>? {
        checkSigned()

        return getSearchService2().getSearch(searchText, options)
    }

    override fun getSearchObserve(searchText: String?): Observable<List<MediaGroup>> {
        return RxHelper.fromCallable { getSearch(searchText) }
    }

    override fun getSearchObserve(searchText: String?, options: Int): Observable<List<MediaGroup>> {
        return RxHelper.fromCallable { getSearch(searchText, options) }
    }

    override fun getSearchTags(searchText: String?): List<String>? {
        checkSigned()

        return getSearchService2().getSearchTags(searchText)
    }

    override fun getSearchTagsObserve(searchText: String?): Observable<List<String>> {
        return RxHelper.fromCallable { getSearchTags(searchText) }
    }

    override fun getChannelNamesObserve(query: String?): Observable<List<String>> {
        return RxHelper.fromCallable { getSearchService2().getChannelNames(query) }
    }

    override fun getChannelsByNameObserve(name: String?): Observable<List<MediaItem>> {
        return RxHelper.fromCallable { getSearchService2().getChannels(name) }
    }

    override fun getSubscriptions(): MediaGroup? {
        Log.d(TAG, "Getting subscriptions...")

        checkSigned()

        return getBrowseService2().getSubscriptions()
    }

    override fun getSubscriptionsObserve(): Observable<MediaGroup> {
        return RxHelper.fromCallable { getSubscriptions() }
    }

    override fun getChannelFeed(vararg channelIds: String): MediaGroup? {
        checkSigned()

        return ChannelFeedService.getFeed(channelIds.toList())
    }

    override fun getChannelFeedObserve(vararg channelIds: String): Observable<MediaGroup> {
        return RxHelper.fromCallable { getChannelFeed(*channelIds) }
    }

    override fun getSubscribedChannels(): MediaGroup? {
        checkSigned()

        return getBrowseService2().getSubscribedChannels()
    }

    override fun getSubscribedChannelsByNewContent(): MediaGroup? {
        checkSigned()

        return getBrowseService2().getSubscribedChannelsByNewContent()
    }

    override fun getSubscribedChannelsByName(): MediaGroup? {
        checkSigned()

        return getBrowseService2().getSubscribedChannelsByName()
    }

    override fun getSubscribedChannelsByLastViewed(): MediaGroup? {
        checkSigned()

        return getBrowseService2().getSubscribedChannels()
    }

    override fun getSubscribedChannelsObserve(): Observable<MediaGroup> {
        return RxHelper.fromCallable { getSubscribedChannels() }
    }

    override fun getSubscribedChannelsByNewContentObserve(): Observable<MediaGroup> {
        return RxHelper.fromCallable { getSubscribedChannelsByNewContent() }
    }

    override fun getSubscribedChannelsByNameObserve(): Observable<MediaGroup> {
        return RxHelper.fromCallable { getSubscribedChannelsByName() }
    }

    override fun getSubscribedChannelsByLastViewedObserve(): Observable<MediaGroup> {
        return RxHelper.fromCallable { getSubscribedChannelsByLastViewed() }
    }

    override fun getRecommended(): MediaGroup? {
        Log.d(TAG, "Getting recommended...")

        checkSigned()

        val home = getBrowseService2().getHome()

        val groups = home?.first

        return if (groups != null && groups.isNotEmpty()) groups[0] else null
    }

    override fun getRecommendedObserve(): Observable<MediaGroup> {
        return RxHelper.fromCallable { getRecommended() }
    }

    override fun getHistory(): MediaGroup? {
        Log.d(TAG, "Getting history...")

        checkSigned()

        return getBrowseService2().getHistory()
    }

    override fun getHistoryObserve(): Observable<MediaGroup> {
        return RxHelper.fromCallable { getHistory() }
    }

    override fun getHistoryRows(): List<MediaGroup>? {
        Log.d(TAG, "Getting history rows...")

        checkSigned()

        return getBrowseService2().getHistoryRows()
    }

    override fun getHistoryRowsObserve(): Observable<List<MediaGroup>> {
        // One emission: the shorts row is there with the videos, not popped in under them
        return RxHelper.create { emitter -> emitGroups(emitter, getHistoryRows()) }
    }

    override fun getHistoryVideos(): MediaGroup? {
        Log.d(TAG, "Getting history videos...")

        checkSigned()

        return getBrowseService2().getHistoryVideos()
    }

    override fun getHistoryVideosObserve(): Observable<MediaGroup> {
        return RxHelper.fromCallable { getHistoryVideos() }
    }

    override fun getHistoryShortsObserve(): Observable<MediaGroup> {
        return RxHelper.fromCallable {
            checkSigned()

            getBrowseService2().getHistoryShorts()
        }
    }

    override fun getWatchLater(): MediaGroup? {
        checkSigned()

        return getBrowseService2().getWatchLater()
    }

    override fun getWatchLaterObserve(): Observable<MediaGroup> {
        return RxHelper.fromCallable { getWatchLater() }
    }

    override fun getWatchLaterVideosObserve(): Observable<MediaGroup> {
        return RxHelper.fromCallable {
            checkSigned()

            getBrowseService2().getWatchLaterVideos()
        }
    }

    override fun getWatchLaterShortsObserve(): Observable<MediaGroup> {
        return RxHelper.fromCallable {
            checkSigned()

            getBrowseService2().getWatchLaterShorts()
        }
    }

    override fun getGroup(reloadPageKey: String?): MediaGroup? {
        return getBrowseService2().getGroup(reloadPageKey!!, MediaGroup.TYPE_UNDEFINED, null)
    }

    override fun getGroup(mediaItem: MediaItem?): MediaGroup? {
        val item = mediaItem!!
        val reloadPageKey = item.reloadPageKey
        return if (reloadPageKey != null) {
            getBrowseService2().getGroup(reloadPageKey, item.type, item.title)
        } else {
            getBrowseService2().getChannelAsGrid(item.channelId)
        }
    }

    override fun getGroupObserve(mediaItem: MediaItem?): Observable<MediaGroup> {
        return RxHelper.fromCallable { getGroup(mediaItem) }
    }

    override fun getGroupObserve(reloadPageKey: String?): Observable<MediaGroup> {
        return RxHelper.fromCallable { getGroup(reloadPageKey) }
    }

    override fun getHome(): List<MediaGroup>? {
        checkSigned()

        val result: MutableList<MediaGroup> = ArrayList()
        val home = getBrowseService2().getHome()
        val groups = home?.first

        if (groups == null) {
            Log.e(TAG, "Home group is empty")
            return null
        }

        for (group in groups) {
            // Load chips
            if (group != null && group.isEmpty()) {
                val sections = getBrowseService2().continueEmptyGroup(group)

                if (sections != null) {
                    result.addAll(sections.filterNotNull())
                }
            } else if (group != null) {
                result.add(group)
            }
        }

        return result
    }

    override fun getHomeObserve(): Observable<List<MediaGroup>> {
        return RxHelper.create { emitter ->
            checkSigned()

            emitGroups(emitter, getBrowseService2().getHome())
        }
    }

    override fun getShortsObserve(): Observable<MediaGroup> {
        return RxHelper.create { emitter ->
            checkSigned()

            val shorts = getBrowseService2().getShorts()

            if (shorts != null && shorts.nextPageKey != null) {
                emitGroup(emitter, shorts)
            } else {
                emitGroupPartial(emitter, shorts)
                emitGroup(emitter, getBrowseService2().getShorts2())
            }
        }
    }

    override fun getKidsHomeObserve(): Observable<List<MediaGroup>> {
        return RxHelper.create { emitter ->
            checkSigned()

            emitGroups(emitter, getBrowseService2().getKidsHome())
        }
    }

    override fun getSportsObserve(): Observable<List<MediaGroup>> {
        return RxHelper.create { emitter ->
            checkSigned()

            emitGroups(emitter, getBrowseService2().getSports())
        }
    }

    override fun getLiveObserve(): Observable<List<MediaGroup>> {
        return RxHelper.create { emitter ->
            checkSigned()

            emitGroups(emitter, getBrowseService2().getLive())
        }
    }

    override fun getMyVideos(): List<MediaGroup>? {
        checkSigned()

        val videos = getBrowseService2().getMyVideos()

        return listOf(videos, getBrowseService2().getMyShorts(videos)).asGroups()
    }

    override fun getMyVideosObserve(): Observable<List<MediaGroup>> {
        // One emission: the shorts row is there with the videos, not popped in under them
        return RxHelper.create { emitter -> emitGroups(emitter, getMyVideos()) }
    }

    override fun getMyVideosGridObserve(): Observable<MediaGroup> {
        return RxHelper.fromCallable {
            checkSigned()

            getBrowseService2().getMyVideos()
        }
    }

    override fun getMyShortsObserve(): Observable<MediaGroup> {
        return RxHelper.fromCallable {
            checkSigned()

            // The shorts are on the channel of the account's videos (see BrowseService2.getMyShorts)
            getBrowseService2().getMyShorts(getBrowseService2().getMyVideos())
        }
    }

    override fun getMusicObserve(): Observable<List<MediaGroup>> {
        return RxHelper.create { emitter ->
            checkSigned()

            val firstRow = getBrowseService2().getLikedMusic()
            emitGroupsPartial(emitter, Collections.singletonList(firstRow))

            emitGroups(emitter, getBrowseService2().getMusic())
        }
    }

    override fun getNewsObserve(): Observable<List<MediaGroup>> {
        return RxHelper.create { emitter ->
            checkSigned()

            emitGroups(emitter, getBrowseService2().getNews())
        }
    }

    override fun getGamingObserve(): Observable<List<MediaGroup>> {
        return RxHelper.create { emitter ->
            checkSigned()

            emitGroups(emitter, getBrowseService2().getGaming())
        }
    }

    override fun getChannelObserve(channelId: String?): Observable<List<MediaGroup>> {
        return getChannelObserve(channelId, null, null)
    }

    override fun getChannelObserve(item: MediaItem?): Observable<List<MediaGroup>> {
        val mediaItem = item!!
        return getChannelObserve(mediaItem.channelId, mediaItem.title, mediaItem.params)
    }

    private fun getChannelObserve(channelId: String?, title: String?, params: String?): Observable<List<MediaGroup>> {
        return RxHelper.create { emitter ->
            checkSigned()

            val canonicalId = UtilsService.canonicalChannelId(channelId)

            // Special type of channel that could be found inside Music section (see Liked row More button)
            if (YouTubeHelper.isGridChannel(canonicalId)) {
                val gridChannel = getBrowseService2().getGridChannel(canonicalId!!, params)

                if (gridChannel is BaseMediaGroup && !gridChannel.isEmpty()) {
                    gridChannel.setTitle(title)
                    emitGroups(emitter, Collections.singletonList(gridChannel))
                } else {
                    val channel = getBrowseService2().getChannel(canonicalId, params)
                    emitGroups(emitter, channel)
                }
            } else {
                val channel = getBrowseService2().getChannel(canonicalId, params)
                emitGroups(emitter, channel)
            }
        }
    }

    private fun getChannelSortingOptions(channelId: String?): List<MediaGroup>? {
        checkSigned()

        return getBrowseService2().getChannelSortingOptions(channelId!!).asGroups()
    }

    override fun getChannelSortingOptionsObserve(channelId: String?): Observable<List<MediaGroup>> {
        return RxHelper.fromCallable { getChannelSortingOptions(channelId) }
    }

    override fun getChannelSortingOptionsObserve(item: MediaItem?): Observable<List<MediaGroup>> {
        return if (item != null && item.channelId != null) {
            getChannelSortingOptionsObserve(item.channelId)
        } else {
            Observable.empty()
        }
    }

    override fun getChannelSearch(channelId: String?, query: String?): MediaGroup? {
        checkSigned()

        return getBrowseService2().getChannelSearch(channelId, query)
    }

    override fun getChannelSearchObserve(channelId: String?, query: String?): Observable<MediaGroup> {
        return RxHelper.fromCallable { getChannelSearch(channelId, query) }
    }

    override fun getPlaylistVideosObserve(playlistId: String?): Observable<MediaGroup> {
        return RxHelper.fromCallable { getPlaylistVideos(playlistId) }
    }

    override fun markShortsObserve(group: MediaGroup?): Observable<MediaGroup> {
        return RxHelper.fromCallable {
            val mediaGroup = group!!
            ShortsProbe.markShorts(mediaGroup.mediaItems, MediaServiceData.instance().isLegacyUIEnabled)
            mediaGroup
        }
    }

    private fun getPlaylistVideos(playlistId: String?): MediaGroup? {
        checkSigned()

        val videos = getBrowseService2().getPlaylistVideos(playlistId!!)

        // Says why, with the host (see RetrofitHelper.takeNoAnswerReason): a page that failed isn't an empty playlist
        if (videos == null) {
            throw IllegalStateException(RxHelper.NULL_RESULT + ": " + RetrofitHelper.takeNoAnswerReason())
        }

        return videos
    }

    /**
     * The next page of a section's rows (see BrowseService2#continueSectionList)
     */
    fun interface SectionListPages {
        /**
         * @return the page's rows and the key of the one after it, null when it couldn't be read
         */
        fun next(nextKey: String?, groupType: Int): Pair<List<MediaGroup?>?, String?>?
    }

    private fun emitGroups(emitter: ObservableEmitter<List<MediaGroup>>, groupsAndKey: Pair<List<MediaGroup?>?, String?>?) {
        if ((groupsAndKey == null || groupsAndKey.first == null || groupsAndKey.first!!.isEmpty()) && failNoAnswer(emitter)) {
            return
        }

        emitGroupsPartial(emitter, groupsAndKey)

        emitter.onComplete()
    }

    /**
     * Nothing came because the section's request failed (an HTTP error, a refused connection): fails with why and from which host, as
     * a source that gives nothing says it (see RxHelper#NULL_RESULT), e.g. "fromNullable result is null: refused (www.youtube.com)".
     * Completing with nothing read as an empty section, and the page said only "Can't load content" (electriceel#157 follow-up).
     *
     * @return it failed; false for an answer with nothing in it, which completes as before
     */
    private fun failNoAnswer(emitter: ObservableEmitter<*>): Boolean {
        val reason = RetrofitHelper.takeFailureReason()

        if (reason == null) {
            return false
        }

        emitter.tryOnError(IllegalStateException(RxHelper.NULL_RESULT + ": " + reason))

        return true
    }

    private fun emitGroupsPartial(emitter: ObservableEmitter<List<MediaGroup>>, groupsAndKey: Pair<List<MediaGroup?>?, String?>?) {
        emitGroupsPartial(emitter, groupsAndKey) { nextKey, groupType -> getBrowseService2().continueSectionList(nextKey, groupType) }
    }

    /**
     * The section's rows, then the ones of its next pages, each page as it comes. The server says whether there's a next one, so it's
     * taken at its word only so far: up to MAX_SECTION_LIST_PAGES of them, none it gave before, and none once nobody listens.
     */
    fun emitGroupsPartial(
        emitter: ObservableEmitter<List<MediaGroup>>, groupsAndKey: Pair<List<MediaGroup?>?, String?>?,
        pages: SectionListPages
    ) {
        if (groupsAndKey == null) {
            Log.e(TAG, "emitGroupsPartial: groupsAndKey is null")
            return
        }

        var groups = groupsAndKey.first
        var nextKey = groupsAndKey.second
        val readKeys: MutableSet<String> = HashSet()
        var pageCount = 1

        while (groups != null && groups.isNotEmpty()) {
            emitGroupsPartial(emitter, groups)

            if (nextKey == null || emitter.isDisposed) {
                break
            }

            if (pageCount >= MAX_SECTION_LIST_PAGES) {
                Log.e(TAG, String.format("emitGroupsPartial: the section still has a next page after %s, the rest isn't read", pageCount))
                break
            }

            // The page it leads to was read: asked again, it would lead here again
            if (!readKeys.add(nextKey)) {
                Log.e(TAG, String.format("emitGroupsPartial: page %s's next page is one read before, the section ends here", pageCount))
                break
            }

            // A list of rows may have none in a place (see below): the type is a row's that is there, and a page of none ends it
            val firstGroup = Helpers.findFirst(groups) { group -> group != null }

            if (firstGroup == null) {
                break
            }

            val nextPage = pages.next(nextKey, firstGroup.type)
            pageCount++
            groups = nextPage?.first
            nextKey = nextPage?.second
        }
    }

    private fun emitGroups(emitter: ObservableEmitter<List<MediaGroup>>, groups: List<MediaGroup?>?) {
        if ((groups == null || groups.isEmpty()) && failNoAnswer(emitter)) {
            return
        }

        emitGroupsPartial(emitter, groups)

        emitter.onComplete()
    }

    private fun emitGroupsPartial(emitter: ObservableEmitter<List<MediaGroup>>, groups: List<MediaGroup?>?) {
        if (groups == null || groups.isEmpty()) {
            Log.e(TAG, "emitGroupsPartial: groups are null or empty")
            return
        }

        val firstGroup = groups[0]
        Log.d(TAG, String.format("emitGroupsPartial: begin emitting group of type %s...", firstGroup?.type))

        var collector: MutableList<MediaGroup> = ArrayList()

        for (group in groups) { // Preserve positions
            if (group == null) {
                continue
            }

            if (group.isEmpty()) { // Contains Chips (nested sections)?
                if (collector.isNotEmpty()) {
                    emitter.onNext(collector)
                    collector = ArrayList()
                }

                val sections = getBrowseService2().continueEmptyGroup(group)

                if (sections != null) {
                    emitter.onNext(sections.asGroups()!!)
                }
            } else {
                collector.add(group)
            }
        }

        if (collector.isNotEmpty()) {
            emitter.onNext(collector)
        }
    }

    private fun emitGroup(emitter: ObservableEmitter<MediaGroup>, group: MediaGroup?) {
        emitGroupPartial(emitter, group)

        emitter.onComplete()
    }

    private fun emitGroupPartial(emitter: ObservableEmitter<MediaGroup>, group: MediaGroup?) {
        if (group == null) {
            Log.e(TAG, "emitGroupPartial: group is null")
            return
        }

        Log.d(TAG, String.format("emitGroupPartial: begin emitting group of type %s...", group.type))

        emitter.onNext(group)
    }

    override fun continueGroup(mediaGroup: MediaGroup?): MediaGroup? {
        val result = continueGroupChecked(mediaGroup)

        if (result == null) {
            return null
        }

        if (result.isEmpty()) {
            // All contents has been filtered (e.g. shorts)
            return continueGroupChecked(result)
        }

        return result
    }

    private fun continueGroupChecked(mediaGroup: MediaGroup?): MediaGroup? {
        val result = continueGroupInt(mediaGroup)

        if (result == null) {
            return null
        }

        if (Helpers.equals(mediaGroup!!.mediaItems, result.mediaItems) &&
            Helpers.equals(mediaGroup.nextPageKey, result.nextPageKey)
        ) {
            // Result group is duplicate of the original. Seems that we've reached the end before. Skipping...
            return null
        }

        return result
    }

    private fun continueGroupInt(mediaGroup: MediaGroup?): MediaGroup? {
        if (mediaGroup == null) {
            return null
        }

        checkSigned()

        Log.d(TAG, "Continue group " + mediaGroup.title + "...")

        if (mediaGroup is SuggestionsGroup) {
            return getWatchNextService().continueGroup(mediaGroup)
        }

        if (mediaGroup is SearchSectionMediaGroup || mediaGroup is SearchContinuationMediaGroup) {
            return getSearchService2().continueSearch(mediaGroup.nextPageKey)
        }

        if (mediaGroup is BaseMediaGroup) {
            var group: MediaGroup? = null

            // Fix channels with multiple empty groups (e.g. https://www.youtube.com/@RuhiCenetMedya/videos)
            for (i in 0 until 3) {
                group = getBrowseService2().continueGroup(group ?: mediaGroup)

                if (group == null || !group.isEmpty()) {
                    break
                }
            }

            return group
        }

        val nextKey = YouTubeHelper.extractNextKey(mediaGroup)

        return when (mediaGroup.type) {
            MediaGroup.TYPE_SEARCH -> YouTubeMediaGroup.from(
                getSearchService().continueSearch(nextKey),
                mediaGroup
            )

            MediaGroup.TYPE_HISTORY,
            MediaGroup.TYPE_SUBSCRIPTIONS,
            MediaGroup.TYPE_USER_PLAYLISTS,
            MediaGroup.TYPE_CHANNEL_UPLOADS,
            MediaGroup.TYPE_UNDEFINED -> YouTubeMediaGroup.from(
                getBrowseService().continueGridTab(nextKey),
                mediaGroup
            )

            else -> YouTubeMediaGroup.from(
                getBrowseService().continueSection(nextKey),
                mediaGroup
            )
        }
    }

    override fun continueGroupObserve(mediaGroup: MediaGroup?): Observable<MediaGroup> {
        return RxHelper.fromCallable { continueGroup(mediaGroup) }
    }

    private fun checkSigned() {
        getSignInService().checkAuth()
    }

    override fun getPlaylistRowsObserve(): Observable<List<MediaGroup>> {
        return getPlaylistRowsObserve(true)
    }

    override fun getPlaylistRowsByLastEditedObserve(): Observable<List<MediaGroup>> {
        return getPlaylistRowsObserve(false)
    }

    @Suppress("UNCHECKED_CAST")
    private fun getPlaylistRowsObserve(byTitle: Boolean): Observable<List<MediaGroup>> {
        return RxHelper.create { emitter ->
            checkSigned()

            val playlists = if (byTitle) getPlaylists() else getPlaylistsByLastEdited()

            if (playlists != null && playlists.mediaItems != null) {
                for (playlist in playlists.mediaItems!!) {
                    val item = playlist!!
                    val content = getBrowseService2().getChannel(item.channelId, item.params)
                    if (content != null && content.first != null) {
                        val mediaGroup = content.first!![0]
                        if (mediaGroup is BaseMediaGroup) {
                            mediaGroup.setTitle(item.title)
                        }
                        emitter.onNext(content.first as List<MediaGroup>)
                    }
                }
                emitter.onComplete()
            } else {
                RxHelper.onError(emitter, "getPlaylistsRowObserve: the content is null")
            }
        }
    }

    override fun getPlaylistsObserve(): Observable<MediaGroup> {
        return RxHelper.fromCallable { getPlaylists() }
    }

    override fun getPlaylistsByLastEditedObserve(): Observable<MediaGroup> {
        return RxHelper.fromCallable { getPlaylistsByLastEdited() }
    }

    private fun getPlaylists(): MediaGroup? {
        checkSigned()

        return getBrowseService2().getMyPlaylists()
    }

    private fun getPlaylistsByLastEdited(): MediaGroup? {
        checkSigned()

        return getBrowseService2().getMyPlaylistsByLastEdited()
    }

    override fun getWatchLaterVideoIdsObserve(): Observable<List<String>> {
        return RxHelper.fromCallable {
            checkSigned()

            getBrowseService2().getWatchLaterVideoIds()
        }
    }

    override fun getSubscribedChannelsWithIds(): MediaGroup? {
        checkSigned()

        return getBrowseService2().getSubscribedChannelsWithIds()
    }

    override fun getSubscribedChannelsWithIdsObserve(): Observable<MediaGroup> {
        return RxHelper.fromCallable { getSubscribedChannelsWithIds() }
    }

    override fun getSubscribedChannelIdsObserve(): Observable<List<String>> {
        return RxHelper.fromCallable {
            checkSigned()

            getBrowseService2().getSubscribedChannelIds()
        }
    }

    override fun getMembershipChannelIdsObserve(): Observable<List<String>> {
        return RxHelper.fromCallable {
            checkSigned()

            // Signed out, the guide is the one of no account: null, an error
            if (getSignInService().isSigned()) getBrowseService2().getMembershipChannelIds() else null
        }
    }

    override fun enableHistory(enable: Boolean) {
        if (enable) {
            getActionsService().resumeWatchHistory()
        } else {
            getActionsService().pauseWatchHistory()
        }
    }

    override fun clearHistory() {
        getActionsService().clearWatchHistory()
        HistoryShortsCache.clear()
    }

    override fun clearSearchHistory() {
        getActionsService().clearSearchHistory()
        getSearchService2().clearSearchHistory()
    }

    override fun removeSearchTag(tag: String?) {
        getSearchService2().removeTag(tag)
    }
}
