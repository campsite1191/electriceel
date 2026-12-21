package com.campsite1191.cove.ui.browse

import androidx.leanback.widget.HeaderItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.BrowseSection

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
