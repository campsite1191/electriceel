package com.campsite1191.cove.ui.playback.actions

import android.content.Context
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video

/**
 * An action for displaying chat/comments.
 */
class ChatAction(context: Context) : TwoStateAction(
    context,
    com.campsite1191.cove.smartyoutubetv2.common.R.id.action_chat,
    com.campsite1191.cove.smartyoutubetv2.common.R.drawable.action_chat
) {
    private val label: String = context.getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.open_chat)
    private var count: String? = null

    init {
        // Note, labels denote the action taken when clicked
        setLabels(arrayOf(label, label))
    }

    /**
     * The video's comment count after the label, e.g. "Chat/Comments • 1.1K"
     *
     * @param count null for none (e.g. a live stream)
     * @return the label changed, so the button is to be drawn again
     */
    fun setCount(count: String?): Boolean {
        if (Helpers.equals(count, this.count)) {
            return false
        }

        this.count = count
        val newLabel = if (count != null) "$label ${Video.TERTIARY_TEXT_DELIM} $count" else label

        // Setting the labels goes back to the first state
        val index = getIndex()
        setLabels(arrayOf(newLabel, newLabel))
        setIndex(index)

        return true
    }
}
