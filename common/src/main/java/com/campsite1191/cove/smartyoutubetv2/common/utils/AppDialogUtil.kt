package com.campsite1191.cove.smartyoutubetv2.common.utils

import android.annotation.TargetApi
import android.content.Context
import android.os.Build
import android.text.TextUtils
import android.util.Log
import androidx.annotation.Nullable
import androidx.annotation.VisibleForTesting
import com.campsite1191.cove.mediaserviceinterfaces.MediaItemService
import com.campsite1191.cove.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.mediaserviceinterfaces.data.PlaylistInfo
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.sharedutils.helpers.MessageHelpers
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Playlist
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsRows
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SimpleMediaItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.manager.PlayerConstants
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.manager.PlayerManager
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionCategory
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.PlaybackPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.VideoMenuPresenter.VideoMenuCallback
import com.campsite1191.cove.smartyoutubetv2.common.app.views.PlaybackView
import com.campsite1191.cove.smartyoutubetv2.common.app.views.ViewManager
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.PlayerCommands
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other.SubtitleManager.SubtitleStyle
import com.campsite1191.cove.smartyoutubetv2.common.misc.AppDataSourceManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.MusicAutoplayManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.PlaylistOrderKeeper
import com.campsite1191.cove.smartyoutubetv2.common.misc.WatchLaterManager
import com.campsite1191.cove.smartyoutubetv2.common.prefs.CaptionStylesData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.CensoredWordsData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.GeneralData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.MainUIData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.PlayerData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.PlayerTweaksData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.SentenceSubtitlesData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.SponsorBlockData
import com.campsite1191.cove.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.youtubeapi.playlist.impl.YouTubePlaylistInfo
import com.campsite1191.cove.youtubeapi.service.YouTubeMediaItemService
import io.reactivex.Observable
import java.util.Collections
import java.util.LinkedHashMap
import java.util.Locale

class AppDialogUtil private constructor() {
    fun interface OnVideoClick {
        fun onClick(item: Video)
    }

