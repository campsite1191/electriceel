package com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers

import android.util.Log
import androidx.annotation.Nullable
import com.liskovsoft.mediaserviceinterfaces.data.EndScreenItem
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.sharedutils.rx.RxHelper
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.BasePlayerController
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView
import com.liskovsoft.smartyoutubetv2.common.prefs.EndScreenData
import com.liskovsoft.smartyoutubetv2.common.prefs.common.DataChangeBase.OnDataChange
import com.liskovsoft.smartyoutubetv2.common.utils.Utils
import io.reactivex.disposables.Disposable
import java.util.concurrent.TimeUnit

/**
 * Shows the end screen the creator put over the last seconds of a video (YouTube's end screen), if enabled (see EndScreenData).<br/>
 * The cards come with the formats when their client sends them. Otherwise they're asked of the web client a minute before the end
 * (see MediaItemService#getEndScreenObserve), so a video left before then costs no request.<br/>
 * Each card shows from its start to its end. One that lasts to the end of the video stays after the video ended (e.g. the playback
 * mode pauses there).<br/>
 * None in Child mode: like the suggestions, the cards lead to other videos and channels. None on live streams and shorts.
 */
class EndScreenController : BasePlayerController(), OnDataChange {
    private var mData: EndScreenData? = null
    private var mVideoId: String? = null
    private var mIsSupported = false

    // Of mVideoId, null while not known
    @Nullable
    private var mItems: List<EndScreenItem>? = null
    private var mIsFetchStarted = false
    private var mShown: List<EndScreenItem> = emptyList()
    private var mPollAction: Disposable? = null
    private var mFetchAction: Disposable? = null

    override fun onInit() {
        mData = EndScreenData.instance(getContext())
        mData?.setOnChange(this)
    }

    override fun onNewVideo(item: Video?) {
        // Till the new one is loaded: the player still tells the position of the video before
        stopPolling()
        // The cards of the video before go at once, e.g. after a click on one of them
        show(emptyList())
    }

    /**
     * Call before the player opens the video
     */
    fun onFormatInfo(video: Video, formatInfo: MediaItemFormatInfo) {
        if (!Helpers.equals(mVideoId, video.videoId)) {
            reset(video.videoId)
        }

        mIsSupported = !formatInfo.isLive() && !video.isLive && !video.isShorts && !video.belongsToShortsGroup()

        val items = formatInfo.getEndScreen()

        // A reload from a client that doesn't send them keeps the ones asked for
        if (items != null) {
            mItems = filterCards(items)
        }
    }

    override fun onVideoLoaded(item: Video?) {
        startPolling()
    }

    override fun onEngineReleased() {
        stopPolling()
        show(emptyList())
    }

    override fun onDataChange() {
        startPolling()
    }

    override fun onEndScreenItemClicked(item: EndScreenItem?) {
        if (item == null) {
            return
        }

        if (item.getType() == EndScreenItem.TYPE_LINK) {
            Utils.openLink(getContext(), item.getUrl())
            return
        }

        // As a suggestion: a video plays (in its playlist), a channel or a playlist page opens
        val video = toVideo(item)

        if (video != null) {
            getMainController()?.onSuggestionItemClicked(video)
        }
    }

    private fun isEnabled(): Boolean {
        val data = mData ?: return false
        return mIsSupported && data.isShowEnabled && !getGeneralData().isChildModeEnabled() && !isEmbedPlayer()
    }

    private fun reset(videoId: String?) {
        RxHelper.disposeActions(mFetchAction)
        mVideoId = videoId
        mItems = null
        mIsFetchStarted = false
        mIsSupported = false
    }

    /**
     * Once the video is loaded (see onVideoLoaded): before, the player tells the position of the video before
     */
    private fun startPolling() {
        stopPolling()

        // Not outside the player (e.g. the setting changed with the account): the next video starts it
        val player = getPlayer()
        val items = mItems

        if (player == null || !player.isEngineInitialized() || !isEnabled() || mVideoId == null ||
            (items != null && items.isEmpty())
        ) {
            show(emptyList())
            return
        }

        mPollAction = RxHelper.interval(POLL_INTERVAL_MS, TimeUnit.MILLISECONDS)
            .subscribe({ update() }, { error -> Log.e(TAG, String.format("Poll error: %s", error.message)) })
        update()
    }

    private fun stopPolling() {
        RxHelper.disposeActions(mPollAction)
    }

