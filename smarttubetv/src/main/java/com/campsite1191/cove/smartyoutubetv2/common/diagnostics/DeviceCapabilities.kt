package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageInfo
import android.hardware.display.DisplayManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaCodecInfo
import android.media.MediaCodecInfo.CodecCapabilities
import android.media.MediaCodecInfo.CodecProfileLevel
import android.media.MediaCodecList
import android.media.MediaRouter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.ProxyInfo
import android.net.Uri
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.view.Display
import androidx.annotation.Nullable
import androidx.media3.common.C
import androidx.media3.exoplayer.audio.AudioCapabilities
import androidx.webkit.WebViewCompat
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.LinkedHashSet
import java.util.Locale
import java.util.TimeZone

/**
 * What the device can play and output, for the report (see DiagnosticsReport): its decoders, its audio output, its display, its
 * memory, its WebView, its network and its time zone. No names of the devices connected to it. A part that can't be read is
 * {"error": "…"}, the rest is still sent.
 */
class DeviceCapabilities private constructor() {
    private fun interface Part {
        @Throws(JSONException::class)
        fun build(context: Context): Any
    }

    companion object {
        private val VIDEO_MIME_TYPES = arrayOf(
            "video/x-vnd.on2.vp9", "video/av01", "video/avc", "video/hevc", "video/dolby-vision"
        )
        private val AUDIO_MIME_TYPES = arrayOf(
            "audio/opus", "audio/mp4a-latm", "audio/ac3", "audio/eac3", "audio/eac3-joc", "audio/vnd.dts", "audio/vnd.dts.hd"
        )

        /**
         * The sizes and rates YouTube serves, checked against each video decoder
         */
        private val VIDEO_CHECKS = arrayOf(
            intArrayOf(3840, 2160, 60), intArrayOf(3840, 2160, 30), intArrayOf(2560, 1440, 60), intArrayOf(1920, 1080, 60),
            intArrayOf(1920, 1080, 30), intArrayOf(1280, 720, 60)
        )

        /**
         * Each part on its own, not on the main thread (the decoders are listed)
         */
        @JvmStatic
        fun build(context: Context): JSONObject {
            val result = JSONObject()

            put(result, "decoders", Part { buildDecoders(it) }, context)
            put(result, "audioOutput", Part { buildAudioOutput(it) }, context)
            put(result, "display", Part { buildDisplay(it) }, context)
            put(result, "memory", Part { buildMemory(it) }, context)
            // How many tasks run at once: the pool takes as many as 4 (see RxHelper), the player JS is preprocessed on one
            put(result, "cpu", Part { ctx ->
                val cpu = JSONObject()
                cpu.put("cores", Runtime.getRuntime().availableProcessors())
                cpu
            }, context)
            put(result, "network", Part { ctx ->
                val network = JSONObject()
                network.put("transport", nullable(getNetworkTransport(ctx)))
                network.put("proxy", nullable(getSystemProxy(ctx)))
                network
            }, context)
            put(result, "webView", Part { ctx ->
                val webView = JSONObject()
                webView.put("version", nullable(getWebViewVersion(ctx)))
                webView
            }, context)
            // Its offset only: the zone's name (e.g. America/Los_Angeles) tells where the user lives
            put(result, "timeZone", Part {
                val json = JSONObject()
                json.put("utcOffsetMinutes", TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60_000)
                json
            }, context)

            return result
        }

        /**
         * Of a video start that never played, played slowly, or played with a heap that holds a lot (see VideoStart#state): the memory, of
         * the app and the device, what the heap holds (see HeapContents), and the heat. On the main thread: nothing slow.
         */
        @JvmStatic
        fun buildStartState(context: Context): JSONObject {
            val result = JSONObject()

            try {
                val runtime = Runtime.getRuntime()
                result.put("heapUsedMb", (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024))
                result.put("heapMaxMb", runtime.maxMemory() / (1024 * 1024))
                result.put("heap", HeapContents.build())

                val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager?

                if (activityManager != null) {
                    val memoryInfo = ActivityManager.MemoryInfo()
                    activityManager.getMemoryInfo(memoryInfo)
                    result.put("availMemMb", memoryInfo.availMem / (1024 * 1024))
                    result.put("lowMemory", memoryInfo.lowMemory)
                }

                val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager?

                if (Build.VERSION.SDK_INT >= 29 && powerManager != null) {
                    result.put("thermalStatus", getThermalStatusName(powerManager.currentThermalStatus))
                }
            } catch (e: JSONException) {
                putError(result, e)
            } catch (e: RuntimeException) {
                putError(result, e)
            }

            return result
        }

        /**
         * Where the player is at, for a failure: the memory left, the network and the display mode
         */
        @JvmStatic
        fun buildState(context: Context, afrSwitchTimeMs: Long): JSONObject {
            val result = JSONObject()

            try {
                val runtime = Runtime.getRuntime()
                result.put("heapUsedMb", (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024))
                result.put("heapMaxMb", runtime.maxMemory() / (1024 * 1024))
                // And what of: KZT4NKF7 #44's 374 of 384 MB had nothing buffered, and nothing said what the heap held
                result.put("heap", HeapContents.build())

                val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager?

                if (activityManager != null) {
                    val memoryInfo = ActivityManager.MemoryInfo()
                    activityManager.getMemoryInfo(memoryInfo)
                    result.put("availMemMb", memoryInfo.availMem / (1024 * 1024))
                    result.put("lowMemory", memoryInfo.lowMemory)
                }

                result.put("network", nullable(getNetworkTransport(context)))
                // A heap near its limit collects again and again, the app's threads waiting on it: SVSS1QSG #1-#2, 250 of 256 MB, the main
                // thread held 2.1-2.4 s, and nothing told whether it was the collector
                val gc = getGcCounts()

                if (gc != null) {
                    result.put("gc", gc)
                }

                val display = getDisplay(context)
                result.put("displayMode", if (display != null) describeMode(display.mode) else JSONObject.NULL)
                // Auto frame rate switched the display mode this long ago (a switch can blank the picture or drop the sound)
                result.put("displayModeSwitchMsAgo", if (afrSwitchTimeMs > 0) System.currentTimeMillis() - afrSwitchTimeMs else JSONObject.NULL)
                result.put("deviceUpMs", SystemClock.elapsedRealtime())

                result.put("processUpMs", SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime())

                val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager?

                if (Build.VERSION.SDK_INT >= 29 && powerManager != null) {
                    result.put("thermalStatus", getThermalStatusName(powerManager.currentThermalStatus))
                }

                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager?

                if (audioManager != null) {
                    // E.g. the HDMI's channels change with the receiver or TV behind it
                    result.put("audioOutputs", buildAudioOutputs(audioManager))
                    // E.g. a Bluetooth speaker connected
                    result.put("mediaOutput", nullable(getMediaOutput(audioManager)))
                    // And since when: QNXHB8CA's dead AudioTrack had the built-in speaker as its output, the TV's HDMI gone, and nothing
                    // said how long before
                    val outputChangeMsAgo = AudioOutputProbe.getOutputChangeMsAgo()
                    result.put("outputChangeMsAgo", if (outputChangeMsAgo >= 0) outputChangeMsAgo else JSONObject.NULL)
                }

                // A refused AudioTrack: the ones the app holds, or the device's (FARAJV5R, 9M6NBWN7: refused till the device restarted)
                result.put("audioTracks", buildAudioTracks())
            } catch (e: JSONException) {
                putError(result, e)
            } catch (e: RuntimeException) {
                putError(result, e)
            }

            return result
        }

        /**
         * The AudioTracks of the app's players since its process started (see AudioTrackCounts), and since the device booted (see
         * AudioTracksSinceBoot)
         */
        @Throws(JSONException::class)
        private fun buildAudioTracks(): JSONObject {
            val result = JSONObject()
            result.put("open", AudioTrackCounts.getOpen())
            result.put("releasing", AudioTrackCounts.getReleasing())
            result.put("built", AudioTrackCounts.getBuilt())
            result.put("refused", AudioTrackCounts.getRefused())
            result.put("failed", AudioTrackCounts.getFailed())
            // Null before it counts: left out
            result.putOpt("sinceBoot", AudioTracksSinceBoot.build())

            return result
        }

        /**
         * By MIME type: each decoder, whether it's hardware, and what it can play
         */
        @Throws(JSONException::class)
        private fun buildDecoders(context: Context): JSONObject {
            val result = JSONObject()
            val codecs = MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos

            for (mimeType in VIDEO_MIME_TYPES) {
                result.put(mimeType, buildDecoders(codecs, mimeType, true))
            }

            for (mimeType in AUDIO_MIME_TYPES) {
                result.put(mimeType, buildDecoders(codecs, mimeType, false))
            }

            return result
        }

        @Throws(JSONException::class)
        private fun buildDecoders(codecs: Array<MediaCodecInfo>, mimeType: String, isVideo: Boolean): JSONArray {
            val result = JSONArray()

            for (codec in codecs) {
                if (codec.isEncoder || !supportsType(codec, mimeType)) {
                    continue
                }

                val decoder = JSONObject()
                decoder.put("name", codec.name)
                decoder.put("hardware", isHardware(codec))

                try {
                    val capabilities = codec.getCapabilitiesForType(mimeType)
                    decoder.put("secure", capabilities.isFeatureSupported(CodecCapabilities.FEATURE_SecurePlayback))
                    decoder.put("tunneling", capabilities.isFeatureSupported(CodecCapabilities.FEATURE_TunneledPlayback))

                    val videoCapabilities = capabilities.videoCapabilities

                    if (isVideo && videoCapabilities != null) {
                        decoder.put("maxSize", "${videoCapabilities.supportedWidths.upper}x${videoCapabilities.supportedHeights.upper}")
                        val supports = JSONObject()

                        for (check in VIDEO_CHECKS) {
                            supports.put("${Math.min(check[0], check[1])}p${check[2]}",
                                videoCapabilities.areSizeAndRateSupported(check[0], check[1], check[2].toDouble()))
                        }

                        decoder.put("supports", supports)
                        decoder.put("profiles", buildProfiles(capabilities))
                    } else {
                        val audioCapabilities = capabilities.audioCapabilities

                        if (!isVideo && audioCapabilities != null) {
                            decoder.put("maxChannels", audioCapabilities.maxInputChannelCount)
                        }
                    }
                } catch (e: IllegalArgumentException) {
                    // Listed for the type, but its capabilities can't be read
                    decoder.put("error", e.javaClass.simpleName)
                }

                result.put(decoder)
            }

            return result
        }

        /**
         * The profiles and levels it lists, as CodecProfileLevel's numbers, e.g. "4/256": VP9 profile 2 at level 5. Whether it plays
         * YouTube's HDR: VP9 profile 2 and AV1 Main 10 (see TrackSelectorUtil#isVP9HdrDecodable). A Shield's VP9 one lists "1/512"
         * only, profile 0.
         */
        private fun buildProfiles(capabilities: CodecCapabilities): JSONArray {
            val result = JSONArray()

            val profileLevels = capabilities.profileLevels

            if (profileLevels != null) {
                for (profileLevel in profileLevels) {
                    result.put("${profileLevel.profile}/${profileLevel.level}")
                }
            }

            return result
        }

        private fun supportsType(codec: MediaCodecInfo, mimeType: String): Boolean {
            for (type in codec.supportedTypes) {
                if (type.equals(mimeType, ignoreCase = true)) {
                    return true
                }
            }

            return false
        }

        /**
         * Android 10 says, before it the name does (the software ones of Android and of the vendors)
         */
        private fun isHardware(codec: MediaCodecInfo): Boolean {
            if (Build.VERSION.SDK_INT >= 29) {
                return codec.isHardwareAccelerated
            }

            val name = codec.name.lowercase(Locale.ROOT)

            return !(name.startsWith("omx.google.") || name.startsWith("c2.android.") || name.startsWith("omx.ffmpeg.")
                || name.contains(".sw.") || name.endsWith(".sw"))
        }

        /**
         * The encodings the TV or receiver takes as they are (passthrough), the channels, and the outputs by type
         */
        @Throws(JSONException::class)
        private fun buildAudioOutput(context: Context): JSONObject {
            val result = JSONObject()
            val capabilities = AudioCapabilities.getCapabilities(context)

            val passthrough = JSONObject()
            passthrough.put("ac3", capabilities.supportsEncoding(C.ENCODING_AC3))
            passthrough.put("eac3", capabilities.supportsEncoding(C.ENCODING_E_AC3))
            passthrough.put("eac3Joc", capabilities.supportsEncoding(C.ENCODING_E_AC3_JOC))
            passthrough.put("ac4", capabilities.supportsEncoding(C.ENCODING_AC4))
            passthrough.put("dts", capabilities.supportsEncoding(C.ENCODING_DTS))
            passthrough.put("dtsHd", capabilities.supportsEncoding(C.ENCODING_DTS_HD))
            passthrough.put("trueHd", capabilities.supportsEncoding(C.ENCODING_DOLBY_TRUEHD))
            result.put("passthrough", passthrough)
            result.put("maxChannels", capabilities.maxChannelCount)

            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager?

            if (audioManager == null) {
                return result
            }

            result.put("outputs", buildAudioOutputs(audioManager))

            // Where the sound of a video goes now, by kind (not its name)
            val mediaRouter = context.getSystemService(Context.MEDIA_ROUTER_SERVICE) as MediaRouter?
            val route = mediaRouter?.getSelectedRoute(MediaRouter.ROUTE_TYPE_LIVE_AUDIO)
            result.put("currentRoute", if (route != null) getRouteTypeName(route.deviceType) else JSONObject.NULL)
            result.put("mediaOutput", nullable(getMediaOutput(audioManager)))

            return result
        }

        /**
         * Where the sound of a video goes, by type as the outputs' (e.g. bluetooth_a2dp, hdmi): the route above can't tell HDMI on a
         * TV box. Android 13+ says. Before, it's the output media goes to: a connected Bluetooth one, else wired or USB, else HDMI,
         * else the speaker. Null with none of them
         */
        @JvmStatic
        @Nullable
        internal fun getMediaOutput(audioManager: AudioManager): String? {
            if (Build.VERSION.SDK_INT >= 33) {
                val media = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                    .build()
                val devices = audioManager.getAudioDevicesForAttributes(media)

                if (!devices.isEmpty()) {
                    return getDeviceTypeName(devices[0].type)
                }
            }

            var best: AudioDeviceInfo? = null

            for (device in audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
                if (getMediaOutputRank(device.type) > (if (best != null) getMediaOutputRank(best.type) else 0)) {
                    best = device
                }
            }

            return if (best != null) getDeviceTypeName(best.type) else null
        }

        /**
         * Which output media goes to when several are there: the higher, the more it's preferred. 0 for none that takes it
         */
        private fun getMediaOutputRank(type: Int): Int {
            return when (type) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                26, // AudioDeviceInfo.TYPE_BLE_HEADSET, API 31
                27 -> // AudioDeviceInfo.TYPE_BLE_SPEAKER, API 31
                    4
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_USB_DEVICE,
                AudioDeviceInfo.TYPE_USB_ACCESSORY,
                AudioDeviceInfo.TYPE_USB_HEADSET -> 3
                AudioDeviceInfo.TYPE_HDMI,
                AudioDeviceInfo.TYPE_HDMI_ARC,
                29 -> // AudioDeviceInfo.TYPE_HDMI_EARC, API 31
                    2
                AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> 1
                else -> 0
            }
        }

