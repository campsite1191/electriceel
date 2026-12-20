package com.campsite1191.cove.smartyoutubetv2.common.app.models.data;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * The verified badge is kept with a saved video, and absent from the ones saved before it existed.
 */
public class VideoVerifiedTest {
    @Test
    public void newVideoIsNotVerified() {
        assertFalse(new Video().isVerified);
    }

    @Test
    public void verifiedSurvivesSerialization() {
        Video video = new Video();
        video.title = "Title";
        video.videoId = "videoId";
        video.isVerified = true;

        Video restored = Video.fromString(video.toString());

        assertNotNull(restored);
        assertTrue(restored.isVerified);
    }

    @Test
    public void videoSavedBeforeTheBadgeIsNotVerified() {
        Video video = new Video();
        video.title = "Title";
        video.videoId = "videoId";
        String spec = video.toString();
        // The format before isVerified: its field (and delimiter) cut off the end
        String oldSpec = spec.substring(0, spec.lastIndexOf("&vi;"));

        Video restored = Video.fromString(oldSpec);

        assertNotNull(restored);
        assertFalse(restored.isVerified);
    }
}
