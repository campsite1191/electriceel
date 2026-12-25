package com.campsite1191.cove.presenter

import android.content.Context
import android.text.TextUtils
import android.util.Log
import androidx.annotation.Nullable
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.AccountsData
import com.campsite1191.cove.config.prefs.BlockedChannelData
import com.campsite1191.cove.config.prefs.DuplicatesData
import com.campsite1191.cove.config.prefs.HiddenVideosData
import com.campsite1191.cove.config.prefs.HomeRowsData
import com.campsite1191.cove.config.prefs.HomeRowsData.Row
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.config.prefs.SectionFilterData
import com.campsite1191.cove.di.ChannelEntryPoint
import com.campsite1191.cove.di.ChannelUploadsEntryPoint
import com.campsite1191.cove.manager.AppDataSourceManager
import com.campsite1191.cove.manager.BlockedChannelResolver
import com.campsite1191.cove.manager.BrowseProcessor
import com.campsite1191.cove.manager.BrowseProcessorManager
import com.campsite1191.cove.manager.DuplicateFilter
import com.campsite1191.cove.manager.HiddenVideoResolver
import com.campsite1191.cove.manager.HomeRowOrderer
import com.campsite1191.cove.manager.MediaServiceManager
import com.campsite1191.cove.manager.MediaServiceManager.AccountChangeListener
import com.campsite1191.cove.manager.PlaylistOrderKeeper
import com.campsite1191.cove.manager.PlaylistSearch
import com.campsite1191.cove.manager.SectionSearch
import com.campsite1191.cove.manager.VideoCategoryManager
import com.campsite1191.cove.manager.WatchLaterManager
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ItemGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.media.youtubeapi.service.YouTubeMediaItemService
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.model.BrowseSection
import com.campsite1191.cove.model.Playlist
import com.campsite1191.cove.model.SettingsGroup
import com.campsite1191.cove.model.SettingsItem
import com.campsite1191.cove.model.SimpleMediaItem
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.model.errors.CategoryEmptyError
import com.campsite1191.cove.model.errors.ErrorFragmentData
import com.campsite1191.cove.model.errors.PasswordError
import com.campsite1191.cove.model.errors.SignInError
import com.campsite1191.cove.playback.models.service.VideoStateService
import com.campsite1191.cove.playback.models.service.VideoStateService.State
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.presenter.dialogs.VideoActionPresenter
import com.campsite1191.cove.presenter.dialogs.menu.ChannelUploadsMenuPresenter
import com.campsite1191.cove.presenter.dialogs.menu.SectionMenuPresenter
import com.campsite1191.cove.presenter.dialogs.menu.VideoMenuPresenter
import com.campsite1191.cove.presenter.dialogs.menu.VideoMenuPresenter.VideoMenuCallback
import com.campsite1191.cove.presenter.dialogs.menu.providers.channelgroup.ChannelGroupServiceWrapper
import com.campsite1191.cove.presenter.interfaces.SectionPresenter
import com.campsite1191.cove.presenter.interfaces.VideoGroupPresenter
import com.campsite1191.cove.presenter.service.GroupReferences
import com.campsite1191.cove.presenter.service.SidebarService
import com.campsite1191.cove.util.ErrorMessages
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.coroutines.Coroutines.subscribe
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.helpers.MessageHelpers
import com.campsite1191.cove.view.BrowseView
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Collections
import java.util.IdentityHashMap
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

