package com.liskovsoft.youtubeapi.formatbuilders.hlsbuilder

import com.liskovsoft.mediaserviceinterfaces.data.MediaFormat
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.liskovsoft.youtubeapi.formatbuilders.mpdbuilder.MediaFormatComparator
import com.liskovsoft.youtubeapi.formatbuilders.utils.MediaFormatUtils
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
            list.add(0, item.getUrl()!!)
        }

        return list
    }

    companion object {
        @JvmStatic
        fun from(formatInfo: MediaItemFormatInfo): UrlListBuilder {
            val builder: UrlListBuilder = YouTubeUrlListBuilder(formatInfo)

            if (formatInfo.containsUrlFormats()) {
                for (format in formatInfo.getUrlFormats()!!) {
                    builder.append(format)
                }
            }

            return builder
        }
    }
}
