package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other

import android.annotation.SuppressLint
import android.annotation.TargetApi
import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build.VERSION
import android.os.SystemClock
import android.text.TextUtils
import android.util.Pair
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.Nullable
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.DecoderCounters
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.manifest.DashManifest
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.autoframerate.AutoFrameRateHelper
import com.campsite1191.cove.smartyoutubetv2.common.autoframerate.internal.DisplayHolder.Mode
import com.campsite1191.cove.smartyoutubetv2.common.autoframerate.internal.UhdHelper
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.AfrStatus
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.ExoUtils
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.renderer.DebugInfoMediaCodecVideoRenderer
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager
import com.campsite1191.cove.smartyoutubetv2.common.prefs.AppPrefs
import com.campsite1191.cove.smartyoutubetv2.common.prefs.PlayerData
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils
import com.campsite1191.cove.sharedutils.helpers.AppInfoHelpers
import com.campsite1191.cove.sharedutils.helpers.DeviceHelpers
import com.campsite1191.cove.sharedutils.helpers.FileHelpers
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.sharedutils.querystringparser.UrlQueryStringFactory
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.smartyoutubetv2.sabr.manifest.SabrManifest
import com.campsite1191.cove.youtubeapi.app.models.AppInfo
import com.campsite1191.cove.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.youtubeapi.service.internal.MediaServiceData
import java.util.ArrayList
import java.util.Locale

/**
 * The debug overlay: the player's state, formats and codecs, the display's mode and the auto frame
 * rate's, the buffer and the cache, refreshed each second. Started and stopped with the player it
 * belongs to.
 */
