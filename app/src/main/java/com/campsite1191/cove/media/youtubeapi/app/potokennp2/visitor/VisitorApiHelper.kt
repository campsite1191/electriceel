package com.campsite1191.cove.media.youtubeapi.app.potokennp2.visitor

import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.common.helpers.QueryBuilder
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeRequest

internal object VisitorApiHelper {
    fun getVisitorQuery(): InnertubeRequest {
        return QueryBuilder(AppClient.WEB)
            .build()
    }
}
