package com.campsite1191.cove.util.helpers

import kotlin.random.Random
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HelpersTest {

    @Test
    fun testNearlyEqual() {
        assertTrue("Values is equal", Helpers.nearlyEqual(59.96f, 60.004f, 0.1f))
        assertTrue("Values is equal", Helpers.nearlyEqual(60.004f, 59.96f, 0.1f))
        assertFalse("Values not equal", Helpers.nearlyEqual(59.96f, 24.554f, 1f))
        assertFalse("Values not equal", Helpers.nearlyEqual(24.554f, 59.96f, 1f))
        assertTrue("Values is equal", Helpers.nearlyEqual(59.96f, 24.554f, 36f))
        assertTrue("Values is equal", Helpers.nearlyEqual(24.554f, 59.96f, 36f))
    }

    /**
     * The split without a regex keeps String.split's rules: a leading empty part stays, the trailing ones go
     */
    @Test
    fun splitLikeStringSplit() {
        val cases = arrayOf(
            "a", "a&vi;b", "&vi;a", "a&vi;", "a&vi;&vi;", "&vi;", "&vi;&vi;", "a&vi;&vi;b", "&vi;&vi;a&vi;&vi;", "a&vi",
            "a&vi;b&vi;null&vi;", "&vi;&vi;&vi;b"
        )

        for (data in cases) {
            assertArrayEquals(data, splitLikePattern(data, "&vi;"), Helpers.split(data, "&vi;"))
        }

        assertArrayEquals(arrayOf<String>(), Helpers.split(" ", "&vi;"))
        assertArrayEquals(arrayOf("a", "b"), Helpers.split("a|b", "|")) // a regex character taken as it is
    }

    @Test
    fun splitLikeStringSplitOnRandomData() {
        val random = Random(42)
        val pieces = arrayOf("", "a", "bc", "&", "vi", ";", "&vi;", "&v", "null", "1.5")

        repeat(10_000) {
            val data = StringBuilder("x")
            val count = random.nextInt(8)

            for (i in 0 until count) {
                data.append(pieces[random.nextInt(pieces.size)])
            }

            val value = data.toString()
            assertArrayEquals(value, splitLikePattern(value, "&vi;"), Helpers.split(value, "&vi;"))
        }
    }

    /**
     * The same results as the String.matches they replace
     */
    @Test
    fun numbersAndWords() {
        val values = arrayOf(
            "", "1", "-1", "+15", "1.0", "-1.0", ".5", "5.", "1e5", "abc", "12:34", "a1", " 1", "1 ", "LIVE", "4K", "-", "１２",
            "+", ".", "-.", "-.5", "1.2.3", "1..5", "--1", "+-1", "0", "00.00", "1\n", "754000", "45.833332", "١٢", "۱۲:۳۴", "-۱.۲", "१२"
        )

        for (value in values) {
            assertMatchesLikeRegex(value)
        }

        assertFalse(Helpers.isNumeric(null))
        assertFalse(Helpers.isInteger(null))
    }

    @Test
    fun numbersLikeRegexOnRandomData() {
        val random = Random(42)
        val chars = charArrayOf('0', '5', '9', '-', '+', '.', 'a', ' ', 'e', '\u0661', '\u06F1', '\uFF11')

        repeat(20_000) {
            val value = StringBuilder()
            val length = random.nextInt(7)

            for (i in 0 until length) {
                value.append(chars[random.nextInt(chars.size)])
            }

            assertMatchesLikeRegex(value.toString())
        }
    }

    /**
     * The numbers as Android's regex sees them: its \d takes any decimal digit, while the JVM's takes 0-9 only
     */
    private fun assertMatchesLikeRegex(value: String) {
        assertEquals(value, Regex("(?U)^[-+]?\\d*\\.?\\d+$").matches(value), Helpers.isNumeric(value))
        assertEquals(value, Regex("(?U)^[-+]?\\d+$").matches(value), Helpers.isInteger(value))
        assertEquals(value, "^.*[^\\d\\W]+.*$".toRegex().matches(value), Helpers.hasWords(value))
        assertEquals(value, "^.*[-+]?\\d*\\.?\\d+.*$".toRegex().matches(value), Helpers.hasDigits(value))
    }

    private fun splitLikePattern(data: String, delimiter: String): Array<String> {
        val pattern = Regex(Regex.escape(delimiter))
        if (!pattern.containsMatchIn(data)) {
            return arrayOf(data)
        }
        return pattern.split(data).dropLastWhile { it.isEmpty() }.toTypedArray()
    }
}
