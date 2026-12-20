package com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.Nullable
import androidx.leanback.widget.VerticalGridView
import androidx.preference.DialogPreference
import androidx.preference.ListPreference
import androidx.recyclerview.widget.RecyclerView
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.preference.LeanbackListPreferenceDialogFragment
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil

class RadioListPreferenceDialogFragment : LeanbackListPreferenceDialogFragment() {
    private var isTransparent = false

    override fun onCreateAdapter(): RecyclerView.Adapter<LeanbackListPreferenceDialogFragment.ViewHolder> {
        return AdapterRadio(mEntries, mEntryValues, mInitialSelection)
    }

    /**
     * MOD: Set focus on selected radio item
     */
    @Nullable
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = super.onCreateView(inflater, container, savedInstanceState)

        if (view != null) {
            if (isTransparent) {
                ViewUtil.enableTransparentDialog(activity, view)
            }

            val verticalGridView = view.findViewById<VerticalGridView>(android.R.id.list)
            if (verticalGridView != null) {
                // Unless a row is focused (see setFocusedValue)
                if (verticalGridView.selectedPosition <= 0) {
                    verticalGridView.scrollToPosition(findSelectedPosition())
                }
            }
        }

        return view
    }

    fun enableTransparent(enable: Boolean) {
        isTransparent = enable
    }

    private fun findSelectedPosition(): Int {
        val entryValues = mEntryValues ?: return 0

        for (i in entryValues.indices) {
            if (entryValues[i] == mInitialSelection) {
                return i
            }
        }

        // None chosen (e.g. a saved HDR preset now hidden): the first entry that takes focus. A note above it can't, and the
        // grid gives focus to the one at this position only (see GridLayoutManager#gridOnRequestFocusInDescendantsAligned).
        val preference = preference

        if (preference is RadioListPreference) {
            for (i in entryValues.indices) {
                if (!preference.isNote(entryValues[i].toString())) {
                    return i
                }
            }
        }

        return 0
    }

    /**
     * MOD: Don't exit from dialog after selection has been set
     */
    inner class AdapterRadio(
        entries: Array<CharSequence>,
        entryValues: Array<CharSequence>,
        selectedValue: CharSequence?
    ) : AdapterSingle(entries, entryValues, selectedValue) {
        override fun onItemClick(viewHolder: LeanbackListPreferenceDialogFragment.ViewHolder) {
            val index = viewHolder.bindingAdapterPosition
            if (index == RecyclerView.NO_POSITION || isDisabled(index) || isNote(index)) {
                return
            }
            val entry = mEntryValues[index]
            val preference = preference as? ListPreference
            if (index >= 0 && preference != null) {
                val value = mEntryValues[index].toString()
                if (preference.callChangeListener(value)) {
                    preference.value = value
                    mSelectedValue = entry
                }
            }

            notifyDataSetChanged()
        }
    }

    companion object {
        @JvmStatic
        fun newInstanceSingle(key: String?): RadioListPreferenceDialogFragment {
            val args = Bundle(1)
            args.putString(ARG_KEY, key)

            val fragment = RadioListPreferenceDialogFragment()
            fragment.arguments = args

            return fragment
        }
    }
}
