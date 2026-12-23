package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import com.campsite1191.cove.TestJson
import com.campsite1191.cove.media.youtubeapi.service.data.YouTubeMediaItemFormatInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * A live stream with its DVR turned off (YouTube's "Station" is one, iioKLQTmkIk) can't be rewound: over SABR a rewind of 80 s held
 * the picture for 3.8 s and played on from the live edge (upstream SmartTube #6597, 2026-12-09). Its answer says so in its details,
 * and the app makes no seek back on it (see MediaItemFormatInfo#isLiveDvrDisabled).
 */
@RunWith(RobolectricTestRunner::class)
class VideoInfoLiveDvrTest {
    /**
     * As every client answered the "Station": its details, trimmed
     */
    @Test
    fun aLiveStreamWhoseAnswerSaysItsDvrIsOffHasItOff() {
        val info = read(details("\"isLive\": true, \"isLiveContent\": true, \"isLiveDvrEnabled\": false"))

        assertTrue(info.getVideoDetails()!!.isLiveDvrDisabled())
        assertTrue(YouTubeMediaItemFormatInfo.from(info)!!.isLiveDvrDisabled)
    }

    @Test
    fun aLiveStreamWithItsDvrOnHasntItOff() {
        val info = read(details("\"isLive\": true, \"isLiveContent\": true, \"isLiveDvrEnabled\": true"))

        assertFalse(info.getVideoDetails()!!.isLiveDvrDisabled())
        assertFalse(YouTubeMediaItemFormatInfo.from(info)!!.isLiveDvrDisabled)
    }

    /**
     * It's rewound as before: off only when the answer says so
     */
    @Test
    fun aLiveStreamWhoseAnswerDoesntSayHasntItOff() {
        val info = read(details("\"isLive\": true, \"isLiveContent\": true"))

        assertFalse(info.getVideoDetails()!!.isLiveDvrDisabled())
        assertFalse(YouTubeMediaItemFormatInfo.from(info)!!.isLiveDvrDisabled)
    }

    /**
     * One that ended is a video: rewound as any
     */
    @Test
    fun aStreamThatIsntLiveHasntItOff() {
        val info = read(details("\"isLiveContent\": true, \"isLiveDvrEnabled\": false"))

        assertFalse(info.getVideoDetails()!!.isLiveDvrDisabled())
        assertFalse(YouTubeMediaItemFormatInfo.from(info)!!.isLiveDvrDisabled)
    }

    private companion object {
        private fun details(fields: String): String {
            return "{\"playabilityStatus\": {\"status\": \"OK\"}, \"videoDetails\": {\"videoId\": \"iioKLQTmkIk\", \"lengthSeconds\": \"0\", " +
                    fields + "}}"
        }

        private fun read(json: String): VideoInfo {
            return TestJson.readJson(VideoInfo::class.java, json)
        }
    }
}
