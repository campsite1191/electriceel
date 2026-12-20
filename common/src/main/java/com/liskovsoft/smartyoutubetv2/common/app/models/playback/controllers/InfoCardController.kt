package com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers

import android.os.SystemClock
import android.util.Log
import androidx.annotation.Nullable
import com.liskovsoft.mediaserviceinterfaces.data.InfoCardItem
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.sharedutils.rx.RxHelper
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.BasePlayerController
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView
import com.liskovsoft.smartyoutubetv2.common.prefs.InfoCardData
import com.liskovsoft.smartyoutubetv2.common.prefs.common.DataChangeBase.OnDataChange
import com.liskovsoft.smartyoutubetv2.common.utils.Utils
import io.reactivex.disposables.Disposable
import java.util.HashSet
import java.util.concurrent.TimeUnit

/**
 * Shows the cards a creator puts partway through a video (YouTube's info cards), if enabled (see InfoCardData): each one's teaser,
 * for five seconds from when playback reaches the card (see TeaserTimer). Up picks it while it shows.<br/>
 * The cards are asked of the web client once the video is loaded (see MediaItemService#getInfoCardsObserve): none of the player's
 * clients sends them.<br/>
 * None in Child mode: like the suggestions, the cards lead to other videos and channels. None on live streams and shorts.
 */
class InfoCardController : BasePlayerController(), OnDataChange {
    private var mData: InfoCardData? = null
    private var mVideoId: String? = null

    // Of mVideoId, null while not known
    @Nullable
    private var mItems: List<InfoCardItem>? = null
    private var mIsFetchStarted = false

    @Nullable
    private var mShown: InfoCardItem? = null

    // Of mVideoId
    private var mTeaserTimer = TeaserTimer()
    private var mPollAction: Disposable? = null
    private var mFetchAction: Disposable? = null

    override fun onInit() {
        mData = InfoCardData.instance(getContext())
        mData?.setOnChange(this)
    }

    override fun onNewVideo(item: Video?) {
        // Till the new one is loaded: the player still tells the position of the video before
        stopPolling()
        // The card of the video before goes at once, e.g. after a click on it
        show(null)
    }

    override fun onVideoLoaded(item: Video?) {
        if (item != null && !Helpers.equals(mVideoId, item.videoId)) {
            reset(item.videoId)
        }

        startPolling()
    }

    override fun onEngineReleased() {
        stopPolling()
        show(null)
    }

    override fun onDataChange() {
        startPolling()
    }

    override fun onInfoCardClicked(item: InfoCardItem?) {
        if (item == null) {
            return
        }

        if (item.getType() == InfoCardItem.TYPE_LINK) {
            Utils.openLink(getContext(), item.getUrl())
            return
        }

        // As a suggestion: a video plays (in its playlist), a channel or a playlist page opens
        val video = toVideo(item)

        if (video != null) {
            getMainController()?.onSuggestionItemClicked(video)
        }
    }

    /**
     * Of the video loaded (see onVideoLoaded): live and shorts are known from its formats by then
     */
    private fun isEnabled(): Boolean {
        val video = getVideo() ?: return false
        val data = mData ?: return false

        return !video.isLive && !video.isShorts && !video.belongsToShortsGroup() && data.isShowEnabled &&
                !getGeneralData().isChildModeEnabled() && !isEmbedPlayer()
    }

    private fun reset(videoId: String?) {
        RxHelper.disposeActions(mFetchAction)
        mVideoId = videoId
        mItems = null
        mIsFetchStarted = false
        mTeaserTimer = TeaserTimer()
    }

    /**
     * Once the video is loaded (see onVideoLoaded): before, the player tells the position of the video before. The cards are asked for
     * then, the first time.
     */
    private fun startPolling() {
        stopPolling()

        // Not outside the player (e.g. the setting changed with the account): the next video starts it
        val player = getPlayer()
        val items = mItems

        if (player == null || !player.isEngineInitialized() || !isEnabled() || mVideoId == null ||
            (items != null && items.isEmpty())
        ) {
            show(null)
            return
        }

        if (mItems == null) {
            fetch()
        }

        mPollAction = RxHelper.interval(POLL_INTERVAL_MS, TimeUnit.MILLISECONDS)
            .subscribe({ update() }, { error -> Log.e(TAG, String.format("Poll error: %s", error.message)) })
        update()
    }

    private fun stopPolling() {
        RxHelper.disposeActions(mPollAction)
    }

    private fun isPolling(): Boolean {
        val action = mPollAction
        return action != null && !action.isDisposed
    }

    private fun update() {
        val player: PlaybackView = getPlayer() ?: return
        val video: Video = getVideo() ?: return

        // The player may still play the video before while the next one loads
        if (!Helpers.equals(video.videoId, mVideoId)) {
            return
        }

        val items = mItems ?: return

        val positionMs = player.getPositionMs()
        val item = mTeaserTimer.update(items, positionMs, SystemClock.elapsedRealtime(), player.isInfoCardShown())
        show(item)
    }

