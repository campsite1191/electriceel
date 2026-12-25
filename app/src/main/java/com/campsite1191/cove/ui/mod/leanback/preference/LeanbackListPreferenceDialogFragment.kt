/*
 * Copyright (C) 2015 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License
 */

package com.campsite1191.cove.ui.mod.leanback.preference

import android.annotation.SuppressLint
import android.app.Fragment
import android.content.Context
import android.graphics.Rect
import android.net.Uri
import android.os.Bundle
import android.text.TextUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Checkable
import android.widget.TextView
import androidx.collection.ArraySet
import androidx.core.net.toUri
import androidx.core.view.OneShotPreDrawListener
import androidx.preference.DialogPreference
import androidx.preference.ListPreference
import androidx.preference.MultiSelectListPreference
import androidx.preference.Preference
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.campsite1191.cove.R
import com.campsite1191.cove.di.PlaybackEntryPoint
import com.campsite1191.cove.playback.models.ui.BusyState
import com.campsite1191.cove.ui.dialogs.other.DependentListPreference
import com.campsite1191.cove.ui.dialogs.other.RadioListPreference
import com.campsite1191.cove.ui.dialogs.other.StringListPreference
import com.campsite1191.cove.ui.mod.clickable.LineMovementMethod
import com.campsite1191.cove.ui.mod.clickable.LinkifyCompat
import com.campsite1191.cove.ui.mod.clickable.LinkifyCompat.LinkifyClickHandler
import com.campsite1191.cove.util.Utils
import kotlin.properties.Delegates

open class LeanbackListPreferenceDialogFragment : Fragment() {

    private var preferenceValue: Preference? = null

    private var multi = false
    protected var entriesValue: Array<CharSequence> by Delegates.notNull()
    protected var entryValuesValue: Array<CharSequence> by Delegates.notNull()
    private var dialogTitleValue: CharSequence? = null
    private var dialogMessageValue: CharSequence? = null

    /**
     * The addresses and time codes of the message are links (see StringListPreference#isLinkified)
     */
    private var isMessageLinkified = true
    private var dialogLayoutRes = 0
    protected var initialSelectionsValue: Set<String> by Delegates.notNull()
    protected var initialSelection: String? = null

    /**
     * MOD: the value of the row focused when the list opens (e.g. a setting the settings search opens), null for the first
     */
    private var focusedValue: String? = null

    init {
        LeanbackPreferenceFragmentTransitionHelperApi21.addTransitions(this)
    }

    // MOD: Fix Android 9 error by allowing null fragments
    // Target fragment doesn't belongs to this fragment manager
    override fun setTargetFragment(fragment: Fragment?, requestCode: Int) {
        // NOP
    }

    fun updatePreference(pref: Preference?) {
        preferenceValue = pref
    }

