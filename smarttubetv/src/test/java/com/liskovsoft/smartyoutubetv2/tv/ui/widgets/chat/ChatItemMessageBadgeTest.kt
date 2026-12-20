package com.liskovsoft.smartyoutubetv2.tv.ui.widgets.chat

import android.text.Spanned
import androidx.test.platform.app.InstrumentationRegistry
import com.liskovsoft.mediaserviceinterfaces.data.CommentItem
import com.liskovsoft.smartyoutubetv2.tv.R
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/**
 * The verified check after a comment author's name: the Compose list draws the [ChatIconSpan] the message builds.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31], application = android.app.Application::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
class ChatItemMessageBadgeTest {
    @Test
    fun verifiedAuthorHasTheBadge() {
        val spans = iconSpans(comment(verified = true))

        assertTrue(spans.any { it.iconRes == R.drawable.modern_ic_check_circle_filled })
    }

    @Test
    fun authorWithoutBadgeHasNone() {
        val spans = iconSpans(comment(verified = false))

        assertTrue(spans.isEmpty())
    }

    private fun iconSpans(item: CommentItem): List<ChatIconSpan> {
        val context = InstrumentationRegistry.getInstrumentation().context
        val text = ChatItemMessage.from(context, item).text as Spanned

        return text.getSpans(0, text.length, ChatIconSpan::class.java).toList()
    }

    private fun comment(verified: Boolean): CommentItem = object : CommentItem {
        override val id: String get() = "1"
        override val message: String get() = "Nice video"
        override val authorName: String get() = "Blender"
        override val isAuthorVerified: Boolean get() = verified
        override val authorPhoto: String? get() = null
        override val publishedDate: String get() = "1 day ago"
        override val nestedCommentsKey: String? get() = null
        override val isLiked: Boolean get() = false
        override val likeCount: String? get() = null
        override val replyCount: String? get() = null
        override fun isEmpty(): Boolean = false
    }
}
