package com.campsite1191.cove.media.youtubeapi.videoinfo.models;

import com.campsite1191.cove.TestJson;
import com.campsite1191.cove.media.youtubeapi.service.data.YouTubeMediaItemFormatInfo;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * A live stream with its DVR turned off (YouTube's "Station" is one, iioKLQTmkIk) can't be rewound: over SABR a rewind of 80 s held
 * the picture for 3.8 s and played on from the live edge (upstream SmartTube #6597, 2026-12-09). Its answer says so in its details,
 * and the app makes no seek back on it (see MediaItemFormatInfo#isLiveDvrDisabled).
 */
@RunWith(RobolectricTestRunner.class)
public class VideoInfoLiveDvrTest {
    /**
     * As every client answered the "Station": its details, trimmed
     */
    @Test
    public void aLiveStreamWhoseAnswerSaysItsDvrIsOffHasItOff() {
        VideoInfo info = read(details("\"isLive\": true, \"isLiveContent\": true, \"isLiveDvrEnabled\": false"));

        assertTrue(info.getVideoDetails().isLiveDvrDisabled());
        assertTrue(YouTubeMediaItemFormatInfo.from(info).isLiveDvrDisabled());
    }

    @Test
    public void aLiveStreamWithItsDvrOnHasntItOff() {
        VideoInfo info = read(details("\"isLive\": true, \"isLiveContent\": true, \"isLiveDvrEnabled\": true"));

        assertFalse(info.getVideoDetails().isLiveDvrDisabled());
        assertFalse(YouTubeMediaItemFormatInfo.from(info).isLiveDvrDisabled());
    }

    /**
     * It's rewound as before: off only when the answer says so
     */
    @Test
    public void aLiveStreamWhoseAnswerDoesntSayHasntItOff() {
        VideoInfo info = read(details("\"isLive\": true, \"isLiveContent\": true"));

        assertFalse(info.getVideoDetails().isLiveDvrDisabled());
        assertFalse(YouTubeMediaItemFormatInfo.from(info).isLiveDvrDisabled());
    }

    /**
     * One that ended is a video: rewound as any
     */
    @Test
    public void aStreamThatIsntLiveHasntItOff() {
        VideoInfo info = read(details("\"isLiveContent\": true, \"isLiveDvrEnabled\": false"));

        assertFalse(info.getVideoDetails().isLiveDvrDisabled());
        assertFalse(YouTubeMediaItemFormatInfo.from(info).isLiveDvrDisabled());
    }

    private static String details(String fields) {
        return "{\"playabilityStatus\": {\"status\": \"OK\"}, \"videoDetails\": {\"videoId\": \"iioKLQTmkIk\", \"lengthSeconds\": \"0\", "
                + fields + "}}";
    }

    private static VideoInfo read(String json) {
        return TestJson.readJson(VideoInfo.class, json);
    }

}
