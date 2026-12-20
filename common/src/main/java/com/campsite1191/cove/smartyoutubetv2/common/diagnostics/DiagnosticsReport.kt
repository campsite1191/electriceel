package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.content.Context
import android.os.Build
import android.os.Build.VERSION

import androidx.annotation.VisibleForTesting

import com.campsite1191.cove.googlecommon.common.locale.LocaleManager
import com.campsite1191.cove.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.sharedutils.helpers.AppInfoHelpers
import com.campsite1191.cove.smartyoutubetv2.common.BuildConfig
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.manager.PlayerConstants
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other.TunnelingFallback
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.FormatItem
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.track.SubtitleTrack
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.VideoCategoryManager
import com.campsite1191.cove.smartyoutubetv2.common.prefs.DebuggingData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.MainUIData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.NetworkData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.PlayerData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.PlayerTweaksData
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils
import com.campsite1191.cove.youtubeapi.service.YouTubeServiceManager
import com.campsite1191.cove.youtubeapi.service.internal.MediaServiceData

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.regex.Pattern

/**
 * What Settings → Debugging → Submit data sends (schema 1, see openapi.yaml of ElectricEelDataRestAPI): the app's settings, the
 * device and the recorded player failures. No account names.
 */
object DiagnosticsReport {
    const val SCHEMA = 1

    private val BUILDER_NAME = Pattern.compile("\\beng\\.[^.\\s]+")

    /**
     * A video id where one may be: an id of the report's records, or the one after a lock wait's holder, e.g. "fetch 06cF1xPpRYY, 103 ms
     * in" or "next video's prefetch ..." (see FormatInfoWrapper#getLockHolder in MediaServiceCore), which may name a video none was
     * recorded for
     */
    private val VIDEO_ID = Pattern.compile("(?<![A-Za-z0-9_-])[A-Za-z0-9_-]{11}(?![A-Za-z0-9_-])")
    private val LOCK_HOLDER_ID = Pattern.compile("\\b(fetch|prefetch) [A-Za-z0-9_-]{11}(?![A-Za-z0-9_-])")
    private const val NO_VIDEO_ID = "<video>"

    /**
     * Not on the main thread (the device's decoders are listed)
     *
     * @param failures as read from the log (see PlayerFailureLog#readAll)
     * @param videoStarts as read from theirs (see VideoStartLog#readAll)
     */
    @JvmStatic
    fun build(context: Context, failures: List<JSONObject>, videoStarts: List<JSONObject>): JSONObject {
        val service = MediaServiceManager.instance()
        val accounts = service.getAccounts()

        return build(context, service.getSelectedAccount(), if (accounts != null) accounts.size else 0, failures, videoStarts,
            System.currentTimeMillis())
    }

    /**
     * With the YouTube Data API requests made with the user's own key, the ones that worked and the ones that didn't. Not on the main
     * thread.
     *
     * @param dataApiCalls as read from their log (see DataApiCallLog#readAll), oldest first
     */
    @JvmStatic
    fun build(context: Context, failures: List<JSONObject>, videoStarts: List<JSONObject>,
              dataApiCalls: List<JSONObject>): JSONObject {
        val result = build(context, failures, videoStarts)

        try {
            val callsJson = JSONArray()

            for (call in dataApiCalls) {
                callsJson.put(call)
            }

            result.put("dataApiCalls", callsJson)
        } catch (e: Exception) {
            // Sent without them
        }

        return result
    }

