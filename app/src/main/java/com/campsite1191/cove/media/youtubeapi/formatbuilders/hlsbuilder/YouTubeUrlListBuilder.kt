package com.campsite1191.cove.media.youtubeapi.formatbuilders.hlsbuilder

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaFormat
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.media.youtubeapi.formatbuilders.mpdbuilder.MediaFormatComparator
import com.campsite1191.cove.media.youtubeapi.formatbuilders.utils.MediaFormatUtils
import java.util.TreeSet

class YouTubeUrlListBuilder(formatInfo: MediaItemFormatInfo) : UrlListBuilder {
    private val mVideos: MutableSet<MediaFormat>
    private val mInfo: MediaItemFormatInfo = formatInfo

    init {
        val comp = MediaFormatComparator(MediaFormatComparator.ORDER_ASCENDANT)
        mVideos = TreeSet(comp)
    }

    override fun append(mediaItem: MediaFormat) {
        if (!MediaFormatUtils.isDash(mediaItem)) {
            mVideos.add(mediaItem)
        }
    }

    override fun isEmpty(): Boolean {
        return mVideos.isEmpty()
    }

    override fun buildUriList(): List<String>? {
        if (!mInfo.containsUrlFormats()) {
            return null
        }

        val list: MutableList<String> = ArrayList()

        // Put hq items on top.
        // Note, hq items sometimes cannot be played.
        for (item in mVideos) {
            list.add(0, item.url!!)
        }

        return list
    }

    companion object {
        @JvmStatic
        fun from(formatInfo: MediaItemFormatInfo): UrlListBuilder {
            val builder: UrlListBuilder = YouTubeUrlListBuilder(formatInfo)

            if (formatInfo.containsUrlFormats()) {
                for (format in formatInfo.urlFormats!!) {
                    builder.append(format)
                }
            }

            return builder
        }
    }
}
