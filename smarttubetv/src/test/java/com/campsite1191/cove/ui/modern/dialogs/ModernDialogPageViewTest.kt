package com.campsite1191.cove.ui.modern.dialogs

import android.app.Activity
import android.app.Application
import android.content.res.ColorStateList
import android.os.Looper
import android.text.TextUtils
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat
import androidx.core.widget.TextViewCompat
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionCallback
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionCategory
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.campsite1191.cove.smartyoutubetv2.common.prefs.GradientThemes
import com.campsite1191.cove.smartyoutubetv2.common.prefs.GradientThemes.GradientTheme
import com.campsite1191.cove.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
 * it's picked, and the whole page is in its tone, the search bar too (#165)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31], application = Application::class, qualifiers = "w960dp-h540dp-mdpi")
// The app's Conscrypt has no native library here, and no TLS is used
@ConscryptMode(ConscryptMode.Mode.OFF)
class ModernDialogPageViewTest {
    private lateinit var page: ModernDialogPageView

    /**
     * The page in a dark scheme, as ModernDialogActivity shows it: a tile of a dark scheme, the one in use, and one of a light
     */
    @Before
    fun setUp() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        activity.setTheme(R.style.Theme_Modern_Preferences)
        page = ModernDialogPageView(activity, null)
        activity.setContentView(page)

        val schemes = ArrayList<OptionItem>()
        schemes.add(scheme(DARK, false, true))
        schemes.add(scheme(LIGHT, true, false))
        val categories = ArrayList<OptionCategory>()
        categories.add(OptionCategory.radioList("Theme", schemes))
        page.show(categories, "Theme", true, false, false, 0)
        idle()
    }

    @Test
    fun searchBarIsInTheToneOfTheSchemePreviewed() {
        assertBar("As the page opens", false)

        focus(LIGHT)
        assertBar("A light scheme previewed", true)

        focus(DARK)
        assertBar("A dark scheme previewed after it", false)
    }

    /**
     * Up from the tiles: the bar has the focus, over the scheme in use again
     */
    @Test
    fun searchBarIsInTheToneOfTheSchemeInUseOnceThePreviewEnds() {
        focus(LIGHT)
        assertBar("A light scheme previewed", true)

        tile(LIGHT).dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_UP))
        idle()

        assertTrue("The field has the focus", page.findViewById<View>(R.id.settings_search_field).hasFocus())
        assertBar("The preview over", false)
    }

    /**
     * A page is a dialog shown, as a side panel is, until another screen is over it. Not counted as one, what's loaded and
     * then opened over it (e.g. the releases of Settings - Updates - Release notes) was dropped without a word.
     */
    @Test
    fun pageIsADialogShownWhileItsScreenIsInFront() {
        val presenter = AppDialogPresenter.instance(page.context)
        presenter.setView(page)

        assertTrue("A page", presenter.isPage())
        assertTrue("Shown", presenter.isDialogShown())

        // As ModernDialogActivity.onPause
        page.setPaused(true)
        assertFalse("Under another screen", presenter.isDialogShown())

        page.setPaused(false)
        assertTrue("In front again", presenter.isDialogShown())
    }

    /**
     * The field and the history button: the text, the hint, the pill behind them and their icons
     */
    private fun assertBar(message: String, light: Boolean) {
        val field = page.findViewById<EditText>(R.id.settings_search_field)
        val history = page.findViewById<ImageView>(R.id.settings_search_history_button)
        val pill = if (light) R.drawable.settings_search_field_light else R.drawable.settings_search_field

        assertEquals(message + ": text", color(if (light) R.color.modern_on_light else com.campsite1191.cove.smartyoutubetv2.common.R.color.white), field.currentTextColor)
        assertEquals(message + ": hint", color(if (light) R.color.modern_on_light_50 else com.campsite1191.cove.smartyoutubetv2.common.R.color.white_50), field.currentHintTextColor)
        assertEquals(message + ": field", pill, shadowOf(field.background).createdFromResId)
        assertEquals(message + ": history button", pill, shadowOf(history.background).createdFromResId)
        assertIconTint(message + ": search icon", light, TextViewCompat.getCompoundDrawableTintList(field))
        assertIconTint(message + ": history icon", light, ImageViewCompat.getImageTintList(history))
    }

    /**
     * None in the dark tone: the icons' own color (settings_search_icon)
     */
    private fun assertIconTint(message: String, light: Boolean, tint: ColorStateList?) {
        if (!light) {
            assertNull(message, tint)
            return
        }

        assertNotNull(message, tint)
        assertEquals(message, color(R.color.modern_icon_inactive_light), tint!!.defaultColor)
    }

    private fun color(resId: Int): Int {
        return ContextCompat.getColor(page.context, resId)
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
        private const val LIGHT = "Light scheme"

        /**
         * A choice of the list of color schemes, as MainUISettingsPresenter makes them: a gradient scheme of that tone, its tile
         */
        private fun scheme(name: String, light: Boolean, inUse: Boolean): OptionItem {
            val item = UiOptionItem.from(name, OptionCallback { }, inUse)

            for (theme in GradientThemes.getAll()) {
                // Not a picture (Moon): a gradient only
                if (theme.light == light && theme.imageResId == 0) {
                    item.setSwatchId(theme.id)
                    return item
                }
            }

            throw AssertionError("No " + (if (light) "light" else "dark") + " gradient scheme")
        }

        private fun idle() {
            shadowOf(Looper.getMainLooper()).idle()
        }
    }
}
