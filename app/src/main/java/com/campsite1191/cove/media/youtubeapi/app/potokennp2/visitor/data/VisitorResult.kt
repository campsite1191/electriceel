package com.campsite1191.cove.media.youtubeapi.app.potokennp2.visitor.data

import kotlinx.serialization.Serializable

@Serializable
internal data class VisitorResult(val responseContext: ResponseContext? = null) {
    @Serializable
    data class ResponseContext(val visitorData: String? = null)
}
