package com.campsite1191.cove.util

import androidx.annotation.Nullable

/**
 * The urls a card's image is tried from, in order, and the ones that aren't there (404). Only touched on the main thread (see Coil's listeners).
 */
class CardImageUrls {
    // The thumbnail the video has now: there as long as the video is (480x360, 4:3 like the feed's), unlike the url of the feed,
    // which can be gone, e.g. "sddefault_custom_2.jpg?sqp=...", the variant of a thumbnail test that ended
    private val missingUrls: MutableSet<String> = HashSet()

    /**
     * @param deArrowUrl the DeArrow thumbnail, if one was supplied
     * @param imageUrl the requested image (e.g. a short's vertical thumbnail or a frame)
     * @param originalUrl the url of the feed
     * @param videoId of the video, null for a channel, a chapter...
     * @return each url once, the ones known to be missing left out but the last, so there's always one (null when there's none at all)
     */
    fun get(deArrowUrl: String?, imageUrl: String?, originalUrl: String?, videoId: String?): MutableList<String?> {
        val urls: MutableList<String?> = ArrayList()

        add(urls, deArrowUrl)

        if (videoId != null) {
            for (url in HD_THUMB_URLS) {
                add(urls, url.replace("%s", videoId))
            }
        }

        // Prefer the requested image (e.g. a Short's portrait thumbnail) and the feed only after the standard high-resolution variants.
        add(urls, imageUrl)
        add(urls, originalUrl)

        // A card bound again doesn't wait for the ones that 404. The last is tried anyway: it's the one the card ends with.
        for (i in urls.size - 2 downTo 0) {
            if (missingUrls.contains(urls[i])) {
                urls.removeAt(i)
            }
        }

        if (urls.isEmpty()) {
            urls.add(null) // Coil shows the error image
        }

        return urls
    }

    /**
     * The url isn't there (404): it's left out from now on
     */
    fun markMissing(url: String) {
        missingUrls.add(url)
    }

    companion object {
        // The bigger ones of it, tried first: on a 4K screen the main one is upscaled 2x and more. Each may not be there (an old
        // video has no maxres), so the missing ones are left out from then on (see markMissing).
        private const val MAIN_THUMB_URL = "https://i.ytimg.com/vi/%s/hqdefault.jpg"
        private val HD_THUMB_URLS = arrayOf(
            "https://i.ytimg.com/vi/%s/maxresdefault.jpg", // 1280x720, 16:9, when there's an HD source
            "https://i.ytimg.com/vi/%s/hq720.jpg", // 1280x720, 16:9
            "https://i.ytimg.com/vi/%s/sddefault.jpg", // 640x480, 4:3
            MAIN_THUMB_URL // 480x360, always there
        )

        private fun add(urls: MutableList<String?>, url: String?) {
            if (url != null && !urls.contains(url)) {
                urls.add(url)
            }
        }
    }
}
