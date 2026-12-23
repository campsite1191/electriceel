package com.campsite1191.cove.media.youtubeapi.next.v2

import com.campsite1191.cove.TestJson
import com.campsite1191.cove.media.youtubeapi.next.v2.gen.VideoOwnerItem
import com.campsite1191.cove.media.youtubeapi.next.v2.gen.hasVerifiedBadge
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The verified badge of a channel, as the video owner tells it: its check icon, or the style of the verified badge.
 */
@RunWith(RobolectricTestRunner::class)
class VideoOwnerBadgeTest {
    @Test
    fun verifiedOwnerIsVerified() {
        assertTrue(read(VERIFIED_OWNER).badges.hasVerifiedBadge())
    }

    @Test
    fun verifiedStyleIsVerified() {
        // The icon alone isn't translated: the style may be the only thing there
        assertTrue(read("{\"badges\":[{\"metadataBadgeRenderer\":{\"style\":\"BADGE_STYLE_TYPE_VERIFIED\"}}]}").badges.hasVerifiedBadge())
    }

    @Test
    fun ownerWithoutTheBadgeIsNot() {
        assertFalse(read(MEMBERS_OWNER).badges.hasVerifiedBadge())
    }

    @Test
    fun ownerWithoutBadgesIsNot() {
        assertFalse(read("{\"title\":{\"simpleText\":\"Someone\"}}").badges.hasVerifiedBadge())
    }

    private fun read(json: String): VideoOwnerItem = TestJson.readJson(VideoOwnerItem::class.java, json)

    private companion object {
        const val VERIFIED_OWNER = "{\"title\":{\"simpleText\":\"Blender\"}," +
            "\"badges\":[{\"metadataBadgeRenderer\":{\"icon\":{\"iconType\":\"CHECK_CIRCLE_THICK\"}," +
            "\"style\":\"BADGE_STYLE_TYPE_VERIFIED\",\"tooltip\":\"Verified\"}}]}"
        const val MEMBERS_OWNER = "{\"title\":{\"simpleText\":\"Someone\"}," +
            "\"badges\":[{\"metadataBadgeRenderer\":{\"style\":\"BADGE_STYLE_TYPE_MEMBERS_ONLY\"," +
            "\"tooltip\":\"Members only\"}}]}"
    }
}
