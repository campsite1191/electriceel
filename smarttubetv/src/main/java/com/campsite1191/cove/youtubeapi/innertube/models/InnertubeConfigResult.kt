package com.campsite1191.cove.youtubeapi.innertube.models

import com.campsite1191.cove.youtubeapi.common.models.gen.ResponseContext

internal data class InnertubeConfigResult(
    val responseContext: ResponseContext?,
    val configData: String?
)
