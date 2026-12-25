package com.campsite1191.cove.media.youtubeapi.track

import android.util.Log
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.youtubeapi.app.AppService
import com.campsite1191.cove.media.youtubeapi.track.models.WatchTimeEmptyResult
import com.campsite1191.cove.util.helpers.Helpers
import retrofit2.Call

class TrackingService private constructor() {
    private val trackingApi: TrackingApi = RetrofitHelper.create(TrackingApi::class.java)
    private var positionValue: Triple<String?, Float, Long>? = null

    fun updateWatchTime(
        videoId: String?,
        positionSec: Float,
        lengthSeconds: Float,
        eventId: String?,
        visitorMonitoringData: String?,
        ofParam: String?
    ) {
        if (listOf(videoId, eventId, visitorMonitoringData, ofParam).any { it == null }) {
            return
        }

        updateWatchTimeFull(
            videoId,
            lengthSeconds,
            getOldPositionSec(videoId, positionSec),
            positionSec,
            appService.clientPlaybackNonce,
            eventId,
            visitorMonitoringData,
            ofParam
        )

        positionValue = Triple(videoId, positionSec, System.currentTimeMillis())
    }

    private fun updateWatchTimeFull(
        videoId: String?,
        lengthSec: Float,
        oldPositionSec: Float,
        positionSec: Float,
        clientPlaybackNonce: String?,
        eventId: String?,
        visitorMonitoringData: String?,
        ofParam: String?
    ) {
        // Mark video as full watched if less than couple minutes remains
        val isVideoAlmostWatched = lengthSec - positionSec < getEndThresholdSec(lengthSec)

        if (isVideoAlmostWatched) {
            // positionSec = lengthSec;
            createWatchRecordShort(videoId, clientPlaybackNonce, eventId, visitorMonitoringData, ofParam)
            updateWatchTimeShort(videoId, lengthSec, lengthSec, lengthSec, clientPlaybackNonce, eventId, visitorMonitoringData, ofParam)
            return
        }

        if (needNewRecord(videoId)) {
            createWatchRecordLong(videoId, lengthSec, oldPositionSec, clientPlaybackNonce, eventId, visitorMonitoringData, ofParam)
        }
        // createWatchRecordLong(videoId, lengthSec, oldPositionSec, clientPlaybackNonce, eventId, visitorMonitoringData, ofParam);
        updateWatchTimeLong(videoId, lengthSec, oldPositionSec, positionSec, clientPlaybackNonce, eventId, visitorMonitoringData, ofParam)
    }

    private fun createWatchRecordLong(
        videoId: String?,
        lengthSec: Float,
        watchStartSec: Float,
        clientPlaybackNonce: String?,
        eventId: String?,
        visitorMonitoringData: String?,
        ofParam: String?
    ) {
        Log.d(TAG, String.format("Creating watch record long... Video Id: %s, length: %s, start position: %s", videoId, lengthSec, watchStartSec))

        val wrapper: Call<WatchTimeEmptyResult> = trackingApi.createWatchRecord(
            videoId,
            lengthSec,
            watchStartSec,
            clientPlaybackNonce,
            eventId,
            visitorMonitoringData,
            ofParam
        )

        RetrofitHelper.get(wrapper) // execute
    }

    private fun updateWatchTimeLong(
        videoId: String?,
        lengthSec: Float,
        oldPositionSec: Float,
        positionSec: Float,
        clientPlaybackNonce: String?,
        eventId: String?,
        visitorMonitoringData: String?,
        ofParam: String?
    ) {
        Log.d(TAG, String.format("Updating watch time long... Video Id: %s, length: %s, position: %s", videoId, lengthSec, positionSec))

        val wrapper: Call<WatchTimeEmptyResult> = trackingApi.updateWatchTime(
            videoId, lengthSec, oldPositionSec, positionSec, positionSec,
            clientPlaybackNonce,
            eventId,
            visitorMonitoringData,
            ofParam
        )

        RetrofitHelper.get(wrapper) // execute
    }

    private fun createWatchRecordShort(
        videoId: String?,
        clientPlaybackNonce: String?,
        eventId: String?,
        visitorMonitoringData: String?,
        ofParam: String?
    ) {
        Log.d(TAG, String.format("Creating watch record short... Video Id: %s", videoId))

        val wrapper: Call<WatchTimeEmptyResult> = trackingApi.createWatchRecordShort(
            videoId,
            clientPlaybackNonce,
            eventId,
            visitorMonitoringData,
            ofParam
        )

        RetrofitHelper.get(wrapper) // execute
    }

    private fun updateWatchTimeShort(
        videoId: String?,
        lengthSec: Float,
        oldPositionSec: Float,
        positionSec: Float,
        clientPlaybackNonce: String?,
        eventId: String?,
        visitorMonitoringData: String?,
        ofParam: String?
    ) {
        Log.d(TAG, String.format("Updating watch time short... Video Id: %s, length: %s, position: %s", videoId, lengthSec, positionSec))

        val wrapper: Call<WatchTimeEmptyResult> = trackingApi.updateWatchTimeShort(
            videoId,
            oldPositionSec,
            positionSec,
            clientPlaybackNonce,
            eventId,
            visitorMonitoringData,
            ofParam
        )

        RetrofitHelper.get(wrapper) // execute
    }

    private fun needNewRecord(videoId: String?): Boolean = !containsRecord(videoId) || isRecordOutdated()

    private fun getOldPositionSec(videoId: String?, positionSec: Float): Float {
        val position = positionValue

        return if (position != null && Helpers.equals(position.first, videoId)) {
            position.second
        } else if (positionSec < START_THRESHOLD_SEC) {
            0f
        } else {
            positionSec
        }
    }

    private fun previouslyAlmostWatched(videoId: String?, lengthSec: Float): Boolean {
        val position = positionValue

        return position != null && Helpers.equals(position.first, videoId) &&
            lengthSec - position.second < getEndThresholdSec(lengthSec)
    }

    private fun containsRecord(videoId: String?): Boolean {
        val position = positionValue

        return position != null && Helpers.equals(position.first, videoId)
    }

    private fun isRecordOutdated(): Boolean {
        val position = positionValue

        return position == null || System.currentTimeMillis() - position.third > HISTORY_RENEW_MS
    }

    private fun getEndThresholdSec(lengthSec: Float): Float = lengthSec * 0.05f

    fun clearCache() {
        positionValue = null
    }

    companion object {
        private val TAG = TrackingService::class.java.simpleName
        private const val START_THRESHOLD_SEC = 3 * 60
        private const val HISTORY_RENEW_MS = 30 * 60_000L
        private var singleton: TrackingService? = null

        val instance: TrackingService
            get() {

                if (singleton == null) {
                    singleton = TrackingService()
                }

                return requireNotNull(singleton)
                    }

        private val appService: AppService get() = AppService.instance
    }
}
