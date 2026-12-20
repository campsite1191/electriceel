package com.campsite1191.cove.ui.playback.actions

import android.content.Context

/**
 * Turns the video track off and on for every video: its formats aren't downloaded while it's off (see PlayerUIController#applyAudioOnly).
 * On: audio only.
 */
class AudioOnlyAction(context: Context) : TwoStateAction(
    context,
    // Nothing on a long press
    com.campsite1191.cove.smartyoutubetv2.common.R.id.action_audio_only,
    com.campsite1191.cove.smartyoutubetv2.common.R.drawable.action_audio_only,
    false
) {
    init {
        val label = context.getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.option_background_playback_only_audio)
        val labels = arrayOfNulls<String>(2)
        // Note, labels denote the action taken when clicked
        labels[TwoStateAction.INDEX_OFF] = label
        labels[TwoStateAction.INDEX_ON] = label
        setLabels(labels)
    }
}
