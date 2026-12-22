package com.campsite1191.cove.media.youtubeapi.next.v1.models;

import com.jayway.jsonpath.Configuration;
import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.spi.json.JsonSmartJsonProvider;
import com.jayway.jsonpath.spi.mapper.JsonSmartMappingProvider;
import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.typeadapter.JsonPathTypeAdapter;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * The verified badge of a channel, as the video owner tells it: its check icon, or the style of the verified badge.
 */
@RunWith(RobolectricTestRunner.class)
public class VideoOwnerBadgeTest {
    private static final String VERIFIED_OWNER = "{\"title\":{\"simpleText\":\"Blender\"},"
            + "\"badges\":[{\"metadataBadgeRenderer\":{\"icon\":{\"iconType\":\"CHECK_CIRCLE_THICK\"},"
            + "\"style\":\"BADGE_STYLE_TYPE_VERIFIED\",\"tooltip\":\"Verified\"}}]}";
    private static final String MEMBERS_OWNER = "{\"title\":{\"simpleText\":\"Someone\"},"
            + "\"badges\":[{\"metadataBadgeRenderer\":{\"style\":\"BADGE_STYLE_TYPE_MEMBERS_ONLY\","
            + "\"tooltip\":\"Members only\"}}]}";

    @Test
    public void verifiedOwnerIsVerified() {
        assertTrue(read(VERIFIED_OWNER).isVerified());
    }

    @Test
    public void verifiedStyleIsVerified() {
        // The icon alone isn't translated: the style may be the only thing there
        assertTrue(read("{\"badges\":[{\"metadataBadgeRenderer\":{\"style\":\"BADGE_STYLE_TYPE_VERIFIED\"}}]}").isVerified());
    }

    @Test
    public void ownerWithoutTheBadgeIsNot() {
        assertFalse(read(MEMBERS_OWNER).isVerified());
    }

    @Test
    public void ownerWithoutBadgesIsNot() {
        assertFalse(read("{\"title\":{\"simpleText\":\"Someone\"}}").isVerified());
    }

    private static VideoOwner read(String json) {
        Configuration conf = Configuration
                .builder()
                .mappingProvider(new JsonSmartMappingProvider())
                .jsonProvider(new JsonSmartJsonProvider())
                .build();

        return new JsonPathTypeAdapter<VideoOwner>(JsonPath.using(conf), VideoOwner.class)
                .read(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));
    }
}
