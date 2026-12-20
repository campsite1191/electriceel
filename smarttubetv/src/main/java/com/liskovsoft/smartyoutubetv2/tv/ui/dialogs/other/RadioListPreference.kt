package com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other

import android.content.Context
import androidx.preference.ListPreference
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.BusyState
import java.util.HashMap
import java.util.HashSet

/**
 * A radio list with entries that are greyed out and can't be chosen, notes, a line of text, and entries with a spinner while
 * their work runs (see LeanbackListPreferenceDialogFragment.AdapterSingle)
 */
class RadioListPreference(context: Context) : ListPreference(context) {
    private val disabled = HashSet<String>() // entry values
    private val notes = HashSet<String>() // entry values shown as a line of text
    private val busyStates = HashMap<String, BusyState>() // entry values with a spinner while their state is busy
    private var summaryText: CharSequence? = null

    override fun setSummary(summary: CharSequence?) {
        summaryText = summary // Before super: it notifies the change, and a rebind reads getSummary()
        super.setSummary(summary)
    }

    /**
     * The summary as set. ListPreference runs it through String.format, so a value shown as the summary
     * (the modern skin's lists) with a % in it, such as the volume's "100%", threw while its row was bound
     * and the rows after it never showed.
     */
    override fun getSummary(): CharSequence? {
        return summaryText
    }

    fun setDisabled(entryValue: String) {
        disabled.add(entryValue)
    }

    fun isDisabled(entryValue: String): Boolean {
        return disabled.contains(entryValue)
    }

    /**
     * Only a line of text: it has no radio button and can't be focused or chosen (e.g. why the HDR formats are missing)
     */
    fun setNote(entryValue: String) {
        notes.add(entryValue)
    }

    fun isNote(entryValue: String): Boolean {
        return notes.contains(entryValue)
    }

    /**
     * A spinner at the end of the entry's row while the state is busy, e.g. "Subtitles disabled" while subtitles are looked for
     * (see OptionItem#getBusyState). Its room is kept while it isn't.
     */
    fun setBusyState(entryValue: String, state: BusyState) {
        busyStates[entryValue] = state
    }

    /**
     * Null for an entry without a spinner
     */
    fun getBusyState(entryValue: String): BusyState? {
        return busyStates[entryValue]
    }
}
