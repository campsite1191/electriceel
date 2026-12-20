package com.liskovsoft.smartyoutubetv2.tv.ui.modern.common

import android.app.Application
import android.content.Context
import android.content.res.Resources
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import com.liskovsoft.smartyoutubetv2.common.prefs.GradientThemes
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData.ColorScheme
import com.liskovsoft.smartyoutubetv2.tv.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLog

/**
 * Every color scheme has its modern looks (overlays, dialog) and they differ from each other
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
// The app's Conscrypt has no native library here, and no TLS is used
@ConscryptMode(ConscryptMode.Mode.OFF)
// The checkboxes are drawn to read their colors
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ModernSchemesTest {
    /**
     * A new color scheme can't ship without its look in the modern skin
     */
    @Test
    fun everyColorSchemeHasAModernOverlay() {
        for (scheme in MainUIData.instance(context).getColorSchemes()) {
            assertNotEquals("Scheme " + scheme.id, 0, ModernColorScheme.getOverlayResId(scheme.id))
        }
    }

    @Test
    fun modernOverlaysDiffer() {
        val overlays = ArrayList<Int>()

        for (scheme in MainUIData.instance(context).getColorSchemes()) {
            val overlay = ModernColorScheme.getOverlayResId(scheme.id)
            assertFalse("Scheme " + scheme.id, overlays.contains(overlay))
            overlays.add(overlay)
        }
    }

    /**
     * The modern skin keeps its own background behind the cards (the hybrid skin has the classic one)
     */
    @Test
    fun modernCardScreensKeepTheModernBackground() {
        for (scheme in MainUIData.instance(context).getColorSchemes()) {
            val modern = newTheme(R.style.Theme_Modern)
            modern.applyStyle(ModernColorScheme.getOverlayResId(scheme.id), true)
            val expected = resolve(modern, R.attr.modernBackground).data

            assertEquals("Scheme " + scheme.id, expected, resolve(modern, R.attr.shelfBackground).data)
            assertEquals("Scheme " + scheme.id, expected, resolve(modern, android.R.attr.windowBackground).data)
        }
    }

    /**
     * The dialog layouts read these attributes: in the classic themes they're the values the layouts had before
     */
    @Test
    fun classicDialogsKeepTheirLook() {
        for (themeResId in classicDialogThemes()) {
            val theme = newTheme(themeResId)
            val name = context.resources.getResourceEntryName(themeResId)

            assertEquals(name, androidx.leanback.preference.R.color.lb_preference_decor_list_background, resolveResId(theme, R.attr.modernPrefPanelBackground))
            assertEquals(name, androidx.leanback.preference.R.color.lb_preference_item_primary_text_color, resolveResId(theme, R.attr.modernPrefItemTextColor))
            assertSameValue(name, theme, androidx.leanback.R.attr.defaultBrandColor, R.attr.modernPrefTitleBackground)
            assertSameValue(name, theme, android.R.attr.listChoiceIndicatorMultiple, R.attr.modernPrefCheckBox)
            assertSameValue(name, theme, android.R.attr.listChoiceIndicatorSingle, R.attr.modernPrefRadioButton)
            // The list rows take the theme's own radio button and checkbox, as the library's rows do
            assertSameValue(name, theme, android.R.attr.radioButtonStyle, R.attr.modernPrefRadioButtonStyle)
            assertSameValue(name, theme, android.R.attr.checkboxStyle, R.attr.modernPrefCheckBoxStyle)

            val duplicateState = resolve(theme, R.attr.modernPrefDuplicateState)
            assertEquals(name, TypedValue.TYPE_INT_BOOLEAN, duplicateState.type)
            assertEquals(name, 0, duplicateState.data)
        }
    }

    /**
     * The icons of the rows of Electric Eel (menu arrow, reorder handle) stay their white drawables in the classic themes, and take
     * the text color in the modern one
     */
    @Test
    fun rowIconsAreTintedInTheModernSkinOnly() {
        for (themeResId in classicDialogThemes()) {
            val name = context.resources.getResourceEntryName(themeResId)
            assertNull(name, getMenuArrow(themeResId).imageTintList)
            assertNull(name, getReorderHandle(themeResId).imageTintList)
        }

        assertNotNull(getMenuArrow(R.style.Theme_Modern_Preferences).imageTintList)
        assertNotNull(getReorderHandle(R.style.Theme_Modern_Preferences).imageTintList)
    }

    /**
     * Light gradient schemes invert browse and panel text/pills to dark, while keeping the player dark.
     */
    @Test
    fun lightSchemesInvertChromeButKeepPlayerDark() {
        val lightPrimary = context.getColor(R.color.modern_on_light)
        val darkPrimary = context.getColor(R.color.modern_text_primary)
        var lightCount = 0

        for (theme in GradientThemes.getAll()) {
            val modern = newTheme(R.style.Theme_Modern)
            modern.applyStyle(ModernColorScheme.getOverlayResId(theme.id), true)

            if (theme.light) {
                lightCount++
                modern.applyStyle(R.style.ThemeOverlay_Modern_Light, true)
                assertEquals("Light scheme " + theme.id, lightPrimary, resolve(modern, R.attr.modernTextPrimary).data)
            } else {
                assertEquals("Dark scheme " + theme.id, darkPrimary, resolve(modern, R.attr.modernTextPrimary).data)
            }

            val player = newTheme(R.style.Theme_Modern_Player)
            player.applyStyle(ModernColorScheme.getOverlayResId(theme.id), true)
            assertEquals("Player " + theme.id, darkPrimary, resolve(player, R.attr.modernTextPrimary).data)
        }

        assertEquals(9, lightCount)
    }

    /**
     * The AppCompat widgets of the modern layouts (AppCompatImageView, for app:tint) under each modern theme: AppCompat takes
     * the theme as its own (windowActionBar), it logs no error for each of them (ThemeUtils)
     */
    @Test
    fun modernThemesPassAppCompatsCheck() {
        for (themeResId in intArrayOf(R.style.Theme_Modern, R.style.Theme_Modern_Player, R.style.Theme_Modern_Preferences)) {
            ShadowLog.clear()
            val themedContext = ContextThemeWrapper(context, themeResId)
            val state = LayoutInflater.from(themedContext).inflate(R.layout.modern_state, null, false)

            assertNotNull(state.findViewById(R.id.modern_state_icon))
            assertTrue(
                context.resources.getResourceEntryName(themeResId) + ": " + ShadowLog.getLogsForTag("ThemeUtils"),
                ShadowLog.getLogsForTag("ThemeUtils").isEmpty()
            )
        }
    }

    private fun getMenuArrow(themeResId: Int): ImageView {
        val row = LayoutInflater.from(ContextThemeWrapper(context, themeResId))
            .inflate(R.layout.dialog_list_preference_item_menu, null, false) as ViewGroup
        return row.getChildAt(row.childCount - 1) as ImageView
    }

    private fun getReorderHandle(themeResId: Int): ImageView {
        val row = LayoutInflater.from(ContextThemeWrapper(context, themeResId))
            .inflate(R.layout.dialog_list_preference_item_reorder, null, false)
        return row.findViewById(R.id.reorder_handle)
    }

    private fun classicDialogThemes(): List<Int> {
        val result = ArrayList<Int>()
        result.add(R.style.App_Theme_Leanback_Preferences)
        result.add(R.style.App_Theme_Leanback_Preferences_Opaque)

        for (scheme in MainUIData.instance(context).getColorSchemes()) {
            if (scheme.settingsThemeResId > 0 && !result.contains(scheme.settingsThemeResId)) {
                result.add(scheme.settingsThemeResId)
            }
        }

        return result
    }

    private fun assertSameValue(name: String, theme: Resources.Theme, expectedAttr: Int, attr: Int) {
        val expected = resolve(theme, expectedAttr)
        val actual = resolve(theme, attr)

        assertEquals(name, expected.type, actual.type)
        assertEquals(name, expected.data, actual.data)
        assertEquals(name, expected.resourceId, actual.resourceId)
    }

    private fun resolveResId(theme: Resources.Theme, attr: Int): Int {
        return resolve(theme, attr).resourceId
    }

    private fun resolve(theme: Resources.Theme, attr: Int): TypedValue {
        val value = TypedValue()
        assertTrue(theme.resolveAttribute(attr, value, true))
        return value
    }

    private fun newTheme(themeResId: Int): Resources.Theme {
        val theme = context.resources.newTheme()
        theme.applyStyle(themeResId, true)
        return theme
    }

    private val context: Context
        get() = RuntimeEnvironment.getApplication()
}
