package com.campsite1191.cove.presenter

import android.content.Context
import android.content.Intent
import android.util.Log
import android.view.Choreographer
import androidx.annotation.Nullable
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.AccountsData
import com.campsite1191.cove.config.prefs.GeneralData
import com.campsite1191.cove.config.prefs.HideContentData
import com.campsite1191.cove.di.AccountSelectionEntryPoint
import com.campsite1191.cove.di.BrowseEntryPoint
import com.campsite1191.cove.di.ChannelEntryPoint
import com.campsite1191.cove.di.ChannelUploadsEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.PlaybackEntryPoint
import com.campsite1191.cove.di.SearchEntryPoint
import com.campsite1191.cove.manager.AiSListManager
import com.campsite1191.cove.manager.BlockedChannelResolver
import com.campsite1191.cove.manager.MediaServiceManager
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import com.campsite1191.cove.model.Playlist
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.autoframerate.AutoFrameRateHelper
import com.campsite1191.cove.playback.models.service.VideoStateService
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.util.IntentExtractor
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.helpers.DeviceHelpers
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.helpers.MessageHelpers
import com.campsite1191.cove.util.prefs.GlobalPreferences
import com.campsite1191.cove.view.BrowseView
import com.campsite1191.cove.view.SplashView
import com.campsite1191.cove.view.ViewManager
import dagger.Lazy
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SplashPresenter @Inject constructor(
    @ApplicationContext context: Context,
    // Lazy: the manager reads the settings, which are initialized in runOnceTasks first (see initAiSList)
    private val aiSListManager: Lazy<AiSListManager>,
    // Lazy: created when the background tasks run, as before
    private val blockedChannelResolver: Lazy<BlockedChannelResolver>,
    private val yTSignInPresenter: YTSignInPresenter,
    override val generalData: GeneralData,
    // Lazy: created in runOnceTasks, after the global preferences are initialized, as before (see initHideContentData)
    private val hideContentData: Lazy<HideContentData>,
    private val accountsData: AccountsData,
    // Lazy: created in runOnceTasks, after the global preferences are initialized, as before (see initVideoStateService)
    private val videoStateService: Lazy<VideoStateService>,
    // Lazy: made when a player's display mode is released, as before
    private val autoFrameRateHelper: Lazy<AutoFrameRateHelper>
) : BasePresenter<SplashView>(context) {
    private var runPerInstance = false

    /**
     * The intent processed is the one the process was started with
     */
    private var isLaunchIntent = false
    private val intentChain: MutableList<IntentProcessor> = ArrayList()
    private var bridgePackageNameValue: String? = null
    private val runBackgroundTasksValue: Runnable = { runBackgroundTasks() }
    private val runPendingPerViewTasksValue: Runnable = { runPendingPerViewTasks() }

    /**
     * The intent waits for the player's window to be laid out (see runPerViewTasksAfterLayout)
     */
    private var isPerViewTasksPending = false

    /**
     * Whether the app's screen was visible as the intent that waits came, null when none waits (see enablePlayerOnlyModeIfNeeded)
     */
    private var wasTopViewVisible: Boolean? = null

    private fun interface IntentProcessor {
        fun process(intent: Intent?): Boolean
    }

    override fun onViewInitialized() {
        if (view == null) {
            return
        }

        Utils.cancelFinishTheApp(requireNotNull(context))

        runOnceTasks()
        runPerInstanceTasks()

        if (isPerViewTasksPending) {
            // An intent waits for the player's window: this one is the view's newest, and is the one opened then
            return
        }

        if (releasePlayerDisplayMode(requireNotNull(view).newIntent)) {
            runPerViewTasksAfterLayout()
        } else {
            runPerViewTasks()
        }
    }

    /**
     * FIX: a link (a launcher card, another app, a test intent) that opens a video in a player still holding the display mode of
     * the video before. The player's window came back with that mode: the display switched to the old video's mode, then to the new
     * one's (2 mode sets on a Shield after Home, 3 with the player on screen as the link came, the screen blank for each). Released
     * here, the new video's mode is the only one asked for.
     *
     * @return true if the player's window had a mode: the link is to be opened once the window has been laid out without it
     */
    private fun releasePlayerDisplayMode(intent: Intent?): Boolean {
        if (!isVideoOpenedBy(intent)) {
            return false
        }

        val playbackPresenter = PlaybackEntryPoint.from(requireNotNull(context))

        if (!autoFrameRateHelper.get().releaseMode(ViewManager.getHostActivity(playbackPresenter.view))) {
            return false
        }

        // As the link came: the wait may change it
        wasTopViewVisible = viewManager.isTopViewVisible()

        return true
    }

    /**
     * Whether the intent opens a video in the player: none of the processors before the video's one takes it, and it isn't queued
     * (see initIntentChain, to keep in step with it)
     */
    private fun isVideoOpenedBy(intent: Intent?): Boolean {
        // In the processors' order: the one that takes an intent keeps it from the next ones
        if (IntentExtractor.extractSearchText(intent) != null || IntentExtractor.isStartVoiceCommand(intent)) {
            return false
        }

        try {
            if (IntentExtractor.extractChannelId(intent) != null) {
                return false
            }
        } catch (e: IllegalArgumentException) {
            // Its processor tells it, and leaves the intent to the next ones
        }

        if (IntentExtractor.extractPlaylistId(intent) != null || IntentExtractor.isSignInUrl(intent)) {
            return false
        }

        if (IntentExtractor.extractVideoId(intent) == null) {
            return false
        }

        val playbackPresenter = PlaybackEntryPoint.from(requireNotNull(context))

        // Queued: the video playing goes on, in its mode
        return !(IntentExtractor.isAddToQueueIntent(intent) && playbackPresenter.view != null && playbackPresenter.videoProp != null)
    }

    /**
     * FIX: the player's window takes the release of its mode (see releasePlayerDisplayMode) with its next layout. Android 11 showed
     * the window again with the old mode when the player was brought back before that: a Shield set 4 modes rather than 3 (the
     * default, the old video's, the default, the new video's). The frame's layout comes after its callbacks, so the link is
     * opened by a message posted from one: 2 mode sets.
     */
    private fun runPerViewTasksAfterLayout() {
        isPerViewTasksPending = true

        Choreographer.getInstance().postFrameCallback { Utils.post(runPendingPerViewTasksValue) }
        // No frame (e.g. a display that stalls on a mode switch): the link is opened all the same
        Utils.postDelayed(runPendingPerViewTasksValue, LAYOUT_TIMEOUT_MS)
    }

    private fun runPendingPerViewTasks() {
        Utils.removeCallbacks(runPendingPerViewTasksValue)

        if (!isPerViewTasksPending) {
            return
        }

        isPerViewTasksPending = false

        if (view != null) {
            runPerViewTasks()
        }

        wasTopViewVisible = null
    }

    private fun runOnceTasks() {
        if (!runOnce) {
            runOnce = true
            // The first video's default formats ask for the codecs' support on the main thread: the device's codec list, slow to build,
            // is built here in the background instead (a link that opens a video at once may still wait for it, not longer)
            Coroutines.runAsync { DeviceHelpers.prefetchCodecCapabilities() }
            initGlobalPrefs()
            initHideContentData()
            initVideoStateService()
            initAiSList()
        }
    }

    private fun runPerInstanceTasks() {
        if (!runPerInstance) {
            runPerInstance = true
            Utils.postDelayed(runBackgroundTasksValue, APP_INIT_DELAY_MS)
            initIntentChain()
        }
    }

    private fun runPerViewTasks() {
        applyNewIntent(requireNotNull(view).newIntent)

        showAccountSelectionIfNeeded() // should be placed after Intent chain
        checkAccountPassword()
    }

    private fun runBackgroundTasks() {
        YouTubeServiceManager.instance.refreshCacheIfNeeded() // warm up player engine
        if (context != null) {
            // The blocked channels without an id (e.g. blocked by a version before the ids) get it, the avatars are found
            blockedChannelResolver.get().resolve()
        }
    }

    private fun showAccountSelectionIfNeeded() {
        AccountSelectionEntryPoint.from(requireNotNull(context)).show()
    }

    private fun checkAccountPassword() {
        val data = accountsData
        // Block even if the password was accepted before
        if (data.accountPassword != null) {
            data.applyPasswordAccepted(false)
            PlaybackEntryPoint.from(requireNotNull(context)).forceFinish()
            BrowseEntryPoint.from(context).updateSections()
        }
    }

    private fun initVideoStateService() {
        videoStateService.get()
    }

    private fun initAiSList() {
        // Load cached lists early so the first Home rows are filtered
        aiSListManager.get().loadIfNeeded()
    }

    /**
     * Need to be the first line and executed on earliest stage once.
     *
     * NOTE: this command should run before using any of the media service api.
     */
    private fun initGlobalPrefs() {
        Log.d(TAG, "initGlobalData called...")

        val context = context
        if (context != null) {
            GlobalPreferencesEntryPoint.from(context)
        }
    }

    /**
     * Before an account change: it puts the account's hidden content and Shorts quick toggle in use
     */
    private fun initHideContentData() {
        hideContentData.get()
    }

    val bridgePackageName: String? get() = bridgePackageNameValue

    private fun initIntentChain() {
        intentChain.add { intent ->
            val accountName = IntentExtractor.extractAccountName(intent)

            if (accountName != null) {
                val accounts = signInService.accountsProp
                for (account in accounts) {
                    if (Helpers.equals(account.name, accountName)) {
                        AccountSelectionEntryPoint.from(requireNotNull(context)).selectAccount(account)
                        break
                    }
                }
            }

            false
        }

        intentChain.add { intent ->
            val searchText = IntentExtractor.extractSearchText(intent)

            if (searchText != null || IntentExtractor.isStartVoiceCommand(intent)) {
                val searchPresenter = SearchEntryPoint.from(requireNotNull(context))
                if (IntentExtractor.isInstantPlayCommand(intent)) {
                    searchPresenter.startPlay(searchText)
                } else {
                    searchPresenter.startSearch(searchText)
                }
                return@add true
            }

            false
        }

        intentChain.add { intent ->
            var channelId: String? = null

            try {
                channelId = IntentExtractor.extractChannelId(intent)
            } catch (e: IllegalArgumentException) {
                MessageHelpers.showLongMessage(context, e.message)
            }

            if (channelId != null) {
                val channelPresenter = ChannelEntryPoint.from(context)
                channelPresenter.openChannel(channelId)
                return@add true
            }

            false
        }

        intentChain.add { intent ->
            val playlistId = IntentExtractor.extractPlaylistId(intent)

            if (playlistId != null) {
                val video = Video()
                video.playlistId = playlistId
                ChannelUploadsEntryPoint.from(requireNotNull(context)).openChannel(video)
                return@add true
            }

            false
        }

        // A sign-in page with its code (e.g. the app's own sign-in QR code, opened on this device): the code is entered or approved on
        // another device, the sign-in screen shows a new one to do it with (4Z0TV6X2 #1, #2: two codes were played as videos)
        intentChain.add { intent ->
            if (IntentExtractor.isSignInUrl(intent)) {
                yTSignInPresenter.also { it.context = context }.start()
                return@add true
            }

            false
        }

        // Should come after playlist
        intentChain.add { intent ->
            val videoId = IntentExtractor.extractVideoId(intent)

            if (videoId != null) {
                val timeMs = IntentExtractor.extractVideoTimeMs(intent)
                val playbackPresenter = PlaybackEntryPoint.from(requireNotNull(context))

                // Something is playing (or paused) in the player: queue it instead of replacing it
                if (IntentExtractor.isAddToQueueIntent(intent) && playbackPresenter.view != null && playbackPresenter.videoProp != null) {
                    addToPlaybackQueue(videoId, timeMs)
                    return@add true
                }

                // What the video's fetch waits for (the TV poToken, the player's data) is got ready from now, not once the player
                // screen is up (see MediaServiceManager#warmUpPlaybackForLink)
                serviceManager.warmUpPlaybackForLink(videoId)
                val finishOnEnded = IntentExtractor.hasFinishOnEndedFlag(intent)
                val incognito = IntentExtractor.isIncognitoIntent(intent)
                playbackPresenter.openVideo(videoId, finishOnEnded, timeMs, incognito)

                enablePlayerOnlyModeIfNeeded(intent)

                return@add true
            }

            false
        }

        // NOTE: doesn't work very well. E.g. there's problems with focus or conflicts with 'boot to' section option.
        intentChain.add { intent ->
            if (!generalData.isSelectChannelSectionEnabled) {
                return@add false
            }

            var sectionId = -1

            // ATV channel icon clicked
            if (IntentExtractor.isSubscriptionsUrl(intent)) {
                sectionId = MediaGroup.TYPE_SUBSCRIPTIONS
            } else if (IntentExtractor.isHistoryUrl(intent)) {
                sectionId = MediaGroup.TYPE_HISTORY
            } else if (IntentExtractor.isRecommendedUrl(intent)) {
                sectionId = MediaGroup.TYPE_HOME
            } else if (IntentExtractor.isMyVideosUrl(intent)) {
                sectionId = MediaGroup.TYPE_MY_VIDEOS
            }

            if (sectionId != -1) {
                viewManager.startDefaultView() // Nvidia Shield fix
                BrowseEntryPoint.from(context).selectSection(sectionId)

                return@add true
            }

            false
        }

        // Should come last
        intentChain.add { intent ->
            val viewManager = viewManager
            if (view?.isNavigationHost() != true) {
                viewManager.startDefaultView()
            }

            // For debug purpose when using ATV bridge.
            if (IntentExtractor.hasData(intent) && !IntentExtractor.isATVChannelUrl(intent) && !IntentExtractor.isRootUrl(intent)) {
                MessageHelpers.showLongMessage(context, String.format("Can't process intent: %s", Helpers.toString(intent)))
            }

            true
        }
    }

    fun applyNewIntent(intent: Intent?) {
        if (intent != null) {
            val oldBridgeName = bridgePackageNameValue
            bridgePackageNameValue = intent.getStringExtra("bridge_package_name")
            if (!Helpers.equals(oldBridgeName, bridgePackageNameValue)) {
                updateBadgeIcon()
            }
        }

        isLaunchIntent = !isIntentApplied
        isIntentApplied = true

        for (processor in intentChain) {
            if (processor.process(intent)) {
                break
            }
        }

        isLaunchIntent = false
    }

    /**
     * Appends the video to the playback queue. Title and author are fetched in the background so the queue dialog can show them.
     */
    private fun addToPlaybackQueue(videoId: String, timeMs: Long) {
        val video = requireNotNull(Video.from(videoId))
        video.fromQueue = true
        video.isQueued = true
        video.pendingPosMs = timeMs
        Playlist.instance.add(video)

        val context = requireNotNull(context)
        val added = context.getString(R.string.added_to_playback_queue)

        Coroutines.execute(
            YouTubeServiceManager.instance.mediaItemService.getMetadataObserve(videoId),
            { metadata ->
                video.title = requireNotNull(metadata).title
                video.author = requireNotNull(metadata).author
                MessageHelpers.showMessage(context, String.format("%s: %s", video.title, added))
            },
            { _ -> MessageHelpers.showMessage(context, added) }
        )
    }

    private fun enablePlayerOnlyModeIfNeeded(intent: Intent?) {
        val viewManager = viewManager

        val isATVIntent = IntentExtractor.isATVIntent(intent)
        // An intent that waited for the player's window: as it came (see releasePlayerDisplayMode)
        val isTopViewVisible = wasTopViewVisible ?: viewManager.isTopViewVisible()
        val isExternalIntent = !isATVIntent && !isTopViewVisible

        viewManager.enablePlayerOnlyMode(
            (isATVIntent && generalData.isReturnToLauncherEnabled) || isExternalIntent
        )
    }

    private fun updateBadgeIcon() {
        val browseView: BrowseView? = BrowseEntryPoint.from(context).view

        if (browseView != null) {
            browseView.updateBadge()
        }
    }

    companion object {
        private const val TAG = "SplashPresenter"
        private const val APP_INIT_DELAY_MS = 10_000L

        /**
         * The longest wait for the frame that lays out the player's window (see runPerViewTasksAfterLayout): it took up to 0.4 s on a
         * Shield and 0.75 s on an onn 4K Pro, while the display switched modes
         */
        private const val LAYOUT_TIMEOUT_MS = 1_500L

        private var runOnce = false

        /**
         * The process has had an intent: the next one didn't start it
         */
        private var isIntentApplied = false
    }
}
