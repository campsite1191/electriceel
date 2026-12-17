package com.liskovsoft.smartyoutubetv2.tv.ui.modern.dialogs

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Resources
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.text.Layout
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CompoundButton
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DimenRes
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.widget.TextViewCompat
import com.liskovsoft.smartyoutubetv2.common.utils.DialogLook
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme.Layer
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The app's own dialogs in the modern skins, in the colors of the scheme.
 */
open class ModernDialogLook protected constructor(
    context: Context,
    private val light: Boolean,
    private val accentColor: Int,
    private val backgroundColor: Int,
    @DimenRes private val widthResId: Int,
) : DialogLook {
    private val primary: Int
    private val secondary: Int
    private val surface10: Int
    private val pill: Int
    private val onPill: Int
    private val border: Int
    private val corner: Float
    private val line: Int
    private val ring: Int

    init {
        val res = context.resources
        primary = ContextCompat.getColor(context, if (light) R.color.modern_on_light else R.color.modern_text_primary)
        secondary = ContextCompat.getColor(
            context,
            if (light) R.color.modern_text_secondary_light else R.color.modern_text_secondary,
        )
        surface10 = ContextCompat.getColor(context, if (light) R.color.modern_black_10 else R.color.modern_white_10)
        pill = ContextCompat.getColor(
            context,
            if (light) R.color.modern_on_light else R.color.modern_rail_selected_pill,
        )
        onPill = ContextCompat.getColor(
            context,
            if (light) R.color.modern_text_primary else R.color.modern_on_light,
        )
        border = ModernColorScheme.borderSubtle(light)
        corner = res.getDimension(R.dimen.modern_edit_dialog_corner)
        line = res.displayMetrics.density.roundToInt()
        ring = 2 * line
    }

    override fun getTheme(): Int = if (light) R.style.Modern_EditDialog_Light else R.style.Modern_EditDialog

    override fun apply(dialog: AlertDialog, content: ViewGroup) {
        val context = dialog.context
        val res = context.resources
        val window = dialog.window

        if (window != null) {
            val radius = res.getDimension(R.dimen.modern_edit_dialog_radius)
            val gradient = gradient(context, radius)
            val panel = roundedRect(
                if (gradient != null) backgroundColor else ColorUtils.compositeColors(surface10, backgroundColor),
                radius,
                0,
                0,
            )
            val edge = roundedRect(Color.TRANSPARENT, radius, line, border)
            window.setBackgroundDrawable(
                LayerDrawable(
                    if (gradient != null) {
                        arrayOf<Drawable>(panel, gradient, edge)
                    } else {
                        arrayOf<Drawable>(panel, edge)
                    },
                ),
            )
            window.setLayout(res.getDimensionPixelSize(widthResId), android.view.WindowManager.LayoutParams.WRAP_CONTENT)
            val attrs = window.attributes
            attrs.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            attrs.y = res.getDimensionPixelSize(R.dimen.modern_edit_dialog_top)
            window.attributes = attrs
        }

        val padding = res.getDimensionPixelSize(R.dimen.modern_edit_dialog_padding)
        content.setPaddingRelative(padding, res.getDimensionPixelSize(R.dimen.modern_edit_dialog_gap), padding, 0)
        styleViews(content, res)

        for (which in intArrayOf(
            AlertDialog.BUTTON_NEUTRAL,
            AlertDialog.BUTTON_NEGATIVE,
            AlertDialog.BUTTON_POSITIVE,
        )) {
            val button = dialog.getButton(which) ?: continue
            button.background = byFocus(
                roundedRect(pill, corner, 0, 0),
                roundedRect(surface10, corner, 0, 0),
            )
            ViewCompat.setBackgroundTintList(button, null)
            button.setTextColor(byFocus(onPill, primary))
        }
    }

    protected open fun gradient(context: Context, radius: Float): Drawable? {
        return ModernColorScheme.layerDrawable(context, Layer.HIGHEST, radius)
    }

    protected open fun styleField(field: EditText, res: Resources) {
        field.background = byFocus(
            roundedRect(surface10, corner, ring, pill),
            roundedRect(surface10, corner, line, border),
        )
        ViewCompat.setBackgroundTintList(field, null)
        field.setTextColor(primary)
        field.setHintTextColor(secondary)
        field.highlightColor = ColorUtils.setAlphaComponent(accentColor, 0x66)
        field.setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(R.dimen.modern_edit_dialog_field_size))
        val fieldH = res.getDimensionPixelSize(R.dimen.modern_edit_dialog_field_padding_h)
        val fieldV = res.getDimensionPixelSize(R.dimen.modern_edit_dialog_field_padding_v)
        field.setPaddingRelative(fieldH, fieldV, fieldH, fieldV)
        field.minHeight = 0
        field.minimumHeight = 0
    }

    protected fun textPrimary(): Int = primary

    protected fun textSecondary(): Int = secondary

    protected fun accent(): Int = accentColor

    private fun styleViews(group: ViewGroup, res: Resources) {
        val isColumn = group is LinearLayout && group.orientation == LinearLayout.VERTICAL
        val isRow = group is LinearLayout && !isColumn

        for (i in 0 until group.childCount) {
            val view = group.getChildAt(i)

            when (view) {
                is EditText -> styleField(view, res)
                is CompoundButton -> styleChoice(view, isRow, i > 0, res)
                is TextView -> styleText(view, res)
                is ViewGroup -> styleViews(view, res)
            }

            if (isColumn && i > 0 && (view is EditText || view is ViewGroup)) {
                val params = view.layoutParams
                if (params is ViewGroup.MarginLayoutParams) {
                    params.topMargin = res.getDimensionPixelSize(R.dimen.modern_edit_dialog_field_gap)
                    view.layoutParams = params
                }
            }
        }
    }

    private fun styleChoice(choice: CompoundButton, isRow: Boolean, isAfter: Boolean, res: Resources) {
        choice.setButtonDrawable(null)
        choice.gravity = Gravity.CENTER
        val buttonHeight = res.getDimensionPixelSize(R.dimen.modern_edit_dialog_button_height)
        choice.minHeight = buttonHeight
        choice.minimumHeight = buttonHeight
        val paddingH = res.getDimensionPixelSize(R.dimen.modern_edit_dialog_field_padding_h)
        choice.setPaddingRelative(paddingH, 0, paddingH, 0)
        choice.setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(R.dimen.modern_edit_dialog_choice_size))
        choice.typeface = Typeface.DEFAULT_BOLD

        val background = StateListDrawable()
        background.addState(intArrayOf(android.R.attr.state_focused), roundedRect(pill, corner, 0, 0))
        background.addState(intArrayOf(), roundedRect(surface10, corner, 0, 0))
        choice.background = background
        ViewCompat.setBackgroundTintList(choice, null)
        val text = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_focused), intArrayOf()),
            intArrayOf(onPill, primary),
        )
        choice.setTextColor(text)
        val dp = res.displayMetrics.density
        val checkSize = (CHECK_SIZE_DP * dp).roundToInt()
        val checkGap = (CHECK_GAP_DP * dp).roundToInt()
        val check = ContextCompat.getDrawable(choice.context, R.drawable.modern_ic_check)
        val checkState = StateListDrawable()

        if (check != null) {
            checkState.addState(intArrayOf(android.R.attr.state_checked), check.mutate())
        }

        checkState.addState(intArrayOf(), ColorDrawable(Color.TRANSPARENT))
        checkState.setBounds(0, 0, checkSize, checkSize)
        TextViewCompat.setCompoundDrawablesRelative(choice, checkState, null, null, null)
        TextViewCompat.setCompoundDrawableTintList(choice, text)
        choice.compoundDrawablePadding = checkGap
        choice.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            centerWithStartIcon(v as TextView, checkSize + checkGap, paddingH)
        }

        if (isRow && choice.layoutParams is LinearLayout.LayoutParams) {
            val params = choice.layoutParams as LinearLayout.LayoutParams
            params.width = 0
            params.weight = 1f
            params.height = buttonHeight
            params.marginStart = if (isAfter) res.getDimensionPixelSize(R.dimen.modern_edit_dialog_button_gap) else 0
            choice.layoutParams = params
        }
    }

    private fun styleText(text: TextView, res: Resources) {
        text.setTextColor(secondary)
        text.setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(R.dimen.modern_edit_dialog_text_size))
        text.setPaddingRelative(0, 0, 0, 0)
    }

    companion object {
        const val CHECK_SIZE_DP = 14f
        const val CHECK_GAP_DP = 6f

        @JvmStatic
        fun ofScheme(context: Context): ModernDialogLook {
            val scheme = ModernColorScheme.schemeThemed(context)
            return ModernDialogLook(
                context,
                ModernColorScheme.isLight(context),
                ModernColorScheme.accent(scheme),
                ModernColorScheme.shelfBackground(scheme),
                R.dimen.modern_edit_dialog_width,
            )
        }

        @JvmStatic
        fun centerWithStartIcon(view: TextView, icon: Int, minPadding: Int) {
            val width = view.width
            if (width == 0) {
                return
            }

            val content = icon + Layout.getDesiredWidth(view.text, view.paint)
            val side = max(minPadding, floor((width - content) / 2f).toInt() - 1)

            if (view.paddingStart != side || view.paddingEnd != side) {
                view.setPaddingRelative(side, view.paddingTop, side, view.paddingBottom)
            }
        }

        private fun byFocus(focused: Drawable, other: Drawable): StateListDrawable {
            val states = StateListDrawable()
            states.addState(intArrayOf(android.R.attr.state_focused), focused)
            states.addState(intArrayOf(), other)
            return states
        }

        private fun byFocus(focused: Int, other: Int): ColorStateList {
            return ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_focused), intArrayOf()),
                intArrayOf(focused, other),
            )
        }

        private fun roundedRect(fill: Int, radius: Float, strokeWidth: Int, strokeColor: Int): GradientDrawable {
            val drawable = GradientDrawable()
            drawable.cornerRadius = radius
            drawable.setColor(fill)

            if (strokeWidth > 0 && strokeColor != 0) {
                drawable.setStroke(strokeWidth, strokeColor)
            }

            return drawable
        }
    }
}
