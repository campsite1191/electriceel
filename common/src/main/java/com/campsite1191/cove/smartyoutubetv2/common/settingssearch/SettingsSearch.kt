package com.campsite1191.cove.smartyoutubetv2.common.settingssearch

import android.text.TextUtils
import org.apache.commons.text.similarity.DamerauLevenshteinDistance
import org.apache.commons.text.similarity.SimilarityInput
import java.text.Normalizer
import java.util.Collections
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.regex.Pattern

private const val TITLE_STARTS = 0
private const val TITLE_HAS = 1
private const val WORDS_IN_TITLE = 2
private const val CHOICE_HAS = 3
private const val WORDS_FOUND = 4
private const val TYPOS_IN_TITLE = 5
private const val TYPOS_FOUND = 6
private const val NO_MATCH = 7

/**
 * Words this long have one typo, then two (the defaults of Meilisearch): shorter ones collide, e.g. hide and side
 */
private const val ONE_TYPO_LENGTH = 5
private const val TWO_TYPOS_LENGTH = 9
private val ONE_TYPO = DamerauLevenshteinDistance(1)
private val TWO_TYPOS = DamerauLevenshteinDistance(2)

private fun startsWith(texts: List<String>, text: String): Boolean {
    for (item in texts) {
        if (item.startsWith(text)) {
            return true
        }
    }

    return false
}

private fun contains(texts: List<String>, text: String): Boolean {
    for (item in texts) {
        if (item.contains(text)) {
            return true
        }
    }

    return false
}

/**
 * The typos a word of this length may have
 */
private fun getTypoLimit(length: Int): Int =
    if (length < ONE_TYPO_LENGTH) 0 else if (length < TWO_TYPOS_LENGTH) 1 else 2

/**
 * The settings search: the settings with each word typed, in any order, in their name, their choices or the place they're in
 * (e.g. "player buffer": Video buffer, in Player). A word may be part of a word, and from 5 letters have a typo (two from 9).
 * Case and accents don't matter. When the app isn't in English, the English names are searched too.<br></br>
 * The order: the name that starts with the text typed, has it, has each word; a choice that has the text; each word anywhere;
 * then the same with typos. Inside each, the settings found in the language of the app before the ones found by their English
 * name only, then the order of the settings.
 */
