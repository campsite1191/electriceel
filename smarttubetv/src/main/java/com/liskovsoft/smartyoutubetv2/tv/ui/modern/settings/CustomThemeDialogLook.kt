package com.liskovsoft.smartyoutubetv2.tv.ui.modern.settings

import android.content.Context
import android.content.res.Resources
import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DimenRes
import androidx.appcompat.app.AlertDialog
import com.liskovsoft.smartyoutubetv2.common.prefs.CustomTheme
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.dialogs.ModernDialogLook
import java.util.regex.Pattern

/**
 * The custom theme editor's text dialogs in the modern look.
 */
class CustomThemeDialogLook(
    context: Context,
    @DimenRes width: Int,
    private val showsCodeParts: Boolean,
    private val opensKeyboard: Boolean,
) : ModernDialogLook(
    context,
    ModernColorScheme.isLight(context),
    ModernColorScheme.accent(ModernColorScheme.schemeThemed(context)),
    ModernColorScheme.shelfBackground(ModernColorScheme.schemeThemed(context)),
    width,
) {
    override fun apply(dialog: AlertDialog, content: ViewGroup) {
        super.apply(dialog, content)

        val window = dialog.window
        if (opensKeyboard && window != null) {
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        }

        if (showsCodeParts) {
            content.addView(codeParts(dialog.context, content))
        }
    }

    override fun styleField(field: EditText, res: Resources) {
        super.styleField(field, res)
        field.setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
    }

    private fun codeParts(context: Context, content: ViewGroup): View {
        val inflater = LayoutInflater.from(context)
        val help = inflater.inflate(R.layout.custom_theme_code_parts, content, false)
        val about = help.findViewById<TextView>(R.id.custom_theme_code_about)
        about.setTextColor(textSecondary())
        val row = help.findViewById<LinearLayout>(R.id.custom_theme_code_parts)
        val parts = CODE_PARTS.matcher(CustomTheme.defaultTheme().encode())

        if (!parts.matches()) {
            return help
        }

        val gap = context.resources.getDimensionPixelSize(R.dimen.custom_theme_dialog_code_part_gap)

        for (i in CODE_PART_LABELS.indices) {
            val part = inflater.inflate(R.layout.custom_theme_code_part, row, false)
            val text = part.findViewById<TextView>(R.id.custom_theme_code_part)
            text.text = parts.group(i + 1)
            text.setTextColor(textPrimary())
            part.findViewById<View>(R.id.custom_theme_code_part_line).setBackgroundColor(textPrimary())
            val label = part.findViewById<TextView>(R.id.custom_theme_code_part_label)
            label.setText(CODE_PART_LABELS[i])
            label.setTextColor(textSecondary())

            if (i > 0) {
                (part.layoutParams as ViewGroup.MarginLayoutParams).marginStart = gap
            }

            row.addView(part)
        }

        return help
    }

    companion object {
        private val CODE_PARTS = Pattern.compile("^([DL]:)(.+)(@\\d+)(%\\d+)$")
        private val CODE_PART_LABELS = intArrayOf(
            R.string.custom_theme_code_mode,
            R.string.custom_theme_code_colors,
            R.string.custom_theme_code_angle,
            R.string.custom_theme_code_intensity,
        )
    }
}
