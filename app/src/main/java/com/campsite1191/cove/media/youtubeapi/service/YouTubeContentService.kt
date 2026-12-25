package com.campsite1191.cove.media.youtubeapi.service

import android.util.Log
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.ContentService
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.youtubeapi.actions.ActionsService
import com.campsite1191.cove.media.youtubeapi.actions.ActionsServiceWrapper
import com.campsite1191.cove.media.youtubeapi.browse.BrowseService
import com.campsite1191.cove.media.youtubeapi.browse.BrowseServiceWrapper
import com.campsite1191.cove.media.youtubeapi.browse.HistoryShortsCache
import com.campsite1191.cove.media.youtubeapi.browse.ShortsProbe
import com.campsite1191.cove.media.youtubeapi.channelfeed.ChannelFeedService
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup.BaseMediaGroup
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup.SearchContinuationMediaGroup
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup.SearchSectionMediaGroup
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup.SuggestionsGroup
import com.campsite1191.cove.media.youtubeapi.next.WatchNextService
import com.campsite1191.cove.media.youtubeapi.next.WatchNextServiceWrapper
import com.campsite1191.cove.media.youtubeapi.search.SearchService
import com.campsite1191.cove.media.youtubeapi.search.SearchServiceWrapper
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.media.youtubeapi.utils.UtilsService
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.helpers.Helpers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.isActive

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

        private var singleton: YouTubeContentService? = null

        val instance: ContentService
            get() {

                if (singleton == null) {
                    singleton = YouTubeContentService()
                }

                return requireNotNull(singleton)
                    }

        private val signInService: YouTubeSignInService get() = YouTubeSignInService.instance

        private val actionsService: ActionsService get() = ActionsServiceWrapper.instance

        private val searchService: SearchService get() = SearchServiceWrapper

        private val browseService: BrowseService get() = BrowseServiceWrapper

        private val watchNextService: WatchNextService get() = WatchNextServiceWrapper

        private val mediaServiceData: MediaServiceData? get() = MediaServiceData.instance

        @Suppress("UNCHECKED_CAST")
        private fun List<MediaGroup?>?.asGroups(): List<MediaGroup>? = this as List<MediaGroup>?
    }

    init {
        Log.d(TAG, "Starting...")
    }

    override fun getSearch(searchText: String?): List<MediaGroup>? {
        checkSigned()

        return searchService.getSearch(searchText)
    }

    override fun getSearch(searchText: String?, options: Int): List<MediaGroup>? {
        checkSigned()

        return searchService.getSearch(searchText, options)
    }

    override fun getSearchObserve(searchText: String?): Flow<List<MediaGroup>> = Coroutines.fromCallable { getSearch(searchText) }

    override fun getSearchObserve(searchText: String?, options: Int): Flow<List<MediaGroup>> = Coroutines.fromCallable { getSearch(searchText, options) }

    override fun getSearchTags(searchText: String?): List<String>? {
        checkSigned()

        return searchService.getSearchTags(searchText)
    }

    override fun getSearchTagsObserve(searchText: String?): Flow<List<String>> = Coroutines.fromCallable { getSearchTags(searchText) }

    override fun getChannelNamesObserve(query: String?): Flow<List<String>> = Coroutines.fromCallable { searchService.getChannelNames(query) }

    override fun getChannelsByNameObserve(name: String?): Flow<List<MediaItem>> = Coroutines.fromCallable { searchService.getChannels(name) }

    override val subscriptionsValue: MediaGroup? get() {
        Log.d(TAG, "Getting subscriptions...")

        checkSigned()

        return browseService.subscriptionsValue
    }

    override val subscriptionsObserve: Flow<MediaGroup> get() = Coroutines.fromCallable { subscriptionsValue }

    override fun getChannelFeed(vararg channelIds: String): MediaGroup? {
        checkSigned()

        return ChannelFeedService.getFeed(channelIds.toList())
    }

    override fun getChannelFeedObserve(vararg channelIds: String): Flow<MediaGroup> = Coroutines.fromCallable { getChannelFeed(*channelIds) }

    override val subscribedChannels: MediaGroup? get() {
        checkSigned()

        return browseService.subscribedChannels
    }

    override val subscribedChannelsByNewContent: MediaGroup? get() {
        checkSigned()

        return browseService.subscribedChannelsByNewContent
    }

    override val subscribedChannelsByName: MediaGroup? get() {
        checkSigned()

        return browseService.subscribedChannelsByName
    }

    override val subscribedChannelsByLastViewed: MediaGroup? get() {
        checkSigned()

        return browseService.subscribedChannels
    }

    override val subscribedChannelsObserve: Flow<MediaGroup> get() = Coroutines.fromCallable { subscribedChannels }

    override val subscribedChannelsByNewContentObserve: Flow<MediaGroup> get() = Coroutines.fromCallable { subscribedChannelsByNewContent }

    override val subscribedChannelsByNameObserve: Flow<MediaGroup> get() = Coroutines.fromCallable { subscribedChannelsByName }

    override val subscribedChannelsByLastViewedObserve: Flow<MediaGroup> get() = Coroutines.fromCallable { subscribedChannelsByLastViewed }

    override val recommended: MediaGroup? get() {
        Log.d(TAG, "Getting recommended...")

        checkSigned()

        val home = browseService.homeValue

        val groups = home?.first

        return if (groups != null && groups.isNotEmpty()) groups[0] else null
    }

    override val recommendedObserve: Flow<MediaGroup> get() = Coroutines.fromCallable { recommended }

    override val history: MediaGroup? get() {
        Log.d(TAG, "Getting history...")

        checkSigned()

        return browseService.history
    }

    override val historyObserve: Flow<MediaGroup> get() = Coroutines.fromCallable { history }

    override val historyRows: List<MediaGroup>? get() {
        Log.d(TAG, "Getting history rows...")

        checkSigned()

        return browseService.historyRows
    }

    override val historyRowsObserve: Flow<List<MediaGroup>> get() {
        // One emission: the shorts row is there with the videos, not popped in under them
        return Coroutines.create { emitter -> emitGroups(emitter, historyRows) }
    }

    override val historyVideos: MediaGroup? get() {
        Log.d(TAG, "Getting history videos...")

        checkSigned()

        return browseService.historyVideos
    }

    override val historyVideosObserve: Flow<MediaGroup> get() = Coroutines.fromCallable { historyVideos }

    override val historyShortsObserve: Flow<MediaGroup> get() = Coroutines.fromCallable {
        checkSigned()

        browseService.historyShorts
    }

    override val watchLaterValue: MediaGroup? get() {
        checkSigned()

        return browseService.watchLaterValue
    }

    override val watchLaterObserve: Flow<MediaGroup> get() = Coroutines.fromCallable { watchLaterValue }

    override val watchLaterVideosObserve: Flow<MediaGroup> get() = Coroutines.fromCallable {
        checkSigned()

        browseService.watchLaterVideos
    }

    override val watchLaterShortsObserve: Flow<MediaGroup> get() = Coroutines.fromCallable {
        checkSigned()

        browseService.watchLaterShorts
    }

    override fun getGroup(reloadPageKey: String?): MediaGroup? = browseService.getGroup(requireNotNull(reloadPageKey), MediaGroup.TYPE_UNDEFINED, null)

    override fun getGroup(mediaItem: MediaItem?): MediaGroup? {
        val item = requireNotNull(mediaItem)
        val reloadPageKey = item.reloadPageKey
        return if (reloadPageKey != null) {
            browseService.getGroup(reloadPageKey, item.type, item.title)
        } else {
            browseService.getChannelAsGrid(item.channelId)
        }
    }

    override fun getGroupObserve(mediaItem: MediaItem?): Flow<MediaGroup> = Coroutines.fromCallable { getGroup(mediaItem) }

    override fun getGroupObserve(reloadPageKey: String?): Flow<MediaGroup> = Coroutines.fromCallable { getGroup(reloadPageKey) }

    override val homeValue: List<MediaGroup>? get() {
        checkSigned()

        val result: MutableList<MediaGroup> = ArrayList()
        val home = browseService.homeValue
        val groups = home?.first

        if (groups == null) {
            Log.e(TAG, "Home group is empty")
            return null
        }

        for (group in groups) {
            // Load chips
            if (group != null && group.isEmpty()) {
                val sections = browseService.continueEmptyGroup(group)

                if (sections != null) {
                    result.addAll(sections.filterNotNull())
                }
            } else if (group != null) {
                result.add(group)
            }
        }

        return result
    }

    override val homeObserve: Flow<List<MediaGroup>> get() = Coroutines.create { emitter ->
        checkSigned()

        emitGroups(emitter, browseService.homeValue)
    }

    override val shortsObserve: Flow<MediaGroup> get() = Coroutines.create { emitter ->
        checkSigned()

        val shorts = browseService.shortsValue

        if (shorts != null && shorts.nextPageKey != null) {
            emitGroup(emitter, shorts)
        } else {
            emitGroupPartial(emitter, shorts)
            emitGroup(emitter, browseService.shorts2)
        }
    }

    override val kidsHomeObserve: Flow<List<MediaGroup>> get() = Coroutines.create { emitter ->
        checkSigned()

        emitGroups(emitter, browseService.kidsHome)
    }

    override val sportsObserve: Flow<List<MediaGroup>> get() = Coroutines.create { emitter ->
        checkSigned()

        emitGroups(emitter, browseService.sports)
    }

    override val liveObserve: Flow<List<MediaGroup>> get() = Coroutines.create { emitter ->
        checkSigned()

        emitGroups(emitter, browseService.liveValue)
    }

    override val myVideos: List<MediaGroup>? get() {
        checkSigned()

        val videos = browseService.myVideos

        return listOf(videos, browseService.getMyShorts(videos)).asGroups()
    }

    override val myVideosObserve: Flow<List<MediaGroup>> get() {
        // One emission: the shorts row is there with the videos, not popped in under them
        return Coroutines.create { emitter -> emitGroups(emitter, myVideos) }
    }

    override val myVideosGridObserve: Flow<MediaGroup> get() = Coroutines.fromCallable {
        checkSigned()

        browseService.myVideos
    }

    override val myShortsObserve: Flow<MediaGroup> get() = Coroutines.fromCallable {
        checkSigned()

        // The shorts are on the channel of the account's videos (see BrowseService.getMyShorts)
        browseService.getMyShorts(browseService.myVideos)
    }

    override val musicObserve: Flow<List<MediaGroup>> get() = Coroutines.create { emitter ->
        checkSigned()

        val firstRow = browseService.likedMusic
        emitGroupsPartial(emitter, listOf(firstRow))

        emitGroups(emitter, browseService.music)
    }

    override val newsObserve: Flow<List<MediaGroup>> get() = Coroutines.create { emitter ->
        checkSigned()

        emitGroups(emitter, browseService.news)
    }

    override val gamingObserve: Flow<List<MediaGroup>> get() = Coroutines.create { emitter ->
        checkSigned()

        emitGroups(emitter, browseService.gaming)
    }

    override fun getChannelObserve(channelId: String?): Flow<List<MediaGroup>> = getChannelObserve(channelId, null, null)

    override fun getChannelObserve(item: MediaItem?): Flow<List<MediaGroup>> {
        val mediaItem = requireNotNull(item)
        return getChannelObserve(mediaItem.channelId, mediaItem.title, mediaItem.params)
    }

    private fun getChannelObserve(channelId: String?, title: String?, params: String?): Flow<List<MediaGroup>> = Coroutines.create { emitter ->
        checkSigned()

        val canonicalId = UtilsService.canonicalChannelId(channelId)

        // Special type of channel that could be found inside Music section (see Liked row More button)
        if (YouTubeHelper.isGridChannel(canonicalId)) {
            val gridChannel = browseService.getGridChannel(requireNotNull(canonicalId), params)

            if (gridChannel is BaseMediaGroup && !gridChannel.isEmpty()) {
                gridChannel.updateTitle(title)
                emitGroups(emitter, listOf(gridChannel))
            } else {
                val channel = browseService.getChannel(canonicalId, params)
                emitGroups(emitter, channel)
            }
        } else {
            val channel = browseService.getChannel(canonicalId, params)
            emitGroups(emitter, channel)
        }
    }

    private fun getChannelSortingOptions(channelId: String?): List<MediaGroup>? {
        checkSigned()

        return browseService.getChannelSortingOptions(requireNotNull(channelId)).asGroups()
    }

    override fun getChannelSortingOptionsObserve(channelId: String?): Flow<List<MediaGroup>> = Coroutines.fromCallable { getChannelSortingOptions(channelId) }

    override fun getChannelSortingOptionsObserve(item: MediaItem?): Flow<List<MediaGroup>> = if (item != null && item.channelId != null) {
        getChannelSortingOptionsObserve(item.channelId)
    } else {
        emptyFlow()
    }

    override fun getChannelSearch(channelId: String?, query: String?): MediaGroup? {
        checkSigned()

        return browseService.getChannelSearch(channelId, query)
    }

    override fun getChannelSearchObserve(channelId: String?, query: String?): Flow<MediaGroup> = Coroutines.fromCallable { getChannelSearch(channelId, query) }

    override fun getPlaylistVideosObserve(playlistId: String?): Flow<MediaGroup> = Coroutines.fromCallable { getPlaylistVideos(playlistId) }

    override fun markShortsObserve(group: MediaGroup?): Flow<MediaGroup> = Coroutines.fromCallable {
        val mediaGroup = requireNotNull(group)
        ShortsProbe.markShorts(mediaGroup.mediaItems, MediaServiceData.instance.isLegacyUIEnabled)
        mediaGroup
    }

    private fun getPlaylistVideos(playlistId: String?): MediaGroup? {
        checkSigned()

        val videos = browseService.getPlaylistVideos(requireNotNull(playlistId))

        // Says why, with the host (see RetrofitHelper.takeNoAnswerReason): a page that failed isn't an empty playlist
        if (videos == null) {
            throw IllegalStateException(Coroutines.NULL_RESULT + ": " + RetrofitHelper.takeNoAnswerReason())
        }

        return videos
    }

    /**
     * The next page of a section's rows (see BrowseService#continueSectionList)
     */
    fun interface SectionListPages {
        /**
         * @return the page's rows and the key of the one after it, null when it couldn't be read
         */
        fun next(nextKey: String?, groupType: Int): Pair<List<MediaGroup?>?, String?>?
    }

    private suspend fun emitGroups(emitter: FlowCollector<List<MediaGroup>>, groupsAndKey: Pair<List<MediaGroup?>?, String?>?) {
        if ((groupsAndKey == null || groupsAndKey.first == null || requireNotNull(groupsAndKey.first).isEmpty()) && failNoAnswer()) {
            return
        }

        emitGroupsPartial(emitter, groupsAndKey)
    }

    /**
     * Nothing came because the section's request failed (an HTTP error, a refused connection): fails with why and from which host, as
     * a source that gives nothing says it (see Coroutines#NULL_RESULT), e.g. "fromNullable result is null: refused (www.youtube.com)".
     * Completing with nothing read as an empty section, and the page said only "Can't load content" (electriceel#157 follow-up).
     *
     * @return it failed; false for an answer with nothing in it, which completes as before
     */
    private fun failNoAnswer(): Boolean {
        val reason = RetrofitHelper.takeFailureReason()

        if (reason == null) {
            return false
        }

        throw IllegalStateException(Coroutines.NULL_RESULT + ": " + reason)
    }

    private suspend fun emitGroupsPartial(emitter: FlowCollector<List<MediaGroup>>, groupsAndKey: Pair<List<MediaGroup?>?, String?>?) {
        emitGroupsPartial(emitter, groupsAndKey) { nextKey, groupType -> browseService.continueSectionList(nextKey, groupType) }
    }

    /**
     * The section's rows, then the ones of its next pages, each page as it comes. The server says whether there's a next one, so it's
     * taken at its word only so far: up to MAX_SECTION_LIST_PAGES of them, none it gave before, and none once nobody listens.
     */
    suspend fun emitGroupsPartial(
        emitter: FlowCollector<List<MediaGroup>>,
        groupsAndKey: Pair<List<MediaGroup?>?, String?>?,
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

            if (nextKey == null || !currentCoroutineContext().isActive) {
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
            val firstGroup = groups.firstOrNull { group -> group != null }

            if (firstGroup == null) {
                break
            }

            val nextPage = pages.next(nextKey, firstGroup.type)
            pageCount++
            groups = nextPage?.first
            nextKey = nextPage?.second
        }
    }

    private suspend fun emitGroups(emitter: FlowCollector<List<MediaGroup>>, groups: List<MediaGroup?>?) {
        if ((groups == null || groups.isEmpty()) && failNoAnswer()) {
            return
        }

        emitGroupsPartial(emitter, groups)
    }

    private suspend fun emitGroupsPartial(emitter: FlowCollector<List<MediaGroup>>, groups: List<MediaGroup?>?) {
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
                    emitter.emit(collector)
                    collector = ArrayList()
                }

                val sections = browseService.continueEmptyGroup(group)

                if (sections != null) {
                    emitter.emit(requireNotNull(sections.asGroups()))
                }
            } else {
                collector.add(group)
            }
        }

        if (collector.isNotEmpty()) {
            emitter.emit(collector)
        }
    }

    private suspend fun emitGroup(emitter: FlowCollector<MediaGroup>, group: MediaGroup?) {
        emitGroupPartial(emitter, group)
    }

    private suspend fun emitGroupPartial(emitter: FlowCollector<MediaGroup>, group: MediaGroup?) {
        if (group == null) {
            Log.e(TAG, "emitGroupPartial: group is null")
            return
        }

        Log.d(TAG, String.format("emitGroupPartial: begin emitting group of type %s...", group.type))

        emitter.emit(group)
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

        if (Helpers.equals(requireNotNull(mediaGroup).mediaItems, result.mediaItems) &&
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
            return watchNextService.continueGroup(mediaGroup)
        }

        if (mediaGroup is SearchSectionMediaGroup || mediaGroup is SearchContinuationMediaGroup) {
            return searchService.continueSearch(mediaGroup.nextPageKey)
        }

        if (mediaGroup is BaseMediaGroup) {
            var group: MediaGroup? = null

            // Fix channels with multiple empty groups (e.g. https://www.youtube.com/@RuhiCenetMedya/videos)
            for (i in 0 until 3) {
                group = browseService.continueGroup(group ?: mediaGroup)

                if (group == null || !group.isEmpty()) {
                    break
                }
            }

            return group
        }

        return browseService.continueGroup(mediaGroup)
    }

    override fun continueGroupObserve(mediaGroup: MediaGroup?): Flow<MediaGroup> = Coroutines.fromCallable { continueGroup(mediaGroup) }

    private fun checkSigned() {
        signInService.checkAuth()
    }

    override val playlistRowsObserve: Flow<List<MediaGroup>> get() = getPlaylistRowsObserve(true)

    override val playlistRowsByLastEditedObserve: Flow<List<MediaGroup>> get() = getPlaylistRowsObserve(false)

    @Suppress("UNCHECKED_CAST")
    private fun getPlaylistRowsObserve(byTitle: Boolean): Flow<List<MediaGroup>> = Coroutines.create { emitter ->
        checkSigned()

        val playlists = if (byTitle) playlistsProp else playlistsByLastEdited

        if (playlists != null && playlists.mediaItems != null) {
            for (playlist in requireNotNull(playlists.mediaItems)) {
                val item = requireNotNull(playlist)
                val content = browseService.getChannel(item.channelId, item.params)
                if (content != null && content.first != null) {
                    val mediaGroup = requireNotNull(content.first)[0]
                    if (mediaGroup is BaseMediaGroup) {
                        mediaGroup.updateTitle(item.title)
                    }
                    emitter.emit(content.first as List<MediaGroup>)
                }
            }
        } else {
            Coroutines.onError("getPlaylistsRowObserve: the content is null")
        }
    }

    override val playlistsObserve: Flow<MediaGroup> get() = Coroutines.fromCallable { playlistsProp }

    override val playlistsByLastEditedObserve: Flow<MediaGroup> get() = Coroutines.fromCallable { playlistsByLastEdited }

    private val playlistsProp: MediaGroup? get() {
        checkSigned()

        return browseService.myPlaylists
    }

    private val playlistsByLastEdited: MediaGroup? get() {
        checkSigned()

        return browseService.myPlaylistsByLastEdited
    }

    override val watchLaterVideoIdsObserve: Flow<List<String>> get() = Coroutines.fromCallable {
        checkSigned()

        browseService.watchLaterVideoIds
    }

    override val subscribedChannelsWithIds: MediaGroup? get() {
        checkSigned()

        return browseService.subscribedChannelsWithIds
    }

    override val subscribedChannelsWithIdsObserve: Flow<MediaGroup> get() = Coroutines.fromCallable { subscribedChannelsWithIds }

    override val subscribedChannelIdsObserve: Flow<List<String>> get() = Coroutines.fromCallable {
        checkSigned()

        browseService.subscribedChannelIds
    }

    override val membershipChannelIdsObserve: Flow<List<String>> get() = Coroutines.fromCallable {
        checkSigned()

        // Signed out, the guide is the one of no account: null, an error
        if (signInService.isSigned()) browseService.membershipChannelIds else null
    }

    override fun enableHistory(enable: Boolean) {
        if (enable) {
            actionsService.resumeWatchHistory()
        } else {
            actionsService.pauseWatchHistory()
        }
    }

    override fun clearHistory() {
        actionsService.clearWatchHistory()
        HistoryShortsCache.clear()
    }

    override fun clearSearchHistory() {
        actionsService.clearSearchHistory()
        searchService.clearSearchHistory()
    }

    override fun removeSearchTag(tag: String?) {
        searchService.removeTag(tag)
    }
}
