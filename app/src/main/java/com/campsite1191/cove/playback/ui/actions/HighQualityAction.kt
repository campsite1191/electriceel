package com.campsite1191.cove.playback.ui.actions

import android.content.Context
import androidx.core.content.ContextCompat

/**
 * An action for displaying a HQ (High Quality) icon.
 *
 * The player's settings and the modern action styles are keyed by its id.
 */
class HighQualityAction(context: Context) : PlaybackAction(com.campsite1191.cove.R.id.action_high_quality) {
    init {
        icon = ContextCompat.getDrawable(context, com.campsite1191.cove.R.drawable.ic_player_hq)
        label1 = context.getString(com.campsite1191.cove.R.string.playback_settings)
    }
}
