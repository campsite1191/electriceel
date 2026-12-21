package com.campsite1191.cove.media.youtubeapi.service

import android.util.Log
import com.campsite1191.cove.media.googlecommon.common.locale.LocaleManager
import com.campsite1191.cove.media.mediaserviceinterfaces.ChannelGroupService
import com.campsite1191.cove.media.mediaserviceinterfaces.CommentsService
import com.campsite1191.cove.media.mediaserviceinterfaces.ContentService
import com.campsite1191.cove.media.mediaserviceinterfaces.LiveChatService
import com.campsite1191.cove.media.mediaserviceinterfaces.MediaItemService
import com.campsite1191.cove.media.mediaserviceinterfaces.NotificationsService
import com.campsite1191.cove.media.mediaserviceinterfaces.ServiceManager
import com.campsite1191.cove.media.mediaserviceinterfaces.SignInService
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.media.youtubeapi.app.AppService
import com.campsite1191.cove.media.youtubeapi.app.PoTokenGate
import com.campsite1191.cove.media.youtubeapi.app.ReloadPlaybackGate
import com.campsite1191.cove.media.youtubeapi.channelgroups.ChannelGroupServiceImpl
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.service.internal.FormatInfoWrapper
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.media.youtubeapi.videoinfo.V2.VideoInfoService
import io.reactivex.disposables.Disposable

class YouTubeServiceManager private constructor() : ServiceManager {
    companion object {
        private val TAG = YouTubeServiceManager::class.java.simpleName
        private var sInstance: YouTubeServiceManager? = null

        @JvmStatic
        fun instance(): ServiceManager {
            if (sInstance == null) {
                sInstance = YouTubeServiceManager()
            }

            return sInstance!!
        }

        /**
         * The YouTube client the formats are fetched with, e.g. TV or INNERTUBE (see FormatInfoWrapper#getClientName)
         */
        @JvmStatic
        fun getCurrentClientName(): String {
            return FormatInfoWrapper.getClientName()
        }

        @Volatile
        private var sRunClientListener: RunClientListener? = null

        /**
         * The diagnostics' (see the app's RunClient): a start fetched with the run's client says since when and how it is that one.
         * 5YFMM1P1: two starts on VISIONOS as "the run's client", the settings saying TV, and nothing told what had switched it.
         */
        @JvmStatic
        fun setRunClientListener(listener: RunClientListener?) {
            sRunClientListener = listener
        }

        private fun onRunClientChanged(client: String?, how: String) {
            val listener = sRunClientListener

            if (listener != null) {
                listener.onRunClientChanged(client, how)
            }
        }
    }

    private var mRefreshCoreDataAction: Disposable? = null
    private var mWarmUpPlaybackAction: Disposable? = null

    init {
        Log.d(TAG, "Starting...")
    }

    override fun getSignInService(): SignInService {
        return getYouTubeSignInService()
    }

    override fun getLiveChatService(): LiveChatService {
        return getYouTubeLiveChatService()
    }

    override fun getCommentsService(): CommentsService {
        return getYouTubeCommentsService()
    }

    override fun getContentService(): ContentService {
        return getYouTubeContentService()
    }

    override fun getMediaItemService(): MediaItemService {
        return getYouTubeMediaItemService()
    }

    override fun getNotificationsService(): NotificationsService {
        return getYouTubeNotificationsService()
    }

    override fun getChannelGroupService(): ChannelGroupService {
        return getChannelGroupServiceImpl()
    }

    override fun invalidateCache() {
        LocaleManager.unhold()
        getYouTubeSignInService().invalidateCache() // sections infinite loading fix (request timed out fix)
        getAppService().invalidateCache()
        //AppService.instance().invalidateVisitorData();
        FormatInfoWrapper.invalidateCache()
        FormatInfoWrapper.resetFormat()
    }

    override fun invalidateFormatCache() {
        FormatInfoWrapper.invalidateCache()
    }

    override fun refreshCacheIfNeeded() {
        refreshCacheIfNeededInt()
    }

    override fun warmUpPlayback(videoId: String?) {
        if (RxHelper.isAnyActionRunning(mWarmUpPlaybackAction)) {
            // E.g. the one started with no video when the first section began to load: it runs again after it, the video's languages
            // are checked now
            RxHelper.runAsync { FormatInfoWrapper.warmUpAgain(videoId) }
            return
        }

        // On an io thread, not one of the bounded pool: it waits for requests and the poToken. Called on the main thread (the first
        // section's load), it ran there while that pool was full, and froze the app (an ANR).
        mWarmUpPlaybackAction = RxHelper.runAsync { FormatInfoWrapper.warmUp(videoId) }
    }

    override fun isPoTokenToMake(): Boolean {
        return FormatInfoWrapper.isPoTokenToMake()
    }

    override fun isPoTokenMakeUnreachable(): Boolean {
        return PoTokenGate.isTvMakeUnreachable()
    }

    override fun refreshPoTokenIfDue() {
        FormatInfoWrapper.refreshPoTokenIfDue()
    }

    override fun takePoTokenNetworkFailure(): String? {
        return PoTokenGate.takeNetworkFailure()
    }

