package com.campsite1191.cove.playback.models.controllers

import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.KeyEvent
import androidx.annotation.Nullable
import androidx.annotation.VisibleForTesting
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.di.AutoFrameRateSettingsPresenterEntryPoint
import com.campsite1191.cove.di.ChannelEntryPoint
import com.campsite1191.cove.di.ChildModeEntryPoint
import com.campsite1191.cove.di.CollaboratorsPresenterEntryPoint
import com.campsite1191.cove.di.PlayerClockDataEntryPoint
import com.campsite1191.cove.di.SecondSubtitlesDataEntryPoint
import com.campsite1191.cove.di.SubscriptionsEntryPoint
import com.campsite1191.cove.di.VideoMenuPresenterEntryPoint
import com.campsite1191.cove.manager.DescriptionTimestamps
import com.campsite1191.cove.manager.DescriptionVideoLinks
import com.campsite1191.cove.manager.MediaServiceManager
import com.campsite1191.cove.media.googlecommon.common.helpers.ServiceHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.MediaItemService
import com.campsite1191.cove.media.mediaserviceinterfaces.data.Collaborator
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaSubtitle
import com.campsite1191.cove.media.mediaserviceinterfaces.data.PlaylistInfo
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import com.campsite1191.cove.media.youtubeapi.service.YouTubeSignInService
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.playback.exoplayer.other.StyledCaptions
import com.campsite1191.cove.playback.exoplayer.selector.FormatItem
import com.campsite1191.cove.playback.exoplayer.selector.track.SubtitleTrack
import com.campsite1191.cove.playback.models.BasePlayerController
import com.campsite1191.cove.playback.models.manager.PlayerConstants
import com.campsite1191.cove.playback.models.manager.PlayerUI
import com.campsite1191.cove.playback.models.ui.BusyState
import com.campsite1191.cove.playback.models.ui.OptionCallback
import com.campsite1191.cove.playback.models.ui.OptionCategory
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.presenter.ChannelPresenter
import com.campsite1191.cove.presenter.SearchPresenter
import com.campsite1191.cove.presenter.dialogs.CollaboratorsPresenter
import com.campsite1191.cove.presenter.dialogs.menu.VideoMenuPresenter.VideoMenuCallback
import com.campsite1191.cove.util.AppDialogUtil
import com.campsite1191.cove.util.ErrorMessages
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.coroutines.Coroutines.subscribe
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.helpers.KeyHelpers
import com.campsite1191.cove.util.helpers.MessageHelpers
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow

open class PlayerUIController : BasePlayerController() {
    private val handler: Handler
    final override val mediaItemService: MediaItemService
    private var suggestionsController: SuggestionsController? = null
    private var subtitlesLookupController: SubtitlesLookupController? = null
    private var secondSubtitlesController: SecondSubtitlesController? = null

    /**
     * The subtitle list shown last (see showSubtitleList), and whether it's of the automatic ones: shown again when subtitles
     * come while it's shown (see onSubtitlesFound)
     */
    private var shownSubtitleList: OptionCategory? = null
    private var isShownSubtitleListAuto = false

    /**
     * Of the subtitle list shown: its rows' titles, and the one it shows checked (see refreshSubtitleList)
     */
    private var shownSubtitleTitles: List<String>? = null

    @Nullable
    private var shownSubtitleChecked: String? = null

    /**
     * Of mOriginalSubtitlesVideoId's formats, its subtitles in the language it was made in (see MediaSubtitle#isOriginal), null for
     * none: the "Original language" row says their language (see getOriginalSubtitlesTitle)
     */
    @Nullable
    private var originalSubtitles: MediaSubtitle? = null

    @Nullable
    private var originalSubtitlesVideoId: String? = null
    private var playlistInfosValue: List<PlaylistInfo>? = null
    private var playlistInfosAction: Job? = null
    private var engineReady = false
    private var isMetadataLoaded = false
    private var ratingCount = 0 // the like and dislike presses
    private var failedRating = 0 // the latest of the presses that failed
    private var metadataValue: MediaItemMetadata? = null // the player video's
    private var confirmedLikeStatus = -1 // the last rating YouTube took since the metadata came, -1 none
    private var overlayHideTimeMs = 0L
    private val suggestionsResetHandler: Runnable = Runnable(::resetSuggestedPosition)
    private val uiAutoHideHandler: Runnable = uiAutoHideHandler@{
        val player = playerProp ?: return@uiAutoHideHandler

        // Playing the video and dialog overlay isn't shown
        if (player.isPlaying() && !appDialogPresenter.isDialogShown()) {
            if (player.isControlsShown()) { // don't hide when suggestions is shown
                player.showOverlay(false)
                overlayHideTimeMs = System.currentTimeMillis()
            }
        } else {
            // in seeking state? doing recheck...
            enableUiAutoHideTimeout()
        }
    }
    private val setSubtitleButtonStateValue: Runnable = { setSubtitleButtonState() }
    private val setPlaylistAddButtonStateValue: Runnable = { setPlaylistAddButtonState() }

    init {
        handler = Handler.createAsync(Looper.getMainLooper())

        val service = YouTubeServiceManager.instance
        mediaItemService = service.mediaItemService
    }

    override fun onInit() {
        suggestionsController = getController(SuggestionsController::class.java)
        subtitlesLookupController = getController(SubtitlesLookupController::class.java)
        secondSubtitlesController = getController(SecondSubtitlesController::class.java)

        val player = playerProp
        if (player != null) {
            // Could be set once per activity creation (view layout stuff)
            player.updateResizeMode(playerData.resizeMode)
            player.updateAspectRatio(playerData.aspectRatio)
        }
    }

    override fun onNewVideo(item: Video?) {
        enableUiAutoHideTimeout()

        if (item != null && item != videoProp) {
            isMetadataLoaded = false // metadata isn't loaded yet at this point
            resetButtonStates()
        }
    }

    override fun onControlsShown(shown: Boolean) {
        disableUiAutoHideTimeout()

        if (shown) {
            enableUiAutoHideTimeout()
        }
    }

    /**
     * The seek bar and its preview hide the time picked for them after the seek ends, not after the key that started it, and the
     * controls they turn back into get their own time again
     */
    override fun onSeekUiChanged() {
        if (playerProp == null || !requireNotNull(playerProp).isOverlayShown()) {
            return
        }

        enableUiAutoHideTimeout()
    }

    override fun onKeyDown(keyCode: Int): Boolean {
        disableUiAutoHideTimeout()
        disableSuggestionsResetTimeout()

        if (playerProp == null) {
            return false
        }

        val isHandled = handleBackKey(keyCode) || handleMenuKey(keyCode) ||
            handleConfirmKey(keyCode) || handleStopKey(keyCode) || handleNumKeys(keyCode) ||
            handlePlayPauseKey(keyCode) || handleNextFrameKey(keyCode) || handleLeftRightSkip(keyCode) || handleUpDownSkip(keyCode) ||
            handleUpSkip(keyCode)

        if (isHandled) {
            return true // don't show UI
        }

        enableUiAutoHideTimeout()

        return false
    }

    private fun onSubtitleClicked(buttonState: Int) {
        val player = playerProp ?: return

        val enabled = buttonState == PlayerUI.BUTTON_ON

        // First run
        if (FormatItem.SUBTITLE_NONE == playerData.lastSubtitleFormat) {
            onSubtitleLongClicked()
            return
        }

        // Only default in the list
        val subtitleFormats = player.subtitleFormats
        if (subtitleFormats == null || subtitleFormats.size == 1) {
            // Not known yet whether there are others (see SubtitlesLookupController): the lists show it
            if (subtitlesLookupController?.busyState?.isBusy() == true) {
                onSubtitleLongClicked()
            }

            return
        }

        var matchedFormat: FormatItem? = null

        for (item in playerData.lastSubtitleFormats) {
            if (isOffered(subtitleFormats, item)) {
                matchedFormat = item
                break
            }
        }

        // Match found
        if (matchedFormat != null) {
            val format = if (enabled) FormatItem.SUBTITLE_NONE else matchedFormat
            onSubtitlesPicked(format)
            player.applyFormat(format)
            playerData.updateFormat(format)
            player.setButtonState(
                com.campsite1191.cove.R.id.action_closed_captioning,
                if (FormatItem.SUBTITLE_NONE != matchedFormat && !enabled) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF
            )
            enableSubtitleForChannel(!enabled)
        } else {
            // Match not found
            onSubtitleLongClicked()
        }
    }

