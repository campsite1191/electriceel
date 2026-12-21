package com.campsite1191.cove.smartyoutubetv2.common.app.views

/**
 * The words to pick keywords from on the whole screen, a tab per letter (see KeywordWordsPresenter)
 */
interface KeywordWordsView {
    /**
     * @param wordsByLetter the tabs in order
     */
    fun update(title: String, description: String, wordsByLetter: Map<String, List<String>>)
}
