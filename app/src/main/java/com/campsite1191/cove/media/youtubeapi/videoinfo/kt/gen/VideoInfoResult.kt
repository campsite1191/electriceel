package com.campsite1191.cove.media.youtubeapi.videoinfo.kt.gen

import kotlinx.serialization.Serializable

@Serializable
internal data class VideoInfoResult(
    val streamingData: StreamingData? = null
) {
    @Serializable
    data class StreamingData(
        val hlsManifestUrl: String? = null
    )
}
