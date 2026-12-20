package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.annotation.SuppressLint
import android.content.Context
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.misc.KeywordFilter
import com.campsite1191.cove.smartyoutubetv2.common.prefs.AppPrefs.ProfileChangeListener
import java.util.Collections
import java.util.TreeSet

/**
 * The keywords that hide videos by their title (see KeywordFilter). Kept as lower case words split by a space.<br></br>
 * Each account has its own keywords.
 */
class KeywordFilterData private constructor(context: Context) : ProfileChangeListener {
    private val appPrefs: AppPrefs = AppPrefs.instance(context)
    private val keywords: MutableSet<String> = TreeSet<String>()

    // Read while the videos are added, maybe off the main thread. Replaced on each change.
    @Volatile
    private var words: Set<String> = emptySet()

    @Volatile
    private var phrases: List<List<String>> = emptyList()

    init {
        appPrefs.addListener(this)
        restoreState()
    }

    /**
     * @return false when there's no word in it or it's there already
     */
    fun addKeyword(keyword: CharSequence): Boolean {
        val normalized = KeywordFilter.normalize(keyword) ?: return false

        if (!keywords.add(normalized)) {
            return false
        }

        onChanged()
        return true
    }

    /**
     * Saved once for the whole list. The ones without a word or there already are skipped.
     */
    fun addKeywords(keywords: Collection<out CharSequence>) {
        var isChanged = false

        for (keyword in keywords) {
            val normalized = KeywordFilter.normalize(keyword)

            if (normalized != null && this.keywords.add(normalized)) {
                isChanged = true
            }
        }

        if (isChanged) {
            onChanged()
        }
    }

    fun removeKeyword(keyword: CharSequence) {
        val normalized = KeywordFilter.normalize(keyword)

        if (normalized != null && keywords.remove(normalized)) {
            onChanged()
        }
    }

    fun containsKeyword(keyword: CharSequence): Boolean {
        val normalized = KeywordFilter.normalize(keyword)

        return normalized != null && keywords.contains(normalized)
    }

    /**
     * In the alphabetical order
     */
    fun getKeywords(): List<String> = ArrayList(keywords)

    fun isEmpty(): Boolean = keywords.isEmpty()

    /**
     * The title has one of the keywords
     */
    fun isHidden(title: CharSequence?): Boolean {
        val words = words
        val phrases = phrases

        if (title == null || (words.isEmpty() && phrases.isEmpty())) {
            return false
        }

        val titleWords = KeywordFilter.getWords(title)

        for (word in titleWords) {
            if (words.contains(word)) {
                return true
            }
        }

        for (phrase in phrases) {
            if (Collections.indexOfSubList(titleWords, phrase) != -1) {
                return true
            }
        }

        return false
    }

    private fun onChanged() {
        updateMatchers()
        persistState()
    }

    private fun updateMatchers() {
        val words = HashSet<String>()
        val phrases = ArrayList<List<String>>()

        for (keyword in keywords) {
            val keywordWords = KeywordFilter.getWords(keyword)

            if (keywordWords.size == 1) {
                words.add(keywordWords[0])
            } else {
                phrases.add(keywordWords)
            }
        }

        this.words = words
        this.phrases = phrases
    }

    private fun restoreState() {
        val split = Helpers.splitData(appPrefs.getProfileData(KEYWORD_FILTER_DATA))
        // Not parsed as strings: that would drop the keyword "null"
        val keywords = if (split != null && split.isNotEmpty()) Helpers.splitArray(split[0]) else emptyArray()

        this.keywords.clear()

        for (keyword in keywords ?: emptyArray()) {
            // Saved normalized. Normalized again in case the rules change.
            val normalized = KeywordFilter.normalize(keyword)

            if (normalized != null) {
                this.keywords.add(normalized)
            }
        }

        updateMatchers()
    }

    /**
     * Saved right away: a save still pending when the account changes would go to the new account
     */
    private fun persistState() {
        appPrefs.setProfileData(KEYWORD_FILTER_DATA, Helpers.mergeData(keywords))
    }

    override fun onProfileChanged() {
        restoreState()
    }

    override fun onProfileDataSynced(keys: Set<String>) {
        if (keys.contains(KEYWORD_FILTER_DATA)) {
            onProfileChanged()
        }
    }

    companion object {
        @JvmField
        val KEYWORD_FILTER_DATA = "keyword_filter_data"

        @SuppressLint("StaticFieldLeak")
        private var instance: KeywordFilterData? = null

        @JvmStatic
        fun instance(context: Context?): KeywordFilterData =
            instance ?: KeywordFilterData(checkNotNull(context).applicationContext).also { instance = it }

        /**
         * The next instance reads the saved values again
         */
        @JvmStatic
        fun resetInstanceForTesting() {
            instance = null
        }
    }
}