    /**
     * The video has the subtitles picked: "Original language" (see FormatItem#SUBTITLE_ORIGINAL) when it has subtitles in the language
     * it was made in
     */
    private fun isOffered(@Nullable formats: List<FormatItem>?, @Nullable format: FormatItem?): Boolean {
        if (formats == null || format == null) {
            return false
        }

        return if (SubtitleTrack.isOriginalChoice(format.language)) {
            FormatItem.findOriginalSubtitles(formats, format) != null
        } else {
            formats.contains(format)
        }
    }

    /**
     * The user picked the subtitles of the video, on or off, over the
     * error fixer's off for the video (see PlayerData#setSubtitlesOffFor)
     */
    private fun onSubtitlesPicked(format: FormatItem?) {
        val video = videoProp
        val isOn = format != null && FormatItem.SUBTITLE_NONE != format && !format.isDefault
        if (video != null) {
            playerData.clearSubtitlesOffFor(video.videoId)
        }
    }

    private fun onSubtitleLongClicked() {
        if (playerProp == null) {
            return
        }

        fitVideoIntoDialog()

        val subtitlesOrigCategoryTitle = requireNotNull(contextValue).getString(R.string.subtitle_category_title)
        val subtitlesAutoCategoryTitle = subtitlesOrigCategoryTitle + " (" + requireNotNull(contextValue).getString(R.string.autogenerated) + ")"

        val settingsPresenter = appDialogPresenter

        settingsPresenter.appendSingleButton(UiOptionItem.from(subtitlesOrigCategoryTitle) { showSubtitleList(false) })
        settingsPresenter.appendSingleButton(UiOptionItem.from(subtitlesAutoCategoryTitle) { showSubtitleList(true) })
        settingsPresenter.appendSingleButton(
            UiOptionItem.from(
                requireNotNull(contextValue).getString(R.string.second_subtitles),
                secondSubtitlesName,
                this::showSecondSubtitleList
            )
        )

        settingsPresenter.appendSingleSwitch(AppDialogUtil.createSubtitleChannelOption(requireNotNull(contextValue)))
        settingsPresenter.appendSingleSwitch(AppDialogUtil.createSentenceSubtitlesOption(requireNotNull(contextValue)))
        settingsPresenter.appendSingleSwitch(
            AppDialogUtil.createCaptionStylesOption(
                requireNotNull(contextValue),
                isSubtitleSelected() && StyledCaptions.isTrackStyled()
            )
        )
        settingsPresenter.appendSingleSwitch(AppDialogUtil.createMuteCensoredWordsOption(requireNotNull(contextValue)))

        val stylesCategory = AppDialogUtil.createSubtitleStylesCategory(requireNotNull(contextValue))
        settingsPresenter.appendRadioCategory(stylesCategory.title, stylesCategory.options)

        val sizeCategory = AppDialogUtil.createSubtitleSizeCategory(requireNotNull(contextValue))
        settingsPresenter.appendRadioCategory(sizeCategory.title, sizeCategory.options)

        val positionCategory = AppDialogUtil.createSubtitlePositionCategory(requireNotNull(contextValue))
        settingsPresenter.appendRadioCategory(positionCategory.title, positionCategory.options)

        settingsPresenter.showDialog(subtitlesOrigCategoryTitle, setSubtitleButtonStateValue)
    }

    /**
     * The video's own subtitles, or the automatic ones and their translations. "Subtitles disabled" is tentative while another
     * client is asked for subtitles the client's answer left out: its row shows a spinner till it's known (see
     * SubtitlesLookupController).
     */
    private fun showSubtitleList(isAuto: Boolean) {
        if (playerProp == null) {
            return
        }

        val origTitle = requireNotNull(contextValue).getString(R.string.subtitle_category_title)
        val title = if (isAuto) origTitle + " (" + requireNotNull(contextValue).getString(R.string.autogenerated) + ")" else origTitle
        val options = createSubtitleOptions(isAuto)
        val list = OptionCategory.radioList(title, options)
        val settingsPresenter = appDialogPresenter
        settingsPresenter.appendCategory(list)
        settingsPresenter.showDialog()
        shownSubtitleList = list
        isShownSubtitleListAuto = isAuto
        shownSubtitleTitles = getTitles(options)
        shownSubtitleChecked = getCheckedTitle(options)
    }

    /**
     * The languages the second subtitles can be in, shown under the subtitles (see SecondSubtitlesController)
     *
     * @param button the button that shows the list: it says the language picked
     */
    private fun showSecondSubtitleList(button: OptionItem) {
        val data = SecondSubtitlesDataEntryPoint.from(contextValue)
        val picked = data.language
        val options = ArrayList<OptionItem>()
        options.add(
            UiOptionItem.from(requireNotNull(contextValue).getString(R.string.off), { pickSecondSubtitles(null, null, button) }, picked == null)
        )
        var isListed = false

        for (language in secondSubtitlesController?.languagesValue ?: emptyList<SecondSubtitlesController.Language>()) {
            val isPicked = language.code == picked
            isListed = isListed or isPicked
            options.add(UiOptionItem.from(language.name, { pickSecondSubtitles(language.code, language.name, button) }, isPicked))
        }

        // Picked on a video that had it: still picked, for the videos that have it
        if (picked != null && !isListed) {
            val name = data.name ?: picked
            options.add(1, UiOptionItem.from(name, { pickSecondSubtitles(picked, name, button) }, true))
        }

        val settingsPresenter = appDialogPresenter
        settingsPresenter.appendCategory(OptionCategory.radioList(requireNotNull(contextValue).getString(R.string.second_subtitles), options))
        settingsPresenter.showDialog()
    }

    private fun pickSecondSubtitles(@Nullable language: String?, @Nullable name: String?, button: OptionItem) {
        SecondSubtitlesDataEntryPoint.from(contextValue).updateLanguage(language, name)
        button.updateDescription(secondSubtitlesName)
    }

    /**
     * The language of the second subtitles, or "Off"
     */
    private val secondSubtitlesName: String? get() {
        val name = SecondSubtitlesDataEntryPoint.from(contextValue).name
        val language = SecondSubtitlesDataEntryPoint.from(contextValue).language

        return if (language == null) requireNotNull(contextValue).getString(R.string.off) else name ?: language
    }

    /**
     * The rows of a subtitle list, as the player has the tracks now
     */
    private fun createSubtitleOptions(isAuto: Boolean): MutableList<OptionItem>? {
        val allFormats = requireNotNull(playerProp).subtitleFormats
        val formats = allFormats?.filter { value -> value.isDefault || SubtitleTrack.isAuto(value.language) == isAuto }?.toMutableList()
        reorderSubtitles(formats)
        val onPicked = OptionCallback { option ->
            val format = requireNotNull(UiOptionItem.toFormat(option))
            onSubtitlesPicked(format)
            enableSubtitleForChannel(!format.isDefault)

            // The player's view gone meanwhile (the list is an activity of its own, see PlaybackPresenter#getPlayer): the pick is
            // still saved, for the next video
            playerProp?.applyFormat(format)

            playerData.updateFormat(format)
            // Checked in the list shown already: the player taking it isn't a change to show again (see refreshSubtitleList)
            shownSubtitleChecked = option.titleProp.toString()
        }
        val options = UiOptionItem.from(formats, onPicked, requireNotNull(contextValue).getString(R.string.subtitles_disabled))
        retitleAutoDubs(options, onPicked)
        addOriginalOption(options, allFormats, isAuto, onPicked)
        markTentative(options, subtitlesLookupController?.busyState ?: BusyState())

        return options
    }

