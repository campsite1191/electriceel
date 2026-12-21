package com.campsite1191.cove.media.youtubeapi.app.potokennp2.visitor

import com.campsite1191.cove.media.youtubeapi.app.potokennp2.visitor.data.getVisitorData
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper

internal object VisitorService {
    private val mApi = RetrofitHelper.create(VisitorApi::class.java)
    fun getVisitorData(): String? {
        val visitorResult = RetrofitHelper.get(mApi.getVisitorId(), false)

        return visitorResult?.getVisitorData()
    }
}