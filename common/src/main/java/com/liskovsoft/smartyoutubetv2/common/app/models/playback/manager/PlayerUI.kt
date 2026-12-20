package com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager

import androidx.annotation.Nullable
import com.liskovsoft.mediaserviceinterfaces.data.EndScreenItem
import com.liskovsoft.mediaserviceinterfaces.data.InfoCardItem
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.ChatReceiver
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.SeekBarSegment
import com.liskovsoft.smartyoutubetv2.common.diagnostics.VideoStart

interface PlayerUI {
    fun updateSuggestions(group: VideoGroup)
    fun removeSuggestions(group: VideoGroup)
    fun getSuggestionsIndex(group: VideoGroup): Int
    fun getSuggestionsByIndex(index: Int): VideoGroup?
    fun focusSuggestedItem(index: Int)
    fun focusSuggestedItem(video: Video)
    fun resetSuggestedPosition()
    fun isSuggestionsEmpty(): Boolean
    fun clearSuggestions()
    fun showOverlay(show: Boolean)
    fun isOverlayShown(): Boolean
    fun showSuggestions(show: Boolean)
    fun isSuggestionsShown(): Boolean
    fun showControls(show: Boolean)
    fun isControlsShown(): Boolean

    /**
     * Whether the controls on the screen are the seek bar and its preview alone: the rest leave while the arrows seek, till up or
     * down brings them back. Once a seek ends they hide after a timeout of their own (see PlayerData#getSeekUiHideTimeoutMs).
     */
    fun isSeekUiShown(): Boolean = false

    fun getButtonState(buttonId: Int): Int
    fun setButtonState(buttonId: Int, buttonState: Int)

    /**
     * The avatar of the video's channel, the first two of a collaboration's channels as a group. Empty or null: the plain icon.
     */
    fun setChannelIcons(iconUrls: List<String>?)
    fun setSeekPreviewTitle(title: String?)
    fun setNextTitle(nextVideo: Video?)
    fun showDebugInfo(show: Boolean)

    /**
     * Where the time of the video's start went, as a graph (see VideoStarts). Null hides it.
     */
    fun showStartGraph(@Nullable start: VideoStart?)

    fun showSubtitles(show: Boolean)
    fun loadStoryboard()
    fun setTitle(title: String?)

    /**
     * Shows the title in place of the video's, kept when the video's details are set again (e.g. its metadata came, see
     * PlaybackView#setVideo), till it's let go with null, which shows the video's again. E.g. why the video stopped (see
     * ErrorFixerController#stopRefusedVideo): set as a plain title, the reload's metadata put the video's back moments later.
     */
    fun holdTitle(@Nullable title: String?) {
        if (title != null) {
            setTitle(title)
        }
    }

    fun showProgressBar(show: Boolean)
    fun setSeekBarSegments(segments: List<SeekBarSegment>?)

    /**
     * The cards of the end screen on the screen now (see EndScreenController). Null hides them.
     */
    fun setEndScreen(@Nullable items: List<@JvmSuppressWildcards EndScreenItem>?)

    /**
     * The card whose teaser is on the screen now (see InfoCardController). Null hides it.
     */
    fun setInfoCard(@Nullable item: InfoCardItem?)

    /**
     * Whether the teaser set (see setInfoCard) can be seen now: not while the controls hide it, or in PIP
     */
    fun isInfoCardShown(): Boolean
    fun updateEndingTime()

    /**
     * Whether the top right corner clocks (the clock and the ending time, those turned on) of the video playing show and hide with
     * the controls, by the clocks button till the next video (see PlayerUIController). Each video starts with the setting (see
     * PlayerClockData).
     */
    fun setCornerClocksAutoHide(autoHide: Boolean)
    fun setChatReceiver(chatReceiver: ChatReceiver?)

    companion object {
        const val BUTTON_OFF = 0
        const val BUTTON_ON = 1
        const val BUTTON_DISABLED = -1
    }
}
