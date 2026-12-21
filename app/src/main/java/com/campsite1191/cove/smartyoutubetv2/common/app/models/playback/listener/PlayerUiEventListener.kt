package com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.listener

import com.campsite1191.cove.media.mediaserviceinterfaces.data.EndScreenItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.InfoCardItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video

interface PlayerUiEventListener {
    fun onSuggestionItemClicked(item: Video?)

    /**
     * A card of the end screen the creator put over the video (see EndScreenController)
     */
    fun onEndScreenItemClicked(item: EndScreenItem?)

    /**
     * A card the creator put partway through the video, its teaser picked (see InfoCardController)
     */
    fun onInfoCardClicked(item: InfoCardItem?)

    fun onSuggestionItemLongClicked(item: Video?)
    fun onScrollEnd(item: Video?)

    /**
     * Moving toward the end of a row. Its next page is loaded before it's needed, without the loading bar.
     */
    fun onScrollNearEnd(item: Video?)

    fun onPreviousClicked(): Boolean
    fun onNextClicked(): Boolean

    /**
     * The live indicator clicked (#135): a live stream behind its live position goes to it, as Next does. Unlike Next, at the live
     * position it does nothing, it never opens the next video.
     */
    fun onLiveClicked() {
    }

    fun onPlayClicked()
    fun onPauseClicked()
    fun onKeyDown(keyCode: Int): Boolean
    fun onButtonClicked(buttonId: Int, buttonState: Int)
    fun onButtonLongClicked(buttonId: Int, buttonState: Int)
    fun onControlsShown(shown: Boolean)

    /**
     * The seek bar and its preview alone (see PlayerUI#isSeekUiShown) came or went, or a seek with them ended: the controls hide
     * after the timeout of what's on the screen now, counted from here
     */
    fun onSeekUiChanged() {
    }
}
