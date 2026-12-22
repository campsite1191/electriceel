package com.campsite1191.cove.media.youtubeapi.channelgroups.importing.grayjay.gen

import kotlinx.serialization.Serializable

@Serializable
internal data class GrayJayGroup(
    val id: String,
    val name: String,
    val image: GrayJayImage?,
    val urls: List<String>?,
    val creationTime: Int?
) {
    @Serializable
    data class GrayJayImage(
        val url: String?
    )
}