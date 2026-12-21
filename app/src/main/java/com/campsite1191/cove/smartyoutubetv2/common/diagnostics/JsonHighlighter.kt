package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan

/**
 * Colors JSON for reading (see the Debugging panel's Preview data): its keys, strings, numbers, and true, false and null. The rest
 * keeps the text's color. JSON cut short is colored too: a string left open runs to the end.
 */
object JsonHighlighter {
    private val LITERALS = arrayOf("true", "false", "null")

    @JvmStatic
    fun highlight(json: CharSequence, keyColor: Int, stringColor: Int, numberColor: Int, literalColor: Int): SpannableStringBuilder {
        val result = SpannableStringBuilder(json)
        val length = json.length
        var i = 0

        while (i < length) {
            val c = json[i]
            var end: Int

            if (c == '"') {
                end = getStringEnd(json, i)
                // A key is followed by its colon
                color(result, i, end, if (getNextNonSpace(json, end) == ':') keyColor else stringColor)
            } else if (c == '-' || isDigit(c)) {
                end = i + 1

                while (end < length && isNumberPart(json[end])) {
                    end++
                }

                color(result, i, end, numberColor)
            } else {
                val literalEnd = getLiteralEnd(json, i)

                if (literalEnd > i) {
                    end = literalEnd
                    color(result, i, end, literalColor)
                } else {
                    end = i + 1
                }
            }

            i = end
        }

        return result
    }

    /**
     * Past its closing quote, or the end of the text when it has none
     */
    private fun getStringEnd(json: CharSequence, start: Int): Int {
        var i = start + 1

        while (i < json.length) {
            val c = json[i]

            if (c == '\\') {
                i++ // escaped, e.g. \"
            } else if (c == '"') {
                return i + 1
            }

            i++
        }

        return json.length
    }

    /**
     * 0 at the end of the text
     */
    private fun getNextNonSpace(json: CharSequence, start: Int): Char {
        for (i in start until json.length) {
            val c = json[i]

            if (c != ' ' && c != '\n' && c != '\r' && c != '\t') {
                return c
            }
        }

        return 0.toChar()
    }

    /**
     * Past true, false or null starting there, else the start
     */
    private fun getLiteralEnd(json: CharSequence, start: Int): Int {
        for (literal in LITERALS) {
            val end = start + literal.length

            if (end <= json.length && literal.contentEquals(json.subSequence(start, end))) {
                return end
            }
        }

        return start
    }

    private fun isDigit(c: Char): Boolean {
        return c in '0'..'9'
    }

    private fun isNumberPart(c: Char): Boolean {
        return isDigit(c) || c == '.' || c == 'e' || c == 'E' || c == '+' || c == '-'
    }

    private fun color(text: SpannableStringBuilder, start: Int, end: Int, color: Int) {
        text.setSpan(ForegroundColorSpan(color), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
}
