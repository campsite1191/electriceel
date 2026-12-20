package com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers

import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.KeyEvent
import androidx.annotation.Nullable
import androidx.annotation.VisibleForTesting
import com.liskovsoft.googlecommon.common.helpers.ServiceHelper
import com.liskovsoft.mediaserviceinterfaces.MediaItemService
import com.liskovsoft.mediaserviceinterfaces.data.Collaborator
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata
import com.liskovsoft.mediaserviceinterfaces.data.MediaSubtitle
import com.liskovsoft.mediaserviceinterfaces.data.NotificationState
import com.liskovsoft.mediaserviceinterfaces.data.PlaylistInfo
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.sharedutils.helpers.KeyHelpers
import com.liskovsoft.sharedutils.helpers.MessageHelpers
import com.liskovsoft.sharedutils.rx.RxHelper
import com.liskovsoft.smartyoutubetv2.common.R
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.BasePlayerController
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager.PlayerConstants
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager.PlayerUI
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.BusyState
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionCallback
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionCategory
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.liskovsoft.smartyoutubetv2.common.app.presenters.ChannelPresenter
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SearchPresenter
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.CollaboratorsPresenter
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.menu.VideoMenuPresenter
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.menu.VideoMenuPresenter.VideoMenuCallback
import com.liskovsoft.smartyoutubetv2.common.app.presenters.settings.AutoFrameRateSettingsPresenter
import com.liskovsoft.smartyoutubetv2.common.diagnostics.PlayerCommands
import com.liskovsoft.smartyoutubetv2.common.diagnostics.VideoStart
import com.liskovsoft.smartyoutubetv2.common.diagnostics.VideoStarts
import com.liskovsoft.smartyoutubetv2.common.exoplayer.other.StyledCaptions
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.FormatItem
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.track.MediaTrack
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.track.SubtitleTrack
import com.liskovsoft.smartyoutubetv2.common.misc.ChildModeManager
import com.liskovsoft.smartyoutubetv2.common.misc.DescriptionTimestamps
import com.liskovsoft.smartyoutubetv2.common.misc.DescriptionTimestamps.Timestamp
import com.liskovsoft.smartyoutubetv2.common.misc.DescriptionVideoLinks
import com.liskovsoft.smartyoutubetv2.common.misc.DescriptionVideoLinks.VideoLink
import com.liskovsoft.smartyoutubetv2.common.misc.MediaServiceManager
import com.liskovsoft.smartyoutubetv2.common.misc.MusicAutoplayManager
import com.liskovsoft.smartyoutubetv2.common.misc.SubscriptionsManager
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerClockData
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData
import com.liskovsoft.smartyoutubetv2.common.prefs.SearchData
import com.liskovsoft.smartyoutubetv2.common.prefs.SecondSubtitlesData
import com.liskovsoft.smartyoutubetv2.common.utils.AppDialogUtil
import com.liskovsoft.smartyoutubetv2.common.utils.ErrorMessages
import com.liskovsoft.smartyoutubetv2.common.utils.Utils
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager
import com.liskovsoft.youtubeapi.service.YouTubeSignInService
import io.reactivex.Observable
import io.reactivex.disposables.Disposable
import java.util.Collections
import java.util.Locale
import java.util.regex.Pattern

class PlayerUIController : BasePlayerController() {
    private val mHandler: Handler
    private val mMediaItemService: MediaItemService
    private var mSuggestionsController: SuggestionsController? = null
    private var mSubtitlesLookupController: SubtitlesLookupController? = null
    private var mSecondSubtitlesController: SecondSubtitlesController? = null

    /**
     * The subtitle list shown last (see showSubtitleList), and whether it's of the automatic ones: shown again when subtitles
     * come while it's shown (see onSubtitlesFound)
     */
    private var mShownSubtitleList: OptionCategory? = null
    private var mIsShownSubtitleListAuto = false

    /**
     * Of the subtitle list shown: its rows' titles, and the one it shows checked (see refreshSubtitleList)
     */
    private var mShownSubtitleTitles: List<String>? = null

    @Nullable
    private var mShownSubtitleChecked: String? = null

    /**
     * Of mOriginalSubtitlesVideoId's formats, its subtitles in the language it was made in (see MediaSubtitle#isOriginal), null for
     * none: the "Original language" row says their language (see getOriginalSubtitlesTitle)
     */
    @Nullable
    private var mOriginalSubtitles: MediaSubtitle? = null

    @Nullable
    private var mOriginalSubtitlesVideoId: String? = null
    private var mPlaylistInfos: List<PlaylistInfo>? = null
    private var mPlaylistInfosAction: Disposable? = null
    private var mEngineReady = false
    private var mDebugViewEnabled = false
    private var mIsMetadataLoaded = false
    private var mRatingCount = 0 // the like and dislike presses
    private var mFailedRating = 0 // the latest of the presses that failed
    private var mMetadata: MediaItemMetadata? = null // the player video's
    private var mConfirmedLikeStatus = -1 // the last rating YouTube took since the metadata came, -1 none
    private var mOverlayHideTimeMs = 0L
    private val mSuggestionsResetHandler = Runnable {
        getPlayer()?.resetSuggestedPosition()
    }
    private val mUiAutoHideHandler = Runnable {
        val player = getPlayer() ?: return@Runnable

        // Playing the video and dialog overlay isn't shown
        if (player.isPlaying() && !getAppDialogPresenter().isDialogShown()) {
            if (player.isControlsShown()) { // don't hide when suggestions is shown
                player.showOverlay(false)
                mOverlayHideTimeMs = System.currentTimeMillis()
            }
        } else {
            // in seeking state? doing recheck...
            enableUiAutoHideTimeout()
        }
    }
    private val mSetSubtitleButtonState = Runnable { setSubtitleButtonState() }
    private val mSetPlaylistAddButtonState = Runnable { setPlaylistAddButtonState() }

    init {
        mHandler = Handler(Looper.getMainLooper())

        val service = YouTubeServiceManager.instance()
        mMediaItemService = service.getMediaItemService()
    }

    override fun onInit() {
        mSuggestionsController = getController(SuggestionsController::class.java)
        mSubtitlesLookupController = getController(SubtitlesLookupController::class.java)
        mSecondSubtitlesController = getController(SecondSubtitlesController::class.java)

        val player = getPlayer()
        if (player != null) {
            // Could be set once per activity creation (view layout stuff)
            player.setResizeMode(getPlayerData().resizeMode)
            player.setAspectRatio(getPlayerData().aspectRatio)
        }
    }

