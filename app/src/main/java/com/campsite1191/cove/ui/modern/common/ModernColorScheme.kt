package com.campsite1191.cove.ui.modern.common

import com.campsite1191.cove.R as CommonR

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Resources
import android.graphics.Color as AndroidColor
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.util.TypedValue
import android.view.ContextThemeWrapper
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.DrawableCompat
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.R
import com.campsite1191.cove.di.MainUIDataEntryPoint

/**
 * Color scheme of the modern interface (User interface > Theme), see values/modern_schemes.xml.
 * Layouts read the scheme through theme attributes, code through these helpers.
 */
object ModernColorScheme {
    private const val BORDER_SUBTLE_DARK = 0x1F97979F

    /**
     * Call right after {@code setTheme()} with one of the modern themes.
     */
    @JvmStatic
    fun apply(activity: Activity) {
        apply(activity, R.style.ThemeOverlay_Modern_Window)
    }

    /**
     * The screens over the others, the player and the side panels.
     */
    @JvmStatic
    fun applyKeepingWindow(activity: Activity) {
        apply(activity, 0)
    }

    /**
     * Side panels and settings pages (Theme.Modern.Preferences).
     */
    @JvmStatic
    fun applyPreferences(activity: Activity) {
        applyKeepingWindow(activity)
    }

    private fun apply(activity: Activity, windowOverlayResId: Int) {
        val schemeId = MainUIDataEntryPoint.from(activity).colorScheme.id
        applySchemeOverlays(activity, activity.getTheme(), schemeId)

        if (windowOverlayResId != 0) {
            activity.getTheme().applyStyle(windowOverlayResId, true)
        }

        val window = activity.obtainStyledAttributes(intArrayOf(android.R.attr.windowBackground))
        activity.getWindow().setBackgroundDrawable(window.getDrawable(0))
        window.recycle()
    }

    /**
     * A screen without a modern layout of its own: the background of the modern look, in the color scheme.
     */
    @JvmStatic
    fun applyToClassicScreen(activity: Activity) {
        applySchemeOverlays(activity, activity.getTheme(), MainUIDataEntryPoint.from(activity).colorScheme.id)

        activity.getTheme().applyStyle(R.style.ThemeOverlay_Modern_ClassicScreen, true)

        val window = activity.obtainStyledAttributes(intArrayOf(android.R.attr.windowBackground))
        activity.getWindow().setBackgroundDrawable(window.getDrawable(0))
        window.recycle()
    }

    /**
     * The overlays of a color scheme on a theme: its own (see getOverlayResId).
     */
    @JvmStatic
    fun applySchemeOverlays(context: Context, theme: Resources.Theme, colorSchemeId: Int) {
        val overlayResId = getOverlayResId(colorSchemeId)

        if (overlayResId > 0) {
            theme.applyStyle(overlayResId, true)
        }
    }

    /**
     * The overlay of a color scheme (MainUIData.ColorScheme.id), 0 for none (the default look).
     */
    @JvmStatic
    fun getOverlayResId(colorSchemeId: Int): Int {
        return when (colorSchemeId) {
            0 -> R.style.ThemeOverlay_Modern_Scheme_Teal
            1 -> R.style.ThemeOverlay_Modern_Scheme_DarkGrey
            2 -> R.style.ThemeOverlay_Modern_Scheme_Red
            3 -> R.style.ThemeOverlay_Modern_Scheme_Oled_DarkGrey
            4 -> R.style.ThemeOverlay_Modern_Scheme_Oled_Teal
            5 -> R.style.ThemeOverlay_Modern_Scheme_Monochrome
            6 -> R.style.ThemeOverlay_Modern_Scheme_Blue
            7 -> R.style.ThemeOverlay_Modern_Scheme_Oled_Blue
            8 -> R.style.ThemeOverlay_Modern_Scheme_ElectricBlue
            else -> 0
        }
    }

