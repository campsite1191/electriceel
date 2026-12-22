package com.campsite1191.cove.ui.modern.dialogs

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import android.content.res.ColorStateList
import com.campsite1191.cove.ui.main.MainApplication
import android.os.Looper
import android.text.TextUtils
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import com.campsite1191.cove.playback.models.ui.OptionCallback
import com.campsite1191.cove.playback.models.ui.OptionCategory
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/**
 * The page of the color schemes (Settings - User interface - Theme): the scheme of the focused tile is behind the page before
 * it's picked (#165)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31], application = MainApplication::class, qualifiers = "w960dp-h540dp-mdpi")
// The app's Conscrypt has no native library here, and no TLS is used
@ConscryptMode(ConscryptMode.Mode.OFF)
class ModernDialogPageViewTest {
    private lateinit var page: ModernDialogPageView
    private lateinit var presenter: AppDialogPresenter

    /**
     * The page in the dark scheme, as ModernDialogActivity shows it: a tile of that scheme, the one in use, and one of the OLED
     */
    @Before
    fun setUp() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        activity.setTheme(R.style.Theme_Modern_Preferences)
        presenter = AppDialogPresenter(activity)
        page = ModernDialogPageView(activity, null, presenter)
        activity.setContentView(page)

        val schemes = ArrayList<OptionItem>()
        schemes.add(scheme(DARK, 1, true))
        schemes.add(scheme(OLED, 3, false))
        val categories = ArrayList<OptionCategory>()
        categories.add(OptionCategory.radioList("Theme", schemes))
        page.show(categories, "Theme", true, false, false, 0)
        idle()
    }

    @Test
    fun focusedTilePreviewsItsSchemeBehindThePage() {
        assertBackground("As the page opens", R.color.bg)

        focus(OLED)
        assertBackground("An OLED scheme previewed", R.color.bg_oled)

        focus(DARK)
        assertBackground("The dark scheme previewed after it", R.color.bg)
    }

    /**
     * Up from the tiles: the bar has the focus, over the scheme in use again
     */
    @Test
    fun upFromTilesReturnsToTheSchemeInUseAndFocusesSearchBar() {
        focus(OLED)
        assertBackground("An OLED scheme previewed", R.color.bg_oled)

        tile(OLED).dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_UP))
        idle()

        assertTrue("The field has the focus", page.findViewById<View>(R.id.settings_search_field).hasFocus())
        assertBackground("The preview over", R.color.bg)
    }

    /**
     * A page is a dialog shown, as a side panel is, until another screen is over it. Not counted as one, what's loaded and
     * then opened over it (e.g. the releases of Settings - Updates - Release notes) was dropped without a word.
     */
    @Test
    fun pageIsADialogShownWhileItsScreenIsInFront() {
        presenter.view = page

        assertTrue("A page", presenter.isPage())
        assertTrue("Shown", presenter.isDialogShown())

        // As ModernDialogActivity.onPause
        page.setPaused(true)
        assertFalse("Under another screen", presenter.isDialogShown())

        page.setPaused(false)
        assertTrue("In front again", presenter.isDialogShown())
    }

    private fun assertBackground(message: String, colorResId: Int) {
        val color = page.context.getColor(colorResId)
        val background = page.background as ColorDrawable
        assertEquals(message + ": background", color, background.color)
    }

    private fun focus(name: String) {
        assertTrue(name + " takes the focus", tile(name).requestFocus())
        idle()
    }

    private fun tile(name: String): View {
        val tiles = page.findViewById<ViewGroup>(R.id.modern_dialog_page_options)

        for (i in 0 until tiles.childCount) {
            if (TextUtils.equals(name, tiles.getChildAt(i).contentDescription)) {
                return tiles.getChildAt(i)
            }
        }

        throw AssertionError("No tile of $name among ${tiles.childCount}")
    }

    companion object {
        private const val DARK = "Dark scheme"
        private const val OLED = "OLED scheme"

        /**
         * A choice of the list of color schemes, as MainUISettingsPresenter makes them: a scheme of that id, its tile
         */
        private fun scheme(name: String, id: Int, inUse: Boolean): OptionItem {
            val item = UiOptionItem.from(name, OptionCallback { }, inUse)
            item.setSwatchId(id)
            return item
        }

        private fun idle() {
            shadowOf(Looper.getMainLooper()).idle()
        }
    }
}
