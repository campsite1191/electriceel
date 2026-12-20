package com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers

import com.liskovsoft.smartyoutubetv2.common.R
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.BasePlayerController
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionCategory
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.liskovsoft.smartyoutubetv2.common.diagnostics.FormatAttempts
import com.liskovsoft.smartyoutubetv2.common.diagnostics.PlayerCommands
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.FormatItem
import com.liskovsoft.smartyoutubetv2.common.utils.AppDialogUtil
import com.liskovsoft.youtubeapi.service.internal.MediaServiceData
import java.util.LinkedHashMap

class HQDialogController : BasePlayerController() {
    private val mCategories = LinkedHashMap<Int, OptionCategory>()
    private val mCategoriesInt = LinkedHashMap<Int, OptionCategory>()
    private val mHideListeners = HashSet<Runnable>()
    private lateinit var mAppDialogPresenter: AppDialogPresenter
    private var mVideoLoaderController: VideoLoaderController? = null

    override fun onInit() {
        mAppDialogPresenter = AppDialogPresenter.instance(getContext())
        mVideoLoaderController = getController(VideoLoaderController::class.java)
    }

    override fun onViewResumed() {
        //updateBackgroundPlayback();
    }

    override fun onButtonClicked(buttonId: Int, buttonState: Int) {
        if (buttonId == androidx.leanback.R.id.lb_control_high_quality) {
            onHighQualityClicked()
        }
    }

    private fun onHighQualityClicked() {
        fitVideoIntoDialog()

        addQualityCategories()
        addAudioLanguage()
        addNetworkEngine()
        addClientCategory()
        addVideoBufferCategory()
        addAudioDelayCategory()
        addPitchEffectCategory()
        //addBackgroundPlaybackCategory();

        appendOptions(mCategoriesInt)
        appendOptions(mCategories)

        mAppDialogPresenter.showDialog(getContext()!!.getString(R.string.playback_settings), this::onDialogHide)
    }

    private fun addQualityCategories() {
        val player = getPlayer() ?: return

        val videoFormats = player.getVideoFormats()
        val videoFormatsTitle = getContext()!!.getString(R.string.title_video_formats)

        val audioFormats = player.getAudioFormats()
        val audioFormatsTitle = getContext()!!.getString(R.string.title_audio_formats)

        val videoOptions = UiOptionItem.from(videoFormats, this::selectFormatOption, getContext()!!.getString(R.string.option_disabled))

        if (videoOptions != null && player.hasHiddenHdrFormats()) {
            videoOptions.add(0, AppDialogUtil.createHdrNotDecodableNote(getContext()!!))
        }

        addCategoryInt(
            OptionCategory.from(
                VIDEO_FORMATS_ID,
                OptionCategory.TYPE_RADIO_LIST,
                videoFormatsTitle,
                videoOptions
            )
        )
        addCategoryInt(
            OptionCategory.from(
                AUDIO_FORMATS_ID,
                OptionCategory.TYPE_RADIO_LIST,
                audioFormatsTitle,
                UiOptionItem.from(audioFormats, this::selectFormatOption, getContext()!!.getString(R.string.option_disabled))
            )
        )
    }

    private fun selectFormatOption(option: OptionItem) {
        val player = getPlayer() ?: return

        val formatItem = UiOptionItem.toFormat(option) ?: return
        // The user's pick: the formats it changes to aren't a fallback of the app's (see FormatAttempts#REASON_USER_SELECTED)
        FormatAttempts.onSelected(FormatAttempts.REASON_USER_SELECTED)
        PlayerCommands.onFormat(PlayerCommands.SOURCE_APP, FormatAttempts.REASON_USER_SELECTED, formatItem, player.getPositionMs())
        player.setFormat(formatItem)
        applyPickedFormat(formatItem)

        if (formatItem.type == FormatItem.TYPE_VIDEO) {
            onVideoFormatPicked()
        }

        if (!player.containsMedia()) {
            player.reloadPlayback()
        }

        // Make result easily be spotted by the user
        if (formatItem.type == FormatItem.TYPE_VIDEO) {
            player.showOverlay(false)
        }
    }

    /**
     * The user picked the video's format, or a preset: the error fixer's video fallback for this video goes (see
     * ErrorFixerController#onVideoFormatPicked), so the video's next reload keeps the pick. EQ82C19S: the user's VP9 720p25 became AVC
     * 720p50 at the next reload.
     */
    private fun onVideoFormatPicked() {
        val errorFixer = getController(ErrorFixerController::class.java)

        if (errorFixer != null) {
            errorFixer.onVideoFormatPicked()
        }
    }

