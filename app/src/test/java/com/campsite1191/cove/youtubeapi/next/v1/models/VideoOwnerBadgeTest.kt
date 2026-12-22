package com.campsite1191.cove.media.youtubeapi.next.v1.models

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.typeadapter.JsonPathTypeAdapter
import com.jayway.jsonpath.Configuration
import com.jayway.jsonpath.JsonPath
import com.jayway.jsonpath.spi.json.JsonSmartJsonProvider
import com.jayway.jsonpath.spi.mapper.JsonSmartMappingProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets

/**
 * The verified badge of a channel, as the video owner tells it: its check icon, or the style of the verified badge.
 */
@RunWith(RobolectricTestRunner::class)
class VideoOwnerBadgeTest {
    @Test
    fun verifiedOwnerIsVerified() {
        assertTrue(read(VERIFIED_OWNER).isVerified())
    }

    @Test
    fun verifiedStyleIsVerified() {
        // The icon alone isn't translated: the style may be the only thing there
        assertTrue(read("{\"badges\":[{\"metadataBadgeRenderer\":{\"style\":\"BADGE_STYLE_TYPE_VERIFIED\"}}]}").isVerified())
    }

    @Test
    fun ownerWithoutTheBadgeIsNot() {
        assertFalse(read(MEMBERS_OWNER).isVerified())
    }

    @Test
    fun ownerWithoutBadgesIsNot() {
        assertFalse(read("{\"title\":{\"simpleText\":\"Someone\"}}").isVerified())
    }

    private fun read(json: String): VideoOwner {
        val conf = Configuration
            .builder()
            .mappingProvider(JsonSmartMappingProvider())
            .jsonProvider(JsonSmartJsonProvider())
            .build()

        return JsonPathTypeAdapter<VideoOwner>(JsonPath.using(conf), VideoOwner::class.java)
            .read(ByteArrayInputStream(json.toByteArray(StandardCharsets.UTF_8)))
    }

    private companion object {
        const val VERIFIED_OWNER = "{\"title\":{\"simpleText\":\"Blender\"}," +
            "\"badges\":[{\"metadataBadgeRenderer\":{\"icon\":{\"iconType\":\"CHECK_CIRCLE_THICK\"}," +
            "\"style\":\"BADGE_STYLE_TYPE_VERIFIED\",\"tooltip\":\"Verified\"}}]}"
        const val MEMBERS_OWNER = "{\"title\":{\"simpleText\":\"Someone\"}," +
            "\"badges\":[{\"metadataBadgeRenderer\":{\"style\":\"BADGE_STYLE_TYPE_MEMBERS_ONLY\"," +
            "\"tooltip\":\"Members only\"}}]}"
    }
}