    override fun isPlayerDataToRefresh(): Boolean {
        return AppService.instance().isPlayerDataToRefresh()
    }

    /**
     * See FormatInfoWrapper#setStartInProgress
     */
    override fun setStartInProgress(inProgress: Boolean) {
        FormatInfoWrapper.setStartInProgress(inProgress)
    }

    override fun switchNextClient() {
        switchNextClientOrPoToken()
    }

    /**
     * As #switchNextClient, telling what it did: the client's poToken may be made again instead, the client staying (see
     * FormatInfoWrapper#switchNextFormat)
     *
     * @return the client tried next when that's another one, e.g. WEB; null when it stays the one before, its poToken reset
     */
    override fun switchNextClientOrPoToken(): String? {
        FormatInfoWrapper.invalidateCache()
        val next = FormatInfoWrapper.switchNextFormat(false)

        if (next != null) {
            onRunClientChanged(next, "switch_next_client")
        }

        return next
    }

    override fun switchNextClientNow() {
        FormatInfoWrapper.invalidateCache()
        onRunClientChanged(FormatInfoWrapper.switchNextFormat(true), "switch_next_client_now")
    }

    override fun onAttestationWall(clientName: String?) {
        if (clientName == null) {
            return
        }

        for (client in AppClient.entries) {
            if (client.name == clientName) {
                VideoInfoService.instance().onAttestationWall(client)
                return
            }
        }
    }

    override fun describeClientsAtBotCheck(): String? {
        return VideoInfoService.instance().describeBotChecks()
    }

    override fun isClientAtBotCheck(clientName: String?): Boolean {
        if (clientName == null) {
            return false
        }

        for (client in AppClient.entries) {
            if (client.name == clientName) {
                return VideoInfoService.instance().isAtBotCheck(client)
            }
        }

        return false
    }

    /**
     * The first client of the order is tried next, undoing a switch (see #switchNextClientNow)
     */
    override fun resetClient() {
        FormatInfoWrapper.resetClient()
        onRunClientChanged(FormatInfoWrapper.getClientName(), "reset_client")
    }

    override fun pickClient(videoId: String?, clientName: String?) {
        if (videoId == null || clientName == null) {
            return
        }

        FormatInfoWrapper.pickClient(videoId, clientName)
    }

    override fun clearPickedClient() {
        FormatInfoWrapper.clearPickedClient()
    }

    override fun switchNextSubsFormat() {
        FormatInfoWrapper.invalidateCache()
        getVideoInfoService().switchNextSubtitle()
    }

    /**
     * SABR server sent ReloadPlayerResponse and won't send any media until the player response is re-fetched.<br/>
     * The next player request for this video will include the token (reloadPlaybackContext).
     */
    override fun reloadPlayerResponse(videoId: String?, reloadPlaybackToken: String?) {
        FormatInfoWrapper.invalidateCache()
        ReloadPlaybackGate.setToken(videoId, reloadPlaybackToken)
    }

    override fun allowRestrictedVideos(allow: Boolean) {
        FormatInfoWrapper.allowRestrictedVideos(allow)
    }

    override fun rejectPoToken(clientName: String?): Boolean {
        var client: AppClient? = null

        try {
            client = if (clientName != null) AppClient.valueOf(clientName) else null
        } catch (e: IllegalArgumentException) {
            Log.e(TAG, String.format("Unknown client: %s", clientName))
        }

        FormatInfoWrapper.invalidateCache()

        return client != null && PoTokenGate.rejectPoToken(client)
    }

    private fun refreshCacheIfNeededInt() {
        if (RxHelper.isAnyActionRunning(mRefreshCoreDataAction)) {
            return
        }

        mRefreshCoreDataAction = RxHelper.execute(RxHelper.fromRunnable(getAppService()::refreshCacheIfNeeded))
    }

    /**
     * Told when the run's client changes (see #setRunClientListener)
     */
    fun interface RunClientListener {
        /**
         * @param client the one the run's videos are fetched with now, e.g. VISIONOS, INNERTUBE; null when not known
         * @param how what changed it: switch_next_client, switch_next_client_now or reset_client
         */
        fun onRunClientChanged(client: String?, how: String)
    }
}

private fun getYouTubeSignInService(): YouTubeSignInService = YouTubeSignInService.instance()

private fun getYouTubeContentService(): ContentService = YouTubeContentService.instance()

private fun getYouTubeMediaItemService(): YouTubeMediaItemService = YouTubeMediaItemService.instance()

private fun getYouTubeLiveChatService(): YouTubeLiveChatService = YouTubeLiveChatService.instance()

private fun getYouTubeCommentsService(): CommentsService = YouTubeCommentsService

private fun getVideoInfoService(): VideoInfoService = VideoInfoService.instance()

private fun getAppService(): AppService = AppService.instance()

private fun getYouTubeNotificationsService(): NotificationsService = YouTubeNotificationsService

private fun getChannelGroupServiceImpl(): ChannelGroupService = ChannelGroupServiceImpl

private fun getMediaServiceData(): MediaServiceData? = MediaServiceData.instance()