    @JvmStatic
    fun background(context: Context): Int = color(context, R.attr.Background, R.color.bg)

    /**
     * Behind the page of the settings: the background of the scheme previewed.
     */
    @JvmStatic
    fun schemeBackground(context: Context, colorSchemeId: Int): Int =
        background(schemeThemed(context, colorSchemeId))

    /**
     * The edge of a panel over another.
     */
    @JvmStatic
    fun borderSubtle(): Int = BORDER_SUBTLE_DARK

    /**
     * The tile of a scheme in the settings.
     */
    @JvmStatic
    fun swatch(context: Context, colorSchemeId: Int, cornerRadius: Float): Drawable {
        val drawable = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            flatColors(context.resources, getOverlayResId(colorSchemeId)),
        )
        drawable.cornerRadius = cornerRadius
        return drawable
    }

    private fun flatColors(res: Resources, overlayResId: Int): IntArray {
        val background = R.attr.Background
        return intArrayOf(
            resolveColor(res, overlayResId, background),
            resolveColor(res, overlayResId, R.attr.Brand),
            resolveColor(res, overlayResId, R.attr.Accent),
        )
    }

    private fun resolveColor(res: Resources, overlayResId: Int, attr: Int): Int {
        val theme = res.newTheme()
        theme.applyStyle(R.style.Theme_Modern, true)

        if (overlayResId != 0) {
            theme.applyStyle(overlayResId, true)
        }

        val value = TypedValue()
        theme.resolveAttribute(attr, value, true)

        if (value.type >= TypedValue.TYPE_FIRST_COLOR_INT && value.type <= TypedValue.TYPE_LAST_COLOR_INT) {
            return value.data
        }

        return ResourcesCompat.getColor(res, value.resourceId, theme)
    }

    /**
     * The modern theme in the colors of the scheme applied, whatever the context's theme.
     */
    @JvmStatic
    fun schemeThemed(context: Context): Context = schemeThemed(context, MainUIDataEntryPoint.from(context).colorScheme.id)

    @JvmStatic
    fun schemeThemed(context: Context, colorSchemeId: Int): Context {
        val themed = ContextThemeWrapper(context, R.style.Theme_Modern)
        applySchemeOverlays(context, themed.getTheme(), colorSchemeId)
        return themed
    }

    /**
     * The text area of a card: the info field of the classic cards in the scheme.
     */
    @JvmStatic
    fun cardBackground(context: Context, focused: Boolean): Int {
        return if (focused) {
            color(context, R.attr.cardSelectedBackground, R.color.card_selected_background_white)
        } else {
            color(context, R.attr.cardDefaultBackground, R.color.card_default_background_dark)
        }
    }

    /**
     * Behind the cards: the background of the skin.
     */
    @JvmStatic
    fun shelfBackground(context: Context): Int = background(context)

    /**
     * Expanded rail, like the headers of the classic interface.
     */
    @JvmStatic
    fun brand(context: Context): Int = color(context, R.attr.Brand, R.color.bg)

    /**
     * Watch progress, seek bar, live badge, voice search.
     */
    @JvmStatic
    fun accent(context: Context): Int = color(context, R.attr.Accent, R.color.progress)

    /**
     * Logo of the top bar, 0 when the scheme hides it (OLED).
     */
    @JvmStatic
    fun logo(context: Context): Int {
        val value = TypedValue()

        if (context.getTheme().resolveAttribute(R.attr.Logo, value, true)) {
            return value.resourceId
        }

        return R.mipmap.app_logo_semi_red
    }

    @JvmStatic
    fun drawable(context: Context, attr: Int, defaultResId: Int): Int {
        val value = TypedValue()

        if (context.getTheme().resolveAttribute(attr, value, true) && value.resourceId != 0) {
            return value.resourceId
        }

        return defaultResId
    }

    /**
     * Live badge of the tiles (also upcoming and new content): dark red as the classic cards, in every color scheme.
     */
    @JvmStatic
    fun liveBackground(context: Context): Drawable {
        val background = DrawableCompat.wrap(
            ContextCompat.getDrawable(context, R.drawable.live_bg)!!.mutate(),
        )
        DrawableCompat.setTint(background, ContextCompat.getColor(context, CommonR.color.dark_red))
        return background
    }

    /**
     * Voice search button: the accent while listening, focused or not, the focused pill when focused.
     */
    @JvmStatic
    fun micBackground(context: Context): Drawable {
        val background = StateListDrawable()
        background.addState(intArrayOf(android.R.attr.state_activated), oval(accent(context)))
        background.addState(intArrayOf(android.R.attr.state_focused), oval(focusedPill(context)))
        background.addState(intArrayOf(), oval(surface10(context)))
        return background
    }

    /**
     * Icon of the voice search button (see micBackground).
     */
    @JvmStatic
    fun micTint(context: Context): ColorStateList {
        val onAccent = if (ColorUtils.calculateLuminance(accent(context)) > 0.45) 0xFF0F0F0F.toInt() else AndroidColor.WHITE
        return ColorStateList(
            arrayOf(
                intArrayOf(android.R.attr.state_activated),
                intArrayOf(android.R.attr.state_focused),
                intArrayOf(),
            ),
            intArrayOf(onAccent, onFocusedPill(context), iconInactive(context)),
        )
    }

    /**
     * Round button that is on or off, of the look of the voice search button.
     */
    @JvmStatic
    fun toggleBackground(context: Context): Drawable {
        val background = StateListDrawable()
        background.addState(intArrayOf(android.R.attr.state_focused), oval(focusedPill(context)))
        background.addState(intArrayOf(android.R.attr.state_activated), oval(accent(context)))
        background.addState(intArrayOf(), oval(surface10(context)))
        return background
    }

    @JvmStatic
    fun textPrimary(context: Context): Int = color(context, R.attr.TextPrimary, R.color.text_primary)

    @JvmStatic
    fun textSecondary(context: Context): Int = color(context, R.attr.TextSecondary, R.color.text_secondary)

    @JvmStatic
    fun textHeaderUnfocused(context: Context): Int =
        color(context, R.attr.TextHeaderUnfocused, R.color.text_header_unfocused)

    @JvmStatic
    fun iconInactive(context: Context): Int = color(context, R.attr.IconInactive, R.color.icon_inactive)

    @JvmStatic
    fun focusedPill(context: Context): Int = color(context, R.attr.FocusedPill, R.color.rail_selected_pill)

    @JvmStatic
    fun onFocusedPill(context: Context): Int = color(context, R.attr.OnFocusedPill, R.color.on_light)

    @JvmStatic
    fun surface10(context: Context): Int = color(context, R.attr.Surface10, R.color.white_10)

    @JvmStatic
    fun surface20(context: Context): Int = color(context, R.attr.Surface20, R.color.modern_white_20)

    @JvmStatic
    fun surface30(context: Context): Int = color(context, R.attr.Surface30, R.color.white_30)

    @JvmStatic
    fun focusRing(context: Context): Int = color(context, R.attr.FocusRing, R.color.focus_ring)

    private fun oval(color: Int): Drawable {
        val oval = GradientDrawable()
        oval.shape = GradientDrawable.OVAL
        oval.setColor(color)
        return oval
    }

    private fun color(context: Context, attr: Int, defaultResId: Int): Int {
        val value = TypedValue()

        if (!context.getTheme().resolveAttribute(attr, value, true)) {
            return ContextCompat.getColor(context, defaultResId)
        }

        if (value.type >= TypedValue.TYPE_FIRST_COLOR_INT && value.type <= TypedValue.TYPE_LAST_COLOR_INT) {
            return value.data
        }

        return ContextCompat.getColor(context, if (value.resourceId != 0) value.resourceId else defaultResId)
    }
}
