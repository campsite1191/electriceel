package com.campsite1191.cove.ui.modern.compose

import androidx.annotation.Nullable
import coil3.network.HttpException
import com.campsite1191.cove.util.CardImageUrls

/**
 * The images of the cards, shared by the Compose cards (and the modern view card).
 */
object CardImages {
    // The urls the card images are tried from, and the ones that aren't there, of all the cards
    private val imageUrls = CardImageUrls()

    /**
     * The urls the card images are tried from, and the ones that aren't there, of all the cards (of every skin)
     */
    @JvmStatic
    fun getImageUrls(): CardImageUrls {
        return imageUrls
    }

    /**
     * The url isn't there (404): the next one is tried right away from now on (see CardImageUrls)
     */
    @JvmStatic
    fun isNotFound(@Nullable e: Throwable?): Boolean {
        var cause: Throwable? = e
        val seen = HashSet<Throwable>()

        while (cause != null && seen.add(cause)) {
            if (cause is HttpException && cause.response.code == 404) {
                return true
            }
            cause = cause.cause
        }

        return false
    }
}
