package com.campsite1191.cove.media.youtubeapi.track

import androidx.test.platform.app.InstrumentationRegistry
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitOkHttpHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.tests.TestHelpers
import com.campsite1191.cove.media.youtubeapi.app.AppService
import com.campsite1191.cove.media.youtubeapi.browse.v1.BrowseService
import com.campsite1191.cove.media.youtubeapi.common.models.V2.TileItem
import com.campsite1191.cove.media.youtubeapi.track.models.WatchTimeEmptyResult
import com.campsite1191.cove.media.youtubeapi.videoinfo.V2.VideoInfoService
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response

class TrackingApiTest {
    private lateinit var mAppService: AppService
    private lateinit var mTrackingApi: TrackingApi
    private lateinit var mVideoInfoService: VideoInfoService
    private lateinit var mBrowseService: BrowseService

    @Before
    fun setUp() {
        // Fix temp video url ban
        Thread.sleep(3_000)

        GlobalPreferencesEntryPoint.from(InstrumentationRegistry.getInstrumentation().context)
        mTrackingApi = RetrofitHelper.create(TrackingApi::class.java)
        mAppService = AppService.instance()
        mVideoInfoService = VideoInfoService.instance()
        if (sAuthorization == null) {
            sAuthorization = TestHelpers.getAuthorization()
        }
        mBrowseService = BrowseService.instance()
        RetrofitOkHttpHelper.authHeaders["Authorization"] = TestHelpers.getAuthorization()
    }

    //@Test
    //fun testCreateWatchRecord() {
    //    val response = createWatchRecord(TestHelpers.VIDEO_ID_SIMPLE)
    //
    //    assertTrue("Create watch record response successful", response.isSuccessful())
    //
    //    val history = mBrowseServiceSigned.getHistory(sAuthorization)
    //    val newVideoId = history.getVideoItems().get(0).getVideoId()
    //
    //    assertEquals("History updated", TestHelpers.VIDEO_ID_SIMPLE, newVideoId)
    //}

    @Test
    fun testUpdateWatchTime() {
        val playbackNonce = mAppService.getClientPlaybackNonce()
        val videoIdSimple = TestHelpers.VIDEO_ID_3

        var response: Response<WatchTimeEmptyResult>

        response = createWatchRecord(videoIdSimple, 300.4f, playbackNonce)

        assertTrue("Create watch record response successful", response.isSuccessful)

        response = updateWatchTime(videoIdSimple, 300.4f, playbackNonce)

        assertTrue("Update watch time response successful", response.isSuccessful)

        Thread.sleep(10_000) // history is usually updated with a delay

        val history = mBrowseService.getHistory()!!

        var historyItem: TileItem? = null

        for (itemWrapper in history.getItemWrappers()!!) {
            if (itemWrapper.getTileItem() != null) {
                historyItem = itemWrapper.getTileItem()
                break
            }
        }

        val item = historyItem!!
        assertEquals("History updated", videoIdSimple, item.getVideoId())

        //val watchNextResult = mWatchNextServiceSigned.getWatchNextResult(videoIdSimple, sAuthorization)
        //
        //val percentWatched = watchNextResult.getVideoMetadata().getPercentWatched()

        val percentWatched = item.getPercentWatched()

        assertTrue("Watch time position update successful. Percent watched: $percentWatched", percentWatched > 0)
    }

    private fun createWatchRecord(videoId: String, playbackNonce: String?): Response<WatchTimeEmptyResult> {
        //val playbackNonce = mAppService.getClientPlaybackNonce()
        val videoInfo = mVideoInfoService.getVideoInfo(videoId, null)!!

        val wrapper = mTrackingApi.createWatchRecordShort(
            videoId, playbackNonce, videoInfo.getEventId(), videoInfo.getVisitorMonitoringData(), videoInfo.getOfParam())

        return wrapper.execute()
    }

    //private fun createWatchRecord(videoId: String, positionSec: Float): Response<WatchTimeEmptyResult> {
    //    val playbackNonce = mAppService.getClientPlaybackNonce()
    //    val videoInfo = mVideoInfoServiceSigned.getVideoInfo(videoId, sAuthorization)
    //
    //    val wrapper = mTrackingManager.createWatchRecord(
    //        videoId, videoInfo.getVideoDetails().getLengthSeconds().toFloat(), positionSec, positionSec, positionSec,
    //        playbackNonce, videoInfo.getEventId(), videoInfo.getVisitorMonitoringData(), sAuthorization
    //    )
    //
    //    return wrapper.execute()
    //}

    private fun createWatchRecord(videoId: String, positionSec: Float, playbackNonce: String?): Response<WatchTimeEmptyResult> {
        //val playbackNonce = mAppService.getClientPlaybackNonce()
        val videoInfo = mVideoInfoService.getAuthVideoInfo(videoId, null)!!

        val wrapper = mTrackingApi.createWatchRecord(
            videoId, videoInfo.getVideoDetails()!!.getLengthSeconds()!!.toFloat(), positionSec,
            playbackNonce, videoInfo.getEventId(), videoInfo.getVisitorMonitoringData(), videoInfo.getOfParam())

        return wrapper.execute()
    }

    private fun updateWatchTime(videoId: String, positionSec: Float, playbackNonce: String?): Response<WatchTimeEmptyResult> {
        //val playbackNonce = mAppService.getClientPlaybackNonce()
        val videoInfo = mVideoInfoService.getAuthVideoInfo(videoId, null)!!

        val wrapper = mTrackingApi.updateWatchTime(
            videoId, videoInfo.getVideoDetails()!!.getLengthSeconds()!!.toFloat(), positionSec,
            positionSec, positionSec, playbackNonce, videoInfo.getEventId(), videoInfo.getVisitorMonitoringData(), videoInfo.getOfParam())

        return wrapper.execute()
    }

    private fun updateWatchTimeAlt(videoId: String, positionSec: Float, playbackNonce: String?): Response<WatchTimeEmptyResult> {
        //val playbackNonce = mAppService.getClientPlaybackNonce()
        val videoInfo = mVideoInfoService.getVideoInfo(videoId, null)!!

        val wrapper = mTrackingApi.updateWatchTimeShort(
            videoId, positionSec, positionSec, playbackNonce, videoInfo.getEventId(), videoInfo.getVisitorMonitoringData(), videoInfo.getOfParam())

        return wrapper.execute()
    }

    private companion object {
        private var sAuthorization: String? = null
    }
}
