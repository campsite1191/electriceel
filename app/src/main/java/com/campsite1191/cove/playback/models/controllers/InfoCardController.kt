package com.campsite1191.cove.playback.models.controllers

import android.os.SystemClock
import android.util.Log
import androidx.annotation.Nullable
import com.campsite1191.cove.config.prefs.InfoCardData
import com.campsite1191.cove.config.prefs.common.DataChangeBase.OnDataChange
import com.campsite1191.cove.di.InfoCardDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.InfoCardItem
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.models.BasePlayerController
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.coroutines.Coroutines.subscribe
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.view.PlaybackView
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Job

/**
 * Shows the cards a creator puts partway through a video (YouTube's info cards), if enabled (see InfoCardData): each one's teaser,
 * for five seconds from when playback reaches the card (see TeaserTimer). Up picks it while it shows.<br/>
 * The cards are asked of the web client once the video is loaded (see MediaItemService#getInfoCardsObserve): none of the player's
 * clients sends them.<br/>
 * None in Child mode: like the suggestions, the cards lead to other videos and channels. None on live streams and shorts.
 */
class InfoCardController :
    BasePlayerController(),
    OnDataChange {
    private var dataValue: InfoCardData? = null
    private var videoIdValue: String? = null

    // Of mVideoId, null while not known
    private var items: List<InfoCardItem>? = null
    private var isFetchStarted = false

    private var shown: InfoCardItem? = null

    // Of mVideoId
    private var teaserTimer = TeaserTimer()
    private var pollAction: Job? = null
    private var fetchAction: Job? = null

    override fun onInit() {
        dataValue = InfoCardDataEntryPoint.from(contextValue)
        dataValue?.registerOnChange(this)
    }

    override fun onNewVideo(item: Video?) {
        // Till the new one is loaded: the player still tells the position of the video before
        stopPolling()
        // The card of the video before goes at once, e.g. after a click on it
        show(null)
    }

    override fun onVideoLoaded(item: Video?) {
        if (item != null && !Helpers.equals(videoIdValue, item.videoId)) {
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

        if (item.type == InfoCardItem.TYPE_LINK) {
            Utils.openLink(contextValue, item.url)
            return
        }

        // As a suggestion: a video plays (in its playlist), a channel or a playlist page opens
        val video = toVideo(item)

        if (video != null) {
            mainController?.onSuggestionItemClicked(video)
        }
    }

    /**
     * Of the video loaded (see onVideoLoaded): live and shorts are known from its formats by then
     */
    private fun isEnabled(): Boolean {
        val video = videoProp ?: return false
        val data = dataValue ?: return false

        return !video.isLive && !video.isShorts && !video.belongsToShortsGroup() && data.isShowEnabled &&
            !generalData.isChildModeEnabled && !isEmbedPlayer()
    }

    private fun reset(videoId: String?) {
        Coroutines.disposeActions(fetchAction)
        videoIdValue = videoId
        items = null
        isFetchStarted = false
        teaserTimer = TeaserTimer()
    }

    /**
     * Once the video is loaded (see onVideoLoaded): before, the player tells the position of the video before. The cards are asked for
     * then, the first time.
     */
    private fun startPolling() {
        stopPolling()

        // Not outside the player (e.g. the setting changed with the account): the next video starts it
        val player = playerProp
        val items = items

        if (player == null || !player.isEngineInitialized() || !isEnabled() || videoIdValue == null ||
            (items != null && items.isEmpty())
        ) {
            show(null)
            return
        }

        if (items == null) {
            fetch()
        }

        pollAction = Coroutines.interval(POLL_INTERVAL_MS, TimeUnit.MILLISECONDS)
            .subscribe({ update() }, { error -> Log.e(TAG, String.format("Poll error: %s", error.message)) })
        update()
    }

    private fun stopPolling() {
        Coroutines.disposeActions(pollAction)
    }

    private fun isPolling(): Boolean {
        val action = pollAction
        return action != null && !action.isActive
    }

    private fun update() {
        val player: PlaybackView = playerProp ?: return
        val video: Video = videoProp ?: return

        // The player may still play the video before while the next one loads
        if (!Helpers.equals(video.videoId, videoIdValue)) {
            return
        }

        val items = items ?: return

        val positionMs = player.positionMsValue
        val item = teaserTimer.update(items, positionMs, SystemClock.elapsedRealtime(), player.isInfoCardShown())
        show(item)
    }

    private fun fetch() {
        if (isFetchStarted) {
            return
        }

        isFetchStarted = true
        val videoId = videoIdValue

        fetchAction = mediaItemService.getInfoCardsObserve(videoId)
            .subscribe(
                { items ->
                    if (!Helpers.equals(videoId, videoIdValue)) {
                        return@subscribe
                    }

                    val cards = filterCards(items)
                    this@InfoCardController.items = cards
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

                    if (Helpers.equals(videoId, videoIdValue)) {
                        items = emptyList()
                        stopPolling()
                    }
                }
            )
    }

    private fun show(item: InfoCardItem?) {
        if (item === shown) {
            return
        }

        shown = item

        playerProp?.updateInfoCard(item)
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
        private val shownItems = HashSet<InfoCardItem>()

        private var itemValue: InfoCardItem? = null

        // How long mItem's teaser could be seen so far, and when that was last counted
        private var seenMs = 0L
        private var countedAtMs = 0L

        /**
         * @param nowMs real time, e.g. SystemClock#elapsedRealtime
         * @param isSeen whether the teaser on the screen can be seen: its time only counts then, not while e.g. the controls hide it
         */
        fun update(items: List<InfoCardItem>, positionMs: Long, nowMs: Long, isSeen: Boolean): InfoCardItem? {
            var latest: InfoCardItem? = null
            var hasNew = false

            for (item in items) {
                if (!isTeaserTime(item, positionMs)) {
                    // Played into again, it shows again
                    shownItems.remove(item)
                    continue
                }

                if (shownItems.add(item)) {
                    hasNew = true
                }

                if (latest == null || item.startMs > requireNotNull(latest).startMs) {
                    latest = item
                }
            }

            val shownItem = itemValue

            if (hasNew) {
                itemValue = latest
                seenMs = 0
                countedAtMs = nowMs
            } else if (shownItem != null) {
                if (isSeen) {
                    seenMs += nowMs - countedAtMs
                }

                countedAtMs = nowMs

                if (seenMs >= SHOW_MS || !isActive(shownItem, positionMs)) {
                    itemValue = null
                }
            }

            return itemValue
        }

        /**
         * Where YouTube shows the card's teaser, on the video's time: from its start for the teaser's time, not past its end
         */
        private fun isTeaserTime(item: InfoCardItem, positionMs: Long): Boolean {
            var endMs = item.startMs + item.teaserDurationMs

            if (item.endMs >= 0) {
                endMs = Math.min(endMs, item.endMs)
            }

            return positionMs >= item.startMs && positionMs < endMs
        }

        /**
         * Started and not over
         */
        private fun isActive(item: InfoCardItem, positionMs: Long): Boolean = positionMs >= item.startMs && (item.endMs < 0 || positionMs < item.endMs)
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
        fun filterCards(items: List<InfoCardItem>?): List<InfoCardItem> {
            val result = ArrayList<InfoCardItem>()

            if (items == null) {
                return result
            }

            for (item in items) {
                if (item != null && hasTarget(item) && item.startMs >= 0 && item.teaserDurationMs > 0) {
                    result.add(item)
                }
            }

            return result
        }

        private fun hasTarget(item: InfoCardItem): Boolean = when (item.type) {
            InfoCardItem.TYPE_VIDEO -> item.videoId != null
            InfoCardItem.TYPE_PLAYLIST -> item.videoId != null || item.playlistId != null
            InfoCardItem.TYPE_CHANNEL -> item.channelId != null
            InfoCardItem.TYPE_LINK -> item.url != null
            else -> false
        }

        /**
         * The card as a suggestion would be: a video (in its playlist), a playlist page or a channel
         */
        fun toVideo(item: InfoCardItem): Video? {
            val video = Video()
            video.title = item.title
            video.cardImageUrl = item.imageUrl

            when (item.type) {
                InfoCardItem.TYPE_VIDEO, InfoCardItem.TYPE_PLAYLIST -> {
                    video.videoId = item.videoId
                    video.playlistId = item.playlistId
                }

                InfoCardItem.TYPE_CHANNEL -> video.channelId = item.channelId

                else -> return null
            }

            return video
        }
    }
}