class PlayerDiagnostics(
    debugViewGroup: ViewGroup,
    private val mPlayer: ExoPlayer,
    private val mPlayerInitializer: PlayerFactory
) : Runnable, Player.Listener {
    private val mTextSize: Float

    private val mDebugViewGroup: ViewGroup = debugViewGroup
    private val mContext: Context

    /**
     * The disk cache's size, -1 till it's read (see #readCacheSizeIfDue)
     */
    @Volatile
    private var mCacheSizeMb = -1L

    @Volatile
    private var mIsCacheSizeReading = false
    private var mCacheSizeReadMs = -1L

    private var mStarted = false
    private lateinit var column1: LinearLayout
    private lateinit var column2: LinearLayout
    private var mUhdHelper: UhdHelper? = null

    @Nullable
    private var mVideoRenderer: DebugInfoMediaCodecVideoRenderer? = null

    /**
     * Read once each time the overlay is shown (see create), not at each refresh: the user's "Match content frame rate" (-1 if not
     * known), and whether a mode of the display has seamless rates (see UhdHelper#hasSeamlessRates). Android 12+.
     */
    private var mMatchContentPreference = -1
    private var mHasSeamlessRates = false

    /**
     * The display's mode as the overlay read it last (see updateDisplayModeId), for the AFR status too: not read again for it
     */
    @Nullable
    private var mCurrentMode: Mode? = null
    private val mVideoInfo: MutableList<Pair<String, String>> = ArrayList()
    private val mDisplayModeId: MutableList<Pair<String, String>> = ArrayList()
    private val mDisplayInfo: MutableList<Pair<String, String>> = ArrayList()
    private val mAppVersion: String

    /**
     * @param debugViewGroup The container that should be updated to display the information.
     * @param player      The [ExoPlayer] from which debug information should be obtained.
     * @param playerInitializer The [PlayerFactory] from which debug information should be obtained.
     */
    init {
        mContext = debugViewGroup.context
        mTextSize = mContext.resources.getDimension(R.dimen.debug_text_size)
        mAppVersion = String.format("%s version", mContext.getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.app_name))
        inflate()
    }

    private fun inflate() {
        mDebugViewGroup.removeAllViews()
        val inflater = LayoutInflater.from(mContext)
        inflater.inflate(R.layout.debug_view, mDebugViewGroup, true)
        column1 = mDebugViewGroup.findViewById(R.id.debug_view_column1)
        column2 = mDebugViewGroup.findViewById(R.id.debug_view_column2)
    }

    /**
     * The video renderer of the player, for what its surface tells the display (see appendAfrInfo). Null when not known.
     */
    fun setVideoRenderer(@Nullable renderer: DebugInfoMediaCodecVideoRenderer?) {
        mVideoRenderer = renderer
    }

    fun show(show: Boolean) {
        if (show) {
            create()
        } else {
            destroy()
        }
    }

    fun isShown(): Boolean = mStarted

    /**
     * Starts periodic updates of the [TextView]. Must be called from the application's main
     * thread.
     */
    private fun create() {
        if (mStarted) {
            return
        }

        mStarted = true
        mDebugViewGroup.visibility = View.VISIBLE
        mUhdHelper = UhdHelper(mContext)
        // FIX: read from the system once, not each second while the overlay shows
        if (VERSION.SDK_INT >= 31) {
            mMatchContentPreference = getMatchContentFrameRatePreference()
            mHasSeamlessRates = mUhdHelper!!.hasSeamlessRates()
        }
        mPlayer.addListener(this)
        updateAndPost()
    }

    /**
     * Stops periodic updates of the [TextView]. Must be called from the application's main
     * thread.
     */
    private fun destroy() {
        if (!mStarted) {
            return
        }

        mStarted = false
        mDebugViewGroup.visibility = View.GONE
        mPlayer.removeListener(this)
        mDebugViewGroup.removeCallbacks(this)
        mUhdHelper = null
        mCurrentMode = null
    }

    // Player.Listener implementation.

    override fun onLoadingChanged(isLoading: Boolean) {
        // NOP
    }

    override fun onPlayerStateChanged(playWhenReady: Boolean, playbackState: Int) {
        // NOP
    }

    override fun onRepeatModeChanged(repeatMode: Int) {
        // NOP
    }

    override fun onPositionDiscontinuity(reason: Int) {
        // NOP
    }

    override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
        // NOP
    }

    override fun onTimelineChanged(timeline: Timeline, reason: Int) {
        // Do nothing.
    }

    override fun onPlayerError(error: PlaybackException) {
        // Do nothing.
    }

    override fun onTracksChanged(tracks: Tracks) {
        // NOP
    }

    // Runnable implementation.

    override fun run() {
        updateAndPost()
    }

    // Private methods.

    @SuppressLint("SetTextI18n")
    private fun updateAndPost() {
        column1.removeAllViews()
        column2.removeAllViews()

        updateRareChangedValues()

        appendVideoInfo()
        appendRuntimeInfo()
        appendPlayerState()
        appendDisplayInfo()
        appendDisplayModeId()
        //appendPlayerWindowIndex();
        appendVersion()
        appendDeviceNameSDKCache()
        appendMemoryInfo()
        //appendWebViewInfo();
        //appendClientType();
        appendWebClientInfo()
        appendPlayerVersion()
        appendAccountInfo()
        // Last, its status first: turning the AFR on or off adds or takes away the rows under it only, the overlay's end. The rows above
        // stay where they are.
        appendAfrInfo()

        // Schedule next update
        mDebugViewGroup.removeCallbacks(this)
        mDebugViewGroup.postDelayed(this, REFRESH_INTERVAL_MS.toLong())
    }

    private fun updateRareChangedValues() {
        updateVideoInfo()
        updateDisplayModeId()
        updateDisplayInfo()
    }

    private fun appendVideoInfo() {
        for (pair in mVideoInfo) {
            appendRow(pair.first, pair.second)
        }
    }

    private fun updateVideoInfo() {
        mVideoInfo.clear()

        val video = mPlayer.getVideoFormat()
        val audio = mPlayer.getAudioFormat()
        if (video == null || audio == null) {
            return
        }

        val videoRes = getVideoResolution(video)

        mVideoInfo.add(Pair("Video resolution", videoRes))
        mVideoInfo.add(
            Pair(
                "Video/Audio codecs",
                String.format(
                    "%s(%s)/%s(%s)",
                    getFormatMimeType(video),
                    getFormatId(video),
                    getFormatMimeType(audio),
                    getFormatId(audio)
                )
            )
        )
        mVideoInfo.add(
            Pair(
                "Video/Audio bitrate",
                String.format(
                    "%s/%s",
                    toHumanReadable(video.bitrate),
                    toHumanReadable(audio.bitrate)
                )
            )
        )
        // Aspect info is not valid since we're using custom views
        //String par = video.pixelWidthHeightRatio == Format.NO_VALUE ||
        //        video.pixelWidthHeightRatio == 1f ?
        //        DEFAULT : String.format(Locale.US, "%.02f", video.pixelWidthHeightRatio);
        //mVideoInfo.add(new Pair<>("Aspect Ratio", par));
        val videoCodecName = getVideoDecoderNameV2()
        mVideoInfo.add(Pair("Video decoder name", videoCodecName))
        mVideoInfo.add(
            Pair(
                "Audio sample rate/channels",
                String.format(
                    Locale.US, "%s/%s",
                    if (audio.sampleRate != Format.NO_VALUE) audio.sampleRate.toString() + " Hz" else NOT_AVAILABLE,
                    if (audio.channelCount != Format.NO_VALUE) audio.channelCount.toString() else NOT_AVAILABLE
                )
            )
        )
        //mVideoInfo.add(new Pair<>("Hardware accelerated", String.valueOf(DeviceHelpers.isHardwareAccelerated(videoCodecName))));

        val colorInfo = video.colorInfo
        if (colorInfo != null) {
            //String transferFunction = getColorTransferString(video.colorInfo.colorTransfer);
            //if (!transferFunction.equals(NOT_AVAILABLE)) {
            //    mVideoInfo.add(new Pair<>("Transfer function", transferFunction));
            //}
            //String colorSpace = getColorSpaceString(video.colorInfo.colorSpace);
            //if (!colorSpace.equals(NOT_AVAILABLE)) {
            //    mVideoInfo.add(new Pair<>("Color space", colorSpace));
            //}

            val transferFunction = getColorTransferString(colorInfo.colorTransfer)
            val colorSpace = getColorSpaceString(colorInfo.colorSpace)
            val colorRange = getColorRangeString(colorInfo.hdrStaticInfo)

            mVideoInfo.add(Pair("Transfer/Space/Range", transferFunction + "/" + colorSpace + "/" + colorRange))
        }
    }

    private fun appendRuntimeInfo() {
        val counters = mPlayer.videoDecoderCounters
        if (counters == null) return

        counters.ensureUpdated()
        appendRow("Dropped/Rendered frames", counters.droppedBufferCount.toString() + "/" + counters.renderedOutputBufferCount)
        appendRow("Buffer size (seconds)", ((mPlayer.bufferedPosition - mPlayer.currentPosition) / 1_000).toInt())
    }

    private fun appendPlayerState() {
        //appendRow("Player paused", !mPlayer.getPlayWhenReady());

        val state = when (mPlayer.playbackState) {
            Player.STATE_BUFFERING -> "buffering"
            Player.STATE_ENDED -> "ended"
            Player.STATE_IDLE -> "idle"
            Player.STATE_READY -> "ready"
            else -> "unknown"
        }
        //appendRow("Playback state", state);
        val boost = mPlayerInitializer.getVolumeBoost()
        appendRow("Playback info", String.format("paused=%s;state=%s", !mPlayer.playWhenReady, state))
        appendRow(
            "Volume",
            String.format(
                "original=%s;normalized=%s",
                PlayerData.instance(mContext).playerVolume,
                Helpers.formatFloat((boost * mPlayer.volume).toDouble())
            )
        )
    }

    private fun appendDisplayModeId() {
        for (pair in mDisplayModeId) {
            appendRow(pair.first, pair.second)
        }
    }

    private fun updateDisplayModeId() {
        val uhdHelper = mUhdHelper ?: return

        mDisplayModeId.clear()

        val currentMode: Mode? = uhdHelper.getCurrentMode()
        mCurrentMode = currentMode
        val supportedModes = uhdHelper.supportedModes

        val bootResolution = AppPrefs.instance(mContext).getBootResolution()
        val currentResolution = UhdHelper.toResolution(currentMode)

        mDisplayModeId.add(Pair("UI resolution", currentResolution ?: NOT_AVAILABLE))
        mDisplayModeId.add(Pair("Boot resolution", bootResolution ?: NOT_AVAILABLE))

        //mDisplayModeId.add(new Pair<>("Display mode ID", currentMode != null ? String.valueOf(currentMode.getModeId()) : NOT_AVAILABLE));
        //mDisplayModeId.add(new Pair<>("Display modes length", supportedModes != null ? String.valueOf(supportedModes.length) : NOT_AVAILABLE));
        val modeId = if (currentMode != null) currentMode.modeId.toString() else NOT_AVAILABLE
        val modeLength = supportedModes.size.toString()
        mDisplayModeId.add(Pair("Display mode (ID/Length)", modeId + "/" + modeLength))
    }

    /**
     * The auto frame rate (AFR): the way the display is to follow the video (see AfrStatus), what the app's mode switching last did,
     * what the video surface told the display, and whether the display follows the video now: its refresh rate a whole multiple of
     * the frame rate the video plays at. With the AFR turned off its status alone: the app does nothing for the display then, nothing
     * is worked out for the other rows. The status first, the rows the AFR adds under it (see updateAndPost).
     */
    private fun appendAfrInfo() {
        if (!PlayerData.instance(mContext).isAfrEnabled) {
            appendRow("AFR status", DISABLED)
            return
        }

        // First, where it is with the AFR off too
        val match = getAfrMatch()
        appendRow("AFR status", match ?: NOT_AVAILABLE)

        val isSurfaceFrameRateUsable = VERSION.SDK_INT < 31 ||
            AfrStatus.isSurfaceFrameRateUsable(mMatchContentPreference, mHasSeamlessRates)
        val backend = AfrStatus.describeBackend(AfrStatus.getBackend(), isSurfaceFrameRateUsable)
        appendRow("AFR backend", backend ?: NOT_AVAILABLE)

        if (VERSION.SDK_INT >= 31) {
            appendRow("Match content frame rate", AfrStatus.describeMatchContentPreference(mMatchContentPreference))
        }

        // FIX: always there, as the rows below it: they moved down and back with each switch
        val modeSwitch = AfrStatus.getModeSwitch()
        appendRow("AFR mode switch", modeSwitch ?: "None")

        // 59.94 or 60 fps: YouTube tells both as 60 (see FrameRateMeter)
        val frameRate = getAfrFrameRate()
        appendRow("AFR frame rate", frameRate ?: NOT_AVAILABLE)

        val renderer = mVideoRenderer

        // The app tells the surface its frame rate on Android 12+ only (see AutoFrameRateController#getFrameRateHint). Only for a
        // seamless switch, which can't be made without seamless rates or with "Match content frame rate" Never: "Not used" then.
        if (VERSION.SDK_INT >= 31) {
            val surfaceFrameRate: String

            if (!isSurfaceFrameRateUsable) {
                // FIX: a call Android refused is told all the same: it was "Not used"
                surfaceFrameRate = if (renderer != null && renderer.isSurfaceFrameRateFailed()) {
                    AfrStatus.describeSurfaceFrameRate(
                        renderer.getSurfaceFrameRate(), renderer.getSurfaceFrameRateStrategy(), true
                    )
                } else {
                    "Not used"
                }
            } else if (renderer != null) {
                surfaceFrameRate = AfrStatus.describeSurfaceFrameRate(
                    renderer.getSurfaceFrameRate(),
                    renderer.getSurfaceFrameRateStrategy(), renderer.isSurfaceFrameRateFailed()
                )
            } else {
                surfaceFrameRate = NOT_AVAILABLE
            }

            appendRow("Surface frame rate", surfaceFrameRate)
        }

        // Android 14+ ignores the window's mode while a panel over the player closes: its refresh rate keeps the display's (see
        // UhdHelper#syncPreferredRefreshRate)
        val activity: Activity? = if (VERSION.SDK_INT >= 34) Utils.findActivity(mContext) else null

        if (activity != null) {
            val params = activity.window.attributes
            appendRow(
                "Rate when panels close",
                AfrStatus.describePanelRefreshRate(params.preferredDisplayModeId, params.preferredRefreshRate)
            )
        }
    }

    /**
     * The user's "Match content frame rate" (Android 12+), -1 if not known. Read as the overlay is shown, not on the playback path.
     */
    @TargetApi(31)
    private fun getMatchContentFrameRatePreference(): Int {
        try {
            val displayManager = mContext.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager ?: return -1
            return displayManager.getMatchContentFrameRateUserPreference()
        } catch (e: RuntimeException) {
            return -1
        }
    }

    /**
     * See AfrStatus#describeFrameRate
     */
    @Nullable
    private fun getAfrFrameRate(): String? {
        val video = mPlayer.getVideoFormat()

        return if (video != null) {
            AfrStatus.describeFrameRate(
                video.frameRate, getMeasuredFrameRate(video),
                PlayerData.instance(mContext).isAfrFpsCorrectionEnabled
            )
        } else {
            null
        }
    }

    /**
     * Timed from the video's frames (see FrameRateMeter): 0 if not known, -1 if not timed
     */
    private fun getMeasuredFrameRate(video: Format): Float {
        val meter = FrameRateMeter.of(mVideoRenderer)

        return if (meter != null) meter.getFrameRate(video.id, video.frameRate) else -1f
    }

    /**
     * See AfrStatus#describeMatch. The frame rate as the AFR takes it (timed from the frames, or corrected if the user turned the fps
     * correction on, see AutoFrameRateHelper#getPlayFrameRate), at the playback speed.
     *
     * FIX: the display's mode as read for the rows above (see mCurrentMode), not read from the system a second time each second
     */
    @Nullable
    private fun getAfrMatch(): String? {
        val video = mPlayer.getVideoFormat()
        val mode = mCurrentMode

        if (video == null || mode == null || !(video.frameRate > 0)) {
            return null
        }

        val frameRate = AutoFrameRateHelper.getPlayFrameRate(
            video.frameRate, getMeasuredFrameRate(video),
            PlayerData.instance(mContext).isAfrFpsCorrectionEnabled
        ) * mPlayer.playbackParameters.speed

        return AfrStatus.describeMatch(frameRate, mode.refreshRate)
    }

    private fun appendDisplayInfo() {
        for (pair in mDisplayInfo) {
            appendRow(pair.first, pair.second)
        }
    }

    private fun updateDisplayInfo() {
        mDisplayInfo.clear()

        mDisplayInfo.add(Pair("Display DPI", Helpers.getDeviceDpi(mContext).toString()))
    }

    private fun appendPlayerWindowIndex() {
        appendRow("Window index", mPlayer.currentWindowIndex)
    }

    private fun appendVersion() {
        //appendRow("ExoPlayer version", ExoPlayerLibraryInfo.VERSION);
        val engine = getEngineLabel(Utils.getEffectiveNetworkEngine(mContext))
        val protocol: String
        val manifest = mPlayer.currentManifest
        if (manifest == null) {
            protocol = "NONE"
        } else if (manifest is DashManifest) {
            protocol = "DASH"
        } else if (manifest is SabrManifest) {
            protocol = "SABR"
        } else {
            protocol = "HLS"
        }
        appendRow("ExoPlayer", "engine=$engine;protocol=$protocol")
        //appendRow("Cronet version", ApiVersion.getCronetVersion());
        //appendRow("OkHttp version", Version.userAgent());
        appendRow(mAppVersion, AppInfoHelpers.getAppVersionName(mContext))
    }

    private fun appendDeviceNameSDKCache() {
        appendRow("Device name", Helpers.getDeviceName())
        appendRow("Android SDK", VERSION.SDK_INT)
        appendRow("Disk cache size (MB)", if (mCacheSizeMb >= 0) mCacheSizeMb.toString() else "…")
        readCacheSizeIfDue()
    }

    /**
     * The cache's folders walked on a thread of the pool, at most every CACHE_SIZE_INTERVAL_MS: walked on the main thread at each
     * refresh (every second), they held it 1.46 s (SJ94TT3N, 17 s before a 4K stall's report)
     */
    private fun readCacheSizeIfDue() {
        val nowMs = SystemClock.elapsedRealtime()

        if (mIsCacheSizeReading || mCacheSizeReadMs >= 0 && nowMs - mCacheSizeReadMs < CACHE_SIZE_INTERVAL_MS) {
            return
        }

        mIsCacheSizeReading = true
        mCacheSizeReadMs = nowMs
        val context = mContext

        RxHelper.runAsync {
            try {
                mCacheSizeMb = (FileHelpers.getDirSize(FileHelpers.getCacheDir(context)) +
                    FileHelpers.getDirSize(FileHelpers.getExternalCacheDir(context))) / 1024 / 1024
            } finally {
                mIsCacheSizeReading = false
            }
        }
    }

    private fun appendMemoryInfo() {
        //appendRow("Max heap memory (MB)", DeviceHelpers.getMaxHeapMemoryMB()); // Growth Limit
        //appendRow("Allocated heap memory (MB)", DeviceHelpers.getAllocatedHeapMemoryMB());
        appendRow("Memory (Alloc/Max, MB)", DeviceHelpers.getAllocatedHeapMemoryMB().toString() + "/" + DeviceHelpers.getMaxHeapMemoryMB())
    }

    private fun appendWebViewInfo() {
        appendRow("Pot supported", MediaServiceData.instance().isPotSupported())
    }

    private fun appendClientType() {
        val videoInfoType = MediaServiceData.instance().videoInfoType
        val clientType = if (videoInfoType != -1 && videoInfoType < AppClient.values().size) AppClient.values()[videoInfoType].name else "default"

        appendRow("Client type", clientType)
    }

    private fun appendPlayerVersion() {
        val appInfo = Helpers.firstNonNull<AppInfo>(MediaServiceData.instance().getFailedAppInfo(), MediaServiceData.instance().getAppInfo())
        val playerUrl = appInfo?.getPlayerUrl()
        if (playerUrl != null) {
            val playerVersion = UrlQueryStringFactory.parse(Uri.parse(playerUrl)).get("player")
            var shortPlayerUrl = if (playerVersion != null) playerUrl.split(playerVersion)[1] else null
            val isFailed = MediaServiceData.instance().getFailedAppInfo() != null
            //appendRow("Player version", isFailed ? Utils.color(playerVersion, Color.RED) : playerVersion);
            //appendRow("Player url", isFailed ? Utils.color(shortPlayerUrl, Color.RED) : shortPlayerUrl);

            shortPlayerUrl = if (shortPlayerUrl != null) shortPlayerUrl.split("/")[1] else null
            val coloredVersion: CharSequence? = if (isFailed) Utils.color(playerVersion!!, Color.RED) else playerVersion
            val coloredType: CharSequence? = if (isFailed) Utils.color(shortPlayerUrl!!, Color.RED) else shortPlayerUrl
            appendRow("Web player (Version/Type)", TextUtils.concat(coloredVersion ?: "null", "/", coloredType ?: "null"))
        }
    }

    private fun appendWebClientInfo() {
        val clientType = getClientType()
        //CharSequence playerVersion = getPlayerVersion();
        val potSupported = MediaServiceData.instance().isPotSupported()

        appendRow("Web info", "client=$clientType;pot=$potSupported")
    }

    private fun appendAccountInfo() {
        appendRow("Account info", MediaServiceManager.instance().printAccountDebugInfo())
    }

    private fun appendRow(name: String, value: Boolean) {
        appendNameColumn(createTextView(name))
        appendValueColumn(createTextView(value))
    }

    private fun appendRow(name: String, value: CharSequence?) {
        appendNameColumn(createTextView(name))
        appendValueColumn(createTextView(value))
    }

    private fun appendRow(name: String, value: Int) {
        appendNameColumn(createTextView(name))
        appendValueColumn(createTextView(value))
    }

    private fun appendNameColumn(content: TextView) {
        content.gravity = Gravity.END
        column1.addView(content)
    }

    private fun appendValueColumn(content: TextView) {
        column2.addView(content)
    }

    private fun createTextView(name: CharSequence?): TextView {
        val textView = TextView(mContext)
        textView.text = name
        textView.setTextSize(TypedValue.COMPLEX_UNIT_PX, mTextSize)
        return textView
    }

    private fun createTextView(value: Boolean): TextView {
        val textView = TextView(mContext)
        textView.text = value.toString()
        textView.setTextSize(TypedValue.COMPLEX_UNIT_PX, mTextSize)
        return textView
    }

    private fun createTextView(value: Int): TextView {
        val textView = TextView(mContext)
        textView.text = value.toString()
        textView.setTextSize(TypedValue.COMPLEX_UNIT_PX, mTextSize)
        return textView
    }

    private fun toHumanReadable(bitrate: Int): String {
        if (bitrate < 0) {
            return NOT_AVAILABLE
        }

        val mbit = bitrate.toFloat() / 1_000_000
        return String.format(Locale.ENGLISH, "%.2fMbps", mbit)
    }

    private fun getFormatId(video: Format): String? = video.id

    private fun getFormatMimeType(video: Format): String? {
        val sampleMimeType = video.sampleMimeType ?: return null

        return sampleMimeType.replace("video/", "").replace("audio/", "")
    }

    private fun getVideoResolution(video: Format): String {
        var result = video.width.toString() + "x" + video.height
        if (video.frameRate > 0) {
            result += "@" + video.frameRate.toInt()
        }
        return result
    }

    // NOTE: Be aware. This info isn't real! It's like caps or something like that. To get real info use method below.
    private fun getVideoDecoderNameV1(format: Format?): String? {
        if (format == null) {
            return null
        }

        val info: MediaCodecInfo? = ExoUtils.getCapsDecoderInfo(format.sampleMimeType)

        return info?.name
    }

    private fun getVideoDecoderNameV2(): String? = ExoUtils.getVideoDecoderName()

    private fun getColorTransferString(colorTransfer: Int): String {
        if (colorTransfer == Format.NO_VALUE) {
            return NOT_AVAILABLE
        }

        return when (colorTransfer) {
            C.COLOR_TRANSFER_SDR -> "Gamma"
            C.COLOR_TRANSFER_ST2084 -> "PQ (ST.2084)"
            C.COLOR_TRANSFER_HLG -> "HLG"
            else -> NOT_AVAILABLE
        }
    }

    private fun getColorSpaceString(colorSpace: Int): String {
        if (colorSpace == Format.NO_VALUE) {
            return NOT_AVAILABLE
        }

        return when (colorSpace) {
            C.COLOR_SPACE_BT601 -> "BT.601"
            C.COLOR_SPACE_BT709 -> "BT.709"
            C.COLOR_SPACE_BT2020 -> "BT.2020"
            else -> NOT_AVAILABLE
        }
    }

    private fun getColorRangeString(hdrInfo: ByteArray?): String = if (hdrInfo != null) "HDR" else "SDR"

    private fun getClientType(): String {
        val videoInfoType = MediaServiceData.instance().videoInfoType
        return if (videoInfoType != -1 && videoInfoType < AppClient.values().size) {
            AppClient.values()[videoInfoType].name
        } else {
            "default"
        }
    }

    private fun getPlayerVersion(): CharSequence {
        var result: CharSequence = NOT_AVAILABLE
        val appInfo = Helpers.firstNonNull<AppInfo>(MediaServiceData.instance().getFailedAppInfo(), MediaServiceData.instance().getAppInfo())
        val playerUrl = appInfo?.getPlayerUrl()
        if (playerUrl != null) {
            val playerVersion = UrlQueryStringFactory.parse(Uri.parse(playerUrl)).get("player")
            val isFailed = MediaServiceData.instance().getFailedAppInfo() != null
            result = if (isFailed) Utils.color(playerVersion!!, Color.RED) else playerVersion ?: NOT_AVAILABLE
        }

        return result
    }

    companion object {
        private const val TAG = "PlayerDiagnostics"
        private const val REFRESH_INTERVAL_MS = 1000

        /**
         * The disk cache's size is read at most this often, on a thread of the pool (see #readCacheSizeIfDue)
         */
        private const val CACHE_SIZE_INTERVAL_MS = 30_000L
        private const val NOT_AVAILABLE = "none"
        private const val DISABLED = "Disabled"

        private fun getEngineLabel(engineId: String): String = when (engineId) {
            Utils.NETWORK_ENGINE_OKHTTP -> "OkHttp"
            Utils.NETWORK_ENGINE_CRONET -> "Cronet"
            else -> "Default"
        }
    }
}