    override fun onNewVideo(item: Video?) {
        enableUiAutoHideTimeout()

        if (item != null && item != getVideo()) {
            mIsMetadataLoaded = false // metadata isn't loaded yet at this point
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
        if (getPlayer() == null || !getPlayer()!!.isOverlayShown()) {
            return
        }

        enableUiAutoHideTimeout()
    }

    override fun onKeyDown(keyCode: Int): Boolean {
        disableUiAutoHideTimeout()
        disableSuggestionsResetTimeout()

        if (getPlayer() == null) {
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
        val player = getPlayer() ?: return

        val enabled = buttonState == PlayerUI.BUTTON_ON

        // First run
        if (FormatItem.SUBTITLE_NONE == getPlayerData().lastSubtitleFormat) {
            onSubtitleLongClicked()
            return
        }

        // Only default in the list
        val subtitleFormats = player.getSubtitleFormats()
        if (subtitleFormats == null || subtitleFormats.size == 1) {
            // Not known yet whether there are others (see SubtitlesLookupController): the lists show it
            if (mSubtitlesLookupController?.getBusyState()?.isBusy() == true) {
                onSubtitleLongClicked()
            }

            return
        }

        var matchedFormat: FormatItem? = null

        for (item in getPlayerData().lastSubtitleFormats) {
            if (isOffered(subtitleFormats, item)) {
                matchedFormat = item
                break
            }
        }

        // Match found
        if (matchedFormat != null) {
            val format = if (enabled) FormatItem.SUBTITLE_NONE else matchedFormat
            onSubtitlesPicked(format)
            player.setFormat(format)
            getPlayerData().setFormat(format)
            player.setButtonState(
                androidx.leanback.R.id.lb_control_closed_captioning,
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

        return if (SubtitleTrack.isOriginalChoice(format.language)) FormatItem.findOriginalSubtitles(formats, format) != null
        else formats.contains(format)
    }

    /**
     * The user picked the subtitles of the video, on or off: a command of the player's (see PlayerCommands#onSubtitles), and over the
     * error fixer's off for the video (see PlayerData#setSubtitlesOffFor)
     */
    private fun onSubtitlesPicked(format: FormatItem?) {
        val video = getVideo()
        val isOn = format != null && FormatItem.SUBTITLE_NONE != format && !format.isDefault
        PlayerCommands.onSubtitles(PlayerCommands.SOURCE_APP, isOn, getPlayer()?.getPositionMs() ?: -1)

        if (video != null) {
            getPlayerData().clearSubtitlesOffFor(video.videoId)
        }
    }

    private fun onSubtitleLongClicked() {
        if (getPlayer() == null) {
            return
        }

        fitVideoIntoDialog()

        val subtitlesOrigCategoryTitle = getContext()!!.getString(R.string.subtitle_category_title)
        val subtitlesAutoCategoryTitle = subtitlesOrigCategoryTitle + " (" + getContext()!!.getString(R.string.autogenerated) + ")"

        val settingsPresenter = getAppDialogPresenter()

        settingsPresenter.appendSingleButton(UiOptionItem.from(subtitlesOrigCategoryTitle) { showSubtitleList(false) })
        settingsPresenter.appendSingleButton(UiOptionItem.from(subtitlesAutoCategoryTitle) { showSubtitleList(true) })
        settingsPresenter.appendSingleButton(
            UiOptionItem.from(
                getContext()!!.getString(R.string.second_subtitles),
                getSecondSubtitlesName(),
                this::showSecondSubtitleList
            )
        )

        settingsPresenter.appendSingleSwitch(AppDialogUtil.createSubtitleChannelOption(getContext()))
        settingsPresenter.appendSingleSwitch(AppDialogUtil.createSentenceSubtitlesOption(getContext()))
        settingsPresenter.appendSingleSwitch(
            AppDialogUtil.createCaptionStylesOption(
                getContext(),
                isSubtitleSelected() && StyledCaptions.isTrackStyled()
            )
        )
        settingsPresenter.appendSingleSwitch(AppDialogUtil.createMuteCensoredWordsOption(getContext()))

        val stylesCategory = AppDialogUtil.createSubtitleStylesCategory(getContext())
        settingsPresenter.appendRadioCategory(stylesCategory.title, stylesCategory.options)

        val sizeCategory = AppDialogUtil.createSubtitleSizeCategory(getContext())
        settingsPresenter.appendRadioCategory(sizeCategory.title, sizeCategory.options)

        val positionCategory = AppDialogUtil.createSubtitlePositionCategory(getContext())
        settingsPresenter.appendRadioCategory(positionCategory.title, positionCategory.options)

        settingsPresenter.showDialog(subtitlesOrigCategoryTitle, mSetSubtitleButtonState)
    }

    /**
     * The video's own subtitles, or the automatic ones and their translations. "Subtitles disabled" is tentative while another
     * client is asked for subtitles the client's answer left out: its row shows a spinner till it's known (see
     * SubtitlesLookupController).
     */
    private fun showSubtitleList(isAuto: Boolean) {
        if (getPlayer() == null) {
            return
        }

        val origTitle = getContext()!!.getString(R.string.subtitle_category_title)
        val title = if (isAuto) origTitle + " (" + getContext()!!.getString(R.string.autogenerated) + ")" else origTitle
        val options = createSubtitleOptions(isAuto)
        val list = OptionCategory.radioList(title, options)
        val settingsPresenter = getAppDialogPresenter()
        settingsPresenter.appendCategory(list)
        settingsPresenter.showDialog()
        mShownSubtitleList = list
        mIsShownSubtitleListAuto = isAuto
        mShownSubtitleTitles = getTitles(options)
        mShownSubtitleChecked = getCheckedTitle(options)
    }

    /**
     * The languages the second subtitles can be in, shown under the subtitles (see SecondSubtitlesController)
     *
     * @param button the button that shows the list: it says the language picked
     */
    private fun showSecondSubtitleList(button: OptionItem) {
        val data = SecondSubtitlesData.instance(getContext())
        val picked = data.language
        val options = ArrayList<OptionItem>()
        options.add(
            UiOptionItem.from(getContext()!!.getString(R.string.modern_off), { pickSecondSubtitles(null, null, button) }, picked == null)
        )
        var isListed = false

        for (language in mSecondSubtitlesController?.getLanguages() ?: emptyList<SecondSubtitlesController.Language>()) {
            val isPicked = language.code == picked
            isListed = isListed or isPicked
            options.add(UiOptionItem.from(language.name, { pickSecondSubtitles(language.code, language.name, button) }, isPicked))
        }

        // Picked on a video that had it: still picked, for the videos that have it
        if (picked != null && !isListed) {
            val name = data.name ?: picked
            options.add(1, UiOptionItem.from(name, { pickSecondSubtitles(picked, name, button) }, true))
        }

        val settingsPresenter = getAppDialogPresenter()
        settingsPresenter.appendCategory(OptionCategory.radioList(getContext()!!.getString(R.string.second_subtitles), options))
        settingsPresenter.showDialog()
    }

    private fun pickSecondSubtitles(@Nullable language: String?, @Nullable name: String?, button: OptionItem) {
        SecondSubtitlesData.instance(getContext()).setLanguage(language, name)
        button.setDescription(getSecondSubtitlesName())
    }

    /**
     * The language of the second subtitles, or "Off"
     */
    private fun getSecondSubtitlesName(): String? {
        val name = SecondSubtitlesData.instance(getContext()).name
        val language = SecondSubtitlesData.instance(getContext()).language

        return if (language == null) getContext()!!.getString(R.string.modern_off) else name ?: language
    }

    /**
     * The rows of a subtitle list, as the player has the tracks now
     */
    private fun createSubtitleOptions(isAuto: Boolean): MutableList<OptionItem>? {
        val allFormats = getPlayer()!!.getSubtitleFormats()
        val formats = Helpers.filter(allFormats) { value -> value.isDefault || SubtitleTrack.isAuto(value.language) == isAuto }
        reorderSubtitles(formats)
        val onPicked = OptionCallback { option ->
            val format = UiOptionItem.toFormat(option)!!
            onSubtitlesPicked(format)
            enableSubtitleForChannel(!format.isDefault)

            // The player's view gone meanwhile (the list is an activity of its own, see PlaybackPresenter#getPlayer): the pick is
            // still saved, for the next video
            getPlayer()?.setFormat(format)

            getPlayerData().setFormat(format)
            // Checked in the list shown already: the player taking it isn't a change to show again (see refreshSubtitleList)
            mShownSubtitleChecked = option.getTitle().toString()
        }
        val options = UiOptionItem.from(formats, onPicked, getContext()!!.getString(R.string.subtitles_disabled))
        retitleAutoDubs(options, onPicked)
        addOriginalOption(options, allFormats, isAuto, onPicked)
        markTentative(options, mSubtitlesLookupController?.getBusyState() ?: BusyState())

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

            if (track == null || !SubtitleTrack.isAutoDub(track.format) || format.getTitle() == null) {
                continue
            }

            val language = AUTO_NAME_SUFFIX.matcher(format.getTitle()).replaceFirst("")
            val title = getContext()!!.getString(R.string.subtitle_auto_dub, if (language.isEmpty()) format.getTitle() else language)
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
        val title = if (isOfList) getOriginalSubtitlesTitle() else null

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
    @Nullable
    private fun getOriginalSubtitlesTitle(): String? {
        val video = getVideo()
        val subtitles = if (video != null && Helpers.equals(video.videoId, mOriginalSubtitlesVideoId)) mOriginalSubtitles else null
        val languageCode = subtitles?.getLanguageCode()

        if (languageCode == null || languageCode.isEmpty()) {
            return null
        }

        val language = toLanguageName(languageCode, Locale.getDefault())

        return getContext()!!.getString(R.string.subtitle_original, language)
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
        mOriginalSubtitlesVideoId = video.videoId
        mOriginalSubtitles = null
        val subtitles = formatInfo.getSubtitles() ?: return

        // Either: they're in one language (see VideoInfo#markOriginalTrack)
        for (subtitle in subtitles) {
            if (subtitle != null && (subtitle.isOriginal() || subtitle.isOriginalAuto())) {
                mOriginalSubtitles = subtitle
                return
            }
        }
    }

    /**
     * "Subtitles disabled" (the default) shows the spinner of the lookup (see SubtitlesLookupController#getBusyState). Every time,
     * not only while it runs: the row keeps the spinner's room in both states, so nothing moves when it ends.
     */
    @VisibleForTesting
    fun markTentative(@Nullable options: List<OptionItem>?, lookup: BusyState?) {
        if (options == null) {
            return
        }

        for (option in options) {
            val format = UiOptionItem.toFormat(option)

            if (format != null && format.isDefault) {
                option.setBusyState(lookup)
            }
        }
    }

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
        val shown = mShownSubtitleList

        if (shown == null || getPlayer() == null || !getAppDialogPresenter().isListShown(shown)) {
            return
        }

        val fresh = createSubtitleOptions(mIsShownSubtitleListAuto)

        if (getTitles(fresh) == mShownSubtitleTitles && Helpers.equals(getCheckedTitle(fresh), mShownSubtitleChecked)) {
            return
        }

        getAppDialogPresenter().goBack()
        showSubtitleList(mIsShownSubtitleListAuto)
    }

    /**
     * Sorted
     */
    @VisibleForTesting
    fun getTitles(@Nullable options: List<OptionItem>?): List<String> {
        val titles = ArrayList<String>()

        if (options != null) {
            for (option in options) {
                titles.add(option.getTitle().toString())
            }
        }

        Collections.sort(titles)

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
                    return option.getTitle().toString()
                }
            }
        }

        return null
    }

    private fun onPlaylistAddClicked() {
        fitVideoIntoDialog()

        if (mPlaylistInfos == null) {
            AppDialogUtil.showAddToPlaylistDialog(getContext(), getVideo(), null)
        } else {
            AppDialogUtil.showAddToPlaylistDialog(getContext(), getVideo(), null, mPlaylistInfos, mSetPlaylistAddButtonState)
        }
    }

    private fun onDebugInfoClicked(buttonState: Int) {
        if (getPlayer() == null) {
            return
        }

        val enabled = buttonState == PlayerUI.BUTTON_ON

        mDebugViewEnabled = !enabled
        showDebugInfo()
    }

    override fun onEngineInitialized() {
        if (getPlayer() == null) {
            return
        }

        mEngineReady = true

        if (isEmbedPlayer()) {
            return
        }

        // Activate debug infos/show ui after engine restarting (buffering, sound shift, error?).
        showDebugInfo()
    }

    override fun onVideoLoaded(item: Video?) {
        val player = getPlayer() ?: return

        player.updateEndingTime()
        applySoundOffButtonState()
        applyAudioOnlyButtonState()
    }

    override fun onSeekEnd() {
        val player = getPlayer() ?: return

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
        val player = getPlayer() ?: return

        player.updateEndingTime()
    }

    override fun onViewResumed() {
        val player = getPlayer() ?: return

        // Reset temp mode.
        getSearchData().setTempBackgroundModeClass(null)

        // Activate debug infos when restoring after PIP.
        showDebugInfo()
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
        val player = getPlayer() ?: return

        player.setButtonState(R.id.action_thumbs_up, PlayerUI.BUTTON_OFF)
        player.setButtonState(R.id.action_thumbs_down, PlayerUI.BUTTON_OFF)
        player.setChannelIcons(null)
        player.setButtonState(R.id.action_playlist_add, PlayerUI.BUTTON_OFF)
        player.setButtonState(androidx.leanback.R.id.lb_control_closed_captioning, PlayerUI.BUTTON_OFF)
        player.setButtonState(R.id.action_video_speed, PlayerUI.BUTTON_OFF)
        player.setButtonState(R.id.action_chat, PlayerUI.BUTTON_OFF)
        player.setButtonState(R.id.action_subscribe, PlayerUI.BUTTON_OFF)
        // The clocks button is for that video only: the next one starts with the setting
        applyClocksAutoHide(PlayerClockData.instance(getContext()).isAutoHideEnabled)
    }

    /**
     * Whether the top right corner clocks of the video playing show and hide with the controls, by the clocks button till the next
     * video. On (highlighted): they auto-hide.
     */
    private fun applyClocksAutoHide(autoHide: Boolean) {
        val player = getPlayer() ?: return

        player.setCornerClocksAutoHide(autoHide)
        player.setButtonState(R.id.action_clocks, if (autoHide) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
    }

    override fun onEngineReleased() {
        Log.d(TAG, "Engine released. Disabling all callbacks...")
        mEngineReady = false

        disposeTimeouts()
    }

    override fun onMetadata(metadata: MediaItemMetadata?) {
        val player = getPlayer() ?: return

        mIsMetadataLoaded = true
        if (getPlayerData().seekPreviewMode != PlayerData.SEEK_PREVIEW_NONE) {
            player.loadStoryboard()
        }
        mMetadata = metadata
        mConfirmedLikeStatus = -1
        setLikeButtons(metadata?.getLikeStatus() ?: 0)
        if (getPlayerTweaksData().isRealChannelIconEnabled) {
            player.setChannelIcons(getChannelIconUrls(metadata))
        }
        setPlaylistAddButtonStateCached()
        setSubtitleButtonState()
        player.setButtonState(R.id.action_subscribe, if (metadata?.isSubscribed() == true) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
        player.setButtonState(R.id.action_afr, if (getPlayerData().isAfrEnabled) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
    }

    override fun onSuggestionItemLongClicked(item: Video?) {
        if (item == null) {
            return
        }

        VideoMenuPresenter.instance(getContext()).showMenu(item) { videoItem, action ->
            val itemGroup = item.getGroup() // read once: a weak reference

            val player = getPlayer()
            if (player == null || itemGroup == null)
                return@showMenu

            if (action == VideoMenuCallback.ACTION_REMOVE_FROM_PLAYLIST
                || action == VideoMenuCallback.ACTION_REMOVE || action == VideoMenuCallback.ACTION_HIDE
            ) {
                val id = itemGroup.getId()
                val group = VideoGroup.from(videoItem)
                group.setId(id)
                player.removeSuggestions(group)
            } else if (action == VideoMenuCallback.ACTION_ADD_TO_QUEUE
                || action == VideoMenuCallback.ACTION_REMOVE_FROM_QUEUE
                || action == VideoMenuCallback.ACTION_PLAY_NEXT
            ) {
                val title = getContext()!!.getString(R.string.action_playback_queue)
                val id = title.hashCode()
                val newItem = videoItem.copy()
                val group = VideoGroup.from(newItem, 0)
                group.setTitle(title)
                group.setId(id)
                group.setType(MediaGroup.TYPE_PLAYBACK_QUEUE)
                newItem.setGroup(group)
                if (action == VideoMenuCallback.ACTION_PLAY_NEXT) {
                    group.setAction(VideoGroup.ACTION_PREPEND)
                }
                if (action == VideoMenuCallback.ACTION_REMOVE_FROM_QUEUE) {
                    player.removeSuggestions(group)
                } else {
                    player.updateSuggestions(group)
                    player.setNextTitle(mSuggestionsController?.getNext())
                }
            }
        }
    }

    private fun onDislikeClicked(buttonState: Int) {
        if (getPlayer() == null)
            return

        val dislike = buttonState == PlayerUI.BUTTON_ON

        // The button changes only with a rating sent: else it showed one YouTube never got
        if (!mIsMetadataLoaded) {
            MessageHelpers.showMessage(getContext(), R.string.wait_data_loading)
            return
        }

        if (!YouTubeSignInService.instance().isSigned()) {
            MessageHelpers.showMessage(getContext(), R.string.msg_signed_users_only)
            return
        }

        getPlayer()!!.setButtonState(R.id.action_thumbs_down, if (!dislike) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)

        if (!dislike) {
            rate({ item -> mMediaItemService.setDislikeObserve(item) }, MediaItemMetadata.LIKE_STATUS_DISLIKE)
        } else {
            rate({ item -> mMediaItemService.removeDislikeObserve(item) }, MediaItemMetadata.LIKE_STATUS_INDIFFERENT)
        }
    }

    private fun onLikeClicked(buttonState: Int) {
        if (getPlayer() == null)
            return

        val like = buttonState == PlayerUI.BUTTON_ON

        // The button changes only with a rating sent: else it showed one YouTube never got
        if (!mIsMetadataLoaded) {
            MessageHelpers.showMessage(getContext(), R.string.wait_data_loading)
            return
        }

        if (!YouTubeSignInService.instance().isSigned()) {
            MessageHelpers.showMessage(getContext(), R.string.msg_signed_users_only)
            return
        }

        getPlayer()!!.setButtonState(R.id.action_thumbs_up, if (!like) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)

        if (!like) {
            rate({ item -> mMediaItemService.setLikeObserve(item) }, MediaItemMetadata.LIKE_STATUS_LIKE)
        } else {
            rate({ item -> mMediaItemService.removeLikeObserve(item) }, MediaItemMetadata.LIKE_STATUS_INDIFFERENT)
        }
    }

    /**
     * Sends the rating the buttons show now (likeStatus). Once the last press failed, the buttons show the rating YouTube has, as
     * each press still sent is answered. Not after another video came.
     */
    private fun rate(request: MediaItemObservable, likeStatus: Int) {
        val video = getVideo() ?: run {
            Log.e(TAG, "Seems that video isn't initialized yet. Cancelling...")
            return
        }

        val rating = ++mRatingCount
        val videoId = video.videoId

        RxHelper.execute(request.call(video.mediaItem ?: video.toMediaItem()), null, { error ->
            Log.e(TAG, String.format("Can't rate the video: %s", error?.message))

            if (isPlayerVideo(videoId)) {
                mFailedRating = Math.max(mFailedRating, rating)

                if (mFailedRating == mRatingCount) {
                    setYouTubeLikeButtons(videoId)
                }
            }

            MessageHelpers.showLongMessage(getContext(), ErrorMessages.describe(error))
        }, {
            if (!isPlayerVideo(videoId)) {
                return@execute
            }

            mConfirmedLikeStatus = likeStatus

            // The last press failed before this one was answered
            if (mFailedRating == mRatingCount) {
                setYouTubeLikeButtons(videoId)
            }
        })
    }

    /**
     * The rating YouTube has: the last one it took since the metadata came, otherwise the metadata's. That one has the ratings
     * still sent and none that failed (see MediaItemMetadataImpl of MediaServiceCore), even when it came while one was sent.
     */
    private fun setYouTubeLikeButtons(videoId: String?) {
        if (mConfirmedLikeStatus != -1) {
            setLikeButtons(mConfirmedLikeStatus)
        } else if (mMetadata != null && Helpers.equals(mMetadata!!.getVideoId(), videoId)) {
            setLikeButtons(mMetadata!!.getLikeStatus())
        }
    }

    private fun isPlayerVideo(videoId: String?): Boolean {
        val video = getVideo()
        return getPlayer() != null && video != null && Helpers.equals(video.videoId, videoId)
    }

    private fun setLikeButtons(likeStatus: Int) {
        getPlayer()?.setButtonState(R.id.action_thumbs_up, if (likeStatus == MediaItemMetadata.LIKE_STATUS_LIKE) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
        getPlayer()?.setButtonState(R.id.action_thumbs_down, if (likeStatus == MediaItemMetadata.LIKE_STATUS_DISLIKE) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
    }

    private fun onSeekInterval() {
        fitVideoIntoDialog()

        val settingsPresenter = getAppDialogPresenter()

        AppDialogUtil.appendSeekIntervalDialogItems(getContext(), settingsPresenter, getPlayerData(), true)

        settingsPresenter.showDialog()
    }

    private fun onVideoInfoClicked() {
        fitVideoIntoDialog()

        if (!mIsMetadataLoaded) {
            MessageHelpers.showMessage(getContext(), R.string.wait_data_loading)
            return
        }

        val video = getVideo() ?: return

        val description = video.description

        if (description == null || description.isEmpty()) {
            MessageHelpers.showMessage(getContext(), R.string.description_not_found)
            return
        }

        val dialogPresenter = getAppDialogPresenter()

        val title = String.format("%s - %s", video.getTitleFull(), video.getAuthor())

        dialogPresenter.appendLongTextCategory(title, UiOptionItem.from(description))

        dialogPresenter.showDialog(title)
    }

    /**
     * The time codes of the description, a line each: the one playing is selected, and one selected is played from
     */
    private fun onTimestampsClicked() {
        if (!mIsMetadataLoaded) {
            MessageHelpers.showMessage(getContext(), R.string.wait_data_loading)
            return
        }

        val video = getVideo()
        val player = getPlayer()

        if (video == null || player == null) {
            return
        }

        val timestamps = DescriptionTimestamps.parse(video.description, player.getDurationMs())

        if (timestamps.isEmpty()) {
            MessageHelpers.showMessage(getContext(), R.string.timestamps_not_found)
            return
        }

        val dialogPresenter = getAppDialogPresenter()
        val current = DescriptionTimestamps.current(timestamps, player.getPositionMs())
        val options = ArrayList<OptionItem>()

        for (timestamp in timestamps) {
            options.add(
                UiOptionItem.from(timestamp.text, {
                    dialogPresenter.closeDialog()

                    val currentPlayer = getPlayer()
                    if (currentPlayer != null) {
                        // As a chapter does (see PlaybackPresenter.setPosition)
                        currentPlayer.setPositionMs(timestamp.positionMs)
                        currentPlayer.setPlayWhenReady(true)
                        currentPlayer.showOverlay(false)
                    }
                }, timestamp == current)
            )
        }

        // Only once there's a dialog: the hooks stay until a dialog closes, so the next one (e.g. a suggestion's menu) would get them
        fitVideoIntoDialog()

        dialogPresenter.appendRadioCategory(getContext()!!.getString(R.string.action_timestamps), options)

        dialogPresenter.showDialog(video.getTitle())
    }

    /**
     * The links of the description to other videos, a line each: one selected is played, from its time if it has one
     */
    private fun onVideoLinksClicked() {
        if (!mIsMetadataLoaded) {
            MessageHelpers.showMessage(getContext(), R.string.wait_data_loading)
            return
        }

        val video = getVideo() ?: return

        val links = DescriptionVideoLinks.parse(video.description, video.videoId)

        if (links.isEmpty()) {
            MessageHelpers.showMessage(getContext(), R.string.video_links_not_found)
            return
        }

        val dialogPresenter = getAppDialogPresenter()
        val options = ArrayList<OptionItem>()

        for (link in links) {
            options.add(
                UiOptionItem.from(link.text, {
                    dialogPresenter.closeDialog()
                    // Not by the address, as a link of the description is (see Utils.openUrlInternally): one with a playlist (&list=)
                    // would open the playlist
                    getPlaybackPresenter().openVideo(link.videoId, false, link.positionMs, false, VideoStart.TRIGGER_OPEN)
                })
            )
        }

        // Only once there's a dialog: the hooks stay until a dialog closes, so the next one (e.g. a suggestion's menu) would get them
        fitVideoIntoDialog()

        dialogPresenter.appendStringsCategory(getContext()!!.getString(R.string.action_video_links), options)

        dialogPresenter.showDialog(video.getTitle())
    }

    private fun onSearchClicked() {
        startTempBackgroundMode(SearchPresenter::class.java)
        SearchPresenter.instance(getContext()).startSearch(null)
    }

    private fun finishToBackground() {
        val player = getPlayer() ?: return

        player.showOverlay(false)
        player.blockEngine(true)
        player.finish()
    }

    override fun onButtonClicked(buttonId: Int, buttonState: Int) {
        val player = getPlayer() ?: return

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
            val video = getVideo()

            if (video != null && video.hasCollaborators()) {
                showCollaborators(video)
            } else {
                openChannel()
            }
        } else if (buttonId == R.id.action_playback_queue) {
            AppDialogUtil.showPlaybackQueueDialog(getContext()) { item ->
                VideoStarts.start(item.videoId, VideoStart.TRIGGER_QUEUE)
                getMainController()?.onNewVideo(item)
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
        } else if (buttonId == R.id.action_video_stats) {
            onDebugInfoClicked(buttonState)
        } else if (buttonId == R.id.action_playlist_add) {
            onPlaylistAddClicked()
        } else if (buttonId == androidx.leanback.R.id.lb_control_closed_captioning) {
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
            AutoFrameRateSettingsPresenter.instance(getContext()).show {
                applyAfr(if (getPlayerData().isAfrEnabled) PlayerUI.BUTTON_OFF else PlayerUI.BUTTON_ON)
            }
        } else if (buttonId == R.id.action_repeat) {
            showPlaybackModeDialog()
        } else if (buttonId == androidx.leanback.R.id.lb_control_closed_captioning) {
            onSubtitleLongClicked()
        }
    }

    private fun disableUiAutoHideTimeout() {
        Log.d(TAG, "Stopping auto hide ui timer...")
        mHandler.removeCallbacks(mUiAutoHideHandler)
    }

    private fun enableUiAutoHideTimeout() {
        Log.d(TAG, "Starting auto hide ui timer...")
        disableUiAutoHideTimeout()
        val timeoutMs = getUiHideTimeoutMs()
        if (mEngineReady && timeoutMs > 0) {
            mHandler.postDelayed(mUiAutoHideHandler, timeoutMs)
        }
    }

    /**
     * The seek bar and its preview alone may have a timeout of their own (#177), the rest of the controls have the main one
     * @return 0 never
     */
    private fun getUiHideTimeoutMs(): Long {
        val seekUiTimeoutMs = getPlayerData().seekUiHideTimeoutMs

        if (seekUiTimeoutMs != PlayerData.SEEK_UI_HIDE_SAME_AS_CONTROLS && getPlayer() != null && getPlayer()!!.isSeekUiShown()) {
            return seekUiTimeoutMs.toLong()
        }

        return getPlayerData().uiHideTimeoutSec * 1_000L
    }

    private fun disableSuggestionsResetTimeout() {
        Log.d(TAG, "Stopping reset position timer...")
        mHandler.removeCallbacks(mSuggestionsResetHandler)
    }

    private fun enableSuggestionsResetTimeout() {
        Log.d(TAG, "Starting reset position timer...")
        disableSuggestionsResetTimeout()
        if (mEngineReady) {
            mHandler.postDelayed(mSuggestionsResetHandler, SUGGESTIONS_RESET_TIMEOUT_MS)
        }
    }

    private fun disposeTimeouts() {
        disableUiAutoHideTimeout()
        disableSuggestionsResetTimeout()
    }

    private fun callMediaItemObservable(callable: MediaItemObservable) {
        val video = getVideo() ?: run {
            Log.e(TAG, "Seems that video isn't initialized yet. Cancelling...")
            return
        }

        val observable = callable.call(video.mediaItem ?: video.toMediaItem())

        RxHelper.execute(observable)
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
            val video = getVideo()
            val player = getPlayer()
            if (video != null && player != null &&
                (video.isUnplayable || video.isUpcoming) && player.isControlsShown()
            ) {
                player.finish()
            }

            // Back key cooling
            if (System.currentTimeMillis() - mOverlayHideTimeMs < 1_000) {
                return true
            }
        }

        return false
    }

    private fun handleMenuKey(keyCode: Int): Boolean {
        val player = getPlayer() ?: return false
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
        val player = getPlayer() ?: return false

        val controlsShown = player.isOverlayShown()

        if (KeyHelpers.isConfirmKey(keyCode) && !controlsShown) {
            when (getPlayerData().getOKButtonBehavior()) {
                PlayerData.OK_ONLY_UI -> {
                    player.showOverlay(true)
                    return true // don't show ui
                }
                PlayerData.OK_UI_AND_PAUSE -> {
                    // NOP
                }
                PlayerData.OK_ONLY_PAUSE -> {
                    player.setPlayWhenReady(!player.getPlayWhenReady())
                    return true // don't show ui
                }
                PlayerData.OK_TOGGLE_SPEED -> {
                    getMainController()?.onButtonClicked(R.id.action_video_speed, player.getButtonState(R.id.action_video_speed))
                    val speed = getPlayerData().speed
                    MessageHelpers.showMessage(getContext(), String.format("%sx", speed))
                    return true
                }
            }
        }

        return false
    }

    private fun handleStopKey(keyCode: Int): Boolean {
        if (KeyHelpers.isStopKey(keyCode)) {
            val player = getPlayer()
            if (player != null) {
                player.finish()
                return true
            }
        }

        return false
    }

    private fun handleNumKeys(keyCode: Int): Boolean {
        if (getPlayerData().isNumberKeySeekEnabled && keyCode >= KeyEvent.KEYCODE_0 && keyCode <= KeyEvent.KEYCODE_9) {
            val player = getPlayer()
            if (player != null && player.getDurationMs() > 0) {
                val seekPercent = (keyCode - KeyEvent.KEYCODE_0) / 10f
                val positionMs = (player.getDurationMs() * seekPercent).toLong()

                if (refuseRewind(positionMs)) {
                    return false
                }

                player.setPositionMs(positionMs)
                getController(VideoStateController::class.java)?.onSeekPositionChanged(positionMs) // disable live window
                MessageHelpers.showMessage(getContext(), ServiceHelper.millisToTimeText(positionMs))
            }
        }

        return false
    }

    private fun handlePlayPauseKey(keyCode: Int): Boolean {
        val player = getPlayer()
        if (keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE && player != null) {
            player.setPlayWhenReady(!player.getPlayWhenReady())
            enableUiAutoHideTimeout() // TODO: move out somehow
            return true
        }

        return false
    }

    private fun handleNextFrameKey(keyCode: Int): Boolean {
        val player = getPlayer()
        if (KeyHelpers.isNextFrameKey(keyCode) && player != null) {
            player.nextFrame()
            enableUiAutoHideTimeout()
            return true
        }

        return false
    }

    private fun handleLeftRightSkip(keyCode: Int): Boolean {
        val player = getPlayer() ?: return false
        val video = getVideo() ?: return false

        if (player.isOverlayShown() ||
            (video.belongsToShortsGroup() && !getPlayerTweaksData().isQuickSkipShortsEnabled ||
                    (!video.belongsToShortsGroup() && !getPlayerTweaksData().isQuickSkipVideosEnabled))
        ) {
            return false
        }

        if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
            getMainController()?.onNextClicked()
            return true // hide ui
        }

        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
            getMainController()?.onPreviousClicked()
            return true // hide ui
        }

        return false
    }

    private fun handleUpDownSkip(keyCode: Int): Boolean {
        val player = getPlayer() ?: return false
        val video = getVideo() ?: return false

        if (player.isOverlayShown() ||
            (video.belongsToShortsGroup() && !getPlayerTweaksData().isQuickSkipShortsAltEnabled ||
                    (!video.belongsToShortsGroup() && !getPlayerTweaksData().isQuickSkipVideosAltEnabled))
        ) {
            return false
        }

        if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            getMainController()?.onNextClicked()
            return true // hide ui
        }

        if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
            getMainController()?.onPreviousClicked()
            return true // hide ui
        }

        return false
    }

    /**
     * Up skips to the next chapter of a regular video (see PlayerTweaksData#isQuickSkipChaptersEnabled). The cards and the Modern
     * player's controls leave it to this (see PlaybackFragment#isDpadUpNextChapter).
     */
    private fun handleUpSkip(keyCode: Int): Boolean {
        val player = getPlayer() ?: return false
        val video = getVideo() ?: return false

        if (player.isOverlayShown() || video.belongsToShortsGroup() || !getPlayerTweaksData().isQuickSkipChaptersEnabled) {
            return false
        }

        if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
            mSuggestionsController?.onNextChapter()
            return true // hide ui
        }

        return false
    }

