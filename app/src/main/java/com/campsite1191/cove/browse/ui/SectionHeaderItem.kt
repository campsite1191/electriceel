package com.campsite1191.cove.browse.ui

import androidx.leanback.widget.HeaderItem
import com.campsite1191.cove.model.BrowseSection

class SectionHeaderItem(private val section: BrowseSection) : HeaderItem(section.id.toLong(), section.getTitle()) {
    fun getType(): Int {
        return section.getType()
    }

    fun getResId(): Int {
        return section.getResId()
    }

    fun getIconUrl(): String? {
        return section.getIconUrl()
    }

    fun getSection(): BrowseSection {
        return section
    }
}
