package com.campsite1191.cove.media.googlecommon.common.helpers;

import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail;

import org.junit.Test;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class ThumbnailResTest {
    @Test
    public void optimalPicksTheLargestAvailable() {
        assertEquals("https://i.ytimg.com/vi/x/maxresdefault.jpg",
                YouTubeHelper.findOptimalResThumbnailUrl(Arrays.asList(
                        thumbnail("https://i.ytimg.com/vi/x/default.jpg"),
                        thumbnail("https://i.ytimg.com/vi/x/mqdefault.jpg"),
                        thumbnail("https://i.ytimg.com/vi/x/hqdefault.jpg"),
                        thumbnail("https://i.ytimg.com/vi/x/sddefault.jpg"),
                        thumbnail("https://i.ytimg.com/vi/x/maxresdefault.jpg"))));
    }

    @Test
    public void optimalFallsBackToTheBestTheServerLists() {
        assertEquals("https://i.ytimg.com/vi/x/sddefault.jpg",
                YouTubeHelper.findOptimalResThumbnailUrl(Arrays.asList(
                        thumbnail("https://i.ytimg.com/vi/x/default.jpg"),
                        thumbnail("https://i.ytimg.com/vi/x/hqdefault.jpg"),
                        thumbnail("https://i.ytimg.com/vi/x/sddefault.jpg"))));
    }

    @Test
    public void optimalOfNothingIsNull() {
        assertNull(YouTubeHelper.findOptimalResThumbnailUrl(null));
        assertNull(YouTubeHelper.findOptimalResThumbnailUrl(Collections.emptyList()));
    }

    private static Thumbnail thumbnail(final String url) {
        final var thumbnail = new Thumbnail();

        try {
            final Field field = Thumbnail.class.getDeclaredField("url");
            field.setAccessible(true);
            field.set(thumbnail, url);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }

        return thumbnail;
    }
}
