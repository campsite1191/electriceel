package com.campsite1191.cove.media.youtubeapi.innertube.models

import com.campsite1191.cove.media.youtubeapi.common.models.gen.ResponseContext
import kotlinx.serialization.Serializable

@Serializable
internal data class InnertubeConfigResult(
    val responseContext: ResponseContext? = null,
    val configData: String? = null
)
