package com.campsite1191.cove.manager

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.di.AboutSettingsPresenterEntryPoint
import com.campsite1191.cove.di.AccountSettingsPresenterEntryPoint
import com.campsite1191.cove.di.ContentFilteringSettingsPresenterEntryPoint
import com.campsite1191.cove.di.MainUISectionSettingsPresenterEntryPoint
import com.campsite1191.cove.di.PlayerSectionSettingsPresenterEntryPoint
import com.campsite1191.cove.di.SearchSectionSettingsPresenterEntryPoint
import com.campsite1191.cove.di.SystemSectionSettingsPresenterEntryPoint
import com.campsite1191.cove.model.SettingsItem
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.model.SettingsRows
import com.campsite1191.cove.playback.exoplayer.selector.ExoFormatItem
import com.campsite1191.cove.playback.exoplayer.selector.FormatItem
import com.campsite1191.cove.playback.exoplayer.selector.FormatItem.VideoPreset
import com.campsite1191.cove.playback.exoplayer.selector.TrackSelectorManager
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.helpers.Helpers

class AppDataSourceManager private constructor() {
    fun getSettingItems(context: Context): List<SettingsItem> {
        val settingItems: MutableList<SettingsItem> = ArrayList()

        settingItems.add(SettingsItem(context.getString(R.string.settings_accounts), Runnable { AccountSettingsPresenterEntryPoint.from(context).show() }, R.drawable.settings_account))
        val systemSectionSettingsPresenter = SystemSectionSettingsPresenterEntryPoint.from(context)
        settingItems.add(
            SettingsItem(context.getString(R.string.settings_system), Runnable { systemSectionSettingsPresenter.show() }, R.drawable.settings_app)
                .withCards(systemSectionSettingsPresenter)
        )
        val mainUISectionSettingsPresenter = MainUISectionSettingsPresenterEntryPoint.from(context)
        settingItems.add(
            SettingsItem(context.getString(R.string.settings_main_ui), Runnable { mainUISectionSettingsPresenter.show() }, R.drawable.settings_main_ui)
                .withCards(mainUISectionSettingsPresenter)
        )
        val contentFilteringSettingsPresenter = ContentFilteringSettingsPresenterEntryPoint.from(context)
        settingItems.add(
            SettingsItem(context.getString(R.string.settings_content_filtering), Runnable { contentFilteringSettingsPresenter.show() }, R.drawable.settings_content_filtering)
                .withCards(contentFilteringSettingsPresenter)
        )
        val playerSectionSettingsPresenter = PlayerSectionSettingsPresenterEntryPoint.from(context)
        settingItems.add(
            SettingsItem(context.getString(R.string.settings_player), Runnable { playerSectionSettingsPresenter.show() }, R.drawable.settings_player)
                .withCards(playerSectionSettingsPresenter)
        )
        val searchSectionSettingsPresenter = SearchSectionSettingsPresenterEntryPoint.from(context)
        settingItems.add(
            SettingsItem(context.getString(R.string.settings_search), Runnable { searchSectionSettingsPresenter.show() }, R.drawable.settings_search)
                .withCards(searchSectionSettingsPresenter)
        )

        if (Helpers.equalsAny(context.packageName, *Utils.KNOWN_PACKAGES)) {
            val aboutSettingsPresenter = AboutSettingsPresenterEntryPoint.from(context)
            settingItems.add(
                SettingsItem(context.getString(R.string.settings_about), Runnable { aboutSettingsPresenter.show() }, R.drawable.settings_about)
                    .withPanel(object : SettingsPanel {
                        override fun appendRows(rows: SettingsRows) {
                            aboutSettingsPresenter.appendRows(rows)
                        }
                    })
            )
        }

        return settingItems
    }

