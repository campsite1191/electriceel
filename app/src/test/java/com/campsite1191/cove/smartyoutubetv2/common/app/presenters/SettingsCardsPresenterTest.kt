package com.campsite1191.cove.presenter

import android.app.Activity
import android.content.Context

import com.campsite1191.cove.model.SettingsItem
import com.campsite1191.cove.view.SettingsCardsView

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

import java.util.ArrayList

import org.junit.Assert.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class SettingsCardsPresenterTest {
    private lateinit var mPresenter: SettingsCardsPresenter
    private lateinit var mView: FakeView

    @Before
    fun setUp() {
        mView = Robolectric.buildActivity(FakeView::class.java).setup().get()
        mPresenter = SettingsCardsPresenter(mView)
        mPresenter.view = mView
    }

    /**
     * Recreated in another language: the cards are sorted in it, the focused one stays focused
     */
    @Test
    fun focusedCardKeptInAnotherLanguage() {
        val cards = TestCards("Country", "Language", "Home")
        mPresenter.show(cards) // Country, Home, Language
        mView.select("Language")

        mPresenter.onViewSaved(mView.selectedPosition)
        cards.setTitles("Land", "Sprache", "Start")
        mPresenter.onViewInitialized() // Land, Sprache, Start

        assertEquals("Sprache", mView.getSelectedTitle())
    }

    /**
     * Back after the language changed in a section opened from a card: the card that opened it is focused again
     */
    @Test
    fun openingCardFocusedOnBackInAnotherLanguage() {
        val cards = TestCards("Country", "Language", "Home")
        mPresenter.show(cards)
        mView.select("Language")
        mPresenter.show(TestCards("Options"))

        cards.setTitles("Land", "Sprache", "Start")
        mPresenter.goBack()

        assertEquals("Sprache", mView.getSelectedTitle())
    }

    /**
     * Recreated in the same language: as before
     */
    @Test
    fun focusedCardKeptInTheSameLanguage() {
        mPresenter.show(TestCards("Country", "Language", "Home"))
        mView.select("Home")

        mPresenter.onViewSaved(mView.selectedPosition)
        mPresenter.onViewInitialized()

        assertEquals("Home", mView.getSelectedTitle())
    }

    private class TestCards(vararg titles: String) : SettingsCardsPresenter.Cards {
        private var mTitles: Array<out String> = titles

        fun setTitles(vararg titles: String) {
            mTitles = titles
        }

        override fun getTitle(context: Context): String = "Test"

        override fun getItems(context: Context): List<SettingsItem> {
            val items: MutableList<SettingsItem> = ArrayList()

            for (title in mTitles) {
                items.add(SettingsItem(title, Runnable {}))
            }

            return items
        }
    }

    class FakeView : Activity(), SettingsCardsView {
        private var mItems: List<SettingsItem> = ArrayList()
        private var mSelectedPosition = 0

        override fun update(title: String, cardsTitle: String, items: List<SettingsItem>, selectedPosition: Int) {
            mItems = items
            mSelectedPosition = selectedPosition
        }

        override val selectedPosition: Int
            get() = mSelectedPosition

        fun select(title: String) {
            for (i in mItems.indices) {
                if (mItems[i].title == title) {
                    mSelectedPosition = i
                    return
                }
            }

            throw IllegalArgumentException(title)
        }

        fun getSelectedTitle(): String = mItems[mSelectedPosition].title
    }
}