        @Throws(JSONException::class)
        private fun buildAudioOutputs(audioManager: AudioManager): JSONArray {
            val outputs = JSONArray()

            for (device in audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
                outputs.put(describeDevice(device))
            }

            return outputs
        }

        private fun getThermalStatusName(status: Int): String {
            return when (status) {
                PowerManager.THERMAL_STATUS_NONE -> "none"
                PowerManager.THERMAL_STATUS_LIGHT -> "light"
                PowerManager.THERMAL_STATUS_MODERATE -> "moderate"
                PowerManager.THERMAL_STATUS_SEVERE -> "severe"
                PowerManager.THERMAL_STATUS_CRITICAL -> "critical"
                PowerManager.THERMAL_STATUS_EMERGENCY -> "emergency"
                PowerManager.THERMAL_STATUS_SHUTDOWN -> "shutdown"
                else -> "unknown"
            }
        }

        private fun getRouteTypeName(deviceType: Int): String {
            return when (deviceType) {
                MediaRouter.RouteInfo.DEVICE_TYPE_BLUETOOTH -> "bluetooth"
                MediaRouter.RouteInfo.DEVICE_TYPE_SPEAKER -> "speaker"
                MediaRouter.RouteInfo.DEVICE_TYPE_TV -> "tv"
                else -> "unknown"
            }
        }

