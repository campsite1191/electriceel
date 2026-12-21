package com.campsite1191.cove.smartyoutubetv2.common.app.presenters

import android.annotation.SuppressLint
import android.content.Context
import android.text.TextUtils
import android.util.Log
import android.util.Pair
import androidx.annotation.Nullable
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ItemGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.sharedutils.helpers.MessageHelpers
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.BrowseSection
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Playlist
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsGroup
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SimpleMediaItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.VideoGroup
import com.campsite1191.cove.smartyoutubetv2.common.app.models.errors.CategoryEmptyError
import com.campsite1191.cove.smartyoutubetv2.common.app.models.errors.ErrorFragmentData
import com.campsite1191.cove.smartyoutubetv2.common.app.models.errors.PasswordError
import com.campsite1191.cove.smartyoutubetv2.common.app.models.errors.SignInError
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.service.VideoStateService
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.service.VideoStateService.State
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.VideoActionPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.ChannelUploadsMenuPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.SectionMenuPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.VideoMenuPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.VideoMenuPresenter.VideoMenuCallback
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.providers.channelgroup.ChannelGroupServiceWrapper
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.interfaces.SectionPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.interfaces.VideoGroupPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.service.GroupReferences
import com.campsite1191.cove.smartyoutubetv2.common.app.views.BrowseView
import com.campsite1191.cove.smartyoutubetv2.common.misc.AiSListManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.AppDataSourceManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.BlockedChannelResolver
import com.campsite1191.cove.smartyoutubetv2.common.misc.BrowseProcessorManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.DuplicateFilter
import com.campsite1191.cove.smartyoutubetv2.common.misc.HiddenVideoResolver
import com.campsite1191.cove.smartyoutubetv2.common.misc.HomeRowOrderer
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager.AccountChangeListener
import com.campsite1191.cove.smartyoutubetv2.common.misc.PlaylistOrderKeeper
import com.campsite1191.cove.smartyoutubetv2.common.misc.PlaylistSearch
import com.campsite1191.cove.smartyoutubetv2.common.misc.SectionSearch
import com.campsite1191.cove.smartyoutubetv2.common.misc.VideoCategoryManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.WatchLaterManager
import com.campsite1191.cove.smartyoutubetv2.common.prefs.AccountsData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.BlockedChannelData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.DuplicatesData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.HiddenVideosData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.HomeRowsData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.HomeRowsData.Row
import com.campsite1191.cove.smartyoutubetv2.common.prefs.MainUIData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.SectionFilterData
import com.campsite1191.cove.smartyoutubetv2.common.utils.ErrorMessages
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils
import com.campsite1191.cove.media.youtubeapi.service.YouTubeMediaItemService
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import io.reactivex.Observable
import io.reactivex.android.schedulers.AndroidSchedulers
import io.reactivex.disposables.Disposable
import io.reactivex.schedulers.Schedulers
import java.util.ArrayList
import java.util.Collection
import java.util.Collections
import java.util.HashMap
import java.util.HashSet
import java.util.IdentityHashMap
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class BrowsePresenter private constructor(context: Context?) :
    BasePresenter<BrowseView>(context), SectionPresenter, VideoGroupPresenter, AccountChangeListener {
    private val mSections: MutableList<BrowseSection> = ArrayList()
    private val mErrorSections: MutableList<BrowseSection> = ArrayList()
    private val mGridMapping: MutableMap<Int, Observable<MediaGroup>> = HashMap()
    private val mRowMapping: MutableMap<Int, Observable<List<MediaGroup>>> = HashMap()
    private val mSettingsGridMapping: MutableMap<Int, Callable<List<SettingsItem>>> = HashMap()
    private val mLocalGridMappings: MutableMap<Int, Callable<List<Video>>> = HashMap()
    private val mSectionsMapping: MutableMap<Int, BrowseSection> = HashMap()
    private val mDataSourcePresenter: AppDataSourceManager = AppDataSourceManager.instance()
    private val mBrowseProcessor: BrowseProcessorManager
    private val mActions: MutableList<Disposable?> = ArrayList()

    // The rows added to Home in its last load: they're not YouTube's (see HomeRowsData, cleared as Home loads)
    private val mAddedHomeRows: MutableMap<MediaGroup, Row> =
        Collections.synchronizedMap(IdentityHashMap<MediaGroup, Row>())

    // The rows of channels of the last load of Home, with the channel: their cards don't name it (see findAddedHomeRowChannelId)
    private val mAddedHomeRowChannelIds: MutableMap<VideoGroup, String?> =
        Collections.synchronizedMap(IdentityHashMap<VideoGroup, String?>())
    private val mRefreshSection = Runnable { refresh() }
    private val mUpdateSections = Runnable { updateSections() }

    /**
     * The section shows the videos of one of its channels: a load error doesn't reload the whole section, in a skin that keeps
     * it (see SkinTraits)
     */
    private var mIsChannelContent = false
    private var mCurrentSection: BrowseSection? = null
    private var mCurrentVideo: Video? = null

    // The cards of the Blocked channels section last shown: the ids, avatars and statuses found are filled into them
    // (see onBlockedChannelsFound)
    private var mBlockedChannels: List<Video>? = null
    private var mLastUpdateTimeMs = -1L

    // The search of the section shown, History, Subscriptions, Watch later or My videos (see searchSection): the query whose results are
    // shown in place of its cards, null while its cards are
    private var mSearchQuery: String? = null

    // The card of the section selected before the results took its place
    private var mSearchVideo: Video? = null

    // Apart from the loads of the section: a search that finds nothing leaves the section as it is
    private var mSearchAction: Disposable? = null

    // The pages of the section read by its searches, while it's shown (see SectionSearch), and the section's id
    private var mSectionSearch: SectionSearch? = null
    private var mSectionSearchId = -1

    // Watch later read whole by its searches, while it's shown (see readPlaylist)
    private var mPlaylistVideos: PlaylistSearch.Videos? = null

    // The sections with the Videos/Shorts toggle that show their shorts (see isShortsShown)
    private val mShortsSections: MutableSet<Int> = HashSet()

    // The last search of the section, and whether its reading of the section waits for the screen (see onViewPaused)
    private var mSearchResults: SectionResults? = null
    private var mIsSearchPaused = false
    private var mBootSectionIndex = 0
    private var mBootstrapSectionId = -1

    init {
        mBrowseProcessor = BrowseProcessorManager(context) { video -> syncItem(video) }
        MediaServiceManager.instance().addAccountListener(this)
        BlockedChannelResolver.instance(context).addListener { onBlockedChannelsFound() }
        initSectionMappings()
        // Read above: the Home rows and the pinned items refer to the groups by the ids they have now, before the sections are made
        GroupReferences.instance(context!!).update()
        updateChannelSorting()
        updatePlaylistsStyle()
    }

    /**
     * The cards shown again get their DeArrow and unlocalized titles too: the ones that have them aren't asked again
     */
    override fun onFiltersApplied(groups: List<VideoGroup>) {
        for (group in groups) {
            mBrowseProcessor.process(group)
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
        val selectedSectionIndex = findSectionIndex(mCurrentSection?.id ?: mBootstrapSectionId)
        mBootstrapSectionId = -1
        view!!.selectSection(if (selectedSectionIndex != -1) selectedSectionIndex else mBootSectionIndex, true)
    }

    override fun onViewPaused() {
        super.onViewPaused()

        saveSelectedItems()

        // E.g. a video it found is played: the section's pages aren't read behind it, the rest is read when the screen is back (Watch
        // later, read whole, is read again)
        if (RxHelper.isAnyActionRunning(mSearchAction)) {
            RxHelper.disposeActions(mSearchAction)
            mIsSearchPaused = true
        }
    }

    override fun onViewResumed() {
        super.onViewResumed()

        if (mIsSearchPaused) {
            mIsSearchPaused = false

            val results = mSearchResults
            if (results != null) {
                readResults(results)
            }
        }

        refreshIfNeeded()
        MediaServiceManager.instance().warmUpPlaybackIfExpired()
    }

    private fun refreshIfNeeded() {
        if (view == null || !isHomeSection() || mLastUpdateTimeMs == -1L ||
            System.currentTimeMillis() - mLastUpdateTimeMs < 3 * 60 * 60 * 1_000
        ) {
            return
        }

        Utils.testUrl("https://www.youtube.com") { refresh(false) }
    }

    private fun saveSelectedItems() {
        // The results of a search aren't the section's cards: one of them can be far down its feed, which the next visit would load
        // page after page to select it (see VideoGridFragment.restorePosition). The card selected before them is the section's.
        val video = if (isSearchShown()) mSearchVideo else mCurrentVideo

        // Fix position reset when jumping between sections
        if (video != null && video.getPositionInsideGroup() == 0 && (System.currentTimeMillis() - video.timestamp) < 10_000) {
            return
        }

        if ((isSubscriptionsSection() && getGeneralData().isRememberSubscriptionsPositionEnabled()) ||
            (isPinnedSection() && getGeneralData().isRememberPinnedPositionEnabled())
        ) {
            getGeneralData().setSelectedItem(mCurrentSection!!.id, video)
        }
    }

    private fun restoreSelectedItems() {
        if (view == null) {
            return
        }

        if ((isSubscriptionsSection() && getGeneralData().isRememberSubscriptionsPositionEnabled()) ||
            (isPinnedSection() && getGeneralData().isRememberPinnedPositionEnabled())
        ) {
            val selected = getGeneralData().getSelectedItem(mCurrentSection!!.id) ?: return
            view!!.selectSectionItem(selected)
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
        val uploadsType = if (getMainUIData().isUploadsOldLookEnabled()) BrowseSection.TYPE_GRID else BrowseSection.TYPE_MULTI_GRID

        mSectionsMapping[MediaGroup.TYPE_HOME] =
            BrowseSection(MediaGroup.TYPE_HOME, context!!.getString(R.string.header_home), BrowseSection.TYPE_ROW, R.drawable.icon_home, false)
        mSectionsMapping[MediaGroup.TYPE_SHORTS] =
            BrowseSection(MediaGroup.TYPE_SHORTS, context!!.getString(R.string.header_shorts), BrowseSection.TYPE_SHORTS_GRID, R.drawable.icon_shorts)
        mSectionsMapping[MediaGroup.TYPE_KIDS_HOME] =
            BrowseSection(MediaGroup.TYPE_KIDS_HOME, context!!.getString(R.string.header_kids_home), BrowseSection.TYPE_ROW, R.drawable.icon_kids_home)
        mSectionsMapping[MediaGroup.TYPE_SPORTS] =
            BrowseSection(MediaGroup.TYPE_SPORTS, context!!.getString(R.string.header_sports), BrowseSection.TYPE_ROW, R.drawable.icon_sports)
        mSectionsMapping[MediaGroup.TYPE_LIVE] =
            BrowseSection(MediaGroup.TYPE_LIVE, context!!.getString(R.string.badge_live), BrowseSection.TYPE_ROW, R.drawable.icon_live)
        mSectionsMapping[MediaGroup.TYPE_MY_VIDEOS] =
            BrowseSection(MediaGroup.TYPE_MY_VIDEOS, context!!.getString(R.string.my_videos), getKindType(MediaGroup.TYPE_MY_VIDEOS), R.drawable.icon_playlist)
        mSectionsMapping[MediaGroup.TYPE_GAMING] =
            BrowseSection(MediaGroup.TYPE_GAMING, context!!.getString(R.string.header_gaming), BrowseSection.TYPE_ROW, R.drawable.icon_gaming)
        if (!Helpers.equalsAny(country, "RU", "BY")) {
            mSectionsMapping[MediaGroup.TYPE_NEWS] =
                BrowseSection(MediaGroup.TYPE_NEWS, context!!.getString(R.string.header_news), BrowseSection.TYPE_ROW, R.drawable.icon_news)
        }
        mSectionsMapping[MediaGroup.TYPE_MUSIC] =
            BrowseSection(MediaGroup.TYPE_MUSIC, context!!.getString(R.string.header_music), BrowseSection.TYPE_ROW, R.drawable.icon_music)
        mSectionsMapping[MediaGroup.TYPE_CHANNEL_UPLOADS] =
            BrowseSection(MediaGroup.TYPE_CHANNEL_UPLOADS, context!!.getString(R.string.header_channels), uploadsType, R.drawable.icon_channels, false)
        mSectionsMapping[MediaGroup.TYPE_SUBSCRIPTIONS] =
            BrowseSection(MediaGroup.TYPE_SUBSCRIPTIONS, context!!.getString(R.string.header_subscriptions), BrowseSection.TYPE_GRID, R.drawable.icon_subscriptions, false)
        mSectionsMapping[MediaGroup.TYPE_HISTORY] =
            BrowseSection(MediaGroup.TYPE_HISTORY, context!!.getString(R.string.header_history), getKindType(MediaGroup.TYPE_HISTORY), R.drawable.icon_history, true)
        mSectionsMapping[MediaGroup.TYPE_WATCH_LATER] =
            BrowseSection(MediaGroup.TYPE_WATCH_LATER, context!!.getString(R.string.watch_later), getKindType(MediaGroup.TYPE_WATCH_LATER), R.drawable.icon_watch_later, true)
        mSectionsMapping[MediaGroup.TYPE_BLOCKED_CHANNELS] =
            BrowseSection(MediaGroup.TYPE_BLOCKED_CHANNELS, context!!.getString(R.string.header_blocked_channels), BrowseSection.TYPE_GRID, R.drawable.icon_blocked_channels, false)
        val blockedAiChannels =
            BrowseSection(MediaGroup.TYPE_BLOCKED_AI_CHANNELS, context!!.getString(R.string.header_blocked_ai_channels), BrowseSection.TYPE_GRID, R.drawable.icon_blocked_channels, false)
        // Easily taken for the whole AiSList
        blockedAiChannels.setMessage(context!!.getString(R.string.blocked_ai_channels_message))
        mSectionsMapping[MediaGroup.TYPE_BLOCKED_AI_CHANNELS] = blockedAiChannels
        mSectionsMapping[MediaGroup.TYPE_HIDDEN_VIDEOS] =
            BrowseSection(MediaGroup.TYPE_HIDDEN_VIDEOS, context!!.getString(R.string.unhide), BrowseSection.TYPE_ROW, R.drawable.icon_unhide, false)
        mSectionsMapping[MediaGroup.TYPE_USER_PLAYLISTS] =
            BrowseSection(MediaGroup.TYPE_USER_PLAYLISTS, context!!.getString(R.string.header_playlists), BrowseSection.TYPE_ROW, R.drawable.icon_playlist, false)
        mSectionsMapping[MediaGroup.TYPE_NOTIFICATIONS] =
            BrowseSection(MediaGroup.TYPE_NOTIFICATIONS, context!!.getString(R.string.header_notifications), BrowseSection.TYPE_GRID, R.drawable.icon_notification, false)
        mSectionsMapping[MediaGroup.TYPE_PLAYBACK_QUEUE] =
            BrowseSection(MediaGroup.TYPE_PLAYBACK_QUEUE, context!!.getString(R.string.playback_queue_category_title), BrowseSection.TYPE_GRID, R.drawable.icon_queue, false)

        if (getSidebarService().isSettingsSectionEnabled()) {
            mSectionsMapping[MediaGroup.TYPE_SETTINGS] =
                BrowseSection(MediaGroup.TYPE_SETTINGS, context!!.getString(R.string.header_settings), BrowseSection.TYPE_SETTINGS_GRID, R.drawable.icon_settings)
        }
    }

    private fun initRowAndGridMapping() {
        mRowMapping[MediaGroup.TYPE_HOME] = createHomeObserve()
        mRowMapping[MediaGroup.TYPE_KIDS_HOME] = getContentService().getKidsHomeObserve()
        mRowMapping[MediaGroup.TYPE_SPORTS] = getContentService().getSportsObserve()
        mRowMapping[MediaGroup.TYPE_LIVE] = getContentService().getLiveObserve()
        mRowMapping[MediaGroup.TYPE_NEWS] = getContentService().getNewsObserve()
        mRowMapping[MediaGroup.TYPE_MUSIC] = getContentService().getMusicObserve()
        mRowMapping[MediaGroup.TYPE_GAMING] = getContentService().getGamingObserve()
        mRowMapping[MediaGroup.TYPE_USER_PLAYLISTS] = getContentService().getPlaylistRowsObserve()
        // Not shown as rows, they're grids of one kind (see getKindType): their videos and shorts together for the content of the section
        // (see getSectionContentObserve)
        mRowMapping[MediaGroup.TYPE_MY_VIDEOS] = getContentService().getMyVideosObserve()
        mRowMapping[MediaGroup.TYPE_HISTORY] = getContentService().getHistoryRowsObserve()

        mGridMapping[MediaGroup.TYPE_SHORTS] = getContentService().getShortsObserve()
        mGridMapping[MediaGroup.TYPE_SUBSCRIPTIONS] = getContentService().getSubscriptionsObserve()
        // Their videos, or their shorts (see getGridObservable)
        mGridMapping[MediaGroup.TYPE_HISTORY] = getContentService().getHistoryVideosObserve()
        mGridMapping[MediaGroup.TYPE_MY_VIDEOS] = getContentService().getMyVideosGridObserve()
        mGridMapping[MediaGroup.TYPE_WATCH_LATER] = PlaylistOrderKeeper.beforeLoad(
            context, WatchLaterManager.WATCH_LATER_PLAYLIST_ID, getContentService().getWatchLaterObserve()
        )
        mGridMapping[MediaGroup.TYPE_CHANNEL_UPLOADS] = getContentService().getSubscribedChannelsByNewContentObserve()
        mGridMapping[MediaGroup.TYPE_NOTIFICATIONS] = getNotificationsService().getNotificationItemsObserve()
    }

    /**
     * YouTube's rows of Home and the rows added to it, in the order of HomeRowsData. Read at each load.
     * As YouTube sends them while that's YouTube's order and nothing is added.
     */
    private fun createHomeObserve(): Observable<List<MediaGroup>> {
        val youTubeRows = getContentService().getHomeObserve()
        val homeRowsData = HomeRowsData.instance(context)

        return Observable.defer {
            if (homeRowsData.isDefault) {
                return@defer youTubeRows
            }

            HomeRowOrderer.order(
                homeRowsData.getHiddenKinds(), homeRowsData.getRows(), youTubeRows
            ) { row -> createAddedHomeRowObserve(row).doOnNext { group -> mAddedHomeRows[group] = row } }
        }
    }

    private fun createAddedHomeRowObserve(row: Row): Observable<MediaGroup> {
        if (row.type == Row.TYPE_SUBSCRIPTIONS) {
            return getContentService().getSubscriptionsObserve()
        }

        // The uploads of its channels, as the grid of the group in the sidebar. Nothing when the group's gone.
        if (row.type == Row.TYPE_CHANNEL_GROUP) {
            return getContentService().getChannelFeedObserve(
                *ChannelGroupServiceWrapper.instance(context)!!.findChannelIdsForGroup(row.channelGroupId)!!
            )
        }

        // Its uploads, as the grid of the channel
        val channel = Video()
        channel.channelId = row.channelId
        channel.title = row.title

        return getContentService().getGroupObserve(SimpleMediaItem.from(channel))
    }

    private fun initPinnedSections() {
        mSections.clear()

        val pinnedItems = getSidebarService().getPinnedItems()

        for (item in pinnedItems) {
            if (item != null) {
                if (item.sectionId == -1) { // pinned channel or playlist
                    val section = createPinnedSection(item)
                    mSections.add(section)
                } else {
                    val section = mSectionsMapping[item.sectionId]

                    if (section != null) {
                        mSections.add(section)
                    }
                }
            }
        }

        // Child mode: Channels, then Subscriptions first. Settings is last (see SidebarService.keepSettingsLast).
        if (getGeneralData().isChildModeEnabled) {
            moveSection(MediaGroup.TYPE_SUBSCRIPTIONS)
            moveSection(MediaGroup.TYPE_CHANNEL_UPLOADS)
        }
    }

    /**
     * To the top of the sidebar, when it's shown
     */
    private fun moveSection(sectionId: Int) {
        val section = Helpers.findFirst(mSections) { item -> item.id == sectionId }

        if (section != null) {
            mSections.remove(section)
            mSections.add(0, section)
        }
    }

    private fun initPinnedCallbacks() {
        val pinnedItems = getSidebarService().getPinnedItems()

        for (item in pinnedItems) {
            if (item != null && item.sectionId == -1) {
                createPinnedMapping(item)
            }
        }
    }

    private fun initSettingsGridMapping() {
        mSettingsGridMapping[MediaGroup.TYPE_SETTINGS] = Callable { mDataSourcePresenter.getSettingItems(context!!) }
    }

    private fun initLocalGridMapping() {
        mLocalGridMappings[MediaGroup.TYPE_PLAYBACK_QUEUE] = Callable { Playlist.instance().getAllReversed() }
        mLocalGridMappings[MediaGroup.TYPE_BLOCKED_CHANNELS] = Callable { getBlockedChannels() }
        mLocalGridMappings[MediaGroup.TYPE_BLOCKED_AI_CHANNELS] = Callable { AiSListManager.instance(context).getBlockedChannels() }
    }

    /**
     * A channel's card each, round, with the avatar once it's found. One blocked by its name alone has no id to open: it opens a search
     * for the name, and says when no channel or several have that name now (see BlockedChannelResolver).
     */
    private fun getBlockedChannels(): List<Video> {
        val blockedChannelData = BlockedChannelData.instance(context)
        val videos: MutableList<Video> = ArrayList()

        for (entry in blockedChannelData.getChannelIdsWithNames()) {
            val video = Video()
            video.itemType = MediaItem.TYPE_CHANNEL
            applyBlockedChannel(video, entry.first, entry.second)
            videos.add(video)
        }

        mBlockedChannels = videos
        // The ones without an id or an avatar yet: the cards are filled in once they're found
        BlockedChannelResolver.instance(context).onSectionShown()

        return videos
    }

    private fun applyBlockedChannel(video: Video, channelId: String?, channelName: String?) {
        val resolver = BlockedChannelResolver.instance(context)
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
        BlockedChannelResolver.STATUS_NOT_FOUND -> context!!.getString(R.string.blocked_channel_not_found)
        BlockedChannelResolver.STATUS_SEVERAL -> context!!.getString(R.string.blocked_channel_several)
        else -> null
    }

    /**
     * Ids, avatars or statuses found for the blocked channels: filled into the cards shown, in place (the focus stays on its card).
     * The section is loaded again when the list changed meanwhile.
     */
    private fun onBlockedChannelsFound() {
        val shown = mBlockedChannels

        if (view == null || context == null || shown == null || mCurrentSection == null ||
            mCurrentSection!!.id != MediaGroup.TYPE_BLOCKED_CHANNELS
        ) {
            return
        }

        val channels = BlockedChannelData.instance(context).getChannelIdsWithNames()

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
        view!!.removeAllSections()

        var bootSectionId = getSidebarService().getBootSectionId()

        // Empty Home on first run fix. Switch to something non-empty.
        if (!getSignInService().isSigned() && VideoStateService.instance(context)!!.isEmpty()) {
            bootSectionId = MediaGroup.TYPE_MUSIC
        }

        var index = 0

        for (section in mErrorSections) {
            view!!.addSection(index++, section)
        }

        // The top of the sidebar, past the error sections: First section, or the boot section isn't in the sidebar
        mBootSectionIndex = index

        for (section in mSections) { // contains sections and pinned items!
            if (section.id == MediaGroup.TYPE_SETTINGS) {
                section.setEnabled(true)
            }

            if (section.isEnabled()) {
                if (section.id == bootSectionId) {
                    mBootSectionIndex = index
                }
                view!!.addSection(index++, section)
            } else {
                view!!.removeSection(section!!)
            }
        }

        // Refresh and restore last focus
        val selectedSectionIndex = findSectionIndex(mCurrentSection?.id ?: -1)
        view!!.selectSection(if (selectedSectionIndex != -1) selectedSectionIndex else mBootSectionIndex, false)
    }

    private fun initPinnedData() {
        initPinnedSections()
        initPinnedCallbacks()
        initPasswordSection()
    }

    private fun sortSections() {
        // NOTE: Comparator.comparingInt API >= 24
        mSections.sortWith { o1, o2 ->
            getSidebarService().getSectionIndex(o1.id) - getSidebarService().getSectionIndex(o2.id)
        }
    }

    fun updateChannelSorting() {
        val sortingType = getMainUIData().getChannelCategorySorting()

        when (sortingType) {
            MainUIData.CHANNEL_SORTING_DEFAULT ->
                mGridMapping[MediaGroup.TYPE_CHANNEL_UPLOADS] = getContentService().getSubscribedChannelsObserve()
            MainUIData.CHANNEL_SORTING_NAME2, MainUIData.CHANNEL_SORTING_NAME ->
                mGridMapping[MediaGroup.TYPE_CHANNEL_UPLOADS] = getContentService().getSubscribedChannelsByNameObserve()
            MainUIData.CHANNEL_SORTING_NEW_CONTENT ->
                mGridMapping[MediaGroup.TYPE_CHANNEL_UPLOADS] = getContentService().getSubscribedChannelsByNewContentObserve()
            MainUIData.CHANNEL_SORTING_LAST_VIEWED ->
                mGridMapping[MediaGroup.TYPE_CHANNEL_UPLOADS] = getContentService().getSubscribedChannelsByLastViewedObserve()
        }
    }

    /**
     * The Playlists section as a grid or as rows, by title or as YouTube gives it, the latest edited first (Sort options)
     */
    fun updatePlaylistsStyle() {
        val playlistsStyle = getMainUIData().getPlaylistsStyle()
        val byTitle = getMainUIData().getPlaylistsSorting() == MainUIData.PLAYLISTS_SORTING_NAME

        when (playlistsStyle) {
            MainUIData.PLAYLISTS_STYLE_GRID -> {
                mRowMapping.remove(MediaGroup.TYPE_USER_PLAYLISTS)
                mGridMapping[MediaGroup.TYPE_USER_PLAYLISTS] =
                    if (byTitle) getContentService().getPlaylistsObserve() else getContentService().getPlaylistsByLastEditedObserve()
                updateCategoryType(MediaGroup.TYPE_USER_PLAYLISTS, BrowseSection.TYPE_GRID)
            }
            MainUIData.PLAYLISTS_STYLE_ROWS -> {
                mGridMapping.remove(MediaGroup.TYPE_USER_PLAYLISTS)
                mRowMapping[MediaGroup.TYPE_USER_PLAYLISTS] =
                    if (byTitle) getContentService().getPlaylistRowsObserve() else getContentService().getPlaylistRowsByLastEditedObserve()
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
            val section = mSectionsMapping[sectionId]
            val kindType = getKindType(sectionId)
            val isChanged = section != null && section.getType() != kindType
            updateCategoryType(sectionId, kindType)

            if (isChanged && view != null && isSection(sectionId)) {
                // The one shown too, whichever list it's from (see findSectionById)
                mCurrentSection!!.setType(kindType)
                view!!.recreateSection(mCurrentSection!!)
            }
        }

        if (view != null) {
            view!!.updateKindToggle()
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
        MediaGroup.TYPE_MY_VIDEOS -> !MediaServiceData.instance().isContentHidden(MediaServiceData.CONTENT_SHORTS_MY_VIDEOS)
        else -> false
    }

    /**
     * The section shows its shorts, not its videos (see hasKindToggle). Videos at first, each section's kind kept while the app runs.
     */
    fun isShortsShown(sectionId: Int): Boolean = hasKindToggle(sectionId) && mShortsSections.contains(sectionId)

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

        if (!mShortsSections.remove(sectionId)) {
            mShortsSections.add(sectionId)
        }

        updateCategoryType(sectionId, getKindType(sectionId))
        // The one the view shows too, whichever list it's from (see findSectionById)
        section.setType(getKindType(sectionId))
        // Made again with the grid of the kind, which loads it (see onSectionFocused)
        view!!.recreateSection(section)
        view!!.updateKindToggle()
    }

    /**
     * The grid of the kind the section shows (see isShortsShown): the shorts as the Shorts section's grid shows them
     */
    private fun getKindType(sectionId: Int): Int =
        if (isShortsShown(sectionId)) BrowseSection.TYPE_SHORTS_GRID else BrowseSection.TYPE_GRID

    /**
     * The grid of the section, of the kind it shows for the ones with the Videos/Shorts toggle (see isShortsShown)
     */
    @Nullable
    private fun getGridObservable(sectionId: Int): Observable<MediaGroup>? {
        val isShorts = isShortsShown(sectionId)

        return when (sectionId) {
            MediaGroup.TYPE_HISTORY ->
                if (isShorts) getContentService().getHistoryShortsObserve() else getContentService().getHistoryVideosObserve()
            MediaGroup.TYPE_MY_VIDEOS ->
                if (isShorts) getContentService().getMyShortsObserve() else getContentService().getMyVideosGridObserve()
            MediaGroup.TYPE_WATCH_LATER ->
                PlaylistOrderKeeper.beforeLoad(
                    context, WatchLaterManager.WATCH_LATER_PLAYLIST_ID,
                    if (isShorts) getContentService().getWatchLaterShortsObserve() else getContentService().getWatchLaterVideosObserve()
                )
            else -> mGridMapping[sectionId]
        }
    }

    /**
     * Not the Shorts quick toggle's: History isn't one of its sections (see QuickTogglePresenter)
     */
    private fun isShortsHistoryHidden(): Boolean =
        MediaServiceData.instance().isContentHiddenInSettings(MediaServiceData.CONTENT_SHORTS_HISTORY_ROW)

    private fun updateCategoryType(categoryId: Int, categoryType: Int) {
        if (categoryType == -1 || categoryId == -1) {
            return
        }

        val section = mSectionsMapping[categoryId]

        if (section != null) {
            section.setType(categoryType)
        }

        for (category in mSections) {
            if (category.id == categoryId) {
                category.setType(categoryType)
                break
            }
        }
    }

    override fun onViewDestroyed() {
        super.onViewDestroyed()
        disposeActions()
        RxHelper.disposeActions(mSearchAction)
        saveSelectedItems()
    }

    override fun onVideoItemSelected(item: Video) {
        if (view == null) {
            return
        }

        if (belongsToChannelUploadsMultiGrid(item)) {
            if (getMainUIData().isUploadsAutoLoadEnabled) {
                updateChannelUploadsMultiGrid(item)
            } else {
                updateChannelUploadsMultiGrid(null) // clear
            }
        }

        mCurrentVideo = item
    }

    override fun onVideoItemClicked(item: Video) {
        if (context == null) {
            return
        }

        // Check that channels new look enabled and we're on the first column
        if (belongsToChannelUploadsMultiGrid(item)) {
            if (getMainUIData().isUploadsAutoLoadEnabled) {
                VideoActionPresenter.instance(context).apply(item)
            } else {
                updateChannelUploadsMultiGrid(item)
            }
        } else {
            VideoActionPresenter.instance(context).apply(item)
        }
    }

    override fun onVideoItemLongClicked(item: Video) {
        if (context == null) {
            return
        }

        if (belongsToChannelUploads(item)) { // We need to be sure we exactly on Channels section
            ChannelUploadsMenuPresenter.instance(context!!).showMenu(item) { videoItem, action ->
                if (action == VideoMenuCallback.ACTION_UNSUBSCRIBE) { // works with any uploads section look
                    // The card of the channel unsubscribed from: another one's when it was picked among a collaboration's channels
                    removeItem(videoItem)
                }
            }
        } else {
            VideoMenuPresenter.instance(context!!).showMenu(item) { videoItem, action ->
                if (action == VideoMenuCallback.ACTION_REMOVE || action == VideoMenuCallback.ACTION_HIDE ||
                    action == VideoMenuCallback.ACTION_REMOVE_FROM_PLAYLIST ||
                    (action == VideoMenuCallback.ACTION_REMOVE_FROM_QUEUE && isPlaybackQueueSection())
                ) {
                    removeItem(videoItem)

                    // Out of Watch later: a search finds it no more (see readPlaylist)
                    if (action == VideoMenuCallback.ACTION_REMOVE_FROM_PLAYLIST && isWatchLaterSection() && mPlaylistVideos != null) {
                        mPlaylistVideos!!.remove(videoItem.videoId)
                    }
                } else if (action == VideoMenuCallback.ACTION_UNSUBSCRIBE && isMultiGridChannelUploadsSection()) {
                    removeItem(mCurrentVideo!!)
                    VideoMenuPresenter.instance(context!!).closeDialog()
                } else if (action == VideoMenuCallback.ACTION_UNSUBSCRIBE && isSubscriptionsSection()) {
                    removeItemAuthor(videoItem)
                    VideoMenuPresenter.instance(context!!).closeDialog()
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

        val group = item.getGroup()

        continueGroup(group)
    }

    override fun onScrollNearEnd(item: Video) {
        // The results of a search of the section come as it's read (see readSection), not from next pages of their own
        if (isSearchShown()) {
            return
        }

        continueGroup(item.getGroup(), false)
    }

    override fun onSectionFocused(sectionId: Int) {
        saveSelectedItems() // save previous state
        mCurrentSection = findSectionById(sectionId)
        mCurrentVideo = null // fast scroll through the sections (fix empty selected item)

        if (view != null) {
            view!!.updateKindToggle()
        }

        updateCurrentSection()
        restoreSelectedItems() // Don't place anywhere else
    }

    override fun onSectionLongPressed(sectionId: Int) {
        SectionMenuPresenter.instance(context!!).showMenu(findSectionById(sectionId))
    }

    override fun hasPendingActions(): Boolean = RxHelper.isAnyActionRunning(mActions)

    fun isItemPinned(item: Video): Boolean {
        val items = getSidebarService().getPinnedItems()

        return items.contains(item)
    }

    fun moveSectionUp(section: BrowseSection?) {
        mCurrentSection = section // move current focus
        getSidebarService().moveSectionUp(section!!.id)
        updateSections()
    }

    fun moveSectionDown(section: BrowseSection?) {
        mCurrentSection = section // move current focus
        getSidebarService().moveSectionDown(section!!.id)
        updateSections()
    }

    fun sortSectionsByDefault() {
        getSidebarService().sortSectionsByDefault()
        updateSections()
    }

    /**
     * @param items pinned items of the sidebar (see SidebarService.getPinnedItems), the others come after them
     */
    fun setSectionsOrder(items: List<Video>) {
        getSidebarService().setPinnedItemsOrder(items)
        // Once the moves stop: told at each one, with the key held down too (see ReorderListPreferenceDialogFragment)
        Utils.postDelayed(mUpdateSections, 500)
    }

    fun renameSection(section: BrowseSection) {
        mCurrentSection = section // move current focus
        getSidebarService().renameSection(section.id, section.getTitle()!!)
        updateSections()
    }

    fun renameSection(section: Video) {
        getSidebarService().renameSection(section.getId(), section.getTitle()!!)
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
            enableSection(MediaGroup.TYPE_BLOCKED_AI_CHANNELS, false)
        }
    }

    fun enableSection(sectionId: Int, enable: Boolean) {
        getSidebarService().enableSection(sectionId, enable)

        if (!enable && mCurrentSection != null && mCurrentSection!!.id == sectionId) {
            mCurrentSection = findNearestSection(sectionId)
        }

        updateSections()
    }

    /**
     * Saved also without the Browse screen (e.g. pinned from Search opened by a link or the voice search): the sidebar is made from
     * the saved items when it opens (see initPinnedSections)
     */
    fun pinItem(item: Video) {
        val idx = getSidebarService().addPinnedItem(item)

        createPinnedMapping(item)

        val newSection = createPinnedSection(item)
        if (!mSections.contains(newSection)) {
            // Past the end when stored items aren't shown (e.g. a section that isn't there anymore)
            if (idx != -1 && idx <= mSections.size) {
                mSections.add(idx, newSection)
            } else {
                mSections.add(newSection)
            }
        }

        if (view != null) {
            // The error sections are shown first (see refreshSections)
            view!!.addSection(if (idx != -1) idx + mErrorSections.size else -1, newSection)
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
        Helpers.removeIf(mErrorSections) { section -> section.id == newSection.id }
        mErrorSections.add(newSection)
        view!!.addSection(0, newSection)

        return true
    }

    private fun appendToSections(title: String, resId: Int, data: ErrorFragmentData) {
        val id = title.hashCode()
        Helpers.removeIf(mSections) { section -> section.id == id }
        mSections.add(BrowseSection(id, title, BrowseSection.TYPE_ERROR, resId, false, data))
    }

    fun unpinItem(item: Video) {
        getSidebarService().removePinnedItem(item)
        getGeneralData().removeSelectedItem(item.getId())

        var section: BrowseSection? = null

        for (cat in mSections) {
            if (cat.id == item.getId()) {
                section = cat
                break
            }
        }

        mGridMapping.remove(item.getId())

        if (view != null) {
            view!!.removeSection(section!!)
        }
    }

    fun refresh() {
        refresh(true)
    }

    /**
     * The channel of a card of the row of a channel added to Home, which the card doesn't name (see HomeRowsData)
     */
    @Nullable
    fun findAddedHomeRowChannelId(video: Video?): String? {
        val group = video?.getGroup()

        return if (group != null) mAddedHomeRowChannelIds[group] else null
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
            view!!.focusOnContent()
        }
    }

    /**
     * The section shown can be searched (see searchSection)
     */
    fun canSearchSection(): Boolean = mCurrentSection != null && isSearchable(mCurrentSection!!.id)

    /**
     * The section can be searched when it's shown (see canSearchSection), whichever section is focused here: a view shows its section
     * before it's focused here (e.g. the search box of the modern skins, named after it at once). History, Subscriptions, Watch later
     * and My videos of the account signed in: signed out, History is the videos watched here that take its place, and the others have
     * none.
     */
    fun isSearchable(sectionId: Int): Boolean =
        (sectionId == MediaGroup.TYPE_HISTORY || sectionId == MediaGroup.TYPE_SUBSCRIPTIONS ||
            sectionId == MediaGroup.TYPE_WATCH_LATER || sectionId == MediaGroup.TYPE_MY_VIDEOS) && getSignInService().isSigned()

    /**
     * The query whose results take the place of the cards of the section shown, null while its cards are shown
     */
    @Nullable
    fun getSectionSearchQuery(): String? = mSearchQuery

    /**
     * The results of a search take the place of the section's cards
     */
    private fun isSearchShown(): Boolean =
        mSearchQuery != null && mSearchResults != null && isSection(mSearchResults!!.section.id)

    /**
     * Search inside the section shown, History (#187), Subscriptions, Watch later (#196) or My videos (#197): its videos whose title or
     * channel has each word of the query (see SectionSearch), in place of its cards, in its grid. Of the kind the section shows, its
     * videos or its shorts (see isShortsShown); Subscriptions' grid has both. The section is read a page at a time, the grid of the kind
     * it shows, and the ones found show as their pages come, the first of them in place of its cards; Watch later is read whole (see
     * readPlaylist). The section all read without one stays as it is and says so, as Search in playlist does (see
     * ChannelUploadsPresenter.onSearchSubmit). Back brings the section back (see onBack).
     */
    fun searchSection(@Nullable query: String?) {
        val queryWords = PlaylistSearch.getQueryWords(query)

        if (view == null || !canSearchSection() || queryWords.isEmpty()) {
            return
        }

        RxHelper.disposeActions(mSearchAction)

        val results = SectionResults(mCurrentSection!!, query!!.trim(), queryWords)
        mSearchResults = results
        mIsSearchPaused = false
        view!!.showProgressBar(true)

        if (results.isPlaylist) {
            readPlaylist(results)
            return
        }

        // Of the kind shown: the other kind loads the section again, which starts the reading again (see resetSectionSearch)
        if (mSectionSearch == null || mSectionSearchId != mCurrentSection!!.id) {
            mSectionSearch = SectionSearch()
            mSectionSearchId = mCurrentSection!!.id
        }

        // The pages read before at once, then the rest of the section
        showSectionResults(results, mSectionSearch!!.find(queryWords, 0))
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

        val read = mPlaylistVideos
        val playlist: Observable<PlaylistSearch.Videos> = if (read != null) {
            Observable.just(read)
        } else {
            getContentService().getPlaylistVideosObserve(WatchLaterManager.WATCH_LATER_PLAYLIST_ID)
                .observeOn(Schedulers.computation())
                .map { group -> PlaylistSearch.Videos(group, results.section.getTitle()) }
                .observeOn(AndroidSchedulers.mainThread())
                // Not after the section is loaded again: that disposes the search first (see resetSectionSearch)
                .doOnNext { videos -> mPlaylistVideos = videos }
        }

        mSearchAction = playlist
            .concatMap { videos ->
                val found = videos.find(results.queryWords)
                val group: Observable<MediaGroup> = Observable.just(PlaylistSearch.toMediaGroup(found, MediaGroup.TYPE_WATCH_LATER))

                HiddenVideoResolver.resolveGroup(
                    context, VideoCategoryManager.instance(context).resolveGroup(group)!!, results.section
                ).map { found }
            }
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe(
                { found ->
                    showSectionResults(results, found)

                    if (view != null) {
                        view!!.showProgressBar(false)
                    }

                    if (!results.isShown) {
                        MessageHelpers.showMessage(context, R.string.nothing_found)
                    }
                },
                { error ->
                    Log.e(TAG, String.format("searchSection error: %s", error.message))

                    if (view != null) {
                        view!!.showProgressBar(false)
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
        val sectionSearch = mSectionSearch

        if (sectionSearch == null || view == null) {
            return
        }

        if (sectionSearch.isComplete()) {
            view!!.showProgressBar(false)

            if (!results.isShown) {
                MessageHelpers.showMessage(context, R.string.nothing_found)
            }

            return
        }

        // The grid the section shows: of its kind (e.g. the shorts of History), each next page too (see getGridObservable)
        val lastPage = sectionSearch.getLastPage()
        val page: Observable<MediaGroup>? = if (lastPage != null) {
            getContentService().continueGroupObserve(lastPage)
        } else {
            getGridObservable(results.section.id)
        }

        // As the section's pages are (see updateVideoGrid): what hides some of their videos is known before they're matched
        mSearchAction = HiddenVideoResolver.resolveGroup(
            context, VideoCategoryManager.instance(context).resolveGroup(page)!!, results.section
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
                        view!!.showProgressBar(false)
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

        val videoCount = results.videos.getSize()

        for (video in found) {
            if (results.isOfKind(video)) {
                results.videos.add(video)
            }
        }

        // Left out when hidden (see VideoGroup.add), as on the section's cards
        if (results.videos.getSize() == videoCount) {
            return
        }

        if (!results.isShown) {
            if (mSearchQuery == null) {
                mSearchVideo = mCurrentVideo
            }

            mSearchQuery = results.query
            results.isShown = true
            // The section's loads and next pages: their cards would go among the results
            disposeActions()
            view!!.showProgressBar(false)

            val clear = VideoGroup.from(results.section)
            clear.setAction(VideoGroup.ACTION_REPLACE)
            view!!.updateSection(clear)
        }

        // The same group each time: only the videos not shown yet are added (see VideoGroupObjectAdapter)
        view!!.updateSection(results.videos)
        mBrowseProcessor.process(results.videos)

        if (videoCount == 0) {
            view!!.setSectionSearchQuery(results.query)
            view!!.focusOnContent()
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
        if (mSearchQuery == null) {
            // A search still running ends with the screen or the section
            if (RxHelper.isAnyActionRunning(mSearchAction)) {
                RxHelper.disposeActions(mSearchAction)

                if (view != null) {
                    view!!.showProgressBar(false)
                }
            }

            return false
        }

        val selected = mSearchVideo

        // Loaded again: a result watched meanwhile is on top now
        refresh(true)

        if (view != null) {
            view!!.selectSectionItem(selected!!)
        }

        return true
    }

    private fun resetSectionSearch() {
        RxHelper.disposeActions(mSearchAction)
        val isShown = mSearchQuery != null
        mSearchQuery = null
        mSearchVideo = null
        // The section loaded again can have more videos on top: the next search reads it again
        mSectionSearch = null
        mSectionSearchId = -1
        mPlaylistVideos = null
        mSearchResults = null
        mIsSearchPaused = false

        if (isShown && view != null) {
            view!!.setSectionSearchQuery(null)
        }
    }

    private fun updateRefreshTime() {
        mLastUpdateTimeMs = System.currentTimeMillis()
    }

    private fun updateCurrentSection() {
        disposeActions()
        // The section loaded again (shown again, refreshed, another account): the section, not the results of a search of it
        resetSectionSearch()

        val section = mCurrentSection
        if (view == null || section == null) {
            return
        }

        Log.d(TAG, String.format("Update section %s", section.getTitle()))
        updateSection(section)
    }

    private fun updateSection(section: BrowseSection) {
        mIsChannelContent = false

        when (section.getType()) {
            BrowseSection.TYPE_GRID, BrowseSection.TYPE_SHORTS_GRID -> {
                if (mGridMapping.containsKey(section.id)) {
                    val group = getGridObservable(section.id)
                    updateVideoGrid(section, group, section.isAuthOnly())
                } else if (mLocalGridMappings.containsKey(section.id)) {
                    val localVideos = mLocalGridMappings[section.id]
                    updateLocalGrid(section, localVideos)
                }
            }
            BrowseSection.TYPE_ROW -> {
                if (section.id == MediaGroup.TYPE_HIDDEN_VIDEOS) {
                    updateHiddenVideoRows(section)
                    return
                }

                val groups = mRowMapping[section.id]
                updateVideoRows(section, groups, section.isAuthOnly())
            }
            BrowseSection.TYPE_SETTINGS_GRID -> {
                val items = mSettingsGridMapping[section.id]
                updateSettingsGrid(section, items)
            }
            BrowseSection.TYPE_MULTI_GRID -> {
                val group2 = mGridMapping[section.id]
                updateVideoGrid(section, group2, 0, section.isAuthOnly())
            }
            BrowseSection.TYPE_ERROR -> {
                view!!.showProgressBar(false)
            }
        }

        updateRefreshTime()
    }

    private fun updateSettingsGrid(section: BrowseSection, items: Callable<List<SettingsItem>>?) {
        view!!.updateSection(SettingsGroup.from(Helpers.get(items), section))
        view!!.showProgressBar(false)
    }

    private fun updateLocalGrid(section: BrowseSection, items: Callable<List<Video>>?) {
        val videoGroup = VideoGroup.from(Helpers.get(items)!!, section)
        videoGroup.setAction(VideoGroup.ACTION_REPLACE)
        videoGroup.setId(videoGroup.hashCode())
        videoGroup.setTitle(section.getTitle())
        view!!.updateSection(videoGroup)
        view!!.showProgressBar(false)
    }

    /**
     * A row per section the videos were hidden from (see HiddenVideosData.sortForRows), the newest hidden first. Kept on the device:
     * signed out too, and nothing to load or continue.
     */
    private fun updateHiddenVideoRows(section: BrowseSection) {
        val clear = VideoGroup.from(section)
        clear.setAction(VideoGroup.ACTION_REPLACE)
        view!!.updateSection(clear)

        val hiddenSections = HiddenVideosData.sortForRows(
            HiddenVideosData.instance(context).getSections(),
            getSidebarService().getDefaultSections().values
        )

        for (hidden in hiddenSections) {
            // A list of its own: the row's cards are removed from it (see VideoGroup.remove)
            val row = VideoGroup.from(ArrayList(hidden.videos), section, -1)
            row.setId(row.hashCode())
            row.setTitle(getHiddenVideosRowTitle(hidden))
            view!!.updateSection(row)
        }

        view!!.showProgressBar(false)
    }

    /**
     * The section's title of now: a pinned one (e.g. a channel) can be renamed, otherwise the one it had when a video was hidden there
     */
    private fun getHiddenVideosRowTitle(hidden: HiddenVideosData.Section): String? {
        when (hidden.sectionId) {
            SectionFilterData.SECTION_CHANNEL_GROUPS -> return context!!.getString(R.string.subscription_groups)
            MediaGroup.TYPE_SEARCH -> return context!!.getString(R.string.action_search)
            MediaGroup.TYPE_CHANNEL -> return context!!.getString(R.string.unhide_channel_pages)
            MediaGroup.TYPE_SUGGESTIONS -> return context!!.getString(R.string.suggestions)
        }

        for (defaultSection in getSidebarService().getDefaultSections().entries) {
            if (defaultSection.value == hidden.sectionId) {
                return context!!.getString(defaultSection.key)
            }
        }

        val pinned = findSectionById(hidden.sectionId)

        return if (pinned != null) pinned.getTitle() else hidden.title
    }

    private fun updateVideoRows(section: BrowseSection, groups: Observable<List<MediaGroup>>?, isAuthCheck: Boolean) {
        Log.d(TAG, "loadRowsHeader: Start loading section: " + section.getTitle())

        authCheck(isAuthCheck) { updateVideoRows(section, groups) }
    }

    private fun updateVideoGrid(section: BrowseSection, group: Observable<MediaGroup>?, isAuthCheck: Boolean) {
        updateVideoGrid(section, group, -1, isAuthCheck)
    }

    private fun updateVideoGrid(section: BrowseSection, group: Observable<MediaGroup>?, column: Int, isAuthCheck: Boolean) {
        Log.d(TAG, "loadMultiGridHeader: Start loading section: " + section.getTitle())

        authCheck(isAuthCheck) { updateVideoGrid(section, group, column) }
    }

    private fun updateVideoRows(section: BrowseSection, groups: Observable<List<MediaGroup>>?) {
        Log.d(TAG, "updateRowsHeader: Start loading section: " + section.getTitle())

        disposeActions()

        if (view == null) {
            Log.e(TAG, "Browse view has been unloaded from the memory. Low RAM?")
            getViewManager().startView(BrowseView::class.java)
            return
        }

        view!!.showProgressBar(true)

        val firstGroup = VideoGroup.from(section)
        firstGroup.setAction(VideoGroup.ACTION_REPLACE)
        view!!.updateSection(firstGroup)

        if (groups == null) {
            // No group. Maybe just clear.
            view!!.showProgressBar(false)
            return
        }

        // While it loads, not after: the first video's player can take longer than the section
        MediaServiceManager.instance().warmUpPlaybackOnLoad()

        // Not where Home is loaded: a load of its content elsewhere (e.g. the preview of KeywordFilterSettingsPresenter) runs alongside
        if (section.id == MediaGroup.TYPE_HOME) {
            mAddedHomeRows.clear()
            mAddedHomeRowChannelIds.clear()
        }

        val groupIndex = AtomicInteger(-1)
        // The top row (Recommended) mixes everything: the categories leave it its single video (see VideoGroup.hideCategoryRowIfNeeded)
        val isTopRowPending = AtomicBoolean(true)
        // The rows of this load share it: a video is kept by the first row that has it
        val duplicateFilter = if (DuplicatesData.instance(context).isSectionEnabled(section.id)) DuplicateFilter() else null

        val updateAction = HiddenVideoResolver.resolveGroups(
            context, VideoCategoryManager.instance(context).resolveGroups(groups)!!, section
        )
            // The rows that lost their videos to Hide content get the next ones before they're shown. Not the hidden ones: they're
            // kept as they are (see isHiddenRow).
            .concatMap { mediaGroups ->
                val rows = createRowGroups(section, mediaGroups, groupIndex, isTopRowPending, duplicateFilter)

                MediaServiceManager.instance().fillRowGroups(context, getShownRows(rows)) { group ->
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

                    view!!.showProgressBar(false)

                    for (videoGroup in videoGroups) {
                        // Hidden as a whole (see createRowGroups): kept by the view, to show when the filters change. Not
                        // continued.
                        if (isHiddenRow(videoGroup)) {
                            view!!.updateSection(videoGroup)
                            continue
                        }

                        view!!.updateSection(videoGroup)
                        mBrowseProcessor.process(videoGroup)
                        MediaServiceManager.instance().warmUpPlaybackIfNeeded(videoGroup)

                        continueGroupIfNeeded(videoGroup, false)
                    }
                },
                { error ->
                    Log.e(TAG, String.format("updateRowsHeader error: %s", error.message))
                    handleLoadError(error)
                },
                { handleLoadError(null) }
            )

        mActions.add(updateAction)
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
            val addedRow = mAddedHomeRows[mediaGroup]
            val videoGroup = VideoGroup.from(mediaGroup, section, groupIndex.get() + 1, duplicateFilter, addedRow)
            videoGroup.setTopRow(!mediaGroup.isEmpty() && isTopRowPending.getAndSet(false))
            // A row about a hidden topic, or that the categories left a single video
            videoGroup.hideCategoryRowIfNeeded()

            if (section.id == MediaGroup.TYPE_USER_PLAYLISTS && YouTubeMediaItemService.instance().isKeptOnDevice(mediaGroup)) {
                // Apart from one on YouTube of the same title: they're separate playlists
                videoGroup.setTitle(
                    String.format(
                        "%s %s %s", videoGroup.getTitle(), Video.TERTIARY_TEXT_DELIM,
                        context!!.getString(R.string.on_this_device)
                    )
                )
            }

            // Named after the channel, the subscription group, or Subscriptions
            if (addedRow != null) {
                val title = getAddedHomeRowTitle(addedRow)

                if (title != null) {
                    videoGroup.setTitle(title)
                }

                if (addedRow.type == Row.TYPE_CHANNEL) {
                    mAddedHomeRowChannelIds[videoGroup] = addedRow.channelId
                }
            }

            if (TextUtils.isEmpty(videoGroup.getTitle())) {
                videoGroup.setTitle(context!!.getString(R.string.suggestions))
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
        val mediaGroup = videoGroup.getMediaGroup()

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
            return context!!.getString(R.string.header_subscriptions)
        }

        if (row.type == Row.TYPE_CHANNEL_GROUP) {
            val group: ItemGroup? = ChannelGroupServiceWrapper.instance(context)!!.findChannelGroupById(row.channelGroupId)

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
            if (mediaItem != null && YouTubeMediaItemService.instance().isKeptOnDevice(mediaItem)) {
                video.secondTitle = context!!.getString(R.string.on_this_device)
            }
        }
    }

    private fun updateVideoGrid(section: BrowseSection, group: Observable<MediaGroup>?, column: Int) {
        disposeActions()

        if (view == null) {
            Log.e(TAG, "Browse view has been unloaded from the memory. Low RAM?")
            getViewManager().startView(BrowseView::class.java)
            return
        }

        Log.d(TAG, "updateGridHeader: Start loading section: " + section.getTitle())

        view!!.showProgressBar(true)

        // Stay on the same group in case of multiple subscribe calls
        val baseGroup = VideoGroup.from(section, column)
        baseGroup.setAction(VideoGroup.ACTION_REPLACE)
        view!!.updateSection(baseGroup)

        if (group == null) {
            // No group. Maybe just clear.
            view!!.showProgressBar(false)
            return
        }

        // While it loads, not after: the first video's player can take longer than the section
        MediaServiceManager.instance().warmUpPlaybackOnLoad()
        // The first page has no card to show and its next pages are read for some (e.g. Watch later's shorts further down): its end
        // isn't an empty section, the end of that reading is (see continueGroup)
        val isReadOn = AtomicBoolean()

        val updateAction = HiddenVideoResolver.resolveGroup(
            context, VideoCategoryManager.instance(context).resolveGroup(group)!!, section
        )
            .subscribe(
                { mediaGroup ->
                    view!!.showProgressBar(false)

                    if (view == null) {
                        Log.e(TAG, "Browse view has been unloaded from the memory. Low RAM?")
                        getViewManager().startView(BrowseView::class.java)
                        return@subscribe
                    }

                    val videoGroup = VideoGroup.from(baseGroup, mediaGroup)
                    markKeptOnDevice(section, videoGroup)
                    // The grid of History: the videos or the shorts watched here, of the kind it shows. A first page without
                    // one of the kind isn't an empty History when it has a next page (e.g. its shorts are further down).
                    appendLocalHistory(
                        videoGroup, section.getType() == BrowseSection.TYPE_SHORTS_GRID,
                        videoGroup.isEmpty() && mediaGroup.nextPageKey == null
                    )
                    view!!.updateSection(videoGroup)
                    mBrowseProcessor.process(videoGroup)
                    MediaServiceManager.instance().warmUpPlaybackIfNeeded(videoGroup)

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

        mActions.add(updateAction)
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

        val currentSection = mCurrentSection
        if (currentSection != null && (mLocalGridMappings.containsKey(currentSection.id) ||
                currentSection.id == MediaGroup.TYPE_HIDDEN_VIDEOS)
        ) {
            Log.d(TAG, "Local section doesn't assume a continuation...")
            return
        }

        Log.d(TAG, "continueGroup: start continue group: " + group.getTitle())

        // Small amount of items == small load time. Loading bar are useless?
        if (showLoading) {
            view!!.showProgressBar(true)
        }

        val size = group.getSize()
        val duplicateCount = group.getDuplicateCount()

        val continueAction = continueGroupObserve(group)
            .subscribe(
                { continueGroup ->
                    if (view == null) {
                        Log.e(TAG, "Can't continue group. The view is null.")
                        return@subscribe
                    }

                    view!!.showProgressBar(false)

                    val videoGroup = VideoGroup.from(group, continueGroup)
                    view!!.updateSection(videoGroup)
                    mBrowseProcessor.process(videoGroup)

                    // Nothing new to show: the row would stop at the card that asked for the page
                    if (videoGroup.getSize() == size && videoGroup.getDuplicateCount() > duplicateCount &&
                        videoGroup.getNextPageKey() != null && duplicatePages + 1 < MAX_DUPLICATE_PAGES
                    ) {
                        continueGroup(videoGroup, showLoading, duplicatePages + 1)
                        return@subscribe
                    }

                    // Read on for a first page with no card to show, without one (see updateVideoGrid): the section is empty
                    if (!continueGroupIfNeeded(videoGroup, showLoading) && view!!.isEmpty() && !showLocalHistoryIfEmpty()) {
                        handleLoadError(null)
                    }
                },
                { error ->
                    Log.e(TAG, String.format("continueGroup error: %s", error.message))
                    if (view != null) {
                        view!!.showProgressBar(false)

                        // Read on for a first page with no card to show, and failed (see updateVideoGrid): why, and the server's host
                        if (view!!.isEmpty() && !(ErrorMessages.isEmptyResult(error) && showLocalHistoryIfEmpty())) {
                            handleLoadError(error)
                        }
                    }
                },
                {
                    if (view != null) {
                        view!!.showProgressBar(false)
                    }
                }
            )

        mActions.add(continueAction)
    }

    private fun continueGroupObserve(group: VideoGroup): Observable<MediaGroup> {
        val mediaGroup = group.getMediaGroup()

        //if (mediaGroup.getType() == MediaGroup.TYPE_SUGGESTIONS) { // Pinned playlist
        //    continuation = mItemService.continueGroupObserve(mediaGroup);
        //} else {
        //    continuation = getContentService().continueGroupObserve(mediaGroup);
        //}

        return HiddenVideoResolver.resolveGroup(
            context,
            VideoCategoryManager.instance(context).resolveGroup(getContentService().continueGroupObserve(mediaGroup))!!,
            group.getSection()
        )
    }

    private fun authCheck(check: Boolean, callback: Runnable) {
        if (!check) {
            callback.run()
            return
        }

        view!!.showProgressBar(true)

        if (getSignInService().isSigned()) {
            callback.run()
        } else if (view != null) {
            if (isHistorySection() && !VideoStateService.instance(context)!!.isEmpty()) {
                updateLocalHistory()
            } else {
                view!!.showProgressBar(false)
                view!!.showError(SignInError(context!!))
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
        if (MediaServiceManager.instance().shouldContinueTheGroup(context, group, isGridSection())) {
            continueGroup(group, showLoading)
            return true
        }

        return false
    }

    private fun disposeActions() {
        RxHelper.disposeActions(mActions)
        Utils.removeCallbacks(mRefreshSection)
        mLastUpdateTimeMs = -1
        mBrowseProcessor.dispose()
    }

    private fun updateChannelUploadsMultiGrid(item: Video?) {
        if (mCurrentSection == null) {
            return
        }

        mIsChannelContent = true
        updateVideoGrid(mCurrentSection!!, ChannelUploadsPresenter.instance(context).obtainUploadsObservable(item), 1, false)
    }

    private fun belongsToChannelUploadsMultiGrid(item: Video): Boolean =
        isMultiGridChannelUploadsSection() && belongsToChannelUploads(item)

    private fun belongsToChannelUploads(item: Video): Boolean = item.belongsToChannelUploads() && !item.hasVideo()

    val currentSection: BrowseSection?
        get() = mCurrentSection

    /**
     * The sidebar sections with videos from YouTube (e.g. not Channels, Settings or the playback queue)
     */
    fun getVideoSections(): List<BrowseSection> {
        val result: MutableList<BrowseSection> = ArrayList()

        for (section in mSections) { // contains sections and pinned items!
            val sectionId = section.id

            if (section.isEnabled() && sectionId != MediaGroup.TYPE_CHANNEL_UPLOADS &&
                (mRowMapping.containsKey(sectionId) || mGridMapping.containsKey(sectionId))
            ) {
                result.add(section)
            }
        }

        return result
    }

    /**
     * The rows of a section from [getVideoSections], in parts. A grid is one row, only its first page.
     */
    @Nullable
    fun getSectionContentObserve(sectionId: Int): Observable<List<MediaGroup>>? {
        val rows = mRowMapping[sectionId]

        if (rows != null) {
            return rows
        }

        val grid = mGridMapping[sectionId]

        return grid?.map { Collections.singletonList(it) }
    }

    private fun findSectionById(sectionId: Int): BrowseSection? {
        for (section in mErrorSections) {
            if (section.id == sectionId) {
                return section
            }
        }

        for (section in mSections) {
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
        for (section in mErrorSections) {
            if (section.isEnabled()) {
                return section
            }
        }

        for (section in mSections) {
            if (section.isEnabled()) {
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

        for (section in mErrorSections) {
            if (section.isEnabled()) {
                sectionIndex++
                if (section.id == sectionId) {
                    return sectionIndex
                }
            }
        }

        for (section in mSections) {
            if (section.isEnabled()) {
                sectionIndex++
                if (section.id == sectionId) {
                    return sectionIndex
                }
            }
        }

        return -1
    }

    private fun findNearestSection(sectionId: Int): BrowseSection? {
        var result = findNearestSection(mErrorSections, sectionId)

        if (result == null) {
            result = findNearestSection(mSections, sectionId)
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
            if (section.isEnabled()) {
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
        Helpers.removeIf(mediaGroups) { value ->
            !mAddedHomeRows.containsKey(value) && (Helpers.containsAny(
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
                //context!!.getString(R.string.news_row_name),
                context!!.getString(R.string.breaking_news_row_name),
                context!!.getString(R.string.covid_news_row_name)
            ))
        }
    }

    private fun createPinnedGridAction(item: Video): Observable<MediaGroup> =
        if (item.channelGroupId != null) {
            getContentService().getChannelFeedObserve(
                *ChannelGroupServiceWrapper.instance(context)!!.findChannelIdsForGroup(item.channelGroupId)!!
            )
        } else {
            ChannelUploadsPresenter.instance(context).obtainUploadsObservable(item)!!
        }

    private fun createPinnedRowAction(item: Video): Observable<List<MediaGroup>> =
        ChannelPresenter.instance(context).obtainChannelObservable(item.channelId)

    /**
     * Is Channels new look enabled?
     */
    fun isMultiGridChannelUploadsSection(): Boolean =
        mCurrentSection != null && mCurrentSection!!.getType() == BrowseSection.TYPE_MULTI_GRID &&
            mCurrentSection!!.id == MediaGroup.TYPE_CHANNEL_UPLOADS

    fun isSettingsSection(): Boolean = isSection(MediaGroup.TYPE_SETTINGS)

    fun isPlaylistsSection(): Boolean = isSection(MediaGroup.TYPE_USER_PLAYLISTS)

    fun isHomeSection(): Boolean = isSection(MediaGroup.TYPE_HOME)

    fun isHistorySection(): Boolean = isSection(MediaGroup.TYPE_HISTORY)

    fun isWatchLaterSection(): Boolean = isSection(MediaGroup.TYPE_WATCH_LATER)

    fun isMyVideosSection(): Boolean = isSection(MediaGroup.TYPE_MY_VIDEOS)

    fun isSubscriptionsSection(): Boolean = isSection(MediaGroup.TYPE_SUBSCRIPTIONS)

    fun isPlaybackQueueSection(): Boolean = isSection(MediaGroup.TYPE_PLAYBACK_QUEUE)

    fun isPinnedSection(): Boolean = mCurrentSection != null && isPinnedId(mCurrentSection!!.id)

    private fun isPinnedId(id: Int): Boolean = id > 100

    private fun isSection(sectionId: Int): Boolean = mCurrentSection != null && mCurrentSection!!.id == sectionId

    fun selectSection(sectionId: Int) {
        getViewManager().startView(BrowseView::class.java) // focus view

        if (view == null) {
            mBootstrapSectionId = sectionId
            return
        }

        var sectionIndex = findSectionIndex(sectionId)

        if (sectionIndex == -1) {
            enableSection(sectionId, true)
            sectionIndex = findSectionIndex(sectionId)
            getSidebarService().enableSection(sectionId, false) // enable temporally (till restart)
        }

        if (sectionIndex != -1) {
            view!!.selectSection(sectionIndex, true)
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
        mCurrentSection = top
        // The item of the section shown before, not to be remembered as the top section's (see saveSelectedItems)
        mCurrentVideo = null
        view!!.selectSection(findSectionIndex(top.id), true)
    }

    fun inForeground(): Boolean = getViewManager().topView == BrowseView::class.java

    private fun isGridSection(): Boolean = mCurrentSection != null && mCurrentSection!!.getType() != BrowseSection.TYPE_ROW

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

    fun getCurrentVideo(): Video? = mCurrentVideo

    private fun initPasswordSection() {
        val accountsData = AccountsData.instance(context)
        if (accountsData.accountPassword == null || accountsData.isPasswordAccepted()) {
            return
        }

        mSections.clear()
        appendToSections(context!!.getString(R.string.header_notifications), R.drawable.icon_notification, PasswordError(context!!))
    }

    private fun createPinnedMapping(item: Video) {
        if (enableRows(item)) {
            mRowMapping[item.getId()] = createPinnedRowAction(item)
        } else {
            mGridMapping[item.getId()] = createPinnedGridAction(item)
        }
    }

    private fun createPinnedSection(item: Video): BrowseSection =
        BrowseSection(
            item.getId(), item.getTitle(), if (enableRows(item)) BrowseSection.TYPE_ROW else BrowseSection.TYPE_GRID,
            R.drawable.icon_pin, item.getCardImageUrl(), false, item
        )

    private fun enableRows(item: Video): Boolean =
        getMainUIData().isPinnedChannelRowsEnabled() && item.hasChannel() && !item.isPlaylistAsChannel()

    private fun handleLoadError(error: Throwable?) {
        if (view == null) {
            return
        }

        view!!.showProgressBar(false)

        if (view!!.isEmpty() || error != null) {
            val errorFragmentData: ErrorFragmentData
            // A source that gave nothing (see RxHelper#NULL_RESULT): empty, or its request failed, which says why and the server's host
            // (e.g. "HTTP 429 (www.youtube.com)"), shown with the content's message
            val isNullResult = ErrorMessages.isNullResult(error)

            if (error != null && !isNullResult) {
                errorFragmentData = CategoryEmptyError(context!!, error)
            } else if (getSignInService().isSigned()) {
                errorFragmentData = CategoryEmptyError(
                    context!!,
                    if (isNullResult && !ErrorMessages.isEmptyResult(error)) error else null
                )
            } else {
                errorFragmentData = SignInError(context!!)
            }

            view!!.showError(errorFragmentData)

            if (mIsChannelContent) {
                return
            }

            Utils.postDelayed(mRefreshSection, 30_000)
        }
    }

    /**
     * The account's History has no video of the kind it shows: the ones watched here instead (see updateLocalHistory)
     * @return they're shown
     */
    private fun showLocalHistoryIfEmpty(): Boolean {
        if (isHistorySection() && view != null && view!!.isEmpty() && !VideoStateService.instance(context)!!.isEmpty()) {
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
        view!!.showProgressBar(false)

        val grid = VideoGroup.from(currentSection, -1)
        grid.setAction(VideoGroup.ACTION_REPLACE)
        appendLocalHistory(grid, isShortsShown(MediaGroup.TYPE_HISTORY), true)

        if (grid.isEmpty()) {
            handleLoadError(null)
            return
        }

        view!!.updateSection(grid)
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

        val stateService = VideoStateService.instance(context)!!

        if (stateService.isEmpty() || (!isHistoryEmpty && !stateService.isHistoryBroken())) {
            return
        }

        val states: MutableList<State> = ArrayList()

        for (state in stateService.getStates()) {
            if (state.video!!.isShorts == isShortsGrid) {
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
            if (isHistoryEmpty || state.timestamp > stateService.getSessionStartTimeMs()) {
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

        @SuppressLint("StaticFieldLeak")
        private var sInstance: BrowsePresenter? = null

        @JvmStatic
        fun instance(context: Context?): BrowsePresenter {
            val current = sInstance ?: BrowsePresenter(context).also { sInstance = it }

            current.context = context

            return current
        }

        @JvmStatic
        fun unhold() {
            sInstance = null
        }

        /**
         * The name of the search of the section (see isSearchable), one in every skin: Search history, Search subscriptions, Search Watch
         * later or Search My videos. In the search box of the modern skins before a query, on the keyboard of the search in both skins,
         * and on the item of its cards' menu (see VideoMenuPresenter).
         */
        @JvmStatic
        fun getSectionSearchName(sectionId: Int): Int = when (sectionId) {
            MediaGroup.TYPE_SUBSCRIPTIONS -> R.string.search_box_subscriptions
            MediaGroup.TYPE_WATCH_LATER -> R.string.search_box_watch_later
            MediaGroup.TYPE_MY_VIDEOS -> R.string.search_box_my_videos
            else -> R.string.search_box_history
        }
    }
}
