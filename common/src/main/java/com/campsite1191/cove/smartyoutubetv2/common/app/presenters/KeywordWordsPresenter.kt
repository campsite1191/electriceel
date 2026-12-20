package com.campsite1191.cove.smartyoutubetv2.common.app.presenters

import android.annotation.SuppressLint
import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.views.KeywordWordsView
import com.campsite1191.cove.smartyoutubetv2.common.misc.KeywordFilter
import com.campsite1191.cove.smartyoutubetv2.common.prefs.KeywordFilterData
import java.util.Collections

/**
 * Many words to pick keywords from (e.g. the words of a feed) on the whole screen, a tab per letter.
 * A checked word hides the videos with it in the title.
 */
class KeywordWordsPresenter private constructor(context: Context?) : BasePresenter<KeywordWordsView>(context) {
    private val data: KeywordFilterData = KeywordFilterData.instance(context)
    private var title: String? = null
    private var words: List<String> = Collections.emptyList()
    private var onClose: Runnable? = null

    /**
     * @param onClose runs after Back, e.g. to open the menu that led here again
     */
    fun show(title: String?, words: List<String>, onClose: Runnable?) {
        this.title = title
        this.words = words
        this.onClose = onClose

        // Still open (e.g. the activity is reused)
        if (view != null) {
            updateView()
        }

        getViewManager().startView(KeywordWordsView::class.java)
    }

    override fun onViewInitialized() {
        updateView()
    }

    override fun onFinish() {
        super.onFinish()

        val onClose = onClose
        this.onClose = null

        onClose?.run()
    }

    fun isKeyword(word: String): Boolean = data.containsKeyword(word)

    /**
     * @return the word is a keyword now
     */
    fun toggleKeyword(word: String): Boolean {
        if (data.containsKeyword(word)) {
            data.removeKeyword(word)
            return false
        }

        data.addKeyword(word)
        return true
    }

    private fun updateView() {
        val view = view ?: return
        val context = checkNotNull(context) { "No context" }

        val count = context.resources.getQuantityString(
            R.plurals.keyword_filter_words, words.size, words.size.toString()
        )
        view.update(
            title ?: "",
            context.getString(R.string.keyword_filter_words_description, count),
            KeywordFilter.groupByLetter(words)
        )
    }

    companion object {
        @SuppressLint("StaticFieldLeak")
        private var instance: KeywordWordsPresenter? = null

        @JvmStatic
        fun instance(context: Context?): KeywordWordsPresenter {
            val current = instance ?: KeywordWordsPresenter(context).also { instance = it }

            current.context = context

            return current
        }
    }
}
