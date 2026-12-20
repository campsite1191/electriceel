package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.os.SystemClock

import androidx.annotation.Nullable
import androidx.annotation.VisibleForTesting

import com.campsite1191.cove.youtubeapi.service.YouTubeServiceManager

import java.util.Locale

/**
 * When and how the run's client last changed (see YouTubeServiceManager#setRunClientListener): a start fetched with it says so (see
 * VideoLoaderController#describeClientReason), and its failure is found by its action and time. 5YFMM1P1: two starts on VISIONOS as
 * "the run's client", the settings saying TV, and nothing told what had switched it.
 */
object RunClient {
    @Nullable
    private var sClient: String? = null
    @Nullable
    private var sHow: String? = null
    private var sChangedMs = -1L

    @VisibleForTesting
    @JvmField
    internal
    var sClock: VideoStarts.Clock = VideoStarts.Clock { SystemClock.elapsedRealtime() }

    @JvmStatic
    fun init() {
        YouTubeServiceManager.setRunClientListener(RunClient::onChanged)
    }

    @VisibleForTesting
    @JvmStatic
    @Synchronized
    fun onChanged(@Nullable client: String?, how: String) {
        sClient = client
        sHow = how
        sChangedMs = sClock.now()
    }

    /**
     * E.g. " (switch_next_client_now to VISIONOS 12 min ago)", "" when it didn't change in this run
     */
    @JvmStatic
    @Synchronized
    fun describe(): String {
        if (sChangedMs < 0 || sHow == null) {
            return ""
        }

        val agoS = Math.max(0L, sClock.now() - sChangedMs) / 1_000
        val ago = if (agoS < 60) "$agoS s" else if (agoS < 3_600) "${agoS / 60} min" else String.format(Locale.US, "%.1f h", agoS / 3_600f)

        return " (" + sHow + (if (sClient != null) " to $sClient" else "") + " " + ago + " ago)"
    }

    @VisibleForTesting
    @JvmStatic
    @Synchronized
    fun reset() {
        sClient = null
        sHow = null
        sChangedMs = -1
        sClock = VideoStarts.Clock { SystemClock.elapsedRealtime() }
    }
}