    @VisibleForTesting
    @JvmStatic
    internal fun build(context: Context, selectedAccount: Account?, signedInAccounts: Int, failures: List<JSONObject>,
                       videoStarts: List<JSONObject>, nowMs: Long): JSONObject {
        Scrubber.update(context)
        val debuggingData = DebuggingData.instance(context)
        val result = JSONObject()

        try {
            result.put("schema", SCHEMA)
            result.put("submittedAt", formatUtc(nowMs))
            result.put("previousSubmission", buildPreviousSubmission(debuggingData))

            val app = JSONObject()
            app.put("package", context.getPackageName())
            val versionName = AppInfoHelpers.getAppVersionName(context)
            // Required by the server
            app.put("versionName", if (versionName != null && !versionName.isEmpty()) versionName else "unknown")
            app.put("versionCode", AppInfoHelpers.getAppVersionCode(context))
            // There are no product flavors anymore: the single personal build is the beta one.
            app.put("flavor", "beta")
            app.put("buildType", BuildConfig.BUILD_TYPE)

            // A build of a checkout with changes has the version of the commit it's made from
            if (BuildConfig.GIT_COMMIT != null) {
                app.put("commit", BuildConfig.GIT_COMMIT)
                app.put("dirty", BuildConfig.GIT_DIRTY)
                app.put("build", BuildConfig.BUILD_ID)
                // Built with it from the checkouts next to it: their changes aren't the app's
                val modules = JSONObject()
                putModule(modules, "MediaServiceCore", BuildConfig.MEDIA_SERVICE_CORE_COMMIT, BuildConfig.MEDIA_SERVICE_CORE_DIRTY)
                putModule(modules, "SharedModules", BuildConfig.SHARED_MODULES_COMMIT, BuildConfig.SHARED_MODULES_DIRTY)
                app.put("modules", modules)
            }

            app.put("settings", buildSettings(context))

            val accountsJson = JSONObject()
            accountsJson.put("signedIn", signedInAccounts)
            accountsJson.put("active", debuggingData.getAccountNumber(selectedAccount))
            app.put("accounts", accountsJson)
            result.put("app", app)

            result.put("system", buildSystem())
            result.put("device", DeviceCapabilities.build(context))

            val includeVideoIds = debuggingData.isVideoIdsIncluded()

            if (!includeVideoIds) {
                removeVideoIds(failures, videoStarts)
            }

            val failuresJson = JSONArray()

            for (failure in failures) {
                failuresJson.put(failure)
            }

            result.put("playerFailures", failuresJson)
        } catch (e: JSONException) {
            throw IllegalStateException(e)
        }

        try {
            // How the formats played, failures or not: the baseline the failures are compared with
            result.put("playbackStats", PlayerFailureLog.instance(context).readStats())
        } catch (e: Exception) {
            // Sent without them
        }

        try {
            // Every video started, and where the time went (see VideoStarts). Without video ids, they were removed with the failures'.
            val videoStartsJson = JSONArray()

            for (start in videoStarts) {
                videoStartsJson.put(start)
            }

            result.put("videoStarts", videoStartsJson)
        } catch (e: Exception) {
            // Sent without them
        }

        return result
    }

    /**
     * The video ids left out (see DebuggingData#isVideoIdsIncluded): each record's own, and wherever a record's text names one, e.g. a
     * start's lock wait waiting for "fetch 06cF1xPpRYY" (SKCS2PB6 sent that with video ids off)
     */
    @VisibleForTesting
    @JvmStatic
    internal fun removeVideoIds(failures: List<JSONObject>, videoStarts: List<JSONObject>) {
        val ids = HashSet<String>()

        for (records in listOf(failures, videoStarts)) {
            for (record in records) {
                val id = record.remove("videoId")

                if (id is String) {
                    ids.add(id)
                }
            }
        }

        for (records in listOf(failures, videoStarts)) {
            for (record in records) {
                removeVideoIds(record, ids)
            }
        }
    }

    private fun removeVideoIds(json: JSONObject, ids: Set<String>) {
        val names = json.names() ?: return

        for (i in 0 until names.length()) {
            val name = names.optString(i)
            val value = json.opt(name)
            val scrubbed = removeVideoIdsOf(value, ids)

            if (scrubbed !== value) {
                try {
                    json.put(name, scrubbed)
                } catch (e: JSONException) {
                    // Not for a string
                }
            }
        }
    }