        /**
         * Its type, channels and encodings: not its name (e.g. the model of a soundbar or headphones)
         */
        @Throws(JSONException::class)
        private fun describeDevice(device: AudioDeviceInfo): JSONObject {
            val result = JSONObject()
            result.put("type", getDeviceTypeName(device.type))

            val channels = JSONArray()
            for (count in device.channelCounts) {
                channels.put(count)
            }
            result.put("channelCounts", channels)

            val encodings = JSONArray()
            for (encoding in device.encodings) {
                encodings.put(getEncodingName(encoding))
            }
            result.put("encodings", encodings)

            return result
        }

        private fun getDeviceTypeName(type: Int): String {
            return when (type) {
                AudioDeviceInfo.TYPE_HDMI -> "hdmi"
                AudioDeviceInfo.TYPE_HDMI_ARC -> "hdmi_arc"
                29 -> // AudioDeviceInfo.TYPE_HDMI_EARC, API 31
                    "hdmi_earc"
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "bluetooth_a2dp"
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "bluetooth_sco"
                26, // AudioDeviceInfo.TYPE_BLE_HEADSET, API 31
                27 -> // AudioDeviceInfo.TYPE_BLE_SPEAKER, API 31
                    "bluetooth_le"
                AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "builtin_speaker"
                AudioDeviceInfo.TYPE_USB_DEVICE,
                AudioDeviceInfo.TYPE_USB_ACCESSORY,
                AudioDeviceInfo.TYPE_USB_HEADSET -> "usb"
                AudioDeviceInfo.TYPE_LINE_DIGITAL -> "line_digital"
                AudioDeviceInfo.TYPE_LINE_ANALOG -> "line_analog"
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_WIRED_HEADSET -> "wired_headphones"
                AudioDeviceInfo.TYPE_AUX_LINE -> "aux_line"
                AudioDeviceInfo.TYPE_TELEPHONY -> "telephony"
                else -> "type_$type"
            }
        }

