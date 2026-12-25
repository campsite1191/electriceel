package com.campsite1191.cove.media.youtubeapi.app.potokenwebview.visitor

import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeRequest
import com.campsite1191.cove.media.youtubeapi.common.helpers.QueryBuilder

internal object VisitorApiHelper {
    val visitorQuery: InnertubeRequest get() = QueryBuilder(AppClient.WEB)
        .build()
}
