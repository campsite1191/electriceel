package com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import java.util.ArrayList

class SectionTabList {
    @JsonPath("$.contents.tvBrowseRenderer.content.tvSecondaryNavRenderer.sections[0].tvSecondaryNavSectionRenderer.tabs[*].tabRenderer")
    private var mTabs: List<SectionTab>? = null

    @JsonPath("$.contents.tvBrowseRenderer")
    private var mSingleTab: SectionTab? = null

    @JsonPath("$.responseContext.visitorData")
    private var mVisitorData: String? = null

    /**
     * Depending on query there may be multiple tabs ("zylonLeftNav":false)<br></br>
     * or there may be only one tab ("zylonLeftNav":true)
     */
    fun getTabs(): List<SectionTab>? {
        var tabs = mTabs
        val singleTab = mSingleTab
        if (tabs == null && singleTab != null) {
            tabs = ArrayList()
            tabs.add(singleTab)
            mTabs = tabs
        }

        return tabs
    }

    fun getVisitorData(): String? = mVisitorData
}
