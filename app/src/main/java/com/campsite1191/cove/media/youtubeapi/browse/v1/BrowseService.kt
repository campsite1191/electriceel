package com.campsite1191.cove.media.youtubeapi.browse.v1

import android.util.Log
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitOkHttpHelper
import com.campsite1191.cove.media.youtubeapi.app.AppService
import com.campsite1191.cove.media.youtubeapi.auth.V1.AuthApi
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.grid.GridTab
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.grid.GridTabContinuation
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.grid.GridTabList
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.guide.Guide
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.SectionContinuation
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.SectionList
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.SectionTab
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.SectionTabContinuation
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.SectionTabList
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeRequest
import java.util.Collections
import java.util.HashMap
import retrofit2.Call

/**
 * For auth users only!<br></br>
 * Wraps result from the [AuthApi] and [BrowseApi]
 */
class BrowseService private constructor() {
    private val mBrowseManagerSigned: BrowseApi = RetrofitHelper.create(BrowseApi::class.java)
    private val mAppService: AppService = AppService.instance()
    private val mGuideMap: MutableMap<String?, Guide> = HashMap()

    fun getSubscriptions(): GridTab? {
        return getGridTab(BrowseApiHelper.getSubscriptionsQuery())
    }

    fun getSubscribedChannelsByName(): List<GridTab>? {
        val gridTabs = getSubscribedChannelsSection()

        return getPart(gridTabs, 1)
    }

    fun getSubscribedChannelsLastViewed(): List<GridTab>? {
        val gridTabs = getSubscribedChannelsSection() ?: return null

        val result = getPart(gridTabs, 0)!!

        // all channels should be unique
        for (tab in getPart(gridTabs, 1)!!) {
            if (!result.contains(tab)) {
                result.add(tab)
            }
        }

        return result
    }

    fun getSubscribedChannelsUpdate(): List<GridTab>? {
        val subscribedChannelsByName = getSubscribedChannelsByName() ?: return null

        Collections.sort(subscribedChannelsByName) { o1, o2 ->
            if (o1.hasNewContent() && !o2.hasNewContent()) -1 else if (!o1.hasNewContent() && o2.hasNewContent()) 1 else 0
        }

        return subscribedChannelsByName
    }

    private fun getSubscribedChannelsSection(): List<GridTab>? {
        val gridTabs = getGridTabs(BrowseApiHelper.getSubscriptionsQuery())
        // Exclude All Subscriptions tab (first one)
        return gridTabs?.subList(1, gridTabs.size)
    }

    fun getSubscribedChannelsAll(): List<GridTab>? {
        return getSubscribedChannelsSection()
    }

    fun getHistory(): GridTab? {
        // Web client version (needs new parser, see history_25.01.2023.json)
        // return getGridTab(BrowseManagerParams.getHistoryQuery())

        return getGridTab(BrowseApiHelper.getMyLibraryQuery())
    }

    fun getPlaylists(): List<GridTab>? {
        val playlists = getGridTabs(BrowseApiHelper.getMyLibraryQuery())?.toMutableList()

        if (playlists != null) {
            val myVideos = playlists[1] // save "My videos" for later use
            // val watchLater = playlists[2] // save "Watch later" for later use
            playlists.removeAt(3) // remove "Purchases"
            // playlists.removeAt(2) // remove "Watch later"
            playlists.removeAt(1) // remove "My videos"
            playlists.removeAt(0) // remove "History"
            playlists.add(myVideos) // add "My videos" to the end
            // playlists.add(watchLater) // add "Watch later" to the end
        }

        return playlists
    }

    fun getHome(): SectionTab? {
        return getSectionTab(BrowseApiHelper.getHomeQuery())
    }

    fun getGaming(): SectionTab? {
        return getSectionTab(BrowseApiHelper.getGamingQuery())
    }

    fun getNews(): SectionTab? {
        return getSectionTab(BrowseApiHelper.getNewsQuery())
    }

    fun getMusic(): SectionTab? {
        return getSectionTab(BrowseApiHelper.getMusicQuery())
    }

    fun getChannel(channelId: String?): SectionList? {
        return getSectionList(BrowseApiHelper.getChannelQuery(channelId))
    }

    fun getChannel(channelId: String?, params: String?): SectionList? {
        return getSectionList(BrowseApiHelper.getChannelQuery(channelId, params))
    }

    /**
     * Special type of channel that could be found inside Music section (see Liked row More button)
     */
    fun getGridChannel(channelId: String?): GridTab? {
        return getGridTab(BrowseApiHelper.getChannelQuery(channelId))
    }

    /**
     * Make synchronized to fix race conditions between launcher channels and section items
     */
    @Synchronized
    private fun getGridTabs(query: InnertubeRequest): List<GridTab>? {
        var result: List<GridTab>? = null

        val wrapper: Call<GridTabList> = mBrowseManagerSigned.getGridTabList(query)

        val browseResult: GridTabList? = RetrofitHelper.get(wrapper)

        if (browseResult != null) {
            result = browseResult.getTabs()
        } else {
            Log.e(TAG, "getGridTabs: result is null")
        }

        return result
    }

    private fun getGridTab(query: InnertubeRequest): GridTab? {
        val gridTabs = getGridTabs(query)

        return firstWithItems(gridTabs)
    }

