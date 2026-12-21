package com.campsite1191.cove.media.youtubeapi.innertube.models

import com.campsite1191.cove.media.youtubeapi.common.models.gen.ResponseContext

internal data class InnertubeConfigResult(
    val responseContext: ResponseContext?,
    val configData: String?
)
