package com.campsite1191.cove.presenter

import android.app.Activity
import android.content.Context
import android.view.View
import androidx.core.view.isVisible
import com.campsite1191.cove.di.ViewManagerEntryPoint
import com.campsite1191.cove.playback.models.ui.OptionCallback
import com.campsite1191.cove.playback.models.ui.OptionCategory
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.ui.main.MainApplication
import com.campsite1191.cove.view.AppDialogView
import com.campsite1191.cove.view.ViewManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31], application = MainApplication::class)
class AppDialogPresenterTest {
    class HostActivity : Activity()

    /**
     * A dialog's view that isn't a fragment, as the page of the modern skins (see DialogPageView)
     */
    private class DialogView(context: Context, private val mIsPage: Boolean) :
        View(context),
        AppDialogView {
        var shown = true
        var paused = false
        var shownTitle: CharSequence? = null

        override fun show(
            categories: List<OptionCategory>,
            title: CharSequence,
            isExpandable: Boolean,
            isTransparent: Boolean,
            isOverlay: Boolean,
            id: Int
        ) {
            shownTitle = title
        }

        override fun finish() {
        }

        override fun goBack() {
        }

        override fun clearBackstack() {
        }

        override fun canGoBack(): Boolean = false

        override fun isShown(): Boolean = shown

        override val isTransparent: Boolean
            get() = false

        override val isOverlay: Boolean
            get() = false

        override val isPaused: Boolean
            get() = paused

        override val isPage: Boolean
            get() = mIsPage

        override val viewId: Int
            get() = 0

        override fun refreshStates() {
        }
    }

    private lateinit var mPresenter: AppDialogPresenter

    @Before
    fun setUp() {
        // A view started by another test stays "pending" for a second (see ViewManager.isNewViewPending): not this test's
        val pendingMs = ViewManager::class.java.getDeclaredField("pendingViewMs")
        pendingMs.isAccessible = true
        pendingMs.setLong(ViewManagerEntryPoint.from(RuntimeEnvironment.getApplication()), 0)
        mPresenter = AppDialogPresenter(RuntimeEnvironment.getApplication())
    }

    /**
     * Back from the notes of a release: its row has the focus in the list opened again
     */
    @Test
    fun showDialog_withoutTitle_doesNotRepeatFirstOptionTitle() {
        val activity = Robolectric.buildActivity(HostActivity::class.java).setup().get()
        val dialogView = DialogView(activity, true)
        mPresenter.view = dialogView
        mPresenter.appendSingleButton(UiOptionItem.from("Chapter title", OptionCallback { }))

        mPresenter.showDialog()

        assertEquals("", dialogView.shownTitle)
    }

    @Test
    fun showDialog_withoutTitle_usesCategoryTitle() {
        val activity = Robolectric.buildActivity(HostActivity::class.java).setup().get()
        val dialogView = DialogView(activity, true)
        mPresenter.view = dialogView
        mPresenter.appendRadioCategory("Subtitles", listOf(UiOptionItem.from("English", OptionCallback { })))

        mPresenter.showDialog()

        assertEquals("Subtitles", dialogView.shownTitle)
    }

    @Test
    fun focusedItem_ofTheDialogShown() {
        val first = UiOptionItem.from("32.68.3", OptionCallback { })
        val opened = UiOptionItem.from("32.68.1", OptionCallback { })

        mPresenter.appendSingleButton(first)
        mPresenter.appendSingleButton(opened)
        mPresenter.focusItem(opened)
        mPresenter.showDialog("Release notes")

        assertSame(opened, mPresenter.focusedItem)
    }

    /**
     * Of one dialog only: the next one opens on its first row
     */
    @Test
    fun focusedItem_notKeptForTheNextDialog() {
        val opened = UiOptionItem.from("32.68.1", OptionCallback { })

        mPresenter.appendSingleButton(opened)
        mPresenter.focusItem(opened)
        mPresenter.showDialog("Release notes")

        mPresenter.appendSingleButton(UiOptionItem.from("Check for updates", OptionCallback { }))
        mPresenter.showDialog("Updates")

        assertNull(mPresenter.focusedItem)
    }

    /**
     * Closed: the item isn't held (its callback can hold an activity)
     */
    @Test
    fun focusedItem_clearedWhenTheDialogCloses() {
        val opened = UiOptionItem.from("32.68.1", OptionCallback { })

        mPresenter.appendSingleButton(opened)
        mPresenter.focusItem(opened)
        mPresenter.showDialog("Release notes")
        mPresenter.onFinish()

        assertNull(mPresenter.focusedItem)
    }

    @Test
    fun focusedItem_noneByDefault() {
        mPresenter.appendSingleButton(UiOptionItem.from("Check for updates", OptionCallback { }))
        mPresenter.showDialog("Updates")

        assertNull(mPresenter.focusedItem)
    }

