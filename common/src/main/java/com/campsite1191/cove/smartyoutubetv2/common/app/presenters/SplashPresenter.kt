package com.campsite1191.cove.smartyoutubetv2.common.app.presenters

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.util.Log
import android.view.Choreographer
import androidx.annotation.Nullable
import com.campsite1191.cove.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.sharedutils.helpers.DeviceHelpers
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.sharedutils.helpers.MessageHelpers
import com.campsite1191.cove.sharedutils.prefs.GlobalPreferences
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Playlist
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.service.VideoStateService
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.AccountSelectionPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.views.BrowseView
import com.campsite1191.cove.smartyoutubetv2.common.app.views.SplashView
import com.campsite1191.cove.smartyoutubetv2.common.app.views.ViewManager
import com.campsite1191.cove.smartyoutubetv2.common.autoframerate.AutoFrameRateHelper
import com.campsite1191.cove.smartyoutubetv2.common.misc.AiSListManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.BlockedChannelResolver
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager
import com.campsite1191.cove.smartyoutubetv2.common.prefs.AccountsData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.GeneralData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.HideContentData
import com.campsite1191.cove.smartyoutubetv2.common.utils.IntentExtractor
import com.campsite1191.cove.smartyoutubetv2.common.utils.PasswordDialog
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils
import com.campsite1191.cove.youtubeapi.service.YouTubeServiceManager
import java.util.ArrayList

class SplashPresenter private constructor(context: Context?) : BasePresenter<SplashView>(context) {
    private var mRunPerInstance = false

    /**
     * The intent processed is the one the process was started with
     */
    private var mIsLaunchIntent = false
    private val mIntentChain: MutableList<IntentProcessor> = ArrayList()
    private var mBridgePackageName: String? = null
    private val mRunBackgroundTasks = Runnable { runBackgroundTasks() }
    private val mRunPendingPerViewTasks = Runnable { runPendingPerViewTasks() }

    /**
     * The intent waits for the player's window to be laid out (see runPerViewTasksAfterLayout)
     */
    private var mIsPerViewTasksPending = false

    /**
     * Whether the app's screen was visible as the intent that waits came, null when none waits (see enablePlayerOnlyModeIfNeeded)
     */
    @Nullable
    private var mWasTopViewVisible: Boolean? = null

    private fun interface IntentProcessor {
        fun process(intent: Intent?): Boolean
    }

    override fun onViewInitialized() {
        if (view == null) {
            return
        }

        Utils.cancelFinishTheApp(context!!)

        runOnceTasks()
        runPerInstanceTasks()

        if (mIsPerViewTasksPending) {
            // An intent waits for the player's window: this one is the view's newest, and is the one opened then
            return
        }

        if (releasePlayerDisplayMode(view!!.newIntent)) {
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

        val playbackPresenter = PlaybackPresenter.instance(context)

        if (!AutoFrameRateHelper.instance(null).releaseMode(ViewManager.getMotherActivity(playbackPresenter.view))) {
            return false
        }

        // As the link came: the wait may change it
        mWasTopViewVisible = getViewManager().isTopViewVisible()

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

        val playbackPresenter = PlaybackPresenter.instance(context)

        // Queued: the video playing goes on, in its mode
        return !(IntentExtractor.isAddToQueueIntent(intent) && playbackPresenter.view != null && playbackPresenter.getVideo() != null)
    }

    /**
     * FIX: the player's window takes the release of its mode (see releasePlayerDisplayMode) with its next layout. Android 11 showed
     * the window again with the old mode when the player was brought back before that: a Shield set 4 modes rather than 3 (the
     * default, the old video's, the default, the new video's). The frame's layout comes after its callbacks, so the link is
     * opened by a message posted from one: 2 mode sets.
     */
    private fun runPerViewTasksAfterLayout() {
        mIsPerViewTasksPending = true

        Choreographer.getInstance().postFrameCallback { Utils.post(mRunPendingPerViewTasks) }
        // No frame (e.g. a display that stalls on a mode switch): the link is opened all the same
        Utils.postDelayed(mRunPendingPerViewTasks, LAYOUT_TIMEOUT_MS)
    }

    private fun runPendingPerViewTasks() {
        Utils.removeCallbacks(mRunPendingPerViewTasks)

        if (!mIsPerViewTasksPending) {
            return
        }

        mIsPerViewTasksPending = false

        if (view != null) {
            runPerViewTasks()
        }

        mWasTopViewVisible = null
    }

    private fun runOnceTasks() {
        if (!sRunOnce) {
            sRunOnce = true
            // The first video's default formats ask for the codecs' support on the main thread: the device's codec list, slow to build,
            // is built here in the background instead (a link that opens a video at once may still wait for it, not longer)
            RxHelper.runAsync { DeviceHelpers.prefetchCodecCapabilities() }
            initGlobalPrefs()
            initHideContentData()
            initVideoStateService()
            initAiSList()
        }
    }

    private fun runPerInstanceTasks() {
        if (!mRunPerInstance) {
            mRunPerInstance = true
            Utils.postDelayed(mRunBackgroundTasks, APP_INIT_DELAY_MS)
            initIntentChain()
        }
    }

    private fun runPerViewTasks() {
        applyNewIntent(view!!.newIntent)

        showAccountSelectionIfNeeded() // should be placed after Intent chain
        checkAccountPassword()
    }

    private fun runBackgroundTasks() {
        YouTubeServiceManager.instance().refreshCacheIfNeeded() // warm up player engine
        val context = context
        if (context != null) {
            // The blocked channels without an id (e.g. blocked by a version before the ids) get it, the avatars are found
            BlockedChannelResolver.instance(context.applicationContext).resolve()
        }
    }

    private fun showAccountSelectionIfNeeded() {
        AccountSelectionPresenter.instance(context!!).show()
    }

    private fun checkAccountPassword() {
        val data = AccountsData.instance(context)
        // Block even if the password was accepted before
        if (data.accountPassword != null) {
            data.setPasswordAccepted(false)
            PlaybackPresenter.instance(context).forceFinish()
            BrowsePresenter.instance(context).updateSections()
        }
    }

    private fun initVideoStateService() {
        val context = context
        if (context != null) {
            VideoStateService.instance(context)
        }
    }

    private fun initAiSList() {
        // Load cached lists early so the first Home rows are filtered
        AiSListManager.instance(context)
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
            GlobalPreferences.instance(context)
        }
    }

