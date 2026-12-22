package com.campsite1191.cove.media.youtubeapi.comments.impl

import com.campsite1191.cove.media.googlecommon.common.converters.json.APP_JSON

import com.campsite1191.cove.media.youtubeapi.comments.gen.CommentItemWrapper
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The verified badge of a comment's author, as the comment renderer tells it: its check icon, or the style of the
 * verified badge.
 */
@RunWith(RobolectricTestRunner::class)
class CommentItemBadgeTest {
    @Test
    fun verifiedAuthorIsVerified() {
        assertTrue(read(comment(VERIFIED_BADGE)).isAuthorVerified)
    }

    @Test
    fun verifiedStyleIsVerified() {
        assertTrue(read(comment("""{"metadataBadgeRenderer":{"style":"BADGE_STYLE_TYPE_VERIFIED"}}""")).isAuthorVerified)
    }

    @Test
    fun membersBadgeIsNotVerified() {
        assertFalse(read(comment("""{"metadataBadgeRenderer":{"style":"BADGE_STYLE_TYPE_MEMBERS_ONLY","tooltip":"Members only"}}""")).isAuthorVerified)
    }

    @Test
    fun authorWithoutBadgeIsNotVerified() {
        assertFalse(read("""{"commentThreadRenderer":{"comment":{"commentRenderer":{"commentId":"1","authorText":{"simpleText":"Someone"},"contentText":{"simpleText":"Nice"}}}}}""").isAuthorVerified)
    }

    private fun comment(badge: String): String =
        """{"commentThreadRenderer":{"comment":{"commentRenderer":{"commentId":"1","authorText":{"simpleText":"Blender"},"authorBadges":[$badge],"contentText":{"simpleText":"Nice"}}}}}"""

    private fun read(json: String): CommentItemImpl {
        // As CommentsApi reads its answers (see @WithJson)
        return CommentItemImpl(APP_JSON.decodeFromString<CommentItemWrapper>(json))
    }

    private companion object {
        private const val VERIFIED_BADGE = """{"metadataBadgeRenderer":{"icon":{"iconType":"CHECK_CIRCLE_THICK"},"style":"BADGE_STYLE_TYPE_VERIFIED","tooltip":"Verified"}}"""
    }
}
