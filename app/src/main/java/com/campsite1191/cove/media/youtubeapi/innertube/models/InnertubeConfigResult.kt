package com.campsite1191.cove.media.youtubeapi.innertube.models

import kotlinx.serialization.Serializable

import com.campsite1191.cove.media.youtubeapi.common.models.gen.ResponseContext

@Serializable
internal data class InnertubeConfigResult(
    val responseContext: ResponseContext? = null,
    val configData: String? = null
)
