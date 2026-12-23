package com.campsite1191.cove.media.youtubeapi.channelgroups.models

import com.campsite1191.cove.media.googleapi.youtubedata3.impl.ItemMetadata
import com.campsite1191.cove.media.googlecommon.common.helpers.ServiceHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ItemGroup.Item
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.youtubeapi.videocategory.VideoCategoryService
import com.campsite1191.cove.util.helpers.DateHelper
import com.campsite1191.cove.util.helpers.Helpers

private const val ITEM_DELIM = "&ci;"
private const val VIDEO_THUMBNAIL_URL = "https://i.ytimg.com/vi/%s/hqdefault.jpg"

internal data class ItemImpl constructor(
    override val channelId: String? = null,
    override val title: String? = null,
    private val iconUrlValue: String? = null,
    override val videoId: String? = null,
    override val subtitle: CharSequence? = null,
    override val badge: String? = null,
    override val likeCount: Int = -1,
    /**
     * The publish time (ms) of the video, -1 when it isn't known. The age on its card comes from it, not from [subtitle], whose
     * age (e.g. "2 minutes ago") and view count are the ones of the time it was saved (see PlaylistItemInfo).
     */
    val publishedMs: Long = -1,
    /**
     * The channel's name, for the card along with the age. Null when it isn't known: the card shows [subtitle] then.
     */
    val author: String? = null
) : Item {
    /**
     * A video kept without an image (e.g. added to a playlist of this device from the player, or a link of a playlists file) has the
     * thumbnail it has now, there as long as the video is (as the app's cards fall back to, see CardImageUrls). Its playlist's card in
     * the Playlists section, which has no video of its own, takes its first video's (see BrowseServiceWrapper.getCachedPlaylists).
     * The item is saved as it came, without it (see toString).
     */
    override val iconUrl: String? get() = iconUrlValue ?: videoId?.let { String.format(VIDEO_THUMBNAIL_URL, it) }

    override fun toString(): String = Helpers.merge(ITEM_DELIM, title, iconUrl, channelId, videoId, subtitle, badge, likeCount, publishedMs, author)

    override fun equals(other: Any?): Boolean {
        if (other is Item) {
            return other.channelId == channelId && other.videoId == videoId
        }

        return super.equals(other)
    }

    override fun hashCode(): Int = super.hashCode()

    companion object {
        fun fromString(spec: String?): Item? {
            if (spec == null) {
                return null
            }

            val split = Helpers.split(spec, ITEM_DELIM)

            val title = Helpers.parseStr(split, 0)
            val groupIconUrl = Helpers.parseStr(split, 1)
            val channelId = Helpers.parseStr(split, 2)
            val videoId = Helpers.parseStr(split, 3)
            val subtitle = Helpers.parseStr(split, 4)
            val badge = Helpers.parseStr(split, 5)
            val likeCount = Helpers.parseInt(split, 6, -1)
            // Saved before they were kept: not there
            val publishedMs = Helpers.parseLong(split, 7, -1)
            val author = Helpers.parseStr(split, 8)

            if (channelId == null && videoId == null) {
                return null
            }

            return ItemImpl(channelId, title, groupIconUrl, videoId, subtitle, badge, likeCount, publishedMs, author)
        }

        fun fromMetadata(metadata: ItemMetadata): Item {
            val secondTitle = ServiceHelper.createInfo(metadata.channelTitle, DateHelper.toShortDate(metadata.publishedAt, true, true, false))
            val badge = ServiceHelper.convertIsoDurationToHHMMSS(metadata.durationIso)
            return ItemImpl(
                metadata.channelId,
                metadata.title,
                metadata.cardImageUrl,
                metadata.videoId,
                secondTitle,
                badge,
                publishedMs = metadata.publishedAt?.let { VideoCategoryService.parseDateMs(it) } ?: -1,
                author = metadata.channelTitle
            )
        }

        fun fromMediaItem(mediaItem: MediaItem): Item = ItemImpl(
            mediaItem.channelId,
            mediaItem.title,
            mediaItem.cardImageUrl,
            mediaItem.videoId,
            mediaItem.secondTitle,
            mediaItem.badgeText,
            author = mediaItem.author
        )
    }
}