    /**
     * The Debugging panel built again after a submission: in place of the one shown
     */
    @Test
    fun replace_ofTheDialogShown() {
        mPresenter.appendSingleButton(UiOptionItem.from("Submit data", OptionCallback { }))
        mPresenter.enableReplace(true)
        mPresenter.showDialog("Debugging")

        assertTrue(mPresenter.isReplaceEnabled)
    }

    /**
     * Of one dialog only: the QR code opened next is over the panel
     */
    @Test
    fun replace_notKeptForTheNextDialog() {
        mPresenter.appendSingleButton(UiOptionItem.from("Submit data", OptionCallback { }))
        mPresenter.enableReplace(true)
        mPresenter.showDialog("Debugging")

        mPresenter.appendSingleButton(UiOptionItem.from("Done", OptionCallback { }))
        mPresenter.showDialog("Submit data")

        assertFalse(mPresenter.isReplaceEnabled)
    }

    @Test
    fun replace_offByDefault() {
        mPresenter.appendSingleButton(UiOptionItem.from("Check for updates", OptionCallback { }))
        mPresenter.showDialog("Updates")

        assertFalse(mPresenter.isReplaceEnabled)
    }

    /**
     * Updates, opened again as a page after the notes of a release: the list of the releases shown in it isn't asked as one
     */
    @Test
    fun page_ofTheDialogShown_notKeptForTheNext() {
        mPresenter.appendSingleButton(UiOptionItem.from("Release notes", OptionCallback { }))
        mPresenter.enablePage(true)
        mPresenter.showDialog("Updates")
        assertTrue(mPresenter.isPageEnabled())

        mPresenter.appendSingleButton(UiOptionItem.from("32.80.9.1", OptionCallback { }))
        mPresenter.showDialog("Release notes")
        assertFalse(mPresenter.isPageEnabled())
    }

    @Test
    fun page_offByDefault() {
        mPresenter.appendSingleButton(UiOptionItem.from("Check for updates", OptionCallback { }))
        mPresenter.showDialog("Updates")

        assertFalse(mPresenter.isPageEnabled())
        // No view yet
        assertFalse(mPresenter.isPage())
    }

    /**
     * Not built: the next dialog isn't a page for it (e.g. a panel that failed while the settings search looked it through)
     */
    @Test
    fun page_forgottenWithThePendingDialog() {
        mPresenter.enablePage(true)
        mPresenter.clearPending()

        mPresenter.appendSingleButton(UiOptionItem.from("Check for updates", OptionCallback { }))
        mPresenter.showDialog("Updates")

        assertFalse(mPresenter.isPageEnabled())
    }

    /**
     * A page is a view, not a fragment: it's shown while it says so and its screen isn't paused. The releases of Release notes,
     * loaded later than a second after Updates opened as a page, were dropped: no dialog was shown to open them over.
     */
    @Test
    fun dialogShown_whileAPageIsShown() {
        val page = DialogView(Robolectric.buildActivity(HostActivity::class.java).setup().get(), true)
        mPresenter.view = page

        assertTrue(mPresenter.isPage())
        assertTrue(mPresenter.isDialogShown())

        // Under another screen
        page.paused = true
        assertFalse(mPresenter.isDialogShown())

        page.paused = false
        page.shown = false
        assertFalse(mPresenter.isDialogShown())
    }

    /**
     * Its screen closed (e.g. as the notes of a release opened over it): no dialog to open a list over
     */
    @Test
    fun dialogShown_notOnceThePageIsClosed() {
        val activity = Robolectric.buildActivity(HostActivity::class.java).setup().get()
        mPresenter.view = DialogView(activity, true)
        assertTrue(mPresenter.isDialogShown())

        activity.finish()

        assertFalse(mPresenter.isDialogShown())
        assertFalse(mPresenter.isPage())
    }

    /**
     * Only a page says so itself: a side panel is a fragment, told by its lifecycle (see ViewManager.isVisible)
     */
    @Test
    fun dialogShown_notByAViewThatIsNoPage() {
        val view = DialogView(Robolectric.buildActivity(HostActivity::class.java).setup().get(), false)
        mPresenter.view = view

        assertFalse(mPresenter.isPage())
        assertFalse(mPresenter.isDialogShown())
    }

    /**
     * Misc options, opened from its card: the card's action builds it again while it's shown
     */
    @Test
    fun rebuild_ofTheDialogShown_notKeptForTheNext() {
        val rebuild = Runnable { }
        mPresenter.updateRebuild(rebuild)
        mPresenter.appendCheckedCategory("Misc options", arrayListOf(UiOptionItem.from("Loop Shorts", OptionCallback { }, true)))
        mPresenter.showDialog("Misc options")
        assertSame(rebuild, mPresenter.rebuild)

        // A dialog opened from inside it isn't its card's
        mPresenter.appendSingleButton(UiOptionItem.from("Reset", OptionCallback { }))
        mPresenter.showDialog("Reset")
        assertNull(mPresenter.rebuild)

        mPresenter.onFinish()
        assertNull(mPresenter.rebuild)
    }