    /**
     * Before an account change: it puts the account's hidden content and Shorts quick toggle in use
     */
    private fun initHideContentData() {
        val context = context
        if (context != null) {
            HideContentData.instance(context)
        }
    }

    fun getBridgePackageName(): String? = mBridgePackageName

    private fun initIntentChain() {
        mIntentChain.add { intent ->
            val accountName = IntentExtractor.extractAccountName(intent)

            if (accountName != null) {
                val accounts = getSignInService().getAccounts()
                for (account in accounts) {
                    if (Helpers.equals(account.name, accountName)) {
                        AccountSelectionPresenter.instance(context!!).selectAccount(account)
                        break
                    }
                }
            }

            false
        }

        mIntentChain.add { intent ->
            val searchText = IntentExtractor.extractSearchText(intent)

            if (searchText != null || IntentExtractor.isStartVoiceCommand(intent)) {
                val searchPresenter = SearchPresenter.instance(context)
                if (IntentExtractor.isInstantPlayCommand(intent)) {
                    searchPresenter.startPlay(searchText)
                } else {
                    searchPresenter.startSearch(searchText)
                }
                return@add true
            }

            false
        }

        mIntentChain.add { intent ->
            var channelId: String? = null

            try {
                channelId = IntentExtractor.extractChannelId(intent)
            } catch (e: IllegalArgumentException) {
                MessageHelpers.showLongMessage(context, e.message)
            }

            if (channelId != null) {
                val channelPresenter = ChannelPresenter.instance(context)
                channelPresenter.openChannel(channelId)
                return@add true
            }

            false
        }

        mIntentChain.add { intent ->
            val playlistId = IntentExtractor.extractPlaylistId(intent)

            if (playlistId != null) {
                val video = Video()
                video.playlistId = playlistId
                ChannelUploadsPresenter.instance(context).openChannel(video)
                return@add true
            }

            false
        }

        // A sign-in page with its code (e.g. the app's own sign-in QR code, opened on this device): the code is entered or approved on
        // another device, the sign-in screen shows a new one to do it with (4Z0TV6X2 #1, #2: two codes were played as videos)
        mIntentChain.add { intent ->
            if (IntentExtractor.isSignInUrl(intent)) {
                YTSignInPresenter.instance(context).start()
                return@add true
            }

            false
        }

        // Should come after playlist
        mIntentChain.add { intent ->
            val videoId = IntentExtractor.extractVideoId(intent)

            if (videoId != null) {
                val timeMs = IntentExtractor.extractVideoTimeMs(intent)
                val playbackPresenter = PlaybackPresenter.instance(context)

                // Something is playing (or paused) in the player: queue it instead of replacing it
                if (IntentExtractor.isAddToQueueIntent(intent) && playbackPresenter.view != null && playbackPresenter.getVideo() != null) {
                    addToPlaybackQueue(videoId, timeMs)
                    return@add true
                }

                // What the video's fetch waits for (the TV poToken, the player's data) is got ready from now, not once the player
                // screen is up (see MediaServiceManager#warmUpPlaybackForLink)
                MediaServiceManager.instance().warmUpPlaybackForLink(videoId)
                val finishOnEnded = IntentExtractor.hasFinishOnEndedFlag(intent)
                val incognito = IntentExtractor.isIncognitoIntent(intent)
                playbackPresenter.openVideo(videoId, finishOnEnded, timeMs, incognito)

                enablePlayerOnlyModeIfNeeded(intent)

                return@add true
            }

            false
        }

        // NOTE: doesn't work very well. E.g. there's problems with focus or conflicts with 'boot to' section option.
        mIntentChain.add { intent ->
            if (!GeneralData.instance(context).isSelectChannelSectionEnabled()) {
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
                getViewManager().startDefaultView() // Nvidia Shield fix
                BrowsePresenter.instance(context).selectSection(sectionId)

                return@add true
            }

            false
        }

        // Should come last
        mIntentChain.add { intent ->
            val viewManager = getViewManager()
            viewManager.startDefaultView()

            // For debug purpose when using ATV bridge.
            if (IntentExtractor.hasData(intent) && !IntentExtractor.isATVChannelUrl(intent) && !IntentExtractor.isRootUrl(intent)) {
                MessageHelpers.showLongMessage(context, String.format("Can't process intent: %s", Helpers.toString(intent)))
            }

            true
        }
    }