    /**
     * "English (auto-dub)": the transcript of an auto-dubbed audio track (see SubtitleTrack#isAutoDub), which YouTube names "English
     * (auto-generated)" as it does the video's own auto-generated subtitles
     */
    private fun retitleAutoDubs(@Nullable options: MutableList<OptionItem>?, onPicked: OptionCallback) {
        if (options == null) {
            return
        }

        for (i in options.indices) {
            val format = UiOptionItem.toFormat(options[i])
            val track = format?.track
            val formatTitle = format?.title

            if (track == null || !SubtitleTrack.isAutoDub(track.format) || formatTitle == null) {
                continue
            }

            val language = AUTO_NAME_SUFFIX.replaceFirst(formatTitle, "")
            val title = requireNotNull(contextValue).getString(R.string.subtitle_auto_dub, if (language.isEmpty()) formatTitle else language)
            options[i] = UiOptionItem.from(format, title, format.isSelected, onPicked)
        }
    }

    /**
     * "Original language · Russian": of every video, its subtitles in the language it was made in, whichever video plays: in
     * "Subtitles" the uploaded ones (see FormatItem#SUBTITLE_ORIGINAL), in "Subtitles (autogenerated)" the auto-generated ones (see
     * FormatItem#SUBTITLE_ORIGINAL_AUTO). Under "Subtitles disabled", in place of the row of the subtitles it shows on this video (one
     * row for them, not two "Russian"), checked when they play. Not for a video whose language isn't known, nor in a list without
     * subtitles of its kind in it.
     *
     * @param isAuto the list is "Subtitles (autogenerated)" (see #showSubtitleList)
     */
    private fun addOriginalOption(
        @Nullable options: MutableList<OptionItem>?,
        @Nullable formats: List<FormatItem>?,
        isAuto: Boolean,
        onPicked: OptionCallback
    ) {
        val choice = if (isAuto) FormatItem.SUBTITLE_ORIGINAL_AUTO else FormatItem.SUBTITLE_ORIGINAL
        val original = FormatItem.findOriginalSubtitles(formats, choice) ?: return
        // Of the other kind when the video has none of this one (see MediaSubtitle#isOriginal): that list's row. Auto-generated ones are
        // named with the translate marker (see CaptionTrack#toName), as the lists are split.
        val isOfList = SubtitleTrack.isAuto(original.language) == isAuto
        val title = if (isOfList) originalSubtitlesTitle else null

        if (options == null || title == null) {
            return
        }

        // The very row of the track (the list's formats are the player's, see createSubtitleOptions): the fuzzy equals would take others
        for (i in options.indices) {
            if (UiOptionItem.toFormat(options[i]) === original) {
                options.removeAt(i)
                break
            }
        }

        var index = 0

        for (i in options.indices) {
            val format = UiOptionItem.toFormat(options[i])

            if (format != null && format.isDefault) {
                index = i + 1
                break
            }
        }

        options.add(index, UiOptionItem.from(choice, title, original.isSelected, onPicked))
    }

    /**
     * "Original language · Russian". Null while the video's formats with them aren't known (see onFormatInfo).
     */
    @get:Nullable
    private val originalSubtitlesTitle: String? get() {
        val video = videoProp
        val subtitles = if (video != null && Helpers.equals(video.videoId, originalSubtitlesVideoId)) originalSubtitles else null
        val languageCode = subtitles?.languageCode

        if (languageCode == null || languageCode.isEmpty()) {
            return null
        }

        val language = toLanguageName(languageCode, Locale.getDefault())

        return requireNotNull(contextValue).getString(R.string.subtitle_original, language)
    }

    /**
     * "Russian" of "ru", "English" of "en-GB": in the app's language, as the audio languages are (see
     * AppDialogUtil#createAudioLanguageCategory). The code itself when the device doesn't know it.
     */
    private fun toLanguageName(languageCode: String, displayLocale: Locale): String {
        val primary = languageCode.split("[-_]".toRegex())[0]
        val name = Locale(primary).getDisplayLanguage(displayLocale)

        if (name == null || name.isEmpty() || name.equals(primary, ignoreCase = true)) {
            return languageCode
        }

        return name.substring(0, 1).uppercase(displayLocale) + name.substring(1)
    }

    /**
     * Call before the player opens the video, after SubtitlesLookupController's (the subtitles it found are in the format info then):
     * the video's subtitles in the language it was made in, for the "Original language" row (see getOriginalSubtitlesTitle)
     */
    fun onFormatInfo(video: Video, formatInfo: MediaItemFormatInfo) {
        originalSubtitlesVideoId = video.videoId
        originalSubtitles = null
        val subtitles = formatInfo.subtitles ?: return

        // Either: they're in one language (see VideoInfo#markOriginalTrack)
        for (subtitle in subtitles) {
            if (subtitle != null && (subtitle.isOriginal || subtitle.isOriginalAuto)) {
                originalSubtitles = subtitle
                return
            }
        }
    }

    // "Subtitles disabled" (the default) shows the spinner of the lookup (see SubtitlesLookupController#getBusyState). Every time,
    // not only while it runs: the row keeps the spinner's room in both states, so nothing moves when it ends.

    /**
     * Subtitles the client's answer left out were found, and the player has them now (see SubtitlesLookupController): a subtitle
     * list shown, which had only "Subtitles disabled", is shown again with them
     */
    fun onSubtitlesFound() {
        refreshSubtitleList()
    }

    override fun onTrackChanged(track: FormatItem?) {
        // The player took another subtitle track after the list was built: e.g. the saved one, restored once the tracks are in the
        // player (see VideoStateController#restoreSubtitleFormat). The list built when the subtitles found came checked "Subtitles
        // disabled" while English showed.
        if (track != null && track.type == FormatItem.TYPE_SUBTITLE) {
            refreshSubtitleList()
        }
    }

    /**
     * The subtitle list shown (see showSubtitleList) is shown again when the player's tracks now differ from its rows: other titles,
     * or another checked than the one it shows (the one it was built with, or the user's pick in it). The titles in any order: a pick
     * puts its language first (see reorderSubtitles), and the list it was picked in isn't built again for that.
     */
    private fun refreshSubtitleList() {
        val shown = shownSubtitleList

        if (shown == null || playerProp == null || !appDialogPresenter.isListShown(shown)) {
            return
        }

        val fresh = createSubtitleOptions(isShownSubtitleListAuto)

        if (getTitles(fresh) == shownSubtitleTitles && Helpers.equals(getCheckedTitle(fresh), shownSubtitleChecked)) {
            return
        }

        appDialogPresenter.goBack()
        showSubtitleList(isShownSubtitleListAuto)
    }

    /**
     * Sorted
     */
    @VisibleForTesting
    fun getTitles(@Nullable options: List<OptionItem>?): List<String> {
        val titles = ArrayList<String>()

        if (options != null) {
            for (option in options) {
                titles.add(option.titleProp.toString())
            }
        }

        titles.sort()

        return titles
    }

    /**
     * Null for none
     */
    @VisibleForTesting
    @Nullable
    fun getCheckedTitle(@Nullable options: List<OptionItem>?): String? {
        if (options != null) {
            for (option in options) {
                if (option.isSelected()) {
                    return option.titleProp.toString()
                }
            }
        }

        return null
    }

    private fun onPlaylistAddClicked() {
        fitVideoIntoDialog()

        if (playlistInfosValue == null) {
            AppDialogUtil.showAddToPlaylistDialog(requireNotNull(contextValue), videoProp, null)
        } else {
            AppDialogUtil.showAddToPlaylistDialog(requireNotNull(contextValue), videoProp, null, playlistInfosValue, setPlaylistAddButtonStateValue)
        }
    }