        private fun getEncodingName(encoding: Int): String {
            return when (encoding) {
                C.ENCODING_PCM_16BIT -> "pcm_16bit"
                C.ENCODING_PCM_FLOAT -> "pcm_float"
                C.ENCODING_AC3 -> "ac3"
                C.ENCODING_E_AC3 -> "eac3"
                C.ENCODING_E_AC3_JOC -> "eac3_joc"
                C.ENCODING_AC4 -> "ac4"
                C.ENCODING_DTS -> "dts"
                C.ENCODING_DTS_HD -> "dts_hd"
                C.ENCODING_DOLBY_TRUEHD -> "truehd"
                else -> "encoding_$encoding"
            }
        }

        /**
         * The mode in use and the ones it can switch to (see AutoFrameRateController), the HDR it shows, its density
         */
        @Throws(JSONException::class)
        private fun buildDisplay(context: Context): JSONObject {
            val result = JSONObject()
            val display = getDisplay(context)

            if (display == null) {
                return result
            }

            result.put("mode", describeMode(display.mode))

            val modes = LinkedHashSet<String>()
            for (mode in display.supportedModes) {
                modes.add(describeMode(mode))
            }
            result.put("supportedModes", JSONArray(modes))

            val hdr = JSONArray()
            val hdrCapabilities = display.hdrCapabilities

            if (hdrCapabilities != null) {
                for (type in hdrCapabilities.supportedHdrTypes) {
                    hdr.put(getHdrTypeName(type))
                }
            }

            result.put("hdr", hdr)
            result.put("densityDpi", context.resources.displayMetrics.densityDpi)

            return result
        }