    /**
     * @return the value itself when it names no video
     */
    private fun removeVideoIdsOf(value: Any?, ids: Set<String>): Any? {
        if (value is JSONObject) {
            removeVideoIds(value, ids)
        } else if (value is JSONArray) {
            for (i in 0 until value.length()) {
                val item = value.opt(i)
                val scrubbed = removeVideoIdsOf(item, ids)

                if (scrubbed !== item) {
                    try {
                        value.put(i, scrubbed)
                    } catch (e: JSONException) {
                        // Not for a string
                    }
                }
            }
        } else if (value is String) {
            val text = value
            var result = LOCK_HOLDER_ID.matcher(text).replaceAll("\$1 " + NO_VIDEO_ID)
            val matcher = VIDEO_ID.matcher(result)
            var buffer: StringBuffer? = null

            while (matcher.find()) {
                if (ids.contains(matcher.group())) {
                    val target = buffer ?: StringBuffer().also { buffer = it }
                    matcher.appendReplacement(target, NO_VIDEO_ID)
                }
            }

            val tail = buffer

            if (tail != null) {
                matcher.appendTail(tail)
                result = tail.toString()
            }

            return if (result == text) value else result
        }

        return value
    }

    /**
     * The one sent before this from the app's data (see DataSubmitter#submit), what this one follows: an empty one after it had
     * nothing new, the first (null) had nothing yet. A backup restored brings the last of the install it was made on.
     */
    @Throws(JSONException::class)
    private fun buildPreviousSubmission(debuggingData: DebuggingData): Any {
        val id = debuggingData.getLastSubmissionId()

        if (id == null) {
            return JSONObject.NULL
        }

        val previous = JSONObject()
        previous.put("id", id)
        previous.put("submittedAt", formatUtc(debuggingData.getLastSubmissionTime()))

        return previous
    }

    /**
     * Left out when it wasn't built with git
     */
    @Throws(JSONException::class)
    private fun putModule(modules: JSONObject, name: String, commit: String?, dirty: Boolean) {
        if (commit == null) {
            return
        }

        val module = JSONObject()
        module.put("commit", commit)
        module.put("dirty", dirty)
        modules.put(name, module)
    }