    private fun update() {
        val player: PlaybackView = getPlayer() ?: return
        val video: Video = getVideo() ?: return

        // The player may still play the video before while the next one loads
        if (!Helpers.equals(video.videoId, mVideoId)) {
            return
        }

        val durationMs = player.getDurationMs()

        if (durationMs <= 0) {
            return
        }

        val positionMs = player.getPositionMs()

        val items = mItems

        if (items == null) {
            if (positionMs >= durationMs - FETCH_BEFORE_END_MS) {
                fetch()
            }
            return
        }

        show(findShown(items, positionMs, durationMs))
    }

    private fun fetch() {
        if (mIsFetchStarted) {
            return
        }

        mIsFetchStarted = true
        val videoId = mVideoId

        mFetchAction = getMediaItemService().getEndScreenObserve(videoId)
            .subscribe(
                { items ->
                    if (!Helpers.equals(videoId, mVideoId)) {
                        return@subscribe
                    }

                    val cards = filterCards(items)
                    mItems = cards
                    Log.d(TAG, String.format("%s: %s end screen cards", videoId, cards.size))

                    if (cards.isEmpty()) {
                        stopPolling()
                    } else {
                        update()
                    }
                },
                { error ->
                    Log.e(TAG, String.format("%s: can't load the end screen: %s", videoId, error.message))

                    if (Helpers.equals(videoId, mVideoId)) {
                        mItems = emptyList()
                        stopPolling()
                    }
                }
            )
    }

    private fun show(items: List<EndScreenItem>) {
        if (items == mShown) {
            return
        }

        mShown = items

        getPlayer()?.setEndScreen(if (items.isEmpty()) null else items)
    }

    companion object {
        private val TAG = EndScreenController::class.java.simpleName
        private const val POLL_INTERVAL_MS = 500L

        /**
         * The cards start up to 20 s before the end: asked this long before it, they're there in time
         */
        internal const val FETCH_BEFORE_END_MS = 60_000L

        /**
         * A card set to last to the end of the video ends about when the media does: one that ends this close to it stays after the
         * video ended
         */
        internal const val END_MARGIN_MS = 1_000L

        /**
         * The cards on the screen at the position: started and not over. One that lasts to the end of the video isn't over after it.
         */
        @JvmStatic
        fun findShown(items: List<EndScreenItem>, positionMs: Long, durationMs: Long): List<EndScreenItem> {
            val result = ArrayList<EndScreenItem>()

            for (item in items) {
                val isStarted = positionMs >= item.getStartMs()
                val isToTheEnd = item.getEndMs() >= durationMs - END_MARGIN_MS
                val isOver = positionMs >= item.getEndMs() && !isToTheEnd

                if (isStarted && !isOver) {
                    result.add(item)
                }
            }

            return result
        }

        /**
         * The cards that can be shown and opened: a known kind, with where they go, a place on the frame and a time
         */
        @JvmStatic
        fun filterCards(@Nullable items: List<EndScreenItem>?): List<EndScreenItem> {
            val result = ArrayList<EndScreenItem>()

            if (items == null) {
                return result
            }

            for (item in items) {
                if (item != null && hasTarget(item) && item.getWidth() > 0 && item.getAspectRatio() > 0 &&
                    item.getStartMs() >= 0 && item.getEndMs() > item.getStartMs()
                ) {
                    result.add(item)
                }
            }

            return result
        }

        private fun hasTarget(item: EndScreenItem): Boolean = when (item.getType()) {
            EndScreenItem.TYPE_VIDEO -> item.getVideoId() != null
            EndScreenItem.TYPE_PLAYLIST -> item.getVideoId() != null || item.getPlaylistId() != null
            EndScreenItem.TYPE_CHANNEL -> item.getChannelId() != null
            EndScreenItem.TYPE_LINK -> item.getUrl() != null
            else -> false
        }

        /**
         * The card as a suggestion would be: a video (in its playlist), a playlist page or a channel
         */
        @Nullable
        @JvmStatic
        fun toVideo(item: EndScreenItem): Video? {
            val video = Video()
            video.title = item.getTitle()
            video.cardImageUrl = item.getImageUrl()

            when (item.getType()) {
                EndScreenItem.TYPE_VIDEO, EndScreenItem.TYPE_PLAYLIST -> {
                    video.videoId = item.getVideoId()
                    video.playlistId = item.getPlaylistId()
                }
                EndScreenItem.TYPE_CHANNEL -> video.channelId = item.getChannelId()
                else -> return null
            }

            return video
        }
    }
}
