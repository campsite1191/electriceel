package com.liskovsoft.smartyoutubetv2.tv.ui.modern.common;

import android.app.Application;
import android.content.Context;
import android.content.res.Resources;
import android.util.TypedValue;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import com.liskovsoft.smartyoutubetv2.common.prefs.GradientThemes;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData.ColorScheme;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLog;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Every color scheme has its modern looks (overlays, dialog) and they differ from each other
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, application = Application.class)
// The app's Conscrypt has no native library here, and no TLS is used
@ConscryptMode(ConscryptMode.Mode.OFF)
// The checkboxes are drawn to read their colors
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ModernSchemesTest {
    /**
     * A new color scheme can't ship without its look in the modern skin
     */
    @Test
    public void everyColorSchemeHasAModernOverlay() {
        for (ColorScheme scheme : MainUIData.instance(getContext()).getColorSchemes()) {
            assertNotEquals("Scheme " + scheme.id, 0, ModernColorScheme.getOverlayResId(scheme.id));
        }
    }

    @Test
    public void modernOverlaysDiffer() {
        List<Integer> overlays = new ArrayList<>();

        for (ColorScheme scheme : MainUIData.instance(getContext()).getColorSchemes()) {
            int overlay = ModernColorScheme.getOverlayResId(scheme.id);
            assertFalse("Scheme " + scheme.id, overlays.contains(overlay));
            overlays.add(overlay);
        }
    }


    /**
     * The modern skin keeps its own background behind the cards (the hybrid skin has the classic one)
     */
    @Test
    public void modernCardScreensKeepTheModernBackground() {
        for (ColorScheme scheme : MainUIData.instance(getContext()).getColorSchemes()) {
            Resources.Theme modern = newTheme(R.style.Theme_Modern);
            modern.applyStyle(ModernColorScheme.getOverlayResId(scheme.id), true);
            int expected = resolve(modern, R.attr.modernBackground).data;

            assertEquals("Scheme " + scheme.id, expected, resolve(modern, R.attr.shelfBackground).data);
            assertEquals("Scheme " + scheme.id, expected, resolve(modern, android.R.attr.windowBackground).data);
        }
    }


    /**
     * The dialog layouts read these attributes: in the classic themes they're the values the layouts had before
     */
    @Test
    public void classicDialogsKeepTheirLook() {
        for (int themeResId : getClassicDialogThemes()) {
            Resources.Theme theme = newTheme(themeResId);
            String name = getContext().getResources().getResourceEntryName(themeResId);

            assertEquals(name, R.color.lb_preference_decor_list_background, resolveResId(theme, R.attr.modernPrefPanelBackground));
            assertEquals(name, R.color.lb_preference_item_primary_text_color, resolveResId(theme, R.attr.modernPrefItemTextColor));
            assertEquals(name, R.color.comments_bg, resolveResId(theme, R.attr.modernPrefChatBubble));
            assertEquals(name, R.color.comments_bg_pressed, resolveResId(theme, R.attr.modernPrefChatBubbleFocused));
            assertSameValue(name, theme, R.attr.defaultBrandColor, R.attr.modernPrefTitleBackground);
            assertSameValue(name, theme, android.R.attr.listChoiceIndicatorMultiple, R.attr.modernPrefCheckBox);
            assertSameValue(name, theme, android.R.attr.listChoiceIndicatorSingle, R.attr.modernPrefRadioButton);
            // The list rows take the theme's own radio button and checkbox, as the library's rows do
            assertSameValue(name, theme, android.R.attr.radioButtonStyle, R.attr.modernPrefRadioButtonStyle);
            assertSameValue(name, theme, android.R.attr.checkboxStyle, R.attr.modernPrefCheckBoxStyle);

            TypedValue duplicateState = resolve(theme, R.attr.modernPrefDuplicateState);
            assertEquals(name, TypedValue.TYPE_INT_BOOLEAN, duplicateState.type);
            assertEquals(name, 0, duplicateState.data);
        }
    }

    /**
     * The icons of the rows of Electric Eel (menu arrow, reorder handle) stay their white drawables in the classic themes, and take
     * the text color in the modern one
     */
    @Test
    public void rowIconsAreTintedInTheModernSkinOnly() {
        for (int themeResId : getClassicDialogThemes()) {
            String name = getContext().getResources().getResourceEntryName(themeResId);
            assertNull(name, getMenuArrow(themeResId).getImageTintList());
            assertNull(name, getReorderHandle(themeResId).getImageTintList());
        }

        assertNotNull(getMenuArrow(R.style.Theme_Modern_Preferences).getImageTintList());
        assertNotNull(getReorderHandle(R.style.Theme_Modern_Preferences).getImageTintList());
    }


    /**
     * Light gradient schemes invert browse and panel text/pills to dark, while keeping the player dark.
     */
    @Test
    public void lightSchemesInvertChromeButKeepPlayerDark() {
        int lightPrimary = getContext().getColor(R.color.modern_on_light);
        int darkPrimary = getContext().getColor(R.color.modern_text_primary);
        int lightCount = 0;

        for (GradientThemes.GradientTheme theme : GradientThemes.getAll()) {
            Resources.Theme modern = newTheme(R.style.Theme_Modern);
            modern.applyStyle(ModernColorScheme.getOverlayResId(theme.id), true);

            if (theme.light) {
                lightCount++;
                modern.applyStyle(R.style.ThemeOverlay_Modern_Light, true);
                assertEquals("Light scheme " + theme.id, lightPrimary, resolve(modern, R.attr.modernTextPrimary).data);
            } else {
                assertEquals("Dark scheme " + theme.id, darkPrimary, resolve(modern, R.attr.modernTextPrimary).data);
            }

            Resources.Theme player = newTheme(R.style.Theme_Modern_Player);
            player.applyStyle(ModernColorScheme.getOverlayResId(theme.id), true);
            assertEquals("Player " + theme.id, darkPrimary, resolve(player, R.attr.modernTextPrimary).data);
        }

        assertEquals(9, lightCount);
    }

    /**
     * The AppCompat widgets of the modern layouts (AppCompatImageView, for app:tint) under each modern theme: AppCompat takes
     * the theme as its own (windowActionBar), it logs no error for each of them (ThemeUtils)
     */
    @Test
    public void modernThemesPassAppCompatsCheck() {
        for (int themeResId : new int[] {R.style.Theme_Modern, R.style.Theme_Modern_Player, R.style.Theme_Modern_Preferences}) {
            ShadowLog.clear();
            Context context = new ContextThemeWrapper(getContext(), themeResId);
            View state = LayoutInflater.from(context).inflate(R.layout.modern_state, null, false);

            assertNotNull(state.findViewById(R.id.modern_state_icon));
            assertTrue(getContext().getResources().getResourceEntryName(themeResId) + ": " + ShadowLog.getLogsForTag("ThemeUtils"),
                    ShadowLog.getLogsForTag("ThemeUtils").isEmpty());
        }
    }

    private static ImageView getMenuArrow(int themeResId) {
        ViewGroup row = (ViewGroup) LayoutInflater.from(new ContextThemeWrapper(getContext(), themeResId))
                .inflate(R.layout.dialog_list_preference_item_menu, null, false);
        return (ImageView) row.getChildAt(row.getChildCount() - 1);
    }

    private static ImageView getReorderHandle(int themeResId) {
        View row = LayoutInflater.from(new ContextThemeWrapper(getContext(), themeResId))
                .inflate(R.layout.dialog_list_preference_item_reorder, null, false);
        return row.findViewById(R.id.reorder_handle);
    }

    private static List<Integer> getClassicDialogThemes() {
        List<Integer> result = new ArrayList<>();
        result.add(R.style.App_Theme_Leanback_Preferences);
        result.add(R.style.App_Theme_Leanback_Preferences_Opaque);

        for (ColorScheme scheme : MainUIData.instance(getContext()).getColorSchemes()) {
            if (scheme.settingsThemeResId > 0 && !result.contains(scheme.settingsThemeResId)) {
                result.add(scheme.settingsThemeResId);
            }
        }

        return result;
    }

    private static void assertSameValue(String name, Resources.Theme theme, int expectedAttr, int attr) {
        TypedValue expected = resolve(theme, expectedAttr);
        TypedValue actual = resolve(theme, attr);

        assertEquals(name, expected.type, actual.type);
        assertEquals(name, expected.data, actual.data);
        assertEquals(name, expected.resourceId, actual.resourceId);
    }

    private static int resolveResId(Resources.Theme theme, int attr) {
        return resolve(theme, attr).resourceId;
    }

    private static TypedValue resolve(Resources.Theme theme, int attr) {
        TypedValue value = new TypedValue();
        assertTrue(theme.resolveAttribute(attr, value, true));
        return value;
    }

    private static Resources.Theme newTheme(int themeResId) {
        Resources.Theme theme = getContext().getResources().newTheme();
        theme.applyStyle(themeResId, true);
        return theme;
    }

    private static Context getContext() {
        return RuntimeEnvironment.getApplication();
    }
}
