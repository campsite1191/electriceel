package com.campsite1191.cove.youtubeapi.app.potokennp2.visitor

import com.campsite1191.cove.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.youtubeapi.common.helpers.QueryBuilder

internal object VisitorApiHelper {
    fun getVisitorQuery(): String {
        return QueryBuilder(AppClient.WEB)
            .build()
    }
}