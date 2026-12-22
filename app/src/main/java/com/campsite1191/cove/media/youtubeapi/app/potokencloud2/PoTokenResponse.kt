package com.campsite1191.cove.media.youtubeapi.app.potokencloud2

import kotlinx.serialization.Serializable

@Serializable
internal data class PoTokenResponse(
    val contentBinding: String? = null,
    val poToken: String? = null,
    val expiresAt: String? = null
)