class SettingsSearch private constructor() {
    companion object {
        private val MARKS = Pattern.compile("\\p{M}+")
        private val SPACES = Pattern.compile("\\s+")
        private val NOT_WORD = Pattern.compile("[^\\p{L}\\p{N}]+")

        /**
         * @return at most max: none when no setting has the text
         */
        @JvmStatic
        fun find(entries: List<SettingEntry>, text: String, max: Int): List<SettingEntry> {
            val query = normalize(text)

            if (query.isEmpty() || entries.isEmpty()) {
                return Collections.emptyList()
            }

            val parsed = Query(query)
            // Each rank twice: found in the language of the app, then by the English name only
            val groups: MutableList<MutableList<SettingEntry>> = ArrayList()

            for (i in 0 until NO_MATCH * 2) {
                groups.add(ArrayList())
            }

            for (entry in entries) {
                val rank = match(entry.texts, parsed)
                val englishTexts = entry.english
                val withEnglish = entry.withEnglish

                // Its English names only when they have one of the words typed: otherwise they can't find it higher
                if (rank > TITLE_STARTS && englishTexts != null && withEnglish != null && parsed.isIn(englishTexts)) {
                    val englishRank = match(withEnglish, parsed)

                    if (englishRank < rank) {
                        groups[englishRank * 2 + 1].add(entry)
                        continue
                    }
                }

                if (rank != NO_MATCH) {
                    groups[rank * 2].add(entry)
                }
            }

            val result = ArrayList<SettingEntry>()
            val shown = HashSet<String>()

            for (group in groups) {
                for (entry in group) {
                    if (result.size >= max) {
                        return result
                    }

                    // A card and the untitled list of its panel are one setting: the list is named as its card
                    if (shown.add(entry.sameKey)) {
                        result.add(entry)
                    }
                }
            }

            return result
        }

        private fun match(texts: Texts, query: Query): Int {
            val text = query.text

            if (startsWith(texts.titles, text)) {
                return TITLE_STARTS
            }

            if (contains(texts.titles, text)) {
                return TITLE_HAS
            }

            val count = query.words.size
            val inTitle = BooleanArray(count)
            val inChoice = BooleanArray(count)
            val inPath = BooleanArray(count)
            var isAllInTitle = count > 0

            for (i in 0 until count) {
                val word = query.words[i]
                inTitle[i] = contains(texts.titles, word)
                inChoice[i] = !inTitle[i] && contains(texts.choices, word)
                inPath[i] = !inTitle[i] && !inChoice[i] && contains(texts.paths, word)
                isAllInTitle = isAllInTitle && inTitle[i]
            }

            if (isAllInTitle) {
                return WORDS_IN_TITLE
            }

            if (contains(texts.choices, text)) {
                return CHOICE_HAS
            }

            if (count == 0) {
                return NO_MATCH
            }

            if (isFound(inTitle, inChoice, inPath)) {
                return WORDS_FOUND
            }

            var isTitleByTypo = true

            for (i in 0 until count) {
                if (!isTitleByTypo) {
                    break
                }

                isTitleByTypo = inTitle[i] || query.isNear(i, texts.titleWords)
            }

            if (isTitleByTypo) {
                return TYPOS_IN_TITLE
            }

            // Each word found, with a typo or not, one of them at least in the name or a choice: the place only helps
            var isNamed = false

            for (i in 0 until count) {
                val isInName = inTitle[i] || inChoice[i] || query.isNear(i, texts.titleWords) ||
                    query.isNear(i, texts.choiceWords)

                if (!isInName && !inPath[i] && !query.isNear(i, texts.pathWords)) {
                    return NO_MATCH
                }

                isNamed = isNamed || isInName
            }

            return if (isNamed) TYPOS_FOUND else NO_MATCH
        }

        /**
         * Each word found, one of them at least in the name or a choice
         */
        private fun isFound(inTitle: BooleanArray, inChoice: BooleanArray, inPath: BooleanArray): Boolean {
            var isNamed = false

            for (i in inTitle.indices) {
                if (!inTitle[i] && !inChoice[i] && !inPath[i]) {
                    return false
                }

                isNamed = isNamed || inTitle[i] || inChoice[i]
            }

            return isNamed
        }

        /**
         * Lower case, without accents, spaces as one, e.g. " Vidéo  buffer" → "video buffer"
         */
        fun normalize(text: String?): String {
            if (text == null) {
                return ""
            }

            val result = MARKS.matcher(Normalizer.normalize(text, Normalizer.Form.NFD)).replaceAll("").lowercase(Locale.ROOT)

            return SPACES.matcher(result).replaceAll(" ").trim()
        }

        /**
         * Its words, once each: split on anything that isn't a letter or a digit, e.g. "auto-frame rate" → auto, frame, rate
         */
        internal fun getWords(texts: List<String>): List<String> {
            val words = LinkedHashSet<String>()

            for (text in texts) {
                for (word in NOT_WORD.split(text)) {
                    if (word.isNotEmpty()) {
                        words.add(word)
                    }
                }
            }

            return ArrayList(words)
        }

        /**
         * The title and the place of the setting, the place without a last part named as the setting (e.g. the untitled list of
         * the Video buffer card is Player, Video buffer, Video buffer: the same as the card)
         */
        internal fun getSameKey(searchTitle: String, path: List<String>): String {
            val remainingPath = if (path.isNotEmpty() && normalize(path[path.size - 1]) == searchTitle) {
                path.subList(0, path.size - 1)
            } else {
                path
            }

            return searchTitle + "\n" + normalize(TextUtils.join("\n", remainingPath))
        }
    }

    /**
     * What a setting is searched by, normalized (see normalize): its title, its choices and the parts of its place, and their
     * words. Made once per setting, not on each letter typed.
     */
    class Texts(titlesList: List<String>, choicesList: List<String>, pathsList: List<String>) {
        val titles: List<String> = Collections.unmodifiableList(titlesList)
        val choices: List<String> = Collections.unmodifiableList(choicesList)
        val paths: List<String> = Collections.unmodifiableList(pathsList)
        val titleWords: List<String> = SettingsSearch.getWords(titles)
        val choiceWords: List<String> = SettingsSearch.getWords(choices)
        val pathWords: List<String> = SettingsSearch.getWords(paths)

        fun plus(texts: Texts): Texts =
            Texts(concat(titles, texts.titles), concat(choices, texts.choices), concat(paths, texts.paths))

        companion object {
            /**
             * @return null when there are none
             */
            @JvmStatic
            fun of(titles: List<String>, choices: List<String>, paths: List<String>): Texts? =
                if (titles.isEmpty() && choices.isEmpty() && paths.isEmpty()) {
                    null
                } else {
                    Texts(titles, choices, paths)
                }

            private fun concat(list1: List<String>, list2: List<String>): List<String> {
                val result = ArrayList<String>(list1)
                result.addAll(list2)
                return result
            }
        }
    }

