package com.campsite1191.cove.smartyoutubetv2.common.app.views

import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionCategory

interface AppDialogView {
    fun show(
        categories: List<OptionCategory>,
        title: CharSequence,
        isExpandable: Boolean,
        isTransparent: Boolean,
        isOverlay: Boolean,
        id: Int
    )

    fun finish()
    fun goBack()
    fun clearBackstack()
    fun canGoBack(): Boolean
    fun isShown(): Boolean
    val isTransparent: Boolean
    val isOverlay: Boolean
    val isPaused: Boolean

    /**
     * A page of the modern skins (see ModernDialogPageView), not a side panel
     */
    val isPage: Boolean
    val viewId: Int

    /**
     * The shown items' states changed (see OptionItem.setSelected): the rows shown take them, in place, the focus where it is
     */
    fun refreshStates()

    /**
     * The list of the category is the one shown, on top (e.g. the subtitles of the video, see PlayerUIController#onSubtitlesFound):
     * not when another list was opened over it, or Back left it
     */
    fun isListShown(category: OptionCategory): Boolean = false
}
