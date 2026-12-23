package com.campsite1191.cove.media.youtubeapi.dearrow.data

import kotlinx.serialization.Serializable

@Serializable
internal data class BrandingList(
    val titles: List<Title?>? = null,
    val thumbnails: List<Thumbnail?>? = null,
    val randomTime: Float? = null,
    val videoDuration: Float? = null
) {
        @Serializable
        data class Title(
            val title: String? = null,
            val original: Boolean? = null,
            val votes: Int? = null,
            val locked: Boolean? = null,
            val UUID: String? = null
        )

        @Serializable
        data class Thumbnail(
            val timestamp: Float? = null,
            val original: Boolean? = null,
            val votes: Int? = null,
            val locked: Boolean? = null,
            val UUID: String? = null
        )
}