    /**
     * The account in use's values, where they're per account
     */
    @Throws(JSONException::class)
    private fun buildSettings(context: Context): JSONObject {
        val tweaksData = PlayerTweaksData.instance(context)
        val serviceData = MediaServiceData.instance()
        val settings = JSONObject()

        val engine = JSONObject()
        engine.put("selected", Utils.getNetworkEngineId(tweaksData.getPlayerDataSource()))
        engine.put("effective", Utils.getEffectiveNetworkEngine(context))
        settings.put("networkEngine", engine)

        val network = JSONObject()
        network.put("conscryptEnabled", NetworkData.instance(context).isConscryptEnabled())
        settings.put("network", network)

        val playerData = PlayerData.instance(context)

        val video = JSONObject()
        video.put("swDecoderForced", tweaksData.isSWDecoderForced())
        video.put("legacyCodecsForced", playerData.isLegacyCodecsForced())
        video.put("tunneledPlayback", tweaksData.isTunneledPlaybackEnabled())
        // On, but turned off for the run after it froze the picture or stalled, or for good after it did in two runs (see
        // TunnelingFallback)
        video.put("tunneledPlaybackOff", TunnelingFallback.isOff(context))
        // When the user last set it again while it was suspended: one more frozen run suspends it again (see TunnelingFallback#reset).
        // H5B64KBE to Y1D66CNW, the reset could only be told from tunneledPlaybackOff and the decoder's name.
        val tunnelingResetAt = TunnelingFallback.getSuspendedResetAt(context)
        video.put("tunneledPlaybackResetAt", if (tunnelingResetAt > 0) formatUtc(tunnelingResetAt) else JSONObject.NULL)
        video.put("avcOverVp9", tweaksData.isAvcOverVp9Preferred())
        video.put("amlogicFix", tweaksData.isAmlogicFixEnabled())
        video.put("highBitrateFormats", tweaksData.isHighBitrateFormatsEnabled())
        video.put("altPresets", tweaksData.isAltPresetsEnabled())
        // On, the formats the device's decoders don't declare are shown and picked too (see Utils#isFormatSupported). HYWXH932's AV1
        // preset on a box with no AV1 decoder could only be told unlocked from the preset itself.
        video.put("allFormatsUnlocked", tweaksData.isAllFormatsUnlocked())
        video.put("bufferType", getBufferTypeName(playerData.getVideoBufferType()))
        // The lowest quality the app's lowerings go to, e.g. 720 (see PlayerData#getMinVideoHeight)
        video.put("minResolution", playerData.getMinVideoHeight())
        // On, a live stream plays from the end of its window, not 15 s behind it (see LiveEdge): the live starts of 2M1DY5CD and
        // MD8RQZM2, sent to the end again and again, were taken for ones placed 15 s behind it
        video.put("bufferOnStreamsDisabled", tweaksData.isBufferOnStreamsDisabled())
        video.put("networkErrorFixingDisabled", tweaksData.isNetworkErrorFixingDisabled())
        // The format asked for, as a failure's formats say it (see FormatAttempts#toJson), and whether it's the device's default rather
        // than the user's pick: 1080p on a 720p screen over a slow link (NVHZS7YS) and AV1 on a software decoder (XF9KYTK1) said neither
        val videoFormat = playerData.getFormat(FormatItem.TYPE_VIDEO)
        // Off with audio only, as the audio's with the sound off
        video.put("requestedFormat", if (playerData.isVideoOff()) "off" else describeRequested(PlayerFailure.describeVideo(videoFormat)))
        // No pick for this video: the policy ranking's top is what's asked for (see VideoStateController#restoreVideoFormat)
        video.put("requestedFormatDefault", playerData.getTempVideoFormat() == null)
        settings.put("video", video)

        val audio = JSONObject()
        audio.put("delayEnabled", playerData.isAudioDelayEnabled())
        audio.put("delayMs", playerData.getAudioDelayMs())
        audio.put("timeStretching", tweaksData.isAudioTimeStretchingEnabled())
        audio.put("syncFix", tweaksData.isAudioSyncFixEnabled())
        audio.put("unsafeFormats", tweaksData.isUnsafeAudioFormatsEnabled())
        audio.put("volume", playerData.getPlayerVolume())
        audio.put("autoVolume", tweaksData.isPlayerAutoVolumeEnabled())
        audio.put("audioFocus", tweaksData.isAudioFocusEnabled())
        audio.put("language", nullable(emptyToNull(playerData.getAudioLanguage())))
        // As the video's: off with the sound off
        val audioFormat = playerData.getFormat(FormatItem.TYPE_AUDIO)
        audio.put("requestedFormat", if (playerData.isSoundOff()) "off" else describeRequested(PlayerFailure.describeAudio(audioFormat)))
        // No pick for this video: the policy ranking's top is what's asked for (see VideoStateController#restoreAudioFormat)
        audio.put("requestedFormatDefault", playerData.getTempAudioFormat() == null)
        settings.put("audio", audio)

        val autoFrameRate = JSONObject()
        autoFrameRate.put("enabled", playerData.isAfrEnabled())
        autoFrameRate.put("fpsCorrection", playerData.isAfrFpsCorrectionEnabled())
        autoFrameRate.put("resolutionSwitch", playerData.isAfrResSwitchEnabled())
        autoFrameRate.put("pauseMs", playerData.getAfrPauseMs())
        // What may skip the AFR for a video, or keep the display's mode after it: a report of no switch reads as the AFR on otherwise
        autoFrameRate.put("pauseAuto", playerData.getAfrPauseMs() == PlayerData.AFR_PAUSE_AUTO)
        autoFrameRate.put("doubleRefreshRate", playerData.isDoubleRefreshRateEnabled())
        autoFrameRate.put("skip24", playerData.isSkip24RateEnabled())
        autoFrameRate.put("skipShorts", playerData.isSkipShortsEnabled())
        autoFrameRate.put("skipFrameRates", JSONArray(playerData.getAfrSkipFrameRates()))
        autoFrameRate.put("skipRefreshRates", JSONArray(playerData.getAfrSkipRefreshRates()))
        autoFrameRate.put("keepMode", playerData.isAfrKeepModeEnabled())
        autoFrameRate.put("keepModeMinRate", playerData.getAfrKeepModeMinRate())
        settings.put("autoFrameRate", autoFrameRate)

        settings.put("subtitles", buildSubtitleSettings(playerData))
        settings.put("playbackMode", getPlaybackModeName(playerData.getPlaybackMode()))
        // What the player does when it goes behind another screen: picture-in-picture's state changes reached a destroyed activity in
        // Android 14's framework crashes (MZX5291X #94, #128, #143, #145), and the settings didn't say whether it was set
        settings.put("backgroundMode", getBackgroundModeName(playerData.getBackgroundMode()))
        // The player has an active media session (off with Disable playback notifications): what tells it to pause from outside
        // the app, e.g. HDMI-CEC or a Bluetooth device (QYZPW0FN: six pauses came through it)
        settings.put("mediaSession", !tweaksData.isPlaybackNotificationsDisabled())
        settings.put("youtubeClientsOrder", JSONArray(serviceData.getClientOrder()))
        settings.put("currentClient", YouTubeServiceManager.getCurrentClientName())
        // The user's own YouTube Data API key is set (see VideoCategoryManager#isAvailable): whether one is, never the key. The 591
        // submissions analyzed by 2026-12-15 couldn't say how many users had one: its lookups aren't recorded anywhere else
        settings.put("dataApiKey", VideoCategoryManager.isAvailable())

        // The skin and its card previews: a preview opens the focused card's video, its fetch holds the fetches' lock like a video
        // opened (CGHFJ3BZ: a start waited behind the fetch of a video no start was recorded for)
        val mainUIData = MainUIData.instance(context)
        val ui = JSONObject()
        ui.put("skin", getSkinName())
        ui.put("cardPreview", getCardPreviewName(mainUIData.getCardPreviewType()))
        settings.put("ui", ui)

        // The ones YouTube is asked for: the system's (English only, see FR-008)
        val localeManager = LocaleManager.instance()
        settings.put("language", nullable(emptyToNull(localeManager.getLanguage())))
        settings.put("country", nullable(emptyToNull(localeManager.getCountry())))

        return settings
    }

