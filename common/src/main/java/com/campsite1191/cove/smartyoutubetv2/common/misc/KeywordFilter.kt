package com.campsite1191.cove.smartyoutubetv2.common.misc

import android.text.TextUtils
import com.campsite1191.cove.smartyoutubetv2.common.prefs.AiSListFilterData
import java.text.Normalizer
import java.util.Locale
import java.util.TreeMap
import java.util.TreeSet
import java.util.regex.Pattern

/**
 * Hides videos whose title has a keyword of the Hide content setting (see KeywordFilterData).<br></br>
 * A keyword is one or more whole words, matched without case: "live" hides "LIVE: the match" but not "Delivery day".
 */
class KeywordFilter {
    companion object {
        // Letters and digits, with an apostrophe inside ("don't"). The rest splits the words, e.g. "#shorts" is "shorts".
        private val WORD = Pattern.compile("[\\p{L}\\p{M}\\p{N}]+(?:'[\\p{L}\\p{M}\\p{N}]+)*")
        // Split the keywords of a list: commas (the full-width, ideographic and Arabic ones too), semicolons and lines.
        // A keyword never has one: it's words only (see normalize).
        private val KEYWORD_SEPARATOR = Pattern.compile("[,;\\r\\n\\uFF0C\\u3001\\uFF1B\\u060C\\u061B]")

        // The letter of the words that start with a digit
        const val DIGITS_LETTER = "#"

        /**
         * Often unwanted, picked in the settings instead of entered
         */
        @JvmField
        val COMMON_KEYWORDS = arrayOf(
            "asmr", "challenge", "compilation", "drama", "exposed", "gone wrong", "highlights", "live", "meme", "memes",
            "mukbang", "podcast", "prank", "reaction", "reactions", "reacts", "shorts", "spoiler", "spoilers", "tier list",
            "tiktok", "trailer", "unboxing"
        )

        /**
         * @return the lower case words of the text, in order and with repeats. Empty for null.
         */
        @JvmStatic
        fun getWords(text: CharSequence?): List<String> {
            if (text == null) {
                return emptyList()
            }

            val words = mutableListOf<String>()
            // The typographic apostrophe is the same word: "don’t" is "don't"
            val matcher = WORD.matcher(text.toString().replace('\u2019', '\''))

            while (matcher.find()) {
                words.add(matcher.group().lowercase(Locale.ROOT))
            }

            return words
        }

        /**
         * @return the keyword as it's kept: lower case words split by a space, e.g. "Tier-List!" is "tier list". Null without words.
         */
        @JvmStatic
        fun normalize(keyword: CharSequence?): String? {
            val words = getWords(keyword)

            return if (words.isEmpty()) null else TextUtils.join(" ", words)
        }

        /**
         * @return the keywords of a list, as they're kept (see [normalize]) and once each in the list order:
         * "Funny cats, ASMR; asmr" is "funny cats" and "asmr". Empty without words.
         */
        @JvmStatic
        fun splitKeywords(text: CharSequence?): List<String> {
            if (text == null) {
                return emptyList()
            }

            val keywords = linkedSetOf<String>()

            for (part in KEYWORD_SEPARATOR.split(text)) {
                val keyword = normalize(part)

                if (keyword != null) {
                    keywords.add(keyword)
                }
            }

            return ArrayList(keywords)
        }

        /**
         * The words of a title to pick from, once each in the title order
         */
        @JvmStatic
        fun getTitleWords(title: CharSequence?): List<String> {
            return ArrayList(LinkedHashSet(getWords(title)))
        }

        /**
         * Every word of the titles once, in the alphabetical order. The case doesn't matter.
         */
        @JvmStatic
        fun getUniqueWords(titles: Iterable<CharSequence?>): List<String> {
            val words: MutableSet<String> = TreeSet()

            for (title in titles) {
                words.addAll(getWords(title))
            }

            return ArrayList(words)
        }

        /**
         * The words by their first letter, e.g. for tabs. The letters are in the alphabetical order after [DIGITS_LETTER].
         * The words keep their order.
         */
        @JvmStatic
        fun groupByLetter(words: List<String?>): Map<String, List<String>> {
            val groups = TreeMap<String, MutableList<String>>(Comparator<String> { letter1, letter2 ->
                when {
                    letter1 == letter2 -> 0
                    DIGITS_LETTER == letter1 -> -1
                    DIGITS_LETTER == letter2 -> 1
                    else -> letter1.compareTo(letter2)
                }
            })

            for (word in words) {
                if (word.isNullOrEmpty()) {
                    continue
                }

                val letter = getLetter(word)
                val group = groups.getOrPut(letter) { ArrayList() }

                group.add(word)
            }

            return groups
        }

        /**
         * @return the upper case first letter without its accent ("église" is "E"), or [DIGITS_LETTER]
         */
        @JvmStatic
        fun getLetter(word: String): String {
            val first = Character.codePointAt(word, 0)

            if (Character.isDigit(first)) {
                return DIGITS_LETTER
            }

            // An accented letter is the letter and the accent
            val base = Normalizer.normalize(String(Character.toChars(first)), Normalizer.Form.NFD)

            // Not String.toUpperCase: "ß" would be "SS"
            return String(Character.toChars(Character.toUpperCase(Character.codePointAt(base, 0))))
        }

        /**
         * The feeds, the subscription groups with their rows of Home among them, and search. The lists the user made (history,
         * playlists, Watch later) and the local ones (e.g. the playback queue) are left alone.
         *
         * @param section the section of the group (see VideoGroup.getAiSListSection)
         */
        @JvmStatic
        fun isSupportedSection(section: Int): Boolean {
            return when (section) {
                AiSListFilterData.SECTION_HOME,
                AiSListFilterData.SECTION_SEARCH,
                AiSListFilterData.SECTION_SUBSCRIPTIONS,
                AiSListFilterData.SECTION_CHANNEL_GROUPS,
                AiSListFilterData.SECTION_SUGGESTIONS,
                AiSListFilterData.SECTION_CHANNELS,
                AiSListManager.SECTION_CHANNEL_PAGE -> true
                else -> false
            }
        }
    }
}