    private fun fetch() {
        if (mIsFetchStarted) {
            return
        }

        mIsFetchStarted = true
        val videoId = mVideoId

        mFetchAction = getMediaItemService().getInfoCardsObserve(videoId)
            .subscribe(
                { items ->
                    if (!Helpers.equals(videoId, mVideoId)) {
                        return@subscribe
                    }

                    val cards = filterCards(items)
                    mItems = cards
                    Log.d(TAG, String.format("%s: %s info cards", videoId, cards.size))

                    if (cards.isEmpty()) {
                        stopPolling()
                    } else if (isPolling()) {
                        // Not once it stopped meanwhile (e.g. the setting turned off): nothing would hide the teaser
                        update()
                    }
                },
                { error ->
                    Log.e(TAG, String.format("%s: can't load the info cards: %s", videoId, error.message))

                    if (Helpers.equals(videoId, mVideoId)) {
                        mItems = emptyList()
                        stopPolling()
                    }
                }
            )
    }

    private fun show(@Nullable item: InfoCardItem?) {
        if (item === mShown) {
            return
        }

        mShown = item

        getPlayer()?.setInfoCard(item)
    }

    /**
     * Which card's teaser is on the screen. It shows once playback reaches the card, for [InfoCardController.SHOW_MS] of real
     * time: the same at any playback speed, where YouTube's time for it is the video's. Only the time it can be seen counts: one that
     * comes while the controls are up (e.g. right after a seek) gets its whole time once they're gone.<br/>
     * It doesn't come back while the position is still where YouTube would show it (e.g. paused on it), only when played into again
     * (e.g. after a seek back). It goes early when the video goes back before the card or past its end. Of two at once, the one that
     * started last.
     */
    class TeaserTimer {
        // The cards shown since the position came where YouTube shows their teaser
        private val mShownItems = HashSet<InfoCardItem>()

        @Nullable
        private var mItem: InfoCardItem? = null

        // How long mItem's teaser could be seen so far, and when that was last counted
        private var mSeenMs = 0L
        private var mCountedAtMs = 0L

        /**
         * @param nowMs real time, e.g. SystemClock#elapsedRealtime
         * @param isSeen whether the teaser on the screen can be seen: its time only counts then, not while e.g. the controls hide it
         */
        @Nullable
        fun update(items: List<InfoCardItem>, positionMs: Long, nowMs: Long, isSeen: Boolean): InfoCardItem? {
            var latest: InfoCardItem? = null
            var hasNew = false

            for (item in items) {
                if (!isTeaserTime(item, positionMs)) {
                    // Played into again, it shows again
                    mShownItems.remove(item)
                    continue
                }

                if (mShownItems.add(item)) {
                    hasNew = true
                }

                if (latest == null || item.getStartMs() > latest!!.getStartMs()) {
                    latest = item
                }
            }

            val shownItem = mItem

            if (hasNew) {
                mItem = latest
                mSeenMs = 0
                mCountedAtMs = nowMs
            } else if (shownItem != null) {
                if (isSeen) {
                    mSeenMs += nowMs - mCountedAtMs
                }

                mCountedAtMs = nowMs

                if (mSeenMs >= SHOW_MS || !isActive(shownItem, positionMs)) {
                    mItem = null
                }
            }

            return mItem
        }

        /**
         * Where YouTube shows the card's teaser, on the video's time: from its start for the teaser's time, not past its end
         */
        private fun isTeaserTime(item: InfoCardItem, positionMs: Long): Boolean {
            var endMs = item.getStartMs() + item.getTeaserDurationMs()

            if (item.getEndMs() >= 0) {
                endMs = Math.min(endMs, item.getEndMs())
            }

            return positionMs >= item.getStartMs() && positionMs < endMs
        }

        /**
         * Started and not over
         */
        private fun isActive(item: InfoCardItem, positionMs: Long): Boolean =
            positionMs >= item.getStartMs() && (item.getEndMs() < 0 || positionMs < item.getEndMs())
    }

    companion object {
        private val TAG = InfoCardController::class.java.simpleName
        private const val POLL_INTERVAL_MS = 500L

        /**
         * How long a teaser stays on the screen, in real time (see TeaserTimer)
         */
        const val SHOW_MS = 5_000L

        /**
         * The cards that can be shown and opened: a known kind, with where they go and a teaser at a time
         */
        @JvmStatic
        fun filterCards(@Nullable items: List<InfoCardItem>?): List<InfoCardItem> {
            val result = ArrayList<InfoCardItem>()

            if (items == null) {
                return result
            }

            for (item in items) {
                if (item != null && hasTarget(item) && item.getStartMs() >= 0 && item.getTeaserDurationMs() > 0) {
                    result.add(item)
                }
            }

            return result
        }

        private fun hasTarget(item: InfoCardItem): Boolean = when (item.getType()) {
            InfoCardItem.TYPE_VIDEO -> item.getVideoId() != null
            InfoCardItem.TYPE_PLAYLIST -> item.getVideoId() != null || item.getPlaylistId() != null
            InfoCardItem.TYPE_CHANNEL -> item.getChannelId() != null
            InfoCardItem.TYPE_LINK -> item.getUrl() != null
            else -> false
        }

        /**
         * The card as a suggestion would be: a video (in its playlist), a playlist page or a channel
         */
        @Nullable
        @JvmStatic
        fun toVideo(item: InfoCardItem): Video? {
            val video = Video()
            video.title = item.getTitle()
            video.cardImageUrl = item.getImageUrl()

            when (item.getType()) {
                InfoCardItem.TYPE_VIDEO, InfoCardItem.TYPE_PLAYLIST -> {
                    video.videoId = item.getVideoId()
                    video.playlistId = item.getPlaylistId()
                }
                InfoCardItem.TYPE_CHANNEL -> video.channelId = item.getChannelId()
                else -> return null
            }

            return video
        }
    }
}
