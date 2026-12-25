package com.campsite1191.cove.media.youtubeapi.app.playerdata

internal object CommonExtractor {
    /**
     * Used in get_video_info
     */
    private val signatureTimestamp = Regex("signatureTimestamp:(\\d+)")

    fun extractSignatureTimestamp(jsCode: String): String? = signatureTimestamp.find(jsCode)?.groups?.get(1)?.value
}
