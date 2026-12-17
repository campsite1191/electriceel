package com.liskovsoft.smartyoutubetv2.tv.ui.modern.browse

import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection

/**
 * Ordered sections of the navigation rail.
 * Index semantics match the classic headers: -1 or out of range appends.
 */
class RailModel {
    private val sections = mutableListOf<BrowseSection>()

    fun add(index: Int, section: BrowseSection) {
        remove(section.id)

        if (index < 0 || index > sections.size) {
            sections.add(section)
        } else {
            sections.add(index, section)
        }
    }

    fun remove(id: Int) {
        val index = indexOf(id)
        if (index != -1) {
            sections.removeAt(index)
        }
    }

    fun clear() = sections.clear()

    fun indexOf(id: Int): Int = sections.indexOfFirst { it.id == id }

    fun size(): Int = sections.size

    fun get(index: Int): BrowseSection = sections[index]
}
