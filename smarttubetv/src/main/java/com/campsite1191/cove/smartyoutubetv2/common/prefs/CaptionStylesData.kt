package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.content.Context
import android.view.accessibility.CaptioningManager
import com.campsite1191.cove.smartyoutubetv2.common.prefs.common.DataSaverBase

/**
 * Captions in the colors, italics and places their author gave them (see StyledCaptions), e.g. a color per speaker (issue #95).<br></br>
 * Until it's switched, it's off in general but on for captions that have them: it reads as on while Android's captions are on,
 * or while the captions shown have them.<br></br>
 * Each account has its own value.
 */
class CaptionStylesData private constructor(context: Context) :
    // Saved right away: a save still pending when the account changes is dropped
    DataSaverBase(context, true, true) {
    private val context: Context = context.applicationContext

    /**
     * Whether the captions that have them are shown with them: unless switched off
     */
    val isApplied: Boolean
        get() = getInt(MODE_INDEX, MODE_DEFAULT) != MODE_OFF

    /**
     * As the switch reads
     *
     * @param isShownStyled the captions shown now have them (see StyledCaptions#isTrackStyled)
     */
    fun isEnabled(isShownStyled: Boolean): Boolean {
        val mode = getInt(MODE_INDEX, MODE_DEFAULT)

        if (mode != MODE_DEFAULT) {
            return mode == MODE_ON
        }

        return isShownStyled || isSystemCaptionsEnabled()
    }

    fun setEnabled(enable: Boolean) {
        setInt(MODE_INDEX, if (enable) MODE_ON else MODE_OFF)
    }

    /**
     * Android's own captions setting (Accessibility, Captions)
     */
    private fun isSystemCaptionsEnabled(): Boolean {
        val captioningManager = context.getSystemService(Context.CAPTIONING_SERVICE) as CaptioningManager?

        return captioningManager != null && captioningManager.isEnabled
    }

    companion object {
        // Storage layout. Don't change: the values are saved by index.
        private const val MODE_INDEX = 0
        private const val MODE_DEFAULT = 0
        private const val MODE_ON = 1
        private const val MODE_OFF = 2

        private var instance: CaptionStylesData? = null

        @JvmStatic
        fun instance(context: Context?): CaptionStylesData =
            instance ?: CaptionStylesData(checkNotNull(context)).also { instance = it }

        /**
         * The next instance reads the saved values again
         */
        @JvmStatic
        fun resetInstanceForTesting() {
            instance = null
        }
    }
}
