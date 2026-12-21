package com.campsite1191.cove.media.youtubeapi.browse.v1.models.grid

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import java.util.Collections

class GridTabList {
    @JsonPath("$.contents.tvBrowseRenderer.content.tvSecondaryNavRenderer.sections[0].tvSecondaryNavSectionRenderer.tabs[*].tabRenderer")
    private var mTabs: List<GridTab>? = null

    @JsonPath("$.contents.tvBrowseRenderer.content.tvSurfaceContentRenderer.content.sectionListRenderer")
    private var mHistoryTab: GridTab? = null

    @JsonPath("$.responseContext.visitorData")
    private var mVisitorData: String? = null

    fun getTabs(): List<GridTab>? {
        val tabs = mTabs
        if (tabs != null) {
            return tabs
        }

        val historyTab = mHistoryTab ?: return null
        return Collections.singletonList(historyTab)
    }

    fun getVisitorData(): String? = mVisitorData
}
