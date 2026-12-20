package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.os.Build.VERSION
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import androidx.media3.ui.CaptionStyleCompat
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.manager.PlayerConstants
import com.campsite1191.cove.smartyoutubetv2.common.autoframerate.ModeSyncManager
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other.SubtitleManager.SubtitleStyle
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.ExoFormatItem
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.FormatItem
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.track.MediaTrack
import com.campsite1191.cove.smartyoutubetv2.common.prefs.AppPrefs.ProfileChangeListener
import com.campsite1191.cove.smartyoutubetv2.common.prefs.common.DataChangeBase
import com.campsite1191.cove.smartyoutubetv2.common.prefs.common.PendingSave
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils
import java.util.Collections
import java.util.Locale

class PlayerData private constructor(context: Context) : DataChangeBase(), PlayerConstants, ProfileChangeListener {
    private val prefs: AppPrefs = AppPrefs.instance(context)
    private var mOKButtonBehavior = 0
    private var mUiHideTimeoutSec = 0
    private var mSeekUiHideTimeoutMs = 0
    private var mMinVideoHeight = 0
    private var mIsSeekConfirmPauseEnabled = false
    private var mIsClockEnabled = false
    private var mIsGlobalClockEnabled = false
    private var mIsRemainingTimeEnabled = false
    private var mBackgroundMode = 0
    private var mVideoFormat: FormatItem? = null
    private var mTempVideoFormat: FormatItem? = null
    private var mIsVideoOff = false

    @Nullable
    private var mSubtitlesOffUntil: MutableMap<String, Long>? = null
    private var mAudioFormat: FormatItem? = null
    private var mTempAudioFormat: FormatItem? = null
    private var mIsSoundOff = false
    private var mSubtitleFormat: FormatItem? = null
    private var mVideoBufferType = 0
    private val mSubtitleStyles: MutableList<SubtitleStyle> = ArrayList()
    private var mSubtitleStyleIndex = 0
    private var mResizeMode = 0
    private var mAspectRatio = 0f
    private var mSeekPreviewMode = 0
    private var mSpeed = 0f
    private var mLastSpeed = 0f
    private var mIsAfrEnabled = false
    private var mIsAfrFpsCorrectionEnabled = false
    private var mIsAfrResSwitchEnabled = false
    private var mAfrPauseMs = 0
    private var mAudioDelayMs = 0
    private var mAudioLanguage: String? = null
    private var mSubtitleLanguage: String? = null
    private var mIsAllSpeedEnabled = false
    private var mPlaybackMode = 0
    private var mIsQualityInfoEnabled = false
    private var mIsSpeedPerVideoEnabled = false
    private var mIsTimeCorrectionEnabled = false
    private var mIsGlobalEndingTimeEnabled = false
    private var mIsEndingTimeEnabled = false
    private var mIsDoubleRefreshRateEnabled = false
    private var mIsSeekConfirmPlayEnabled = false
    private var mSeekIncrementMs = 0
    private var mSubtitleScale = 0f
    private var mPlayerVolume = 0f
    private var mIsTooltipsEnabled = false
    private var mSubtitlePosition = 0f
    private var mIsNumberKeySeekEnabled = false
    private var mIsSkip24RateEnabled = false
    private var mIsSkipShortsEnabled = false
    private var mIsAfrKeepModeEnabled = false
    private var mAfrKeepModeMinRate = 0
    private val mAfrSkipFrameRates: MutableList<Int> = ArrayList()
    private val mAfrSkipRefreshRates: MutableList<Int> = ArrayList()
    private var mIsLiveChatEnabled = false
    private var mLastSubtitleFormats: MutableList<FormatItem> = ArrayList()
    private var mEnabledSubtitlesPerChannel: MutableList<String?> = ArrayList()
    private var mIsSubtitlesPerChannelEnabled = false
    private var mIsSpeedPerChannelEnabled = false
    private val mSpeeds: MutableMap<String?, SpeedItem> = HashMap()
    private var mPitch = 0f
    private var mAfrSwitchTimeMs: Long = 0
    private var mLastAudioLanguages: MutableList<String?> = ArrayList()
    private val mPersistStateInt = PendingSave { persistStateInt() }
    private var mIsLegacyCodecsForced = false
    private var mIsAudioDelayEnabled = false

    private class SpeedItem(@JvmField var channelId: String?, @JvmField var speed: Float) {
        @NonNull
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

    fun getOKButtonBehavior(): Int = mOKButtonBehavior