    override fun onEngineInitialized() {
        if (playerProp == null) {
            return
        }

        engineReady = true

        if (isEmbedPlayer()) {
            return
        }
    }

    override fun onVideoLoaded(item: Video?) {
        val player = playerProp ?: return

        player.updateEndingTime()
        applySoundOffButtonState()
        applyAudioOnlyButtonState()
    }

    override fun onSeekEnd() {
        val player = playerProp ?: return

        player.updateEndingTime()
    }

    override fun onPlay() {
        updateEndingTimeOnStateChange()
    }

    override fun onPause() {
        updateEndingTimeOnStateChange()
    }

    override fun onBuffering() {
        updateEndingTimeOnStateChange()
    }

    /**
     * Paused or buffering, the ending time moves with the clock, while playing it stands still
     */
    private fun updateEndingTimeOnStateChange() {
        val player = playerProp ?: return

        player.updateEndingTime()
    }

    override fun onViewResumed() {
        val player = playerProp ?: return

        // Reset temp mode.
        searchData.tempBackgroundModeClass = null

        player.showSubtitles(true)

        // Maybe dialog just closed. Reset timeout just in case.
        enableUiAutoHideTimeout()
        applySoundOffButtonState()
        applyAudioOnlyButtonState()
    }

    override fun onViewPaused() {
        // NOP
    }

    private fun resetButtonStates() {
        val player = playerProp ?: return

        player.setButtonState(R.id.action_thumbs_up, PlayerUI.BUTTON_OFF)
        player.setButtonState(R.id.action_thumbs_down, PlayerUI.BUTTON_OFF)
        player.updateChannelIcons(null)
        player.setButtonState(R.id.action_playlist_add, PlayerUI.BUTTON_OFF)
        player.setButtonState(com.campsite1191.cove.R.id.action_closed_captioning, PlayerUI.BUTTON_OFF)
        player.setButtonState(R.id.action_video_speed, PlayerUI.BUTTON_OFF)
        player.setButtonState(R.id.action_chat, PlayerUI.BUTTON_OFF)
        player.setButtonState(R.id.action_subscribe, PlayerUI.BUTTON_OFF)
        // The clocks button is for that video only: the next one starts with the setting
        applyClocksAutoHide(PlayerClockDataEntryPoint.from(contextValue).isAutoHideEnabled)
    }