    /**
     * A format asked for, auto when none is set (see FormatAttempts#toJson)
     */
    private fun describeRequested(description: String?): String {
        return description ?: "auto"
    }

    /**
     * Whether the videos play with subtitles, and auto-translated ones (their requests are the ones YouTube answers 429 too many
     * requests the most): a 429 of a track load can be told apart from the media's
     */
    @VisibleForTesting
    @JvmStatic
    @Throws(JSONException::class)
    internal fun buildSubtitleSettings(playerData: PlayerData): JSONObject {
        val subtitles = JSONObject()
        val isPerChannel = playerData.isSubtitlesPerChannelEnabled()
        // Per channel: the channels it's on for play the last one chosen
        val format = if (isPerChannel) playerData.getLastSubtitleFormat() else playerData.getFormat(FormatItem.TYPE_SUBTITLE)
        val isEnabled = format != null && FormatItem.SUBTITLE_NONE != format

        subtitles.put("enabled", isEnabled)
        subtitles.put("perChannel", isPerChannel)
        subtitles.put("autoTranslated", isEnabled && format != null && SubtitleTrack.isAuto(format.language))

        return subtitles
    }

    @Throws(JSONException::class)
    private fun buildSystem(): JSONObject {
        val system = JSONObject()

        system.put("androidVersion", VERSION.RELEASE)
        system.put("sdkInt", VERSION.SDK_INT)
        system.put("make", Build.MANUFACTURER)
        system.put("brand", Build.BRAND)
        system.put("model", Build.MODEL)
        system.put("modelNumber", Build.DEVICE)
        system.put("product", Build.PRODUCT)
        system.put("hardware", Build.HARDWARE)
        system.put("sku", if (VERSION.SDK_INT >= 31) nullable(Build.SKU) else JSONObject.NULL)
        // The firmware: e.g. which Shield Experience a device bug is in, and whether an update fixed it
        system.put("buildId", nullable(scrubBuilder(Build.ID)))
        system.put("buildDisplay", nullable(scrubBuilder(Build.DISPLAY)))
        system.put("buildIncremental", nullable(scrubBuilder(VERSION.INCREMENTAL)))
        system.put("securityPatch", nullable(VERSION.SECURITY_PATCH))

        return system
    }

