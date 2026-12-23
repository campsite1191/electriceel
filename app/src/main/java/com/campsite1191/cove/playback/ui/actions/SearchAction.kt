package com.campsite1191.cove.playback.ui.actions

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.core.content.res.getDrawableOrThrow

class SearchAction(context: Context) : PlaybackAction(com.campsite1191.cove.R.id.action_search) {
    init {
        icon = ContextCompat.getDrawable(context, com.campsite1191.cove.R.drawable.action_search)
        label1 = context.getString(com.campsite1191.cove.R.string.action_search)
    }
}
