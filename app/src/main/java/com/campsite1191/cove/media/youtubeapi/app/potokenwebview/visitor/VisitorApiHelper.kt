package com.campsite1191.cove.media.youtubeapi.app.potokenwebview.visitor

import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeRequest
import com.campsite1191.cove.media.youtubeapi.common.helpers.QueryBuilder

internal object VisitorApiHelper {
    fun getVisitorQuery(): InnertubeRequest {
        return QueryBuilder(AppClient.WEB)
            .build()
    }
}
