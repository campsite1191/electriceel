package com.campsite1191.cove.smartyoutubetv2.common.app.views

import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.VideoGroup

interface ChannelUploadsView {
    fun update(videoGroup: VideoGroup)
    fun showProgressBar(show: Boolean)
    fun clear()

    /**
     * The selected card, -1 without one
     */
    val position: Int

    /**
     * Selects the card, once it's there
     */
    fun setPosition(index: Int)

    /**
     * A playlist that can be searched is shown (see ChannelUploadsPresenter.canSearch)
     */
    fun setSearchEnabled(enabled: Boolean)

    /**
     * The search whose results are shown, or null when the playlist is
     */
    fun setSearchQuery(query: String?)

    /**
     * The Videos/Shorts toggle of the playlist shown (see ChannelUploadsPresenter.hasKindToggle), and the kind it shows: its shorts
     * as the Shorts section shows them. Without one (e.g. the uploads of a channel), its videos as they are.
     */
    fun setKind(hasToggle: Boolean, isShorts: Boolean)
}
