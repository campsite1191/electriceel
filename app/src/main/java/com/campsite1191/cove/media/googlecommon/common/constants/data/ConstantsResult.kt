package com.campsite1191.cove.media.googlecommon.common.constants.data

import kotlinx.serialization.Serializable

@Serializable
internal data class ConstantsResult(
    val clientId: String? = null,
    val clientSecret: String? = null,
    val youtubeDataApiKey: String? = null,
)
