package com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.manager

import androidx.media3.ui.AspectRatioFrameLayout

interface PlayerConstants {
    companion object {
        const val PLAYBACK_MODE_PAUSE = 0
        const val PLAYBACK_MODE_CLOSE = 1
        const val PLAYBACK_MODE_ALL = 2
        const val PLAYBACK_MODE_ONE = 3
        const val PLAYBACK_MODE_SHUFFLE = 4
        const val PLAYBACK_MODE_LIST = 5
        const val PLAYBACK_MODE_REVERSE_LIST = 6
        const val BACKGROUND_MODE_DEFAULT = 0
        const val BACKGROUND_MODE_SOUND = 1
        const val BACKGROUND_MODE_PLAY_BEHIND = 3
        const val BUFFER_LOW = 3
        const val BUFFER_MEDIUM = 0
        const val BUFFER_HIGH = 1
        const val BUFFER_HIGHEST = 2
        const val RESIZE_MODE_DEFAULT = AspectRatioFrameLayout.RESIZE_MODE_FIT
        const val RESIZE_MODE_FIT_WIDTH = AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH
        const val RESIZE_MODE_FIT_HEIGHT = AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT
        const val RESIZE_MODE_FIT_BOTH = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        const val RESIZE_MODE_STRETCH = AspectRatioFrameLayout.RESIZE_MODE_FILL
        const val ASPECT_RATIO_DEFAULT = 0f
        const val ASPECT_RATIO_1_1 = 1f
        const val ASPECT_RATIO_4_3 = 1.33f
        const val ASPECT_RATIO_5_4 = 1.25f
        const val ASPECT_RATIO_16_9 = 1.77f
        const val ASPECT_RATIO_16_10 = 1.6f
        const val ASPECT_RATIO_21_9 = 2.33f
        const val ASPECT_RATIO_64_27 = 2.37f
        const val ASPECT_RATIO_221_1 = 2.21f
        const val ASPECT_RATIO_235_1 = 2.35f
        const val ASPECT_RATIO_239_1 = 2.39f
    }
}