    // MOD: allow use this fragment without target fragment
    val preference: DialogPreference?
        get() = preferenceValue as? DialogPreference

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (savedInstanceState == null) {
            val preference = requireNotNull(this.preference)
            dialogTitleValue = preference.dialogTitle
            dialogMessageValue = preference.dialogMessage
            isMessageLinkified = preference !is StringListPreference || preference.isLinkified
            dialogLayoutRes = preference.dialogLayoutResource

            when (preference) {
                is ListPreference -> {
                    multi = false
                    entriesValue = preference.entries
                    entryValuesValue = preference.entryValues
                    initialSelection = preference.value
                }

                is MultiSelectListPreference -> {
                    multi = true
                    entriesValue = preference.entries
                    entryValuesValue = preference.entryValues
                    initialSelectionsValue = preference.values
                }

                else -> throw IllegalArgumentException(
                    "Preference must be a ListPreference or " +
                        "MultiSelectListPreference"
                )
            }
        } else {
            dialogTitleValue = savedInstanceState.getCharSequence(SAVE_STATE_TITLE)
            dialogMessageValue = savedInstanceState.getCharSequence(SAVE_STATE_MESSAGE)
            isMessageLinkified = savedInstanceState.getBoolean(SAVE_STATE_IS_MESSAGE_LINKIFIED, true)
            multi = savedInstanceState.getBoolean(SAVE_STATE_IS_MULTI)
            entriesValue = requireNotNull(savedInstanceState.getCharSequenceArray(SAVE_STATE_ENTRIES))
            entryValuesValue = requireNotNull(savedInstanceState.getCharSequenceArray(SAVE_STATE_ENTRY_VALUES))
            if (multi) {
                val initialSelections = savedInstanceState.getStringArray(
                    SAVE_STATE_INITIAL_SELECTIONS
                )
                val selections = ArraySet<String>(initialSelections?.size ?: 0)
                if (initialSelections != null) {
                    selections.addAll(initialSelections.toList())
                }
                initialSelectionsValue = selections
            } else {
                initialSelection = savedInstanceState.getString(SAVE_STATE_INITIAL_SELECTION)
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putCharSequence(SAVE_STATE_TITLE, dialogTitleValue)
        outState.putCharSequence(SAVE_STATE_MESSAGE, dialogMessageValue)
        outState.putBoolean(SAVE_STATE_IS_MESSAGE_LINKIFIED, isMessageLinkified)
        outState.putBoolean(SAVE_STATE_IS_MULTI, multi)
        outState.putCharSequenceArray(SAVE_STATE_ENTRIES, entriesValue)
        outState.putCharSequenceArray(SAVE_STATE_ENTRY_VALUES, entryValuesValue)
        if (multi) {
            outState.putStringArray(SAVE_STATE_INITIAL_SELECTIONS, initialSelectionsValue.toTypedArray())
        } else {
            outState.putString(SAVE_STATE_INITIAL_SELECTION, initialSelection)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.dialog_list_preference_fragment, container, false)
        val list = view.findViewById<RecyclerView>(android.R.id.list)

        list.layoutManager = AlignedLinearLayoutManager(view.context)
        list.adapter = onCreateAdapter()

        // MOD: a row focused (see setFocusedValue)
        val focused = findPosition(focusedValue)

        if (focused >= 0) {
            scrollToAndFocus(focused)
        } else {
            OneShotPreDrawListener.add(list) { if (!focusFirstRow(list)) list.requestFocus() }
        }

        val title = dialogTitleValue
        if (!TextUtils.isEmpty(title)) {
            val titleView = view.findViewById<TextView>(R.id.decor_title)
            titleView.setText(title)
        }

        val message = dialogMessageValue
        if (!TextUtils.isEmpty(message)) {
            val messageView = view.findViewById<TextView>(android.R.id.message)

            // Modified. Make textView focusable and clickable.
            // messageView.setAutoLinkMask(Linkify.WEB_URLS);
            // messageView.setMovementMethod(LinkMovementMethod.getInstance()); // allow to move if no links in desc
            // messageView.setLinksClickable(true); // NOTE: don't prevent click actions

            messageView.setFocusable(true)
            messageView.setVisibility(View.VISIBLE)
            messageView.setText(message)
            // A line at a time, the top one whole. Kept by LinkifyCompat: it's a LinkMovementMethod.
            messageView.setMovementMethod(LineMovementMethod.instanceValue)

            // None: nothing is linked (see StringListPreference#isLinkified)
            val linkMask = if (isMessageLinkified) LinkifyCompat.WEB_URLS or LinkifyCompat.TIME_CODES else 0

            LinkifyCompat.addLinks(
                messageView,
                linkMask,
                object : LinkifyClickHandler {
                    private val context: Context = messageView.context

                    override fun onUrlClick(link: String) {
                        // Can't handle all intents internally (e.g. channel url)
                        // Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(link));
                        // intent.setClass(context, SplashActivity.class);
                        //
                        // if (intent.resolveActivity(context.getPackageManager()) != null) {
                        //    context.startActivity(intent);
                        // } else {
                        //    Utils.showMultiChooser(context, Uri.parse(link));
                        // }

                        Utils.openUrlInternally(context, link.toUri())
                    }

                    override fun onTimeClick(timeCode: String) {
                        PlaybackEntryPoint.from(context).updatePosition(timeCode)
                    }
                }
            )

            // Modified. Remove other views.
            val parent = list.parent as ViewGroup
            parent.removeView(list)
        }

        return view
    }

    /**
     * The first row that takes the focus, as a grid's requestFocus does: a note row can't
     */
    private fun focusFirstRow(list: RecyclerView): Boolean {
        for (i in 0 until list.childCount) {
            val child = list.getChildAt(i)

            if (child.isFocusable && child.requestFocus()) {
                return true
            }
        }

        return false
    }

    open fun onCreateAdapter(): RecyclerView.Adapter<ViewHolder> {
        // final DialogPreference preference = getPreference();
        return if (multi) {
            AdapterMulti(entriesValue, entryValuesValue, initialSelectionsValue)
        } else {
            AdapterSingle(entriesValue, entryValuesValue, initialSelection)
        }
    }

    /**
     * MOD: the preference's values changed under the list shown (see AppPreferenceManager#refreshStates): its checks take them,
     * in place, the focus where it is
     */
    fun refreshSelections() {
        val list = view?.findViewById<RecyclerView>(android.R.id.list)
        val adapter = list?.adapter
        val preference = preference

        if (adapter is AdapterMulti && preference is MultiSelectListPreference) {
            adapter.updateSelections(preference.values)
        } else if (adapter is AdapterSingle && preference is ListPreference) {
            adapter.updateSelectedValue(preference.value)
        }
    }

    /**
     * MOD: the row of this value has the focus when the list opens
     */
    fun updateFocusedValue(value: String?) {
        focusedValue = value
    }

    /**
     * MOD: whether a row was given the focus when the list opened (see setFocusedValue)
     */
    protected fun hasFocusedRow(): Boolean = findPosition(focusedValue) > 0

    /**
     * MOD: the row whose value it is, -1 when none is
     */
    protected open fun findPosition(value: String?): Int {
        if (value == null) {
            return -1
        }

        for (i in entryValuesValue.indices) {
            if (value.contentEquals(entryValuesValue[i])) {
                return i
            }
        }

        return -1
    }

    /**
     * MOD: the row at this place takes the focus, once it's laid out (see ReorderListPreferenceDialogFragment)
     */
    protected fun scrollToAndFocus(position: Int) {
        val list = view?.findViewById<RecyclerView>(android.R.id.list) ?: return

        list.scrollToPosition(position)
        OneShotPreDrawListener.add(list) {
            list.findViewHolderForAdapterPosition(position)?.itemView?.requestFocus()
        }
    }

    open inner class AdapterSingle(
        private val entries: Array<CharSequence>,
        private val entryValues: Array<CharSequence>,
        protected var selectedValueValue: CharSequence?
    ) : RecyclerView.Adapter<ViewHolder>(),
        ViewHolder.OnItemClickListener {

        /**
         * MOD: the spinners of the rows with a state (see RadioListPreference#setBusyState) are shown or hidden in place as their
         * work starts and ends, the rows not bound again (which would fade them out and in). Held here: the states hold it weakly.
         */
        private val onBusyChange = { showBusy() }
        private var recyclerViewValue: RecyclerView? = null

        override fun onAttachedToRecyclerView(recyclerView: RecyclerView) {
            super.onAttachedToRecyclerView(recyclerView)
            recyclerViewValue = recyclerView
        }

        override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) {
            super.onDetachedFromRecyclerView(recyclerView)
            recyclerViewValue = null
        }

        /**
         * MOD: see refreshSelections
         */
        fun updateSelectedValue(value: CharSequence?) {
            selectedValueValue = value
            notifyItemRangeChanged(0, itemCount)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val inflater = LayoutInflater.from(parent.context)
            // MOD: note rows (see RadioListPreference)
            val view = inflater.inflate(
                when (viewType) {
                    VIEW_TYPE_NOTE -> R.layout.dialog_list_preference_item_radio_note
                    VIEW_TYPE_RADIO_BUSY -> R.layout.dialog_list_preference_item_radio_busy
                    else -> R.layout.leanback_list_preference_item_single
                },
                parent,
                false
            )
            return ViewHolder(view, this)
        }

        override fun getItemViewType(position: Int): Int = if (isNote(position)) {
            VIEW_TYPE_NOTE
        } else if (getBusyState(position) != null) {
            VIEW_TYPE_RADIO_BUSY
        } else {
            VIEW_TYPE_RADIO
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            holder.widgetView.isChecked = entryValues[position] == selectedValueValue
            holder.titleView.text = entries[position]
            holder.itemView.alpha = if (isDisabled(position)) DISABLED_ALPHA else 1f

            val busyState = getBusyState(position)

            if (busyState != null) {
                busyState.addListener(onBusyChange)
                showBusy(holder.itemView, busyState)
            }
        }

        /**
         * MOD: the spinner of the entry, null for none (see RadioListPreference#setBusyState)
         */
        protected open fun getBusyState(position: Int): BusyState? {
            val preference = preference

            return if (preference is RadioListPreference) {
                preference.getBusyState(entryValues[position].toString())
            } else {
                null
            }
        }

        /**
         * MOD: the rows shown take the states of their work, in place
         */
        private fun showBusy() {
            val list = recyclerViewValue ?: return

            for (i in 0 until list.childCount) {
                val holder = list.getChildViewHolder(list.getChildAt(i))
                val position = holder.adapterPosition
                val busyState = if (position != RecyclerView.NO_POSITION) getBusyState(position) else null

                if (busyState != null) {
                    showBusy(holder.itemView, busyState)
                }
            }
        }

        private fun showBusy(row: View, busyState: BusyState) {
            val spinner = row.findViewById<View>(R.id.preference_busy)

            if (spinner != null) {
                spinner.visibility = if (busyState.isBusy()) View.VISIBLE else View.INVISIBLE
            }
        }

        /**
         * MOD: greyed out and can't be chosen (see RadioListPreference)
         */
        protected open fun isDisabled(position: Int): Boolean {
            val preference = preference

            return preference is RadioListPreference && preference.isDisabled(entryValues[position].toString())
        }

        /**
         * MOD: a line of text, it can't be chosen (see RadioListPreference)
         */
        protected open fun isNote(position: Int): Boolean {
            val preference = preference

            return preference is RadioListPreference && preference.isNote(entryValues[position].toString())
        }

        override fun getItemCount(): Int = entries.size

        override fun onItemClick(viewHolder: ViewHolder) {
            val index = viewHolder.adapterPosition
            if (index == RecyclerView.NO_POSITION || isDisabled(index) || isNote(index)) {
                return
            }
            val entry = entryValues[index]
            val listPreference = preference as ListPreference
            if (index >= 0) {
                val value = entryValues[index].toString()
                if (listPreference.callChangeListener(value)) {
                    listPreference.value = value
                    selectedValueValue = entry
                }
            }

            fragmentManager.popBackStack()
            notifyDataSetChanged()
        }
    }

