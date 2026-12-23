package com.campsite1191.cove.util.helpers

import android.app.ActivityManager
import android.content.Context
import android.media.MediaCodecInfo
import android.media.MediaCodecInfo.CodecCapabilities
import android.media.MediaCodecList
import android.os.Build
import android.os.Build.VERSION
import android.provider.Settings
import android.util.TypedValue
import android.view.KeyEvent
import android.webkit.CookieManager
import androidx.annotation.Dimension
import androidx.annotation.NonNull
import java.util.Locale

class DeviceHelpers private constructor() {
    companion object {
        private const val AMAZON_FEATURE_FIRE_TV = "amazon.hardware.fire_tv"
        private val SAMSUNG = Build.MANUFACTURER.equals("samsung")
        private const val MIME_VP9 = "video/x-vnd.on2.vp9"
        private const val MIME_AV1 = "video/av01"
        private var isTV: Boolean? = null
        private var isFireTV: Boolean? = null
        private var sMaxHeapMemoryMB = -1

        // volatile: filled on a background thread at the start too (see prefetchCodecCapabilities), each one once with its final value
        @Volatile
        private var sIsVP9Supported: Boolean? = null

        @Volatile
        private var sIsAV1Supported: Boolean? = null

        @Volatile
        private var sVP9MaxHeight = 0

        @Volatile
        private var sAV1MaxHeight = 0
        private var sCachedRamSize = -1L

        /**
         * <p>The app version code that corresponds to the last update
         * of the media tunneling device blacklist.</p>
         * <p>The value of this variable needs to be updated everytime a new device that does not
         * support media tunneling to match the <strong>upcoming</strong> version code.</p>
         * @see #shouldSupportMediaTunneling()
         */
        const val MEDIA_TUNNELING_DEVICE_BLACKLIST_VERSION = 994

        // region: devices not supporting media tunneling / media tunneling blacklist

        /**
         * <p>Formuler Z8 Pro, Z8, CC, Z Alpha, Z+ Neo.</p>
         * <p>Blacklist reason: black screen</p>
         * <p>Board: HiSilicon Hi3798MV200</p>
         */
        private val HI3798MV200 = Build.VERSION.SDK_INT == 24
                && Build.DEVICE.equals("Hi3798MV200")

        /**
         * <p>Zephir TS43UHD-2.</p>
         * <p>Blacklist reason: black screen</p>
         */
        private val CVT_MT5886_EU_1G = Build.VERSION.SDK_INT == 24
                && Build.DEVICE.equals("cvt_mt5886_eu_1g")

        /**
         * Hilife TV.
         * <p>Blacklist reason: black screen</p>
         */
        private val REALTEKATV = Build.VERSION.SDK_INT == 25
                && Build.DEVICE.equals("RealtekATV")

        /**
         * <p>Phillips 4K (O)LED TV.</p>
         * Supports custom ROMs with different API levels
         */
        private val PH7M_EU_5596 = Build.VERSION.SDK_INT >= 26
                && Build.DEVICE.equals("PH7M_EU_5596")

        /**
         * <p>Philips QM16XE.</p>
         * <p>Blacklist reason: black screen</p>
         */
        private val QM16XE_U = Build.VERSION.SDK_INT == 23
                && Build.DEVICE.equals("QM16XE_U")

        /**
         * <p>Sony Bravia VH1.</p>
         * <p>Processor: MT5895</p>
         * <p>Blacklist reason: fullscreen crash / stuttering</p>
         */
        private val BRAVIA_VH1 = Build.VERSION.SDK_INT == 29
                && Build.DEVICE.equals("BRAVIA_VH1")

        /**
         * <p>Sony Bravia VH2.</p>
         * <p>Blacklist reason: fullscreen crash; this includes model A90J as reported in
         * <a href="https://github.com/TeamNewPipe/NewPipe/issues/9023#issuecomment-1387106242">
         * #9023</a></p>
         */
        private val BRAVIA_VH2 = Build.VERSION.SDK_INT == 29
                && Build.DEVICE.equals("BRAVIA_VH2")

        /**
         * <p>Sony Bravia Android TV platform 2.</p>
         * Uses a MediaTek MT5891 (MT5596) SoC.
         * @see <a href="https://github.com/CiNcH83/bravia_atv2">
         *     https://github.com/CiNcH83/bravia_atv2</a>
         */
        private val BRAVIA_ATV2 = Build.DEVICE.equals("BRAVIA_ATV2")

        /**
         * <p>Sony Bravia Android TV platform 3 4K.</p>
         * <p>Uses ARM MT5891 and a {@link #BRAVIA_ATV2} motherboard.</p>
         *
         * @see <a href="https://browser.geekbench.com/v4/cpu/9101105">
         *     https://browser.geekbench.com/v4/cpu/9101105</a>
         */
        private val BRAVIA_ATV3_4K = Build.DEVICE.equals("BRAVIA_ATV3_4K")

        /**
         * <p>Panasonic 4KTV-JUP.</p>
         * <p>Blacklist reason: fullscreen crash</p>
         */
        private val TX_50JXW834 = Build.DEVICE.equals("TX_50JXW834")

        /**
         * <p>Bouygtel4K / Bouygues Telecom Bbox 4K.</p>
         * <p>Blacklist reason: black screen; reported at
         * <a href="https://github.com/TeamNewPipe/NewPipe/pull/10122#issuecomment-1638475769">
         *     #10122</a></p>
         */
        private val HMB9213NW = Build.DEVICE.equals("HMB9213NW")
        // endregion

        @JvmStatic
        fun isConfirmKey(keyCode: Int): Boolean {
            return when (keyCode) {
                KeyEvent.KEYCODE_DPAD_CENTER,
                KeyEvent.KEYCODE_ENTER,
                KeyEvent.KEYCODE_SPACE,
                KeyEvent.KEYCODE_NUMPAD_ENTER -> true
                else -> false
            }
        }

        @JvmStatic
        fun dpToPx(
            @Dimension(unit = Dimension.DP) dp: Int,
            @NonNull context: Context
        ): Int {
            return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                dp.toFloat(),
                context.resources.displayMetrics
            ).toInt()
        }