    fun setOKButtonBehavior(option: Int) {
        mOKButtonBehavior = option
        persistState()
    }

    val uiHideTimeoutSec: Int get() = mUiHideTimeoutSec

    fun setUiHideTimeoutSec(timeoutSec: Int) {
        mUiHideTimeoutSec = timeoutSec
        persistState()
    }

    val seekUiHideTimeoutMs: Int get() = mSeekUiHideTimeoutMs

    fun setSeekUiHideTimeoutMs(timeoutMs: Int) {
        mSeekUiHideTimeoutMs = timeoutMs
        persistState()
    }

    val minVideoHeight: Int get() = mMinVideoHeight

    fun setMinVideoHeight(height: Int) {
        mMinVideoHeight = height
        persistState()
    }

    val seekPreviewMode: Int get() = mSeekPreviewMode

    fun setSeekPreviewMode(mode: Int) {
        mSeekPreviewMode = mode
        persistState()
    }

    val isSeekConfirmPauseEnabled: Boolean get() = mIsSeekConfirmPauseEnabled

    fun setSeekConfirmPauseEnabled(enable: Boolean) {
        mIsSeekConfirmPauseEnabled = enable
        persistState()
    }

    val isSeekConfirmPlayEnabled: Boolean get() = mIsSeekConfirmPlayEnabled

    fun setSeekConfirmPlayEnabled(enable: Boolean) {
        mIsSeekConfirmPlayEnabled = enable
        persistState()
    }

    fun isClockEnabled(): Boolean = mIsClockEnabled

    fun setClockEnabled(enable: Boolean) {
        mIsClockEnabled = enable
        persistState()
    }

    fun isGlobalClockEnabled(): Boolean = mIsGlobalClockEnabled

    fun setGlobalClockEnabled(enable: Boolean) {
        mIsGlobalClockEnabled = enable
        persistState()
    }

    fun isGlobalEndingTimeEnabled(): Boolean = mIsGlobalEndingTimeEnabled

    fun setGlobalEndingTimeEnabled(enable: Boolean) {
        mIsGlobalEndingTimeEnabled = enable
        persistState()
    }

    val isRemainingTimeEnabled: Boolean get() = mIsRemainingTimeEnabled

    fun setRemainingTimeEnabled(enable: Boolean) {
        mIsRemainingTimeEnabled = enable
        persistState()
    }

    val isEndingTimeEnabled: Boolean get() = mIsEndingTimeEnabled

    fun setEndingTimeEnabled(enable: Boolean) {
        mIsEndingTimeEnabled = enable
        persistState()
    }

    fun isQualityInfoEnabled(): Boolean = mIsQualityInfoEnabled

    fun setQualityInfoEnabled(enable: Boolean) {
        mIsQualityInfoEnabled = enable
        persistState()
    }

    fun setBackgroundMode(type: Int) {
        mBackgroundMode = type
        persistState()
    }

    fun getBackgroundMode(): Int = mBackgroundMode

    fun setPlaybackMode(mode: Int) {
        mPlaybackMode = mode
        persistState()
    }

    val playbackMode: Int get() = mPlaybackMode

    val isAllSpeedEnabled: Boolean get() = mIsAllSpeedEnabled

    fun setAllSpeedEnabled(enable: Boolean) {
        mIsAllSpeedEnabled = enable
        mIsSpeedPerVideoEnabled = false
        mIsSpeedPerChannelEnabled = false
        persistState()
    }

    val isSpeedPerVideoEnabled: Boolean get() = mIsSpeedPerVideoEnabled

    fun setSpeedPerVideoEnabled(enable: Boolean) {
        mIsSpeedPerVideoEnabled = enable
        mIsAllSpeedEnabled = false
        mIsSpeedPerChannelEnabled = false
        persistState()
    }

    val isLegacyCodecsForced: Boolean get() = mIsLegacyCodecsForced

    fun setLegacyCodecsForced(forced: Boolean) {
        mIsLegacyCodecsForced = forced
        persistState()
    }

    val isAfrEnabled: Boolean get() = mIsAfrEnabled

    fun setAfrEnabled(enabled: Boolean) {
        mIsAfrEnabled = enabled
        persistState()
    }

    val isAfrFpsCorrectionEnabled: Boolean get() = mIsAfrFpsCorrectionEnabled

    fun setAfrFpsCorrectionEnabled(enabled: Boolean) {
        mIsAfrFpsCorrectionEnabled = enabled
        persistState()
    }