    open inner class AdapterMulti(
        private val entries: Array<CharSequence>,
        private val entryValues: Array<CharSequence>,
        initialSelections: Set<String>
    ) : RecyclerView.Adapter<ViewHolder>(),
        ViewHolder.OnItemClickListener {

        protected val selectionsValue: MutableSet<String> = HashSet(initialSelections)

        /**
         * MOD: see refreshSelections
         */
        fun updateSelections(selections: Set<String>) {
            selectionsValue.clear()
            selectionsValue.addAll(selections)
            notifyItemRangeChanged(0, itemCount)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val inflater = LayoutInflater.from(parent.context)
            // MOD: switch, menu, radio, note, separator and label rows (see DependentListPreference)
            val layoutResId = when (viewType) {
                VIEW_TYPE_NOTE -> R.layout.dialog_list_preference_item_note

                VIEW_TYPE_SEPARATOR -> R.layout.dialog_list_preference_item_separator

                VIEW_TYPE_LABEL -> R.layout.dialog_list_preference_item_label

                VIEW_TYPE_SWITCH -> R.layout.dialog_list_preference_item_switch

                VIEW_TYPE_MENU -> R.layout.dialog_list_preference_item_menu

                // The checkbox row with a radio button
                VIEW_TYPE_RADIO -> R.layout.leanback_list_preference_item_single

                else -> R.layout.leanback_list_preference_item_multi
            }
            val view = inflater.inflate(layoutResId, parent, false)
            return ViewHolder(view, this)
        }

        override fun getItemViewType(position: Int): Int {
            val preference = preference

            if (preference !is DependentListPreference) {
                return VIEW_TYPE_CHECKBOX
            }

            val entryValue = entryValues[position].toString()

            if (preference.isNote(entryValue)) {
                return VIEW_TYPE_NOTE
            }

            if (preference.isSeparator(entryValue)) {
                return VIEW_TYPE_SEPARATOR
            }

            if (preference.isLabel(entryValue)) {
                return VIEW_TYPE_LABEL
            }

            if (preference.isMenu(entryValue)) {
                return VIEW_TYPE_MENU
            }

            if (preference.isRadio(entryValue)) {
                return VIEW_TYPE_RADIO
            }

            return if (preference.isToggle(entryValue)) VIEW_TYPE_SWITCH else VIEW_TYPE_CHECKBOX
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            // MOD: a separator is only a line, it has no checkbox or title
            if (getItemViewType(position) == VIEW_TYPE_SEPARATOR) {
                return
            }
            // MOD: a label is only a title, it has no checkbox
            if (getItemViewType(position) == VIEW_TYPE_LABEL) {
                holder.titleView.text = entries[position]
                return
            }
            holder.widgetView.isChecked = selectionsValue.contains(entryValues[position].toString())
            holder.titleView.text = entries[position]
            // MOD: grey out entries that depend on another checked entry
            holder.itemView.alpha = if (isDisabled(position)) DISABLED_ALPHA else 1f
        }

        private fun isDisabled(position: Int): Boolean {
            val preference = preference

            return preference is DependentListPreference &&
                preference.isDisabled(entryValues[position].toString(), selectionsValue)
        }

        override fun getItemCount(): Int = entries.size

        override fun onItemClick(viewHolder: ViewHolder) {
            val index = viewHolder.adapterPosition
            if (index == RecyclerView.NO_POSITION || isDisabled(index) ||
                getItemViewType(index) == VIEW_TYPE_NOTE ||
                getItemViewType(index) == VIEW_TYPE_SEPARATOR ||
                getItemViewType(index) == VIEW_TYPE_LABEL
            ) {
                return
            }
            val entry = entryValues[index].toString()
            val preference = preference
            // MOD: a menu entry is never checked (see DependentListPreference)
            if (preference is DependentListPreference && preference.isMenu(entry)) {
                preference.openMenu(entry)
                return
            }
            // MOD: kept to back out an "All" entry too (see DependentListPreference)
            val previousSelections = HashSet(selectionsValue)
            if (selectionsValue.contains(entry)) {
                selectionsValue.remove(entry)
            } else {
                selectionsValue.add(entry)
            }
            if (preference is DependentListPreference) {
                preference.updateSelectAll(entry, selectionsValue)
            }
            val multiSelectListPreference = preference as MultiSelectListPreference?
            // Pass copies of the set to callChangeListener and setValues to avoid mutations
            // MOD: npe fix
            if (multiSelectListPreference != null &&
                multiSelectListPreference.callChangeListener(HashSet(selectionsValue))
            ) {
                // MOD: uncheck the radio entries only now, the listener tells the change by the one new entry
                if (preference is DependentListPreference && selectionsValue.contains(entry)) {
                    selectionsValue.removeAll(preference.getRadio(entry))
                }
                multiSelectListPreference.values = HashSet(selectionsValue)
                initialSelectionsValue = selectionsValue
            } else {
                // Change refused, back it out
                selectionsValue.clear()
                selectionsValue.addAll(previousSelections)
            }

            notifyDataSetChanged()
        }
    }

