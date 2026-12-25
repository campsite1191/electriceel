package com.campsite1191.cove.media.youtubeapi.comments

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitOkHttpHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.tests.TestHelpers
import com.campsite1191.cove.media.youtubeapi.comments.gen.*
import com.campsite1191.cove.media.youtubeapi.comments.gen.CommentRenderer
import com.campsite1191.cove.media.youtubeapi.comments.gen.CommentsResult
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.next.WatchNextApi
import com.campsite1191.cove.media.youtubeapi.next.WatchNextApiHelper
import com.campsite1191.cove.media.youtubeapi.next.gen.commentPanel
import com.campsite1191.cove.media.youtubeapi.next.gen.topCommentsToken
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog

@org.junit.experimental.categories.Category(com.campsite1191.cove.testing.LiveNetworkTest::class)
@RunWith(RobolectricTestRunner::class)
class CommentsApiTest {
    private lateinit var mCommentsApi: CommentsApi
    private lateinit var mWatchNextApi: WatchNextApi

    @Before
    fun setUp() {
        // fix issue: No password supplied for PKCS#12 KeyStore
        // https://github.com/robolectric/robolectric/issues/5115
        System.setProperty("javax.net.ssl.trustStoreType", "JKS")
        ShadowLog.stream = System.out // catch Log class output
        mCommentsApi = RetrofitHelper.create(CommentsApi::class.java)
        mWatchNextApi = RetrofitHelper.create(WatchNextApi::class.java)

        RetrofitOkHttpHelper.authHeaders.clear()
        RetrofitOkHttpHelper.disableCompression = true
    }

    @Test
    fun testThatCommentsResultIsNotEmpty() {
        val commentsResult = getCommentsResult(getCommentsKey())

        assertNotNull("chat result not null", commentsResult)
        assertNotNull("has actions", commentsResult?.comments?.isNotEmpty())
    }

    @Test
    fun testThatCommentCanBeContinued() {
        val commentsResult = getCommentsResult(getCommentsKey())

        assertNotNull("Has continuation key", getContinuableComment(commentsResult)?.continuationKey)
        assertNotNull("Has continuation key", commentsResult?.continuationKey)
    }

    @Test
    fun testThatContinuationIsWorking() {
        val commentsResult = getCommentsResult(getCommentsKey())

        val commentsResultNext = getCommentsResult(commentsResult?.continuationKey)
        assertNotNull("Has continuations", commentsResultNext?.comments?.isNotEmpty())

        val nestedCommentsResult = getCommentsResult(getContinuableComment(commentsResult)?.continuationKey)
        assertNotNull("Has nested comments", nestedCommentsResult?.comments?.isNotEmpty())
    }

    @Test
    fun testToggleLike() {
        RetrofitOkHttpHelper.authHeaders["Authorization"] = TestHelpers.authorizationValue

        val commentsResult = getCommentsResult(getCommentsKey())

        val comments = commentsResult?.comments

        val first = comments?.get(1)

        val continuationKey = first?.commentItem?.continuationKey

        assertNotNull("Has key", continuationKey)

        val nestedComments = getCommentsResult(continuationKey)

        assertNotNull("Has body", nestedComments)

        val likeParams = nestedComments?.activeCommentItem?.likeParams

        assertNotNull("Has like action id", likeParams)

        val commentAction = mCommentsApi.commentAction(CommentsApiParams.getActionQuery(likeParams!!))

        RetrofitHelper.getWithErrors(commentAction)
    }

    private fun getCommentsResult(key: String?): CommentsResult? {
        if (key.isNullOrEmpty()) {
            return null
        }

        val commentsQuery = CommentsApiParams.getCommentsQuery(key)
        val wrapper = mCommentsApi.getComments(commentsQuery)
        return RetrofitHelper.get(wrapper)
    }

    private fun getCommentsKey(): String? {
        val watchNextResult = mWatchNextApi.getWatchNextResult(WatchNextApiHelper.getWatchNextQuery(AppClient.TV, TestHelpers.VIDEO_ID_CAPTIONS))
        val watchNext = watchNextResult.execute().body()
        val commentsKey = watchNext?.commentPanel?.topCommentsToken
        return commentsKey
    }

    private fun getContinuableComment(commentsResult: CommentsResult?): CommentRenderer? {
        commentsResult?.comments?.forEach {
            val commentItem = it?.commentItem
            if (commentItem?.continuationKey != null) return commentItem
        }

        return null
    }
}