        private fun getHdrTypeName(type: Int): String {
            return when (type) {
                Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> "dolby_vision"
                Display.HdrCapabilities.HDR_TYPE_HDR10 -> "hdr10"
                Display.HdrCapabilities.HDR_TYPE_HLG -> "hlg"
                4 -> // Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS, API 29
                    "hdr10_plus"
                else -> "type_$type"
            }
        }

        /**
         * E.g. 3840x2160@59.94
         */
        private fun describeMode(mode: Display.Mode): String {
            return "${mode.physicalWidth}x${mode.physicalHeight}@${String.format(Locale.US, "%.2f", mode.refreshRate)}"
        }

        /**
         * The display's mode now, e.g. "3840x2160@59.94": null when it can't be told
         */
        @JvmStatic
        @Nullable
        fun describeCurrentMode(context: Context?): String? {
            if (context == null) {
                return null
            }

            try {
                val display = getDisplay(context)

                return if (display != null) describeMode(display.mode) else null
            } catch (e: RuntimeException) { // a vendor's display service
                return null
            }
        }

        /**
         * The longest side of the biggest of the display's modes (see Display#getSupportedModes), e.g. 1280 for a 720p TV: -1 when it can't
         * be told. A 4K TV in a 1080p mode can switch to 4K (see AutoFrameRateController), so it's the biggest mode, not the one in use.
         */
        @JvmStatic
        fun getLargestModeSize(context: Context): Int {
            try {
                val display = getDisplay(context)

                if (display == null) {
                    return -1
                }

                var result = -1

                for (mode in display.supportedModes) {
                    result = Math.max(result, Math.max(mode.physicalWidth, mode.physicalHeight))
                }

                return if (result > 0) result else -1
            } catch (e: RuntimeException) { // a vendor's display service
                return -1
            }
        }