    open class ViewHolder(view: View, private val listener: OnItemClickListener) :
        RecyclerView.ViewHolder(view),
        View.OnClickListener {

        interface OnItemClickListener {
            fun onItemClick(viewHolder: ViewHolder)
        }

        val widgetView: Checkable = view.findViewById(R.id.button)
        val titleView: TextView = view.findViewById(android.R.id.title)
        val container: ViewGroup = view.findViewById(R.id.container)

        init {
            container.setOnClickListener(this)
        }

        override fun onClick(v: View) {
            listener.onItemClick(this)
        }
    }

    /**
     * A list of rows for the remote: the row focused is kept in sight, aligned to the window's edge when the list scrolls
     * to it (as the grid's WINDOW_ALIGN_BOTH_EDGE and FOCUS_SCROLL_ALIGNED did).
     */
    private class AlignedLinearLayoutManager(context: Context) : LinearLayoutManager(context) {
        override fun requestChildRectangleOnScreen(
            recyclerView: RecyclerView,
            child: View,
            rectangle: Rect,
            immediate: Boolean
        ): Boolean {
            val top = child.top + rectangle.top
            val bottom = child.top + rectangle.bottom
            val windowTop = recyclerView.paddingTop
            val windowBottom = recyclerView.height - recyclerView.paddingBottom
            val delta = when {
                top < windowTop -> top - windowTop
                bottom > windowBottom -> bottom - windowBottom
                else -> 0
            }

            if (delta == 0) {
                return false
            }

            recyclerView.scrollBy(0, delta)

            return true
        }
    }