    fun applyNewIntent(intent: Intent?) {
        if (intent != null) {
            val oldBridgeName = mBridgePackageName
            mBridgePackageName = intent.getStringExtra("bridge_package_name")
            if (!Helpers.equals(oldBridgeName, mBridgePackageName)) {
                updateBadgeIcon()
            }
        }

        mIsLaunchIntent = !sIsIntentApplied
        sIsIntentApplied = true

        for (processor in mIntentChain) {
            if (processor.process(intent)) {
                break
            }
        }

        mIsLaunchIntent = false
    }

    /**
     * Appends the video to the playback queue. Title and author are fetched in the background so the queue dialog can show them.
     */
    private fun addToPlaybackQueue(videoId: String, timeMs: Long) {
        val video = Video.from(videoId)!!
        video.fromQueue = true
        video.isQueued = true
        video.pendingPosMs = timeMs
        Playlist.instance().add(video)

        val context = context!!
        val added = context.getString(R.string.added_to_playback_queue)

        RxHelper.execute(
            YouTubeServiceManager.instance().getMediaItemService().getMetadataObserve(videoId),
            { metadata ->
                video.title = metadata!!.title
                video.author = metadata!!.author
                MessageHelpers.showMessage(context, String.format("%s: %s", video.getTitle(), added))
            },
            { _ -> MessageHelpers.showMessage(context, added) }
        )
    }

    private fun enablePlayerOnlyModeIfNeeded(intent: Intent?) {
        val viewManager = getViewManager()

        val isATVIntent = IntentExtractor.isATVIntent(intent)
        // An intent that waited for the player's window: as it came (see releasePlayerDisplayMode)
        val isTopViewVisible = mWasTopViewVisible ?: viewManager.isTopViewVisible()
        val isExternalIntent = !isATVIntent && !isTopViewVisible

        viewManager.enablePlayerOnlyMode(
            (isATVIntent && GeneralData.instance(context).isReturnToLauncherEnabled()) || isExternalIntent
        )
    }

    private fun updateBadgeIcon() {
        val browseView: BrowseView? = BrowsePresenter.instance(context).view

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

        @SuppressLint("StaticFieldLeak")
        private var sInstance: SplashPresenter? = null
        private var sRunOnce = false

        /**
         * The process has had an intent: the next one didn't start it
         */
        private var sIsIntentApplied = false

        @JvmStatic
        fun instance(context: Context?): SplashPresenter {
            val current = sInstance ?: SplashPresenter(context).also { sInstance = it }

            current.context = context

            return current
        }

        @JvmStatic
        fun unhold() {
            val instance = sInstance
            if (instance != null) {
                Utils.removeCallbacks(instance.mRunBackgroundTasks, instance.mRunPendingPerViewTasks)
            }
            sInstance = null
        }
    }
}