        @JvmStatic
        fun spToPx(
            @Dimension(unit = Dimension.SP) sp: Int,
            @NonNull context: Context
        ): Int {
            return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP,
                sp.toFloat(),
                context.resources.displayMetrics
            ).toInt()
        }

        @JvmStatic
        fun isLandscape(context: Context): Boolean {
            return context.resources.displayMetrics.heightPixels < context.resources
                .displayMetrics.widthPixels
        }

        @JvmStatic
        fun hasAnimationsAnimatorDurationEnabled(context: Context): Boolean {
            return Settings.System.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1F
            ) != 0F
        }

        /**
         * <p>Some devices have broken tunneled video playback but claim to support it.</p>
         * <p>This can cause a black video player surface while attempting to play a video or
         * crashes while entering or exiting the full screen player.
         * The issue effects Android TVs most commonly.
         * See <a href="https://github.com/TeamNewPipe/NewPipe/issues/5911">#5911</a> and
         * <a href="https://github.com/TeamNewPipe/NewPipe/issues/9023">#9023</a> for more info.</p>
         * @Note Update {@link #MEDIA_TUNNELING_DEVICE_BLACKLIST_VERSION}
         * when adding a new device to the method.
         * @return {@code false} if affected device; {@code true} otherwise
         */
        @JvmStatic
        fun shouldSupportMediaTunneling(): Boolean {
            // Maintainers note: update MEDIA_TUNNELING_DEVICES_UPDATE_APP_VERSION_CODE
            return !HI3798MV200
                    && !CVT_MT5886_EU_1G
                    && !REALTEKATV
                    && !QM16XE_U
                    && !BRAVIA_VH1
                    && !BRAVIA_VH2
                    && !BRAVIA_ATV2
                    && !BRAVIA_ATV3_4K
                    && !PH7M_EU_5596
                    && !TX_50JXW834
                    && !HMB9213NW
        }

        /**
         * @return whether the device has support for WebView, see
         * <a href="https://stackoverflow.com/a/69626735">https://stackoverflow.com/a/69626735</a>
         */
        @JvmStatic
        fun isWebViewSupported(): Boolean {
            try {
                CookieManager.getInstance()
                return !isWebViewBroken()
            } catch (ignored: Throwable) {
                return false
            }
        }

        @JvmStatic
        private fun isWebViewBroken(): Boolean {
            return Build.VERSION.SDK_INT == 19 && isTCL() // "TCL TV - Harman"
        }

        @JvmStatic
        private fun isTCL(): Boolean {
            return Build.MANUFACTURER.lowercase(Locale.getDefault()).contains("tcl") ||
                Build.BRAND.lowercase(Locale.getDefault()).contains("tcl")
        }

        @Suppress("DEPRECATION")
        @JvmStatic
        fun getPrimaryAbi(): String? {
            var primaryAbi: String?

            if (Build.VERSION.SDK_INT >= 21) {
                // For modern devices, use the preferred SUPPORTED_ABIS
                val abis = Build.SUPPORTED_ABIS
                if (abis != null && abis.size > 0) {
                    primaryAbi = abis[0]
                } else {
                    primaryAbi = Build.CPU_ABI
                }
            } else {
                primaryAbi = Build.CPU_ABI
            }

            return primaryAbi
        }

        @JvmStatic
        fun getArchType(): ArchType {
            val abi = getPrimaryAbi()

            if (abi == null) {
                return ArchType.UNKNOWN
            }

            val lowerAbi = abi.lowercase(Locale.getDefault())

            if (lowerAbi.startsWith("armeabi-v7") || lowerAbi.startsWith("armeabi")) {
                return ArchType.ARM_V7
            } else if (lowerAbi.startsWith("arm64")) {
                return ArchType.ARM_64
            } else if (lowerAbi.startsWith("x86_64")) {
                return ArchType.X86_64
            } else if (lowerAbi.startsWith("x86")) {
                return ArchType.X86
            } else if (lowerAbi.startsWith("mips")) {
                return ArchType.MIPS
            } else {
                return ArchType.UNKNOWN
            }
        }

        @JvmStatic
        fun getMaxHeapMemoryMB(): Int {
            if (sMaxHeapMemoryMB == -1) {
                val maxMemory = Runtime.getRuntime().maxMemory()
                sMaxHeapMemoryMB = (maxMemory / (1024 * 1024)).toInt() // Growth Limit
            }

            return sMaxHeapMemoryMB
        }

        @JvmStatic
        fun getAllocatedHeapMemoryMB(): Int {
            val allocatedMemory = Runtime.getRuntime().totalMemory()
            return (allocatedMemory / (1024 * 1024)).toInt()
        }

        @JvmStatic
        fun isMemoryCritical(): Boolean {
            return getAllocatedHeapMemoryMB().toDouble() > getMaxHeapMemoryMB() * 0.5
        }

        @JvmStatic
        fun isVP9Supported(): Boolean {
            if (sIsVP9Supported == null) {
                sIsVP9Supported = getCodecMaxHeight(MIME_VP9) != -1
            }
            return sIsVP9Supported == true
        }

        @JvmStatic
        fun isAV1Supported(): Boolean {
            if (sIsAV1Supported == null) {
                // Not tested yet!!!
                sIsAV1Supported = getCodecMaxHeight(MIME_AV1) != -1
            }
            return sIsAV1Supported == true
        }

        @JvmStatic
        fun isVP9ResolutionSupported(height: Int): Boolean {
            if (height <= 0) {
                return false
            }

            var maxHeight = sVP9MaxHeight

            if (maxHeight == 0) { // not initialized
                // TV capabilities sometimes are limited to the screen resolution not real decoder support
                maxHeight = when (Build.MODEL) {
                    // FHD devices with fake 2K support
                    "AFTSSS", // fire tv stick 3th gen
                    "Chromecast HD" -> 1080
                    // FHD tvs capable 4K
                    "MiTV-AXSO0",
                    "VIDAA_TV",
                    "PATH_7XPRO" -> 2160
                    else -> getCodecMaxHeight(MIME_VP9)
                }

                sVP9MaxHeight = maxHeight
            }

            return height <= maxHeight
        }

        @JvmStatic
        fun isAV1ResolutionSupported(height: Int): Boolean {
            if (height <= 0) {
                return false
            }

            var maxHeight = sAV1MaxHeight

            if (maxHeight == 0) { // not initialized
                maxHeight = getCodecMaxHeight(MIME_AV1)

                // On Rockchip (and some others) av1 codec info is bugged.
                // Reported max resolution is 360p.
                if (maxHeight > 0 && maxHeight < 1080) {
                    maxHeight = 2160
                }

                // Set once, corrected: set twice, another thread (see prefetchCodecCapabilities) could read the 360p between the two, and
                // take AV1 1080p for unsupported
                sAV1MaxHeight = maxHeight
            }

            return height <= maxHeight
        }

        /**
         * Fills the codec support caches above off the main thread (e.g. at the app's start). The first video's player asks for them on
         * the main thread (its default formats, see the app's PlayerData), and building the device's codec list there, which Android does
         * once a process, froze the player as it opened.
         */
        @JvmStatic
        fun prefetchCodecCapabilities() {
            isVP9Supported()
            isVP9ResolutionSupported(1)
            isAV1Supported()
            isAV1ResolutionSupported(1)
        }

        /**
         * <a href="https://developer.android.com/reference/android/media/MediaCodec">More info</a>
         */
        @JvmStatic
        private fun getCodecMaxHeight(mimeType: String): Int {
            if (VERSION.SDK_INT < 21) {
                return -1
            }

            try {
                val codecInfos = MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos

                for (codecInfo in codecInfos) {
                    if (codecInfo.isEncoder || !isHardwareAccelerated(codecInfo.name)) {
                        continue
                    }

                    val types = codecInfo.supportedTypes

                    for (type in types) {
                        if (type.equals(mimeType, ignoreCase = true)) {
                            val capabilities: CodecCapabilities = codecInfo.getCapabilitiesForType(type)
                            val heights = capabilities.videoCapabilities!!.supportedHeights
                            return heights.upper
                        }
                    }
                }
            } catch (e: RuntimeException) {
                // cannot get MediaCodecList
            }

            return -1
        }

        /**
         * <a href="https://github.com/google/ExoPlayer/issues/4757">More info</a>
         * @param videoCodecName name from CodecInfo
         * @return is accelerated
         */
        @JvmStatic
        fun isHardwareAccelerated(videoCodecName: String?): Boolean {
            if (videoCodecName == null) {
                return false
            }

            for (name in arrayOf("omx.google.", "c2.android.")) {
                if (videoCodecName.lowercase(Locale.getDefault()).startsWith(name)) {
                    return false
                }
            }

            return true
        }

        @JvmStatic
        fun getDeviceRam(context: Context?): Long {
            if (sCachedRamSize != -1L) {
                return sCachedRamSize
            }

            if (context == null) {
                return -1
            }

            var result: Long

            val actManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager?
            val memInfo = ActivityManager.MemoryInfo()
            if (actManager != null) {
                actManager.getMemoryInfo(memInfo)
                result = memInfo.totalMem
            } else {
                result = 500_000_000L // safe value for devices with 1gb or more...
            }

            sCachedRamSize = result

            return result
        }
    }

    enum class ArchType {
        ARM_V7, ARM_64, X86, X86_64, MIPS, UNKNOWN
    }
}
