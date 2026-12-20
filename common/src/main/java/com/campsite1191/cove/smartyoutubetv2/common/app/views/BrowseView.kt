package com.campsite1191.cove.smartyoutubetv2.common.app.views

import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.BrowseSection
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsGroup
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.VideoGroup
import com.campsite1191.cove.smartyoutubetv2.common.app.models.errors.ErrorFragmentData

interface BrowseView {
    fun addSection(index: Int, section: BrowseSection)
    fun removeSection(category: BrowseSection)
    fun removeAllSections()
    fun selectSection(index: Int, focusOnContent: Boolean)
    fun updateSection(group: VideoGroup)
    fun updateSection(group: SettingsGroup)
    fun clearSection(section: BrowseSection)
    fun selectSectionItem(index: Int)
    fun selectSectionItem(item: Video)
    fun showError(data: ErrorFragmentData)
    fun showProgressBar(show: Boolean)
    fun isProgressBarShowing(): Boolean
    fun focusOnContent()
    fun isEmpty(): Boolean
    fun updateBadge()

    /**
     * The search of the section shown (e.g. History or Subscriptions) whose results are shown in place of its cards, null when its
     * cards are (see BrowsePresenter.searchSection)
     */
    fun setSectionSearchQuery(query: String?)

    /**
     * The section shown is made again for its type (e.g. the grid of shorts of the Videos/Shorts toggle, see BrowsePresenter.toggleKind),
     * which loads it
     */
    fun recreateSection(section: BrowseSection)

    /**
     * The Videos/Shorts toggle of the section shown: the kind it shows, or its place kept on a section without it (see
     * BrowsePresenter.hasKindToggle)
     */
    fun updateKindToggle()
}
