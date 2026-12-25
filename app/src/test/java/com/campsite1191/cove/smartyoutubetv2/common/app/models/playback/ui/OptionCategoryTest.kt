package com.campsite1191.cove.playback.models.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class OptionCategoryTest {
    @Test
    fun toggleList_itemsAreSwitches() {
        val first = UiOptionItem.from("First", {}, true)
        val second = UiOptionItem.from("Second", "A description", {}, false)

        val category = OptionCategory.toggleList("Title", arrayListOf(first, second))

        assertEquals(OptionCategory.TYPE_CHECKBOX_LIST, category.type)
        assertEquals("Title", category.title)
        assertEquals(-1, category.id)
        assertTrue(first.isToggle())
        assertTrue(second.isToggle())
    }

    @Test
    fun toggleList_keepsItsId() {
        val item = UiOptionItem.from("Item", {}, false)

        val category = OptionCategory.toggleList(42, "Title", arrayListOf(item))

        assertEquals(OptionCategory.TYPE_CHECKBOX_LIST, category.type)
        assertEquals(42, category.id)
        assertTrue(item.isToggle())
    }

    /**
     * Rows without a check of their own, and radio items, stay what they are
     */
    @Test
    fun toggleList_notTheRowsWithoutACheck() {
        val note = UiOptionItem.from("Note")
        note.updateNote(true)
        val separator = UiOptionItem.from("Separator")
        separator.updateSeparator(true)
        val label = UiOptionItem.from("Label")
        label.updateLabel(true)
        val menu = UiOptionItem.from("Menu", {})
        menu.updateMenu(true)
        val radio = UiOptionItem.from("Radio", {}, false)
        val other = UiOptionItem.from("Other", {}, false)
        radio.setRadio(other)
        val items = arrayListOf(note, separator, label, menu, radio, other)

        val category = OptionCategory.toggleList("Title", items)

        assertSame(items, category.options)
        assertFalse(note.isToggle())
        assertFalse(separator.isToggle())
        assertFalse(label.isToggle())
        assertFalse(menu.isToggle())
        assertFalse(radio.isToggle())
        assertTrue(other.isToggle())
    }

    @Test
    fun checkedList_keepsItsCheckboxes() {
        val item = UiOptionItem.from("Item", {}, false)

        OptionCategory.checkedList("Title", arrayListOf(item))

        assertFalse(item.isToggle())
    }
}