@Singleton
class BrowsePresenter @Inject constructor(
    @ApplicationContext context: Context,
    private val videoActionPresenter: VideoActionPresenter,
    private val channelUploadsMenuPresenter: ChannelUploadsMenuPresenter,
    private val mediaServiceManager: MediaServiceManager,
    private val videoCategoryManager: VideoCategoryManager,
    private val hiddenVideoResolver: HiddenVideoResolver,
    private val playlistOrderKeeper: PlaylistOrderKeeper,
    private val videoMenuPresenter: VideoMenuPresenter,
    private val sectionMenuPresenter: SectionMenuPresenter,
    private val blockedChannelResolver: BlockedChannelResolver,
    private val homeRowOrderer: HomeRowOrderer,
    browseProcessorManager: BrowseProcessorManager,
    private val groupReferences: GroupReferences,
    private val hiddenVideosData: HiddenVideosData,
    private val homeRowsData: HomeRowsData,
    private val channelGroupService: ChannelGroupServiceWrapper,
    override val sidebarService: SidebarService,
    // A new filter for each section load: the rows of one load share it, other loads don't
    private val duplicateFilterProvider: Provider<DuplicateFilter>,
    private val blockedChannelData: BlockedChannelData,
    private val duplicatesData: DuplicatesData,
    private val accountsData: AccountsData,
    private val videoStateService: VideoStateService
) : BasePresenter<BrowseView>(context),
    SectionPresenter,
    VideoGroupPresenter,
    AccountChangeListener {
    private val sectionsValue: MutableList<BrowseSection> = ArrayList()
    private val errorSections: MutableList<BrowseSection> = ArrayList()
    private val gridMapping: MutableMap<Int, Flow<MediaGroup>> = HashMap()
    private val rowMapping: MutableMap<Int, Flow<List<MediaGroup>>> = HashMap()
    private val settingsGridMapping: MutableMap<Int, Callable<List<SettingsItem>>> = HashMap()
    private val localGridMappings: MutableMap<Int, Callable<List<Video>>> = HashMap()
    private val sectionsMapping: MutableMap<Int, BrowseSection> = HashMap()
    private val dataSourcePresenter: AppDataSourceManager = AppDataSourceManager.instance
    private val browseProcessor: BrowseProcessor
    private val actions: MutableList<Job?> = ArrayList()

    // The rows added to Home in its last load: they're not YouTube's (see HomeRowsData, cleared as Home loads)
    private val addedHomeRows: MutableMap<MediaGroup, Row> =
        Collections.synchronizedMap(IdentityHashMap<MediaGroup, Row>())

    // The rows of channels of the last load of Home, with the channel: their cards don't name it (see findAddedHomeRowChannelId)
    private val addedHomeRowChannelIds: MutableMap<VideoGroup, String?> =
        Collections.synchronizedMap(IdentityHashMap<VideoGroup, String?>())
    private val refreshSection: Runnable = { refresh() }
    private val updateSectionsValue: Runnable = { updateSections() }

    /**
     * The section shows the videos of one of its channels: a load error doesn't reload the whole section, in a skin that keeps
     * it (see SkinTraits)
     */
    private var isChannelContent = false
    private var currentSectionValue: BrowseSection? = null
    private var currentVideoValue: Video? = null

    // The cards of the Blocked channels section last shown: the ids, avatars and statuses found are filled into them
    // (see onBlockedChannelsFound)
    private var blockedChannels: List<Video>? = null
    private var lastUpdateTimeMs = -1L

    // The search of the section shown, History, Subscriptions, Watch later or My videos (see searchSection): the query whose results are
    // shown in place of its cards, null while its cards are
    private var searchQueryValue: String? = null

    // The card of the section selected before the results took its place
    private var searchVideo: Video? = null

    // Apart from the loads of the section: a search that finds nothing leaves the section as it is
    private var searchAction: Job? = null

    // The pages of the section read by its searches, while it's shown (see SectionSearch), and the section's id
    private var sectionSearchValue: SectionSearch? = null
    private var sectionSearchId = -1

    // Watch later read whole by its searches, while it's shown (see readPlaylist)
    private var playlistVideos: PlaylistSearch.Videos? = null

    // The sections with the Videos/Shorts toggle that show their shorts (see isShortsShown)
    private val shortsSections: MutableSet<Int> = HashSet()

    // The last search of the section, and whether its reading of the section waits for the screen (see onViewPaused)
    private var searchResults: SectionResults? = null
    private var isSearchPaused = false
    private var bootSectionIndex = 0
    private var bootstrapSectionId = -1

    init {
        browseProcessor = browseProcessorManager.create { video -> syncItem(video) }
        mediaServiceManager.addAccountListener(this)
        blockedChannelResolver.addListener { onBlockedChannelsFound() }
        initSectionMappings()
        // Read above: the Home rows and the pinned items refer to the groups by the ids they have now, before the sections are made
        groupReferences.update()
        updateChannelSorting()
        updatePlaylistsStyle()
    }

    /**
     * The cards shown again get their DeArrow and unlocalized titles too: the ones that have them aren't asked again
     */
    override fun onFiltersApplied(groups: List<VideoGroup>) {
        for (group in groups) {
            browseProcessor.process(group)
        }

        // The Shorts quick toggle hides My videos' shorts, or shows them while the settings hide them (see hasKindToggle)
        updateKindSections()
    }

    override fun onViewInitialized() {
        super.onViewInitialized()

        if (view == null) {
            return
        }

        updateSections()

        // Move default focus
        val selectedSectionIndex = findSectionIndex(currentSectionValue?.id ?: bootstrapSectionId)
        bootstrapSectionId = -1
        requireNotNull(view).selectSection(if (selectedSectionIndex != -1) selectedSectionIndex else bootSectionIndex, true)
    }

    override fun onViewPaused() {
        super.onViewPaused()

        saveSelectedItems()

        // E.g. a video it found is played: the section's pages aren't read behind it, the rest is read when the screen is back (Watch
        // later, read whole, is read again)
        if (Coroutines.isAnyActionRunning(searchAction)) {
            Coroutines.disposeActions(searchAction)
            isSearchPaused = true
        }
    }

    override fun onViewResumed() {
        super.onViewResumed()

        if (isSearchPaused) {
            isSearchPaused = false

            val results = searchResults
            if (results != null) {
                readResults(results)
            }
        }

        refreshIfNeeded()
        mediaServiceManager.warmUpPlaybackIfExpired()
    }

    private fun refreshIfNeeded() {
        if (view == null || !isHomeSection() || lastUpdateTimeMs == -1L ||
            System.currentTimeMillis() - lastUpdateTimeMs < 3 * 60 * 60 * 1_000
        ) {
            return
        }

        Utils.testUrl("https://www.youtube.com") { refresh(false) }
    }

    private fun saveSelectedItems() {
        // The results of a search aren't the section's cards: one of them can be far down its feed, which the next visit would load
        // page after page to select it (see VideoGridFragment.restorePosition). The card selected before them is the section's.
        val video = if (isSearchShown()) searchVideo else currentVideoValue

        // Fix position reset when jumping between sections
        if (video != null && video.positionInsideGroup == 0 && (System.currentTimeMillis() - video.timestamp) < 10_000) {
            return
        }

        if ((isSubscriptionsSection() && generalData.isRememberSubscriptionsPositionEnabled) ||
            (isPinnedSection() && generalData.isRememberPinnedPositionEnabled)
        ) {
            generalData.setSelectedItem(requireNotNull(currentSectionValue).id, video)
        }
    }

    private fun restoreSelectedItems() {
        if (view == null) {
            return
        }

        if ((isSubscriptionsSection() && generalData.isRememberSubscriptionsPositionEnabled) ||
            (isPinnedSection() && generalData.isRememberPinnedPositionEnabled)
        ) {
            val selected = generalData.getSelectedItem(requireNotNull(currentSectionValue).id) ?: return
            requireNotNull(view).selectSectionItem(selected)
        }
    }

    private fun initSectionMappings() {
        initSectionMapping()

        initRowAndGridMapping()

        initSettingsGridMapping()
        initLocalGridMapping()
    }

    private fun initSectionMapping() {
        val country = Locale.getDefault().country
        val uploadsType = if (mainUIData.isUploadsOldLookEnabled) BrowseSection.TYPE_GRID else BrowseSection.TYPE_MULTI_GRID

        sectionsMapping[MediaGroup.TYPE_HOME] =
            BrowseSection(MediaGroup.TYPE_HOME, requireNotNull(context).getString(R.string.header_home), BrowseSection.TYPE_ROW, R.drawable.icon_home, false)
        sectionsMapping[MediaGroup.TYPE_SHORTS] =
            BrowseSection(MediaGroup.TYPE_SHORTS, requireNotNull(context).getString(R.string.header_shorts), BrowseSection.TYPE_SHORTS_GRID, R.drawable.icon_shorts)
        sectionsMapping[MediaGroup.TYPE_KIDS_HOME] =
            BrowseSection(MediaGroup.TYPE_KIDS_HOME, requireNotNull(context).getString(R.string.header_kids_home), BrowseSection.TYPE_ROW, R.drawable.icon_kids_home)
        sectionsMapping[MediaGroup.TYPE_SPORTS] =
            BrowseSection(MediaGroup.TYPE_SPORTS, requireNotNull(context).getString(R.string.header_sports), BrowseSection.TYPE_ROW, R.drawable.icon_sports)
        sectionsMapping[MediaGroup.TYPE_LIVE] =
            BrowseSection(MediaGroup.TYPE_LIVE, requireNotNull(context).getString(R.string.badge_live), BrowseSection.TYPE_ROW, R.drawable.icon_live)
        sectionsMapping[MediaGroup.TYPE_MY_VIDEOS] =
            BrowseSection(MediaGroup.TYPE_MY_VIDEOS, requireNotNull(context).getString(R.string.my_videos), getKindType(MediaGroup.TYPE_MY_VIDEOS), R.drawable.icon_playlist)
        sectionsMapping[MediaGroup.TYPE_GAMING] =
            BrowseSection(MediaGroup.TYPE_GAMING, requireNotNull(context).getString(R.string.header_gaming), BrowseSection.TYPE_ROW, R.drawable.icon_gaming)
        if (!Helpers.equalsAny(country, "RU", "BY")) {
            sectionsMapping[MediaGroup.TYPE_NEWS] =
                BrowseSection(MediaGroup.TYPE_NEWS, requireNotNull(context).getString(R.string.header_news), BrowseSection.TYPE_ROW, R.drawable.icon_news)
        }
        sectionsMapping[MediaGroup.TYPE_MUSIC] =
            BrowseSection(MediaGroup.TYPE_MUSIC, requireNotNull(context).getString(R.string.header_music), BrowseSection.TYPE_ROW, R.drawable.icon_music)
        sectionsMapping[MediaGroup.TYPE_CHANNEL_UPLOADS] =
            BrowseSection(MediaGroup.TYPE_CHANNEL_UPLOADS, requireNotNull(context).getString(R.string.header_channels), uploadsType, R.drawable.icon_channels, false)
        sectionsMapping[MediaGroup.TYPE_SUBSCRIPTIONS] =
            BrowseSection(MediaGroup.TYPE_SUBSCRIPTIONS, requireNotNull(context).getString(R.string.header_subscriptions), BrowseSection.TYPE_GRID, R.drawable.icon_subscriptions, false)
        sectionsMapping[MediaGroup.TYPE_HISTORY] =
            BrowseSection(MediaGroup.TYPE_HISTORY, requireNotNull(context).getString(R.string.header_history), getKindType(MediaGroup.TYPE_HISTORY), R.drawable.icon_history, true)
        sectionsMapping[MediaGroup.TYPE_WATCH_LATER] =
            BrowseSection(MediaGroup.TYPE_WATCH_LATER, requireNotNull(context).getString(R.string.watch_later), getKindType(MediaGroup.TYPE_WATCH_LATER), R.drawable.icon_watch_later, true)
        sectionsMapping[MediaGroup.TYPE_BLOCKED_CHANNELS] =
            BrowseSection(MediaGroup.TYPE_BLOCKED_CHANNELS, requireNotNull(context).getString(R.string.header_blocked_channels), BrowseSection.TYPE_GRID, R.drawable.icon_blocked_channels, false)
        sectionsMapping[MediaGroup.TYPE_HIDDEN_VIDEOS] =
            BrowseSection(MediaGroup.TYPE_HIDDEN_VIDEOS, requireNotNull(context).getString(R.string.unhide), BrowseSection.TYPE_ROW, R.drawable.icon_unhide, false)
        sectionsMapping[MediaGroup.TYPE_USER_PLAYLISTS] =
            BrowseSection(MediaGroup.TYPE_USER_PLAYLISTS, requireNotNull(context).getString(R.string.header_playlists), BrowseSection.TYPE_ROW, R.drawable.icon_playlist, false)
        sectionsMapping[MediaGroup.TYPE_NOTIFICATIONS] =
            BrowseSection(MediaGroup.TYPE_NOTIFICATIONS, requireNotNull(context).getString(R.string.header_notifications), BrowseSection.TYPE_GRID, R.drawable.icon_notification, false)
        sectionsMapping[MediaGroup.TYPE_PLAYBACK_QUEUE] =
            BrowseSection(MediaGroup.TYPE_PLAYBACK_QUEUE, requireNotNull(context).getString(R.string.playback_queue_category_title), BrowseSection.TYPE_GRID, R.drawable.icon_queue, false)

        if (sidebarService.isSettingsSectionEnabled()) {
            sectionsMapping[MediaGroup.TYPE_SETTINGS] =
                BrowseSection(MediaGroup.TYPE_SETTINGS, requireNotNull(context).getString(R.string.header_settings), BrowseSection.TYPE_SETTINGS_GRID, R.drawable.icon_settings)
        }
    }

    private fun initRowAndGridMapping() {
        rowMapping[MediaGroup.TYPE_HOME] = createHomeObserve()
        rowMapping[MediaGroup.TYPE_KIDS_HOME] = contentService.kidsHomeObserve
        rowMapping[MediaGroup.TYPE_SPORTS] = contentService.sportsObserve
        rowMapping[MediaGroup.TYPE_LIVE] = contentService.liveObserve
        rowMapping[MediaGroup.TYPE_NEWS] = contentService.newsObserve
        rowMapping[MediaGroup.TYPE_MUSIC] = contentService.musicObserve
        rowMapping[MediaGroup.TYPE_GAMING] = contentService.gamingObserve
        rowMapping[MediaGroup.TYPE_USER_PLAYLISTS] = contentService.playlistRowsObserve
        // Not shown as rows, they're grids of one kind (see getKindType): their videos and shorts together for the content of the section
        // (see getSectionContentObserve)
        rowMapping[MediaGroup.TYPE_MY_VIDEOS] = contentService.myVideosObserve
        rowMapping[MediaGroup.TYPE_HISTORY] = contentService.historyRowsObserve

        gridMapping[MediaGroup.TYPE_SHORTS] = contentService.shortsObserve
        gridMapping[MediaGroup.TYPE_SUBSCRIPTIONS] = contentService.subscriptionsObserve
        // Their videos, or their shorts (see getGridObservable)
        gridMapping[MediaGroup.TYPE_HISTORY] = contentService.historyVideosObserve
        gridMapping[MediaGroup.TYPE_MY_VIDEOS] = contentService.myVideosGridObserve
        gridMapping[MediaGroup.TYPE_WATCH_LATER] = playlistOrderKeeper.beforeLoad(
            WatchLaterManager.WATCH_LATER_PLAYLIST_ID,
            contentService.watchLaterObserve
        )
        gridMapping[MediaGroup.TYPE_CHANNEL_UPLOADS] = contentService.subscribedChannelsByNewContentObserve
        gridMapping[MediaGroup.TYPE_NOTIFICATIONS] = notificationsService.notificationItemsObserve
    }

    /**
     * YouTube's rows of Home and the rows added to it, in the order of HomeRowsData. Read at each load.
     * As YouTube sends them while that's YouTube's order and nothing is added.
     */
    private fun createHomeObserve(): Flow<List<MediaGroup>> {
        val youTubeRows = contentService.homeObserve

        return flow {
            if (homeRowsData.isDefault) {
                emitAll(youTubeRows)
            } else {
                emitAll(
                    homeRowOrderer.order(
                        homeRowsData.hiddenKinds,
                        homeRowsData.rows,
                        youTubeRows
                    ) { row -> createAddedHomeRowObserve(row).onEach { group -> addedHomeRows[group] = row } }
                )
            }
        }
    }

    private fun createAddedHomeRowObserve(row: Row): Flow<MediaGroup> {
        if (row.type == Row.TYPE_SUBSCRIPTIONS) {
            return contentService.subscriptionsObserve
        }

        // The uploads of its channels, as the grid of the group in the sidebar. Nothing when the group's gone.
        if (row.type == Row.TYPE_CHANNEL_GROUP) {
            return contentService.getChannelFeedObserve(
                *requireNotNull(channelGroupService.findChannelIdsForGroup(row.channelGroupId))
            )
        }

        // Its uploads, as the grid of the channel
        val channel = Video()
        channel.channelId = row.channelId
        channel.title = row.title

        return contentService.getGroupObserve(SimpleMediaItem.from(channel))
    }

    private fun initPinnedSections() {
        sectionsValue.clear()

        val pinnedItems = sidebarService.pinnedItemsValue

        for (item in pinnedItems) {
            if (item != null) {
                if (item.sectionId == -1) { // pinned channel or playlist
                    val section = createPinnedSection(item)
                    sectionsValue.add(section)
                } else {
                    val section = sectionsMapping[item.sectionId]

                    if (section != null) {
                        sectionsValue.add(section)
                    }
                }
            }
        }

        // Child mode: Channels, then Subscriptions first. Settings is last (see SidebarService.keepSettingsLast).
        if (generalData.isChildModeEnabled) {
            moveSection(MediaGroup.TYPE_SUBSCRIPTIONS)
            moveSection(MediaGroup.TYPE_CHANNEL_UPLOADS)
        }
    }

    /**
     * To the top of the sidebar, when it's shown
     */
    private fun moveSection(sectionId: Int) {
        val section = sectionsValue.firstOrNull { item -> item.id == sectionId }

        if (section != null) {
            sectionsValue.remove(section)
            sectionsValue.add(0, section)
        }
    }

    private fun initPinnedCallbacks() {
        val pinnedItems = sidebarService.pinnedItemsValue

        for (item in pinnedItems) {
            if (item != null && item.sectionId == -1) {
                createPinnedMapping(item)
            }
        }
    }

    private fun initSettingsGridMapping() {
        settingsGridMapping[MediaGroup.TYPE_SETTINGS] = Callable { dataSourcePresenter.getSettingItems(requireNotNull(context)) }
    }

    private fun initLocalGridMapping() {
        localGridMappings[MediaGroup.TYPE_PLAYBACK_QUEUE] = Callable { Playlist.instance.allReversed }
        localGridMappings[MediaGroup.TYPE_BLOCKED_CHANNELS] = Callable { blockedChannelsValue }
    }

    /**
     * A channel's card each, round, with the avatar once it's found. One blocked by its name alone has no id to open: it opens a search
     * for the name, and says when no channel or several have that name now (see BlockedChannelResolver).
     */
    private val blockedChannelsValue: List<Video> get() {
        val videos: MutableList<Video> = ArrayList()

        for (entry in blockedChannelData.channelIdsWithNames) {
            val video = Video()
            video.itemType = MediaItem.TYPE_CHANNEL
            applyBlockedChannel(video, entry.first, entry.second)
            videos.add(video)
        }

        blockedChannels = videos
        // The ones without an id or an avatar yet: the cards are filled in once they're found
        blockedChannelResolver.onSectionShown()

        return videos
    }

    private fun applyBlockedChannel(video: Video, channelId: String?, channelName: String?) {
        val resolver = blockedChannelResolver
        // Not a playlist page's "VL..." id (blocked from a playlist's card by the name): it would open the playlist
        val hasId = BlockedChannelData.isChannelId(channelId)

        video.channelId = if (hasId) channelId else null
        video.title = channelName
        // Unblocked from its menu by the name, also without the id
        video.author = channelName
        video.cardImageUrl = if (hasId) resolver.getAvatarUrl(channelId) else null
        video.secondTitle = if (hasId) null else getBlockedChannelStatus(resolver.getStatus(channelName))
        video.searchQuery = if (hasId) null else channelName
    }

    @Nullable
    private fun getBlockedChannelStatus(status: Int): String? = when (status) {
        BlockedChannelResolver.STATUS_NOT_FOUND -> requireNotNull(context).getString(R.string.blocked_channel_not_found)
        BlockedChannelResolver.STATUS_SEVERAL -> requireNotNull(context).getString(R.string.blocked_channel_several)
        else -> null
    }

    /**
     * Ids, avatars or statuses found for the blocked channels: filled into the cards shown, in place (the focus stays on its card).
     * The section is loaded again when the list changed meanwhile.
     */
    private fun onBlockedChannelsFound() {
        val shown = blockedChannels

        if (view == null || context == null || shown == null || currentSectionValue == null ||
            requireNotNull(currentSectionValue).id != MediaGroup.TYPE_BLOCKED_CHANNELS
        ) {
            return
        }

        val channels = blockedChannelData.channelIdsWithNames

        if (!isSameChannelNames(shown, channels)) {
            refresh(false)
            return
        }

        for (i in shown.indices) {
            applyBlockedChannel(shown[i], channels[i].first, channels[i].second)
        }

        syncItem(shown)
    }

    private fun isSameChannelNames(videos: List<Video>, channels: List<Pair<String?, String?>>): Boolean {
        if (videos.size != channels.size) {
            return false
        }

        for (i in videos.indices) {
            if (!Helpers.equals(videos[i].title, channels[i].second)) {
                return false
            }
        }

        return true
    }

    fun updateSections() {
        if (view == null) {
            return
        }

        initPinnedData()

        refreshSections()
    }

    private fun refreshSections() {
        if (view == null) {
            return
        }

        // clean up (profile changed etc)
        requireNotNull(view).removeAllSections()

        var bootSectionId = sidebarService.bootSectionIdValue

        // Empty Home on first run fix. Switch to something non-empty.
        if (!signInService.isSigned() && videoStateService.isEmpty()) {
            bootSectionId = MediaGroup.TYPE_MUSIC
        }

        var index = 0

        for (section in errorSections) {
            requireNotNull(view).addSection(index++, section)
        }

        // The top of the sidebar, past the error sections: First section, or the boot section isn't in the sidebar
        bootSectionIndex = index

        for (section in sectionsValue) { // contains sections and pinned items!
            if (section.id == MediaGroup.TYPE_SETTINGS) {
                section.isEnabled = true
            }

            if (section.isEnabled) {
                if (section.id == bootSectionId) {
                    bootSectionIndex = index
                }
                requireNotNull(view).addSection(index++, section)
            } else {
                requireNotNull(view).removeSection(requireNotNull(section))
            }
        }

        // Refresh and restore last focus
        val selectedSectionIndex = findSectionIndex(currentSectionValue?.id ?: -1)
        requireNotNull(view).selectSection(if (selectedSectionIndex != -1) selectedSectionIndex else bootSectionIndex, false)
    }

    private fun initPinnedData() {
        initPinnedSections()
        initPinnedCallbacks()
        initPasswordSection()
    }

    private fun sortSections() {
        // NOTE: Comparator.comparingInt API >= 24
        sectionsValue.sortWith { o1, o2 ->
            sidebarService.getSectionIndex(o1.id) - sidebarService.getSectionIndex(o2.id)
        }
    }

    fun updateChannelSorting() {
        val sortingType = mainUIData.channelCategorySorting

        when (sortingType) {
            MainUIData.CHANNEL_SORTING_DEFAULT ->
                gridMapping[MediaGroup.TYPE_CHANNEL_UPLOADS] = contentService.subscribedChannelsObserve

            MainUIData.CHANNEL_SORTING_NAME2, MainUIData.CHANNEL_SORTING_NAME ->
                gridMapping[MediaGroup.TYPE_CHANNEL_UPLOADS] = contentService.subscribedChannelsByNameObserve

            MainUIData.CHANNEL_SORTING_NEW_CONTENT ->
                gridMapping[MediaGroup.TYPE_CHANNEL_UPLOADS] = contentService.subscribedChannelsByNewContentObserve

            MainUIData.CHANNEL_SORTING_LAST_VIEWED ->
                gridMapping[MediaGroup.TYPE_CHANNEL_UPLOADS] = contentService.subscribedChannelsByLastViewedObserve
        }
    }

    /**
     * The Playlists section as a grid or as rows, by title or as YouTube gives it, the latest edited first (Sort options)
     */
    fun updatePlaylistsStyle() {
        val playlistsStyle = mainUIData.playlistsStyle
        val byTitle = mainUIData.playlistsSorting == MainUIData.PLAYLISTS_SORTING_NAME

        when (playlistsStyle) {
            MainUIData.PLAYLISTS_STYLE_GRID -> {
                rowMapping.remove(MediaGroup.TYPE_USER_PLAYLISTS)
                gridMapping[MediaGroup.TYPE_USER_PLAYLISTS] =
                    if (byTitle) contentService.playlistsObserve else contentService.playlistsByLastEditedObserve
                updateCategoryType(MediaGroup.TYPE_USER_PLAYLISTS, BrowseSection.TYPE_GRID)
            }

            MainUIData.PLAYLISTS_STYLE_ROWS -> {
                gridMapping.remove(MediaGroup.TYPE_USER_PLAYLISTS)
                rowMapping[MediaGroup.TYPE_USER_PLAYLISTS] =
                    if (byTitle) contentService.playlistRowsObserve else contentService.playlistRowsByLastEditedObserve
                updateCategoryType(MediaGroup.TYPE_USER_PLAYLISTS, BrowseSection.TYPE_ROW)
            }
        }
    }

    /**
     * Hide Shorts History, Hide content's shorts of My videos or the Shorts quick toggle changed: the grid of the section's videos,
     * without the Videos/Shorts toggle, or the toggle back with the kind it had (see hasKindToggle). The section shown is made again
     * when its grid changes, which loads it.
     */
    fun updateKindSections() {
        for (sectionId in KIND_SECTIONS) {
            val section = sectionsMapping[sectionId]
            val kindType = getKindType(sectionId)
            val isChanged = section != null && section.type != kindType
            updateCategoryType(sectionId, kindType)

            if (isChanged && view != null && isSection(sectionId)) {
                // The one shown too, whichever list it's from (see findSectionById)
                requireNotNull(currentSectionValue).type = kindType
                requireNotNull(view).recreateSection(requireNotNull(currentSectionValue))
            }
        }

        if (view != null) {
            requireNotNull(view).updateKindToggle()
        }
    }

    /**
     * Watch later, History and My videos are grids of one kind, their videos or their shorts (#196): the Videos/Shorts toggle next to
     * the search box of the modern skins, and next to the account button of the classic one, switches the section shown (see
     * toggleKind). Not History with Hide Shorts History, nor My videos while Hide content hides its shorts: their videos only.
     */
    fun hasKindToggle(sectionId: Int): Boolean = when (sectionId) {
        MediaGroup.TYPE_WATCH_LATER -> true

        MediaGroup.TYPE_HISTORY -> !isShortsHistoryHidden()

        // As its shorts are read (see MediaGroupOptions): the Shorts quick toggle shows them while the settings hide them
        MediaGroup.TYPE_MY_VIDEOS -> !MediaServiceData.instance.isContentHidden(MediaServiceData.CONTENT_SHORTS_MY_VIDEOS)

        else -> false
    }

    /**
     * The section shows its shorts, not its videos (see hasKindToggle). Videos at first, each section's kind kept while the app runs.
     */
    fun isShortsShown(sectionId: Int): Boolean = hasKindToggle(sectionId) && shortsSections.contains(sectionId)

    /**
     * The Videos/Shorts toggle of the section shown (see hasKindToggle): the other kind, loaded in its own grid, the shorts as the Shorts
     * section shows them. The results of a search of the section go: the next search looks in the kind shown.
     * @param sectionId the section the view shows, focused here a moment later (e.g. the page of the modern skins, see onSectionFocused)
     */
    fun toggleKind(sectionId: Int) {
        val section = findSectionById(sectionId)

        if (view == null || section == null || !hasKindToggle(sectionId)) {
            return
        }

        if (!shortsSections.remove(sectionId)) {
            shortsSections.add(sectionId)
        }

        updateCategoryType(sectionId, getKindType(sectionId))
        // The one the view shows too, whichever list it's from (see findSectionById)
        section.type = getKindType(sectionId)
        // Made again with the grid of the kind, which loads it (see onSectionFocused)
        requireNotNull(view).recreateSection(section)
        requireNotNull(view).updateKindToggle()
    }

    /**
     * The grid of the kind the section shows (see isShortsShown): the shorts as the Shorts section's grid shows them
     */
    private fun getKindType(sectionId: Int): Int = if (isShortsShown(sectionId)) BrowseSection.TYPE_SHORTS_GRID else BrowseSection.TYPE_GRID

    /**
     * The grid of the section, of the kind it shows for the ones with the Videos/Shorts toggle (see isShortsShown)
     */
    @Nullable
    private fun getGridObservable(sectionId: Int): Flow<MediaGroup>? {
        val isShorts = isShortsShown(sectionId)

        return when (sectionId) {
            MediaGroup.TYPE_HISTORY ->
                if (isShorts) contentService.historyShortsObserve else contentService.historyVideosObserve

            MediaGroup.TYPE_MY_VIDEOS ->
                if (isShorts) contentService.myShortsObserve else contentService.myVideosGridObserve

            MediaGroup.TYPE_WATCH_LATER ->
                playlistOrderKeeper.beforeLoad(
                    WatchLaterManager.WATCH_LATER_PLAYLIST_ID,
                    if (isShorts) contentService.watchLaterShortsObserve else contentService.watchLaterVideosObserve
                )

            else -> gridMapping[sectionId]
        }
    }

    /**
     * Not the Shorts quick toggle's: History isn't one of its sections (see QuickTogglePresenter)
     */
    private fun isShortsHistoryHidden(): Boolean = MediaServiceData.instance.isContentHiddenInSettings(MediaServiceData.CONTENT_SHORTS_HISTORY_ROW)

    private fun updateCategoryType(categoryId: Int, categoryType: Int) {
        if (categoryType == -1 || categoryId == -1) {
            return
        }

        val section = sectionsMapping[categoryId]

        if (section != null) {
            section.type = categoryType
        }

        for (category in sectionsValue) {
            if (category.id == categoryId) {
                category.type = categoryType
                break
            }
        }
    }

    override fun onViewDestroyed() {
        super.onViewDestroyed()
        disposeActions()
        Coroutines.disposeActions(searchAction)
        saveSelectedItems()
    }

    override fun onVideoItemSelected(item: Video) {
        if (view == null) {
            return
        }

        if (belongsToChannelUploadsMultiGrid(item)) {
            if (mainUIData.isUploadsAutoLoadEnabled) {
                updateChannelUploadsMultiGrid(item)
            } else {
                updateChannelUploadsMultiGrid(null) // clear
            }
        }

        currentVideoValue = item
    }

    override fun onVideoItemClicked(item: Video) {
        if (context == null) {
            return
        }

        // Check that channels new look enabled and we're on the first column
        if (belongsToChannelUploadsMultiGrid(item)) {
            if (mainUIData.isUploadsAutoLoadEnabled) {
                videoActionPresenter.also { it.context = context }.apply(item)
            } else {
                updateChannelUploadsMultiGrid(item)
            }
        } else {
            videoActionPresenter.also { it.context = context }.apply(item)
        }
    }

    override fun onVideoItemLongClicked(item: Video) {
        if (context == null) {
            return
        }

        if (belongsToChannelUploads(item)) { // We need to be sure we exactly on Channels section
            channelUploadsMenuPresenter.also { it.context = context }.showMenu(item) { videoItem, action ->
                if (action == VideoMenuCallback.ACTION_UNSUBSCRIBE) { // works with any uploads section look
                    // The card of the channel unsubscribed from: another one's when it was picked among a collaboration's channels
                    removeItem(videoItem)
                }
            }
        } else {
            videoMenuPresenter.also { it.context = context }.showMenu(item) { videoItem, action ->
                if (action == VideoMenuCallback.ACTION_REMOVE || action == VideoMenuCallback.ACTION_HIDE ||
                    action == VideoMenuCallback.ACTION_REMOVE_FROM_PLAYLIST ||
                    (action == VideoMenuCallback.ACTION_REMOVE_FROM_QUEUE && isPlaybackQueueSection())
                ) {
                    removeItem(videoItem)

                    // Out of Watch later: a search finds it no more (see readPlaylist)
                    if (action == VideoMenuCallback.ACTION_REMOVE_FROM_PLAYLIST && isWatchLaterSection() && playlistVideos != null) {
                        requireNotNull(playlistVideos).remove(videoItem.videoId)
                    }
                } else if (action == VideoMenuCallback.ACTION_UNSUBSCRIBE && isMultiGridChannelUploadsSection()) {
                    removeItem(requireNotNull(currentVideoValue))
                    videoMenuPresenter.also { it.context = context }.closeDialog()
                } else if (action == VideoMenuCallback.ACTION_UNSUBSCRIBE && isSubscriptionsSection()) {
                    removeItemAuthor(videoItem)
                    videoMenuPresenter.also { it.context = context }.closeDialog()
                } else if (action == VideoMenuCallback.ACTION_REMOVE_AUTHOR) {
                    removeItemAuthor(videoItem)
                }
            }
        }
    }

    override fun onScrollEnd(item: Video) {
        // The results of a search of the section come as it's read (see readSection), not from next pages of their own
        if (isSearchShown()) {
            return
        }

        val group = item.group

        continueGroup(group)
    }

    override fun onScrollNearEnd(item: Video) {
        // The results of a search of the section come as it's read (see readSection), not from next pages of their own
        if (isSearchShown()) {
            return
        }

        continueGroup(item.group, false)
    }

    override fun onSectionFocused(sectionId: Int) {
        saveSelectedItems() // save previous state
        currentSectionValue = findSectionById(sectionId)
        currentVideoValue = null // fast scroll through the sections (fix empty selected item)

        if (view != null) {
            requireNotNull(view).updateKindToggle()
        }

        updateCurrentSection()
        restoreSelectedItems() // Don't place anywhere else
    }

    override fun onSectionLongPressed(sectionId: Int) {
        sectionMenuPresenter.also { it.context = context }.showMenu(findSectionById(sectionId))
    }

    override fun hasPendingActions(): Boolean = Coroutines.isAnyActionRunning(actions)

    fun isItemPinned(item: Video): Boolean {
        val items = sidebarService.pinnedItemsValue

        return items.contains(item)
    }

    fun moveSectionUp(section: BrowseSection?) {
        currentSectionValue = section // move current focus
        sidebarService.moveSectionUp(requireNotNull(section).id)
        updateSections()
    }

    fun moveSectionDown(section: BrowseSection?) {
        currentSectionValue = section // move current focus
        sidebarService.moveSectionDown(requireNotNull(section).id)
        updateSections()
    }

    fun sortSectionsByDefault() {
        sidebarService.sortSectionsByDefault()
        updateSections()
    }

    /**
     * @param items pinned items of the sidebar (see SidebarService.getPinnedItems), the others come after them
     */
    fun updateSectionsOrder(items: List<Video>) {
        sidebarService.updatePinnedItemsOrder(items)
        // Once the moves stop: told at each one, with the key held down too (see ReorderListPreferenceDialogFragment)
        Utils.postDelayed(updateSectionsValue, 500)
    }

    fun renameSection(section: BrowseSection) {
        currentSectionValue = section // move current focus
        sidebarService.renameSection(section.id, requireNotNull(section.title))
        updateSections()
    }

    fun renameSection(section: Video) {
        sidebarService.renameSection(section.ensureId(), requireNotNull(section.displayTitle()))
        updateSections()
    }

    fun enableAllSections(enable: Boolean) {
        enableSection(MediaGroup.TYPE_HISTORY, enable)
        enableSection(MediaGroup.TYPE_WATCH_LATER, enable)
        enableSection(MediaGroup.TYPE_USER_PLAYLISTS, enable)
        enableSection(MediaGroup.TYPE_SUBSCRIPTIONS, enable)
        enableSection(MediaGroup.TYPE_CHANNEL_UPLOADS, enable)
        enableSection(MediaGroup.TYPE_GAMING, enable)
        enableSection(MediaGroup.TYPE_MUSIC, enable)
        enableSection(MediaGroup.TYPE_NEWS, enable)
        enableSection(MediaGroup.TYPE_HOME, enable)
        enableSection(MediaGroup.TYPE_SHORTS, enable)
        enableSection(MediaGroup.TYPE_KIDS_HOME, enable)
        enableSection(MediaGroup.TYPE_SPORTS, enable)
        enableSection(MediaGroup.TYPE_LIVE, enable)
        enableSection(MediaGroup.TYPE_MY_VIDEOS, enable)
        enableSection(MediaGroup.TYPE_NOTIFICATIONS, enable)

        // Hidden by default (see SidebarService.initPinnedItems): only ever hidden here
        if (!enable) {
            enableSection(MediaGroup.TYPE_BLOCKED_CHANNELS, false)
        }
    }

    fun enableSection(sectionId: Int, enable: Boolean) {
        sidebarService.enableSection(sectionId, enable)

        if (!enable && currentSectionValue != null && requireNotNull(currentSectionValue).id == sectionId) {
            currentSectionValue = findNearestSection(sectionId)
        }

        updateSections()
    }

    /**
     * Saved also without the Browse screen (e.g. pinned from Search opened by a link or the voice search): the sidebar is made from
     * the saved items when it opens (see initPinnedSections)
     */
    fun pinItem(item: Video) {
        val idx = sidebarService.addPinnedItem(item)

        createPinnedMapping(item)

        val newSection = createPinnedSection(item)
        if (!sectionsValue.contains(newSection)) {
            // Past the end when stored items aren't shown (e.g. a section that isn't there anymore)
            if (idx != -1 && idx <= sectionsValue.size) {
                sectionsValue.add(idx, newSection)
            } else {
                sectionsValue.add(newSection)
            }
        }

        if (view != null) {
            // The error sections are shown first (see refreshSections)
            requireNotNull(view).addSection(if (idx != -1) idx + errorSections.size else -1, newSection)
        }
    }

    /**
     * @return false when it isn't pinned: there's no Browse screen
     */
    fun pinItem(title: String, resId: Int, data: ErrorFragmentData): Boolean {
        if (view == null) {
            return false
        }

        val newSection = BrowseSection(title.hashCode(), title, BrowseSection.TYPE_ERROR, resId, false, data)
        errorSections.removeAll { section -> section.id == newSection.id }
        errorSections.add(newSection)
        requireNotNull(view).addSection(0, newSection)

        return true
    }

    private fun appendToSections(title: String, resId: Int, data: ErrorFragmentData) {
        val id = title.hashCode()
        sectionsValue.removeAll { section -> section.id == id }
        sectionsValue.add(BrowseSection(id, title, BrowseSection.TYPE_ERROR, resId, false, data))
    }

    fun unpinItem(item: Video) {
        sidebarService.removePinnedItem(item)
        generalData.removeSelectedItem(item.ensureId())

        var section: BrowseSection? = null

        for (cat in sectionsValue) {
            if (cat.id == item.ensureId()) {
                section = cat
                break
            }
        }

        gridMapping.remove(item.ensureId())

        if (view != null) {
            requireNotNull(view).removeSection(requireNotNull(section))
        }
    }

    fun refresh() {
        refresh(true)
    }

    /**
     * The channel of a card of the row of a channel added to Home, which the card doesn't name (see HomeRowsData)
     */
    fun findAddedHomeRowChannelId(video: Video?): String? {
        val group = video?.group

        return if (group != null) addedHomeRowChannelIds[group] else null
    }

    /**
     * Home is loaded again, with its rows in their new order (see HomeRowsData). From another section, it gets them when it's next shown.
     */
    fun updateHomeRows() {
        if (isHomeSection()) {
            refresh(false)
        }
    }

    fun refresh(focusOnContent: Boolean) {
        updateCurrentSection()
        if (focusOnContent && view != null) {
            requireNotNull(view).focusOnContent()
        }
    }

    /**
     * The section shown can be searched (see searchSection)
     */
    fun canSearchSection(): Boolean = currentSectionValue != null && isSearchable(requireNotNull(currentSectionValue).id)

    /**
     * The section can be searched when it's shown (see canSearchSection), whichever section is focused here: a view shows its section
     * before it's focused here (e.g. the search box of the modern skins, named after it at once). History, Subscriptions, Watch later
     * and My videos of the account signed in: signed out, History is the videos watched here that take its place, and the others have
     * none.
     */
    fun isSearchable(sectionId: Int): Boolean = (
        sectionId == MediaGroup.TYPE_HISTORY || sectionId == MediaGroup.TYPE_SUBSCRIPTIONS ||
            sectionId == MediaGroup.TYPE_WATCH_LATER || sectionId == MediaGroup.TYPE_MY_VIDEOS
        ) && signInService.isSigned()

    /**
     * The query whose results take the place of the cards of the section shown, null while its cards are shown
     */
    val sectionSearchQuery: String? get() = searchQueryValue

    /**
     * The results of a search take the place of the section's cards
     */
    private fun isSearchShown(): Boolean = searchQueryValue != null && searchResults != null && isSection(requireNotNull(searchResults).section.id)

    /**
     * Search inside the section shown, History (#187), Subscriptions, Watch later (#196) or My videos (#197): its videos whose title or
     * channel has each word of the query (see SectionSearch), in place of its cards, in its grid. Of the kind the section shows, its
     * videos or its shorts (see isShortsShown); Subscriptions' grid has both. The section is read a page at a time, the grid of the kind
     * it shows, and the ones found show as their pages come, the first of them in place of its cards; Watch later is read whole (see
     * readPlaylist). The section all read without one stays as it is and says so, as Search in playlist does (see
     * ChannelUploadsPresenter.onSearchSubmit). Back brings the section back (see onBack).
     */
    fun searchSection(query: String?) {
        val queryWords = PlaylistSearch.getQueryWords(query)

        if (view == null || !canSearchSection() || queryWords.isEmpty()) {
            return
        }

        Coroutines.disposeActions(searchAction)

        val results = SectionResults(requireNotNull(currentSectionValue), requireNotNull(query).trim(), queryWords)
        searchResults = results
        isSearchPaused = false
        requireNotNull(view).showProgressBar(true)

        if (results.isPlaylist) {
            readPlaylist(results)
            return
        }

        // Of the kind shown: the other kind loads the section again, which starts the reading again (see resetSectionSearch)
        if (sectionSearchValue == null || sectionSearchId != requireNotNull(currentSectionValue).id) {
            sectionSearchValue = SectionSearch()
            sectionSearchId = requireNotNull(currentSectionValue).id
        }

        // The pages read before at once, then the rest of the section
        showSectionResults(results, requireNotNull(sectionSearchValue).find(queryWords, 0))
        readSection(results)
    }

    /**
     * Reads on for the search: Watch later whole (see readPlaylist), the other sections from the page after the last one read (see
     * readSection)
     */
    private fun readResults(results: SectionResults) {
        if (results.isPlaylist) {
            readPlaylist(results)
        } else {
            readSection(results)
        }
    }

    /**
     * Search inside Watch later (#196): the playlist read whole, as Search in playlist reads one (see ChannelUploadsPresenter
     * .getPlaylistVideos), its pages several at once rather than one after another as the section's, and kept for the next search while
     * it's shown. Thousands of videos: they're matched off the main thread, and only the ones found are looked up for what hides some of
     * them, as the section's pages are (see updateVideoGrid). They show at once, the ones of the kind it shows (see SectionResults).
     */
    private fun readPlaylist(results: SectionResults) {
        if (view == null) {
            return
        }

        val read = playlistVideos
        val playlist: Flow<PlaylistSearch.Videos> = if (read != null) {
            flowOf(read)
        } else {
            contentService.getPlaylistVideosObserve(WatchLaterManager.WATCH_LATER_PLAYLIST_ID)
                .map { group -> PlaylistSearch.Videos(group, results.section.title) }
                .flowOn(Dispatchers.Default)
                // Not after the section is loaded again: that disposes the search first (see resetSectionSearch)
                .onEach { videos -> playlistVideos = videos }
        }

        searchAction = playlist
            .flatMapConcat { videos ->
                val found = videos.find(results.queryWords)
                val group: Flow<MediaGroup> = flowOf(PlaylistSearch.toMediaGroup(found, MediaGroup.TYPE_WATCH_LATER))

                hiddenVideoResolver.resolveGroup(
                    requireNotNull(videoCategoryManager.resolveGroup(group)),
                    results.section
                ).map { found }
            }
            .subscribe(
                { found ->
                    showSectionResults(results, found)

                    if (view != null) {
                        requireNotNull(view).showProgressBar(false)
                    }

                    if (!results.isShown) {
                        MessageHelpers.showMessage(context, R.string.nothing_found)
                    }
                },
                { error ->
                    Log.e(TAG, String.format("searchSection error: %s", error.message))

                    if (view != null) {
                        requireNotNull(view).showProgressBar(false)
                    }

                    // Says why and the server's host (e.g. "HTTP 429 (www.youtube.com)"). The next search reads it again.
                    MessageHelpers.showLongMessage(context, ErrorMessages.describe(error))
                }
            )
    }

    /**
     * Reads the next page of the section and shows what the search finds in it, then the one after, till the section is all read. A
     * search that found nothing in all of it says so.
     */
    private fun readSection(results: SectionResults) {
        val sectionSearch = sectionSearchValue

        if (sectionSearch == null || view == null) {
            return
        }

        if (sectionSearch.isComplete()) {
            requireNotNull(view).showProgressBar(false)

            if (!results.isShown) {
                MessageHelpers.showMessage(context, R.string.nothing_found)
            }

            return
        }

        // The grid the section shows: of its kind (e.g. the shorts of History), each next page too (see getGridObservable)
        val lastPage = sectionSearch.lastPageValue
        val page: Flow<MediaGroup>? = if (lastPage != null) {
            contentService.continueGroupObserve(lastPage)
        } else {
            getGridObservable(results.section.id)
        }

        // As the section's pages are (see updateVideoGrid): what hides some of their videos is known before they're matched
        searchAction = hiddenVideoResolver.resolveGroup(
            requireNotNull(videoCategoryManager.resolveGroup(page)),
            results.section
        )
            .subscribe(
                { mediaGroup ->
                    val from = sectionSearch.size()
                    sectionSearch.addPage(mediaGroup)
                    showSectionResults(results, sectionSearch.find(results.queryWords, from))
                },
                { error ->
                    Log.e(TAG, String.format("searchSection error: %s", error.message))

                    // No page after the last one read (e.g. the next one came back empty)
                    if (ErrorMessages.isEmptyResult(error)) {
                        sectionSearch.setComplete()
                        readSection(results)
                        return@subscribe
                    }

                    if (view != null) {
                        requireNotNull(view).showProgressBar(false)
                    }

                    // A request that failed says why and the server's host (e.g. "HTTP 429 (www.youtube.com)"). The next search
                    // reads on from the page before it.
                    MessageHelpers.showLongMessage(context, ErrorMessages.describe(error))
                },
                { readSection(results) }
            )
    }

    /**
     * The videos found in a page, in the grid after the ones found before. The first of them take the place of the section's cards, and
     * are selected.
     */
    private fun showSectionResults(results: SectionResults, found: List<Video>) {
        if (view == null || found.isEmpty() || !isSection(results.section.id)) {
            return
        }

        val videoCount = results.videos.size

        for (video in found) {
            if (results.isOfKind(video)) {
                results.videos.add(video)
            }
        }

        // Left out when hidden (see VideoGroup.add), as on the section's cards
        if (results.videos.size == videoCount) {
            return
        }

        if (!results.isShown) {
            if (searchQueryValue == null) {
                searchVideo = currentVideoValue
            }

            searchQueryValue = results.query
            results.isShown = true
            // The section's loads and next pages: their cards would go among the results
            disposeActions()
            requireNotNull(view).showProgressBar(false)

            val clear = VideoGroup.from(results.section)
            clear.action = VideoGroup.ACTION_REPLACE
            requireNotNull(view).updateSection(clear)
        }

        // The same group each time: only the videos not shown yet are added (see VideoGroupObjectAdapter)
        requireNotNull(view).updateSection(results.videos)
        browseProcessor.process(results.videos)

        if (videoCount == 0) {
            requireNotNull(view).updateSectionSearchQuery(results.query)
            requireNotNull(view).focusOnContent()
        }
    }

    /**
     * The results of one search of a section, in its grid: its videos or its shorts, the kind the section shows (see isShortsShown).
     * Subscriptions' grid has its shorts among its videos, unless Hide content hides them (its pages have none then, see
     * MediaGroupOptions).
     */
    private inner class SectionResults(val section: BrowseSection, val query: String, val queryWords: List<String>) {
        val videos: VideoGroup = VideoGroup.from(section, -1)

        // Watch later: read whole (see readPlaylist), not a page at a time
        val isPlaylist: Boolean = section.id == MediaGroup.TYPE_WATCH_LATER

        // The shorts of the section, not its videos
        val isShorts: Boolean = isShortsShown(section.id)

        // Shown in place of the section's cards
        var isShown = false

        /**
         * Of the kind the section shows. The pages of the others are of that kind (see getGridObservable). Watch later, read whole,
         * has both: its shorts are told apart as everything tells them (see Video.isShorts, YouTubeHelper.isShort).
         */
        fun isOfKind(video: Video): Boolean {
            if (!isPlaylist) {
                return true
            }

            return video.isShorts == isShorts
        }
    }

    /**
     * Back while the results of a search of the section are shown: the section again. Its grid selects the card selected before when
     * it's among the ones shown.
     * @return true when they were
     */
    fun onBack(): Boolean {
        if (searchQueryValue == null) {
            // A search still running ends with the screen or the section
            if (Coroutines.isAnyActionRunning(searchAction)) {
                Coroutines.disposeActions(searchAction)

                if (view != null) {
                    requireNotNull(view).showProgressBar(false)
                }
            }

            return false
        }

        val selected = searchVideo

        // Loaded again: a result watched meanwhile is on top now
        refresh(true)

        if (view != null) {
            requireNotNull(view).selectSectionItem(requireNotNull(selected))
        }

        return true
    }

    private fun resetSectionSearch() {
        Coroutines.disposeActions(searchAction)
        val isShown = searchQueryValue != null
        searchQueryValue = null
        searchVideo = null
        // The section loaded again can have more videos on top: the next search reads it again
        sectionSearchValue = null
        sectionSearchId = -1
        playlistVideos = null
        searchResults = null
        isSearchPaused = false

        if (isShown && view != null) {
            requireNotNull(view).updateSectionSearchQuery(null)
        }
    }

    private fun updateRefreshTime() {
        lastUpdateTimeMs = System.currentTimeMillis()
    }

    private fun updateCurrentSection() {
        disposeActions()
        // The section loaded again (shown again, refreshed, another account): the section, not the results of a search of it
        resetSectionSearch()

        val section = currentSectionValue
        if (view == null || section == null) {
            return
        }

        Log.d(TAG, String.format("Update section %s", section.title))
        updateSection(section)
    }

    private fun updateSection(section: BrowseSection) {
        isChannelContent = false

        when (section.type) {
            BrowseSection.TYPE_GRID, BrowseSection.TYPE_SHORTS_GRID -> {
                if (gridMapping.containsKey(section.id)) {
                    val group = getGridObservable(section.id)
                    updateVideoGrid(section, group, section.isAuthOnly)
                } else if (localGridMappings.containsKey(section.id)) {
                    val localVideos = localGridMappings[section.id]
                    updateLocalGrid(section, localVideos)
                }
            }

            BrowseSection.TYPE_ROW -> {
                if (section.id == MediaGroup.TYPE_HIDDEN_VIDEOS) {
                    updateHiddenVideoRows(section)
                    return
                }

                val groups = rowMapping[section.id]
                updateVideoRows(section, groups, section.isAuthOnly)
            }

            BrowseSection.TYPE_SETTINGS_GRID -> {
                val items = settingsGridMapping[section.id]
                updateSettingsGrid(section, items)
            }

            BrowseSection.TYPE_MULTI_GRID -> {
                val group2 = gridMapping[section.id]
                updateVideoGrid(section, group2, 0, section.isAuthOnly)
            }

            BrowseSection.TYPE_ERROR -> {
                requireNotNull(view).showProgressBar(false)
            }
        }

        updateRefreshTime()
    }

    private fun updateSettingsGrid(section: BrowseSection, items: Callable<List<SettingsItem>>?) {
        requireNotNull(view).updateSection(SettingsGroup.from(runCatching { items?.call() }.getOrNull(), section))
        requireNotNull(view).showProgressBar(false)
    }

    private fun updateLocalGrid(section: BrowseSection, items: Callable<List<Video>>?) {
        val videoGroup = VideoGroup.from(requireNotNull(runCatching { items?.call() }.getOrNull()), section)
        videoGroup.action = VideoGroup.ACTION_REPLACE
        videoGroup.id = videoGroup.hashCode()
        videoGroup.title = section.title
        requireNotNull(view).updateSection(videoGroup)
        requireNotNull(view).showProgressBar(false)
    }

    /**
     * A row per section the videos were hidden from (see HiddenVideosData.sortForRows), the newest hidden first. Kept on the device:
     * signed out too, and nothing to load or continue.
     */
    private fun updateHiddenVideoRows(section: BrowseSection) {
        val clear = VideoGroup.from(section)
        clear.action = VideoGroup.ACTION_REPLACE
        requireNotNull(view).updateSection(clear)

        val hiddenSections = HiddenVideosData.sortForRows(
            hiddenVideosData.sections,
            sidebarService.defaultSectionsValue.values
        )

        for (hidden in hiddenSections) {
            // A list of its own: the row's cards are removed from it (see VideoGroup.remove)
            val row = VideoGroup.from(ArrayList(hidden.videos), section, -1)
            row.id = row.hashCode()
            row.title = getHiddenVideosRowTitle(hidden)
            requireNotNull(view).updateSection(row)
        }

        requireNotNull(view).showProgressBar(false)
    }

    /**
     * The section's title of now: a pinned one (e.g. a channel) can be renamed, otherwise the one it had when a video was hidden there
     */
    private fun getHiddenVideosRowTitle(hidden: HiddenVideosData.Section): String? {
        when (hidden.sectionId) {
            SectionFilterData.SECTION_CHANNEL_GROUPS -> return requireNotNull(context).getString(R.string.subscription_groups)
            MediaGroup.TYPE_SEARCH -> return requireNotNull(context).getString(R.string.action_search)
            MediaGroup.TYPE_CHANNEL -> return requireNotNull(context).getString(R.string.unhide_channel_pages)
            MediaGroup.TYPE_SUGGESTIONS -> return requireNotNull(context).getString(R.string.suggestions)
        }

        for (defaultSection in sidebarService.defaultSectionsValue.entries) {
            if (defaultSection.value == hidden.sectionId) {
                return requireNotNull(context).getString(defaultSection.key)
            }
        }

        val pinned = findSectionById(hidden.sectionId)

        return if (pinned != null) pinned.title else hidden.title
    }

    private fun updateVideoRows(section: BrowseSection, groups: Flow<List<MediaGroup>>?, isAuthCheck: Boolean) {
        Log.d(TAG, "loadRowsHeader: Start loading section: " + section.title)

        authCheck(isAuthCheck) { updateVideoRows(section, groups) }
    }

    private fun updateVideoGrid(section: BrowseSection, group: Flow<MediaGroup>?, isAuthCheck: Boolean) {
        updateVideoGrid(section, group, -1, isAuthCheck)
    }

    private fun updateVideoGrid(section: BrowseSection, group: Flow<MediaGroup>?, column: Int, isAuthCheck: Boolean) {
        Log.d(TAG, "loadMultiGridHeader: Start loading section: " + section.title)

        authCheck(isAuthCheck) { updateVideoGrid(section, group, column) }
    }

    private fun updateVideoRows(section: BrowseSection, groups: Flow<List<MediaGroup>>?) {
        Log.d(TAG, "updateRowsHeader: Start loading section: " + section.title)

        disposeActions()

        if (view == null) {
            Log.e(TAG, "Browse view has been unloaded from the memory. Low RAM?")
            viewManager.startView(BrowseView::class.java)
            return
        }

        requireNotNull(view).showProgressBar(true)

        val firstGroup = VideoGroup.from(section)
        firstGroup.action = VideoGroup.ACTION_REPLACE
        requireNotNull(view).updateSection(firstGroup)

        if (groups == null) {
            // No group. Maybe just clear.
            requireNotNull(view).showProgressBar(false)
            return
        }

        // While it loads, not after: the first video's player can take longer than the section
        mediaServiceManager.warmUpPlaybackOnLoad()

        // Not where Home is loaded: a load of its content elsewhere (e.g. the preview of KeywordFilterSettingsPresenter) runs alongside
        if (section.id == MediaGroup.TYPE_HOME) {
            addedHomeRows.clear()
            addedHomeRowChannelIds.clear()
        }

        val groupIndex = AtomicInteger(-1)
        // The top row (Recommended) mixes everything: the categories leave it its single video (see VideoGroup.hideCategoryRowIfNeeded)
        val isTopRowPending = AtomicBoolean(true)
        // The rows of this load share it: a video is kept by the first row that has it
        val duplicateFilter = if (duplicatesData.isSectionEnabled(section.id)) duplicateFilterProvider.get() else null

        val updateAction = hiddenVideoResolver.resolveGroups(
            requireNotNull(videoCategoryManager.resolveGroups(groups)),
            section
        )
            // The rows that lost their videos to Hide content get the next ones before they're shown. Not the hidden ones: they're
            // kept as they are (see isHiddenRow).
            .flatMapConcat { mediaGroups ->
                val rows = createRowGroups(section, mediaGroups, groupIndex, isTopRowPending, duplicateFilter)

                mediaServiceManager.fillRowGroups(context, getShownRows(rows)) { group ->
                    continueGroupObserve(group)
                }.map { rows }
            }
            .subscribe(
                { videoGroups ->
                    // E.g. the app is closing while the rows are filled
                    if (view == null) {
                        Log.e(TAG, "Can't show the rows. The view is null.")
                        return@subscribe
                    }

                    requireNotNull(view).showProgressBar(false)

                    for (videoGroup in videoGroups) {
                        // Hidden as a whole (see createRowGroups): kept by the view, to show when the filters change. Not
                        // continued.
                        if (isHiddenRow(videoGroup)) {
                            requireNotNull(view).updateSection(videoGroup)
                            continue
                        }

                        requireNotNull(view).updateSection(videoGroup)
                        browseProcessor.process(videoGroup)
                        mediaServiceManager.warmUpPlaybackIfNeeded(videoGroup)

                        continueGroupIfNeeded(videoGroup, false)
                    }
                },
                { error ->
                    Log.e(TAG, String.format("updateRowsHeader error: %s", error.message))
                    handleLoadError(error)
                },
                { handleLoadError(null) }
            )

        actions.add(updateAction)
    }

    /**
     * @param isTopRowPending the top row of the load isn't made yet
     * @param duplicateFilter the videos of the rows created before, or null to keep them
     * @return the rows, the ones hidden as a whole too (see isHiddenRow)
     */
    private fun createRowGroups(
        section: BrowseSection,
        mediaGroups: List<MediaGroup>,
        groupIndex: AtomicInteger,
        isTopRowPending: AtomicBoolean,
        duplicateFilter: DuplicateFilter?
    ): List<VideoGroup> {
        val result: MutableList<VideoGroup> = ArrayList()

        filterHomeIfNeeded(mediaGroups)

        for (mediaGroup in mediaGroups) {
            // Its items all left out by Hide content are kept, to show when it changes (see MediaGroup.getAllMediaItems)
            if (mediaGroup.isEmpty() && mediaGroup.allMediaItems == null) {
                Log.e(TAG, "loadRowsHeader: MediaGroup is empty. Group Name: " + mediaGroup.title)
                continue
            }

            // Before its videos: a subscription group may hide its channels from the Subscriptions row (see ChannelGroupFilter)
            val addedRow = addedHomeRows[mediaGroup]
            val videoGroup = VideoGroup.from(mediaGroup, section, groupIndex.get() + 1, duplicateFilter, addedRow)
            videoGroup.isTopRow = !mediaGroup.isEmpty() && isTopRowPending.getAndSet(false)
            // A row about a hidden topic, or that the categories left a single video
            videoGroup.hideCategoryRowIfNeeded()

            if (section.id == MediaGroup.TYPE_USER_PLAYLISTS && YouTubeMediaItemService.instance.isKeptOnDevice(mediaGroup)) {
                // Apart from one on YouTube of the same title: they're separate playlists
                videoGroup.title =
                    String.format(
                        "%s %s %s",
                        videoGroup.title,
                        Video.TERTIARY_TEXT_DELIM,
                        requireNotNull(context).getString(R.string.on_this_device)
                    )
            }

            // Named after the channel, the subscription group, or Subscriptions
            if (addedRow != null) {
                val title = getAddedHomeRowTitle(addedRow)

                if (title != null) {
                    videoGroup.title = title
                }

                if (addedRow.type == Row.TYPE_CHANNEL) {
                    addedHomeRowChannelIds[videoGroup] = addedRow.channelId
                }
            }

            if (TextUtils.isEmpty(videoGroup.title)) {
                videoGroup.title = requireNotNull(context).getString(R.string.suggestions)
            }

            result.add(videoGroup)

            // Not in the order of the rows shown
            if (isHiddenRow(videoGroup)) {
                continue
            }

            groupIndex.incrementAndGet()
        }

        return result
    }

    /**
     * A card alone says nothing, e.g. "More music" of a row that lost its videos to Hide content. A hidden row of channels or topics,
     * one the categories hide, or one whose items the service's Hide content left out (e.g. the shorts of Home with Hide Shorts) isn't
     * continued in search of cards to show (see GroupFiller). The view keeps them, to show when the filters change
     * (see ShownVideoFilter).
     */
    private fun isHiddenRow(videoGroup: VideoGroup): Boolean {
        val mediaGroup = videoGroup.mediaGroup

        return videoGroup.hasOnlyHiddenVideos() || videoGroup.isHiddenRow() || (mediaGroup != null && mediaGroup.isEmpty())
    }

    private fun getShownRows(rows: List<VideoGroup>): List<VideoGroup> {
        val result: MutableList<VideoGroup> = ArrayList()

        for (row in rows) {
            if (!isHiddenRow(row)) {
                result.add(row)
            }
        }

        return result
    }

    /**
     * A subscription group under its title of now: it can be renamed
     */
    @Nullable
    private fun getAddedHomeRowTitle(row: Row): String? {
        if (row.type == Row.TYPE_SUBSCRIPTIONS) {
            return requireNotNull(context).getString(R.string.header_subscriptions)
        }

        if (row.type == Row.TYPE_CHANNEL_GROUP) {
            val group: ItemGroup? = channelGroupService.findChannelGroupById(row.channelGroupId)

            if (group != null) {
                return group.title
            }
        }

        return row.title
    }

    /**
     * The cards of the playlists kept on this device in the Playlists section say so: one on YouTube may have the same title, and
     * they're separate playlists
     */
    private fun markKeptOnDevice(section: BrowseSection, group: VideoGroup) {
        if (section.id != MediaGroup.TYPE_USER_PLAYLISTS) {
            return
        }

        for (video in group.videos) {
            val mediaItem = video.mediaItem
            if (mediaItem != null && YouTubeMediaItemService.instance.isKeptOnDevice(mediaItem)) {
                video.secondTitle = requireNotNull(context).getString(R.string.on_this_device)
            }
        }
    }

    private fun updateVideoGrid(section: BrowseSection, group: Flow<MediaGroup>?, column: Int) {
        disposeActions()

        if (view == null) {
            Log.e(TAG, "Browse view has been unloaded from the memory. Low RAM?")
            viewManager.startView(BrowseView::class.java)
            return
        }

        Log.d(TAG, "updateGridHeader: Start loading section: " + section.title)

        requireNotNull(view).showProgressBar(true)

        // Stay on the same group in case of multiple subscribe calls
        val baseGroup = VideoGroup.from(section, column)
        baseGroup.action = VideoGroup.ACTION_REPLACE
        requireNotNull(view).updateSection(baseGroup)

        if (group == null) {
            // No group. Maybe just clear.
            requireNotNull(view).showProgressBar(false)
            return
        }

        // While it loads, not after: the first video's player can take longer than the section
        mediaServiceManager.warmUpPlaybackOnLoad()
        // The first page has no card to show and its next pages are read for some (e.g. Watch later's shorts further down): its end
        // isn't an empty section, the end of that reading is (see continueGroup)
        val isReadOn = AtomicBoolean()

        val updateAction = hiddenVideoResolver.resolveGroup(
            requireNotNull(videoCategoryManager.resolveGroup(group)),
            section
        )
            .subscribe(
                { mediaGroup ->
                    requireNotNull(view).showProgressBar(false)

                    if (view == null) {
                        Log.e(TAG, "Browse view has been unloaded from the memory. Low RAM?")
                        viewManager.startView(BrowseView::class.java)
                        return@subscribe
                    }

                    val videoGroup = VideoGroup.from(baseGroup, mediaGroup)
                    markKeptOnDevice(section, videoGroup)
                    // The grid of History: the videos or the shorts watched here, of the kind it shows. A first page without
                    // one of the kind isn't an empty History when it has a next page (e.g. its shorts are further down).
                    appendLocalHistory(
                        videoGroup,
                        section.type == BrowseSection.TYPE_SHORTS_GRID,
                        videoGroup.isEmpty() && mediaGroup.nextPageKey == null
                    )
                    requireNotNull(view).updateSection(videoGroup)
                    browseProcessor.process(videoGroup)
                    mediaServiceManager.warmUpPlaybackIfNeeded(videoGroup)

                    isReadOn.set(continueGroupIfNeeded(videoGroup) && videoGroup.isEmpty())
                },
                { error ->
                    Log.e(TAG, String.format("updateGridHeader error: %s", error.message))

                    if (ErrorMessages.isEmptyResult(error) && showLocalHistoryIfEmpty()) {
                        return@subscribe
                    }

                    handleLoadError(error)
                },
                {
                    if (isReadOn.get() || showLocalHistoryIfEmpty()) {
                        return@subscribe
                    }

                    handleLoadError(null)
                }
            )

        actions.add(updateAction)
    }

    private fun continueGroup(group: VideoGroup?) {
        continueGroup(group, true)
    }

    private fun continueGroup(group: VideoGroup?, showLoading: Boolean) {
        continueGroup(group, showLoading, 0)
    }

    /**
     * @param duplicatePages the pages just before this one that had only videos the rows already have (see DuplicateFilter)
     */
    private fun continueGroup(group: VideoGroup?, showLoading: Boolean, duplicatePages: Int) {
        if (view == null) {
            Log.e(TAG, "Can't continue group. The view is null.")
            return
        }

        if (group == null) {
            Log.e(TAG, "Can't continue group. The group is null.")
            return
        }

        val currentSection = currentSectionValue
        if (currentSection != null && (
                localGridMappings.containsKey(currentSection.id) ||
                    currentSection.id == MediaGroup.TYPE_HIDDEN_VIDEOS
                )
        ) {
            Log.d(TAG, "Local section doesn't assume a continuation...")
            return
        }

        Log.d(TAG, "continueGroup: start continue group: " + group.title)

        // Small amount of items == small load time. Loading bar are useless?
        if (showLoading) {
            requireNotNull(view).showProgressBar(true)
        }

        val size = group.size
        val duplicateCount = group.duplicateCount

        val continueAction = continueGroupObserve(group)
            .subscribe(
                { continueGroup ->
                    if (view == null) {
                        Log.e(TAG, "Can't continue group. The view is null.")
                        return@subscribe
                    }

                    requireNotNull(view).showProgressBar(false)

                    val videoGroup = VideoGroup.from(group, continueGroup)
                    requireNotNull(view).updateSection(videoGroup)
                    browseProcessor.process(videoGroup)

                    // Nothing new to show: the row would stop at the card that asked for the page
                    if (videoGroup.size == size && videoGroup.duplicateCount > duplicateCount &&
                        videoGroup.nextPageKey != null && duplicatePages + 1 < MAX_DUPLICATE_PAGES
                    ) {
                        continueGroup(videoGroup, showLoading, duplicatePages + 1)
                        return@subscribe
                    }

                    // Read on for a first page with no card to show, without one (see updateVideoGrid): the section is empty
                    if (!continueGroupIfNeeded(videoGroup, showLoading) && requireNotNull(view).isEmpty() && !showLocalHistoryIfEmpty()) {
                        handleLoadError(null)
                    }
                },
                { error ->
                    Log.e(TAG, String.format("continueGroup error: %s", error.message))
                    if (view != null) {
                        requireNotNull(view).showProgressBar(false)

                        // Read on for a first page with no card to show, and failed (see updateVideoGrid): why, and the server's host
                        if (requireNotNull(view).isEmpty() && !(ErrorMessages.isEmptyResult(error) && showLocalHistoryIfEmpty())) {
                            handleLoadError(error)
                        }
                    }
                },
                {
                    if (view != null) {
                        requireNotNull(view).showProgressBar(false)
                    }
                }
            )

        actions.add(continueAction)
    }

    private fun continueGroupObserve(group: VideoGroup): Flow<MediaGroup> {
        val mediaGroup = group.mediaGroup

        // if (mediaGroup.getType() == MediaGroup.TYPE_SUGGESTIONS) { // Pinned playlist
        //    continuation = mItemService.continueGroupObserve(mediaGroup);
        // } else {
        //    continuation = getContentService().continueGroupObserve(mediaGroup);
        // }

        return hiddenVideoResolver.resolveGroup(
            requireNotNull(videoCategoryManager.resolveGroup(contentService.continueGroupObserve(mediaGroup))),
            group.section
        )
    }

    private fun authCheck(check: Boolean, callback: Runnable) {
        if (!check) {
            callback.run()
            return
        }

        requireNotNull(view).showProgressBar(true)

        if (signInService.isSigned()) {
            callback.run()
        } else if (view != null) {
            if (isHistorySection() && !videoStateService.isEmpty()) {
                updateLocalHistory()
            } else {
                requireNotNull(view).showProgressBar(false)
                requireNotNull(view).showError(SignInError(requireNotNull(context)))
            }
        }
    }

    /**
     * Most tiny ui has 8 cards in a row or 24 in grid.
     */
    private fun continueGroupIfNeeded(group: VideoGroup): Boolean = continueGroupIfNeeded(group, true)

    /**
     * Most tiny ui has 8 cards in a row or 24 in grid.
     * @return its next page is read
     */
    private fun continueGroupIfNeeded(group: VideoGroup, showLoading: Boolean): Boolean {
        if (mediaServiceManager.shouldContinueTheGroup(context, group, isGridSection())) {
            continueGroup(group, showLoading)
            return true
        }

        return false
    }

    private fun disposeActions() {
        Coroutines.disposeActions(actions)
        Utils.removeCallbacks(refreshSection)
        lastUpdateTimeMs = -1
        browseProcessor.dispose()
    }

    private fun updateChannelUploadsMultiGrid(item: Video?) {
        if (currentSectionValue == null) {
            return
        }

        isChannelContent = true
        updateVideoGrid(requireNotNull(currentSectionValue), ChannelUploadsEntryPoint.from(requireNotNull(context)).obtainUploadsObservable(item), 1, false)
    }

    private fun belongsToChannelUploadsMultiGrid(item: Video): Boolean = isMultiGridChannelUploadsSection() && belongsToChannelUploads(item)

    private fun belongsToChannelUploads(item: Video): Boolean = item.belongsToChannelUploads() && !item.hasVideo()

    val currentSection: BrowseSection?
        get() = currentSectionValue

    /**
     * The enabled sidebar sections, in rail order (the shell's Search destination shows the same rail).
     */
    val railSections: List<BrowseSection> get() = sectionsValue.filter { it.isEnabled }

    /**
     * The sidebar sections with videos from YouTube (e.g. not Channels, Settings or the playback queue)
     */
    val videoSections: List<BrowseSection> get() {
        val result: MutableList<BrowseSection> = ArrayList()

        for (section in sectionsValue) { // contains sections and pinned items!
            val sectionId = section.id

            if (section.isEnabled && sectionId != MediaGroup.TYPE_CHANNEL_UPLOADS &&
                (rowMapping.containsKey(sectionId) || gridMapping.containsKey(sectionId))
            ) {
                result.add(section)
            }
        }

        return result
    }

    /**
     * The rows of a section from [getVideoSections], in parts. A grid is one row, only its first page.
     */
    fun getSectionContentObserve(sectionId: Int): Flow<List<MediaGroup>>? {
        val rows = rowMapping[sectionId]

        if (rows != null) {
            return rows
        }

        val grid = gridMapping[sectionId]

        return grid?.map { listOf(it) }
    }

    private fun findSectionById(sectionId: Int): BrowseSection? {
        for (section in errorSections) {
            if (section.id == sectionId) {
                return section
            }
        }

        for (section in sectionsValue) {
            if (section.id == sectionId) {
                return section
            }
        }

        return null
    }

    /**
     * @return the first section of the sidebar, in the order refreshSections shows them
     */
    @Nullable
    private fun findTopSection(): BrowseSection? {
        for (section in errorSections) {
            if (section.isEnabled) {
                return section
            }
        }

        for (section in sectionsValue) {
            if (section.isEnabled) {
                return section
            }
        }

        return null
    }

    private fun findSectionIndex(sectionId: Int): Int {
        if (sectionId == -1) {
            return -1
        }

        var sectionIndex = -1

        for (section in errorSections) {
            if (section.isEnabled) {
                sectionIndex++
                if (section.id == sectionId) {
                    return sectionIndex
                }
            }
        }

        for (section in sectionsValue) {
            if (section.isEnabled) {
                sectionIndex++
                if (section.id == sectionId) {
                    return sectionIndex
                }
            }
        }

        return -1
    }

    private fun findNearestSection(sectionId: Int): BrowseSection? {
        var result = findNearestSection(errorSections, sectionId)

        if (result == null) {
            result = findNearestSection(sectionsValue, sectionId)
        }

        return result
    }

    private fun findNearestSection(sections: List<BrowseSection>, sectionId: Int): BrowseSection? {
        var result: BrowseSection? = null
        var previousSection: BrowseSection? = null
        var found = false
        for (section in sections) {
            if (section.id == sectionId) {
                found = true
                continue
            }
            if (section.isEnabled) {
                if (found) {
                    result = section
                    break
                }
                previousSection = section
            }
        }

        return result ?: previousSection
    }

    private fun filterHomeIfNeeded(mediaGroups: List<MediaGroup>?) {
        if (mediaGroups == null || !isHomeSection()) {
            return
        }

        // Not a row added to Home, e.g. a channel with News in its name
        (mediaGroups as MutableList<MediaGroup>).removeAll { value ->
            !addedHomeRows.containsKey(value) && (
                Helpers.containsAny(
                    value.title,
                    "Primetime", // Free movies and shows row
                    "News", // Top news
                    "news", // Top news
                    "NBA TV", // Sports
                    "The Life of a Showgirl", // Taylor Swift ADS
                    "FIFA", // Sports (FIFA World Cup 2026™)
                    "FORMULA 1" // Sports (FORMULA 1 BRITISH GRAND PRIX)
                ) || Helpers.equalsAny(
                    value.title,
                    // context!!.getString(R.string.news_row_name),
                    requireNotNull(context).getString(R.string.breaking_news_row_name),
                    requireNotNull(context).getString(R.string.covid_news_row_name)
                )
                )
        }
    }

    private fun createPinnedGridAction(item: Video): Flow<MediaGroup> = if (item.channelGroupId != null) {
        contentService.getChannelFeedObserve(
            *requireNotNull(channelGroupService.findChannelIdsForGroup(item.channelGroupId))
        )
    } else {
        requireNotNull(ChannelUploadsEntryPoint.from(requireNotNull(context)).obtainUploadsObservable(item))
    }

    private fun createPinnedRowAction(item: Video): Flow<List<MediaGroup>> = ChannelEntryPoint.from(context).obtainChannelObservable(item.channelId)

    /**
     * Is Channels new look enabled?
     */
    fun isMultiGridChannelUploadsSection(): Boolean = currentSectionValue != null && requireNotNull(currentSectionValue).type == BrowseSection.TYPE_MULTI_GRID &&
        requireNotNull(currentSectionValue).id == MediaGroup.TYPE_CHANNEL_UPLOADS

    fun isSettingsSection(): Boolean = isSection(MediaGroup.TYPE_SETTINGS)

    fun isPlaylistsSection(): Boolean = isSection(MediaGroup.TYPE_USER_PLAYLISTS)

    fun isHomeSection(): Boolean = isSection(MediaGroup.TYPE_HOME)

    fun isHistorySection(): Boolean = isSection(MediaGroup.TYPE_HISTORY)

    fun isWatchLaterSection(): Boolean = isSection(MediaGroup.TYPE_WATCH_LATER)

    fun isMyVideosSection(): Boolean = isSection(MediaGroup.TYPE_MY_VIDEOS)

    fun isSubscriptionsSection(): Boolean = isSection(MediaGroup.TYPE_SUBSCRIPTIONS)

    fun isPlaybackQueueSection(): Boolean = isSection(MediaGroup.TYPE_PLAYBACK_QUEUE)

    fun isPinnedSection(): Boolean = currentSectionValue != null && isPinnedId(requireNotNull(currentSectionValue).id)

    private fun isPinnedId(id: Int): Boolean = id > 100

    private fun isSection(sectionId: Int): Boolean = currentSectionValue != null && requireNotNull(currentSectionValue).id == sectionId

    fun selectSection(sectionId: Int) {
        viewManager.startView(BrowseView::class.java) // focus view

        if (view == null) {
            bootstrapSectionId = sectionId
            return
        }

        var sectionIndex = findSectionIndex(sectionId)

        if (sectionIndex == -1) {
            enableSection(sectionId, true)
            sectionIndex = findSectionIndex(sectionId)
            sidebarService.enableSection(sectionId, false) // enable temporally (till restart)
        }

        if (sectionIndex != -1) {
            requireNotNull(view).selectSection(sectionIndex, true)
        }
    }

    /**
     * Shows the section at the top of the sidebar after an account switch (the account button of the Modern skins): the one
     * shown before was in the old account's sidebar.
     */
    fun selectTopSection() {
        val top = findTopSection()

        if (view == null || top == null) {
            return
        }

        // Now, not once the view tells the section focused: an activity recreated or replaced meanwhile (another account's
        // color scheme or skin) shows it too (see onViewInitialized)
        currentSectionValue = top
        // The item of the section shown before, not to be remembered as the top section's (see saveSelectedItems)
        currentVideoValue = null
        requireNotNull(view).selectSection(findSectionIndex(top.id), true)
    }

    fun inForeground(): Boolean = viewManager.topView == BrowseView::class.java

    private fun isGridSection(): Boolean = currentSectionValue != null && requireNotNull(currentSectionValue).type != BrowseSection.TYPE_ROW

    override fun onAccountChanged(account: Account?) {
        Log.d(TAG, "On account changed")

        if (view == null) {
            return
        }

        initSectionMappings()
        updateChannelSorting()
        updatePlaylistsStyle()
        updateSections()
    }

    val currentVideo: Video? get() = currentVideoValue

    private fun initPasswordSection() {
        if (accountsData.accountPassword == null || accountsData.isPasswordAccepted()) {
            return
        }

        sectionsValue.clear()
        appendToSections(requireNotNull(context).getString(R.string.header_notifications), R.drawable.icon_notification, PasswordError(requireNotNull(context)))
    }

    private fun createPinnedMapping(item: Video) {
        if (enableRows(item)) {
            rowMapping[item.ensureId()] = createPinnedRowAction(item)
        } else {
            gridMapping[item.ensureId()] = createPinnedGridAction(item)
        }
    }

    private fun createPinnedSection(item: Video): BrowseSection = BrowseSection(
        item.ensureId(),
        item.displayTitle(),
        if (enableRows(item)) BrowseSection.TYPE_ROW else BrowseSection.TYPE_GRID,
        R.drawable.icon_pin,
        item.preferredImageUrl(),
        false,
        item
    )

    private fun enableRows(item: Video): Boolean = mainUIData.isPinnedChannelRowsEnabled && item.hasChannel() && !item.isPlaylistAsChannel()

    private fun handleLoadError(error: Throwable?) {
        if (view == null) {
            return
        }

        requireNotNull(view).showProgressBar(false)

        if (requireNotNull(view).isEmpty() || error != null) {
            val errorFragmentData: ErrorFragmentData
            // A source that gave nothing (see Coroutines#NULL_RESULT): empty, or its request failed, which says why and the server's host
            // (e.g. "HTTP 429 (www.youtube.com)"), shown with the content's message
            val isNullResult = ErrorMessages.isNullResult(error)

            if (error != null && !isNullResult) {
                errorFragmentData = CategoryEmptyError(requireNotNull(context), error)
            } else if (signInService.isSigned()) {
                errorFragmentData = CategoryEmptyError(
                    requireNotNull(context),
                    if (isNullResult && !ErrorMessages.isEmptyResult(error)) error else null
                )
            } else {
                errorFragmentData = SignInError(requireNotNull(context))
            }

            requireNotNull(view).showError(errorFragmentData)

            if (isChannelContent) {
                return
            }

            Utils.postDelayed(refreshSection, 30_000)
        }
    }

    /**
     * The account's History has no video of the kind it shows: the ones watched here instead (see updateLocalHistory)
     * @return they're shown
     */
    private fun showLocalHistoryIfEmpty(): Boolean {
        if (isHistorySection() && view != null && requireNotNull(view).isEmpty() && !videoStateService.isEmpty()) {
            updateLocalHistory()
            return true
        }

        return false
    }

    /**
     * The grid of History of the videos watched here (see appendLocalHistory), when the account has none to show: signed out, or a
     * history with no video of the kind it shows (see isShortsShown). Without one, as History without a video.
     */
    private fun updateLocalHistory() {
        requireNotNull(view).showProgressBar(false)

        val grid = VideoGroup.from(currentSection, -1)
        grid.action = VideoGroup.ACTION_REPLACE
        appendLocalHistory(grid, isShortsShown(MediaGroup.TYPE_HISTORY), true)

        if (grid.isEmpty()) {
            handleLoadError(null)
            return
        }

        requireNotNull(view).updateSection(grid)
    }

    /**
     * The videos watched here on top of the grid of History of their kind: the shorts on the grid of shorts, the others on the grid of
     * videos. The ones of this launch when the account's history hasn't got them (see VideoStateService.isHistoryBroken), all of them
     * when it has no video.
     *
     * A video kept from an earlier launch isn't known to be a short (see Video.toString): it's on the grid of videos.
     *
     * @param isShortsGrid the grid of shorts
     * @param isHistoryEmpty the account's History has no video (e.g. signed out)
     */
    private fun appendLocalHistory(videoGroup: VideoGroup, isShortsGrid: Boolean, isHistoryEmpty: Boolean) {
        if (!isHistorySection()) {
            return
        }

        val stateService = videoStateService

        if (stateService.isEmpty() || (!isHistoryEmpty && !stateService.isHistoryBroken())) {
            return
        }

        val states: MutableList<State> = ArrayList()

        for (state in stateService.statesProp) {
            if (requireNotNull(state.video).isShorts == isShortsGrid) {
                states.add(state)
            }
        }

        if (states.isEmpty()) {
            return
        }

        val lastHistoryItem = if (videoGroup.isEmpty()) null else videoGroup.get(0)
        val lastState = states[states.size - 1]

        if (Helpers.equals(lastHistoryItem, lastState.video)) {
            return
        }

        for (state in states) {
            if (isHistoryEmpty || state.timestamp > stateService.sessionStartTimeMs) {
                videoGroup.add(0, state.video)
            }
        }
    }

    companion object {
        private const val TAG = "BrowsePresenter"

        // A row whose next pages have only videos the rows above have (see DuplicateFilter) stops looking after these
        private const val MAX_DUPLICATE_PAGES = 5

        // The sections with the Videos/Shorts toggle (see hasKindToggle)
        private val KIND_SECTIONS = intArrayOf(MediaGroup.TYPE_WATCH_LATER, MediaGroup.TYPE_HISTORY, MediaGroup.TYPE_MY_VIDEOS)

        /**
         * The name of the search of the section (see isSearchable), one in every skin: Search history, Search subscriptions, Search Watch
         * later or Search My videos. In the search box of the modern skins before a query, on the keyboard of the search in both skins,
         * and on the item of its cards' menu (see VideoMenuPresenter).
         */
        fun getSectionSearchName(sectionId: Int): Int = when (sectionId) {
            MediaGroup.TYPE_SUBSCRIPTIONS -> R.string.search_box_subscriptions
            MediaGroup.TYPE_WATCH_LATER -> R.string.search_box_watch_later
            MediaGroup.TYPE_MY_VIDEOS -> R.string.search_box_my_videos
            else -> R.string.search_box_history
        }
    }
}