    /**
     * Whether the top right corner clocks of the video playing show and hide with the controls, by the clocks button till the next
     * video. On (highlighted): they auto-hide.
     */
    private fun applyClocksAutoHide(autoHide: Boolean) {
        val player = playerProp ?: return

        player.updateCornerClocksAutoHide(autoHide)
        player.setButtonState(R.id.action_clocks, if (autoHide) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
    }

    override fun onEngineReleased() {
        Log.d(TAG, "Engine released. Disabling all callbacks...")
        engineReady = false

        disposeTimeouts()
    }

    override fun onMetadata(metadata: MediaItemMetadata?) {
        val player = playerProp ?: return

        isMetadataLoaded = true
        if (playerData.seekPreviewMode != PlayerData.SEEK_PREVIEW_NONE) {
            player.loadStoryboard()
        }
        metadataValue = metadata
        confirmedLikeStatus = -1
        updateLikeButtons(metadata?.likeStatus ?: 0)
        if (playerTweaksData.isRealChannelIconEnabled) {
            player.updateChannelIcons(getChannelIconUrls(metadata))
        }
        setPlaylistAddButtonStateCached()
        setSubtitleButtonState()
        player.setButtonState(R.id.action_subscribe, if (metadata?.isSubscribed == true) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
        player.setButtonState(R.id.action_afr, if (playerData.isAfrEnabled) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
    }

    override fun onSuggestionItemLongClicked(item: Video?) {
        if (item == null) {
            return
        }

        VideoMenuPresenterEntryPoint.from(contextValue).showMenu(item) { videoItem, action ->
            val itemGroup = item.group // read once: a weak reference

            val player = playerProp
            if (player == null || itemGroup == null) {
                return@showMenu
            }

            if (action == VideoMenuCallback.ACTION_REMOVE_FROM_PLAYLIST ||
                action == VideoMenuCallback.ACTION_REMOVE || action == VideoMenuCallback.ACTION_HIDE
            ) {
                val id = itemGroup.id
                val group = VideoGroup.from(videoItem)
                group.id = id
                player.removeSuggestions(group)
            } else if (action == VideoMenuCallback.ACTION_ADD_TO_QUEUE ||
                action == VideoMenuCallback.ACTION_REMOVE_FROM_QUEUE ||
                action == VideoMenuCallback.ACTION_PLAY_NEXT
            ) {
                val title = requireNotNull(contextValue).getString(R.string.action_playback_queue)
                val id = title.hashCode()
                val newItem = videoItem.copy()
                val group = VideoGroup.from(newItem, 0)
                group.title = title
                group.id = id
                group.type = MediaGroup.TYPE_PLAYBACK_QUEUE
                newItem.group = group
                if (action == VideoMenuCallback.ACTION_PLAY_NEXT) {
                    group.action = VideoGroup.ACTION_PREPEND
                }
                if (action == VideoMenuCallback.ACTION_REMOVE_FROM_QUEUE) {
                    player.removeSuggestions(group)
                } else {
                    player.updateSuggestions(group)
                    player.updateNextTitle(suggestionsController?.nextValue)
                }
            }
        }
    }

    private fun onDislikeClicked(buttonState: Int) {
        if (playerProp == null) {
            return
        }

        val dislike = buttonState == PlayerUI.BUTTON_ON

        // The button changes only with a rating sent: else it showed one YouTube never got
        if (!isMetadataLoaded) {
            MessageHelpers.showMessage(contextValue, R.string.wait_data_loading)
            return
        }

        if (!YouTubeSignInService.instance.isSigned()) {
            MessageHelpers.showMessage(contextValue, R.string.msg_signed_users_only)
            return
        }

        requireNotNull(playerProp).setButtonState(R.id.action_thumbs_down, if (!dislike) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)

        if (!dislike) {
            rate({ item -> mediaItemService.updateDislikeObserve(item) }, MediaItemMetadata.LIKE_STATUS_DISLIKE)
        } else {
            rate({ item -> mediaItemService.removeDislikeObserve(item) }, MediaItemMetadata.LIKE_STATUS_INDIFFERENT)
        }
    }

    private fun onLikeClicked(buttonState: Int) {
        if (playerProp == null) {
            return
        }

        val like = buttonState == PlayerUI.BUTTON_ON

        // The button changes only with a rating sent: else it showed one YouTube never got
        if (!isMetadataLoaded) {
            MessageHelpers.showMessage(contextValue, R.string.wait_data_loading)
            return
        }

        if (!YouTubeSignInService.instance.isSigned()) {
            MessageHelpers.showMessage(contextValue, R.string.msg_signed_users_only)
            return
        }

        requireNotNull(playerProp).setButtonState(R.id.action_thumbs_up, if (!like) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)

        if (!like) {
            rate({ item -> mediaItemService.updateLikeObserve(item) }, MediaItemMetadata.LIKE_STATUS_LIKE)
        } else {
            rate({ item -> mediaItemService.removeLikeObserve(item) }, MediaItemMetadata.LIKE_STATUS_INDIFFERENT)
        }
    }

    /**
     * Sends the rating the buttons show now (likeStatus). Once the last press failed, the buttons show the rating YouTube has, as
     * each press still sent is answered. Not after another video came.
     */
    private fun rate(request: MediaItemObservable, likeStatus: Int) {
        val video = videoProp ?: run {
            Log.e(TAG, "Seems that video isn't initialized yet. Cancelling...")
            return
        }

        val rating = ++ratingCount
        val videoId = video.videoId

        Coroutines.execute(request.call(video.mediaItem ?: video.toMediaItem()), null, { error ->
            Log.e(TAG, String.format("Can't rate the video: %s", error?.message))

            if (isPlayerVideo(videoId)) {
                failedRating = Math.max(failedRating, rating)

                if (failedRating == ratingCount) {
                    updateYouTubeLikeButtons(videoId)
                }
            }

            MessageHelpers.showLongMessage(contextValue, ErrorMessages.describe(error))
        }, {
            if (!isPlayerVideo(videoId)) {
                return@execute
            }

            confirmedLikeStatus = likeStatus

            // The last press failed before this one was answered
            if (failedRating == ratingCount) {
                updateYouTubeLikeButtons(videoId)
            }
        })
    }

    /**
     * The rating YouTube has: the last one it took since the metadata came, otherwise the metadata's. That one has the ratings
     * still sent and none that failed (see MediaItemMetadataImpl of MediaServiceCore), even when it came while one was sent.
     */
    private fun updateYouTubeLikeButtons(videoId: String?) {
        if (confirmedLikeStatus != -1) {
            updateLikeButtons(confirmedLikeStatus)
        } else if (metadataValue != null && Helpers.equals(requireNotNull(metadataValue).videoId, videoId)) {
            updateLikeButtons(requireNotNull(metadataValue).likeStatus)
        }
    }

    private fun isPlayerVideo(videoId: String?): Boolean {
        val video = videoProp
        return playerProp != null && video != null && Helpers.equals(video.videoId, videoId)
    }

    private fun updateLikeButtons(likeStatus: Int) {
        playerProp?.setButtonState(R.id.action_thumbs_up, if (likeStatus == MediaItemMetadata.LIKE_STATUS_LIKE) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
        playerProp?.setButtonState(R.id.action_thumbs_down, if (likeStatus == MediaItemMetadata.LIKE_STATUS_DISLIKE) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
    }

    private fun onSeekInterval() {
        fitVideoIntoDialog()

        val settingsPresenter = appDialogPresenter

        AppDialogUtil.appendSeekIntervalDialogItems(requireNotNull(contextValue), settingsPresenter, playerData, true)

        settingsPresenter.showDialog()
    }

    private fun onVideoInfoClicked() {
        fitVideoIntoDialog()

        if (!isMetadataLoaded) {
            MessageHelpers.showMessage(contextValue, R.string.wait_data_loading)
            return
        }

        val video = videoProp ?: return

        val description = video.description

        if (description == null || description.isEmpty()) {
            MessageHelpers.showMessage(contextValue, R.string.description_not_found)
            return
        }

        val dialogPresenter = appDialogPresenter

        val title = String.format("%s - %s", video.titleFull, video.displayAuthor())

        dialogPresenter.appendLongTextCategory(title, UiOptionItem.from(description))

        dialogPresenter.showDialog(title)
    }

    /**
     * The time codes of the description, a line each: the one playing is selected, and one selected is played from
     */
    private fun onTimestampsClicked() {
        if (!isMetadataLoaded) {
            MessageHelpers.showMessage(contextValue, R.string.wait_data_loading)
            return
        }

        val video = videoProp
        val player = playerProp

        if (video == null || player == null) {
            return
        }

        val timestamps = DescriptionTimestamps.parse(video.description, player.durationMsValue)

        if (timestamps.isEmpty()) {
            MessageHelpers.showMessage(contextValue, R.string.timestamps_not_found)
            return
        }

        val dialogPresenter = appDialogPresenter
        val current = DescriptionTimestamps.current(timestamps, player.positionMsValue)
        val options = ArrayList<OptionItem>()

        for (timestamp in timestamps) {
            options.add(
                UiOptionItem.from(timestamp.text, {
                    dialogPresenter.closeDialog()

                    val currentPlayer = playerProp
                    if (currentPlayer != null) {
                        // As a chapter does (see PlaybackPresenter.setPosition)
                        currentPlayer.updatePositionMs(timestamp.positionMs)
                        currentPlayer.updatePlayWhenReady(true)
                        currentPlayer.showOverlay(false)
                    }
                }, timestamp == current)
            )
        }

        // Only once there's a dialog: the hooks stay until a dialog closes, so the next one (e.g. a suggestion's menu) would get them
        fitVideoIntoDialog()

        dialogPresenter.appendRadioCategory(requireNotNull(contextValue).getString(R.string.action_timestamps), options)

        dialogPresenter.showDialog(video.displayTitle())
    }

    /**
     * The links of the description to other videos, a line each: one selected is played, from its time if it has one
     */
    private fun onVideoLinksClicked() {
        if (!isMetadataLoaded) {
            MessageHelpers.showMessage(contextValue, R.string.wait_data_loading)
            return
        }

        val video = videoProp ?: return

        val links = DescriptionVideoLinks.parse(video.description, video.videoId)

        if (links.isEmpty()) {
            MessageHelpers.showMessage(contextValue, R.string.video_links_not_found)
            return
        }

        val dialogPresenter = appDialogPresenter
        val options = ArrayList<OptionItem>()

        for (link in links) {
            options.add(
                UiOptionItem.from(link.text, {
                    dialogPresenter.closeDialog()
                    // Not by the address, as a link of the description is (see Utils.openUrlInternally): one with a playlist (&list=)
                    // would open the playlist
                    playbackPresenter.openVideo(link.videoId, false, link.positionMs, false)
                })
            )
        }

        // Only once there's a dialog: the hooks stay until a dialog closes, so the next one (e.g. a suggestion's menu) would get them
        fitVideoIntoDialog()

        dialogPresenter.appendStringsCategory(requireNotNull(contextValue).getString(R.string.action_video_links), options)

        dialogPresenter.showDialog(video.displayTitle())
    }

    private fun onSearchClicked() {
        startTempBackgroundMode(SearchPresenter::class.java)
        searchPresenter.startSearch(null)
    }

    private fun finishToBackground() {
        val player = playerProp ?: return

        player.showOverlay(false)
        player.blockEngine(true)
        player.finish()
    }

    override fun onButtonClicked(buttonId: Int, buttonState: Int) {
        val player = playerProp ?: return

        if (buttonId == R.id.action_subscribe) {
            onSubscribe(buttonState)
        } else if (buttonId == R.id.action_sound_off) {
            applySoundOff(buttonState)
        } else if (buttonId == R.id.action_audio_only) {
            applyAudioOnly(buttonState)
        } else if (buttonId == R.id.action_clocks) {
            applyClocksAutoHide(buttonState == PlayerUI.BUTTON_OFF)
        } else if (buttonId == R.id.action_afr) {
            applyAfr(buttonState)
        } else if (buttonId == R.id.action_repeat) {
            applyRepeatMode(buttonState)
        } else if (buttonId == R.id.action_channel) {
            val video = videoProp

            if (video != null && video.hasCollaborators()) {
                showCollaborators(video)
            } else {
                openChannel()
            }
        } else if (buttonId == R.id.action_playback_queue) {
            AppDialogUtil.showPlaybackQueueDialog(requireNotNull(contextValue)) { item ->
                mainController?.onNewVideo(item)
            }
        } else if (buttonId == R.id.action_seek_interval) {
            onSeekInterval()
        } else if (buttonId == R.id.action_next_frame) {
            player.nextFrame()
        } else if (buttonId == R.id.action_info) {
            onVideoInfoClicked()
        } else if (buttonId == R.id.action_timestamps) {
            onTimestampsClicked()
        } else if (buttonId == R.id.action_video_links) {
            onVideoLinksClicked()
        } else if (buttonId == R.id.action_search) {
            onSearchClicked()
        } else if (buttonId == R.id.action_playlist_add) {
            onPlaylistAddClicked()
        } else if (buttonId == com.campsite1191.cove.R.id.action_closed_captioning) {
            onSubtitleClicked(buttonState)
        } else if (buttonId == R.id.action_thumbs_down) {
            onDislikeClicked(buttonState)
        } else if (buttonId == R.id.action_thumbs_up) {
            onLikeClicked(buttonState)
        }
    }

    override fun onButtonLongClicked(buttonId: Int, buttonState: Int) {
        if (buttonId == R.id.action_screen_dimming) {
        } else if (buttonId == R.id.action_subscribe || buttonId == R.id.action_channel) {
            showNotificationsDialog()
        } else if (buttonId == R.id.action_sound_off) {
            showSoundOffDialog()
        } else if (buttonId == R.id.action_afr) {
            AutoFrameRateSettingsPresenterEntryPoint.from(contextValue).show {
                applyAfr(if (playerData.isAfrEnabled) PlayerUI.BUTTON_OFF else PlayerUI.BUTTON_ON)
            }
        } else if (buttonId == R.id.action_repeat) {
            showPlaybackModeDialog()
        } else if (buttonId == com.campsite1191.cove.R.id.action_closed_captioning) {
            onSubtitleLongClicked()
        }
    }

    private fun disableUiAutoHideTimeout() {
        Log.d(TAG, "Stopping auto hide ui timer...")
        handler.removeCallbacks(uiAutoHideHandler)
    }

    private fun enableUiAutoHideTimeout() {
        Log.d(TAG, "Starting auto hide ui timer...")
        disableUiAutoHideTimeout()
        val timeoutMs = uiHideTimeoutMs
        if (engineReady && timeoutMs > 0) {
            handler.postDelayed(uiAutoHideHandler, timeoutMs)
        }
    }

    /**
     * The seek bar and its preview alone may have a timeout of their own (#177), the rest of the controls have the main one
     * @return 0 never
     */
    private val uiHideTimeoutMs: Long get() {
        val seekUiTimeoutMs = playerData.seekUiHideTimeoutMs

        if (seekUiTimeoutMs != PlayerData.SEEK_UI_HIDE_SAME_AS_CONTROLS && playerProp != null && requireNotNull(playerProp).isSeekUiShown()) {
            return seekUiTimeoutMs.toLong()
        }

        return playerData.uiHideTimeoutSec * 1_000L
    }

    private fun disableSuggestionsResetTimeout() {
        Log.d(TAG, "Stopping reset position timer...")
        handler.removeCallbacks(suggestionsResetHandler)
    }

    private fun resetSuggestedPosition() {
        playerProp?.resetSuggestedPosition()
    }

    private fun enableSuggestionsResetTimeout() {
        Log.d(TAG, "Starting reset position timer...")
        disableSuggestionsResetTimeout()
        if (engineReady) {
            handler.postDelayed(suggestionsResetHandler, SUGGESTIONS_RESET_TIMEOUT_MS)
        }
    }

    private fun disposeTimeouts() {
        disableUiAutoHideTimeout()
        disableSuggestionsResetTimeout()
    }

    private fun callMediaItemObservable(callable: MediaItemObservable) {
        val video = videoProp ?: run {
            Log.e(TAG, "Seems that video isn't initialized yet. Cancelling...")
            return
        }

        val observable = callable.call(video.mediaItem ?: video.toMediaItem())

        Coroutines.execute(observable)
    }

    private fun handleBackKey(keyCode: Int): Boolean {
        if (KeyHelpers.isBackKey(keyCode)) {
            enableSuggestionsResetTimeout()

            // Close unplayable videos with single back click
            // Cause the background playback bugs if not to check for upcoming or unplayable!!!
            // To reproduce the bug:
            // 1) Set bg black to "Only audio when pressing HOME"
            // 2) Enable "keep finished activities"
            // 3) Close the video when it fully finished and ready to skip to the next
            val video = videoProp
            val player = playerProp
            if (video != null && player != null &&
                (video.isUnplayable || video.isUpcoming) && player.isControlsShown()
            ) {
                player.finish()
            }

            // Back key cooling
            if (System.currentTimeMillis() - overlayHideTimeMs < 1_000) {
                return true
            }
        }

        return false
    }

    private fun handleMenuKey(keyCode: Int): Boolean {
        val player = playerProp ?: return false
        val controlsShown = player.isOverlayShown()
        val suggestionsShown = player.isSuggestionsShown()

        if (KeyHelpers.isMenuKey(keyCode) && !suggestionsShown) {
            player.showOverlay(!controlsShown)

            if (controlsShown) {
                enableSuggestionsResetTimeout()
            }
        }

        return false
    }

    private fun handleConfirmKey(keyCode: Int): Boolean {
        val player = playerProp ?: return false

        val controlsShown = player.isOverlayShown()

        if (KeyHelpers.isConfirmKey(keyCode) && !controlsShown) {
            when (playerData.okButtonBehavior) {
                PlayerData.OK_ONLY_UI -> {
                    player.showOverlay(true)
                    return true // don't show ui
                }

                PlayerData.OK_UI_AND_PAUSE -> {
                    // NOP
                }

                PlayerData.OK_ONLY_PAUSE -> {
                    player.updatePlayWhenReady(!player.playWhenReady)
                    return true // don't show ui
                }

                PlayerData.OK_TOGGLE_SPEED -> {
                    mainController?.onButtonClicked(R.id.action_video_speed, player.getButtonState(R.id.action_video_speed))
                    val speed = playerData.speed
                    MessageHelpers.showMessage(contextValue, String.format("%sx", speed))
                    return true
                }
            }
        }

        return false
    }

    private fun handleStopKey(keyCode: Int): Boolean {
        if (KeyHelpers.isStopKey(keyCode)) {
            val player = playerProp
            if (player != null) {
                player.finish()
                return true
            }
        }

        return false
    }

    private fun handleNumKeys(keyCode: Int): Boolean {
        if (playerData.isNumberKeySeekEnabled && keyCode >= KeyEvent.KEYCODE_0 && keyCode <= KeyEvent.KEYCODE_9) {
            val player = playerProp
            if (player != null && player.durationMsValue > 0) {
                val seekPercent = (keyCode - KeyEvent.KEYCODE_0) / 10f
                val positionMs = (player.durationMsValue * seekPercent).toLong()

                if (refuseRewind(positionMs)) {
                    return false
                }

                player.updatePositionMs(positionMs)
                getController(VideoStateController::class.java)?.onSeekPositionChanged(positionMs) // disable live window
                MessageHelpers.showMessage(contextValue, ServiceHelper.millisToTimeText(positionMs))
            }
        }

        return false
    }

    private fun handlePlayPauseKey(keyCode: Int): Boolean {
        val player = playerProp
        if (keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE && player != null) {
            player.updatePlayWhenReady(!player.playWhenReady)
            enableUiAutoHideTimeout() // TODO: move out somehow
            return true
        }

        return false
    }

    private fun handleNextFrameKey(keyCode: Int): Boolean {
        val player = playerProp
        if (KeyHelpers.isNextFrameKey(keyCode) && player != null) {
            player.nextFrame()
            enableUiAutoHideTimeout()
            return true
        }

        return false
    }

    private fun handleLeftRightSkip(keyCode: Int): Boolean {
        val player = playerProp ?: return false
        val video = videoProp ?: return false

        if (player.isOverlayShown() ||
            (
                (video.belongsToShortsGroup() && !playerTweaksData.isQuickSkipShortsEnabled) ||
                    (!video.belongsToShortsGroup() && !playerTweaksData.isQuickSkipVideosEnabled)
                )
        ) {
            return false
        }

        if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
            mainController?.onNextClicked()
            return true // hide ui
        }

        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
            mainController?.onPreviousClicked()
            return true // hide ui
        }

        return false
    }

    private fun handleUpDownSkip(keyCode: Int): Boolean {
        val player = playerProp ?: return false
        val video = videoProp ?: return false

        if (player.isOverlayShown() ||
            (
                (video.belongsToShortsGroup() && !playerTweaksData.isQuickSkipShortsAltEnabled) ||
                    (!video.belongsToShortsGroup() && !playerTweaksData.isQuickSkipVideosAltEnabled)
                )
        ) {
            return false
        }

        if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            mainController?.onNextClicked()
            return true // hide ui
        }

        if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
            mainController?.onPreviousClicked()
            return true // hide ui
        }

        return false
    }

    /**
     * Up skips to the next chapter of a regular video (see PlayerTweaksData#isQuickSkipChaptersEnabled). The cards and the Modern
     * player's controls leave it to this (see PlaybackFragment#isDpadUpNextChapter).
     */
    private fun handleUpSkip(keyCode: Int): Boolean {
        val player = playerProp ?: return false
        val video = videoProp ?: return false

        if (player.isOverlayShown() || video.belongsToShortsGroup() || !playerTweaksData.isQuickSkipChaptersEnabled) {
            return false
        }

        if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
            suggestionsController?.onNextChapter()
            return true // hide ui
        }

        return false
    }

