package com.campsite1191.cove.media.youtubeapi.app.potokenwebview.visitor

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.youtubeapi.app.potokenwebview.visitor.data.visitorDataProp
import org.junit.Assert
import org.junit.Before
import org.junit.Test

class VisitorApiTest {
    private lateinit var mApi: VisitorApi

    @Before
    fun setUp() {
        mApi = RetrofitHelper.create(VisitorApi::class.java)
    }

    @Test
    fun testThatVisitorDataNotNull() {
        val visitorResult = RetrofitHelper.get(mApi.getVisitorId(VisitorApiHelper.visitorQuery), false)

        Assert.assertNotNull("Visitor not empty", visitorResult?.visitorDataProp)
    }
}
