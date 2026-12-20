package com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other

import android.content.Context
import androidx.preference.MultiSelectListPreference
import java.util.Collections
import java.util.HashMap
import java.util.HashSet

/**
 * A checked list with special entries: ones disabled while another entry is checked (e.g. "Everything") or for good,
 * ones that open a menu instead of being checked, radio buttons that uncheck each other, "All" entries that check or uncheck
 * other entries, notes (a line of text), separators and labels (the title of the entries below it)
 */
class DependentListPreference(context: Context) : MultiSelectListPreference(context) {
    private val disabledBy = HashMap<String, String>() // entry value -> entry value
    private val disabled = HashSet<String>() // entry values disabled whatever is checked
    private val menus = HashMap<String, Runnable>() // entry value -> opens the menu
    private val radio = HashMap<String, Set<String>>() // entry value -> entry values unchecked by it
    private val selectAll = HashMap<String, Set<String>>() // entry value -> entry values checked and unchecked with it
    private val toggles = HashSet<String>() // entry values shown as a switch
    private val notes = HashSet<String>() // entry values shown as a line of text
    private val separators = HashSet<String>() // entry values shown as a line between entries
    private val labels = HashSet<String>() // entry values shown as the title of the entries below them

    fun setDisabledBy(entryValue: String, masterEntryValue: String) {
        disabledBy[entryValue] = masterEntryValue
    }

    fun setDisabled(entryValue: String) {
        disabled.add(entryValue)
    }

    fun setNote(entryValue: String) {
        notes.add(entryValue)
    }

    /**
     * Shown as a line of text, never checked
     */
    fun isNote(entryValue: String): Boolean {
        return notes.contains(entryValue)
    }

    fun setSeparator(entryValue: String) {
        separators.add(entryValue)
    }

    /**
     * Shown as a line between the entries above and below it, never checked
     */
    fun isSeparator(entryValue: String): Boolean {
        return separators.contains(entryValue)
    }

    fun setLabel(entryValue: String) {
        labels.add(entryValue)
    }

    /**
     * Shown as the title of the entries below it, never checked
     */
    fun isLabel(entryValue: String): Boolean {
        return labels.contains(entryValue)
    }

    fun setToggle(entryValue: String) {
        toggles.add(entryValue)
    }

    /**
     * Shown as a switch: set so, or an entry that disables others
     */
    fun isToggle(entryValue: String): Boolean {
        return toggles.contains(entryValue) || disabledBy.containsValue(entryValue)
    }

    fun isDisabled(entryValue: String, selections: Set<String>): Boolean {
        if (disabled.contains(entryValue)) {
            return true
        }

        val master = disabledBy[entryValue]

        return master != null && selections.contains(master)
    }

    fun setMenu(entryValue: String, openMenu: Runnable) {
        menus[entryValue] = openMenu
    }

    fun isMenu(entryValue: String): Boolean {
        return menus.containsKey(entryValue)
    }

    fun openMenu(entryValue: String) {
        menus[entryValue]?.run()
    }

    fun setRadio(entryValue: String, otherEntryValues: Set<String>) {
        radio[entryValue] = otherEntryValues
    }

    /**
     * Shown as a radio button
     */
    fun isRadio(entryValue: String): Boolean {
        return radio.containsKey(entryValue)
    }

    /**
     * The entries unchecked when this one is checked
     */
    fun getRadio(entryValue: String): Set<String> {
        return radio[entryValue] ?: Collections.emptySet()
    }

    fun setSelectAll(entryValue: String, otherEntryValues: Set<String>) {
        selectAll[entryValue] = otherEntryValues
    }

    /**
     * After the entry was checked or unchecked: an "All" entry checks or unchecks its entries along with it,
     * and an "All" entry is checked while all its entries are
     */
    fun updateSelectAll(entryValue: String, selections: MutableSet<String>) {
        val entries = selectAll[entryValue]

        if (entries != null) {
            if (selections.contains(entryValue)) {
                selections.addAll(entries)
            } else {
                selections.removeAll(entries)
            }

            return
        }

        for ((key, value) in selectAll) {
            if (!value.contains(entryValue)) {
                continue
            }

            if (selections.containsAll(value)) {
                selections.add(key)
            } else {
                selections.remove(key)
            }
        }
    }
}