    private fun setPlaylistAddButtonStateCached() {
        val video = videoProp ?: return

        val videoId = video.videoId
        playlistInfosValue = null
        // The answer for the previous video, when it comes late, isn't this one's
        Coroutines.disposeActions(playlistInfosAction)
        playlistInfosAction =
            YouTubeServiceManager.instance.mediaItemService.getPlaylistsInfoObserve(videoId)
                .subscribe(
                    { videoPlaylistInfos ->
                        val currentVideo = videoProp
                        if (currentVideo == null || !Helpers.equals(currentVideo.videoId, videoId)) {
                            return@subscribe
                        }

                        playlistInfosValue = videoPlaylistInfos
                        setPlaylistAddButtonState()
                    },
                    { error -> Log.e(TAG, String.format("Add to recent playlist error: %s", error.message)) }
                )
    }

    /**
     * On while the video is in a playlist as Add/Remove from playlist shows it (see AppDialogUtil.isInAnyPlaylist): it's
     * in the playlist it's played from, in Watch later, or put in one in the app that YouTube doesn't tell about yet
     */
    private fun setPlaylistAddButtonState() {
        val player = playerProp ?: return
        val playlistInfos = playlistInfosValue ?: return

        val isSelected = AppDialogUtil.isInAnyPlaylist(requireNotNull(contextValue), videoProp, playlistInfos)

        player.setButtonState(R.id.action_playlist_add, if (isSelected) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
    }

    private fun setSubtitleButtonState() {
        val player = playerProp ?: return

        player.setButtonState(
            com.campsite1191.cove.R.id.action_closed_captioning,
            if (isSubtitleEnabled() && isSubtitleSelected()) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF
        )
    }

    private fun startTempBackgroundMode(clazz: Class<*>) {
        val searchData = searchData
        if (searchData.isTempBackgroundModeEnabled) {
            searchData.tempBackgroundModeClass = clazz
            finishToBackground()
        }
    }

    private fun isSubtitleSelected(): Boolean {
        val player = playerProp ?: return false

        val subtitleFormats = player.subtitleFormats ?: return false

        var isSelected = false

        for (subtitle in subtitleFormats) {
            if (subtitle.isSelected && !subtitle.isDefault) {
                isSelected = true
                break
            }
        }

        return isSelected
    }

    private fun isSubtitleEnabled(): Boolean = !playerData.isSubtitlesPerChannelEnabled || playerData.isSubtitlesPerChannelEnabled(channelIdProp)

    private fun enableSubtitleForChannel(enable: Boolean) {
        if (playerProp == null || !playerData.isSubtitlesPerChannelEnabled) {
            return
        }

        val channelId = channelIdProp
        if (enable) {
            playerData.enableSubtitlesPerChannel(channelId)
        } else {
            playerData.disableSubtitlesPerChannel(channelId)
        }
    }

    private val channelIdProp: String? get() = videoProp?.channelId

    private fun onSubscribe(buttonState: Int) {
        if (playerProp == null || videoProp == null) {
            return
        }

        if (!isMetadataLoaded) {
            MessageHelpers.showMessage(contextValue, R.string.wait_data_loading)
            return
        }

        val video = videoProp ?: return

        if (buttonState == PlayerUI.BUTTON_OFF) {
            callMediaItemObservable { item -> mediaItemService.subscribeObserve(item) }
        } else {
            callMediaItemObservable { item -> mediaItemService.unsubscribeObserve(item) }
        }

        video.isSubscribed = buttonState == PlayerUI.BUTTON_OFF
        SubscriptionsEntryPoint.from(contextValue).onSubscriptionChanged(video.channelId, video.displayAuthor(), video.isSubscribed)
        syncCollaboratorSubscription(video)
        playerProp?.setButtonState(R.id.action_subscribe, if (buttonState == PlayerUI.BUTTON_OFF) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
    }

    private fun applySoundOff(buttonState: Int) {
        val player = playerProp ?: return

        if (buttonState == PlayerUI.BUTTON_OFF) {
            player.applyFormat(FormatItem.NO_AUDIO)
            playerData.isSoundOff = true
        } else if (playerData.isSoundOff || isNoAudio(player.audioFormat)) {
            // The audio format isn't saved here: it's the policy ranking's, or the one picked for this video
            playerData.isSoundOff = false

            var tempFormat = playerData.tempAudioFormat

            // No audio picked for this video
            if (tempFormat != null && tempFormat.isDefault) {
                playerData.tempAudioFormat = null
                tempFormat = null
            }

            if (tempFormat != null) {
                player.applyFormat(tempFormat)
            } else {
                player.selectAudioByPolicy()
            }
        }

        player.setButtonState(R.id.action_sound_off, if (buttonState == PlayerUI.BUTTON_OFF) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
    }

    private fun isNoAudio(audioFormat: FormatItem?): Boolean = audioFormat != null && audioFormat.isDefault

    private fun applySoundOffButtonState() {
        val player = playerProp
        val audioFormat = player?.audioFormat
        if (player != null && audioFormat != null) {
            player.setButtonState(
                R.id.action_sound_off,
                if (audioFormat.isDefault || playerData.playerVolume == 0f) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF
            )
        }
    }

    /**
     * Audio only: the video track off for every video, till it's on again (see PlayerData#setVideoOff). Its formats aren't downloaded
     * while it's off. Turned on again, it's the format picked for this video, or the one of the settings.
     */
    private fun applyAudioOnly(buttonState: Int) {
        if (playerProp == null) {
            return
        }

        if (buttonState == PlayerUI.BUTTON_OFF) {
            playerData.isVideoOff = true
            requireNotNull(playerProp).applyFormat(FormatItem.NO_VIDEO)
            // FIX: no frames to match: the original mode restored, the surface's frame rate cleared (see AutoFrameRateController#skipAfr).
            // They stayed the video's.
            val afrController = getController(AutoFrameRateController::class.java)

            if (afrController != null && playerData.isAfrEnabled) {
                afrController.applyAfr()
            }
        } else {
            playerData.isVideoOff = false

            val tempFormat = playerData.tempVideoFormat

            if (tempFormat != null) {
                requireNotNull(playerProp).applyFormat(tempFormat)
            } else {
                requireNotNull(playerProp).selectVideoByPolicy()
            }
            // The display wasn't matched to a video loaded with no video track (see AutoFrameRateController#skipAfr). FIX: once the video
            // track is back (see AutoFrameRateController#onTrackChanged): applied here, there was none yet, and it stayed so.
        }

        applyAudioOnlyButtonState()
    }

    /**
     * On (highlighted) while the video is off. Read from the settings, not from the track playing: the player's video track is none too
     * before its tracks are known.
     */
    private fun applyAudioOnlyButtonState() {
        val player = playerProp
        if (player != null) {
            player.setButtonState(R.id.action_audio_only, if (playerData.isVideoOff) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
        }
    }

    private fun applyAfr(buttonState: Int) {
        if (playerProp == null) {
            return
        }

        playerData.isAfrEnabled = buttonState == PlayerUI.BUTTON_OFF
        getController(AutoFrameRateController::class.java)?.applyAfr()
        requireNotNull(playerProp).setButtonState(R.id.action_afr, if (buttonState == PlayerUI.BUTTON_OFF) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
    }

    private fun applyRepeatMode(buttonState: Int) {
        if (playerProp == null) {
            return
        }

        val nextMode = getNextRepeatMode(buttonState)

        // The mode of the music videos in a music video, with Music autoplay on
        musicAutoplayManager.setPlaybackMode(videoProp, nextMode)
        requireNotNull(playerProp).setButtonState(R.id.action_repeat, nextMode)
        onPlaybackModeChanged()
    }

    /**
     * The next video of the video playing goes with the mode now, not from the video after it (SmartTube #6437): Shuffle picks a random one
     */
    private fun onPlaybackModeChanged() {
        getController(VideoLoaderController::class.java)?.onPlaybackModeChanged()
    }

    private fun showPlaybackModeDialog() {
        if (playerProp == null) {
            return
        }

        val category = AppDialogUtil.createPlaybackModeCategory(
            requireNotNull(contextValue),
            videoProp
        ) {
            // Picked later: the player may be gone (e.g. the opaque dialog of Android 8 stops it)
            if (playerProp == null) {
                return@createPlaybackModeCategory
            }

            requireNotNull(playerProp).setButtonState(R.id.action_repeat, musicAutoplayManager.getPlaybackMode(videoProp))
            onPlaybackModeChanged()
        }

        val settingsPresenter = appDialogPresenter
        settingsPresenter.appendRadioCategory(category.title, category.options)
        settingsPresenter.showDialog()
    }

    private fun getNextRepeatMode(buttonState: Int): Int {
        val modeList = arrayOf(
            PlayerConstants.PLAYBACK_MODE_ALL,
            PlayerConstants.PLAYBACK_MODE_ONE,
            PlayerConstants.PLAYBACK_MODE_SHUFFLE,
            PlayerConstants.PLAYBACK_MODE_LIST,
            PlayerConstants.PLAYBACK_MODE_REVERSE_LIST,
            PlayerConstants.PLAYBACK_MODE_PAUSE,
            PlayerConstants.PLAYBACK_MODE_CLOSE
        )
        return requireNotNull(Helpers.getNextValue(modeList, buttonState))
    }

    private fun reorderSubtitles(subtitleFormats: MutableList<FormatItem>?) {
        if (subtitleFormats == null || subtitleFormats.isEmpty()) {
            return
        }

        // Move last format to the top
        val begin = if (subtitleFormats[0].isDefault) 1 else 0
        val topSubtitles = ArrayList<FormatItem>()
        for (item in playerData.lastSubtitleFormats) {
            if (item == null || item.language == null) { // skip empty formats
                continue
            }
            var index = 0
            while (index != -1) {
                index = subtitleFormats.indexOf(item)
                if (index != -1) {
                    topSubtitles.add(subtitleFormats.removeAt(index))
                }
            }
        }
        subtitleFormats.addAll(if (subtitleFormats.size < begin) 0 else begin, topSubtitles)
    }

    private fun showNotificationsDialog() {
        val video = videoProp ?: return
        val notificationStates = video.notificationStates ?: return
        if (playerProp == null) {
            return
        }

        val settingsPresenter = appDialogPresenter

        val items = ArrayList<OptionItem>()

        for (item in notificationStates) {
            items.add(
                UiOptionItem.from(item.title, { optionItem ->
                    if (optionItem.isSelected()) {
                        serviceManager.updateNotificationState(item) { error ->
                            MessageHelpers.showMessage(contextValue, ErrorMessages.describe(error))
                        }
                        // The player may be gone by the time a row is picked (the video is held weakly, see PlaybackPresenter.getVideo)
                        val currentVideo = videoProp
                        if (currentVideo != null) {
                            currentVideo.isSubscribed = true
                            syncCollaboratorSubscription(currentVideo)
                        }
                        playerProp?.setButtonState(R.id.action_subscribe, PlayerUI.BUTTON_ON)
                    }
                }, item.isSelected)
            )
        }

        settingsPresenter.appendRadioCategory(requireNotNull(contextValue).getString(R.string.header_notifications), items)
        settingsPresenter.showDialog(requireNotNull(contextValue).getString(R.string.header_notifications))
    }

    private fun showSoundOffDialog() {
        if (playerProp == null) {
            return
        }

        val settingsPresenter = appDialogPresenter
        val audioVolumeCategory = AppDialogUtil.createAudioVolumeCategory(requireNotNull(contextValue)) {
            applySoundOff(if (playerData.playerVolume == 0f) PlayerUI.BUTTON_OFF else PlayerUI.BUTTON_ON)
            playerProp?.updateVolume(playerData.playerVolume)
        }
        val pitchEffectCategory = AppDialogUtil.createPitchEffectCategory(requireNotNull(contextValue))
        settingsPresenter.appendCategory(audioVolumeCategory)
        settingsPresenter.appendCategory(pitchEffectCategory)
        settingsPresenter.showDialog(requireNotNull(contextValue).getString(R.string.player_volume))
    }

    private fun openChannel() {
        openChannel(videoProp)
    }

    /**
     * @param item the video, or a channel of its collaboration (see Video.collaborators)
     */
    private fun openChannel(item: Video?) {
        // Child mode keeps to the subscribed channels. Checked before the player goes to the background.
        ChildModeEntryPoint.from(contextValue).checkChannel(contextValue, item?.channelId) {
            startTempBackgroundMode(ChannelPresenter::class.java)
            ChannelEntryPoint.from(contextValue).openChannel(item)
        }
    }

    /**
     * The channels of the collaboration, as YouTube's Collaborators panel: each one opened, subscribed to or blocked
     */
    private fun showCollaborators(video: Video) {
        CollaboratorsPresenterEntryPoint.from(contextValue).show(
            video.collaborators,
            object : CollaboratorsPresenter.Listener {
                override fun onOpenChannel(channel: Video) {
                    openChannel(channel)
                }

                override fun onSubscriptionChanged(channel: Video) {
                    // The Subscribe button is the uploader's
                    if (playerProp != null && video === videoProp && Helpers.equals(channel.channelId, video.channelId)) {
                        video.isSubscribed = channel.isSubscribed
                        playerProp?.setButtonState(R.id.action_subscribe, if (video.isSubscribed) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
                    }
                }
            }
        )
    }

    /**
     * The uploader's row of the Collaborators panel follows the Subscribe button
     */
    private fun syncCollaboratorSubscription(video: Video) {
        for (channel in video.collaborators) {
            if (Helpers.equals(channel.channelId, video.channelId)) {
                channel.isSubscribed = video.isSubscribed
            }
        }
    }

    /**
     * The uploader's avatar, or the first two of a collaboration's channels
     */
    private fun getChannelIconUrls(metadata: MediaItemMetadata?): List<String> {
        val urls = ArrayList<String>()

        for (collaborator in metadata?.collaborators ?: emptyList<Collaborator>()) {
            collaborator.avatarUrl?.let { urls.add(it) }
        }

        if (urls.size < 2) {
            urls.clear()

            metadata?.authorImageUrl?.let { urls.add(it) }
        }

        return urls
    }

    private fun interface MediaItemObservable {
        fun call(item: MediaItem): Flow<Unit>
    }

    companion object {
        private val TAG = PlayerUIController::class.java.simpleName
        private const val SUGGESTIONS_RESET_TIMEOUT_MS = 500L

        /**
         * Of "English (auto-generated)", YouTube's last parenthesis (half or full width, e.g. "英语（自动生成）"): the language's name left
         */
        private val AUTO_NAME_SUFFIX = Regex("\\s*[(（][^()（）]*[)）]\\s*$")

        @VisibleForTesting
        fun markTentative(@Nullable options: List<OptionItem>?, lookup: BusyState?) {
            if (options == null) {
                return
            }

            for (option in options) {
                val format = UiOptionItem.toFormat(option)

                if (format != null && format.isDefault) {
                    option.updateBusyState(lookup)
                }
            }
        }
    }
}
