package com.campsite1191.cove.media.youtubeapi.innertube.impl

import com.campsite1191.cove.media.googlecommon.common.converters.json.APP_JSON

import com.campsite1191.cove.media.youtubeapi.innertube.models.PlayerResult
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The innertube player's answer for an account whose age isn't verified: unplayable and refused for the viewer's age, as the legacy
 * clients' (see VideoInfo#isAgeRestricted, VideoInfo#isAgeGated). Taken for a playable answer with no formats, the app reloaded the video
 * every 30 s (RFH1606Q #75).
 */
class MediaItemFormatInfoImplAgeVerificationTest {
    @Test
    fun anUnverifiedAgeIsUnplayableAndAgeGated() {
        val formatInfo = MediaItemFormatInfoImpl(parse("""{"playabilityStatus": {"status": "AGE_VERIFICATION_REQUIRED"}}"""))

        assertTrue(formatInfo.isUnplayable)
        assertTrue(formatInfo.isAgeGated())
    }

    private fun parse(json: String) = APP_JSON.decodeFromString<PlayerResult>(json)
}
