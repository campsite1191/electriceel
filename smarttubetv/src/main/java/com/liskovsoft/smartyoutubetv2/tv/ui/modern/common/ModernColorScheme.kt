package com.liskovsoft.smartyoutubetv2.tv.ui.modern.common

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Resources
import android.content.res.TypedArray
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
import com.liskovsoft.smartyoutubetv2.common.prefs.CustomTheme
import com.liskovsoft.smartyoutubetv2.common.prefs.GradientThemes
import com.liskovsoft.smartyoutubetv2.common.prefs.GradientThemes.GradientTheme
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData
import com.liskovsoft.smartyoutubetv2.tv.R
import java.util.Collections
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
     * A screen only the classic look has (see ModernSkin): the background of the skin, in the color scheme.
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
     * The overlays of a color scheme on a theme: its own (see getOverlayResId); Custom's, see applyCustomScheme.
     */
    @JvmStatic
    fun applySchemeOverlays(context: Context, theme: Resources.Theme, colorSchemeId: Int) {
        if (colorSchemeId == CustomTheme.CUSTOM_SCHEME_ID) {
            applyCustomScheme(context.getResources(), theme, MainUIData.instance(context).getCustomTheme())
            return
        }

        val overlayResId = getOverlayResId(colorSchemeId)

        if (overlayResId > 0) {
            theme.applyStyle(overlayResId, true)
        }
    }

    /**
     * The overlays of a custom theme on a theme: Custom's, and its colors over it.
     */
    @JvmStatic
    fun applyCustomScheme(res: Resources, theme: Resources.Theme, custom: CustomTheme) {
        val flatScheme = flatScheme(res, custom)

        if (flatScheme >= 0) {
            theme.applyStyle(getOverlayResId(flatScheme), true)
            return
        }

        theme.applyStyle(R.style.ThemeOverlay_Modern_Scheme_Gradient_Custom, true)
        applyCustomOverlays(res, theme, custom)
    }

    /**
     * The colors of a custom theme as the theme's, over Custom's overlay.
     */
    @JvmStatic
    fun applyCustomOverlays(res: Resources, theme: Resources.Theme, custom: CustomTheme) {
        val preset = custom.preset()

        if (preset != null) {
            theme.applyStyle(getOverlayResId(preset.id), true)
            return
        }

        val base = if (custom.light) CustomSchemeOverlays.LIGHT_BASE else CustomSchemeOverlays.DARK_BASE

        if (custom.flat) {
            theme.applyStyle(nearestAccent(res, custom.light, custom.colors[CustomTheme.FLAT_ACCENT]).overlayResId, true)
            theme.applyStyle(R.style.ThemeOverlay_Modern_Scheme_Custom_Flat_Restore, true)
            theme.applyStyle(base[custom.backgroundHueStep()], true)
            return
        }
        val accent = if (custom.light) CustomSchemeOverlays.LIGHT_ACCENT else CustomSchemeOverlays.DARK_ACCENT
        theme.applyStyle(base[custom.backgroundHueStep()], true)
        theme.applyStyle(accent[custom.accentHueStep()], true)
    }

    /**
     * The modern theme in the colors of a custom theme that isn't the one applied, e.g. the one being edited.
     */
    @JvmStatic
    fun customThemed(context: Context, custom: CustomTheme): Context {
        val themed = ContextThemeWrapper(context, R.style.Theme_Modern)
        applyCustomScheme(context.getResources(), themed.getTheme(), custom)
        return themed
    }

    /**
     * The expanded rail (brand) of a custom theme.
     */
    @JvmStatic
    fun customBrand(themed: Context, custom: CustomTheme): Int {
        if (custom.flat) {
            return custom.colors[CustomTheme.FLAT_SIDE_MENU]
        }

        if (custom.preset() != null) {
            return color(themed, R.attr.modernBrand, R.color.modern_bg)
        }

        return ColorUtils.blendARGB(background(themed), custom.brandStop(), 0.3f)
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
            CustomTheme.CUSTOM_SCHEME_ID -> R.style.ThemeOverlay_Modern_Scheme_Gradient_Custom
            else -> 0
        }
    }

    @JvmStatic
    fun background(context: Context): Int = color(context, R.attr.modernBackground, R.color.modern_bg)

    /**
     * The gradient of the scheme (GradientThemes or CustomTheme), null for the other schemes.
     */
    @JvmStatic
    fun gradient(context: Context): GradientTheme? = gradient(context, MainUIData.instance(context).getColorScheme().id)

    @JvmStatic
    fun gradient(context: Context, colorSchemeId: Int): GradientTheme? {
        if (colorSchemeId == CustomTheme.CUSTOM_SCHEME_ID) {
            val custom = MainUIData.instance(context).getCustomTheme()
            return if (flatScheme(context.getResources(), custom) >= 0) {
                null
            } else {
                custom.toGradientTheme(R.string.color_scheme_custom)
            }
        }

        return GradientThemes.find(colorSchemeId)
    }

    @JvmStatic
    fun isLight(context: Context): Boolean = isLight(context, MainUIData.instance(context).getColorScheme().id)

    @JvmStatic
    fun isLight(context: Context, colorSchemeId: Int): Boolean {
        if (colorSchemeId == CustomTheme.CUSTOM_SCHEME_ID) {
            return MainUIData.instance(context).getCustomTheme().light
        }

        return isLight(colorSchemeId)
    }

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
     * Live preview drawable for an unsaved CustomTheme.
     */
    @JvmStatic
    fun customLayerDrawable(context: Context, customTheme: CustomTheme, layer: Layer): ModernGradientDrawable? {
        return customLayerDrawable(context, customTheme, layer, 0f)
    }

    /**
     * As customLayerDrawable(Context, CustomTheme, Layer), with round corners.
     */
    @JvmStatic
    fun customLayerDrawable(
        context: Context,
        customTheme: CustomTheme,
        layer: Layer,
        cornerRadius: Float,
    ): ModernGradientDrawable? {
        return customLayerDrawable(
            context,
            customTheme.toGradientTheme(R.string.color_scheme_custom),
            customTheme,
            layer,
            false,
            cornerRadius,
        )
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

        if (gradient.id == CustomTheme.CUSTOM_SCHEME_ID) {
            return customLayerDrawable(
                context,
                gradient,
                MainUIData.instance(context).getCustomTheme(),
                layer,
                forceDark,
                cornerRadius,
            )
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

    private fun customLayerDrawable(
        context: Context,
        gradient: GradientTheme,
        custom: CustomTheme,
        layer: Layer,
        forceDark: Boolean,
        cornerRadius: Float,
    ): ModernGradientDrawable {
        if (custom.flat) {
            return flatLayerDrawable(context, gradient, custom, layer, forceDark, cornerRadius)
        }

        val light = custom.light && !forceDark
        val opacity = if (forceDark) layer.getOpacity(false) else custom.getScrimOpacity(layer.getOpacity(light))
        val scrim = if (light) AndroidColor.WHITE else AndroidColor.BLACK
        val scrimColor = if (opacity <= 0f) {
            0
        } else {
            AndroidColor.argb(
                (255 * opacity).roundToInt(),
                AndroidColor.red(scrim),
                AndroidColor.green(scrim),
                AndroidColor.blue(scrim),
            )
        }
        return ModernGradientDrawable(context.getResources(), gradient, scrimColor, cornerRadius)
    }

    private fun flatLayerDrawable(
        context: Context,
        gradient: GradientTheme,
        custom: CustomTheme,
        layer: Layer,
        forceDark: Boolean,
        cornerRadius: Float,
    ): ModernGradientDrawable {
        val background = custom.colors[CustomTheme.FLAT_BACKGROUND]
        val color = when (layer) {
            Layer.HIGHER -> custom.colors[CustomTheme.FLAT_SIDE_MENU]
            Layer.HIGHEST -> ColorUtils.compositeColors(
                ContextCompat.getColor(
                    context,
                    if (custom.light) R.color.modern_black_10 else R.color.modern_white_10,
                ),
                background,
            )
            else -> background
        }
        val solid = GradientTheme(
            gradient.id,
            gradient.nameResId,
            custom.light,
            gradient.angle,
            intArrayOf(color, color),
            floatArrayOf(0f, 1f),
            0,
        )
        val scrimColor = if (forceDark && custom.light) {
            AndroidColor.argb((255 * layer.getOpacity(false)).roundToInt(), 0, 0, 0)
        } else {
            0
        }
        return ModernGradientDrawable(context.getResources(), solid, scrimColor, cornerRadius)
    }

    /**
     * The tile of a scheme in the settings.
     */
    @JvmStatic
    fun swatch(context: Context, colorSchemeId: Int, cornerRadius: Float): Drawable {
        return ModernGradientDrawable(context.getResources(), tileGradient(context, colorSchemeId), 0, cornerRadius)
    }

    /**
     * A custom theme that's a scheme, exactly.
     */
    @JvmStatic
    fun customTheme(context: Context, colorSchemeId: Int): CustomTheme {
        if (colorSchemeId == CustomTheme.CUSTOM_SCHEME_ID) {
            return MainUIData.instance(context).getCustomTheme()
        }

        val gradient = gradient(context, colorSchemeId)

        if (gradient != null) {
            return CustomTheme(
                gradient.light,
                gradient.colors,
                gradient.positions,
                gradient.angle,
                CustomTheme.DEFAULT_INTENSITY,
            )
        }

        return CustomTheme.flat(
            isLight(colorSchemeId),
            schemeFlatColors(context.getResources(), colorSchemeId),
            CustomTheme.DEFAULT_ANGLE.toFloat(),
            CustomTheme.DEFAULT_INTENSITY,
        )
    }

    private fun tileGradient(context: Context, colorSchemeId: Int): GradientTheme {
        val custom = if (colorSchemeId == CustomTheme.CUSTOM_SCHEME_ID) MainUIData.instance(context).getCustomTheme() else null
        val gradient = gradient(context, colorSchemeId)

        if (gradient != null && (custom == null || !custom.flat)) {
            return gradient
        }

        val colors = custom?.colors ?: schemeFlatColors(context.getResources(), colorSchemeId)
        return GradientTheme(colorSchemeId, 0, 135f, colors, floatArrayOf(0f, 0.5f, 1f))
    }

    /**
     * An accent a flat custom theme can take: its color, and the overlay that sets it.
     */
    class Accent(@JvmField val color: Int, @JvmField val overlayResId: Int)

    private val FLAT_SCHEMES = intArrayOf(8, 0, 4, 2, 1, 3, 5, 6, 7)
    private const val RAINBOW_START = 345f
    private var sDarkAccents: List<Accent>? = null
    private var sLightAccents: List<Accent>? = null
    private var sDarkAccentGrid: List<Accent>? = null
    private var sLightAccentGrid: List<Accent>? = null
    private var sAccentGridColumns = 0
    private var sFlatSchemeColors: Array<IntArray>? = null

    /**
     * The accents a flat custom theme can take, of its tone.
     */
    @JvmStatic
    @Synchronized
    fun accents(res: Resources, light: Boolean): List<Accent> {
        val cached = if (light) sLightAccents else sDarkAccents

        if (cached != null) {
            return cached
        }

        val overlays = ArrayList<Int>()

        if (!light) {
            overlays.add(R.style.ThemeOverlay_Modern_Scheme_Custom_Flat_Accent_Default)

            for (id in FLAT_SCHEMES) {
                overlays.add(getOverlayResId(id))
            }
        } else {
            overlays.add(R.style.ThemeOverlay_Modern_Scheme_Custom_Flat_Accent_LightNeutral)
        }

        for (preset in GradientThemes.getAll()) {
            if (preset.light == light) {
                overlays.add(getOverlayResId(preset.id))
            }
        }

        for (overlay in if (light) CustomSchemeOverlays.LIGHT_ACCENT else CustomSchemeOverlays.DARK_ACCENT) {
            overlays.add(overlay)
        }

        val accents = ArrayList<Accent>()
        val colors = HashSet<Int>()

        for (overlay in overlays) {
            val color = resolveColor(res, overlay, R.attr.modernAccent)

            if (colors.add(color)) {
                accents.add(Accent(color, overlay))
            }
        }

        accents.sortWith(Comparator { a, b -> rainbowOrder(a.color).compareTo(rainbowOrder(b.color)) })
        val result = Collections.unmodifiableList(accents)

        if (light) {
            sLightAccents = result
        } else {
            sDarkAccents = result
        }

        return result
    }

    /**
     * The accents of a tone as the editor's grid of the columns shows them.
     */
    @JvmStatic
    fun accentGrid(res: Resources, light: Boolean, columns: Int): List<Accent> {
        synchronized(this) {
            val cached = if (light) sLightAccentGrid else sDarkAccentGrid

            if (cached != null && sAccentGridColumns == columns) {
                return cached
            }
        }

        val accents = accents(res, light)
        val colors = IntArray(accents.size)

        for (i in colors.indices) {
            colors[i] = accents[i].color
        }

        val grid = ArrayList<Accent>()

        for (index in ColorGrid.layout(colors, columns)) {
            grid.add(accents[index])
        }

        synchronized(this) {
            if (sAccentGridColumns != columns) {
                sDarkAccentGrid = null
                sLightAccentGrid = null
                sAccentGridColumns = columns
            }

            val cached = if (light) sLightAccentGrid else sDarkAccentGrid

            if (cached != null) {
                return cached
            }

            val result = Collections.unmodifiableList(grid)

            if (light) {
                sLightAccentGrid = result
            } else {
                sDarkAccentGrid = result
            }

            return result
        }
    }

    /**
     * The accent of the tone nearest a color, itself when it's one.
     */
    @JvmStatic
    fun nearestAccent(res: Resources, light: Boolean, color: Int): Accent {
        var nearest: Accent? = null
        var nearestDistance = Int.MAX_VALUE

        for (accent in accents(res, light)) {
            val dr = AndroidColor.red(accent.color) - AndroidColor.red(color)
            val dg = AndroidColor.green(accent.color) - AndroidColor.green(color)
            val db = AndroidColor.blue(accent.color) - AndroidColor.blue(color)
            val distance = dr * dr + dg * dg + db * db

            if (distance < nearestDistance) {
                nearest = accent
                nearestDistance = distance
            }
        }

        return nearest ?: accents(res, light).first()
    }

    /**
     * The accent of a tone for an accent of the other.
     */
    @JvmStatic
    fun toneAccent(res: Resources, light: Boolean, color: Int): Accent {
        val accents = accents(res, light)

        for (accent in accents) {
            if (accent.color == color) {
                return accent
            }
        }

        if (isGrey(color)) {
            for (accent in accents) {
                if (isGrey(accent.color)) {
                    return accent
                }
            }
        }

        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color, hsl)
        val step = Math.round(hsl[0] / CustomTheme.HUE_STEP) % CustomTheme.HUE_STEPS
        val overlay = (if (light) CustomSchemeOverlays.LIGHT_ACCENT else CustomSchemeOverlays.DARK_ACCENT)[step]
        return nearestAccent(res, light, resolveColor(res, overlay, R.attr.modernAccent))
    }

    private fun isGrey(color: Int): Boolean {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color, hsl)
        return hsl[1] < 0.1f
    }

    /**
     * The flat scheme a flat custom theme is, in its background, side menu and accent (dark), -1 for none.
     */
    @JvmStatic
    fun flatScheme(res: Resources, custom: CustomTheme): Int {
        if (!custom.flat || custom.light) {
            return -1
        }

        val schemes = flatSchemeColors(res)

        for (i in FLAT_SCHEMES.indices) {
            if (schemes[i].contentEquals(custom.colors)) {
                return FLAT_SCHEMES[i]
            }
        }

        return -1
    }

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
                return flatSchemeColors(res)[i].copyOf(CustomTheme.FLAT_COLORS)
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

    private fun rainbowOrder(color: Int): Float {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color, hsl)

        if (isGrey(color)) {
            return 1000f + hsl[2]
        }

        return if (hsl[0] >= RAINBOW_START) hsl[0] - 360f else hsl[0]
    }

    private fun activeCustomTheme(context: Context): CustomTheme? {
        val data = MainUIData.instance(context)
        return if (data.getColorScheme().id == CustomTheme.CUSTOM_SCHEME_ID) data.getCustomTheme() else null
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
    fun brand(context: Context): Int {
        val custom = activeCustomTheme(context)
        return if (custom != null) customBrand(context, custom) else color(context, R.attr.modernBrand, R.color.modern_bg)
    }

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
        DrawableCompat.setTint(background, ContextCompat.getColor(context, R.color.dark_red))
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