    val isAfrResSwitchEnabled: Boolean get() = mIsAfrResSwitchEnabled

    fun setAfrResSwitchEnabled(enabled: Boolean) {
        mIsAfrResSwitchEnabled = enabled
        persistState()
    }

    val afrPauseMs: Int get() = mAfrPauseMs

    fun setAfrPauseMs(pauseSec: Int) {
        mAfrPauseMs = pauseSec
        persistState()
    }

    val isDoubleRefreshRateEnabled: Boolean get() = mIsDoubleRefreshRateEnabled

    fun setDoubleRefreshRateEnabled(enabled: Boolean) {
        mIsDoubleRefreshRateEnabled = enabled
        persistState()
    }

    val isTooltipsEnabled: Boolean get() = mIsTooltipsEnabled

    fun setTooltipsEnabled(enable: Boolean) {
        mIsTooltipsEnabled = enable
        persistState()
    }

    val isNumberKeySeekEnabled: Boolean get() = mIsNumberKeySeekEnabled

    fun setNumberKeySeekEnabled(enable: Boolean) {
        mIsNumberKeySeekEnabled = enable
        persistState()
    }

    fun getFormat(type: Int): FormatItem? {
        val format = when (type) {
            FormatItem.TYPE_VIDEO -> if (mIsVideoOff) FormatItem.NO_VIDEO else mVideoFormat
            FormatItem.TYPE_AUDIO -> if (mIsSoundOff) FormatItem.NO_AUDIO else mAudioFormat
            FormatItem.TYPE_SUBTITLE -> mSubtitleFormat
            else -> null
        }

        val track = FormatItem.toMediaTrack(format)
        if (track != null) {
            track.isSaved = true
        }

        return FormatItem.checkFormat(format, type)
    }

    fun setFormat(format: FormatItem?) {
        if (format == null) {
            return
        }

        if (format.type == FormatItem.TYPE_VIDEO) {
            if (format.isDefault) {
                mIsVideoOff = true
            } else {
                mVideoFormat = format
                mIsVideoOff = false
            }
            mTempVideoFormat = null
        } else if (format.type == FormatItem.TYPE_AUDIO) {
            mAudioFormat = format
            mTempAudioFormat = null
        } else if (format.type == FormatItem.TYPE_SUBTITLE) {
            setLastSubtitleFormat(format)
            mSubtitleFormat = format
        }

        persistState()
    }

    fun setSubtitlesOffFor(@Nullable videoId: String?) {
        if (videoId == null) {
            return
        }

        val offUntil = getSubtitlesOffUntil()
        val nowMs = System.currentTimeMillis()
        val editor = getSubtitlesOffPrefs().edit()
        removeExpiredSubtitlesOff(offUntil, nowMs, editor)
        offUntil[videoId] = nowMs + SUBTITLES_OFF_KEEP_MS
        editor.putLong(videoId, nowMs + SUBTITLES_OFF_KEEP_MS)

        while (offUntil.size > MAX_SUBTITLES_OFF_VIDEOS) {
            var first: String? = null

            for ((key, value) in offUntil) {
                if (first == null || value < offUntil.getValue(first)) {
                    first = key
                }
            }

            first?.let { offUntil.remove(it) }
            editor.remove(first)
        }

        editor.apply()
    }

