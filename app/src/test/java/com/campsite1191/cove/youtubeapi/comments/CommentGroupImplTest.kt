package com.campsite1191.cove.media.youtubeapi.comments

import com.campsite1191.cove.media.googlecommon.common.converters.json.APP_JSON
import com.campsite1191.cove.media.youtubeapi.comments.gen.CommentItemWrapper
import com.campsite1191.cove.media.youtubeapi.comments.gen.CommentRenderer
import com.campsite1191.cove.media.youtubeapi.comments.gen.CommentsResult
import com.campsite1191.cove.media.youtubeapi.comments.gen.CommentsResult.ContinuationContents
import com.campsite1191.cove.media.youtubeapi.comments.gen.CommentsResult.ContinuationContents.ItemSectionContinuation
import com.campsite1191.cove.media.youtubeapi.comments.impl.CommentGroupImpl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * An answer with no comment says what it lacked: NBFFQG45's panel said "Oops! Nothing here" over "130 comments", and nothing told an
 * answer YouTube had changed from a failed request
 */
class CommentGroupImplTest {
    @Test
    fun anAnswerWithCommentsLacksNothing() {
        assertNull(group(listOf(CommentItemWrapper(CommentItemWrapper.CommentThreadRenderer(
            CommentItemWrapper.CommentThreadRenderer.Comment(renderer())), null))).emptyReason)
    }

    @Test
    fun anEmptyAnswerSaysWhatItLacked() {
        assertEquals("no continuationContents", CommentGroupImpl(CommentsResult(null)).emptyReason)
        assertEquals("no continuationContents, onResponseReceivedEndpoints instead",
            CommentGroupImpl(CommentsResult(null, listOf(APP_JSON.parseToJsonElement("""{"reloadContinuationItemsCommand":null}""")))).emptyReason)
        assertEquals("no itemSectionContinuation", CommentGroupImpl(CommentsResult(ContinuationContents(null))).emptyReason)
        assertEquals("no contents", group(null).emptyReason)
        assertEquals("2 items, none a comment", group(listOf(CommentItemWrapper(null, null), null)).emptyReason)
    }

    private fun group(contents: List<CommentItemWrapper?>?): CommentGroupImpl {
        return CommentGroupImpl(CommentsResult(ContinuationContents(ItemSectionContinuation(contents, null))))
    }

    private fun renderer(): CommentRenderer {
        return CommentRenderer("id", null, null, null, null, null, null, null, null, null, null)
    }
}