    /**
     * Shown later than its card's action returns (e.g. Android channels, after the playlists came): the dialog sets its rebuild
     * itself. Built again unseen, it sets it again: the shown dialog keeps it, and the next dialog isn't given it.
     */
    @Test
    fun rebuild_setByTheDialogItself() {
        val build = arrayOfNulls<Runnable>(1)
        val checked = booleanArrayOf(false)
        build[0] = Runnable {
            mPresenter.appendCheckedCategory(
                "Android channels",
                arrayListOf(UiOptionItem.from("Liked videos", OptionCallback { }, checked[0]))
            )
            mPresenter.updateRebuild(build[0])
            mPresenter.showDialog("Android channels")
        }
        build[0]!!.run()
        assertSame(build[0], mPresenter.rebuild)

        checked[0] = true
        val built = mPresenter.buildUnseen(mPresenter.rebuild!!)
        assertTrue(built!![0].options!![0].isSelected())
        assertSame(build[0], mPresenter.rebuild)

        mPresenter.appendSingleButton(UiOptionItem.from("Next", OptionCallback { }))
        mPresenter.showDialog("Next")
        assertNull(mPresenter.rebuild)
    }

    /**
     * Built again unseen: its rows come back, the dialog shown and its callbacks stay as they are
     */
    @Test
    fun buildUnseen_keepsTheDialogShown() {
        val finished = intArrayOf(0)
        val shown = arrayListOf<OptionItem>(UiOptionItem.from("Loop Shorts", OptionCallback { }, false))
        mPresenter.appendCheckedCategory("Misc options", shown)
        mPresenter.showDialog("Misc options")

        val built = mPresenter.buildUnseen(
            Runnable {
                mPresenter.appendCheckedCategory(
                    "Misc options",
                    arrayListOf(UiOptionItem.from("Loop Shorts", OptionCallback { }, true))
                )
                mPresenter.showDialog("Misc options", Runnable { finished[0]++ })
            }
        )

        assertEquals(1, built!!.size)
        assertTrue(built[0].options!![0].isSelected())
        assertSame(shown, mPresenter.categories!![0].options)

        // The next dialog starts empty, and the unseen one's onFinish isn't the shown one's
        mPresenter.appendSingleButton(UiOptionItem.from("Next", OptionCallback { }))
        mPresenter.showDialog("Next")
        assertEquals(1, mPresenter.categories!!.size)
        mPresenter.onFinish()
        assertEquals(0, finished[0])
    }

    /**
     * Loop Shorts turned on by another device: the shown row takes it, its callback isn't called (nothing is saved again)
     */
    @Test
    fun copyStates_takesTheNewStatesOfTheSameRows() {
        val calls = intArrayOf(0)
        val loop = UiOptionItem.from("Loop Shorts", OptionCallback { calls[0]++ }, false)
        val live = UiOptionItem.from("Remember live position", OptionCallback { calls[0]++ }, true)
        val shown = listOf(OptionCategory.checkedList("Misc options", listOf(loop, live)))
        val built = listOf(
            OptionCategory.checkedList(
                "Misc options",
                listOf(
                    UiOptionItem.from("Loop Shorts", OptionCallback { }, true),
                    UiOptionItem.from("Remember live position", OptionCallback { }, true)
                )
            )
        )

        assertTrue(AppDialogPresenter.copyStates(built, shown))
        assertTrue(loop.isSelected())
        assertTrue(live.isSelected())
        assertEquals(0, calls[0])
        assertFalse(AppDialogPresenter.copyStates(built, shown))
    }

    /**
     * Rows that aren't the same (another title, another count) keep their states
     */
    @Test
    fun copyStates_leavesOtherRows() {
        val loop = UiOptionItem.from("Loop Shorts", OptionCallback { }, false)
        val shown = listOf(OptionCategory.checkedList("Misc options", listOf(loop)))

        assertFalse(
            AppDialogPresenter.copyStates(
                listOf(
                    OptionCategory.checkedList(
                        "Misc options",
                        listOf(UiOptionItem.from("Skip Shorts", OptionCallback { }, true))
                    )
                ),
                shown
            )
        )
        assertFalse(
            AppDialogPresenter.copyStates(
                listOf(
                    OptionCategory.checkedList(
                        "Other",
                        listOf(UiOptionItem.from("Loop Shorts", OptionCallback { }, true))
                    )
                ),
                shown
            )
        )
        assertFalse(
            AppDialogPresenter.copyStates(
                listOf(
                    OptionCategory.checkedList(
                        "Misc options",
                        listOf(
                            UiOptionItem.from("Loop Shorts", OptionCallback { }, true),
                            UiOptionItem.from("New", OptionCallback { }, true)
                        )
                    )
                ),
                shown
            )
        )
        assertFalse(loop.isSelected())
    }
}
