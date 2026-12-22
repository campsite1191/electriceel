package com.campsite1191.cove.presenter

import android.content.Context
import android.text.TextUtils
import com.campsite1191.cove.R
import com.campsite1191.cove.model.SettingsItem
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.view.SettingsCardsView
import dagger.hilt.android.qualifiers.ApplicationContext
import java.text.Collator
import java.util.ArrayList
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * A settings section on its own screen: a list of cards instead of the settings panel (e.g. Content Filtering, Player).
 * A card opens the settings panel of its part, or the cards of a part on the same screen (e.g. Player - Options).
 */
@Singleton
class SettingsCardsPresenter @Inject constructor(
    @ApplicationContext context: Context,
) : BasePresenter<SettingsCardsView>(context) {
    // The sections open on the screen, the last one is shown. Back goes to the one before.
    private val mStack: MutableList<Cards> = ArrayList()

    // The card that opened each section but the last, to focus it again on Back. A card is its index in the cards of its section:
    // the screen shows them sorted alphabetically.
    private val mSelectedCards: MutableList<Int> = ArrayList()

    // The cards shown, in their order on the screen
    private val mShownCards: MutableList<Int> = ArrayList()

    // The card focused when the screen was saved, to focus it again when it's recreated (see onViewSaved)
    private var mSavedCard = -1

    /**
     * Opens this screen elsewhere, e.g. the NavHost: the path shown. Returns true when it did, false
     * to start the activity.
     */
    var openHandler: ((String?) -> Boolean)? = null

    /**
     * The cards of a section. They're made when the screen opens, with its context, so their settings open over it.
     */
    interface Cards {
        fun getTitle(context: Context): String
        fun getItems(context: Context): List<SettingsItem>
    }

    /**
     * From the screen itself: on top of the section shown. From elsewhere (e.g. the Settings section): a new screen.
     */
    fun show(cards: Cards) {
        val view = view
        if (view != null) {
            mSelectedCards.add(getShownCard(view.selectedPosition))
            mStack.add(cards)
            updateView(-1)
            return
        }

        mStack.clear()
        mSelectedCards.clear()
        mSavedCard = -1
        mStack.add(cards)

        showScreen()
    }

    /**
     * Sections opened one in another: the last one is shown, Back goes to the ones before (e.g. System, then General, for a
     * card the settings search found in General). Instead of the sections shown.
     *
     * @param openers of each section but the first, the index of the card that opens it in the cards of the section before
     * @param focusedCard the index of the card to focus in the cards of the last section, -1 for the first one shown
     */
    fun showPath(sections: List<Cards>, openers: List<Int>, focusedCard: Int) {
        if (sections.isEmpty() || openers.size != sections.size - 1) {
            return
        }

        mStack.clear()
        mStack.addAll(sections)
        mSelectedCards.clear()
        mSelectedCards.addAll(openers)

        if (view != null) {
            updateView(focusedCard)
            return
        }

        mSavedCard = focusedCard

        showScreen()
    }

    /**
     * The NavHost when it hosts the screen, else its activity (see ViewManager).
     */
    private fun showScreen() {
        val handler = openHandler

        if (handler != null && handler.invoke(path)) {
            return
        }

        getViewManager().startView(SettingsCardsView::class.java)
    }

    /**
     * @return went back to the section before, the screen stays
     */
    fun goBack(): Boolean {
        if (mStack.size <= 1) {
            return false
        }

        mStack.removeAt(mStack.size - 1)
        updateView(mSelectedCards.removeAt(mSelectedCards.size - 1))

        return true
    }

    override fun onViewInitialized() {
        // Restored after the app was killed (e.g. an ANR): the sections were only in memory, the screen would stay black
        if (mStack.isEmpty()) {
            view?.finish()
            return
        }

        val savedCard = mSavedCard
        mSavedCard = -1
        updateView(savedCard)
    }

    /**
     * The screen is saved, e.g. before it's recreated (see MotherActivity)
     */
    fun onViewSaved(selectedPosition: Int) {
        mSavedCard = getShownCard(selectedPosition)
    }

    /**
     * @return the index of the card in the cards of its section, -1 when there's none at the position
     */
    private fun getShownCard(position: Int): Int =
        if (position >= 0 && position < mShownCards.size) mShownCards[position] else -1

    /**
     * @param selectedCard the index of the card to focus in the cards of the section, -1 for the first one shown
     */
    private fun updateView(selectedCard: Int) {
        if (view == null || mStack.isEmpty()) {
            return
        }

        val context = checkNotNull(context) { "No context" }
        val cards = mStack[mStack.size - 1]
        val allItems = cards.getItems(context)
        val shownCards: MutableList<Int> = ArrayList()

        for (i in allItems.indices) {
            shownCards.add(i)
        }

        // Always alphabetical, in English
        val collator = Collator.getInstance(Locale.ENGLISH)
        collator.strength = Collator.SECONDARY
        shownCards.sortWith { card1, card2 -> collator.compare(allItems[card1].title, allItems[card2].title) }

        val items: MutableList<SettingsItem> = ArrayList()

        for (card in shownCards) {
            items.add(allItems[card])
        }

        mShownCards.clear()
        mShownCards.addAll(shownCards)
        val selectedPosition = maxOf(0, shownCards.indexOf(selectedCard))

        // E.g. "Player - Options". The panels of its cards are titled "Options - <Card>".
        val cardsTitle = cards.getTitle(context)
        val title = if (mStack.size > 1) {
            String.format("%s - %s", mStack[mStack.size - 2].getTitle(context), cardsTitle)
        } else {
            cardsTitle
        }

        view!!.update(title, cardsTitle, items, selectedPosition)
    }

    /**
     * The sections shown, under Settings (the sidebar section that opens the first one), e.g. "Settings - Player - General". Null
     * when none is.
     */
    val path: String?
        get() = if (mStack.isEmpty()) null else getPath(checkNotNull(context) { "No context" }, mStack)

    /**
     * The sections shown and a card of the last one, e.g. "Settings - Player - General - Misc options": where the card's panel
     * is (see AppDialogPresenter.setTitlePath)
     */
    fun getPath(card: CharSequence?): String =
        getPath(checkNotNull(context) { "No context" }, mStack, card)

    companion object {
        /**
         * @param card a card of the last section, e.g. About on the Settings screen: "Settings - About"
         */
        @JvmStatic
        fun getPath(context: Context, sections: List<Cards>, card: CharSequence?): String =
            if (card != null) getPath(context, sections) + " - " + card else getPath(context, sections)

        /**
         * @param sections from the top one, e.g. Player then General: "Settings - Player - General". None: "Settings".
         */
        @JvmStatic
        fun getPath(context: Context, sections: List<Cards>): String {
            val titles: MutableList<String> = ArrayList()
            titles.add(context.getString(R.string.header_settings))

            for (cards in sections) {
                titles.add(cards.getTitle(context))
            }

            return TextUtils.join(" - ", titles)
        }
    }
}
