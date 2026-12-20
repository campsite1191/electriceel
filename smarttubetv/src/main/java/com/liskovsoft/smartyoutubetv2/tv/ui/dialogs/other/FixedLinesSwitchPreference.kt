package com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other

import android.content.Context
import android.text.TextUtils
import android.widget.TextView
import androidx.preference.PreferenceViewHolder
import androidx.preference.SwitchPreference

/**
 * A switch whose description takes exactly a number of lines, cut with "…" past them: the row keeps its height whatever the
 * text, so the rows below it never move when the text changes, e.g. a status (see OptionItem.setSummaryLines)
 */
class FixedLinesSwitchPreference(context: Context, private val lines: Int) : SwitchPreference(context) {
    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)

        val summary = holder.findViewById(android.R.id.summary) as? TextView

        if (summary != null) {
            summary.minLines = lines
            summary.maxLines = lines
            summary.ellipsize = TextUtils.TruncateAt.END
        }
    }
}