    fun isSubtitlesOffFor(@Nullable videoId: String?): Boolean {
        if (videoId == null) {
            return false
        }

        val offUntil = getSubtitlesOffUntil()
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

    fun clearSubtitlesOffFor(@Nullable videoId: String?) {
        if (videoId == null || getSubtitlesOffUntil().remove(videoId) == null) {
            return
        }

        getSubtitlesOffPrefs().edit().remove(videoId).apply()
    }

    private fun getSubtitlesOffUntil(): MutableMap<String, Long> {
        var offUntil = mSubtitlesOffUntil

        if (offUntil == null) {
            offUntil = HashMap()
            val prefs = getSubtitlesOffPrefs()
            val editor = prefs.edit()

            for ((key, value) in prefs.all) {
                if (value is Long) {
                    offUntil[key] = value
                } else {
                    editor.remove(key)
                }
            }

            removeExpiredSubtitlesOff(offUntil, System.currentTimeMillis(), editor)
            editor.apply()
            mSubtitlesOffUntil = offUntil
        }

        return offUntil
    }

    fun setTempVideoFormat(format: FormatItem?) {
        mTempVideoFormat = format
    }

    val tempVideoFormat: FormatItem? get() = mTempVideoFormat

    fun getSavedVideoFormat(): FormatItem? = mVideoFormat

    val isVideoOff: Boolean get() = mIsVideoOff

    fun setVideoOff(videoOff: Boolean) {
        mIsVideoOff = videoOff
        persistState()
    }

    fun setTempAudioFormat(format: FormatItem?) {
        mTempAudioFormat = format
    }

    val tempAudioFormat: FormatItem? get() = mTempAudioFormat

    fun getSavedAudioFormat(): FormatItem? = mAudioFormat

    val isSoundOff: Boolean get() = mIsSoundOff

    fun setSoundOff(soundOff: Boolean) {
        mIsSoundOff = soundOff
        persistState()
    }

    val lastSubtitleFormat: FormatItem get() = if (mLastSubtitleFormats.isNotEmpty()) mLastSubtitleFormats[0] else FormatItem.SUBTITLE_NONE

    val lastSubtitleFormats: List<FormatItem> get() = mLastSubtitleFormats

    private fun setLastSubtitleFormat(format: FormatItem?) {
        val current = mSubtitleFormat

        if (format != null && !format.isDefault) {
            mLastSubtitleFormats.remove(format)
            mLastSubtitleFormats.add(0, format)
        } else if (current != null && !current.isDefault) {
            mLastSubtitleFormats.remove(current)
            mLastSubtitleFormats.add(0, current)
        }
    }

    fun enableSubtitlesPerChannel(channelId: String?) {
        mEnabledSubtitlesPerChannel.add(channelId)
        persistState()
    }

    fun disableSubtitlesPerChannel(channelId: String?) {
        mEnabledSubtitlesPerChannel.remove(channelId)
        persistState()
    }

    fun isSubtitlesPerChannelEnabled(channelId: String?): Boolean {
        if (channelId == null) {
            return false
        }

        return mEnabledSubtitlesPerChannel.contains(channelId)
    }

    val isSubtitlesPerChannelEnabled: Boolean get() = mIsSubtitlesPerChannelEnabled

    fun setSubtitlesPerChannelEnabled(enable: Boolean) {
        mIsSubtitlesPerChannelEnabled = enable
        persistState()
    }

    fun setVideoBufferType(type: Int) {
        mVideoBufferType = type
        persistState()
    }

    val videoBufferType: Int get() = mVideoBufferType

    fun getSubtitleStyles(): List<SubtitleStyle> = mSubtitleStyles

    val subtitleStyle: SubtitleStyle get() = mSubtitleStyles[mSubtitleStyleIndex]

    fun setSubtitleStyle(subtitleStyle: SubtitleStyle) {
        mSubtitleStyleIndex = mSubtitleStyles.indexOf(subtitleStyle)
        persistState()
    }

    val subtitleScale: Float get() = mSubtitleScale

    fun setSubtitleScale(scale: Float) {
        mSubtitleScale = scale
        persistState()
    }

    val subtitlePosition: Float get() = mSubtitlePosition

    fun setSubtitlePosition(position: Float) {
        mSubtitlePosition = position
        persistState()
    }

    val playerVolume: Float get() = mPlayerVolume

    fun setPlayerVolume(scale: Float) {
        mPlayerVolume = scale
        persistState()
    }

    val resizeMode: Int get() = mResizeMode

    fun setResizeMode(mode: Int) {
        mResizeMode = mode
        persistState()
    }

    val aspectRatio: Float get() = mAspectRatio

    fun setAspectRatio(ratio: Float) {
        mAspectRatio = ratio
        persistState()
    }

    val speed: Float get() = getSpeed(null)

    fun setSpeed(speed: Float) {
        setSpeed(null, speed)
    }

    fun getSpeed(channelId: String?): Float {
        var speedItem: SpeedItem? = null

        if (isSpeedPerChannelEnabled() && channelId != null) {
            speedItem = mSpeeds[channelId]
            mSpeed = 1.0f
        }

        if (speedItem != null) {
            mSpeed = speedItem.speed
        }

        return mSpeed
    }

    fun setSpeed(channelId: String?, speed: Float) {
        if (mSpeed == speed && channelId == null) {
            return
        }

        if (isSpeedPerChannelEnabled() && channelId != null) {
            if (Helpers.floatEquals(speed, 1.0f)) {
                mSpeeds.remove(channelId)
            } else {
                mSpeeds[channelId] = SpeedItem(channelId, speed)
            }
        }
        setLastSpeed(speed)
        mSpeed = speed
        persistState()
    }

    fun getLastSpeed(): Float = mLastSpeed

    fun setLastSpeed(speed: Float) {
        if (speed > 0 && !Helpers.floatEquals(speed, 1.0f)) {
            mLastSpeed = speed
        } else if (mSpeed > 0 && !Helpers.floatEquals(mSpeed, 1.0f)) {
            mLastSpeed = mSpeed
        }
    }

    fun isSpeedPerChannelEnabled(): Boolean = mIsSpeedPerChannelEnabled

    fun setSpeedPerChannelEnabled(enable: Boolean) {
        mIsSpeedPerChannelEnabled = enable
        mIsSpeedPerVideoEnabled = false
        mIsAllSpeedEnabled = false
        persistState()
    }

    val isAudioDelayEnabled: Boolean get() = mIsAudioDelayEnabled

    fun setAudioDelayEnabled(enabled: Boolean) {
        mIsAudioDelayEnabled = enabled
        persistState()
    }

    val audioDelayMs: Int get() = mAudioDelayMs

    fun setAudioDelayMs(delayMs: Int) {
        mAudioDelayMs = delayMs
        persistState()
    }

    fun getPitch(): Float = mPitch

    fun setPitch(pitch: Float) {
        mPitch = pitch
        persistState()
    }

    val audioLanguage: String? get() = mAudioLanguage

    fun setAudioLanguage(language: String?) {
        mAudioLanguage = language
        setLastAudioLanguage(language)
        persistState()
    }

    @Suppress("UNCHECKED_CAST")
    fun getLastAudioLanguages(): List<String> = mLastAudioLanguages as List<String>

    private fun setLastAudioLanguage(language: String?) {
        mLastAudioLanguages.remove(language)
        mLastAudioLanguages.add(0, language)
    }

    fun getSubtitleLanguage(): String? = mSubtitleLanguage

    fun setSubtitleLanguage(language: String?) {
        mSubtitleLanguage = language
        persistState()
    }

    fun isTimeCorrectionEnabled(): Boolean = mIsTimeCorrectionEnabled

    fun setTimeCorrectionEnabled(enable: Boolean) {
        mIsTimeCorrectionEnabled = enable
        persistState()
    }

    val isSkip24RateEnabled: Boolean get() = mIsSkip24RateEnabled

    fun setSkip24RateEnabled(enable: Boolean) {
        mIsSkip24RateEnabled = enable
        persistState()
    }

    val isAfrKeepModeEnabled: Boolean get() = mIsAfrKeepModeEnabled

    fun setAfrKeepModeEnabled(enable: Boolean) {
        mIsAfrKeepModeEnabled = enable
        persistKeepMode()
    }

    val afrKeepModeMinRate: Int get() = mAfrKeepModeMinRate

    fun setAfrKeepModeMinRate(minRateHz: Int) {
        mAfrKeepModeMinRate = minRateHz.coerceAtLeast(0)
        persistKeepMode()
    }

    private fun persistKeepMode() {
        prefs.setProfileData(AFR_KEEP_MODE_DATA, Helpers.mergeData(mIsAfrKeepModeEnabled, mAfrKeepModeMinRate))
    }

    val afrSkipFrameRates: List<Int> get() = Collections.unmodifiableList(mAfrSkipFrameRates)

    fun setAfrSkipFrameRate(rateMilli: Int, skip: Boolean) {
        setListed(mAfrSkipFrameRates, rateMilli, skip)
        persistSkipRates()
    }

    val afrSkipRefreshRates: List<Int> get() = Collections.unmodifiableList(mAfrSkipRefreshRates)

    fun setAfrSkipRefreshRate(rateMilli: Int, skip: Boolean) {
        setListed(mAfrSkipRefreshRates, rateMilli, skip)
        persistSkipRates()
    }

    private fun persistSkipRates() {
        prefs.setProfileData(
            AFR_SKIP_RATES_DATA, Helpers.mergeData(
                Helpers.mergeList(mAfrSkipFrameRates),
                Helpers.mergeList(mAfrSkipRefreshRates)
            )
        )
    }

    val isSkipShortsEnabled: Boolean get() = mIsSkipShortsEnabled

    fun setSkipShortsEnabled(enable: Boolean) {
        mIsSkipShortsEnabled = enable
        persistState()
    }

    val isLiveChatEnabled: Boolean get() = mIsLiveChatEnabled

    fun setLiveChatEnabled(enable: Boolean) {
        mIsLiveChatEnabled = enable
        persistState()
    }

    fun getDefaultSubtitleFormat(): FormatItem = FormatItem.SUBTITLE_NONE

    val seekIncrementMs: Int get() = mSeekIncrementMs

    fun setSeekIncrementMs(seekIncrementMs: Int) {
        mSeekIncrementMs = seekIncrementMs
        persistState()
    }

    fun setAfrSwitchTimeMs(timeMillis: Long) {
        mAfrSwitchTimeMs = timeMillis
    }

    fun getAfrSwitchTimeMs(): Long = mAfrSwitchTimeMs

    private fun initSubtitleStyles() {
        mSubtitleStyles.add(
            SubtitleStyle(R.string.subtitle_white_transparent, R.color.light_grey, R.color.transparent, CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW)
        )
        mSubtitleStyles.add(
            SubtitleStyle(R.string.subtitle_white_semi_transparent, R.color.light_grey, R.color.semi_transparent, CaptionStyleCompat.EDGE_TYPE_OUTLINE)
        )
        mSubtitleStyles.add(
            SubtitleStyle(R.string.subtitle_white_black, R.color.light_grey, R.color.black, CaptionStyleCompat.EDGE_TYPE_OUTLINE)
        )
        mSubtitleStyles.add(
            SubtitleStyle(R.string.subtitle_yellow_transparent, R.color.yellow, R.color.transparent, CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW)
        )
        mSubtitleStyles.add(
            SubtitleStyle(R.string.subtitle_yellow_semi_transparent, R.color.yellow, R.color.semi_transparent, CaptionStyleCompat.EDGE_TYPE_OUTLINE)
        )
        mSubtitleStyles.add(
            SubtitleStyle(R.string.subtitle_yellow_black, R.color.yellow, R.color.black, CaptionStyleCompat.EDGE_TYPE_OUTLINE)
        )

        if (VERSION.SDK_INT >= 19) {
            mSubtitleStyles.add(SubtitleStyle(R.string.subtitle_system))
        }
    }

    private fun restoreState() {
        val data = prefs.getProfileData(VIDEO_PLAYER_DATA)

        val split = Helpers.splitData(data)

        val yellowOnSemiBgSubIdx = 4
        mOKButtonBehavior = Helpers.parseInt(split, 0, OK_UI_AND_PAUSE)
        mUiHideTimeoutSec = Helpers.parseInt(split, 1, 5)
        mSeekPreviewMode = Helpers.parseInt(split, 3, SEEK_PREVIEW_CAROUSEL_FAST)
        mIsSeekConfirmPauseEnabled = Helpers.parseBoolean(split, 4, false)
        mIsClockEnabled = Helpers.parseBoolean(split, 5, true)
        mIsRemainingTimeEnabled = Helpers.parseBoolean(split, 6, true)
        mBackgroundMode = Helpers.parseInt(split, 7, PlayerConstants.BACKGROUND_MODE_DEFAULT)
        val savedVideoFormat = ExoFormatItem.from(Helpers.parseStr(split, 9))
        val isLegacyVideoOff = savedVideoFormat != null && savedVideoFormat.isDefault
        mVideoFormat = FormatItem.NO_VIDEO
        val savedAudioFormat = ExoFormatItem.from(Helpers.parseStr(split, 10))
        val isLegacySoundOff = savedAudioFormat != null && savedAudioFormat.isDefault
        mAudioFormat = FormatItem.NO_AUDIO
        mSubtitleFormat = Helpers.firstNonNull(ExoFormatItem.from(Helpers.parseStr(split, 11)), getDefaultSubtitleFormat())
        mVideoBufferType = Helpers.parseInt(split, 12, PlayerConstants.BUFFER_MEDIUM)
        mSubtitleStyleIndex = Helpers.parseInt(split, 13, 0)
        mResizeMode = Helpers.parseInt(split, 14, PlayerConstants.RESIZE_MODE_DEFAULT)
        mSpeed = Helpers.parseFloat(split, 15, 1.0f)
        mIsAfrEnabled = Helpers.parseBoolean(split, 16, false)
        mIsAfrFpsCorrectionEnabled = Helpers.parseBoolean(split, 17, true)
        mIsAfrResSwitchEnabled = Helpers.parseBoolean(split, 18, false)
        mAudioDelayMs = Helpers.parseInt(split, 20, 0)
        mIsAllSpeedEnabled = Helpers.parseBoolean(split, 21, false)
        mIsLegacyCodecsForced = Helpers.parseBoolean(split, 24, false)
        mIsQualityInfoEnabled = Helpers.parseBoolean(split, 28, true)
        mIsSpeedPerVideoEnabled = Helpers.parseBoolean(split, 29, false)
        mAspectRatio = Helpers.parseFloat(split, 30, PlayerConstants.ASPECT_RATIO_DEFAULT)
        mIsGlobalClockEnabled = Helpers.parseBoolean(split, 31, true)
        mIsTimeCorrectionEnabled = Helpers.parseBoolean(split, 32, true)
        mIsGlobalEndingTimeEnabled = Helpers.parseBoolean(split, 33, true)
        mIsEndingTimeEnabled = Helpers.parseBoolean(split, 34, false)
        mIsDoubleRefreshRateEnabled = Helpers.parseBoolean(split, 35, true)
        mIsSeekConfirmPlayEnabled = Helpers.parseBoolean(split, 36, false)
        mSeekIncrementMs = Helpers.parseInt(split, 37, 10_000)
        mSubtitleScale = Helpers.parseFloat(split, 39, 1.0f)
        mPlayerVolume = Helpers.parseFloat(split, 40, 1.0f)
        mIsTooltipsEnabled = Helpers.parseBoolean(split, 41, false)
        mSubtitlePosition = Helpers.parseFloat(split, 42, 0.1f)
        mIsNumberKeySeekEnabled = Helpers.parseBoolean(split, 43, false)
        mIsSkip24RateEnabled = Helpers.parseBoolean(split, 44, false)
        mAfrPauseMs = Helpers.parseInt(split, 45, 0)
        mIsLiveChatEnabled = Helpers.parseBoolean(split, 46, false)
        mLastSubtitleFormats = ArrayList()
        for (format in Helpers.parseList(split, 47) { value -> ExoFormatItem.from(value) }) {
            mLastSubtitleFormats.add(format)
        }
        mLastSpeed = Helpers.parseFloat(split, 48, 1.0f)
        mPlaybackMode = Helpers.parseInt(split, 51, PlayerConstants.PLAYBACK_MODE_ALL)
        mAudioLanguage = Helpers.parseStr(split, 52, "")
        mSubtitleLanguage = Helpers.parseStr(split, 53, Locale.getDefault().language.lowercase(Locale.getDefault()))
        mEnabledSubtitlesPerChannel = ArrayList()
        for (channelId in Helpers.parseStrList(split, 54)) {
            mEnabledSubtitlesPerChannel.add(channelId)
        }
        mIsSubtitlesPerChannelEnabled = Helpers.parseBoolean(split, 55, true)
        mIsSpeedPerChannelEnabled = Helpers.parseBoolean(split, 56, true)
        val speeds = Helpers.parseArray(split, 57)
        mPitch = Helpers.parseFloat(split, 58, 1.0f)
        mIsSkipShortsEnabled = Helpers.parseBoolean(split, 59, false)
        mLastAudioLanguages = ArrayList()
        for (language in Helpers.parseStrList(split, 60)) {
            mLastAudioLanguages.add(language)
        }
        mIsAudioDelayEnabled = Helpers.parseBoolean(split, 62, false)
        mIsSoundOff = Helpers.parseBoolean(split, 63, isLegacySoundOff)
        mIsVideoOff = Helpers.parseBoolean(split, 64, isLegacyVideoOff)
        mSeekUiHideTimeoutMs = Helpers.parseInt(split, 65, SEEK_UI_HIDE_SAME_AS_CONTROLS)
        mMinVideoHeight = Helpers.parseInt(
            split, 66,
            if (split == null || split.isEmpty()) MIN_VIDEO_HEIGHT_DEFAULT else MIN_VIDEO_HEIGHT_SAVED_BEFORE
        )
        val keepMode = Helpers.splitData(prefs.getProfileData(AFR_KEEP_MODE_DATA))
        mIsAfrKeepModeEnabled = Helpers.parseBoolean(keepMode, 0, false)
        mAfrKeepModeMinRate = Helpers.parseInt(keepMode, 1, 0)
        val skipRates = Helpers.splitData(prefs.getProfileData(AFR_SKIP_RATES_DATA))
        mAfrSkipFrameRates.clear()
        mAfrSkipFrameRates.addAll(Helpers.parseIntList(skipRates, 0))
        mAfrSkipRefreshRates.clear()
        mAfrSkipRefreshRates.addAll(Helpers.parseIntList(skipRates, 1))

        if (speeds != null) {
            for (speedSpec in speeds) {
                val item = SpeedItem.fromString(speedSpec)
                mSpeeds[item.channelId] = item
            }
        }

        if (!mIsAllSpeedEnabled) {
            mSpeed = 1.0f
        }

        if (mSubtitleStyleIndex >= mSubtitleStyles.size) {
            mSubtitleStyleIndex = yellowOnSemiBgSubIdx
        }
    }

    fun persistNow() {
        mPersistStateInt.post()
    }

    private fun persistState() {
        onDataChange()
        mPersistStateInt.post()
    }

    private fun persistStateInt() {
        prefs.setProfileData(
            VIDEO_PLAYER_DATA, Helpers.mergeData(
                mOKButtonBehavior, mUiHideTimeoutSec, null,
                mSeekPreviewMode, mIsSeekConfirmPauseEnabled, mIsClockEnabled, mIsRemainingTimeEnabled, mBackgroundMode, null,
                mVideoFormat, mAudioFormat, mSubtitleFormat, mVideoBufferType, mSubtitleStyleIndex, mResizeMode, mSpeed,
                mIsAfrEnabled, mIsAfrFpsCorrectionEnabled, mIsAfrResSwitchEnabled, null, mAudioDelayMs, mIsAllSpeedEnabled, null, null,
                mIsLegacyCodecsForced, null, null, null, mIsQualityInfoEnabled, mIsSpeedPerVideoEnabled, mAspectRatio,
                mIsGlobalClockEnabled, mIsTimeCorrectionEnabled, mIsGlobalEndingTimeEnabled, mIsEndingTimeEnabled, mIsDoubleRefreshRateEnabled,
                mIsSeekConfirmPlayEnabled, mSeekIncrementMs, null, mSubtitleScale, mPlayerVolume, mIsTooltipsEnabled, mSubtitlePosition,
                mIsNumberKeySeekEnabled, mIsSkip24RateEnabled, mAfrPauseMs, mIsLiveChatEnabled, mLastSubtitleFormats, mLastSpeed, null,
                null, mPlaybackMode, mAudioLanguage, mSubtitleLanguage, mEnabledSubtitlesPerChannel, mIsSubtitlesPerChannelEnabled,
                mIsSpeedPerChannelEnabled, Helpers.mergeArray(*mSpeeds.values.toTypedArray()), mPitch, mIsSkipShortsEnabled, mLastAudioLanguages,
                null, mIsAudioDelayEnabled, mIsSoundOff, mIsVideoOff, mSeekUiHideTimeoutMs, mMinVideoHeight
            )
        )
    }

    override fun onProfileChanged() {
        mPersistStateInt.cancel()
        mSpeeds.clear()
        restoreState()
        clearKeptModeIfOff()
    }

    private fun clearKeptModeIfOff() {
        Utils.post {
            val modeSyncManager = ModeSyncManager.instance()

            if (!mIsAfrEnabled || !mIsAfrKeepModeEnabled) {
                modeSyncManager.clearKeptMode()
            } else {
                modeSyncManager.clearKeptModeIfNotKept(mAfrKeepModeMinRate, mAfrSkipRefreshRates)
            }
        }
    }

    override fun persistPendingData() {
        mPersistStateInt.flush()
    }

    override fun onProfileDataSynced(keys: Set<String>) {
        if (keys.contains(VIDEO_PLAYER_DATA)) {
            mPersistStateInt.cancel()
            restoreState()
            onDataChange()
        }
    }

    private fun getSubtitlesOffPrefs(): SharedPreferences =
        prefs.context!!.getSharedPreferences(SUBTITLES_OFF_PREFS, Context.MODE_PRIVATE)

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

        @JvmField
        val MIN_VIDEO_HEIGHTS = intArrayOf(360, 480, 720, 1080, 1440, 2160)
        const val SEEK_PREVIEW_NONE = 0
        const val SEEK_PREVIEW_SINGLE = 1
        const val SEEK_PREVIEW_CAROUSEL_SLOW = 2
        const val SEEK_PREVIEW_CAROUSEL_FAST = 3
        const val AFR_PAUSE_AUTO = -1

        @SuppressLint("StaticFieldLeak")
        private var instance: PlayerData? = null

        @JvmStatic
        fun instance(context: Context?): PlayerData =
            instance ?: PlayerData(checkNotNull(context).applicationContext).also { instance = it }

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
