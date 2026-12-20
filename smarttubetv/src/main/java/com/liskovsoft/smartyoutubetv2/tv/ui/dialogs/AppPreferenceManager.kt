package com.liskovsoft.smartyoutubetv2.tv.ui.dialogs

import android.content.Context
import android.text.TextUtils
import androidx.preference.DialogPreference
import androidx.preference.ListPreference
import androidx.preference.MultiSelectListPreference
import androidx.preference.Preference
import androidx.preference.SwitchPreference
import androidx.preference.TwoStatePreference
import com.liskovsoft.sharedutils.helpers.MessageHelpers
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionCategory
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem
import com.liskovsoft.smartyoutubetv2.common.utils.Utils
import com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other.ButtonPreference
import com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other.ChatPreference
import com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other.CommentsPreference
import com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other.DependentListPreference
import com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other.FixedLinesSwitchPreference
import com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other.RadioListPreference
import com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other.ReorderListPreference
import com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other.StringListPreference
import java.util.ArrayList
import java.util.Collections
import java.util.HashMap
import java.util.HashSet
import java.util.LinkedHashMap

class AppPreferenceManager @JvmOverloads constructor(
    private val context: Context,
    private val onChange: Runnable? = null
) {
    // A switch or a radio option -> the preferences that are enabled only while it's on (see OptionItem.setRequired)
    private val dependents = HashMap<OptionItem, MutableList<Preference>>()
    // A preference -> the items it requires, any one of them enables it
    private val requirements = HashMap<Preference, Array<OptionItem>>()
    // The current value of a list under its title
    private val showValues: Boolean
    // The preferences whose summary is their value, not a summary of their own
    private val valueSummaries = HashSet<Preference>()
    /**
     * The preference built for each category, to show its items' states again (see refreshStates)
     */
    private val built = LinkedHashMap<OptionCategory, Preference>()

    class ListPreferenceData @JvmOverloads constructor(
        @JvmField val entries: Array<CharSequence?>,
        @JvmField val values: Array<CharSequence?>,
        @JvmField val defaultValue: String?,
        @JvmField val defaultValues: Set<String>? = null
    )

    init {
        // A list of the settings shows its current value under its title
        showValues = true
    }

    fun createPreference(category: OptionCategory): Preference? {
        val pref = createPreferenceInt(category)
        bindRequiredSwitch(category, pref)

        if (pref != null) {
            built[category] = pref
        }

        return pref
    }

    /**
     * The items' states changed under the preferences built (see AppDialogPresenter.onSettingsSynced): each takes its items'
     * states again, in place, and so do the ones greyed out by them. A list shown over its preference reads them from it next
     * (see LeanbackListPreferenceDialogFragment#refreshSelections).
     */
    fun refreshStates() {
        for ((category, pref) in built) {
            val categoryOptions = category.options

            if (categoryOptions == null || categoryOptions.isEmpty()
                || pref is StringListPreference || pref is ReorderListPreference
            ) {
                continue // no states: texts and orders
            }

            if (pref is TwoStatePreference) {
                pref.isChecked = categoryOptions[0].isSelected()
            } else if (pref is MultiSelectListPreference) {
                pref.values = createListPreferenceData(categoryOptions).defaultValues

                if (category.type == OptionCategory.TYPE_CHECKBOX_LIST && valueSummaries.contains(pref)) {
                    pref.summary = selectedTitles(categoryOptions)
                }
            } else if (pref is ListPreference) {
                val value = createListPreferenceData(categoryOptions).defaultValue

                if (value != null) {
                    pref.value = value

                    if (valueSummaries.contains(pref)) {
                        pref.summary = titleOf(categoryOptions, value)
                    }
                }
            }
        }

        for ((pref, required) in requirements) {
            pref.isEnabled = isAnySelected(required, null, null)
        }
    }

    /**
     * Grey out a preference while none of the switches or radio options its items require is on.<br></br>
     * Checkbox lists keep their per item check instead.
     */
    private fun bindRequiredSwitch(category: OptionCategory, pref: Preference?) {
        val categoryOptions = category.options

        if (pref == null || category.type == OptionCategory.TYPE_CHECKBOX_LIST || categoryOptions == null || categoryOptions.isEmpty()) {
            return
        }

        val required = categoryOptions[0].getRequired()

        if (required == null || required.isEmpty() || required[0] == null) {
            return
        }

        requirements[pref] = required
        pref.isEnabled = isAnySelected(required, null, null)

        for (requiredItem in required) {
            val dependents = this.dependents.getOrPut(requiredItem) { ArrayList() }

            dependents.add(pref)
        }
    }

    /**
     * Re-check the preferences that require the changed items
     * @param radioOptions the radio list the change came from (its options keep a stale selection) or null
     * @param radioValue the newly selected radio option
     */
    private fun updateDependents(changedItems: List<OptionItem>, radioOptions: List<OptionItem>?, radioValue: Any?) {
        for (changedItem in changedItems) {
            val dependents = this.dependents[changedItem] ?: continue

            for (dependent in dependents) {
                dependent.isEnabled = isAnySelected(requirements[dependent], radioOptions, radioValue)
            }
        }
    }

    private fun createPreferenceInt(category: OptionCategory): Preference? {
        return when (category.type) {
            OptionCategory.TYPE_CHECKBOX_LIST -> createCheckedListPreference(category)
            OptionCategory.TYPE_RADIO_LIST -> createRadioListPreference(category)
            OptionCategory.TYPE_STRING_LIST -> createStringListPreference(category)
            OptionCategory.TYPE_REORDER_LIST -> createReorderListPreference(category)
            OptionCategory.TYPE_SINGLE_SWITCH -> createSwitchPreference(category)
            OptionCategory.TYPE_SINGLE_BUTTON -> createButtonPreference(category)
            OptionCategory.TYPE_LONG_TEXT -> createLongTextPreference(category)
            OptionCategory.TYPE_CHAT -> createChatPreference(category)
            OptionCategory.TYPE_COMMENTS -> createCommentsPreference(category)
            else -> throw IllegalStateException("Can't find matched preference for type: " + category.type)
        }
    }

    /**
     * The values are the places of the items: the listener gets them in the new order (see ReorderListPreferenceDialogFragment)
     */
    private fun createReorderListPreference(category: OptionCategory): Preference {
        val pref = ReorderListPreference(context)

        initDialogPreference(category, pref)

        val categoryOptions = category.options!!
        val size = categoryOptions.size
        val titles = arrayOfNulls<CharSequence>(size)
        val values = arrayOfNulls<CharSequence>(size)

        for (i in 0 until size) {
            titles[i] = categoryOptions[i].getTitle()
            values[i] = i.toString()
        }

        pref.entries = titles
        pref.entryValues = values

        pref.setOnPreferenceChangeListener { _, newValue ->
            val onReorder = category.onReorder
            if (onReorder != null && newValue is List<*>) {
                val items = ArrayList<OptionItem>()

                for (value in newValue) {
                    items.add(categoryOptions[value.toString().toInt()])
                }

                onReorder.onReorder(items)
            }

            true
        }

        return pref
    }

    private fun createStringListPreference(category: OptionCategory): Preference {
        val pref: MultiSelectListPreference = StringListPreference(context)

        initMultiSelectListPreference(category, pref)

        return pref
    }

    private fun createLongTextPreference(category: OptionCategory): Preference {
        val pref = StringListPreference(context)

        pref.dialogMessage = category.options!![0].getTitle()
        pref.isLinkified = category.isLinkified

        initMultiSelectListPreference(category, pref)

        return pref
    }

    private fun createChatPreference(category: OptionCategory): Preference {
        val pref = ChatPreference(context)

        val optionItem = category.options!![0]
        pref.chatReceiver = optionItem.getChatReceiver()

        initDialogPreference(category, pref)

        return pref
    }

    private fun createCommentsPreference(category: OptionCategory): Preference {
        val pref = CommentsPreference(context)

        val optionItem = category.options!![0]
        pref.commentsReceiver = optionItem.getCommentsReceiver()

        initDialogPreference(category, pref)
        // The line under the title (see CommentsPreferenceDialogFragment)
        pref.dialogMessage = category.subtitle

        return pref
    }

    fun createButtonPreference(category: OptionCategory): Preference? {
        var result: Preference? = null
        val categoryOptions = category.options

        if (categoryOptions != null && categoryOptions.size == 1) {
            val item = categoryOptions[0]
            val preference = ButtonPreference(context)
            preference.isPersistent = false
            preference.title = item.getTitle()
            // A second line in a smaller font, e.g. why the button is greyed out
            preference.summary = item.getDescription()
            // E.g. a channel's avatar
            item.getIconUrl()?.let { preference.setAvatarUrl(it) }
            // Changed while it's shown, e.g. a check's results as they come: the row's bound again, in place
            item.setOnDescriptionChange { preference.summary = item.getDescription() }
            // Its work running (e.g. Check for updates): a spinner at the end of the row
            item.getBusyState()?.let { preference.setBusyState(it) }
            preference.isEnabled = item.isEnabled()
            // A line of text (e.g. a server's address): in the colours of a row, but it can't be focused or pressed
            preference.isSelectable = !item.isNote()
            preference.setOnPreferenceClickListener {
                item.onSelect(true)
                true
            }

            result = preference
        }

        return result
    }

    fun createSwitchPreference(category: OptionCategory): Preference? {
        var result: Preference? = null
        val categoryOptions = category.options

        if (categoryOptions != null && categoryOptions.size == 1) {
            val item = categoryOptions[0]
            // A description in a fixed number of lines: the rows below don't move when it changes
            val preference: Preference = if (item.getSummaryLines() > 0) FixedLinesSwitchPreference(context, item.getSummaryLines())
            else SwitchPreference(context)
            preference.isPersistent = false
            preference.title = item.getTitle()
            // A second line in a smaller font, as on a button
            preference.summary = item.getDescription()
            // Changed while it's shown (e.g. a status): the row's bound again, in place, as a button's
            item.setOnDescriptionChange { preference.summary = item.getDescription() }
            preference.setDefaultValue(item.isSelected())
            preference.setOnPreferenceChangeListener { _, newValue ->
                item.onSelect(newValue as Boolean)

                updateDependents(Collections.singletonList(item), null, null)

                true
            }

            result = preference
        }

        return result
    }

    fun createRadioListPreference(category: OptionCategory): Preference {
        val pref = RadioListPreference(context)

        initSingleSelectListPreference(category, pref)

        for (item in category.options!!) {
            if (!item.isEnabled()) {
                pref.setDisabled(item.toString())
            }

            if (item.isNote()) {
                pref.setNote(item.toString())
            }

            item.getBusyState()?.let { pref.setBusyState(item.toString(), it) }
        }

        return pref
    }

    fun createCheckedListPreference(category: OptionCategory): Preference {
        val categoryOptions = category.options!!
        val pref: MultiSelectListPreference = if (hasDependentItems(category)) DependentListPreference(context)
        else MultiSelectListPreference(context)

        initMultiSelectListPreference(category, pref)

        if (pref is DependentListPreference) {
            for (item in categoryOptions) {
                item.getDisabledBy()?.let { pref.setDisabledBy(item.toString(), it.toString()) }

                if (!item.isEnabled()) {
                    pref.setDisabled(item.toString())
                }

                if (item.isNote()) {
                    pref.setNote(item.toString())
                }

                if (item.isSeparator()) {
                    pref.setSeparator(item.toString())
                }

                if (item.isLabel()) {
                    pref.setLabel(item.toString())
                }

                if (item.isMenu()) {
                    // Stays unchecked, the list tells a change by the checked state
                    pref.setMenu(item.toString()) { item.onSelect(false) }
                }

                if (item.isToggle()) {
                    pref.setToggle(item.toString())
                }

                val radio = item.getRadio()

                if (radio != null) {
                    val radioValues = HashSet<String>()

                    for (radioItem in radio) {
                        radioValues.add(radioItem.toString())
                    }

                    pref.setRadio(item.toString(), radioValues)
                }

                val selectAll = item.getSelectAll()

                if (selectAll != null) {
                    val allValues = HashSet<String>()

                    for (otherItem in selectAll) {
                        allValues.add(otherItem.toString())
                    }

                    pref.setSelectAll(item.toString(), allValues)
                }
            }
        }

        return pref
    }

    private fun initSingleSelectListPreference(category: OptionCategory, pref: ListPreference) {
        initDialogPreference(category, pref)

        val categoryOptions = category.options!!
        val prefData = createListPreferenceData(categoryOptions)

        pref.entries = prefData.entries
        pref.entryValues = prefData.values
        pref.value = prefData.defaultValue

        showValue(pref, prefData.defaultValue?.let { titleOf(categoryOptions, it) })

        pref.setOnPreferenceChangeListener { preference, newValue ->
            for (optionItem in categoryOptions) {
                if (newValue == optionItem.toString()) {
                    optionItem.onSelect(true)
                    showValue(preference, optionItem.getTitle())
                    break
                }
            }

            updateDependents(categoryOptions, categoryOptions, newValue)

            true
        }
    }

    private fun initMultiSelectListPreference(category: OptionCategory, pref: MultiSelectListPreference) {
        initDialogPreference(category, pref)

        val categoryOptions = category.options!!
        val prefData = createListPreferenceData(categoryOptions)

        pref.entries = prefData.entries
        pref.entryValues = prefData.values
        pref.values = prefData.defaultValues

        if (category.type == OptionCategory.TYPE_CHECKBOX_LIST) {
            showValue(pref, selectedTitles(categoryOptions))
        }

        pref.setOnPreferenceChangeListener { preference, newValue ->
            if (newValue is Set<*> && hasSelectAllItem(categoryOptions)) {
                // "All" changes its items at once, and an item changes "All". Not used with radio items.
                for (item in categoryOptions) {
                    val isSelected = newValue.contains(item.toString())

                    if (item.isSelected() != isSelected) {
                        item.onSelect(isSelected)
                    }
                }

                return@setOnPreferenceChangeListener true
            }

            if (newValue is Set<*>) { // All checked items. That don't means that this items is pressed recently.
                for (item in categoryOptions) {
                    var isSelected = false
                    for (value in newValue) {
                        isSelected = value == item.toString()
                        if (isSelected) {
                            break
                        }
                    }

                    if (item.isSelected() != isSelected) {
                        if (isSelected) {
                            val requiredItems = item.getRequired()

                            if (requiredItems != null) {
                                for (requiredItem in requiredItems) {
                                    if (!requiredItem.isSelected()) {
                                        MessageHelpers.showMessage(context, context.getString(com.liskovsoft.smartyoutubetv2.common.R.string.require_checked, requiredItem.getTitle()))
                                    }
                                }
                            }

                            val radioItems = item.getRadio()

                            if (radioItems != null) {
                                for (radioItem in radioItems) {
                                    radioItem.onSelect(false)
                                }

                                onChange?.run()
                            }
                        }

                        item.onSelect(isSelected)

                        if (category.type == OptionCategory.TYPE_CHECKBOX_LIST) {
                            showValue(preference, selectedTitles(categoryOptions))
                        }

                        return@setOnPreferenceChangeListener true
                    }
                }
            }

            false
        }
    }

    private fun showValue(pref: Preference, value: CharSequence?) {
        // Never over a summary of its own (e.g. a description)
        if (!showValues || (pref.summary != null && !valueSummaries.contains(pref))) {
            return
        }

        pref.summary = value
        valueSummaries.add(pref)
    }

    private fun selectedTitles(items: List<OptionItem>): CharSequence {
        val titles = ArrayList<CharSequence>()

        for (item in items) {
            if (item.isSelected()) {
                titles.add(item.getTitle()!!)
            }
        }

        return if (titles.isEmpty()) context.getString(com.liskovsoft.smartyoutubetv2.common.R.string.modern_off) else TextUtils.join(", ", titles)
    }

    fun createListPreferenceData(items: List<OptionItem>): ListPreferenceData {
        val titles = arrayOfNulls<CharSequence>(items.size)
        val hashes = arrayOfNulls<CharSequence>(items.size)
        var defaultValue: String? = null
        val defaultValues = HashSet<String>() // used in multi set lists

        for (i in items.indices) {
            val optionItem = items[i]

            var title = optionItem.getTitle()
            val value = optionItem.toString()

            // Note, multi lists don't have individual (per item) descriptions. So, append description to title.
            val description = optionItem.getDescription()
            if (description != null) {
                title = TextUtils.concat(title, "\n", Utils.italic(description))
            }

            titles[i] = title
            hashes[i] = value

            if (optionItem.isSelected()) {
                defaultValue = value
                defaultValues.add(value)
            }
        }

        return ListPreferenceData(titles, hashes, defaultValue, defaultValues)
    }

    private fun initDialogPreference(category: OptionCategory, pref: DialogPreference) {
        pref.isPersistent = false
        pref.title = category.title
        pref.dialogTitle = category.title
        pref.key = category.toString()
    }

    private companion object {
        private fun isAnySelected(items: Array<OptionItem>?, radioOptions: List<OptionItem>?, radioValue: Any?): Boolean {
            if (items == null) {
                return true
            }

            for (item in items) {
                val isSelected = if (radioOptions != null && radioOptions.contains(item)) radioValue == item.toString() else item.isSelected()

                if (isSelected) {
                    return true
                }
            }

            return false
        }

        private fun hasDependentItems(category: OptionCategory): Boolean {
            for (item in category.options!!) {
                if (item.getDisabledBy() != null || !item.isEnabled() || item.isNote() || item.isSeparator() || item.isLabel() || item.isMenu() || item.isToggle()
                    || item.getRadio() != null || item.getSelectAll() != null
                ) {
                    return true
                }
            }

            return false
        }

        private fun hasSelectAllItem(items: List<OptionItem>): Boolean {
            for (item in items) {
                if (item.getSelectAll() != null) {
                    return true
                }
            }

            return false
        }

        private fun titleOf(items: List<OptionItem>, value: String): CharSequence? {
            for (item in items) {
                if (value == item.toString()) {
                    return item.getTitle()
                }
            }

            return null
        }
    }
}
