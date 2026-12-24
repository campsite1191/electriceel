package com.campsite1191.cove.playback.ui.glue

/**
 * Seek data for a seeking UI, such as the positions a seek steps through. The app's
 * transport preview is drawn in Compose, so the glue provides none.
 */
open class PlaybackSeekDataProvider {
    open val seekPositions: LongArray?
        get() = null

    open fun reset() {
    }
}