    private fun firstWithItems(gridTabs: List<GridTab>?): GridTab? {
        if (gridTabs == null || gridTabs.isEmpty()) {
            return null
        }

        for (tab in gridTabs) {
            if (tab != null && tab.getItemWrappers() != null) {
                return tab
            }
        }

        return gridTabs[0] // fallback to first item (don't know whether it's used somewhere)
    }

    private fun getGridTabs(fromIndex: Int, query: InnertubeRequest): List<GridTab>? {
        val gridTabs = getGridTabs(query)

        var result: MutableList<GridTab>? = null

        if (gridTabs != null) {
            result = ArrayList()

            for (i in fromIndex until gridTabs.size) {
                val tab = gridTabs[i]

                if (tab.isUnselectable()) {
                    continue
                }

                result.add(tab)
            }
        }

        return result
    }

    fun continueSection(nextKey: String?): SectionContinuation? {
        if (nextKey == null) {
            Log.e(TAG, "continueGridTabResult: next search key is null.")
            return null
        }

        val query = BrowseApiHelper.getContinuationQuery(nextKey)
        val wrapper: Call<SectionContinuation> = mBrowseManagerSigned.continueSection(query, mAppService.getVisitorData())

        return RetrofitHelper.get(wrapper)
    }

    fun continueGridTab(nextKey: String?): GridTabContinuation? {
        if (nextKey == null) {
            Log.e(TAG, "continueGridTab: next search key is null.")
            return null
        }

        val query = BrowseApiHelper.getContinuationQuery(nextKey)
        val wrapper: Call<GridTabContinuation> = mBrowseManagerSigned.continueGridTab(query)

        return RetrofitHelper.get(wrapper)
    }

    fun continueSectionTab(nextKey: String?): SectionTabContinuation? {
        if (nextKey == null) {
            Log.e(TAG, "continueGridTabResult: next search key is null.")
            return null
        }

        val query = BrowseApiHelper.getContinuationQuery(nextKey)

        val wrapper: Call<SectionTabContinuation> = mBrowseManagerSigned.continueSectionTab(query, mAppService.getVisitorData())

        return RetrofitHelper.get(wrapper)
    }

    private fun getGuide(): Guide? {
        val wrapper: Call<Guide> = mBrowseManagerSigned.getGuide(BrowseApiHelper.getGuideQuery())

        return RetrofitHelper.get(wrapper)
    }

    fun getSuggestToken(): String? {
        var result: String? = null

        val authorization = RetrofitOkHttpHelper.authHeaders["Authorization"]

        var guide = mGuideMap[authorization]

        if (guide == null) {
            mGuideMap.clear()
            guide = getGuide()

            if (guide != null) {
                mGuideMap[authorization] = guide
                result = guide.getSuggestToken()
            }
        } else {
            result = guide.getSuggestToken()
        }

        return result
    }

    private fun getSectionTabList(query: InnertubeRequest): SectionTabList? {
        Log.d(TAG, "Getting section tab list")

        val wrapper: Call<SectionTabList> = mBrowseManagerSigned.getSectionTabList(query, mAppService.getVisitorData())

        return RetrofitHelper.get(wrapper)
    }

    private fun getSectionTab(query: InnertubeRequest): SectionTab? {
        val tabs = getSectionTabList(query)

        if (tabs == null) {
            Log.e(TAG, "getRowsTab: tabs result is empty")
            return null
        }

        return firstNotEmpty(tabs)
    }

    private fun getSectionList(query: InnertubeRequest): SectionList? {
        val wrapper: Call<SectionList> = mBrowseManagerSigned.getSectionList(query, mAppService.getVisitorData())

        return RetrofitHelper.get(wrapper)
    }

    private fun firstNotEmpty(tabs: SectionTabList): SectionTab? {
        var result: SectionTab? = null

        val tabList = tabs.getTabs()

        if (tabList != null) {
            // find first not empty tab
            for (tab in tabList) {
                if (tab.getSections() != null) {
                    result = tab
                    break
                }
            }
        } else {
            Log.e(TAG, "firstNotEmpty: tabs are empty")
        }

        return result
    }

    /**
     * Channels are split by different criteria e.g. (popular and alphanumeric order)
     */
    private fun getPart(gridTabs: List<GridTab>?, partIndex: Int): MutableList<GridTab>? {
        var azGridTabs: MutableList<GridTab>? = null

        if (gridTabs != null) {
            azGridTabs = ArrayList()

            var partIndexFound = 0

            for (tab in gridTabs) {
                if (tab.isUnselectable()) {
                    partIndexFound++
                } else if (partIndexFound == partIndex) {
                    azGridTabs.add(tab)
                }
            }

            if (azGridTabs.isEmpty()) {
                return gridTabs.toMutableList()
            }
        }

        return azGridTabs
    }

    companion object {
        private val TAG = BrowseService::class.java.simpleName
        private var sInstance: BrowseService? = null

        @JvmStatic
        fun instance(): BrowseService {
            if (sInstance == null) {
                sInstance = BrowseService()
            }

            return sInstance!!
        }

        @JvmStatic
        fun unhold() {
            sInstance = null
        }
    }
}