    /**
     * The settings of the playback in use, for a failure: the ones a failure depends on most (see PlayerFailure#create)
     */
    @JvmStatic
    @Throws(JSONException::class)
    fun buildPlaybackSettings(context: Context): JSONObject {
        val tweaksData = PlayerTweaksData.instance(context)
        val playerData = PlayerData.instance(context)
        val result = JSONObject()

        result.put("tunneledPlayback", tweaksData.isTunneledPlaybackEnabled())
        result.put("tunneledPlaybackOff", TunnelingFallback.isOff(context))
        result.put("swDecoderForced", tweaksData.isSWDecoderForced())
        result.put("legacyCodecsForced", playerData.isLegacyCodecsForced())
        result.put("avcOverVp9", tweaksData.isAvcOverVp9Preferred())
        result.put("highBitrateFormats", tweaksData.isHighBitrateFormatsEnabled())
        result.put("bufferType", getBufferTypeName(playerData.getVideoBufferType()))
        // The lowest quality a lower_quality of the failure could go to (see PlayerData#getMinVideoHeight)
        result.put("minResolution", playerData.getMinVideoHeight())
        result.put("autoFrameRate", playerData.isAfrEnabled())
        result.put("audioDelayMs", if (playerData.isAudioDelayEnabled()) playerData.getAudioDelayMs() else 0)
        result.put("audioTimeStretching", tweaksData.isAudioTimeStretchingEnabled())
        result.put("audioSyncFix", tweaksData.isAudioSyncFixEnabled())
        result.put("playbackMode", getPlaybackModeName(playerData.getPlaybackMode()))
        // The player's, not a setting: 50 fps at 1.5x is 75 frames a second to decode (0HCC641V #1, #2)
        result.put("speed", java.lang.Double.parseDouble(java.lang.Float.toString(PlaybackSpeed.get())))

        return result
    }

    /**
     * E.g. sound (see PlayerConstants#BACKGROUND_MODE_SOUND)
     */
    private fun getBackgroundModeName(mode: Int): String {
        return when (mode) {
            PlayerConstants.BACKGROUND_MODE_SOUND -> "sound"
            PlayerConstants.BACKGROUND_MODE_PLAY_BEHIND -> "play_behind"
            PlayerConstants.BACKGROUND_MODE_DEFAULT -> "off"
            else -> "mode_$mode"
        }
    }

    /**
     * What's done at the end of a video (Playback mode): pause and list leave the player at its end
     */
    private fun getPlaybackModeName(playbackMode: Int): String {
        return when (playbackMode) {
            PlayerConstants.PLAYBACK_MODE_ALL -> "all"
            PlayerConstants.PLAYBACK_MODE_ONE -> "one"
            PlayerConstants.PLAYBACK_MODE_SHUFFLE -> "shuffle"
            PlayerConstants.PLAYBACK_MODE_LIST -> "list"
            PlayerConstants.PLAYBACK_MODE_REVERSE_LIST -> "reverse_list"
            PlayerConstants.PLAYBACK_MODE_PAUSE -> "pause"
            PlayerConstants.PLAYBACK_MODE_CLOSE -> "close"
            else -> "unknown"
        }
    }

    private fun getBufferTypeName(bufferType: Int): String {
        return when (bufferType) {
            PlayerConstants.BUFFER_LOW -> "low"
            PlayerConstants.BUFFER_HIGH -> "high"
            PlayerConstants.BUFFER_HIGHEST -> "highest"
            else -> "medium"
        }
    }

    private fun getSkinName(): String {
        return "modern"
    }

    private fun getCardPreviewName(cardPreviewType: Int): String {
        return when (cardPreviewType) {
            MainUIData.CARD_PREVIEW_MUTED -> "muted"
            MainUIData.CARD_PREVIEW_FULL -> "full"
            else -> "off"
        }
    }

    private fun emptyToNull(value: String?): String? {
        return if (value == null || value.isEmpty()) null else value
    }

    private fun nullable(value: Any?): Any {
        return value ?: JSONObject.NULL
    }

    /**
     * A ROM built by hand has who built it in its build number, e.g. "eng.alice.20211010.123456" (an eng or userdebug build's): maybe
     * the user. Taken out.
     */
    private fun scrubBuilder(text: String?): String? {
        return if (text != null) BUILDER_NAME.matcher(text).replaceAll("eng.<user>") else null
    }

    private fun formatUtc(ms: Long): String {
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        format.timeZone = TimeZone.getTimeZone("UTC")

        return format.format(Date(ms))
    }
}
