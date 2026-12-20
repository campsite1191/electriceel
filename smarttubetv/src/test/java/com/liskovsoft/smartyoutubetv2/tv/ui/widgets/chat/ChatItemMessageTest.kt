package com.liskovsoft.smartyoutubetv2.tv.ui.widgets.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * How a long comment is split into cards (see ChatItemMessage#splitByWidth)
 */
class ChatItemMessageTest {
    /**
     * Japanese has no spaces: split at spaces only, it stayed in one piece. Each kana counts twice.
     */
    @Test
    fun cjk_isSplitInsideTheText() {
        val text = repeat("これは日本語のコメントです", 150) // 1950 chars, 3900 wide

        val pieces = ChatItemMessage.splitByWidth(text, MAX_WIDTH)

        assertEquals(6, pieces.size)
        assertEquals(text, String.join("", pieces))

        for (piece in pieces) {
            assertTrue(piece, ChatItemMessage.width(piece) <= MAX_WIDTH)
        }

        assertEquals(MAX_WIDTH, ChatItemMessage.width(pieces[0]))
    }

    /**
     * An emoji is two chars (a surrogate pair): cut between them, it showed as garbage on both cards
     */
    @Test
    fun cjkWithEmoji_isntCutInsideAnEmoji() {
        val text = repeat("あいう😀", 1000)

        val pieces = ChatItemMessage.splitByWidth(text, MAX_WIDTH)

        assertTrue(pieces.size > 1)
        assertEquals(text, String.join("", pieces))

        for (piece in pieces) {
            assertFalse(piece, Character.isHighSurrogate(piece[piece.length - 1]))
            assertFalse(piece, Character.isLowSurrogate(piece[0]))
            assertTrue(piece, ChatItemMessage.width(piece) <= MAX_WIDTH)
        }
    }

    /**
     * A few English words before the Japanese: cut at their space, the first card was just "Great video!"
     */
    @Test
    fun earlySpace_doesntMakeATinyPiece() {
        val text = "Great video! " + repeat("日本", 600)

        val pieces = ChatItemMessage.splitByWidth(text, MAX_WIDTH)

        assertTrue(pieces[0], pieces[0].startsWith("Great video! 日本"))
        // Full but for the room of one more kana (13 + 2 × 343 = 699)
        assertEquals(MAX_WIDTH - 1, ChatItemMessage.width(pieces[0]))
        assertEquals(text, String.join("", pieces))
    }

    /**
     * English is still cut at a space, between whole words, the space dropped
     */
    @Test
    fun english_isSplitBetweenWords() {
        val text = repeat("The quick brown fox jumps over the lazy dog. ", 50).trim() // 2249 chars

        val pieces = ChatItemMessage.splitByWidth(text, MAX_WIDTH)

        assertEquals(4, pieces.size)
        assertEquals(text, String.join(" ", pieces))

        for (piece in pieces) {
            assertTrue(piece, piece.length <= MAX_WIDTH)
            assertFalse(piece, piece.startsWith(" ") || piece.endsWith(" "))
        }

        assertTrue(pieces[0], pieces[0].length >= MAX_WIDTH / 2)
    }

    @Test
    fun width_countsFullWidthTwice() {
        assertEquals(5, ChatItemMessage.width("Hello"))
        assertEquals(4, ChatItemMessage.width("日本"))
        assertEquals(4, ChatItemMessage.width("한국"))
        assertEquals(2, ChatItemMessage.width("😀"))
    }

    companion object {
        private const val MAX_WIDTH = 700

        private fun repeat(text: String, times: Int): String {
            val builder = StringBuilder()

            for (i in 0 until times) {
                builder.append(text)
            }

            return builder.toString()
        }
    }
}
