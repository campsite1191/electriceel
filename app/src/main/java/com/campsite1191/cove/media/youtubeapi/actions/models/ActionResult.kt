package com.campsite1191.cove.media.youtubeapi.actions.models

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath

class ActionResult {
    /**
     * Serves as result health checking
     */
    @JsonPath("$.responseContext.serviceTrackingParams[0].service")
    private var mTrackingParams: String? = null

    /**
     * Serves as result health checking
     */
    @JsonPath("$.responseContext.visitorData")
    private var mVisitorData: String? = null

    /**
     * Serves as result health checking (playlist/create on the TV embedded client answers without the two above)
     */
    @JsonPath("$.playlistId")
    private var mPlaylistId: String? = null

    fun getPlaylistId(): String? = mPlaylistId
}