    companion object {
        private const val TAG = "AppDialogUtil"
        private const val VIDEO_BUFFER_ID = 134
        private const val BACKGROUND_PLAYBACK_ID = 135
        private const val AUDIO_DELAY_ID = 137
        private const val AUDIO_LANGUAGE_ID = 138
        private const val PLAYER_SPEED_LIST_ID = 141
        private const val PLAYER_REMEMBER_SPEED_ID = 142
        private const val PLAYER_SPEED_MISC_ID = 143
        private const val PITCH_EFFECT_ID = 144
        private const val AUDIO_VOLUME_ID = 145
        private const val PLAYER_REPEAT_ID = 146
        private const val PLAYER_ENGINE_ID = 147
        private const val IGNORE_DURATION_ID = 148
        private const val SLEEP_TIMER_ID = 149
        private const val MIN_VIDEO_HEIGHT_ID = 154
        private const val SUBTITLE_STYLES_ID = 45
        private const val SUBTITLE_SIZE_ID = 46
        private const val SUBTITLE_POSITION_ID = 47

        @JvmStatic
        fun createBackgroundPlaybackCategory(context: Context, playerData: PlayerData, generalData: GeneralData): OptionCategory {
            return createBackgroundPlaybackCategory(context, playerData, generalData, Runnable { })
        }

        @JvmStatic
        fun createBackgroundPlaybackCategory(context: Context, playerData: PlayerData, generalData: GeneralData, onSetCallback: Runnable): OptionCategory {
            val categoryTitle = context.getString(R.string.category_background_playback)

            val options: MutableList<OptionItem> = ArrayList()
            options.add(
                UiOptionItem.from(
                    context.getString(R.string.option_background_playback_off),
                    { _ ->
                        playerData.setBackgroundMode(PlayerConstants.BACKGROUND_MODE_DEFAULT)
                        generalData.setBackgroundPlaybackShortcut(GeneralData.BACKGROUND_PLAYBACK_SHORTCUT_HOME)
                        onSetCallback.run()
                    },
                    playerData.getBackgroundMode() == PlayerConstants.BACKGROUND_MODE_DEFAULT
                )
            )

            val audio = context.getString(R.string.option_background_playback_only_audio)
            options.add(
                UiOptionItem.from(
                    String.format("%s (%s)", audio, context.getString(R.string.pressing_home)),
                    { _ ->
                        playerData.setBackgroundMode(PlayerConstants.BACKGROUND_MODE_SOUND)
                        generalData.setBackgroundPlaybackShortcut(GeneralData.BACKGROUND_PLAYBACK_SHORTCUT_HOME)
                        onSetCallback.run()
                    },
                    playerData.getBackgroundMode() == PlayerConstants.BACKGROUND_MODE_SOUND &&
                        generalData.getBackgroundPlaybackShortcut() == GeneralData.BACKGROUND_PLAYBACK_SHORTCUT_HOME
                )
            )
            options.add(
                UiOptionItem.from(
                    String.format("%s (%s)", audio, context.getString(R.string.pressing_home_back)),
                    { _ ->
                        playerData.setBackgroundMode(PlayerConstants.BACKGROUND_MODE_SOUND)
                        generalData.setBackgroundPlaybackShortcut(GeneralData.BACKGROUND_PLAYBACK_SHORTCUT_HOME_BACK)
                        onSetCallback.run()
                    },
                    playerData.getBackgroundMode() == PlayerConstants.BACKGROUND_MODE_SOUND &&
                        generalData.getBackgroundPlaybackShortcut() == GeneralData.BACKGROUND_PLAYBACK_SHORTCUT_HOME_BACK
                )
            )
            options.add(
                UiOptionItem.from(
                    String.format("%s (%s)", audio, context.getString(R.string.pressing_back)),
                    { _ ->
                        playerData.setBackgroundMode(PlayerConstants.BACKGROUND_MODE_SOUND)
                        generalData.setBackgroundPlaybackShortcut(GeneralData.BACKGROUND_PLAYBACK_SHORTCUT_BACK)
                        onSetCallback.run()
                    },
                    playerData.getBackgroundMode() == PlayerConstants.BACKGROUND_MODE_SOUND &&
                        generalData.getBackgroundPlaybackShortcut() == GeneralData.BACKGROUND_PLAYBACK_SHORTCUT_BACK
                )
            )

            if (Helpers.isAndroidTV(context) && Build.VERSION.SDK_INT < 26) { // useful only for pre-Oreo UI
                val behind = context.getString(R.string.option_background_playback_behind)
                options.add(
                    UiOptionItem.from(
                        String.format("%s (%s - %s)", behind, "Android TV 5,6,7", context.getString(R.string.pressing_home)),
                        { _ ->
                            playerData.setBackgroundMode(PlayerConstants.BACKGROUND_MODE_PLAY_BEHIND)
                            generalData.setBackgroundPlaybackShortcut(GeneralData.BACKGROUND_PLAYBACK_SHORTCUT_HOME)
                            onSetCallback.run()
                        },
                        playerData.getBackgroundMode() == PlayerConstants.BACKGROUND_MODE_PLAY_BEHIND &&
                            generalData.getBackgroundPlaybackShortcut() == GeneralData.BACKGROUND_PLAYBACK_SHORTCUT_HOME
                    )
                )
                options.add(
                    UiOptionItem.from(
                        String.format("%s (%s - %s)", behind, "Android TV 5,6,7", context.getString(R.string.pressing_home_back)),
                        { _ ->
                            playerData.setBackgroundMode(PlayerConstants.BACKGROUND_MODE_PLAY_BEHIND)
                            generalData.setBackgroundPlaybackShortcut(GeneralData.BACKGROUND_PLAYBACK_SHORTCUT_HOME_BACK)
                            onSetCallback.run()
                        },
                        playerData.getBackgroundMode() == PlayerConstants.BACKGROUND_MODE_PLAY_BEHIND &&
                            generalData.getBackgroundPlaybackShortcut() == GeneralData.BACKGROUND_PLAYBACK_SHORTCUT_HOME_BACK
                    )
                )
            }

            return OptionCategory.from(BACKGROUND_PLAYBACK_ID, OptionCategory.TYPE_RADIO_LIST, categoryTitle, options)
        }

        /**
         * The line above the formats when their HDR ones are hidden and none is left, so HDR not working on e.g. a
         * Shield isn't taken for a bug (see TrackSelectorUtil#isVP9HdrDecodable). It can't be focused or chosen.
         */
        @JvmStatic
        fun createHdrNotDecodableNote(context: Context): OptionItem {
            val note = UiOptionItem.from(context.getString(R.string.hdr_not_decodable))
            note.setNote(true)
            return note
        }

        @JvmStatic
        fun createVideoBufferCategory(context: Context): OptionCategory {
            return createVideoBufferCategory(context, Runnable { })
        }

        @JvmStatic
        fun createVideoBufferCategory(context: Context, onBufferSelected: Runnable): OptionCategory {
            val playerData = PlayerData.instance(context)
            val videoBufferTitle = context.getString(R.string.video_buffer)
            val optionItems: MutableList<OptionItem> = ArrayList()
            optionItems.add(createVideoBufferOption(context, playerData, R.string.video_buffer_size_low, PlayerConstants.BUFFER_LOW, onBufferSelected))
            optionItems.add(createVideoBufferOption(context, playerData, R.string.video_buffer_size_med, PlayerConstants.BUFFER_MEDIUM, onBufferSelected))
            optionItems.add(createVideoBufferOption(context, playerData, R.string.video_buffer_size_high, PlayerConstants.BUFFER_HIGH, onBufferSelected))
            optionItems.add(createVideoBufferOption(context, playerData, R.string.video_buffer_size_highest, PlayerConstants.BUFFER_HIGHEST, onBufferSelected))
            return OptionCategory.from(VIDEO_BUFFER_ID, OptionCategory.TYPE_RADIO_LIST, videoBufferTitle, optionItems)
        }

        private fun createVideoBufferOption(context: Context, playerData: PlayerData, titleResId: Int, type: Int, onBufferSelected: Runnable): OptionItem {
            return UiOptionItem.from(
                context.getString(titleResId),
                { _ ->
                    playerData.setVideoBufferType(type)
                    onBufferSelected.run()
                },
                playerData.getVideoBufferType() == type
            )
        }

        /**
         * The lowest quality the app lowers a video to by itself (see PlayerData#getMinVideoHeight)
         */
        @JvmStatic
        fun createMinVideoHeightCategory(context: Context): OptionCategory {
            val playerData = PlayerData.instance(context)
            val options: MutableList<OptionItem> = ArrayList()

            for (height in PlayerData.MIN_VIDEO_HEIGHTS) {
                options.add(
                    UiOptionItem.from(
                        height.toString() + "p",
                        { _ -> playerData.setMinVideoHeight(height) },
                        playerData.getMinVideoHeight() == height
                    )
                )
            }

            return OptionCategory.from(MIN_VIDEO_HEIGHT_ID, OptionCategory.TYPE_RADIO_LIST, context.getString(R.string.min_video_resolution), options)
        }

        @JvmStatic
        fun createAudioLanguageCategory(context: Context): OptionCategory {
            return createAudioLanguageCategory(context, Runnable { })
        }

        @JvmStatic
        fun createAudioLanguageCategory(context: Context, onSetCallback: Runnable): OptionCategory {
            val playerData = PlayerData.instance(context)
            val title = context.getString(R.string.audio_language)

            val options: MutableList<OptionItem> = ArrayList()

            val addedCodes: MutableList<String> = ArrayList()
            val lastLanguages: List<String> = playerData.getLastAudioLanguages()

            for (locale in Locale.getAvailableLocales()) {
                val languageCode = locale.language.lowercase()

                if (addedCodes.contains(languageCode) || lastLanguages.contains(languageCode)) {
                    continue
                }

                options.add(
                    UiOptionItem.from(
                        locale.getDisplayLanguage(),
                        { _ ->
                            playerData.setAudioLanguage(languageCode)
                            onSetCallback.run()
                        },
                        languageCode == playerData.getAudioLanguage()
                    )
                )
                addedCodes.add(languageCode)
            }

            // NOTE: Comparator.comparing API >= 24
            // Alphabetical order
            Collections.sort(options) { o1, o2 -> (o1.getTitle() as String).compareTo(o2.getTitle() as String) }

            var idx = 0

            for (languageCode in lastLanguages) {
                if (TextUtils.isEmpty(languageCode)) { // original
                    continue
                }

                val locale = Locale(languageCode)

                options.add(
                    idx++,
                    UiOptionItem.from(
                        locale.getDisplayLanguage(),
                        { _ ->
                            playerData.setAudioLanguage(languageCode)
                            onSetCallback.run()
                        },
                        languageCode == playerData.getAudioLanguage()
                    )
                )
            }

            options.add(
                0,
                UiOptionItem.from(
                    context.getString(R.string.original_lang),
                    { _ ->
                        playerData.setAudioLanguage("")
                        onSetCallback.run()
                    },
                    "" == playerData.getAudioLanguage()
                )
            )

            return OptionCategory.from(AUDIO_LANGUAGE_ID, OptionCategory.TYPE_RADIO_LIST, title, options)
        }

        @JvmStatic
        fun createAudioDelayCategory(context: Context): OptionCategory {
            return createAudioDelayCategory(context, Runnable { })
        }

        @JvmStatic
        fun createAudioDelayCategory(context: Context, onSetCallback: Runnable): OptionCategory {
            val playerData = PlayerData.instance(context)
            val title = context.getString(R.string.audio_shift)
            val dialogTitle = context.resources.getQuantityString(R.plurals.seconds, 10, context.getString(R.string.audio_shift))

            val items: MutableList<OptionItem> = ArrayList()

            val showDelayDialog = Runnable {
                AppDialogPresenter.instance(context).closeDialog()
                val delayMs = playerData.getAudioDelayMs()
                val delaySec = delayMs / 1_000f
                SimpleEditDialog.show(
                    context,
                    dialogTitle,
                    Helpers.toString(delaySec)
                ) { newValue ->
                    val newDelayMs = parseAudioDelayMs(newValue)

                    if (newDelayMs == null) {
                        false
                    } else if (newDelayMs == delayMs && playerData.isAudioDelayEnabled() == (newDelayMs != 0)) {
                        // The same value turns a delay that's off on again. Else nothing changes: the player isn't restarted for it.
                        true
                    } else {
                        playerData.setAudioDelayMs(newDelayMs)
                        playerData.setAudioDelayEnabled(newDelayMs != 0)
                        onSetCallback.run()
                        true
                    }
                }
            }

            val enableSwitch = UiOptionItem.from(
                context.getString(R.string.enable),
                { item ->
                    if (playerData.getAudioDelayMs() != 0) {
                        playerData.setAudioDelayEnabled(item.isSelected())
                        onSetCallback.run()
                    } else if (item.isSelected()) {
                        // No delay to turn on yet: it's asked for
                        showDelayDialog.run()
                    }
                },
                playerData.isAudioDelayEnabled()
            )

            val audioDelay = UiOptionItem.from(title, { _ -> showDelayDialog.run() }, playerData.isAudioDelayEnabled())

            items.add(enableSwitch)
            items.add(audioDelay)

            return OptionCategory.toggleList(AUDIO_DELAY_ID, title, items)
        }

        /**
         * The audio delay typed in seconds, in ms. With a comma too: the keyboards of many languages type it as the decimal separator. Null
         * for what isn't a number, or a delay under 1 ms.
         */
        @VisibleForTesting
        @Nullable
        @JvmStatic
        fun parseAudioDelayMs(@Nullable value: String?): Int? {
            val normalized = value?.trim()?.replace(',', '.')

            if (!Helpers.isNumeric(normalized)) {
                return null
            }

            val delaySec: Float

            try {
                delaySec = Helpers.parseFloat(normalized)
            } catch (e: NumberFormatException) { // Digits of another script (e.g. ٠.٥), which isNumeric takes and parseFloat doesn't
                return null
            }

            val delayMs = (delaySec * 1_000).toInt()

            if (delayMs == 0 && delaySec != 0f) { // lower than 1ms
                return null
            }

            return delayMs
        }

        @JvmStatic
        fun createAudioVolumeCategory(context: Context): OptionCategory {
            return createAudioVolumeCategory(context, Runnable { })
        }

        @JvmStatic
        fun createAudioVolumeCategory(context: Context, onSetCallback: Runnable): OptionCategory {
            val playerData = PlayerData.instance(context)
            //val playerTweaksData = PlayerTweaksData.instance(context)
            val title = context.getString(R.string.player_volume)

            val options: MutableList<OptionItem> = ArrayList()

            for (scalePercent in Helpers.range(0, 300, 5)) {
                val scale = scalePercent / 100f
                options.add(
                    UiOptionItem.from(
                        String.format("%s%%", scalePercent),
                        { _ ->
                            playerData.setPlayerVolume(scale)
                            //playerTweaksData.setPlayerAutoVolumeEnabled(scalePercent == 100);

                            if (scalePercent > 100) {
                                MessageHelpers.showLongMessage(context, R.string.volume_boost_warning)
                            }

                            onSetCallback.run()
                        },
                        Helpers.floatEquals(scale, playerData.getPlayerVolume())
                    )
                )
            }

            return OptionCategory.from(AUDIO_VOLUME_ID, OptionCategory.TYPE_RADIO_LIST, title, options)
        }

        @JvmStatic
        fun createPitchEffectCategory(context: Context): OptionCategory {
            val title = context.getString(R.string.pitch_effect)

            val options: MutableList<OptionItem> = ArrayList()

            addPitches(context, options, Helpers.range(0.025f, 0.975f, 0.025f))
            addPitches(context, options, floatArrayOf(0.985f, 0.990f, 0.995f)) // Custom pitches
            addPitches(context, options, Helpers.range(1f, 2f, 0.025f))

            return OptionCategory.from(PITCH_EFFECT_ID, OptionCategory.TYPE_RADIO_LIST, title, options)
        }

        private fun addPitches(context: Context, options: MutableList<OptionItem>, pitchList: FloatArray) {
            val playerManager = PlaybackPresenter.instance(context).getPlayer()!!
            val playerData = PlayerData.instance(context)

            for (pitch in pitchList) {
                options.add(
                    UiOptionItem.from(
                        Helpers.toString(pitch),
                        { _ ->
                            playerManager.setPitch(pitch)
                            playerData.setPitch(pitch)
                        },
                        Helpers.floatEquals(pitch, playerManager.getPitch())
                    )
                )
            }
        }

        @JvmStatic
        fun createSubtitleStylesCategory(context: Context): OptionCategory {
            val subtitleStyleTitle = context.getString(R.string.subtitle_style)

            return OptionCategory.from(SUBTITLE_STYLES_ID, OptionCategory.TYPE_RADIO_LIST, subtitleStyleTitle, createSubtitleStyles(context))
        }

        @JvmStatic
        fun createSubtitleChannelOption(context: Context): OptionItem {
            val playerData = PlayerData.instance(context)
            return UiOptionItem.from(
                context.getString(R.string.subtitle_remember),
                { optionItem -> playerData.setSubtitlesPerChannelEnabled(optionItem.isSelected()) },
                playerData.isSubtitlesPerChannelEnabled()
            )
        }

        @JvmStatic
        fun createSentenceSubtitlesOption(context: Context): OptionItem {
            val data = SentenceSubtitlesData.instance(context)
            return UiOptionItem.from(
                context.getString(R.string.subtitle_sentences),
                context.getString(R.string.subtitle_sentences_desc),
                { optionItem -> data.setEnabled(optionItem.isSelected()) },
                data.isEnabled()
            )
        }

        /**
         * @param isShownStyled the captions shown now have colors, italics or places of their own (see StyledCaptions#isTrackStyled)
         */
        @JvmStatic
        fun createCaptionStylesOption(context: Context, isShownStyled: Boolean): OptionItem {
            val data = CaptionStylesData.instance(context)
            return UiOptionItem.from(
                context.getString(R.string.caption_styles),
                context.getString(R.string.caption_styles_desc),
                { optionItem -> data.setEnabled(optionItem.isSelected()) },
                data.isEnabled(isShownStyled)
            )
        }

        @JvmStatic
        fun createMuteCensoredWordsOption(context: Context): OptionItem {
            val data = CensoredWordsData.instance(context)
            return UiOptionItem.from(
                context.getString(R.string.mute_censored_words),
                context.getString(R.string.mute_censored_words_desc),
                { optionItem -> data.isMuteEnabled = optionItem.isSelected() },
                data.isMuteEnabled
            )
        }

        @TargetApi(19)
        private fun createSubtitleStyles(context: Context): MutableList<OptionItem> {
            val playerData = PlayerData.instance(context)
            val subtitleStyles = playerData.getSubtitleStyles()
            val styleOptions: MutableList<OptionItem> = ArrayList()

            for (subtitleStyle in subtitleStyles) {
                styleOptions.add(
                    UiOptionItem.from(
                        context.getString(subtitleStyle.nameResId),
                        { _ ->
                            playerData.setSubtitleStyle(subtitleStyle)
                            Utils.showPlayerControls(context, false)
                        },
                        subtitleStyle == playerData.getSubtitleStyle()
                    )
                )
            }

            return styleOptions
        }

        @JvmStatic
        fun createSubtitleSizeCategory(context: Context): OptionCategory {
            val playerData = PlayerData.instance(context)
            val options: MutableList<OptionItem> = ArrayList()

            for (scalePercent in Helpers.range(10, 200, 10)) {
                val scale = scalePercent / 100f
                options.add(
                    UiOptionItem.from(
                        String.format("%sx", scale),
                        { _ ->
                            playerData.setSubtitleScale(scale)
                            Utils.showPlayerControls(context, false)
                        },
                        Helpers.floatEquals(scale, playerData.getSubtitleScale())
                    )
                )
            }

            return OptionCategory.from(SUBTITLE_SIZE_ID, OptionCategory.TYPE_RADIO_LIST, context.getString(R.string.subtitle_scale), options)
        }

        @JvmStatic
        fun createSubtitlePositionCategory(context: Context): OptionCategory {
            val playerData = PlayerData.instance(context)
            val options: MutableList<OptionItem> = ArrayList()

            for (positionPercent in Helpers.range(0f, 100f, 2.5f)) {
                val position = positionPercent / 100f
                options.add(
                    UiOptionItem.from(
                        String.format("%s%%", Helpers.formatFloat(positionPercent.toDouble())),
                        { _ ->
                            playerData.setSubtitlePosition(position)
                            Utils.showPlayerControls(context, false)
                        },
                        Helpers.floatEquals(position, playerData.getSubtitlePosition())
                    )
                )
            }

            return OptionCategory.from(SUBTITLE_POSITION_ID, OptionCategory.TYPE_RADIO_LIST, context.getString(R.string.subtitle_position), options)
        }

        @JvmStatic
        fun createVideoAspectCategory(context: Context, playerData: PlayerData, onSelectAspectMode: Runnable): OptionCategory {
            val options: MutableList<OptionItem> = ArrayList()

            val pairs = LinkedHashMap<String, Float>()
            pairs[context.getString(R.string.video_zoom_default)] = PlayerConstants.ASPECT_RATIO_DEFAULT
            pairs["1:1"] = PlayerConstants.ASPECT_RATIO_1_1
            pairs["4:3"] = PlayerConstants.ASPECT_RATIO_4_3
            pairs["5:4"] = PlayerConstants.ASPECT_RATIO_5_4
            pairs["16:9"] = PlayerConstants.ASPECT_RATIO_16_9
            pairs["16:10"] = PlayerConstants.ASPECT_RATIO_16_10
            pairs["21:9 (2.33:1)"] = PlayerConstants.ASPECT_RATIO_21_9
            pairs["64:27 (2.37:1)"] = PlayerConstants.ASPECT_RATIO_64_27
            pairs["2.21:1"] = PlayerConstants.ASPECT_RATIO_221_1
            pairs["2.35:1"] = PlayerConstants.ASPECT_RATIO_235_1
            pairs["2.39:1"] = PlayerConstants.ASPECT_RATIO_239_1

            for (entry in pairs.entries) {
                options.add(
                    UiOptionItem.from(
                        entry.key,
                        { _ ->
                            playerData.setAspectRatio(entry.value)
                            onSelectAspectMode.run()
                        },
                        Helpers.floatEquals(playerData.getAspectRatio(), entry.value)
                    )
                )
            }

            val videoZoomTitle = context.getString(R.string.video_aspect)

            return OptionCategory.from(SUBTITLE_STYLES_ID, OptionCategory.TYPE_RADIO_LIST, videoZoomTitle, options)
        }

        @JvmStatic
        fun createSpeedListCategory(context: Context, playbackController: PlayerManager?): OptionCategory {
            val playerData = PlayerData.instance(context)
            val items: MutableList<OptionItem> = ArrayList()

            val data = PlayerTweaksData.instance(context)
            for (speed in if (data.isLongSpeedListEnabled()) Utils.SPEED_LIST_LONG
            else if (data.isExtraLongSpeedListEnabled()) Utils.SPEED_LIST_EXTRA_LONG else Utils.SPEED_LIST_SHORT) {
                items.add(
                    UiOptionItem.from(
                        speed.toString(),
                        { _ ->
                            if (playbackController != null) {
                                //playerData.setSpeed(playbackController.getVideo().channelId, speed);
                                playbackController.setSpeed(speed)
                            } else {
                                playerData.setSpeed(speed)
                            }
                        },
                        (if (playbackController != null) playbackController.getSpeed() else playerData.getSpeed()) == speed
                    )
                )
            }

            return OptionCategory.from(PLAYER_SPEED_LIST_ID, OptionCategory.TYPE_RADIO_LIST, context.getString(R.string.video_speed), items)
        }

        @JvmStatic
        fun createRememberSpeedCategory(context: Context): OptionCategory {
            val playerData = PlayerData.instance(context)
            val options: MutableList<OptionItem> = ArrayList()

            options.add(
                UiOptionItem.from(
                    context.getString(R.string.player_remember_speed_none),
                    { _ ->
                        playerData.setAllSpeedEnabled(false)
                        playerData.setSpeedPerVideoEnabled(false)
                        playerData.setSpeedPerChannelEnabled(false)
                    },
                    !playerData.isAllSpeedEnabled() && !playerData.isSpeedPerVideoEnabled()
                )
            )

            options.add(
                UiOptionItem.from(
                    context.getString(R.string.player_remember_speed_all),
                    { _ -> playerData.setAllSpeedEnabled(true) },
                    playerData.isAllSpeedEnabled()
                )
            )

            options.add(
                UiOptionItem.from(
                    context.getString(R.string.player_remember_speed_each),
                    { _ -> playerData.setSpeedPerVideoEnabled(true) },
                    playerData.isSpeedPerVideoEnabled()
                )
            )

            options.add(
                UiOptionItem.from(
                    context.getString(R.string.player_speed_per_channel),
                    { option -> playerData.setSpeedPerChannelEnabled(option.isSelected()) },
                    playerData.isSpeedPerChannelEnabled()
                )
            )

            val title = context.getString(R.string.player_remember_speed)

            return OptionCategory.from(PLAYER_REMEMBER_SPEED_ID, OptionCategory.TYPE_RADIO_LIST, title, options)
        }

        @JvmStatic
        fun createSpeedMiscCategory(context: Context): OptionCategory {
            val playerTweaksData = PlayerTweaksData.instance(context)
            val options: MutableList<OptionItem> = ArrayList()

            options.add(
                UiOptionItem.from(
                    context.getString(R.string.player_long_speed_list),
                    { option -> playerTweaksData.setLongSpeedListEnabled(option.isSelected()) },
                    playerTweaksData.isLongSpeedListEnabled()
                )
            )

            options.add(
                UiOptionItem.from(
                    context.getString(R.string.player_extra_long_speed_list),
                    { option -> playerTweaksData.setExtraLongSpeedListEnabled(option.isSelected()) },
                    playerTweaksData.isExtraLongSpeedListEnabled()
                )
            )

            val title = context.getString(R.string.player_other)

            return OptionCategory.toggleList(PLAYER_SPEED_MISC_ID, title, options)
        }

        @JvmStatic
        fun createPlaybackModeCategory(context: Context): OptionCategory {
            return createPlaybackModeCategory(context, null, Runnable { })
        }

        /**
         * @param video the mode of a music video is its own with Music autoplay on (see MusicAutoplayManager), null for the other videos
         */
        @JvmStatic
        fun createPlaybackModeCategory(context: Context, video: Video?, onModeSelected: Runnable): OptionCategory {
            val playbackMode = MusicAutoplayManager.getPlaybackMode(context, video)
            val options: MutableList<OptionItem> = ArrayList()

            for (pair in arrayOf(
                    intArrayOf(R.string.repeat_mode_all, PlayerConstants.PLAYBACK_MODE_ALL),
                    intArrayOf(R.string.repeat_mode_one, PlayerConstants.PLAYBACK_MODE_ONE),
                    intArrayOf(R.string.repeat_mode_shuffle, PlayerConstants.PLAYBACK_MODE_SHUFFLE),
                    intArrayOf(R.string.repeat_mode_pause_alt, PlayerConstants.PLAYBACK_MODE_LIST),
                    intArrayOf(R.string.repeat_mode_reverse_list, PlayerConstants.PLAYBACK_MODE_REVERSE_LIST),
                    intArrayOf(R.string.repeat_mode_pause, PlayerConstants.PLAYBACK_MODE_PAUSE),
                    intArrayOf(R.string.repeat_mode_none, PlayerConstants.PLAYBACK_MODE_CLOSE)
                )) {
                options.add(
                    UiOptionItem.from(
                        context.getString(pair[0]),
                        { _ ->
                            MusicAutoplayManager.setPlaybackMode(context, video, pair[1])
                            onModeSelected.run()
                        },
                        playbackMode == pair[1]
                    )
                )
            }

            return OptionCategory.from(
                PLAYER_REPEAT_ID,
                OptionCategory.TYPE_RADIO_LIST,
                context.getString(if (MusicAutoplayManager.isMusicVideo(context, video)) R.string.music_playback_mode else R.string.action_repeat_mode),
                options
            )
        }

        @JvmStatic
        fun createNetworkEngineCategory(context: Context): OptionCategory {
            return createNetworkEngineCategory(context, Runnable { })
        }

        /**
         * The YouTube client's name, as the clients' order shows it: the ones that are signed in (TV, TV_SAMSUNG and TV_DOWNGRADED) say so
         *
         * @param client e.g. TV, one of the order's (see MediaServiceData#getClientOrder)
         */
        @JvmStatic
        fun getClientTitle(context: Context, client: String): String {
            return if (AppClient.valueOf(client).isAuthSupported) context.getString(R.string.client_signed_in, client) else client
        }

        /**
         * The user's pick of the engine, a command of the video playing (see PlayerCommands#onEngine)
         */
        private fun onEnginePicked(context: Context, dataSource: Int) {
            val player = PlaybackPresenter.instance(context).getPlayer()
            PlayerCommands.onEngine(
                Utils.getNetworkEngineId(dataSource), PlayerCommands.SOURCE_APP,
                if (player != null) player.getPositionMs() else -1L
            )
        }

        @JvmStatic
        fun createNetworkEngineCategory(context: Context, onModeSelected: Runnable): OptionCategory {
            val playerTweaksData = PlayerTweaksData.instance(context)
            val options: MutableList<OptionItem> = ArrayList()

            options.add(
                UiOptionItem.from(
                    context.getString(R.string.default_lang),
                    context.getString(R.string.default_stack_desc),
                    { _ ->
                        playerTweaksData.setPlayerDataSource(PlayerTweaksData.PLAYER_DATA_SOURCE_DEFAULT)
                        onEnginePicked(context, PlayerTweaksData.PLAYER_DATA_SOURCE_DEFAULT)
                        onModeSelected.run()
                    },
                    playerTweaksData.getPlayerDataSource() == PlayerTweaksData.PLAYER_DATA_SOURCE_DEFAULT
                )
            )

            options.add(
                UiOptionItem.from(
                    "Cronet",
                    context.getString(R.string.cronet_desc),
                    { _ ->
                        playerTweaksData.setPlayerDataSource(PlayerTweaksData.PLAYER_DATA_SOURCE_CRONET)
                        onEnginePicked(context, PlayerTweaksData.PLAYER_DATA_SOURCE_CRONET)
                        onModeSelected.run()
                    },
                    playerTweaksData.getPlayerDataSource() == PlayerTweaksData.PLAYER_DATA_SOURCE_CRONET
                )
            )

            options.add(
                UiOptionItem.from(
                    "OkHttp",
                    context.getString(R.string.okhttp_desc),
                    { _ ->
                        playerTweaksData.setPlayerDataSource(PlayerTweaksData.PLAYER_DATA_SOURCE_OKHTTP)
                        onEnginePicked(context, PlayerTweaksData.PLAYER_DATA_SOURCE_OKHTTP)
                        onModeSelected.run()
                    },
                    playerTweaksData.getPlayerDataSource() == PlayerTweaksData.PLAYER_DATA_SOURCE_OKHTTP
                )
            )

            return OptionCategory.from(
                PLAYER_ENGINE_ID,
                OptionCategory.TYPE_RADIO_LIST,
                context.getString(R.string.player_network_stack),
                options
            )
        }

        @JvmStatic
        fun createIgnoreShortSegmentsCategory(context: Context): OptionCategory {
            return createIgnoreShortSegmentsCategory(context, Runnable { })
        }

        @JvmStatic
        fun createIgnoreShortSegmentsCategory(context: Context, onSetCallback: Runnable): OptionCategory {
            val sponsorBlockData = SponsorBlockData.instance(context)
            val title = context.getString(R.string.ignore_short_segments)

            val options: MutableList<OptionItem> = ArrayList()

            for (durationMs in Helpers.range(0, 20_000, 500)) {
                val sec = durationMs / 1_000f
                options.add(
                    UiOptionItem.from(
                        if (durationMs == 0) context.getString(R.string.option_disabled)
                        else context.resources.getQuantityString(R.plurals.seconds, sec.toInt(), Helpers.toString(sec)),
                        { _ ->
                            sponsorBlockData.setIgnoredDurationMs(durationMs.toLong())
                            onSetCallback.run()
                        },
                        durationMs.toLong() == sponsorBlockData.getIgnoredDurationMs()
                    )
                )
            }

            return OptionCategory.from(IGNORE_DURATION_ID, OptionCategory.TYPE_RADIO_LIST, title, options)
        }

        @JvmStatic
        fun showConfirmationDialog(context: Context, title: String, onConfirm: Runnable) {
            showConfirmationDialog(context, title, onConfirm, Runnable { })
        }

        @JvmStatic
        fun showConfirmationDialog(context: Context, title: String, onConfirm: Runnable, onCancel: Runnable) {
            val settingsPresenter = AppDialogPresenter.instance(context)

            val options: MutableList<OptionItem> = ArrayList()

            options.add(
                UiOptionItem.from(context.getString(android.R.string.cancel)) { _ ->
                    settingsPresenter.goBack()
                    onCancel.run()
                }
            )

            options.add(
                UiOptionItem.from(context.getString(R.string.btn_confirm)) { _ ->
                    settingsPresenter.goBack()
                    onConfirm.run()
                }
            )

            settingsPresenter.appendStringsCategory(title, options)

            settingsPresenter.showDialog(title)
        }

        @JvmStatic
        fun appendSeekIntervalDialogItems(context: Context, dialogPresenter: SettingsRows, playerData: PlayerData, closeOnSelect: Boolean) {
            val options: MutableList<OptionItem> = ArrayList()

            for (intervalMs in intArrayOf(1_000, 2_000, 3_000, 5_000, 7_000, 10_000, 15_000, 20_000, 30_000, 60_000)) {
                options.add(
                    UiOptionItem.from(
                        context.getString(R.string.seek_interval_sec, Helpers.toString(intervalMs / 1_000f)),
                        { _ ->
                            playerData.setSeekIncrementMs(intervalMs)
                            if (playerData.getSeekPreviewMode() == PlayerData.SEEK_PREVIEW_CAROUSEL_SLOW) {
                                Utils.showNotCompatibleMessage(context, R.string.player_seek_preview_carousel_slow)
                            }
                            if (closeOnSelect) {
                                AppDialogPresenter.instance(context).closeDialog()
                            }
                        },
                        intervalMs == playerData.getSeekIncrementMs()
                    )
                )
            }

            dialogPresenter.appendRadioCategory(context.getString(R.string.seek_interval), options)
        }

        @JvmStatic
        fun showAddToPlaylistDialog(context: Context, video: Video?, callback: VideoMenuCallback?) {
            if (video == null) {
                return
            }

            val itemManager = YouTubeMediaItemService.instance()

            itemManager.getPlaylistsInfoObserve(video.videoId).subscribe(
                { videoPlaylistInfos -> showAddToPlaylistDialog(context, video, callback, videoPlaylistInfos, null) },
                { error ->
                    // Fallback to something on error
                    Log.e(TAG, String.format("Get playlists error: %s", error.message))
                    MessageHelpers.showMessage(context, R.string.section_is_empty)
                }
            )
        }

        @JvmStatic
        fun showAddToPlaylistDialog(context: Context, video: Video?, callback: VideoMenuCallback?, playlistInfos: List<PlaylistInfo>?, onFinish: Runnable?) {
            // The player might have no video yet (see PlayerUIController)
            if (video == null) {
                return
            }

            if (playlistInfos == null) {
                MessageHelpers.showMessage(context, R.string.msg_signed_users_only)
                return
            }

            val dialogPresenter = AppDialogPresenter.instance(context)

            appendPlaylistDialogContent(context, video, callback, dialogPresenter, playlistInfos)
            dialogPresenter.showDialog(context.getString(R.string.dialog_add_to_playlist), onFinish)
        }

        private fun appendPlaylistDialogContent(
            context: Context, video: Video, callback: VideoMenuCallback?, dialogPresenter: AppDialogPresenter, playlistInfos: List<PlaylistInfo>
        ) {
            dialogPresenter.appendCheckedCategory(
                context.getString(R.string.dialog_add_to_playlist),
                createPlaylistOptions(context, video, callback, playlistInfos)
            )
        }

        /**
         * The playlists of Add/Remove from playlist, Watch later on top
         */
        @VisibleForTesting
        @JvmStatic
        fun createPlaylistOptions(context: Context, video: Video, callback: VideoMenuCallback?, playlistInfos: List<PlaylistInfo>): MutableList<OptionItem> {
            val options: MutableList<OptionItem> = ArrayList()
            // YouTube never marks Watch later as selected
            val isInWatchLater = WatchLaterManager.instance(context).isInWatchLater(video.videoId)
            val itemService = YouTubeMediaItemService.instance()
            var watchLater: OptionItem? = null

            // As YouTube gives them, the latest edited first, or by title, so that they don't move around (Sort options). A new list:
            // the player keeps the one given for the next time (see PlayerUIController).
            val infos = if (MainUIData.instance(context).getAddToPlaylistSorting() == MainUIData.ADD_TO_PLAYLIST_SORTING_NAME) {
                itemService.sortPlaylistsByTitle(playlistInfos)
            } else {
                playlistInfos
            }

            for (playlistInfo in infos) {
                val isWatchLater = WatchLaterManager.WATCH_LATER_PLAYLIST_ID == playlistInfo.playlistId
                val isSelected = isInPlaylist(itemService, video, playlistInfo, isInWatchLater)

                val option = UiOptionItem.from(
                    playlistInfo.title,
                    // Apart from one on YouTube of the same title: they're separate playlists
                    if (itemService.isKeptOnDevice(playlistInfo)) context.getString(R.string.on_this_device) else null,
                    { item ->
                        addRemoveFromPlaylist(context, video, callback, playlistInfo, item.isSelected())
                        GeneralData.instance(context).setLastPlaylistId(playlistInfo.playlistId)
                        GeneralData.instance(context).setLastPlaylistTitle(playlistInfo.title)
                    },
                    isSelected
                )

                if (isWatchLater && watchLater == null) {
                    watchLater = option
                } else {
                    options.add(option)
                }
            }

            // Watch later on top, set apart from the other playlists (see PlaylistOrder)
            if (watchLater != null) {
                if (options.isNotEmpty()) {
                    val separator = UiOptionItem.from("")
                    separator.setSeparator(true)
                    options.add(0, separator)
                }

                options.add(0, watchLater)
            }

            return options
        }

        /**
         * The video is in one of the playlists, as Add/Remove from playlist shows them checked (see isInPlaylist): the player's button
         * shows the same
         */
        @JvmStatic
        fun isInAnyPlaylist(context: Context, video: Video?, @Nullable playlistInfos: List<PlaylistInfo>?): Boolean {
            if (video == null || playlistInfos == null) {
                return false
            }

            val isInWatchLater = WatchLaterManager.instance(context).isInWatchLater(video.videoId)
            val itemService = YouTubeMediaItemService.instance()

            for (playlistInfo in playlistInfos) {
                if (isInPlaylist(itemService, video, playlistInfo, isInWatchLater)) {
                    return true
                }
            }

            return false
        }

        /**
         * Checked in Add/Remove from playlist. An edit made in the app comes first: YouTube tells about it late, and the video keeps the
         * playlist it's opened from until it's taken out of it. YouTube never marks Watch later as selected.
         *
         * @param isInWatchLater the video is in Watch later (see WatchLaterManager.isInWatchLater)
         */
        private fun isInPlaylist(itemService: YouTubeMediaItemService, video: Video, playlistInfo: PlaylistInfo, isInWatchLater: Boolean): Boolean {
            val recentEdit = itemService.getRecentPlaylistEdit(playlistInfo.playlistId, video.videoId)

            if (recentEdit != null) {
                return recentEdit
            }

            return playlistInfo.isSelected || Helpers.equals(playlistInfo.playlistId, video.playlistId) ||
                (isInWatchLater && WatchLaterManager.WATCH_LATER_PLAYLIST_ID == playlistInfo.playlistId)
        }

        private fun addRemoveFromPlaylist(context: Context, video: Video?, callback: VideoMenuCallback?, playlistInfo: PlaylistInfo, add: Boolean) {
            if (video == null) {
                return
            }

            val playlistId = playlistInfo.playlistId
            // The player keeps the list for the next time
            setSelected(playlistInfo, add)

            val editObserve: Observable<Void>
            val itemManager = YouTubeMediaItemService.instance()

            if (add) {
                val mediaItem = video.mediaItem ?: SimpleMediaItem.from(video)
                editObserve = itemManager.addToPlaylistObserve(playlistId, mediaItem)
            } else {
                // Check that the current video belongs to the right section
                if (callback != null && Helpers.equals(video.playlistId, playlistId)) {
                    callback.onItemAction(video, VideoMenuCallback.ACTION_REMOVE_FROM_PLAYLIST)
                }
                editObserve = itemManager.removeFromPlaylistObserve(playlistId, video.videoId)
            }

            // Handle error: Maximum playlist size exceeded (> 5000 items)
            RxHelper.execute(
                editObserve,
                { error: Throwable? ->
                    setSelected(playlistInfo, !add)
                    MessageHelpers.showLongMessage(context, ErrorMessages.describe(error))
                },
                {
                    WatchLaterManager.onPlaylistEdited(context, playlistId, video, add)
                    PlaylistOrderKeeper.onPlaylistEdited(context, playlistId, add)
                }
            )
        }

        private fun setSelected(playlistInfo: PlaylistInfo, isSelected: Boolean) {
            if (playlistInfo is YouTubePlaylistInfo) {
                playlistInfo.setSelected(isSelected)
            }
        }

        @JvmStatic
        fun showPlaylistOrderDialog(context: Context, video: Video?, onClose: Runnable?) {
            if (video == null) {
                return
            }

            if (video.hasPlaylist()) {
                showPlaylistOrderDialog(context, video.playlistId, onClose)
            } else if (video.belongsToUserPlaylists()) {
                MediaServiceManager.instance().loadChannelUploads(video) { group ->
                    val mediaItems = group!!.mediaItems
                    if (mediaItems == null || mediaItems.isEmpty()) {
                        return@loadChannelUploads
                    }

                    val playlistId = mediaItems[0]?.playlistId

                    showPlaylistOrderDialog(context, playlistId, onClose)
                }
            }
        }

        @JvmStatic
        fun showPlaylistOrderDialog(context: Context, playlistId: String?, onClose: Runnable?) {
            val dialogPresenter = AppDialogPresenter.instance(context)

            val generalData = GeneralData.instance(context)

            val options: MutableList<OptionItem> = ArrayList()

            for (pair in arrayOf(
                    intArrayOf(R.string.playlist_order_added_date_newer_first, MediaItemService.PLAYLIST_ORDER_ADDED_DATE_NEWER_FIRST),
                    intArrayOf(R.string.playlist_order_added_date_older_first, MediaItemService.PLAYLIST_ORDER_ADDED_DATE_OLDER_FIRST),
                    intArrayOf(R.string.playlist_order_popularity, MediaItemService.PLAYLIST_ORDER_POPULARITY),
                    intArrayOf(R.string.playlist_order_published_date_newer_first, MediaItemService.PLAYLIST_ORDER_PUBLISHED_DATE_NEWER_FIRST),
                    intArrayOf(R.string.playlist_order_published_date_older_first, MediaItemService.PLAYLIST_ORDER_PUBLISHED_DATE_OLDER_FIRST)
                )) {
                options.add(
                    UiOptionItem.from(context.getString(pair[0])) { optionItem ->
                        if (optionItem.isSelected()) {
                            RxHelper.execute(
                                YouTubeMediaItemService.instance().setPlaylistOrderObserve(playlistId, pair[1]),
                                { error -> MessageHelpers.showMessage(context, R.string.owned_playlist_warning) },
                                {
                                    generalData.setPlaylistOrder(playlistId, pair[1])
                                    ViewManager.instance(context).refreshCurrentView()
                                    if (onClose != null) {
                                        dialogPresenter.closeDialog()
                                        onClose.run()
                                    }
                                    MessageHelpers.showMessage(context, R.string.msg_done)
                                }
                            )
                        }
                    }
                )
            }

            dialogPresenter.appendRadioCategory(context.getString(R.string.playlist_order), options)

            dialogPresenter.showDialog(context.getString(R.string.playlist_order))
        }

        @JvmStatic
        fun showPlaybackQueueDialog(context: Context, onClick: OnVideoClick) {
            val playbackQueueCategoryTitle = context.getString(R.string.playback_queue_category_title)

            val settingsPresenter = AppDialogPresenter.instance(context)

            val options: MutableList<OptionItem> = ArrayList()

            val playlist = Playlist.instance()

            for (video in playlist.getAll()) {
                val title = video.getTitle()
                val author = video.getAuthor()
                //options.add(0, UiOptionItem.from( // Add to start (recent videos on top)
                options.add(
                    UiOptionItem.from( // Add to end (like on mobile client)
                        String.format("%s - %s", title ?: "...", author ?: "..."),
                        { _ ->
                            video.fromQueue = true
                            onClick.onClick(video)
                            settingsPresenter.closeDialog()
                        },
                        video === playlist.getCurrent()
                    )
                )
            }

            settingsPresenter.appendRadioCategory(playbackQueueCategoryTitle, options)

            settingsPresenter.showDialog(playbackQueueCategoryTitle)
        }
    }
}
