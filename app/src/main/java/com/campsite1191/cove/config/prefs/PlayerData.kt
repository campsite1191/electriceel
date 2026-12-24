package com.campsite1191.cove.config.prefs

import android.content.Context
import android.content.SharedPreferences
import android.os.Build.VERSION
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import androidx.core.content.edit
import androidx.core.view.isNotEmpty
import androidx.media3.ui.CaptionStyleCompat
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.AppPrefs.ProfileChangeListener
import com.campsite1191.cove.config.prefs.common.DataChangeBase
import com.campsite1191.cove.config.prefs.common.PendingSave
import com.campsite1191.cove.playback.autoframerate.ModeSyncManager
import com.campsite1191.cove.playback.exoplayer.other.SubtitleManager.SubtitleStyle
import com.campsite1191.cove.playback.exoplayer.selector.ExoFormatItem
import com.campsite1191.cove.playback.exoplayer.selector.FormatItem
import com.campsite1191.cove.playback.exoplayer.selector.track.MediaTrack
import com.campsite1191.cove.playback.models.manager.PlayerConstants
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.helpers.Helpers
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlayerData @Inject constructor(
    @ApplicationContext context: Context,
    private val prefs: AppPrefs
) : DataChangeBase(),
    PlayerConstants,
    ProfileChangeListener {
    var okButtonBehavior: Int = 0
        set(option) {
            field = option
            persistUnlessRestoring()
        }
    var uiHideTimeoutSec: Int = 0
        set(timeoutSec) {
            field = timeoutSec
            persistUnlessRestoring()
        }
    var seekUiHideTimeoutMs: Int = 0
        set(timeoutMs) {
            field = timeoutMs
            persistUnlessRestoring()
        }
    var minVideoHeight: Int = 0
        set(height) {
            field = height
            persistUnlessRestoring()
        }
    var isSeekConfirmPauseEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isClockEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isGlobalClockEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isRemainingTimeEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var backgroundMode: Int = 0
        set(type) {
            field = type
            persistUnlessRestoring()
        }
    var savedVideoFormat: FormatItem? = null
        private set
    var tempVideoFormat: FormatItem? = null
        set(format) {
            field = format
        }
    var isVideoOff: Boolean = false
        set(videoOff) {
            field = videoOff
            persistUnlessRestoring()
        }

    private var subtitlesOffByVideo: MutableMap<String, Long>? = null
    var savedAudioFormat: FormatItem? = null
        private set
    var tempAudioFormat: FormatItem? = null
        set(format) {
            field = format
        }
    var isSoundOff: Boolean = false
        set(soundOff) {
            field = soundOff
            persistUnlessRestoring()
        }
    private var subtitleFormat: FormatItem? = null
    var videoBufferType: Int = 0
        private set
    var subtitleStyles: MutableList<SubtitleStyle> = ArrayList()
        private set
    private var subtitleStyleIndex = 0
    var resizeMode: Int = 0
        set(mode) {
            field = mode
            persistUnlessRestoring()
        }
    var aspectRatio: Float = 0f
        set(ratio) {
            field = ratio
            persistUnlessRestoring()
        }
    var seekPreviewMode: Int = 0
        set(mode) {
            field = mode
            persistUnlessRestoring()
        }
    private var currentSpeed = 0f
    var lastSpeed: Float = 0f
        set(speed) {
            if (speed > 0 && !Helpers.floatEquals(speed, 1.0f)) {
                field = speed
            } else if (currentSpeed > 0 && !Helpers.floatEquals(currentSpeed, 1.0f)) {
                field = currentSpeed
            }
        }
    var isAfrEnabled: Boolean = false
        set(enabled) {
            field = enabled
            persistUnlessRestoring()
        }
    var isAfrFpsCorrectionEnabled: Boolean = false
        set(enabled) {
            field = enabled
            persistUnlessRestoring()
        }
    var isAfrResSwitchEnabled: Boolean = false
        set(enabled) {
            field = enabled
            persistUnlessRestoring()
        }
    var afrPauseMs: Int = 0
        set(pauseSec) {
            field = pauseSec
            persistUnlessRestoring()
        }
    var audioDelayMs: Int = 0
        private set
    var audioLanguage: String? = null
        private set
    var subtitleLanguage: String? = null
        set(language) {
            field = language
            persistUnlessRestoring()
        }
    var isAllSpeedEnabled: Boolean = false
        private set
    var playbackMode: Int = 0
        set(mode) {
            field = mode
            persistUnlessRestoring()
        }
    var isQualityInfoEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isSpeedPerVideoEnabled: Boolean = false
        private set
    var isTimeCorrectionEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isGlobalEndingTimeEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isEndingTimeEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isDoubleRefreshRateEnabled: Boolean = false
        set(enabled) {
            field = enabled
            persistUnlessRestoring()
        }
    var isSeekConfirmPlayEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var seekIncrementMs: Int = 0
        private set
    var subtitleScale: Float = 0f
        set(scale) {
            field = scale
            persistUnlessRestoring()
        }
    var playerVolume: Float = 0f
        set(scale) {
            field = scale
            persistUnlessRestoring()
        }
    var isTooltipsEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var subtitlePosition: Float = 0f
        set(position) {
            field = position
            persistUnlessRestoring()
        }
    var isNumberKeySeekEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isSkip24RateEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isSkipShortsEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isAfrKeepModeEnabled: Boolean = false
        private set
    var afrKeepModeMinRate: Int = 0
        private set
    private val skippedAfrFrameRates: MutableList<Int> = ArrayList()
    private val skippedAfrRefreshRates: MutableList<Int> = ArrayList()
    var isLiveChatEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var lastSubtitleFormats: MutableList<FormatItem> = ArrayList()
        private set
    private var enabledSubtitlesPerChannel: MutableList<String?> = ArrayList()
    var isSubtitlesPerChannelEnabled: Boolean = false
        private set
    var isSpeedPerChannelEnabled: Boolean = false
        private set
    private val speedsByChannel: MutableMap<String?, SpeedItem> = HashMap()
    var pitch: Float = 0f
        set(pitch) {
            field = pitch
            persistUnlessRestoring()
        }
    var afrSwitchTimeMs: Long = 0
        set(timeMillis) {
            field = timeMillis
        }
    private var lastAudioLanguageList: MutableList<String?> = ArrayList()
    val lastAudioLanguages: List<String> get() = lastAudioLanguageList as List<String>
    private val pendingStateSave = PendingSave { persistStateInt() }
    private var isRestoring = false
    var isLegacyCodecsForced: Boolean = false
        set(forced) {
            field = forced
            persistUnlessRestoring()
        }
    var isAudioDelayEnabled: Boolean = false
        set(enabled) {
            field = enabled
            persistUnlessRestoring()
        }

    private class SpeedItem(var channelId: String?, var speed: Float) {
        override fun toString(): String = Helpers.mergeObj(channelId, speed)

        companion object {
            fun fromString(specs: String?): SpeedItem {
                val split = Helpers.splitObj(specs)

                if (split == null || split.size != 2) {
                    return SpeedItem(null, 1f)
                }

                return SpeedItem(Helpers.parseStr(split[0]), Helpers.parseFloat(split[1]))
            }
        }
    }

    init {
        prefs.addListener(this)
        initSubtitleStyles()
        restoreState()
    }

    fun applyAllSpeedEnabled(enable: Boolean) {
        isAllSpeedEnabled = enable
        isSpeedPerVideoEnabled = false
        isSpeedPerChannelEnabled = false
        persistState()
    }

    fun applySpeedPerVideoEnabled(enable: Boolean) {
        isSpeedPerVideoEnabled = enable
        isAllSpeedEnabled = false
        isSpeedPerChannelEnabled = false
        persistState()
    }

    fun getFormat(type: Int): FormatItem? {
        val format = when (type) {
            FormatItem.TYPE_VIDEO -> if (isVideoOff) FormatItem.NO_VIDEO else savedVideoFormat
            FormatItem.TYPE_AUDIO -> if (isSoundOff) FormatItem.NO_AUDIO else savedAudioFormat
            FormatItem.TYPE_SUBTITLE -> subtitleFormat
            else -> null
        }

        val track = FormatItem.toMediaTrack(format)
        if (track != null) {
            track.isSaved = true
        }

        return FormatItem.checkFormat(format, type)
    }

    fun updateFormat(format: FormatItem?) {
        if (format == null) {
            return
        }

        if (format.type == FormatItem.TYPE_VIDEO) {
            if (format.isDefault) {
                isVideoOff = true
            } else {
                savedVideoFormat = format
                isVideoOff = false
            }
            tempVideoFormat = null
        } else if (format.type == FormatItem.TYPE_AUDIO) {
            savedAudioFormat = format
            tempAudioFormat = null
        } else if (format.type == FormatItem.TYPE_SUBTITLE) {
            rememberLastSubtitleFormat(format)
            subtitleFormat = format
        }

        persistState()
    }

    fun markSubtitlesOffFor(videoId: String?) {
        if (videoId == null) {
            return
        }

        val offUntil = subtitlesOffUntil()
        val nowMs = System.currentTimeMillis()
        subtitlesOffPrefs().edit {
            removeExpiredSubtitlesOff(offUntil, nowMs, this)
            offUntil[videoId] = nowMs + SUBTITLES_OFF_KEEP_MS
            putLong(videoId, nowMs + SUBTITLES_OFF_KEEP_MS)

            while (offUntil.size > MAX_SUBTITLES_OFF_VIDEOS) {
                var first: String? = null

                for ((key, value) in offUntil) {
                    if (first == null || value < offUntil.getValue(first)) {
                        first = key
                    }
                }

                first?.let { offUntil.remove(it) }
                remove(first)
            }
        }
    }

    fun isSubtitlesOffFor(videoId: String?): Boolean {
        if (videoId == null) {
            return false
        }

        val offUntil = subtitlesOffUntil()
        val untilMs = offUntil[videoId]

        if (untilMs == null) {
            return false
        }

        if (untilMs > System.currentTimeMillis()) {
            return true
        }

        clearSubtitlesOffFor(videoId)

        return false
    }

    fun clearSubtitlesOffFor(videoId: String?) {
        if (videoId == null || subtitlesOffUntil().remove(videoId) == null) {
            return
        }

        subtitlesOffPrefs().edit { remove(videoId) }
    }

    private fun subtitlesOffUntil(): MutableMap<String, Long> {
        var offUntil = subtitlesOffByVideo

        if (offUntil == null) {
            offUntil = HashMap()
            val prefs = subtitlesOffPrefs()
            prefs.edit {
                for ((key, value) in prefs.all) {
                    if (value is Long) {
                        offUntil[key] = value
                    } else {
                        remove(key)
                    }
                }

                removeExpiredSubtitlesOff(offUntil, System.currentTimeMillis(), this)
            }
            subtitlesOffByVideo = offUntil
        }

        return offUntil
    }

    val lastSubtitleFormat: FormatItem get() = if (lastSubtitleFormats.isNotEmpty()) lastSubtitleFormats[0] else FormatItem.SUBTITLE_NONE

    private fun rememberLastSubtitleFormat(format: FormatItem?) {
        val current = subtitleFormat

        if (format != null && !format.isDefault) {
            lastSubtitleFormats.remove(format)
            lastSubtitleFormats.add(0, format)
        } else if (current != null && !current.isDefault) {
            lastSubtitleFormats.remove(current)
            lastSubtitleFormats.add(0, current)
        }
    }

    fun enableSubtitlesPerChannel(channelId: String?) {
        enabledSubtitlesPerChannel.add(channelId)
        persistState()
    }

    fun disableSubtitlesPerChannel(channelId: String?) {
        enabledSubtitlesPerChannel.remove(channelId)
        persistState()
    }

    fun isSubtitlesPerChannelEnabled(channelId: String?): Boolean {
        if (channelId == null) {
            return false
        }

        return enabledSubtitlesPerChannel.contains(channelId)
    }

    fun updateSubtitlesPerChannelEnabled(enable: Boolean) {
        isSubtitlesPerChannelEnabled = enable
        persistState()
    }

    fun updateVideoBufferType(type: Int) {
        videoBufferType = type
        persistState()
    }

    val subtitleStyle: SubtitleStyle get() = subtitleStyles[subtitleStyleIndex]

    fun selectSubtitleStyle(subtitleStyle: SubtitleStyle) {
        subtitleStyleIndex = subtitleStyles.indexOf(subtitleStyle)
        persistState()
    }

    val speed: Float get() = getSpeed(null)

    fun applySpeed(speed: Float) {
        setSpeed(null, speed)
    }

    fun getSpeed(channelId: String?): Float {
        var speedItem: SpeedItem? = null

        if (isSpeedPerChannelEnabled && channelId != null) {
            speedItem = speedsByChannel[channelId]
            currentSpeed = 1.0f
        }

        if (speedItem != null) {
            currentSpeed = speedItem.speed
        }

        return currentSpeed
    }

    fun setSpeed(channelId: String?, speed: Float) {
        if (currentSpeed == speed && channelId == null) {
            return
        }

        if (isSpeedPerChannelEnabled && channelId != null) {
            if (Helpers.floatEquals(speed, 1.0f)) {
                speedsByChannel.remove(channelId)
            } else {
                speedsByChannel[channelId] = SpeedItem(channelId, speed)
            }
        }
        lastSpeed = speed
        currentSpeed = speed
        persistState()
    }

    fun applySpeedPerChannelEnabled(enable: Boolean) {
        isSpeedPerChannelEnabled = enable
        isSpeedPerVideoEnabled = false
        isAllSpeedEnabled = false
        persistState()
    }

    fun applyAudioDelayMs(delayMs: Int) {
        audioDelayMs = delayMs
        persistState()
    }

    fun applyAudioLanguage(language: String?) {
        audioLanguage = language
        rememberLastAudioLanguage(language)
        persistState()
    }

    @Suppress("UNCHECKED_CAST")
    private fun rememberLastAudioLanguage(language: String?) {
        lastAudioLanguageList.remove(language)
        lastAudioLanguageList.add(0, language)
    }

    fun applyAfrKeepModeEnabled(enable: Boolean) {
        isAfrKeepModeEnabled = enable
        persistKeepMode()
    }

    fun applyAfrKeepModeMinRate(minRateHz: Int) {
        afrKeepModeMinRate = minRateHz.coerceAtLeast(0)
        persistKeepMode()
    }

    private fun persistKeepMode() {
        prefs.setProfileData(AFR_KEEP_MODE_DATA, Helpers.mergeData(isAfrKeepModeEnabled, afrKeepModeMinRate))
    }

    val afrSkipFrameRates: List<Int> get() = skippedAfrFrameRates.toList()

    fun setAfrSkipFrameRate(rateMilli: Int, skip: Boolean) {
        setListed(skippedAfrFrameRates, rateMilli, skip)
        persistSkipRates()
    }

    val afrSkipRefreshRates: List<Int> get() = skippedAfrRefreshRates.toList()

    fun setAfrSkipRefreshRate(rateMilli: Int, skip: Boolean) {
        setListed(skippedAfrRefreshRates, rateMilli, skip)
        persistSkipRates()
    }

    private fun persistSkipRates() {
        prefs.setProfileData(
            AFR_SKIP_RATES_DATA,
            Helpers.mergeData(
                Helpers.mergeList(skippedAfrFrameRates),
                Helpers.mergeList(skippedAfrRefreshRates)
            )
        )
    }

    val defaultSubtitleFormat: FormatItem get() = FormatItem.SUBTITLE_NONE

    fun applySeekIncrementMs(incrementMs: Int) {
        seekIncrementMs = incrementMs
        persistState()
    }

    private fun initSubtitleStyles() {
        subtitleStyles.add(
            SubtitleStyle(R.string.subtitle_white_transparent, R.color.light_grey, R.color.transparent, CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW)
        )
        subtitleStyles.add(
            SubtitleStyle(R.string.subtitle_white_semi_transparent, R.color.light_grey, R.color.semi_transparent, CaptionStyleCompat.EDGE_TYPE_OUTLINE)
        )
        subtitleStyles.add(
            SubtitleStyle(R.string.subtitle_white_black, R.color.light_grey, R.color.black, CaptionStyleCompat.EDGE_TYPE_OUTLINE)
        )
        subtitleStyles.add(
            SubtitleStyle(R.string.subtitle_yellow_transparent, R.color.yellow, R.color.transparent, CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW)
        )
        subtitleStyles.add(
            SubtitleStyle(R.string.subtitle_yellow_semi_transparent, R.color.yellow, R.color.semi_transparent, CaptionStyleCompat.EDGE_TYPE_OUTLINE)
        )
        subtitleStyles.add(
            SubtitleStyle(R.string.subtitle_yellow_black, R.color.yellow, R.color.black, CaptionStyleCompat.EDGE_TYPE_OUTLINE)
        )

        subtitleStyles.add(SubtitleStyle(R.string.subtitle_system))
    }

    private fun restoreState() {
        isRestoring = true
        try {
            val data = prefs.getProfileData(VIDEO_PLAYER_DATA)

            val split = Helpers.splitData(data)

            val yellowOnSemiBgSubIdx = 4
            okButtonBehavior = Helpers.parseInt(split, 0, OK_UI_AND_PAUSE)
            uiHideTimeoutSec = Helpers.parseInt(split, 1, 5)
            seekPreviewMode = Helpers.parseInt(split, 3, SEEK_PREVIEW_CAROUSEL_FAST)
            isSeekConfirmPauseEnabled = Helpers.parseBoolean(split, 4, false)
            isClockEnabled = Helpers.parseBoolean(split, 5, true)
            isRemainingTimeEnabled = Helpers.parseBoolean(split, 6, true)
            backgroundMode = Helpers.parseInt(split, 7, PlayerConstants.BACKGROUND_MODE_DEFAULT)
            val parsedVideoFormat = ExoFormatItem.from(Helpers.parseStr(split, 9))
            val isLegacyVideoOff = parsedVideoFormat != null && parsedVideoFormat.isDefault
            savedVideoFormat = FormatItem.NO_VIDEO
            val parsedAudioFormat = ExoFormatItem.from(Helpers.parseStr(split, 10))
            val isLegacySoundOff = parsedAudioFormat != null && parsedAudioFormat.isDefault
            savedAudioFormat = FormatItem.NO_AUDIO
            subtitleFormat = ExoFormatItem.from(Helpers.parseStr(split, 11)) ?: defaultSubtitleFormat
            videoBufferType = Helpers.parseInt(split, 12, PlayerConstants.BUFFER_MEDIUM)
            subtitleStyleIndex = Helpers.parseInt(split, 13, 0)
            resizeMode = Helpers.parseInt(split, 14, PlayerConstants.RESIZE_MODE_DEFAULT)
            currentSpeed = Helpers.parseFloat(split, 15, 1.0f)
            isAfrEnabled = Helpers.parseBoolean(split, 16, false)
            isAfrFpsCorrectionEnabled = Helpers.parseBoolean(split, 17, true)
            isAfrResSwitchEnabled = Helpers.parseBoolean(split, 18, false)
            audioDelayMs = Helpers.parseInt(split, 20, 0)
            isAllSpeedEnabled = Helpers.parseBoolean(split, 21, false)
            isLegacyCodecsForced = Helpers.parseBoolean(split, 24, false)
            isQualityInfoEnabled = Helpers.parseBoolean(split, 28, true)
            isSpeedPerVideoEnabled = Helpers.parseBoolean(split, 29, false)
            aspectRatio = Helpers.parseFloat(split, 30, PlayerConstants.ASPECT_RATIO_DEFAULT)
            isGlobalClockEnabled = Helpers.parseBoolean(split, 31, true)
            isTimeCorrectionEnabled = Helpers.parseBoolean(split, 32, true)
            isGlobalEndingTimeEnabled = Helpers.parseBoolean(split, 33, true)
            isEndingTimeEnabled = Helpers.parseBoolean(split, 34, false)
            isDoubleRefreshRateEnabled = Helpers.parseBoolean(split, 35, true)
            isSeekConfirmPlayEnabled = Helpers.parseBoolean(split, 36, false)
            seekIncrementMs = Helpers.parseInt(split, 37, 10_000)
            subtitleScale = Helpers.parseFloat(split, 39, 1.0f)
            playerVolume = Helpers.parseFloat(split, 40, 1.0f)
            isTooltipsEnabled = Helpers.parseBoolean(split, 41, false)
            subtitlePosition = Helpers.parseFloat(split, 42, 0.1f)
            isNumberKeySeekEnabled = Helpers.parseBoolean(split, 43, false)
            isSkip24RateEnabled = Helpers.parseBoolean(split, 44, false)
            afrPauseMs = Helpers.parseInt(split, 45, 0)
            isLiveChatEnabled = Helpers.parseBoolean(split, 46, false)
            lastSubtitleFormats = ArrayList()
            for (format in Helpers.parseList(split, 47) { value -> ExoFormatItem.from(value) }) {
                lastSubtitleFormats.add(format)
            }
            lastSpeed = Helpers.parseFloat(split, 48, 1.0f)
            playbackMode = Helpers.parseInt(split, 51, PlayerConstants.PLAYBACK_MODE_ALL)
            audioLanguage = Helpers.parseStr(split, 52, "")
            subtitleLanguage = Helpers.parseStr(split, 53, Locale.getDefault().language.lowercase(Locale.getDefault()))
            enabledSubtitlesPerChannel = ArrayList()
            for (channelId in Helpers.parseStrList(split, 54)) {
                enabledSubtitlesPerChannel.add(channelId)
            }
            isSubtitlesPerChannelEnabled = Helpers.parseBoolean(split, 55, true)
            isSpeedPerChannelEnabled = Helpers.parseBoolean(split, 56, true)
            val speeds = Helpers.parseArray(split, 57)
            pitch = Helpers.parseFloat(split, 58, 1.0f)
            isSkipShortsEnabled = Helpers.parseBoolean(split, 59, false)
            lastAudioLanguageList = ArrayList()
            for (language in Helpers.parseStrList(split, 60)) {
                lastAudioLanguageList.add(language)
            }
            isAudioDelayEnabled = Helpers.parseBoolean(split, 62, false)
            isSoundOff = Helpers.parseBoolean(split, 63, isLegacySoundOff)
            isVideoOff = Helpers.parseBoolean(split, 64, isLegacyVideoOff)
            seekUiHideTimeoutMs = Helpers.parseInt(split, 65, SEEK_UI_HIDE_SAME_AS_CONTROLS)
            minVideoHeight = Helpers.parseInt(
                split,
                66,
                if (split == null || split.isEmpty()) MIN_VIDEO_HEIGHT_DEFAULT else MIN_VIDEO_HEIGHT_SAVED_BEFORE
            )
            val keepMode = Helpers.splitData(prefs.getProfileData(AFR_KEEP_MODE_DATA))
            isAfrKeepModeEnabled = Helpers.parseBoolean(keepMode, 0, false)
            afrKeepModeMinRate = Helpers.parseInt(keepMode, 1, 0)
            val skipRates = Helpers.splitData(prefs.getProfileData(AFR_SKIP_RATES_DATA))
            skippedAfrFrameRates.clear()
            skippedAfrFrameRates.addAll(Helpers.parseIntList(skipRates, 0))
            skippedAfrRefreshRates.clear()
            skippedAfrRefreshRates.addAll(Helpers.parseIntList(skipRates, 1))

            if (speeds != null) {
                for (speedSpec in speeds) {
                    val item = SpeedItem.fromString(speedSpec)
                    speedsByChannel[item.channelId] = item
                }
            }

            if (!isAllSpeedEnabled) {
                currentSpeed = 1.0f
            }

            if (subtitleStyleIndex >= subtitleStyles.size) {
                subtitleStyleIndex = yellowOnSemiBgSubIdx
            }
        } finally {
            isRestoring = false
        }
    }

    fun persistNow() {
        pendingStateSave.post()
    }

    private fun persistUnlessRestoring() {
        if (!isRestoring) {
            persistState()
        }
    }

    private fun persistState() {
        onDataChange()
        pendingStateSave.post()
    }

    private fun persistStateInt() {
        prefs.setProfileData(
            VIDEO_PLAYER_DATA,
            Helpers.mergeData(
                okButtonBehavior, uiHideTimeoutSec, null,
                seekPreviewMode, isSeekConfirmPauseEnabled, isClockEnabled, isRemainingTimeEnabled, backgroundMode, null,
                savedVideoFormat, savedAudioFormat, subtitleFormat, videoBufferType, subtitleStyleIndex, resizeMode, currentSpeed,
                isAfrEnabled, isAfrFpsCorrectionEnabled, isAfrResSwitchEnabled, null, audioDelayMs, isAllSpeedEnabled, null, null,
                isLegacyCodecsForced, null, null, null, isQualityInfoEnabled, isSpeedPerVideoEnabled, aspectRatio,
                isGlobalClockEnabled, isTimeCorrectionEnabled, isGlobalEndingTimeEnabled, isEndingTimeEnabled, isDoubleRefreshRateEnabled,
                isSeekConfirmPlayEnabled, seekIncrementMs, null, subtitleScale, playerVolume, isTooltipsEnabled, subtitlePosition,
                isNumberKeySeekEnabled, isSkip24RateEnabled, afrPauseMs, isLiveChatEnabled, lastSubtitleFormats, lastSpeed, null,
                null, playbackMode, audioLanguage, subtitleLanguage, enabledSubtitlesPerChannel, isSubtitlesPerChannelEnabled,
                isSpeedPerChannelEnabled, Helpers.mergeArray(*speedsByChannel.values.toTypedArray()), pitch, isSkipShortsEnabled, lastAudioLanguageList,
                null, isAudioDelayEnabled, isSoundOff, isVideoOff, seekUiHideTimeoutMs, minVideoHeight
            )
        )
    }

    override fun onProfileChanged() {
        pendingStateSave.cancel()
        speedsByChannel.clear()
        restoreState()
        clearKeptModeIfOff()
    }

    private fun clearKeptModeIfOff() {
        Utils.post {
            val modeSyncManager = ModeSyncManager.instance()

            if (!isAfrEnabled || !isAfrKeepModeEnabled) {
                modeSyncManager.clearKeptMode()
            } else {
                modeSyncManager.clearKeptModeIfNotKept(afrKeepModeMinRate, skippedAfrRefreshRates)
            }
        }
    }

    override fun persistPendingData() {
        pendingStateSave.flush()
    }

    override fun onProfileDataSynced(keys: Set<String>) {
        if (keys.contains(VIDEO_PLAYER_DATA)) {
            pendingStateSave.cancel()
            restoreState()
            onDataChange()
        }
    }

    private fun subtitlesOffPrefs(): SharedPreferences = prefs.context!!.getSharedPreferences(SUBTITLES_OFF_PREFS, Context.MODE_PRIVATE)

    companion object {
        const val VIDEO_PLAYER_DATA = "video_player_data"
        const val AFR_KEEP_MODE_DATA = "afr_keep_mode_data"
        const val AFR_SKIP_RATES_DATA = "afr_skip_rates_data"
        private const val SUBTITLES_OFF_PREFS = "subtitles_off_videos"
        const val SUBTITLES_OFF_KEEP_MS = 24 * 60 * 60 * 1_000L
        const val MAX_SUBTITLES_OFF_VIDEOS = 50
        private val VIDEO_QHD_VP9_60: FormatItem? = ExoFormatItem.fromVideoSpec("2560,1440,60,vp9", false)
        private val VIDEO_HD_VP9_60: FormatItem? = ExoFormatItem.fromVideoSpec("1280,720,60,vp9", false)
        private val VIDEO_HD_AVC_60: FormatItem? = ExoFormatItem.fromVideoSpec("1280,720,60,avc", false)
        const val OK_ONLY_UI = 0
        const val OK_UI_AND_PAUSE = 1
        const val OK_ONLY_PAUSE = 2
        const val OK_TOGGLE_SPEED = 3
        const val AUTO_HIDE_NEVER = 0
        const val SEEK_UI_HIDE_SAME_AS_CONTROLS = -1
        const val SEEK_UI_HIDE_STEP_MS = 250
        const val SEEK_UI_HIDE_MAX_MS = 3_000
        const val MIN_VIDEO_HEIGHT_DEFAULT = 360
        private const val MIN_VIDEO_HEIGHT_SAVED_BEFORE = 720

        val MIN_VIDEO_HEIGHTS = intArrayOf(360, 480, 720, 1080, 1440, 2160)
        const val SEEK_PREVIEW_NONE = 0
        const val SEEK_PREVIEW_SINGLE = 1
        const val SEEK_PREVIEW_CAROUSEL_SLOW = 2
        const val SEEK_PREVIEW_CAROUSEL_FAST = 3
        const val AFR_PAUSE_AUTO = -1

        private fun setListed(list: MutableList<Int>, value: Int, listed: Boolean) {
            list.remove(value)

            if (listed) {
                list.add(value)
            }
        }

        private fun removeExpiredSubtitlesOff(offUntil: MutableMap<String, Long>, nowMs: Long, editor: SharedPreferences.Editor) {
            val entries = offUntil.entries.iterator()

            while (entries.hasNext()) {
                val entry = entries.next()

                if (entry.value <= nowMs) {
                    editor.remove(entry.key)
                    entries.remove()
                }
            }
        }
    }
}
