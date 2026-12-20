package com.liskovsoft.smartyoutubetv2.tv.ui.widgets.chat

import com.liskovsoft.smartyoutubetv2.common.R as CommonR

import android.content.Context
import android.text.SpannableString
import android.text.Spanned
import android.text.TextUtils
import com.liskovsoft.mediaserviceinterfaces.data.ChatItem
import com.liskovsoft.mediaserviceinterfaces.data.CommentItem
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.utils.Utils
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.googlecommon.common.helpers.ServiceHelper
import java.util.Date

class ChatItemMessage {
    var id: String? = null
        private set
    var text: CharSequence? = null
        private set
    var user: ChatItemAuthor? = null
        private set
    var createdAt: Date? = null
        private set
    var commentItem: CommentItem? = null
        private set

    companion object {
        private const val MAX_LENGTH = 700
        private const val LINE_LENGTH = 30

        @JvmStatic
        fun from(chatItem: ChatItem): ChatItemMessage {
            val message = ChatItemMessage()
            message.id = chatItem.getId()
            val chatMessage = chatItem.getMessage()

            if (chatMessage != null && chatMessage.trim().isNotEmpty()) {
                message.text = TextUtils.concat(Utils.bold(chatItem.getAuthorName()), ": ", chatMessage)
            }

            message.user = ChatItemAuthor.from(chatItem)
            message.createdAt = Date()

            return message
        }

        @JvmStatic
        fun from(context: Context, commentItem: CommentItem): ChatItemMessage {
            val message = ChatItemMessage()
            message.id = commentItem.getId()
            val comment = commentItem.getMessage()

            if (comment != null && comment.trim().isNotEmpty()) {
                val header = ServiceHelper.combineItems(
                    " " + Video.TERTIARY_TEXT_DELIM + " ",
                    authorWithBadge(commentItem),
                    commentItem.getLikeCount()?.let { likes(it) },
                    commentItem.getPublishedDate(),
                    commentItem.getReplyCount(),
                    if (commentItem.isLiked()) "(%s)".format(context.getString(CommonR.string.you_liked)) else null
                )
                message.text = TextUtils.concat(Utils.bold(header), "\n", Utils.createSmallNewLine(), comment)
            }

            message.user = ChatItemAuthor.from(commentItem)
            message.createdAt = Date()
            message.commentItem = commentItem

            return message
        }

        /**
         * The like count with its thumb: the Compose list draws the icon (see ChatIconSpan), as the player's line does.
         */
        private fun likes(likeCount: String): CharSequence {
            // The icon leads, as in the player's metadata line
            val result = SpannableString(" " + Helpers.NON_BREAKING_SPACE + likeCount)
            result.setSpan(ChatIconSpan(R.drawable.modern_ic_thumb_up), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

            return result
        }

        /**
         * The author's name, with YouTube's verified check after it when the author has one: the Compose list draws the
         * icon (see ChatIconSpan), as the player's line draws its metadata icons.
         */
        private fun authorWithBadge(commentItem: CommentItem): CharSequence? {
            val authorName = commentItem.getAuthorName()

            if (!commentItem.isAuthorVerified() || authorName == null) {
                return authorName
            }

            val badge = SpannableString(" ")
            badge.setSpan(ChatIconSpan(R.drawable.modern_ic_check_circle_filled), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

            return TextUtils.concat(authorName, badge)
        }

        @JvmStatic
        fun fromSplit(context: Context, commentItem: CommentItem): List<ChatItemMessage> {
            val text = commentItem.getMessage()

            if (text != null && shouldSplit(commentItem)) {
                val comments = splitByWidth(text, getRealMaxLen(text))
                val result = ArrayList<ChatItemMessage>()

                for (i in comments.indices) {
                    val prefix = if (i > 0) "..." else ""
                    val postfix = if (i < comments.size - 1) "..." else ""
                    val comment = prefix + comments[i] + postfix
                    result.add(from(context, object : CommentItem {
                        override fun getId(): String? = comment.hashCode().toString()

                        override fun getMessage(): String? = comment

                        override fun getAuthorName(): String? = commentItem.getAuthorName()

                        override fun isAuthorVerified(): Boolean = commentItem.isAuthorVerified()

                        override fun getAuthorPhoto(): String? = commentItem.getAuthorPhoto()

                        override fun getPublishedDate(): String? = commentItem.getPublishedDate()

                        override fun getNestedCommentsKey(): String? = commentItem.getNestedCommentsKey()

                        override fun isLiked(): Boolean = commentItem.isLiked()

                        override fun getLikeCount(): String? = commentItem.getLikeCount()

                        override fun getReplyCount(): String? = commentItem.getReplyCount()

                        override fun isEmpty(): Boolean = commentItem.isEmpty()
                    }))
                }

                return result
            }

            return listOf(from(context, commentItem))
        }

        @JvmStatic
        fun shouldSplit(commentItem: CommentItem?): Boolean {
            val text = commentItem?.getMessage() ?: return false

            return width(text) > getRealMaxLen(text)
        }

        /**
         * How much of the text fits a card, in display width (see [width]): each line of it takes at least a line of the card
         */
        private fun getRealMaxLen(text: String?): Int {
            if (text == null) {
                return -1
            }

            // As String.split: trailing empty lines don't count
            val split = text.split("\n").dropLastWhile { it.isEmpty() }

            if (split.size == 1) {
                return MAX_LENGTH
            }

            var realCount = 0
            var fakeCount = 0

            for (line in split) {
                val lineWidth = width(line)
                val lines = maxOf(1, (lineWidth + LINE_LENGTH - 1) / LINE_LENGTH)
                realCount += lineWidth
                fakeCount += lines * LINE_LENGTH

                if (fakeCount > MAX_LENGTH) {
                    return realCount
                }
            }

            return MAX_LENGTH
        }

        /**
         * Display width: CJK (Chinese, Japanese, Korean) and other full-width characters take about twice the room of Latin ones. Counted
         * in characters, a Japanese comment that fit the limit didn't fit its card.
         */
        @JvmStatic
        fun width(text: CharSequence): Int = width(text, 0, text.length)

        private fun width(text: CharSequence, start: Int, end: Int): Int {
            var result = 0
            var i = start

            while (i < end) {
                val codePoint = Character.codePointAt(text, i)
                result += width(codePoint)
                i += Character.charCount(codePoint)
            }

            return result
        }

        private fun width(codePoint: Int): Int = if (isWide(codePoint)) 2 else 1

        private fun isWide(codePoint: Int): Boolean =
            (codePoint in 0x1100..0x115F) // Hangul Jamo
                || (codePoint in 0x2E80..0xA4CF) // CJK radicals and symbols, Hiragana, Katakana, Bopomofo, ideographs, Yi
                || (codePoint in 0xAC00..0xD7A3) // Hangul syllables
                || (codePoint in 0xF900..0xFAFF) // CJK compatibility ideographs
                || (codePoint in 0xFE30..0xFE4F) // CJK compatibility forms
                || (codePoint in 0xFF00..0xFF60) // Full-width forms
                || (codePoint in 0xFFE0..0xFFE6) // Full-width signs
                || codePoint > 0xFFFF // Emoji and the CJK ideographs beyond the BMP

        /**
         * Pieces of at most maxWidth (see [width]). A piece ends at its last space when that's in its latter half; otherwise it's cut
         * inside the text, as CJK has no spaces (split at spaces only, a Japanese comment stayed in one piece), and an early space (e.g.
         * "Great video! " before the Japanese) made a piece of a few words. Never inside a character: an emoji cut in two showed as garbage.
         */
        @JvmStatic
        fun splitByWidth(text: String, maxWidth: Int): List<String> {
            val result = ArrayList<String>()

            if (maxWidth <= 0) {
                result.add(text)
                return result
            }

            val length = text.length
            var start = 0

            while (start < length) {
                // The end of the longest piece that fits, at least one character
                var end = start
                var pieceWidth = 0

                while (end < length) {
                    val codePoint = text.codePointAt(end)
                    val codePointWidth = width(codePoint)

                    if (end > start && pieceWidth + codePointWidth > maxWidth) {
                        break
                    }

                    pieceWidth += codePointWidth
                    end += Character.charCount(codePoint)
                }

                if (end >= length) {
                    result.add(text.substring(start))
                    break
                }

                var next = end

                if (!Character.isWhitespace(text[end])) {
                    val space = lastSpace(text, start, end)

                    if (space != -1 && width(text, start, space) >= maxWidth / 2) {
                        end = space
                        next = space
                    }
                }

                result.add(text.substring(start, end))

                // The next piece starts at a word, not at the spaces between
                while (next < length && Character.isWhitespace(text[next])) {
                    next++
                }

                start = next
            }

            return result
        }

        /**
         * Of a space (a line end too) in text from start to end, -1 for none. Spaces are never half of an emoji, so the chars are scanned.
         */
        private fun lastSpace(text: String, start: Int, end: Int): Int {
            for (i in end - 1 downTo start + 1) {
                if (Character.isWhitespace(text[i])) {
                    return i
                }
            }

            return -1
        }
    }
}
