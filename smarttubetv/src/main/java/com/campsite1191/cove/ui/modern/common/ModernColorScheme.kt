package com.campsite1191.cove.ui.modern.common

import com.campsite1191.cove.smartyoutubetv2.common.R as CommonR

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Resources
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.DrawableCompat
import com.campsite1191.cove.smartyoutubetv2.common.prefs.GradientThemes
import com.campsite1191.cove.smartyoutubetv2.common.prefs.GradientThemes.GradientTheme
import com.campsite1191.cove.smartyoutubetv2.common.prefs.MainUIData
import com.campsite1191.cove.R
import kotlin.math.roundToInt

/**
 * Color scheme of the modern interface (User interface > Theme), see values/modern_schemes.xml.
 * Layouts read the scheme through theme attributes, code through these helpers.
 */
object ModernColorScheme {
    private const val LAYER_MIX = 0.5f
    private const val BORDER_SUBTLE_DARK = 0x1F97979F
    private const val BORDER_SUBTLE_LIGHT = 0x1F000000

    /**
     * The surfaces of a gradient scheme, as Discord stacks the panels of its client themes.
     */
    enum class Layer(base: Float, factor: Float, private val lightOpacity: Float) {
        LOWEST(0.54f, 0.9f, 0.51f + LAYER_MIX * 0.4f * 0.85f),
        LOWER(0.51f, 0.85f, 0.48f + LAYER_MIX * 0.4f * 0.8f),
        LOW(0.48f, 0.8f, 0.45f + LAYER_MIX * 0.4f * 0.75f),
        CHAT(0.48f, 0.8f, 0.95f * (0.6f + LAYER_MIX * 0.4f)),
        HIGH(0.45f, 0.75f, 0.42f + LAYER_MIX * 0.4f * 0.7f),
        HIGHER(0.42f, 0.7f, 0.325f + LAYER_MIX * 0.5f * 0.65f),
        HIGHEST(0.39f, 0.65f, 1.0f * (0.8f + LAYER_MIX * 0.2f));

        private val opacity = base + LAYER_MIX * 0.4f * factor

        fun getOpacity(light: Boolean): Float = if (light) lightOpacity else opacity
    }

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

