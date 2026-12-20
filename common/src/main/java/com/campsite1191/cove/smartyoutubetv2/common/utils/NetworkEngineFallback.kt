package com.campsite1191.cove.smartyoutubetv2.common.utils

import androidx.annotation.Nullable
import com.campsite1191.cove.sharedutils.helpers.Helpers

/**
 * OkHttp for one video, whatever engine is chosen in the settings (see PlayerMediaSourceFactory#buildHttpDataSourceFactory): the video's
 * SABR response was read out of step (see ErrorFixerController#applyOkHttpFallback), which 20 of 628 plays did on Cronet and none of 679
 * on OkHttp (2026-11-19's submissions). Not saved, and not for the next video: the saved engine is the user's.
 */
class NetworkEngineFallback private constructor() {
    companion object {
        @Nullable
        @Volatile
        private var sVideoId: String? = null

        /**
         * From now on, till another video starts (see #onNewVideo)
         */
        @JvmStatic
        fun useOkHttpFor(@Nullable videoId: String?) {
            sVideoId = videoId
        }

        /**
         * Whether the video that is playing (or being loaded) reads with OkHttp
         */
        @JvmStatic
        fun isOkHttp(): Boolean {
            return sVideoId != null
        }

        /**
         * Another video than the one it was asked for is started: the chosen engine again. The same video loaded again keeps it.
         */
        @JvmStatic
        fun onNewVideo(@Nullable videoId: String?) {
            val current = sVideoId

            if (current != null && !Helpers.equals(current, videoId)) {
                sVideoId = null
            }
        }

        /**
         * The state of a test, or of a run before it
         */
        @JvmStatic
        fun resetForTesting() {
            sVideoId = null
        }
    }
}
