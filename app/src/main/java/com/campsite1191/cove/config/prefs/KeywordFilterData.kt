package com.campsite1191.cove.config.prefs

import android.content.Context
import androidx.core.view.isNotEmpty
import com.campsite1191.cove.config.prefs.AppPrefs.ProfileChangeListener
import com.campsite1191.cove.manager.KeywordFilter
import com.campsite1191.cove.util.helpers.Helpers
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Collections
import java.util.TreeSet
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The keywords that hide videos by their title (see KeywordFilter). Kept as lower case words split by a space.<br></br>
 * Each account has its own keywords.
 */
@Singleton
class KeywordFilterData @Inject constructor(
    @ApplicationContext context: Context,
    private val appPrefs: AppPrefs
) : ProfileChangeListener {
    private val keywordsSet = TreeSet<String>()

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
    fun addKeyword(keyword: CharSequence?): Boolean {
        val normalized = KeywordFilter.normalize(keyword)

        if (normalized == null || !keywordsSet.add(normalized)) {
            return false
        }

        onChanged()
        return true
    }

    /**
     * Saved once for the whole list. The ones without a word or there already are skipped.
     */
    fun addKeywords(keywordsSet: Collection<CharSequence>) {
        var isChanged = false

        for (keyword in keywordsSet) {
            val normalized = KeywordFilter.normalize(keyword)

            if (normalized != null && this.keywordsSet.add(normalized)) {
                isChanged = true
            }
        }

        if (isChanged) {
            onChanged()
        }
    }

    fun removeKeyword(keyword: CharSequence?) {
        val normalized = KeywordFilter.normalize(keyword)

        if (normalized != null && keywordsSet.remove(normalized)) {
            onChanged()
        }
    }

    fun containsKeyword(keyword: CharSequence?): Boolean {
        val normalized = KeywordFilter.normalize(keyword)

        return normalized != null && keywordsSet.contains(normalized)
    }

    /**
     * In the alphabetical order
     */
    val keywords: List<String> get() = ArrayList(keywordsSet)

    val isEmpty: Boolean get() = keywordsSet.isEmpty()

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

        for (keyword in keywordsSet) {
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
        val savedKeywords = if (split != null && split.isNotEmpty()) Helpers.splitArray(split[0]) else emptyArray<String>()

        keywordsSet.clear()

        for (keyword in savedKeywords ?: emptyArray()) {
            // Saved normalized. Normalized again in case the rules change.
            val normalized = KeywordFilter.normalize(keyword)

            if (normalized != null) {
                keywordsSet.add(normalized)
            }
        }

        updateMatchers()
    }

    /**
     * Saved right away: a save still pending when the account changes would go to the new account
     */
    private fun persistState() {
        appPrefs.setProfileData(KEYWORD_FILTER_DATA, Helpers.mergeData(keywordsSet))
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
        const val KEYWORD_FILTER_DATA = "keyword_filter_data"
    }
}