        @Nullable
        private fun getDisplay(context: Context): Display? {
            val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager?

            return displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        }

        @Throws(JSONException::class)
        private fun buildMemory(context: Context): JSONObject {
            val result = JSONObject()
            val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager?

            if (activityManager != null) {
                val memoryInfo = ActivityManager.MemoryInfo()
                activityManager.getMemoryInfo(memoryInfo)
                result.put("lowRamDevice", activityManager.isLowRamDevice)
                result.put("memoryClassMb", activityManager.memoryClass)
                result.put("largeMemoryClassMb", activityManager.largeMemoryClass)
                result.put("totalMemMb", memoryInfo.totalMem / (1024 * 1024))
                result.put("availMemMb", memoryInfo.availMem / (1024 * 1024))
                result.put("lowMemory", memoryInfo.lowMemory)
            }

            result.put("heapMaxMb", Runtime.getRuntime().maxMemory() / (1024 * 1024))

            return result
        }

        /**
         * Ethernet, wifi, cellular or none: the one the app's requests go over
         */
        @JvmStatic
        @Nullable
        fun getNetworkTransport(context: Context): String? {
            val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager?

            if (connectivityManager == null) {
                return null
            }

            val network: Network? = connectivityManager.activeNetwork
            val capabilities: NetworkCapabilities? = if (network != null) connectivityManager.getNetworkCapabilities(network) else null

            if (capabilities == null) {
                return "none"
            }

            val transport = if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) "ethernet"
            else if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) "wifi"
            else if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) "cellular" else "other"

            return if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) "$transport+vpn" else transport
        }

        /**
         * ART's garbage collections since the process began: all of them and the ones that blocked the app's threads, each with their time,
         * and what the app allocated and the collections freed since then (allocatedMb, freedMb): two states of a process tell how fast it
         * allocates, and whether what it allocates stays. The counts alone said a box collected 105 times in the 5.7 min of a SABR play
         * (02RM5P3H #1) and 3 times over the 4 min of a DASH one (7GQ6ESED #5-#6), not how much either allocated. Null when not told.
         */
        @Nullable
        @Throws(JSONException::class)
        private fun getGcCounts(): JSONObject? {
            val gc = JSONObject()
            putRuntimeStat(gc, "count", "art.gc.gc-count")
            putRuntimeStat(gc, "timeMs", "art.gc.gc-time")
            putRuntimeStat(gc, "blockingCount", "art.gc.blocking-gc-count")
            putRuntimeStat(gc, "blockingTimeMs", "art.gc.blocking-gc-time")
            putRuntimeStatMb(gc, "allocatedMb", "art.gc.bytes-allocated")
            putRuntimeStatMb(gc, "freedMb", "art.gc.bytes-freed")

            return if (gc.length() > 0) gc else null
        }

        /**
         * A stat told in bytes, as megabytes
         */
        @Throws(JSONException::class)
        private fun putRuntimeStatMb(json: JSONObject, name: String, stat: String) {
            val bytes = JSONObject()
            putRuntimeStat(bytes, name, stat)

            if (bytes.has(name)) {
                json.put(name, bytes.getLong(name) / (1024 * 1024))
            }
        }

        @Throws(JSONException::class)
        private fun putRuntimeStat(json: JSONObject, name: String, stat: String) {
            val value: String? = try {
                Debug.getRuntimeStat(stat)
            } catch (e: RuntimeException) {
                // A runtime without them (e.g. the tests' JVM)
                return
            } catch (e: LinkageError) {
                // A runtime without them (e.g. the tests' JVM)
                return
            }

            if (value == null) {
                return
            }

            try {
                json.put(name, value.trim().toLong())
            } catch (e: NumberFormatException) {
                // Not told as a number
            }
        }

        /**
         * The system's HTTP proxy for the app's requests: "none", "host" (one set by its address, which isn't told: it may be a home's), or
         * "pac" (a script picks it). Null when unknown. 5VMCHHND: Cronet's openings said "protocol unknown" and no connection was reused,
         * which a proxy would explain, and nothing told whether there was one.
         */
        @Nullable
        private fun getSystemProxy(context: Context): String? {
            val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager?

            if (connectivityManager == null) {
                return null
            }

            // The global one too (Settings.Global.HTTP_PROXY), which the network's link properties don't have
            val proxy: ProxyInfo? = connectivityManager.defaultProxy

            if (proxy == null) {
                return "none"
            }

            val pacFileUrl = proxy.pacFileUrl

            if (pacFileUrl != null && Uri.EMPTY != pacFileUrl) {
                return "pac"
            }

            val host = proxy.host

            return if (host != null && host.isNotEmpty()) "host" else "none"
        }

        /**
         * Its package's version: the PoToken and Botguard checks run in it
         */
        @Nullable
        private fun getWebViewVersion(context: Context): String? {
            val webView: PackageInfo? = WebViewCompat.getCurrentWebViewPackage(context)

            return if (webView != null) "${webView.packageName} ${webView.versionName}" else null
        }

        private fun put(result: JSONObject, name: String, part: Part, context: Context) {
            try {
                result.put(name, part.build(context))
            } catch (e: JSONException) {
                putPartError(result, name, e)
            } catch (e: RuntimeException) {
                putPartError(result, name, e)
            }
        }

        private fun putPartError(result: JSONObject, name: String, e: Exception) {
            val error = JSONObject()
            putError(error, e)

            try {
                result.put(name, error)
            } catch (ignored: JSONException) {
                // A name and an object
            }
        }

        private fun putError(json: JSONObject, e: Exception) {
            try {
                json.put("error", "${e.javaClass.simpleName}: ${PlayerFailure.scrub(e.message)}")
            } catch (ignored: JSONException) {
                // A name and a string
            }
        }

        private fun nullable(value: Any?): Any {
            return value ?: JSONObject.NULL
        }
    }
}
