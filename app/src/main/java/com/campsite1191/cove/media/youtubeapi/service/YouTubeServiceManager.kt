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
import com.campsite1191.cove.media.youtubeapi.app.AppService
import com.campsite1191.cove.media.youtubeapi.app.PoTokenGate
import com.campsite1191.cove.media.youtubeapi.app.ReloadPlaybackGate
import com.campsite1191.cove.media.youtubeapi.channelgroups.ChannelGroupServiceImpl
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.service.internal.FormatInfoWrapper
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.media.youtubeapi.videoinfo.VideoInfoService
import com.campsite1191.cove.util.coroutines.Coroutines
import kotlinx.coroutines.Job

class YouTubeServiceManager private constructor() : ServiceManager {
    companion object {
        private val TAG = YouTubeServiceManager::class.java.simpleName
        private var singleton: YouTubeServiceManager? = null

        val instance: ServiceManager
            get() {

                if (singleton == null) {
                    singleton = YouTubeServiceManager()
                }

                return requireNotNull(singleton)
                    }

        /**
         * The YouTube client the formats are fetched with, e.g. TV or INNERTUBE (see FormatInfoWrapper#getClientName)
         */
        val currentClientName: String get() = FormatInfoWrapper.clientName

        @Volatile
        private var runClientListenerValue: RunClientListener? = null

        /**
         * The diagnostics' (see the app's RunClient): a start fetched with the run's client says since when and how it is that one.
         * 5YFMM1P1: two starts on VISIONOS as "the run's client", the settings saying TV, and nothing told what had switched it.
         */
        fun updateRunClientListener(listener: RunClientListener?) {
            runClientListenerValue = listener
        }

        private fun onRunClientChanged(client: String?, how: String) {
            val listener = runClientListenerValue

            if (listener != null) {
                listener.onRunClientChanged(client, how)
            }
        }
    }

    private var refreshCoreDataAction: Job? = null
    private var warmUpPlaybackAction: Job? = null

    init {
        Log.d(TAG, "Starting...")
    }

    override val signInService: SignInService get() = youTubeSignInService

    override val liveChatService: LiveChatService get() = youTubeLiveChatService

    override val commentsService: CommentsService get() = youTubeCommentsService

    override val contentService: ContentService get() = youTubeContentService

    override val mediaItemService: MediaItemService get() = youTubeMediaItemService

    override val notificationsService: NotificationsService get() = youTubeNotificationsService

    override val channelGroupService: ChannelGroupService get() = channelGroupServiceImpl

    override fun invalidateCache() {
        LocaleManager.unhold()
        youTubeSignInService.invalidateCache() // sections infinite loading fix (request timed out fix)
        appService.invalidateCache()
        // AppService.instance().invalidateVisitorData();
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
        if (Coroutines.isAnyActionRunning(warmUpPlaybackAction)) {
            // E.g. the one started with no video when the first section began to load: it runs again after it, the video's languages
            // are checked now
            Coroutines.runAsync { FormatInfoWrapper.warmUpAgain(videoId) }
            return
        }

        // On an io thread, not one of the bounded pool: it waits for requests and the poToken. Called on the main thread (the first
        // section's load), it ran there while that pool was full, and froze the app (an ANR).
        warmUpPlaybackAction = Coroutines.runAsync { FormatInfoWrapper.warmUp(videoId) }
    }

    override fun isPoTokenToMake(): Boolean = FormatInfoWrapper.isPoTokenToMake()

    override fun isPoTokenMakeUnreachable(): Boolean = PoTokenGate.isTvMakeUnreachable()

    override fun refreshPoTokenIfDue() {
        FormatInfoWrapper.refreshPoTokenIfDue()
    }

    override fun takePoTokenNetworkFailure(): String? = PoTokenGate.takeNetworkFailure()

    override fun isPlayerDataToRefresh(): Boolean = AppService.instance.isPlayerDataToRefresh()

    /**
     * See FormatInfoWrapper#setStartInProgress
     */
    override fun updateStartInProgress(inProgress: Boolean) {
        FormatInfoWrapper.updateStartInProgress(inProgress)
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
                VideoInfoService.instance.onAttestationWall(client)
                return
            }
        }
    }

    override fun describeClientsAtBotCheck(): String? = VideoInfoService.instance.describeBotChecks()

    override fun isClientAtBotCheck(clientName: String?): Boolean {
        if (clientName == null) {
            return false
        }

        for (client in AppClient.entries) {
            if (client.name == clientName) {
                return VideoInfoService.instance.isAtBotCheck(client)
            }
        }

        return false
    }

    /**
     * The first client of the order is tried next, undoing a switch (see #switchNextClientNow)
     */
    override fun resetClient() {
        FormatInfoWrapper.resetClient()
        onRunClientChanged(FormatInfoWrapper.clientName, "reset_client")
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
        videoInfoService.switchNextSubtitle()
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
        if (Coroutines.isAnyActionRunning(refreshCoreDataAction)) {
            return
        }

        refreshCoreDataAction = Coroutines.execute(Coroutines.fromRunnable(appService::refreshCacheIfNeeded))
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

private val youTubeSignInService: YouTubeSignInService get() = YouTubeSignInService.instance

private val youTubeContentService: ContentService get() = YouTubeContentService.instance

private val youTubeMediaItemService: YouTubeMediaItemService get() = YouTubeMediaItemService.instance

private val youTubeLiveChatService: YouTubeLiveChatService get() = YouTubeLiveChatService.instance

private val youTubeCommentsService: CommentsService get() = YouTubeCommentsService

private val videoInfoService: VideoInfoService get() = VideoInfoService.instance

private val appService: AppService get() = AppService.instance

private val youTubeNotificationsService: NotificationsService get() = YouTubeNotificationsService

private val channelGroupServiceImpl: ChannelGroupService get() = ChannelGroupServiceImpl

private val mediaServiceData: MediaServiceData? get() = MediaServiceData.instance