    val videoPresets: Array<VideoPreset>
        get() {
            val presets = arrayOf(
                VideoPreset("144p     30fps    avc", "256,144,30,avc"),
                VideoPreset("144p     30fps    vp9", "256,144,30,vp9"),
                VideoPreset("144p     30fps    av01", "256,144,30,av01"),
                VideoPreset("240p     30fps    avc", "320,240,30,avc"),
                VideoPreset("240p     30fps    vp9", "320,240,30,vp9"),
                VideoPreset("240p     30fps    av01", "320,240,30,av01"),
                VideoPreset("360p     30fps    avc", "640,360,30,avc"),
                VideoPreset("360p     30fps    vp9", "640,360,30,vp9"),
                VideoPreset("360p     30fps    av01", "640,360,30,av01"),
                VideoPreset("360p     60fps    avc", "640,360,60,avc"),
                VideoPreset("360p     60fps    vp9", "640,360,60,vp9"),
                VideoPreset("360p     60fps    av01", "640,360,60,av01"),
                VideoPreset("480p     30fps    avc", "854,480,30,avc"),
                VideoPreset("480p     30fps    vp9", "854,480,30,vp9"),
                VideoPreset("480p     30fps    av01", "854,480,30,av01"),
                VideoPreset("480p     60fps    avc", "854,480,60,avc"),
                VideoPreset("480p     60fps    vp9", "854,480,60,vp9"),
                VideoPreset("480p     60fps    av01", "854,480,60,av01"),
                VideoPreset("720p     30fps    avc", "1280,720,30,avc"),
                VideoPreset("720p     60fps    avc", "1280,720,60,avc"),
                VideoPreset("720p     30fps    vp9", "1280,720,30,vp9"),
                VideoPreset("720p     60fps    vp9", "1280,720,60,vp9"),
                VideoPreset("720p     30fps    av01", "1280,720,30,av01"),
                VideoPreset("720p     60fps    av01", "1280,720,60,av01"),
                VideoPreset("720p     30fps    av01+hdr", "1280,720,30,av01.hdr"),
                VideoPreset("720p     60fps    av01+hdr", "1280,720,60,av01.hdr"),
                VideoPreset("1080p    30fps    avc", "1920,1080,30,avc"),
                VideoPreset("1080p    60fps    avc", "1920,1080,60,avc"),
                VideoPreset("1080p    30fps    vp9", "1920,1080,30,vp9"),
                VideoPreset("1080p    60fps    vp9", "1920,1080,60,vp9"),
                VideoPreset("1080p    30fps    vp9+hdr", "1920,1080,30,vp9.2"),
                VideoPreset("1080p    60fps    vp9+hdr", "1920,1080,60,vp9.2"),
                VideoPreset("1080p    30fps    av01", "1920,1080,30,av01"),
                VideoPreset("1080p    60fps    av01", "1920,1080,60,av01"),
                VideoPreset("1080p    30fps    av01+hdr", "1920,1080,30,av01.hdr"),
                VideoPreset("1080p    60fps    av01+hdr", "1920,1080,60,av01.hdr"),
                VideoPreset("(2K) 1440p    30fps    vp9", "2560,1440,30,vp9"),
                VideoPreset("(2K) 1440p    60fps    vp9", "2560,1440,60,vp9"),
                VideoPreset("(2K) 1440p    30fps    vp9+hdr", "2560,1440,30,vp9.2"),
                VideoPreset("(2K) 1440p    60fps    vp9+hdr", "2560,1440,60,vp9.2"),
                VideoPreset("(2K) 1440p    30fps    av01", "2560,1440,30,av01"),
                VideoPreset("(2K) 1440p    60fps    av01", "2560,1440,60,av01"),
                VideoPreset("(2K) 1440p    30fps    av01+hdr", "2560,1440,30,av01.hdr"),
                VideoPreset("(2K) 1440p    60fps    av01+hdr", "2560,1440,60,av01.hdr"),
                VideoPreset("(4K) 2160p    30fps    vp9", "3840,2160,30,vp9"),
                VideoPreset("(4K) 2160p    60fps    vp9", "3840,2160,60,vp9"),
                VideoPreset("(4K) 2160p    30fps    vp9+hdr", "3840,2160,30,vp9.2"),
                VideoPreset("(4K) 2160p    60fps    vp9+hdr", "3840,2160,60,vp9.2"),
                VideoPreset("(4K) 2160p    30fps    av01", "3840,2160,30,av01"),
                VideoPreset("(4K) 2160p    60fps    av01", "3840,2160,60,av01"),
                VideoPreset("(4K) 2160p    30fps    av01+hdr", "3840,2160,30,av01.hdr"),
                VideoPreset("(4K) 2160p    60fps    av01+hdr", "3840,2160,60,av01.hdr"),
                VideoPreset("(8K) 4320p    30fps    vp9", "7680,4320,30,vp9"),
                VideoPreset("(8K) 4320p    60fps    vp9", "7680,4320,60,vp9"),
                VideoPreset("(8K) 4320p    30fps    vp9+hdr", "7680,4320,30,vp9.2"),
                VideoPreset("(8K) 4320p    60fps    vp9+hdr", "7680,4320,60,vp9.2"),
                VideoPreset("(8K) 4320p    30fps    av01", "7680,4320,30,av01"),
                VideoPreset("(8K) 4320p    60fps    av01", "7680,4320,60,av01"),
                VideoPreset("(8K) 4320p    30fps    av01+hdr", "7680,4320,30,av01.hdr"),
                VideoPreset("(8K) 4320p    60fps    av01+hdr", "7680,4320,60,av01.hdr")
                // VideoPreset("Adaptive", null)
            )

            return presets
        }

    /**
     * The audio formats of the settings, by itag, with its DRC and voice boost copies.<br/>
     * A video without the copy chosen plays the original of the itag.
     */
    fun getAudioFormats(): List<FormatItem?> {
        val formats: MutableList<FormatItem?> = ArrayList()

        addAudioFormat(formats, "380", "ac-3", 384_000, false)
        addAudioFormat(formats, "328", "ec-3", 384_000, false)
        addAudioFormat(formats, "251", "opus", 160_000, true)
        addAudioFormat(formats, "140", "mp4a.40.2", 128_000, true)
        addAudioFormat(formats, "250", "opus", 70_000, true)
        addAudioFormat(formats, "249", "opus", 50_000, true)
        addAudioFormat(formats, "139", "mp4a.40.5", 48_000, true)

        return formats
    }

    companion object {
        private var instance: AppDataSourceManager? = null

        fun instance(): AppDataSourceManager {
            var currentInstance = instance

            if (currentInstance == null) {
                currentInstance = AppDataSourceManager()
                instance = currentInstance
            }

            return currentInstance
        }

        private fun addAudioFormat(formats: MutableList<FormatItem?>, iTag: String, codecs: String, bitrate: Int, hasCopies: Boolean) {
            formats.add(audioFormat(iTag, codecs, bitrate, false, false))

            if (hasCopies) {
                formats.add(audioFormat(iTag, codecs, bitrate, true, false))
                formats.add(audioFormat(iTag, codecs, bitrate, false, true))
            }
        }

        private fun audioFormat(iTag: String, codecs: String, bitrate: Int, isDrc: Boolean, isVb: Boolean): FormatItem? = ExoFormatItem.from(
            FormatItem.TYPE_AUDIO, TrackSelectorManager.RENDERER_INDEX_AUDIO, iTag, codecs,
            -1, -1, -1f, null, false, bitrate, isDrc, isVb
        )
    }
}