    private fun setPlaylistAddButtonStateCached() {
        val video = getVideo() ?: return

        val videoId = video.videoId
        mPlaylistInfos = null
        // The answer for the previous video, when it comes late, isn't this one's
        RxHelper.disposeActions(mPlaylistInfosAction)
        mPlaylistInfosAction =
            YouTubeServiceManager.instance().getMediaItemService().getPlaylistsInfoObserve(videoId)
                .subscribe(
                    { videoPlaylistInfos ->
                        val currentVideo = getVideo()
                        if (currentVideo == null || !Helpers.equals(currentVideo.videoId, videoId)) {
                            return@subscribe
                        }

                        mPlaylistInfos = videoPlaylistInfos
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
        val player = getPlayer() ?: return
        val playlistInfos = mPlaylistInfos ?: return

        val isSelected = AppDialogUtil.isInAnyPlaylist(getContext(), getVideo(), playlistInfos)

        player.setButtonState(R.id.action_playlist_add, if (isSelected) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
    }

    private fun setSubtitleButtonState() {
        val player = getPlayer() ?: return

        player.setButtonState(
            androidx.leanback.R.id.lb_control_closed_captioning,
            if (isSubtitleEnabled() && isSubtitleSelected()) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF
        )
    }

    private fun startTempBackgroundMode(clazz: Class<*>) {
        val searchData = getSearchData()
        if (searchData.isTempBackgroundModeEnabled) {
            searchData.setTempBackgroundModeClass(clazz)
            finishToBackground()
        }
    }

    private fun isSubtitleSelected(): Boolean {
        val player = getPlayer() ?: return false

        val subtitleFormats = player.getSubtitleFormats() ?: return false

        var isSelected = false

        for (subtitle in subtitleFormats) {
            if (subtitle.isSelected && !subtitle.isDefault) {
                isSelected = true
                break
            }
        }

        return isSelected
    }

    private fun isSubtitleEnabled(): Boolean =
        !getPlayerData().isSubtitlesPerChannelEnabled || getPlayerData().isSubtitlesPerChannelEnabled(getChannelId())

    private fun enableSubtitleForChannel(enable: Boolean) {
        if (getPlayer() == null || !getPlayerData().isSubtitlesPerChannelEnabled) {
            return
        }

        val channelId = getChannelId()
        if (enable) {
            getPlayerData().enableSubtitlesPerChannel(channelId)
        } else {
            getPlayerData().disableSubtitlesPerChannel(channelId)
        }
    }

    private fun getChannelId(): String? = getVideo()?.channelId

    private fun onSubscribe(buttonState: Int) {
        if (getPlayer() == null || getVideo() == null) {
            return
        }

        if (!mIsMetadataLoaded) {
            MessageHelpers.showMessage(getContext(), R.string.wait_data_loading)
            return
        }

        val video = getVideo() ?: return

        if (buttonState == PlayerUI.BUTTON_OFF) {
            callMediaItemObservable { item -> mMediaItemService.subscribeObserve(item) }
        } else {
            callMediaItemObservable { item -> mMediaItemService.unsubscribeObserve(item) }
        }

        video.isSubscribed = buttonState == PlayerUI.BUTTON_OFF
        SubscriptionsManager.instance(getContext()).onSubscriptionChanged(video.channelId, video.getAuthor(), video.isSubscribed)
        syncCollaboratorSubscription(video)
        getPlayer()?.setButtonState(R.id.action_subscribe, if (buttonState == PlayerUI.BUTTON_OFF) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
    }

    private fun applySoundOff(buttonState: Int) {
        val player = getPlayer() ?: return

        if (buttonState == PlayerUI.BUTTON_OFF) {
            player.setFormat(FormatItem.NO_AUDIO)
            getPlayerData().setSoundOff(true)
        } else if (getPlayerData().isSoundOff || isNoAudio(player.getAudioFormat())) {
            // The audio format isn't saved here: it's the policy ranking's, or the one picked for this video
            getPlayerData().setSoundOff(false)

            var tempFormat = getPlayerData().tempAudioFormat

            // No audio picked for this video
            if (tempFormat != null && tempFormat.isDefault) {
                getPlayerData().setTempAudioFormat(null)
                tempFormat = null
            }

            if (tempFormat != null) {
                player.setFormat(tempFormat)
            } else {
                player.selectAudioByPolicy()
            }
        }

        player.setButtonState(R.id.action_sound_off, if (buttonState == PlayerUI.BUTTON_OFF) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
    }

    private fun isNoAudio(audioFormat: FormatItem?): Boolean = audioFormat != null && audioFormat.isDefault

    private fun applySoundOffButtonState() {
        val player = getPlayer()
        val audioFormat = player?.getAudioFormat()
        if (player != null && audioFormat != null) {
            player.setButtonState(
                R.id.action_sound_off,
                if (audioFormat.isDefault || getPlayerData().getPlayerVolume() == 0f) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF
            )
        }
    }

    /**
     * Audio only: the video track off for every video, till it's on again (see PlayerData#setVideoOff). Its formats aren't downloaded
     * while it's off. Turned on again, it's the format picked for this video, or the one of the settings.
     */
    private fun applyAudioOnly(buttonState: Int) {
        if (getPlayer() == null) {
            return
        }

        if (buttonState == PlayerUI.BUTTON_OFF) {
            getPlayerData().setVideoOff(true)
            getPlayer()!!.setFormat(FormatItem.NO_VIDEO)
            // FIX: no frames to match: the original mode restored, the surface's frame rate cleared (see AutoFrameRateController#skipAfr).
            // They stayed the video's.
            val afrController = getController(AutoFrameRateController::class.java)

            if (afrController != null && getPlayerData().isAfrEnabled) {
                afrController.applyAfr()
            }
        } else {
            getPlayerData().setVideoOff(false)

            val tempFormat = getPlayerData().tempVideoFormat

            if (tempFormat != null) {
                getPlayer()!!.setFormat(tempFormat)
            } else {
                getPlayer()!!.selectVideoByPolicy()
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
        val player = getPlayer()
        if (player != null) {
            player.setButtonState(R.id.action_audio_only, if (getPlayerData().isVideoOff) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
        }
    }

    private fun applyAfr(buttonState: Int) {
        if (getPlayer() == null) {
            return
        }

        getPlayerData().setAfrEnabled(buttonState == PlayerUI.BUTTON_OFF)
        getController(AutoFrameRateController::class.java)?.applyAfr()
        getPlayer()!!.setButtonState(R.id.action_afr, if (buttonState == PlayerUI.BUTTON_OFF) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
    }

    private fun applyRepeatMode(buttonState: Int) {
        if (getPlayer() == null) {
            return
        }

        val nextMode = getNextRepeatMode(buttonState)

        // The mode of the music videos in a music video, with Music autoplay on
        MusicAutoplayManager.setPlaybackMode(getContext(), getVideo(), nextMode)
        getPlayer()!!.setButtonState(R.id.action_repeat, nextMode)
        onPlaybackModeChanged()
    }

    /**
     * The next video of the video playing goes with the mode now, not from the video after it (SmartTube #6437): Shuffle picks a random one
     */
    private fun onPlaybackModeChanged() {
        getController(VideoLoaderController::class.java)?.onPlaybackModeChanged()
    }

    private fun showPlaybackModeDialog() {
        if (getPlayer() == null) {
            return
        }

        val category = AppDialogUtil.createPlaybackModeCategory(
            getContext(), getVideo()
        ) {
            // Picked later: the player may be gone (e.g. the opaque dialog of Android 8 stops it)
            if (getPlayer() == null) {
                return@createPlaybackModeCategory
            }

            getPlayer()!!.setButtonState(R.id.action_repeat, MusicAutoplayManager.getPlaybackMode(getContext(), getVideo()))
            onPlaybackModeChanged()
        }

        val settingsPresenter = getAppDialogPresenter()
        settingsPresenter.appendRadioCategory(category.title, category.options)
        settingsPresenter.showDialog()
    }

    private fun getNextRepeatMode(buttonState: Int): Int {
        val modeList = arrayOf(
            PlayerConstants.PLAYBACK_MODE_ALL, PlayerConstants.PLAYBACK_MODE_ONE, PlayerConstants.PLAYBACK_MODE_SHUFFLE,
            PlayerConstants.PLAYBACK_MODE_LIST, PlayerConstants.PLAYBACK_MODE_REVERSE_LIST, PlayerConstants.PLAYBACK_MODE_PAUSE,
            PlayerConstants.PLAYBACK_MODE_CLOSE
        )
        return Helpers.getNextValue(modeList, buttonState)!!
    }

    private fun reorderSubtitles(subtitleFormats: MutableList<FormatItem>?) {
        if (subtitleFormats == null || subtitleFormats.isEmpty()) {
            return
        }

        // Move last format to the top
        val begin = if (subtitleFormats[0].isDefault) 1 else 0
        val topSubtitles = ArrayList<FormatItem>()
        for (item in getPlayerData().lastSubtitleFormats) {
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
        val video = getVideo() ?: return
        val notificationStates = video.notificationStates ?: return
        if (getPlayer() == null) {
            return
        }

        val settingsPresenter = getAppDialogPresenter()

        val items = ArrayList<OptionItem>()

        for (item in notificationStates) {
            items.add(
                UiOptionItem.from(item.getTitle(), { optionItem ->
                    if (optionItem.isSelected()) {
                        MediaServiceManager.instance().setNotificationState(item) { error ->
                            MessageHelpers.showMessage(getContext(), ErrorMessages.describe(error))
                        }
                        // The player may be gone by the time a row is picked (the video is held weakly, see PlaybackPresenter.getVideo)
                        val currentVideo = getVideo()
                        if (currentVideo != null) {
                            currentVideo.isSubscribed = true
                            syncCollaboratorSubscription(currentVideo)
                        }
                        getPlayer()?.setButtonState(R.id.action_subscribe, PlayerUI.BUTTON_ON)
                    }
                }, item.isSelected())
            )
        }

        settingsPresenter.appendRadioCategory(getContext()!!.getString(R.string.header_notifications), items)
        settingsPresenter.showDialog(getContext()!!.getString(R.string.header_notifications))
    }

    private fun showSoundOffDialog() {
        if (getPlayer() == null) {
            return
        }

        val settingsPresenter = getAppDialogPresenter()
        val audioVolumeCategory = AppDialogUtil.createAudioVolumeCategory(getContext()) {
            applySoundOff(if (getPlayerData().getPlayerVolume() == 0f) PlayerUI.BUTTON_OFF else PlayerUI.BUTTON_ON)
            getPlayer()?.setVolume(getPlayerData().getPlayerVolume())
        }
        val pitchEffectCategory = AppDialogUtil.createPitchEffectCategory(getContext())
        settingsPresenter.appendCategory(audioVolumeCategory)
        settingsPresenter.appendCategory(pitchEffectCategory)
        settingsPresenter.showDialog(getContext()!!.getString(R.string.player_volume))
    }

    private fun openChannel() {
        openChannel(getVideo())
    }

    /**
     * @param item the video, or a channel of its collaboration (see Video.collaborators)
     */
    private fun openChannel(item: Video?) {
        // Child mode keeps to the subscribed channels. Checked before the player goes to the background.
        ChildModeManager.instance(getContext()).checkChannel(getContext(), item?.channelId) {
            startTempBackgroundMode(ChannelPresenter::class.java)
            ChannelPresenter.instance(getContext()).openChannel(item)
        }
    }

    /**
     * The channels of the collaboration, as YouTube's Collaborators panel: each one opened, subscribed to or blocked
     */
    private fun showCollaborators(video: Video) {
        CollaboratorsPresenter.instance(getContext()).show(video.collaborators, object : CollaboratorsPresenter.Listener {
            override fun onOpenChannel(channel: Video) {
                openChannel(channel)
            }

            override fun onSubscriptionChanged(channel: Video) {
                // The Subscribe button is the uploader's
                if (getPlayer() != null && video === getVideo() && Helpers.equals(channel.channelId, video.channelId)) {
                    video.isSubscribed = channel.isSubscribed
                    getPlayer()?.setButtonState(R.id.action_subscribe, if (video.isSubscribed) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
                }
            }
        })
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

        for (collaborator in metadata?.getCollaborators() ?: emptyList<Collaborator>()) {
            collaborator.getAvatarUrl()?.let { urls.add(it) }
        }

        if (urls.size < 2) {
            urls.clear()

            metadata?.getAuthorImageUrl()?.let { urls.add(it) }
        }

        return urls
    }

    private fun showDebugInfo() {
        val player = getPlayer() ?: return

        player.showDebugInfo(mDebugViewEnabled)
        player.setButtonState(R.id.action_video_stats, if (mDebugViewEnabled) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
    }

    private fun interface MediaItemObservable {
        fun call(item: MediaItem): Observable<Void>
    }

    companion object {
        private val TAG = PlayerUIController::class.java.simpleName
        private const val SUGGESTIONS_RESET_TIMEOUT_MS = 500L

        /**
         * Of "English (auto-generated)", YouTube's last parenthesis (half or full width, e.g. "英语（自动生成）"): the language's name left
         */
        private val AUTO_NAME_SUFFIX = Pattern.compile("\\s*[(（][^()（）]*[)）]\\s*$")
    }
}
