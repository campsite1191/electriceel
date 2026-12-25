package com.campsite1191.cove.media.youtubeapi.notifications

import com.campsite1191.cove.util.coroutines.singleThreadExecutor
import com.campsite1191.cove.media.googlecommon.common.converters.json.APP_JSON
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.youtubeapi.browse.BrowseService
import com.campsite1191.cove.media.youtubeapi.browse.BrowseServiceWrapper
import com.campsite1191.cove.media.youtubeapi.browse.ofChannels
import com.campsite1191.cove.media.youtubeapi.common.models.gen.ItemWrapper
import com.campsite1191.cove.media.youtubeapi.common.models.gen.videoIdProp
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup.ItemsMediaGroup
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup.MediaGroupOptions
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServicePrefs
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

/**
 * The videos of the channels with the bell on All, kept between visits so that only the newer ones are read
 * (see BrowseService.getSubscriptions). All of them are read again when a channel is added, and in the background once
 * they're old, as their texts (e.g. "1 day ago") and view counts get old.
 */
internal object NotificationFeed : MediaServicePrefs.ProfileChangeListener {
    const val NOTIFICATION_FEED = "notification_feed"
    private const val FULL_READ_PERIOD_MS = 6 * 60 * 60 * 1_000L

    /**
     * Its own thread: leaving the Notifications doesn't stop it
     */
    private val refreshExecutor: ExecutorService by lazy { singleThreadExecutor("NotificationFeed") }
    private var refreshValue: Future<*>? = null
    private var browseServiceValue: BrowseService = BrowseServiceWrapper

    /**
     * The one of the account, once restored
     */
    @Volatile
    private var feedValue: Feed? = null

    /**
     * Changes with the account, so that a read for another one isn't kept
     */
    @Volatile
    private var profileVersionValue = 0

    /**
     * Read from the stored JSON: any of it can be missing
     * @param fullReadTime when all of them were read: the newer ones have been added since
     */
    @Serializable
    private data class Feed(
        val items: List<ItemWrapper?>? = null,
        val newestVideoIds: List<String>? = null,
        val channelIds: Set<String>? = null,
        val fullReadTime: Long = 0
    )

    init {
        MediaServicePrefs.addListener(this)
    }

    fun getItems(channelIds: Set<String>): MediaGroup? {
        val profileVersion = profileVersionValue
        val feed = feedProp?.takeIf { it.items != null && it.channelIds?.containsAll(channelIds) == true }
        val keptItems = feed?.items.ofChannels(channelIds)

        // Offline: the ones read before
        val result = browseServiceValue.getSubscriptions(channelIds, feed?.newestVideoIds.orEmpty()) ?: return feed?.let { createGroup(keptItems) }

        // The new ones on top of the kept ones. Also when a page failed before reaching them, but then not kept: there can be a gap.
        val items = (if (feed != null && (result.isKnownReached || !result.isComplete)) result.items + keptItems else result.items)
            .distinctBy { it?.videoIdProp ?: it }

        if (result.isComplete && profileVersion == profileVersionValue) {
            val now = System.currentTimeMillis()
            val fullReadTime = if (feed != null && result.isKnownReached) feed.fullReadTime else now

            if (items != feed?.items || result.newestVideoIds != feed.newestVideoIds || channelIds != feed.channelIds) {
                setFeed(feed, Feed(items, result.newestVideoIds, channelIds, fullReadTime))
            }

            // Also when it seems newer than now: the clock was set back since
            if (now - fullReadTime !in 0..FULL_READ_PERIOD_MS) {
                startRefresh(channelIds)
            }
        }

        return createGroup(items)
    }

    /**
     * All of them again, for the next visit
     */
    @Synchronized
    private fun startRefresh(channelIds: Set<String>) {
        if (refreshValue?.isDone == false) {
            return
        }

        refreshValue = refreshExecutor.submit { refresh(channelIds) }
    }

    private fun refresh(channelIds: Set<String>) {
        val profileVersion = profileVersionValue
        val result = browseServiceValue.getSubscriptions(channelIds) ?: return

        if (result.isComplete && profileVersion == profileVersionValue) {
            setFeed(null, Feed(result.items.distinctBy { it?.videoIdProp ?: it }, result.newestVideoIds, channelIds, System.currentTimeMillis()))
        }
    }

    private val feedProp: Feed? get() {
        feedValue?.let { return it }

        val data = MediaServicePrefs.getProfileData(NOTIFICATION_FEED) ?: return null

        return try {
            APP_JSON.decodeFromString<Feed>(data)
        } catch (e: SerializationException) {
            e.printStackTrace()
            null
        }?.also { feedValue = it }
    }

    /**
     * @param base the one the new one was made from: not kept if another one has been kept since, e.g. by a refresh.
     * Null to keep it anyway.
     */
    @Synchronized
    private fun setFeed(base: Feed?, feed: Feed) {
        if (base != null && feedValue !== base) {
            return
        }

        feedValue = feed
        MediaServicePrefs.setProfileData(NOTIFICATION_FEED, APP_JSON.encodeToString(feed))
    }

    private fun createGroup(items: List<ItemWrapper?>): MediaGroup = ItemsMediaGroup(items, MediaGroupOptions.create(MediaGroup.TYPE_NOTIFICATIONS))

    override fun onProfileChanged() {
        profileVersionValue++
        feedValue = null
    }

    fun updateBrowseService(browseService: BrowseService) {
        browseServiceValue = browseService
    }

    /**
     * The refresh started last, if any
     */
    val refresh: Future<*>? get() = refreshValue
}
