package com.campsite1191.cove.media.youtubeapi.formatbuilders.hlsbuilder

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaFormat
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.media.youtubeapi.formatbuilders.mpdbuilder.MediaFormatComparator
import com.campsite1191.cove.media.youtubeapi.formatbuilders.utils.MediaFormatUtils
import java.util.TreeSet

class YouTubeUrlListBuilder(formatInfo: MediaItemFormatInfo) : UrlListBuilder {
    private val videos: MutableSet<MediaFormat>
    private val info: MediaItemFormatInfo = formatInfo

    init {
        val comp = MediaFormatComparator(MediaFormatComparator.ORDER_ASCENDANT)
        videos = TreeSet(comp)
    }

    override fun append(mediaItem: MediaFormat) {
        if (!MediaFormatUtils.isDash(mediaItem)) {
            videos.add(mediaItem)
        }
    }

    override fun isEmpty(): Boolean = videos.isEmpty()

    override fun buildUriList(): List<String>? {
        if (!info.containsUrlFormats()) {
            return null
        }

        val list: MutableList<String> = ArrayList()

        // Put hq items on top.
        // Note, hq items sometimes cannot be played.
        for (item in videos) {
            list.add(0, requireNotNull(item.url))
        }

        return list
    }

    companion object {
        fun from(formatInfo: MediaItemFormatInfo): UrlListBuilder {
            val builder: UrlListBuilder = YouTubeUrlListBuilder(formatInfo)

            if (formatInfo.containsUrlFormats()) {
                for (format in requireNotNull(formatInfo.urlFormats)) {
                    builder.append(format)
                }
            }

            return builder
        }
    }
}