    /**
     * The text typed, its words, and whether each word is near a word of the settings by typos (worked out once per word of the
     * settings, while the text is searched)
     */
    private class Query(typed: String) {
        val text: String = typed
        val words: List<String> = SettingsSearch.getWords(Collections.singletonList(text))
        private val mLetters: Array<Letters>
        private val mLimits: IntArray
        private val mNear: MutableList<MutableMap<String, Boolean>> = ArrayList()

        /**
         * The letters of a word already paired with a letter typed (see countMissing)
         */
        private var mPaired = BooleanArray(0)

        init {
            mLetters = Array(words.size) { i ->
                val word = words[i]
                Letters(Letters.of(word), word.length)
            }
            mLimits = IntArray(words.size) { i -> getTypoLimit(words[i].length) }

            for (i in words.indices) {
                mNear.add(HashMap())
            }
        }

        /**
         * The word typed is one of them, or the start of one (as it's typed, e.g. "subtitel": subtitles), with no more typos
         * than its length allows
         */
        fun isNear(index: Int, words: List<String>): Boolean {
            if (mLimits[index] == 0) {
                return false
            }

            val near = mNear[index]

            for (word in words) {
                var isNear = near[word]

                if (isNear == null) {
                    isNear = isNear(index, word)
                    near[word] = isNear
                }

                if (isNear == true) {
                    return true
                }
            }

            return false
        }

        private fun isNear(index: Int, word: String): Boolean {
            val limit = mLimits[index]
            val text = words[index]

            // Shorter than the word typed by more than its typos: neither the word nor the start of one
            if (word.length < text.length - limit) {
                return false
            }

            // Each letter typed with no same letter in the part of the word a match can use costs a typo at least: more of them
            // than typos is no match. Never more than the distance, and much cheaper: most words stop here.
            if (countMissing(text, word, minOf(word.length, text.length + limit), limit) > limit) {
                return false
            }

            val distance = if (limit == 1) ONE_TYPO else TWO_TYPOS
            val typed = mLetters[index]
            val letters = Letters.of(word)

            // Over the limit: -1
            if (Math.abs(letters.size - typed.length()) <= limit &&
                distance.apply(typed, Letters(letters, letters.size)) >= 0
            ) {
                return true
            }

            for (length in typed.length() - 1..typed.length() + 1) {
                if (length > 0 && length < letters.size && distance.apply(typed, Letters(letters, length)) >= 0) {
                    return true
                }
            }

            return false
        }

        /**
         * The letters typed with none of the same letter left in the first length letters of the word, counted up to more than
         * max
         */
        private fun countMissing(text: String, word: String, length: Int, max: Int): Int {
            if (mPaired.size < length) {
                mPaired = BooleanArray(length)
            }

            java.util.Arrays.fill(mPaired, 0, length, false)
            var missing = 0

            for (i in text.indices) {
                val letter = text[i]
                var isPaired = false

                for (j in 0 until length) {
                    if (!mPaired[j] && word[j] == letter) {
                        mPaired[j] = true
                        isPaired = true
                        break
                    }
                }

                if (!isPaired) {
                    missing++

                    if (missing > max) {
                        break
                    }
                }
            }

            return missing
        }

        /**
         * The text typed or one of its words is in them, exact or with typos
         */
        fun isIn(texts: Texts): Boolean {
            if (contains(texts.titles, text) || contains(texts.choices, text)) {
                return true
            }

            for (i in words.indices) {
                val word = words[i]

                if (contains(texts.titles, word) || contains(texts.choices, word) || contains(texts.paths, word) ||
                    isNear(i, texts.titleWords) || isNear(i, texts.choiceWords) || isNear(i, texts.pathWords)
                ) {
                    return true
                }
            }

            return false
        }
    }

    /**
     * The letters of a word for DamerauLevenshteinDistance, the same letter always the same object. commons-text 1.15.0 compares
     * the letters with ==, so boxed letters past ASCII never matched (e.g. "субтитр" to "субтитры" was 8 edits, not 1).
     */
    private class Letters(private val mLetters: Array<Any?>, private val mLength: Int) : SimilarityInput<Character> {
        override fun at(index: Int): Character = cast(mLetters[index])

        override fun length(): Int = mLength

        companion object {
            private val SHARED: ConcurrentHashMap<Char, Any> = ConcurrentHashMap()

            fun of(word: String): Array<Any?> {
                val result = arrayOfNulls<Any?>(word.length)

                for (i in result.indices) {
                    val letter = word[i]
                    // A boxed Character, the same object for the same letter (see the class comment)
                    val boxed: Any = letter
                    result[i] = SHARED.putIfAbsent(letter, boxed) ?: boxed
                }

                return result
            }

            @Suppress("UNCHECKED_CAST")
            private fun <T> cast(value: Any?): T = value as T
        }
    }
}