        if (isLight(activity, MainUIData.instance(activity).getColorScheme().id)) {
            activity.getTheme().applyStyle(R.style.ThemeOverlay_Modern_Light, true)
            activity.getTheme().applyStyle(R.style.ThemeOverlay_Modern_Light_Preferences, true)
        }
    }

    private fun apply(activity: Activity, windowOverlayResId: Int) {
        val schemeId = MainUIData.instance(activity).getColorScheme().id
        applySchemeOverlays(activity, activity.getTheme(), schemeId)

        if (windowOverlayResId != 0 && isLight(activity, schemeId)) {
            activity.getTheme().applyStyle(R.style.ThemeOverlay_Modern_Light, true)
        }

        if (windowOverlayResId != 0) {
            activity.getTheme().applyStyle(windowOverlayResId, true)
        }

        val window = activity.obtainStyledAttributes(intArrayOf(android.R.attr.windowBackground))
        activity.getWindow().setBackgroundDrawable(window.getDrawable(0))
        window.recycle()

        val gradient = if (windowOverlayResId != 0) backgroundDrawable(activity) else null

        if (gradient != null) {
            activity.getWindow().setBackgroundDrawable(gradient)
        }
    }

    /**
     * A screen without a modern layout of its own: the background of the modern look, in the color scheme.
     */
    @JvmStatic
    fun applyToClassicScreen(activity: Activity) {
        applySchemeOverlays(activity, activity.getTheme(), MainUIData.instance(activity).getColorScheme().id)

        activity.getTheme().applyStyle(R.style.ThemeOverlay_Modern_ClassicScreen, true)

        val window = activity.obtainStyledAttributes(intArrayOf(android.R.attr.windowBackground))
        val gradient = gradient(activity)?.let { layerDrawable(activity, it, Layer.CHAT, true) }
        activity.getWindow().setBackgroundDrawable(gradient ?: window.getDrawable(0))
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
            20 -> R.style.ThemeOverlay_Modern_Scheme_Gradient_Sunset
            21 -> R.style.ThemeOverlay_Modern_Scheme_Gradient_ChromaGlow
            22 -> R.style.ThemeOverlay_Modern_Scheme_Gradient_Forest
            23 -> R.style.ThemeOverlay_Modern_Scheme_Gradient_CrimsonMoon
            24 -> R.style.ThemeOverlay_Modern_Scheme_Gradient_MidnightIndigo
            25 -> R.style.ThemeOverlay_Modern_Scheme_Gradient_Mars
            26 -> R.style.ThemeOverlay_Modern_Scheme_Gradient_Dusk
            27 -> R.style.ThemeOverlay_Modern_Scheme_Gradient_UnderTheSea
            28 -> R.style.ThemeOverlay_Modern_Scheme_Gradient_RetroStorm
            29 -> R.style.ThemeOverlay_Modern_Scheme_Gradient_NeonNights
            30 -> R.style.ThemeOverlay_Modern_Scheme_Gradient_StrawberryLemonade
            31 -> R.style.ThemeOverlay_Modern_Scheme_Gradient_Aurora
            32 -> R.style.ThemeOverlay_Modern_Scheme_Gradient_Sepia
            33 -> R.style.ThemeOverlay_Modern_Scheme_Gradient_BlueTwilight
            34 -> R.style.ThemeOverlay_Modern_Scheme_Gradient_Synthwave
            35 -> R.style.ThemeOverlay_Modern_Scheme_Gradient_Moon
            46 -> R.style.ThemeOverlay_Modern_Scheme_Gradient_ElectricBlueGradient
            36 -> R.style.ThemeOverlay_Modern_Scheme_Gradient_MintApple
            37 -> R.style.ThemeOverlay_Modern_Scheme_Gradient_CitrusSherbet
            38 -> R.style.ThemeOverlay_Modern_Scheme_Gradient_RetroRaincloud
            39 -> R.style.ThemeOverlay_Modern_Scheme_Gradient_Hanami
            40 -> R.style.ThemeOverlay_Modern_Scheme_Gradient_Sunrise
            41 -> R.style.ThemeOverlay_Modern_Scheme_Gradient_CottonCandy
            42 -> R.style.ThemeOverlay_Modern_Scheme_Gradient_LofiVibes
            43 -> R.style.ThemeOverlay_Modern_Scheme_Gradient_DesertKhaki
            44 -> R.style.ThemeOverlay_Modern_Scheme_Gradient_MemoryLane
            else -> 0
        }
    }

    @JvmStatic
    fun background(context: Context): Int = color(context, R.attr.modernBackground, R.color.modern_bg)

    /**
     * The gradient of the scheme (GradientThemes), null for the other schemes.
     */
    @JvmStatic
    fun gradient(context: Context): GradientTheme? = gradient(context, MainUIData.instance(context).getColorScheme().id)

    @JvmStatic
    fun gradient(context: Context, colorSchemeId: Int): GradientTheme? = GradientThemes.find(colorSchemeId)

    @JvmStatic
    fun isLight(context: Context): Boolean = isLight(context, MainUIData.instance(context).getColorScheme().id)

    @JvmStatic
    fun isLight(context: Context, colorSchemeId: Int): Boolean = isLight(colorSchemeId)

    @JvmStatic
    fun isLight(colorSchemeId: Int): Boolean {
        val theme = GradientThemes.find(colorSchemeId)
        return theme != null && theme.light
    }

    /**
     * Behind the screens of a gradient scheme: its gradient as Discord's messages (Layer#CHAT).
     */
    @JvmStatic
    fun backgroundDrawable(context: Context): Drawable? {
        return gradient(context)?.let { layerDrawable(context, it, Layer.CHAT, false) }
    }

    /**
     * Behind the screens of any scheme (e.g. the one focused in the settings).
     */
    @JvmStatic
    fun backgroundDrawable(context: Context, colorSchemeId: Int): Drawable {
        val layer = gradient(context, colorSchemeId)?.let { layerDrawable(context, it, Layer.CHAT, false) }
        return layer ?: ColorDrawable(shelfBackground(themed(context, colorSchemeId)))
    }

    /**
     * A surface of a gradient scheme over the screen (e.g. the open side menu).
     */
    @JvmStatic
    fun setLayerBackground(view: View, layer: Layer): Boolean {
        return setLayerBackground(view, gradient(view.getContext()), layer)
    }

    /**
     * As setLayerBackground(View, Layer) for any scheme.
     */
    @JvmStatic
    fun setLayerBackground(view: View, colorSchemeId: Int, layer: Layer): Boolean {
        if (!setLayerBackground(view, gradient(view.getContext(), colorSchemeId), layer)) {
            view.setBackground(null)
            return false
        }

        return true
    }

    private fun setLayerBackground(view: View, gradient: GradientTheme?, layer: Layer): Boolean {
        val drawable = gradient?.let { layerDrawable(view.getContext(), it, layer, false) }

        if (drawable == null) {
            return false
        }

        view.setBackground(drawable)
        ModernGradientDrawable.anchorToWindow(view)
        return true
    }

    /**
     * A floating panel of a gradient scheme (e.g. a dialog, see ModernDialogLook).
     */
    @JvmStatic
    fun layerDrawable(context: Context, layer: Layer, cornerRadius: Float): Drawable? {
        return gradient(context)?.let { layerDrawable(context, it, layer, false, cornerRadius) }
    }

    /**
     * The edge of a panel over another of a gradient scheme, as Discord's.
     */
    @JvmStatic
    fun borderSubtle(context: Context): Int = borderSubtle(isLight(context))

    /**
     * As borderSubtle(Context), in a tone that may not be the scheme's.
     */
    @JvmStatic
    fun borderSubtle(light: Boolean): Int = if (light) BORDER_SUBTLE_LIGHT else BORDER_SUBTLE_DARK

    private fun layerDrawable(context: Context, gradient: GradientTheme, layer: Layer, forceDark: Boolean): ModernGradientDrawable? {
        return layerDrawable(context, gradient, layer, forceDark, 0f)
    }

    private fun layerDrawable(
        context: Context,
        gradient: GradientTheme?,
        layer: Layer,
        forceDark: Boolean,
        cornerRadius: Float,
    ): ModernGradientDrawable? {
        if (gradient == null) {
            return null
        }

        val light = gradient.light && !forceDark
        val scrim = if (light) AndroidColor.WHITE else AndroidColor.BLACK
        return ModernGradientDrawable(
            context.getResources(),
            gradient,
            AndroidColor.argb(
                (255 * layer.getOpacity(light)).roundToInt(),
                AndroidColor.red(scrim),
                AndroidColor.green(scrim),
                AndroidColor.blue(scrim),
            ),
            cornerRadius,
        )
    }

    /**
     * The tile of a scheme in the settings.
     */
    @JvmStatic
    fun swatch(context: Context, colorSchemeId: Int, cornerRadius: Float): Drawable {
        return ModernGradientDrawable(context.getResources(), tileGradient(context, colorSchemeId), 0, cornerRadius)
    }

    private fun tileGradient(context: Context, colorSchemeId: Int): GradientTheme {
        val gradient = gradient(context, colorSchemeId)

        if (gradient != null) {
            return gradient
        }

        val colors = schemeFlatColors(context.getResources(), colorSchemeId)
        return GradientTheme(colorSchemeId, 0, 135f, colors, floatArrayOf(0f, 0.5f, 1f))
    }

    private const val FLAT_COLORS = 3
    private val FLAT_SCHEMES = intArrayOf(8, 0, 4, 2, 1, 3, 5, 6, 7)
    private var sFlatSchemeColors: Array<IntArray>? = null

    @Synchronized
    private fun flatSchemeColors(res: Resources): Array<IntArray> {
        var cached = sFlatSchemeColors

        if (cached == null) {
            cached = Array(FLAT_SCHEMES.size) { i ->
                flatColors(res, getOverlayResId(FLAT_SCHEMES[i]))
            }
            sFlatSchemeColors = cached
        }

        return cached
    }

    private fun schemeFlatColors(res: Resources, colorSchemeId: Int): IntArray {
        for (i in FLAT_SCHEMES.indices) {
            if (FLAT_SCHEMES[i] == colorSchemeId) {
                return flatSchemeColors(res)[i].copyOf(FLAT_COLORS)
            }
        }

        return flatColors(res, getOverlayResId(colorSchemeId))
    }

    private fun flatColors(res: Resources, overlayResId: Int): IntArray {
        val background = R.attr.modernBackground
        return intArrayOf(
            resolveColor(res, overlayResId, background),
            resolveColor(res, overlayResId, R.attr.modernBrand),
            resolveColor(res, overlayResId, R.attr.modernAccent),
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
    fun schemeThemed(context: Context): Context = themed(context, MainUIData.instance(context).getColorScheme().id)

    private fun themed(context: Context, colorSchemeId: Int): Context {
        val themed = ContextThemeWrapper(context, R.style.Theme_Modern)
        applySchemeOverlays(context, themed.getTheme(), colorSchemeId)
        return themed
    }

    /**
     * The side panels' theme in the light or the dark tone, whatever the scheme.
     */
    @JvmStatic
    fun panelTone(context: Context, light: Boolean): Context {
        val themed = ContextThemeWrapper(context, R.style.Theme_Modern_Preferences)

        if (light) {
            themed.getTheme().applyStyle(R.style.ThemeOverlay_Modern_Light, true)
            themed.getTheme().applyStyle(R.style.ThemeOverlay_Modern_Light_Preferences, true)
        }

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
    fun brand(context: Context): Int = color(context, R.attr.modernBrand, R.color.modern_bg)

    /**
     * Watch progress, seek bar, live badge, voice search.
     */
    @JvmStatic
    fun accent(context: Context): Int = color(context, R.attr.modernAccent, R.color.modern_progress)

    /**
     * Logo of the top bar, 0 when the scheme hides it (OLED).
     */
    @JvmStatic
    fun logo(context: Context): Int {
        val value = TypedValue()

        if (context.getTheme().resolveAttribute(R.attr.modernLogo, value, true)) {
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
            ContextCompat.getDrawable(context, R.drawable.modern_live_bg)!!.mutate(),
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
    fun textPrimary(context: Context): Int = color(context, R.attr.modernTextPrimary, R.color.modern_text_primary)

    @JvmStatic
    fun textSecondary(context: Context): Int = color(context, R.attr.modernTextSecondary, R.color.modern_text_secondary)

    @JvmStatic
    fun textHeaderUnfocused(context: Context): Int =
        color(context, R.attr.modernTextHeaderUnfocused, R.color.modern_text_header_unfocused)

    @JvmStatic
    fun iconInactive(context: Context): Int = color(context, R.attr.modernIconInactive, R.color.modern_icon_inactive)

    @JvmStatic
    fun focusedPill(context: Context): Int = color(context, R.attr.modernFocusedPill, R.color.modern_rail_selected_pill)

    @JvmStatic
    fun onFocusedPill(context: Context): Int = color(context, R.attr.modernOnFocusedPill, R.color.modern_on_light)

    @JvmStatic
    fun surface10(context: Context): Int = color(context, R.attr.modernSurface10, R.color.modern_white_10)

    @JvmStatic
    fun surface20(context: Context): Int = color(context, R.attr.modernSurface20, R.color.modern_white_20)

    @JvmStatic
    fun surface30(context: Context): Int = color(context, R.attr.modernSurface30, R.color.modern_white_30)

    @JvmStatic
    fun focusRing(context: Context): Int = color(context, R.attr.modernFocusRing, R.color.modern_focus_ring)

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