    companion object {
        private const val SAVE_STATE_IS_MULTI =
            "LeanbackListPreferenceDialogFragment.isMulti"
        private const val SAVE_STATE_ENTRIES = "LeanbackListPreferenceDialogFragment.entries"
        private const val SAVE_STATE_ENTRY_VALUES =
            "LeanbackListPreferenceDialogFragment.entryValues"
        private const val SAVE_STATE_TITLE = "LeanbackListPreferenceDialogFragment.title"
        private const val SAVE_STATE_MESSAGE = "LeanbackListPreferenceDialogFragment.message"
        private const val SAVE_STATE_IS_MESSAGE_LINKIFIED =
            "LeanbackListPreferenceDialogFragment.isMessageLinkified"
        private const val SAVE_STATE_INITIAL_SELECTIONS =
            "LeanbackListPreferenceDialogFragment.initialSelections"
        private const val SAVE_STATE_INITIAL_SELECTION =
            "LeanbackListPreferenceDialogFragment.initialSelection"

        private const val DISABLED_ALPHA = 0.4f // MOD: see DependentListPreference
        private const val VIEW_TYPE_CHECKBOX = 0
        private const val VIEW_TYPE_SWITCH = 1
        private const val VIEW_TYPE_MENU = 2
        private const val VIEW_TYPE_RADIO = 3
        private const val VIEW_TYPE_NOTE = 4
        private const val VIEW_TYPE_SEPARATOR = 5
        private const val VIEW_TYPE_LABEL = 6
        private const val VIEW_TYPE_RADIO_BUSY = 7 // MOD: see RadioListPreference#setBusyState

        const val ARG_KEY = "key"

        fun newInstanceSingle(key: String): LeanbackListPreferenceDialogFragment {
            val args = Bundle(1)
            args.putString(ARG_KEY, key)

            val fragment = LeanbackListPreferenceDialogFragment()
            fragment.arguments = args

            return fragment
        }

        fun newInstanceMulti(key: String): LeanbackListPreferenceDialogFragment {
            val args = Bundle(1)
            args.putString(ARG_KEY, key)

            val fragment = LeanbackListPreferenceDialogFragment()
            fragment.arguments = args

            return fragment
        }
    }
}
