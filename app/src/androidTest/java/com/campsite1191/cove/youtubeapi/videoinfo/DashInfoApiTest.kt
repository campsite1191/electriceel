package com.campsite1191.cove.media.youtubeapi.videoinfo

import com.campsite1191.cove.media.googlecommon.common.api.FileApi
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitOkHttpHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.tests.TestHelpers
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.videoinfo.V2.DashInfoApi
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.DashInfoContent
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.DashInfoUrl
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Ignore
import org.junit.Test

class DashInfoApiTest : BaseVideoInfoApiTest() {
    private lateinit var mDashService: DashInfoApi
    private lateinit var mFileService: FileApi

    // Make response smaller
    private val SMALL_RANGE = "&range=0-200"

    @Before
    fun setUp() {
        // Fix temp video url ban
        // Thread.sleep(3_000);

        initBase()

        mDashService = RetrofitHelper.create(DashInfoApi::class.java)
        mFileService = RetrofitHelper.create(FileApi::class.java)

        RetrofitOkHttpHelper.authHeaders.clear()
    }

    // @Test
    // fun testDashInfoNotEmpty() {
    //    val videoInfo = getVideoInfo(TestHelpersV2.VIDEO_ID_LIVE)
    //
    //    val videoInfoService = VideoInfoService.instance()
    //    val dashInfo = videoInfoService.getDashInfo(videoInfo)
    //    assertTrue("Has start time", dashInfo.getStartTimeMs() != -1)
    //    assertTrue("Has start segment", dashInfo.getStartSegmentNum() != -1)
    //    assertTrue("Has segment duration", dashInfo.getSegmentDurationUs() > 0)
    // }

    @Ignore("Don't work anymore. Dash superseded by Sabr")
    @Test
    fun testDashInfoUrlNotEmpty() {
        val videoInfo = getVideoInfo(AppClient.WEB, TestHelpers.VIDEO_ID_LIVE)
        val dashInfoWrapper = mDashService.getDashInfoUrl(videoInfo.getDashManifestUrl())

        val dashInfo = dashInfoWrapper.execute().body()!!

        assertTrue("start segment not null", dashInfo.getStartSegmentNum() > 0)
        assertTrue("segment duration not null", dashInfo.getSegmentDurationUs() > 0)
        assertTrue("start time not null", dashInfo.getStartTimeMs() > 0)
    }

    @Ignore("Don't work anymore. Why?")
    @Test
    fun testDashInfoContentNotEmpty() {
        val videoInfo = getVideoInfo(TestHelpers.VIDEO_ID_LIVE)!!
        val dashInfoWrapper = mDashService.getDashInfoContent(getSmallestAudio(videoInfo).getUrl())

        val dashInfo = dashInfoWrapper.execute().body()!!

        assertTrue("start segment not null", dashInfo.getStartSegmentNum() > 0)
        assertTrue("start segment time not null", dashInfo.getStartTimeMs() > 0)
    }

    @Test
    fun testDashInfoHeadersNotEmpty() {
        val videoInfo = getVideoInfo(TestHelpers.VIDEO_ID_LIVE)!!
        val headersWrapper = mFileService.getHeaders(getSmallestAudio(videoInfo).getUrl())

        val headers = headersWrapper!!.execute().headers()
        val lastSegmentNum = Integer.parseInt(headers.get(SEQ_NUM))
        val streamDurationMs = java.lang.Long.parseLong(headers.get(STREAM_DUR_MS))
        val lastSegmentTimeMs = java.lang.Long.parseLong(headers.get(LAST_SEG_TIME_MS))

        assertTrue("last segment num not null", lastSegmentNum > 0)
        assertTrue("stream duration not null", streamDurationMs > 0)
        assertTrue("last segment time not null", lastSegmentTimeMs > 0)
    }

    private companion object {
        private const val SEQ_NUM = "X-Sequence-Num"
        private const val STREAM_DUR_MS = "X-Head-Time-Millis"
        private const val LAST_SEG_TIME_MS = "X-Walltime-Ms"
    }
}
