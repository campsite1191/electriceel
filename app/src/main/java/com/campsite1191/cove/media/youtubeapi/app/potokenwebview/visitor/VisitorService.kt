package com.campsite1191.cove.media.youtubeapi.app.potokenwebview.visitor

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.youtubeapi.app.potokenwebview.visitor.data.visitorDataProp

internal object VisitorService {
    private val api = RetrofitHelper.create(VisitorApi::class.java)
    val visitorDataProp: String? get() {
        val visitorResult = RetrofitHelper.get(api.getVisitorId(), false)

        return visitorResult?.visitorDataProp
    }
}
