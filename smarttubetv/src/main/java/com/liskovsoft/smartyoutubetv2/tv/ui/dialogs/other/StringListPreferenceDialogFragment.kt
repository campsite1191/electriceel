package com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import androidx.recyclerview.widget.RecyclerView
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.preference.LeanbackListPreferenceDialogFragment
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil

class StringListPreferenceDialogFragment : LeanbackListPreferenceDialogFragment() {
    private var isTransparent = false

    override fun onCreateAdapter(): RecyclerView.Adapter<LeanbackListPreferenceDialogFragment.ViewHolder> {
        return AdapterMultiStrings(mEntries, mEntryValues, mInitialSelections)
    }

    @Nullable
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = super.onCreateView(inflater, container, savedInstanceState)

        if (isTransparent && view != null) {
            ViewUtil.enableTransparentDialog(activity, view)
        }

        return view
    }

    fun enableTransparent(enable: Boolean) {
        isTransparent = enable
    }

    inner class AdapterMultiStrings(
        entries: Array<CharSequence>,
        entryValues: Array<CharSequence>,
        initialSelections: Set<String>
    ) : AdapterMulti(entries, entryValues, initialSelections) {
        @NonNull
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LeanbackListPreferenceDialogFragment.ViewHolder {
            val inflater = LayoutInflater.from(parent.context)
            val view = inflater.inflate(R.layout.dialog_list_preference_item_multi, parent, false)
            return LeanbackListPreferenceDialogFragment.ViewHolder(view, this)
        }

        override fun onBindViewHolder(holder: LeanbackListPreferenceDialogFragment.ViewHolder, position: Int) {
            holder.widgetView.isChecked = mSelections.contains(mEntryValues[position].toString())
            holder.titleView.text = mEntries[position]
        }
    }

    companion object {
        @JvmStatic
        fun newInstanceStringList(key: String?): StringListPreferenceDialogFragment {
            val args = Bundle(1)
            args.putString(ARG_KEY, key)

            val fragment = StringListPreferenceDialogFragment()
            fragment.arguments = args

            return fragment
        }
    }
}
