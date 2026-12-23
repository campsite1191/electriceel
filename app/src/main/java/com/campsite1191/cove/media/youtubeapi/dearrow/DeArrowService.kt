package com.campsite1191.cove.media.youtubeapi.dearrow

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.data.DeArrowData

internal object DeArrowService {
    private val mDeArrowApi = RetrofitHelper.create(DeArrowApi::class.java)

    @JvmStatic
    fun getData(videoId: String?): DeArrowData? {
        if (videoId == null) {
            return null
        }

        val branding = mDeArrowApi.getBranding(videoId)

        return RetrofitHelper.get(branding)?.let {
            object : DeArrowData {
                override val videoId: String get() {
                    return videoId
                }

                override val title: String? get() {
                    // '>' character is used in some titles to tell the DeArrow formatter which words to leave alone
                    // Example: https://sponsor.ajay.app/api/branding?videoID=dtp6b76pMak
                    // https://github.com/yuliskov/MediaServiceCore/pull/9
                    return it.titles?.firstOrNull { !(it?.original ?: false) }?.title?.replace(">", "")
                }

                override val thumbnailUrl: String? get() {
                    return it.thumbnails?.firstOrNull { !(it?.original ?: false) }?.let { "${DeArrowApiHelper.THUMBNAIL_URL}?videoID=$videoId&time=${it.timestamp}" }
                }
            }
        }
    }
}
