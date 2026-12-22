package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.typeadapter.JsonPathTypeAdapter
import com.jayway.jsonpath.Configuration
import com.jayway.jsonpath.JsonPath
import com.jayway.jsonpath.spi.json.JsonSmartJsonProvider
import com.jayway.jsonpath.spi.mapper.JsonSmartMappingProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets

/**
 * A members' video the account can't watch is told by the offer of the player response, which isn't translated, unlike its reason
 */
@RunWith(RobolectricTestRunner::class)
class VideoInfoMembersTest {
    /**
     * A signed out TV player response of a members only video, trimmed to its playability and details
     */
    private val fixture = "video_info/2026.11.14_members_only.json"

    @Test
    fun membersVideoIsMembersOnly() {
        val info = readFixture()

        assertTrue(info.isUnplayable())
        assertTrue(info.isMembersOnly())
    }

    @Test
    fun anotherOfferIsNot() {
        assertFalse(read("{\"playabilityStatus\": {\"status\": \"UNPLAYABLE\", \"errorScreen\": {\"playerLegacyDesktopYpcOfferRenderer\": " +
            "{\"offerId\": \"rental\"}}}}").isMembersOnly())
        assertFalse(read("{\"playabilityStatus\": {\"status\": \"UNPLAYABLE\", \"reason\": \"Video unavailable\"}}").isMembersOnly())
        assertFalse(read("{\"playabilityStatus\": {\"status\": \"OK\"}}").isMembersOnly())
    }

    private fun readFixture(): VideoInfo {
        val stream: InputStream? = javaClass.classLoader.getResourceAsStream(fixture)
        assertNotNull(fixture, stream)
        return newAdapter().read(stream!!)
    }

    companion object {
        private fun read(json: String): VideoInfo {
            return newAdapter().read(ByteArrayInputStream(json.toByteArray(StandardCharsets.UTF_8)))
        }

        /**
         * As the requests read their responses (see JsonPathConverterFactory)
         */
        private fun newAdapter(): JsonPathTypeAdapter<VideoInfo> {
            val conf = Configuration
                .builder()
                .mappingProvider(JsonSmartMappingProvider())
                .jsonProvider(JsonSmartJsonProvider())
                .build()

            return JsonPathTypeAdapter(JsonPath.using(conf), VideoInfo::class.java)
        }
    }
}
