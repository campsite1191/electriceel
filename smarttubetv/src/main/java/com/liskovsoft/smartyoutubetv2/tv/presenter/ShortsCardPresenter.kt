package com.liskovsoft.smartyoutubetv2.tv.presenter

import android.content.Context
import android.util.Pair
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData
import com.liskovsoft.smartyoutubetv2.common.utils.ClickbaitRemover
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.GridFragmentHelper
import java.util.regex.Pattern

class ShortsCardPresenter : VideoCardPresenter() {
    // A landscape thumbnail of YouTube's (e.g. "sd2.jpg" of a short of a playlist: 4:3 with black sides),
    // or the first frame of the video, which the shorts of the Shorts section come with rather than the thumbnail (see BrowseService2.getShortsWeb).
    // A short of a row of videos has "hq720.jpg" or, when its thumbnail is another one of YouTube's, "hq720_2.jpg" (group 2: the "2").
    private val replacedThumb = Pattern.compile(
        "^(https://i\\.ytimg\\.com/vi/[^/]+/)(?:(?:sd|hq|mq)(?:default|[123])|hq720(?:_(\\d+))?|frame0)\\.jpg(?:\\?.*)?$"
    )
    // The vertical thumbnail in full size (e.g. 1080x1920): only the urls YouTube signs are resized.
    // The one of "hq720_2.jpg" is "oar2.jpg": that short has no "oardefault.jpg".
    private val originalThumbUrl = Pattern.compile("/oar(?:default|\\d+)\\.jpg$")

    /**
     * The vertical thumbnail of the short rather than a landscape one or a frame, unless frames are picked as thumbnails (see ClickbaitRemover).
     * When it doesn't load, the card shows the original. The ones that aren't there (e.g. of a sixth of the shorts of the Shorts section)
     * aren't asked for again (see CardImageUrls), so their cards show the original straight away from then on.
     */
    override fun getCardImageUrl(video: Video, thumbQuality: Int): String? {
        val url = super.getCardImageUrl(video, thumbQuality)
        val matcher = if (url != null && thumbQuality == ClickbaitRemover.THUMB_QUALITY_DEFAULT) replacedThumb.matcher(url) else null
        val thumbUrl = if (matcher != null && matcher.matches()) {
            matcher.group(1) + (matcher.group(2)?.let { "oar$it.jpg" } ?: ORIGINAL_THUMB)
        } else {
            null
        }

        return thumbUrl ?: url
    }

    /**
     * Only the card's size of the full size thumbnail (100 KB to 1 MB) is kept, so it doesn't push the other images out of the small cache
     */
    override fun getDiskCacheStrategy(url: String?): DiskCacheStrategy {
        return if (url != null && originalThumbUrl.matcher(url).find()) DiskCacheStrategy.RESOURCE else super.getDiskCacheStrategy(url)
    }

    override fun getCardDimensPx(context: Context): Pair<Int, Int> {
        return GridFragmentHelper.getCardDimensPx(
            context, R.dimen.shorts_card_width, R.dimen.shorts_card_height,
            MainUIData.instance(context).videoGridScale
        )
    }

    private companion object {
        private const val ORIGINAL_THUMB = "oardefault.jpg"
    }
}
