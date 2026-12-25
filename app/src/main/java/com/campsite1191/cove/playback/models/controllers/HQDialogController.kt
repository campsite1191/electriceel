package com.campsite1191.cove.playback.models.controllers

import com.campsite1191.cove.R
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.playback.exoplayer.selector.FormatItem
import com.campsite1191.cove.playback.models.BasePlayerController
import com.campsite1191.cove.playback.models.ui.OptionCategory
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.util.AppDialogUtil
import kotlin.properties.Delegates

open class HQDialogController : BasePlayerController() {
    private val categoriesValue = LinkedHashMap<Int, OptionCategory>()
    private val categoriesInt = LinkedHashMap<Int, OptionCategory>()
    private val hideListeners = HashSet<Runnable>()
    @get:JvmName("appDialogPresenterField")
    override var appDialogPresenter: AppDialogPresenter by Delegates.notNull()
    private var videoLoaderController: VideoLoaderController? = null

    override fun onInit() {
        appDialogPresenter = AppDialogEntryPoint.from(contextValue)
        videoLoaderController = getController(VideoLoaderController::class.java)
    }

    override fun onViewResumed() {
        // updateBackgroundPlayback();
    }

    override fun onButtonClicked(buttonId: Int, buttonState: Int) {
        if (buttonId == com.campsite1191.cove.R.id.action_high_quality) {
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
        // addBackgroundPlaybackCategory();

        appendOptions(categoriesInt)
        appendOptions(categoriesValue)

        appDialogPresenter.showDialog(requireNotNull(contextValue).getString(R.string.playback_settings), this::onDialogHide)
    }

    private fun addQualityCategories() {
        val player = playerProp ?: return

        val videoFormats = player.videoFormats
        val videoFormatsTitle = requireNotNull(contextValue).getString(R.string.title_video_formats)

        val audioFormats = player.audioFormats
        val audioFormatsTitle = requireNotNull(contextValue).getString(R.string.title_audio_formats)

        val videoOptions = UiOptionItem.from(videoFormats, this::selectFormatOption, requireNotNull(contextValue).getString(R.string.option_disabled))

        if (videoOptions != null && player.hasHiddenHdrFormats()) {
            videoOptions.add(0, AppDialogUtil.createHdrNotDecodableNote(requireNotNull(contextValue)))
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
                UiOptionItem.from(audioFormats, this::selectFormatOption, requireNotNull(contextValue).getString(R.string.option_disabled))
            )
        )
    }

    private fun selectFormatOption(option: OptionItem) {
        val player = playerProp ?: return

        val formatItem = UiOptionItem.toFormat(option) ?: return
        player.applyFormat(formatItem)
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
                playerData.isVideoOff = true
                playerData.tempVideoFormat = null
            } else {
                // For this video only: nothing persists across videos (the policy ranking applies otherwise)
                playerData.isVideoOff = false
                playerData.tempVideoFormat = formatItem
            }
        } else if (formatItem.type == FormatItem.TYPE_AUDIO) {
            // For this video only. The audio format of the other videos is in the settings.
            playerData.tempAudioFormat = formatItem

            // A track picked: the sound is on
            if (!formatItem.isDefault && playerData.isSoundOff) {
                playerData.isSoundOff = false
            }
        } else {
            playerData.updateFormat(formatItem)
        }
    }

    private fun addVideoBufferCategory() {
        if (playerProp == null) {
            return
        }
        addCategoryInt(
            AppDialogUtil.createVideoBufferCategory(requireNotNull(contextValue)) { playerProp?.restartEngine() }
        )
    }

    private fun addAudioDelayCategory() {
        if (playerProp == null) {
            return
        }
        addCategoryInt(
            AppDialogUtil.createAudioDelayCategory(requireNotNull(contextValue)) { playerProp?.restartEngine() }
        )
    }

    private fun addPitchEffectCategory() {
        addCategoryInt(AppDialogUtil.createPitchEffectCategory(requireNotNull(contextValue)))
    }

    private fun addAudioLanguage() {
        if (playerProp == null) {
            return
        }
        addCategoryInt(
            AppDialogUtil.createAudioLanguageCategory(requireNotNull(contextValue)) {
                // The format picked for this video goes on in the language chosen
                val track = FormatItem.toMediaTrack(playerData.tempAudioFormat)
                if (track != null) {
                    track.isSaved = true
                }

                playerProp?.restartEngine()
            }
        )
    }

    private fun addNetworkEngine() {
        if (playerProp == null) {
            return
        }
        addCategoryInt(
            AppDialogUtil.createNetworkEngineCategory(requireNotNull(contextValue)) { playerProp?.restartEngine() }
        )
    }

    /**
     * The YouTube clients in their order, the one the video's formats came from checked. Another one picked fetches them again from it,
     * for this video only (see VideoLoaderController#pickClient).
     */
    private fun addClientCategory() {
        val loader = videoLoaderController ?: return
        if (playerProp == null || videoProp == null) {
            return
        }

        val current = loader.formatClient
        val options = ArrayList<OptionItem>()

        for (client in MediaServiceData.instance.clientOrder) {
            options.add(
                UiOptionItem.from(
                    AppDialogUtil.getClientTitle(requireNotNull(contextValue), client),
                    { pickClient(client) },
                    client == current
                )
            )
        }

        addCategoryInt(
            OptionCategory.from(
                CLIENT_ID,
                OptionCategory.TYPE_RADIO_LIST,
                requireNotNull(contextValue).getString(R.string.player_client),
                options
            )
        )
    }

    private fun pickClient(client: String) {
        val loader = videoLoaderController ?: return

        // Playing from it already
        if (client == loader.formatClient) {
            return
        }

        // The video reloads: it's seen
        appDialogPresenter.closeDialog()
        loader.pickClient(client)
    }

    private fun onDialogHide() {
        // updateBackgroundPlayback();

        for (listener in hideListeners) {
            listener.run()
        }

        hideListeners.clear()
        categoriesValue.clear()
        categoriesInt.clear()
    }

    // private void updateBackgroundPlayback() {
    //    ViewManager.instance(getContext()).blockTop(null);
    //
    //    if (getPlayer() != null) {
    //        getPlayer().setBackgroundMode(getPlayerData().getBackgroundMode());
    //    }
    // }

    // private void addBackgroundPlaybackCategory() {
    //    OptionCategory category =
    //            AppDialogUtil.createBackgroundPlaybackCategory(getContext(), getPlayerData(), GeneralData.instance(getContext()), this::updateBackgroundPlayback);
    //
    //    addCategoryInt(category);
    // }

    private fun removeCategoryInt(id: Int) {
        categoriesInt.remove(id)
    }

    private fun addCategoryInt(category: OptionCategory) {
        categoriesInt[category.id] = category
    }

    fun removeCategory(id: Int) {
        categoriesValue.remove(id)
    }

    fun addCategory(category: OptionCategory) {
        categoriesValue[category.id] = category
    }

    fun addOnDialogHide(listener: Runnable) {
        hideListeners.add(listener)
    }

    fun removeOnDialogHide(listener: Runnable) {
        hideListeners.remove(listener)
    }

    private fun appendOptions(categories: Map<Int, OptionCategory>) {
        for (category in categories.values) {
            appDialogPresenter.appendCategory(category)
        }
    }

    companion object {
        private val TAG = HQDialogController::class.java.simpleName
        private const val VIDEO_FORMATS_ID = 132
        private const val AUDIO_FORMATS_ID = 133
        private const val CLIENT_ID = 153
    }
}
