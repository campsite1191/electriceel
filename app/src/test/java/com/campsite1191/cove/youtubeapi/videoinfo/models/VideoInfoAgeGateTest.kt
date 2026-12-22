package com.campsite1191.cove.media.youtubeapi.videoinfo.models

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
 * A video refused for the viewer's age is told by a field of the player response that isn't translated, unlike its reason, and that a
 * bot check, with the same status, doesn't have
 */
@RunWith(RobolectricTestRunner::class)
class VideoInfoAgeGateTest {
    @Test
    fun anAgeCheckIsAgeGated() {
        // As a signed out WEB player response of Tq92D6wQ1mg (2026-11-23, asked in German), trimmed to its playability
        val info = read("{\"playabilityStatus\": {\"status\": \"LOGIN_REQUIRED\", \"reason\": \"Melde dich an, um dein Alter zu " +
            "bestätigen\", \"desktopLegacyAgeGateReason\": 1, \"contextParams\": \"Q0FFU0FnZ0I=\"}}")

        assertTrue(info.isUnplayable())
        assertTrue(info.isAgeGated())
    }

    @Test
    fun aBotCheckOrARemovedVideoIsNot() {
        assertFalse(read("{\"playabilityStatus\": {\"status\": \"LOGIN_REQUIRED\", \"reason\": \"Sign in to confirm you're not a bot\"}}")
            .isAgeGated())
        assertFalse(read("{\"playabilityStatus\": {\"status\": \"ERROR\", \"reason\": \"This video has been removed by the uploader\"}}")
            .isAgeGated())
        assertFalse(read("{\"playabilityStatus\": {\"status\": \"OK\"}}").isAgeGated())
    }

    /**
     * The account's age isn't verified, which no client changes: taken for a playable answer with no formats, the fetch asked no other
     * client and the app reloaded the video every 30 s (RFH1606Q #75 P7xnBdx70GU)
     */
    @Test
    fun anUnverifiedAgeIsAgeRestrictedAndGated() {
        val info = read("{\"playabilityStatus\": {\"status\": \"AGE_VERIFICATION_REQUIRED\"}}")

        assertTrue(info.isAgeRestricted())
        assertTrue(info.isUnplayable())
        assertTrue(info.isAgeGated())
    }

    companion object {
        private fun read(json: String): VideoInfo {
            val conf = Configuration
                .builder()
                .mappingProvider(JsonSmartMappingProvider())
                .jsonProvider(JsonSmartJsonProvider())
                .build()

            val adapter = JsonPathTypeAdapter<VideoInfo>(JsonPath.using(conf), VideoInfo::class.java)

            return adapter.read(ByteArrayInputStream(json.toByteArray(StandardCharsets.UTF_8)))
        }
    }
}
