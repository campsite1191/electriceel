package com.campsite1191.cove.media.youtubeapi.app.potokennp2.visitor

import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.common.helpers.QueryBuilder
import okhttp3.RequestBody

internal object VisitorApiHelper {
    fun getVisitorQuery(): RequestBody {
        return QueryBuilder(AppClient.WEB)
            .build()
    }
}