    private fun applyPickedFormat(formatItem: FormatItem) {
        if (formatItem.type == FormatItem.TYPE_VIDEO) {
            if (formatItem.isDefault) {
                // Disabled: audio only for every video, as the audio only button
                getPlayerData().setVideoOff(true)
                getPlayerData().setTempVideoFormat(null)
            } else {
                // For this video only: nothing persists across videos (the policy ranking applies otherwise)
                getPlayerData().setVideoOff(false)
                getPlayerData().setTempVideoFormat(formatItem)
            }
        } else if (formatItem.type == FormatItem.TYPE_AUDIO) {
            // For this video only. The audio format of the other videos is in the settings.
            getPlayerData().setTempAudioFormat(formatItem)

            // A track picked: the sound is on
            if (!formatItem.isDefault && getPlayerData().isSoundOff) {
                getPlayerData().setSoundOff(false)
            }
        } else {
            getPlayerData().setFormat(formatItem)
        }
    }

    private fun addVideoBufferCategory() {
        if (getPlayer() == null) {
            return
        }
        addCategoryInt(
            AppDialogUtil.createVideoBufferCategory(getContext()!!) { getPlayer()?.restartEngine() }
        )
    }

    private fun addAudioDelayCategory() {
        if (getPlayer() == null) {
            return
        }
        addCategoryInt(
            AppDialogUtil.createAudioDelayCategory(getContext()!!) { getPlayer()?.restartEngine() }
        )
    }

    private fun addPitchEffectCategory() {
        addCategoryInt(AppDialogUtil.createPitchEffectCategory(getContext()!!))
    }

    private fun addAudioLanguage() {
        if (getPlayer() == null) {
            return
        }
        addCategoryInt(
            AppDialogUtil.createAudioLanguageCategory(getContext()!!) {
                // The format picked for this video goes on in the language chosen
                val track = FormatItem.toMediaTrack(getPlayerData().getTempAudioFormat())
                if (track != null) {
                    track.isSaved = true
                }

                getPlayer()?.restartEngine()
            }
        )
    }

    private fun addNetworkEngine() {
        if (getPlayer() == null) {
            return
        }
        addCategoryInt(
            AppDialogUtil.createNetworkEngineCategory(getContext()!!) { getPlayer()?.restartEngine() }
        )
    }

    /**
     * The YouTube clients in their order, the one the video's formats came from checked. Another one picked fetches them again from it,
     * for this video only (see VideoLoaderController#pickClient).
     */
    private fun addClientCategory() {
        val loader = mVideoLoaderController ?: return
        if (getPlayer() == null || getVideo() == null) {
            return
        }

        val current = loader.getFormatClient()
        val options = ArrayList<OptionItem>()

        for (client in MediaServiceData.instance().getClientOrder()) {
            options.add(
                UiOptionItem.from(
                    AppDialogUtil.getClientTitle(getContext()!!, client),
                    { pickClient(client) },
                    client == current
                )
            )
        }

        addCategoryInt(
            OptionCategory.from(
                CLIENT_ID,
                OptionCategory.TYPE_RADIO_LIST,
                getContext()!!.getString(R.string.player_client),
                options
            )
        )
    }

    private fun pickClient(client: String) {
        val loader = mVideoLoaderController ?: return

        // Playing from it already
        if (client == loader.getFormatClient()) {
            return
        }

        // The video reloads: it's seen
        mAppDialogPresenter.closeDialog()
        loader.pickClient(client)
    }

    private fun onDialogHide() {
        //updateBackgroundPlayback();

        for (listener in mHideListeners) {
            listener.run()
        }

        mHideListeners.clear()
        mCategories.clear()
        mCategoriesInt.clear()
    }

    //private void updateBackgroundPlayback() {
    //    ViewManager.instance(getContext()).blockTop(null);
    //
    //    if (getPlayer() != null) {
    //        getPlayer().setBackgroundMode(getPlayerData().getBackgroundMode());
    //    }
    //}

    //private void addBackgroundPlaybackCategory() {
    //    OptionCategory category =
    //            AppDialogUtil.createBackgroundPlaybackCategory(getContext(), getPlayerData(), GeneralData.instance(getContext()), this::updateBackgroundPlayback);
    //
    //    addCategoryInt(category);
    //}

    private fun removeCategoryInt(id: Int) {
        mCategoriesInt.remove(id)
    }

    private fun addCategoryInt(category: OptionCategory) {
        mCategoriesInt[category.id] = category
    }

    fun removeCategory(id: Int) {
        mCategories.remove(id)
    }

    fun addCategory(category: OptionCategory) {
        mCategories[category.id] = category
    }

    fun addOnDialogHide(listener: Runnable) {
        mHideListeners.add(listener)
    }

    fun removeOnDialogHide(listener: Runnable) {
        mHideListeners.remove(listener)
    }

    private fun appendOptions(categories: Map<Int, OptionCategory>) {
        for (category in categories.values) {
            mAppDialogPresenter.appendCategory(category)
        }
    }

    companion object {
        private val TAG = HQDialogController::class.java.simpleName
        private const val VIDEO_FORMATS_ID = 132
        private const val AUDIO_FORMATS_ID = 133
        private const val CLIENT_ID = 153
    }
}
